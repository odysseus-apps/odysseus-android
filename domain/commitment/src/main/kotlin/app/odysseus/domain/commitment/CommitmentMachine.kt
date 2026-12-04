package app.odysseus.domain.commitment

import app.odysseus.core.model.Clock
import app.odysseus.core.model.Commitment
import app.odysseus.core.model.CommitmentState
import app.odysseus.core.model.Countdown
import app.odysseus.core.model.PinThrottle
import app.odysseus.core.model.PartnerLink
import app.odysseus.core.model.SessionLength
import app.odysseus.domain.partner.ClockGuard
import app.odysseus.domain.partner.CodeResult
import app.odysseus.domain.partner.PairingToken
import app.odysseus.domain.partner.Totp
import java.time.LocalDate
import kotlin.time.Duration.Companion.minutes

enum class PinChange { CHANGED, WRONG_PIN, BLOCKED, UNTIE_FIRST, INVALID, REMOVED }
enum class PartnerAdd { ADDED, TIED, INVALID }
/** Outcome of a one-time code: [CodeResult] plus the cases the machine itself decides. */
enum class CodeOutcome { OK, WRONG, USED, CLOCK_BEHIND, CLOCK_DRIFT, BLOCKED, NO_PARTNER }

/**
 * Tie / untie as pure, idempotent functions. A tie starts a session timer at once; the session unties by itself
 * when it ends, or early with the partner PIN. The PIN is set once and reused.
 */
object CommitmentMachine {
    const val PIN_LENGTH = 6
    private const val FAILURES_PER_BLOCK = 5
    private val FIRST_BLOCK = 5.minutes

    fun tie(c: Commitment, length: SessionLength, clock: Clock, today: LocalDate): Commitment =
        if (c.isBound) c
        else c.copy(state = CommitmentState.Locked(Countdown.start(length.duration, clock.now, clock.boot)), boundSince = c.boundSince ?: today)

    /** Advances the session and the PIN block; a finished session unties. */
    fun tick(c: Commitment, clock: Clock): Commitment {
        val throttle = c.pinThrottle.let { t -> t.blocked?.tick(clock.now, clock.boot)?.let { b -> t.copy(blocked = b.takeUnless(Countdown::isDone)) } ?: t }
        val state = when (val s = c.state) {
            is CommitmentState.Locked -> s.session.tick(clock.now, clock.boot).let { if (it.isDone) CommitmentState.Unlocked else CommitmentState.Locked(it) }
            else -> s
        }
        return c.copy(state = state, pinThrottle = throttle)
    }

    /** Returns the new commitment and whether the PIN unties it. */
    fun enterPin(c: Commitment, pin: String, hasher: PinHasher, clock: Clock): Pair<Commitment, Boolean> {
        if (!c.isBound) return c to (c.state == CommitmentState.Unlocked)
        val (checked, ok) = check(c, pin, hasher, clock)
        return (if (ok) checked.copy(state = CommitmentState.Unlocked) else checked) to ok
    }

    /**
     * Sets or changes the partner PIN. While untied no current PIN is needed. While tied, changing needs the current
     * PIN (wrong tries count toward the same block as untying), and a first PIN cannot be added: it adds a way out.
     */
    fun setPin(c: Commitment, current: String?, new: String, hasher: PinHasher, clock: Clock): Pair<Commitment, PinChange> {
        if (new.length != PIN_LENGTH || !new.all(Char::isDigit)) return c to PinChange.INVALID
        if (!c.isBound) return c.copy(partnerPin = hasher.hash(new), partner = null) to PinChange.CHANGED
        if (c.partnerPin == null) return c to PinChange.UNTIE_FIRST
        val ticked = tick(c, clock)
        if (ticked.pinThrottle.blocked != null) return ticked to PinChange.BLOCKED
        val (checked, ok) = check(ticked, current.orEmpty(), hasher, clock)
        return if (ok) checked.copy(partnerPin = hasher.hash(new)) to PinChange.CHANGED else checked to PinChange.WRONG_PIN
    }

    /** The PIN is optional. Without one, a session ends only when its timer does. Removable only while untied. */
    fun removePin(c: Commitment): Pair<Commitment, PinChange> =
        if (c.isBound) c to PinChange.UNTIE_FIRST else c.copy(partnerPin = null, partner = null, pinThrottle = PinThrottle.CLEAR) to PinChange.REMOVED


    /**
     * Adds a paired partner from the key they sent: the PIN check and the one-time-code secret. Only while untied, like setting
     * a PIN, because it adds a way out. It replaces any earlier PIN or partner.
     */
    fun addPartner(c: Commitment, token: String): Pair<Commitment, PartnerAdd> {
        if (c.isBound) return c to PartnerAdd.TIED
        val content = PairingToken.open(token) ?: return c to PartnerAdd.INVALID
        return c.copy(partnerPin = content.pin, partner = PartnerLink(content.secret), pinThrottle = PinThrottle.CLEAR) to PartnerAdd.ADDED
    }

    /**
     * Untie with a one-time code. Wrong and reused codes count toward the same block as wrong PINs; a clock that went back
     * is refused without counting against the user.
     */
    fun enterCode(c: Commitment, code: String, wallMs: Long, clock: Clock): Pair<Commitment, CodeOutcome> {
        if (!c.isBound) return c to CodeOutcome.OK
        val ticked = tick(c, clock)
        if (ticked.pinThrottle.blocked != null) return ticked to CodeOutcome.BLOCKED
        val link = ticked.partner ?: return ticked to CodeOutcome.NO_PARTNER
        val (guarded, verdict) = ClockGuard.observe(link, wallMs, clock)
        if (verdict == ClockGuard.Verdict.BEHIND) return ticked to CodeOutcome.CLOCK_BEHIND
        if (verdict == ClockGuard.Verdict.DRIFT) return ticked to CodeOutcome.CLOCK_DRIFT
        val (next, result) = Totp.verify(guarded, code, wallMs)
        return when (result) {
            CodeResult.OK -> ticked.copy(state = CommitmentState.Unlocked, partner = next, pinThrottle = PinThrottle.CLEAR) to CodeOutcome.OK
            CodeResult.USED -> ticked.copy(partner = guarded, pinThrottle = fail(ticked.pinThrottle, clock)) to CodeOutcome.USED
            else -> ticked.copy(partner = guarded, pinThrottle = fail(ticked.pinThrottle, clock)) to CodeOutcome.WRONG
        }
    }

    /** Keeps the clock guard's memory fresh from the protection loop. Writes only when it has moved on by 30 seconds. */
    fun observeClock(c: Commitment, wallMs: Long, clock: Clock): Commitment {
        val p = c.partner ?: return c
        val a = p.anchor
        if (a != null && a.boot == clock.boot && wallMs - p.maxWallMs in 0 until 30_000) return c
        val (next, verdict) = ClockGuard.observe(p, wallMs, clock)
        return if (verdict == ClockGuard.Verdict.OK) c.copy(partner = next) else c
    }

    /** Verifies [pin] against the partner PIN, applying the block after repeated failures. */
    private fun check(c: Commitment, pin: String, hasher: PinHasher, clock: Clock): Pair<Commitment, Boolean> {
        val ticked = tick(c, clock)
        if (ticked.pinThrottle.blocked != null) return ticked to false
        val credential = ticked.partnerPin ?: return ticked to false
        return if (hasher.verify(pin, credential)) ticked.copy(pinThrottle = ticked.pinThrottle.copy(blocked = null)) to true
        else ticked.copy(pinThrottle = fail(ticked.pinThrottle, clock)) to false
    }

    private fun fail(t: PinThrottle, clock: Clock): PinThrottle {
        val failures = t.failures + 1
        if (failures % FAILURES_PER_BLOCK != 0) return t.copy(failures = failures)
        val block = FIRST_BLOCK * (1 shl (failures / FAILURES_PER_BLOCK - 1))
        return PinThrottle(failures, Countdown.start(block, clock.now, clock.boot))
    }
}

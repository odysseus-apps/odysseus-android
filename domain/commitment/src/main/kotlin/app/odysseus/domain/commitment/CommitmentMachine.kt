package app.odysseus.domain.commitment

import app.odysseus.core.model.Clock
import app.odysseus.core.model.Commitment
import app.odysseus.core.model.CommitmentState
import app.odysseus.core.model.Countdown
import app.odysseus.core.model.PinThrottle
import app.odysseus.core.model.SessionLength
import java.time.LocalDate
import kotlin.time.Duration.Companion.minutes

enum class PinChange { CHANGED, WRONG_PIN, BLOCKED, UNTIE_FIRST, INVALID, REMOVED }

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
        if (!c.isBound) return c.copy(partnerPin = hasher.hash(new)) to PinChange.CHANGED
        if (c.partnerPin == null) return c to PinChange.UNTIE_FIRST
        val ticked = tick(c, clock)
        if (ticked.pinThrottle.blocked != null) return ticked to PinChange.BLOCKED
        val (checked, ok) = check(ticked, current.orEmpty(), hasher, clock)
        return if (ok) checked.copy(partnerPin = hasher.hash(new)) to PinChange.CHANGED else checked to PinChange.WRONG_PIN
    }

    /** The PIN is optional. Without one, a session ends only when its timer does. Removable only while untied. */
    fun removePin(c: Commitment): Pair<Commitment, PinChange> =
        if (c.isBound) c to PinChange.UNTIE_FIRST else c.copy(partnerPin = null, pinThrottle = PinThrottle.CLEAR) to PinChange.REMOVED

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

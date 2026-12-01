package app.odysseus.core.model

import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes

/** Salted PBKDF2 hash of the partner PIN. The PIN itself is never stored. */
class PinCredential(val hash: ByteArray, val salt: ByteArray, val iterations: Int) {
    override fun equals(other: Any?) = other is PinCredential && hash.contentEquals(other.hash) && salt.contentEquals(other.salt) && iterations == other.iterations
    override fun hashCode() = hash.contentHashCode()
}

/**
 * Time left on a countdown that only runs while the phone is on.
 * [lastTick] is only meaningful inside [boot]; a new boot resumes without counting the off-time.
 */
data class Countdown(val remaining: Duration, val lastTick: MonoInstant, val boot: BootId) {
    val isDone get() = remaining <= Duration.ZERO

    /** Idempotent: ticking twice at the same instant, or after a crash, gives the same result. */
    fun tick(now: MonoInstant, nowBoot: BootId): Countdown =
        if (nowBoot != boot) copy(lastTick = now, boot = nowBoot)
        else copy(remaining = (remaining - (now.millis - lastTick.millis).coerceAtLeast(0).milliseconds).coerceAtLeast(Duration.ZERO), lastTick = now)

    companion object {
        fun start(d: Duration, now: MonoInstant, boot: BootId) = Countdown(d, now, boot)
    }
}

/** How long a tie lasts, chosen each time the user ties. */
@JvmInline
value class SessionLength private constructor(val duration: Duration) {
    companion object {
        val RANGE = 15.minutes..30.days
        fun of(d: Duration): SessionLength? = d.takeIf { it in RANGE }?.let(::SessionLength)
    }
}

sealed interface CommitmentState {
    /** Before the first tie. */
    data object Setup : CommitmentState
    /** Tied: protection and guards on; unties by itself when [session] ends, or early with the partner PIN. */
    data class Locked(val session: Countdown) : CommitmentState
    /** Untied: free to change anything (even uninstall) until the user ties again. */
    data object Unlocked : CommitmentState
}

data class PinThrottle(val failures: Int, val blocked: Countdown?) {
    companion object { val CLEAR = PinThrottle(0, null) }
}

/** The partner PIN is set once and reused for every tie. */
data class Commitment(val state: CommitmentState, val partnerPin: PinCredential?, val pinThrottle: PinThrottle, val boundSince: java.time.LocalDate? = null) {
    /** Relaxing changes and tamper guards depend only on this. */
    val isBound get() = state is CommitmentState.Locked
    companion object {
        val INITIAL = Commitment(CommitmentState.Setup, null, PinThrottle.CLEAR)
    }
}

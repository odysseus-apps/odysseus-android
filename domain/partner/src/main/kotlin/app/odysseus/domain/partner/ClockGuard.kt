package app.odysseus.domain.partner

import app.odysseus.core.model.Clock
import app.odysseus.core.model.PartnerLink
import app.odysseus.core.model.TimeAnchor

/**
 * Stops a saved code from being replayed by moving the phone's clock back. Wall time may never go behind the latest time
 * seen, and within one boot it must keep pace with the monotonic clock. Moving the clock forward is fine: it can only make
 * old codes expire sooner.
 */
object ClockGuard {
    private const val BEHIND_TOLERANCE_MS = 30_000L
    private const val DRIFT_TOLERANCE_MS = 90_000L

    enum class Verdict { OK, BEHIND, DRIFT }

    /** Returns the link with the guard's memory updated when the clock is acceptable, otherwise the link unchanged. */
    fun observe(link: PartnerLink, wallMs: Long, clock: Clock): Pair<PartnerLink, Verdict> {
        if (wallMs < link.maxWallMs - BEHIND_TOLERANCE_MS) return link to Verdict.BEHIND
        val a = link.anchor
        val anchor = when {
            a == null || a.boot != clock.boot -> TimeAnchor(wallMs, clock.now, clock.boot)
            else -> {
                val expected = a.wallMs + (clock.now.millis - a.mono.millis)
                when {
                    wallMs < expected - DRIFT_TOLERANCE_MS -> return link to Verdict.DRIFT
                    wallMs > expected + DRIFT_TOLERANCE_MS -> TimeAnchor(wallMs, clock.now, clock.boot)
                    else -> a
                }
            }
        }
        return link.copy(maxWallMs = maxOf(link.maxWallMs, wallMs), anchor = anchor) to Verdict.OK
    }
}

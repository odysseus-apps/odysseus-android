package app.odysseus.domain.detection

/**
 * When to take screenshots: at most one per second with one trailing frame (so the screen a user
 * stops on is always checked), plus a burst of three on every new window.
 */
data class CaptureScheduler(private val lastPlanned: Long) {
    /** Returns the new scheduler and the absolute times (ms, monotonic) to capture at. */
    fun plan(nowMs: Long, newWindow: Boolean): Pair<CaptureScheduler, List<Long>> {
        if (newWindow) {
            val times = (0 until BURST).map { nowMs + it * BURST_GAP_MS }
            return CaptureScheduler(times.last()) to times
        }
        if (lastPlanned >= nowMs) return this to emptyList()
        val next = maxOf(nowMs, lastPlanned + INTERVAL_MS)
        return CaptureScheduler(next) to listOf(next)
    }

    companion object {
        const val INTERVAL_MS = 1_000L
        const val BURST = 3
        const val BURST_GAP_MS = 500L
        val INITIAL = CaptureScheduler(Long.MIN_VALUE / 2)
    }
}

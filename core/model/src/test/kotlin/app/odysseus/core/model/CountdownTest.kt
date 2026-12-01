package app.odysseus.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class CountdownTest {
    private val boot = BootId("b1")
    @Test fun `counts down while the phone stays on`() {
        val c = Countdown.start(10.minutes, MonoInstant(0), boot).tick(MonoInstant(60_000), boot)
        assertEquals(9.minutes, c.remaining)
    }
    @Test fun `time while the phone was off does not count`() {
        val c = Countdown.start(10.minutes, MonoInstant(500_000), boot).tick(MonoInstant(1_000), BootId("b2"))
        assertEquals(10.minutes, c.remaining)
        assertEquals(9.minutes + 59.seconds, c.tick(MonoInstant(2_000), BootId("b2")).remaining)
    }
    @Test fun `never goes below zero and ticking twice at the same instant changes nothing`() {
        val c = Countdown.start(1.minutes, MonoInstant(0), boot).tick(MonoInstant(600_000), boot)
        assertEquals(Duration.ZERO, c.remaining); assertTrue(c.isDone)
        assertEquals(c, c.tick(MonoInstant(600_000), boot))
    }
}

package app.odysseus.domain.activity

import app.odysseus.core.model.ActivityEvent
import app.odysseus.core.model.ActivityType
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals

class ActivityStatsTest {
    private val zone = ZoneOffset.UTC
    private fun at(day: LocalDate, type: ActivityType) = ActivityEvent(type, null, day.atStartOfDay(zone).plusHours(12).toInstant().toEpochMilli())
    private val d1 = LocalDate.of(2026, 11, 20)

    @Test fun `days at sea, calm days, today's counts and the logbook`() {
        val events = listOf(at(d1, ActivityType.VISUAL), at(d1.plusDays(2), ActivityType.WEB), at(d1.plusDays(3), ActivityType.TAMPER),
            at(d1.plusDays(3), ActivityType.BREATH), at(d1.plusDays(3), ActivityType.VISUAL))
        val s = ActivityStats.summarize(events, protectedSince = d1, today = d1.plusDays(3), zone = zone)
        assertEquals(4, s.protectedDays)
        assertEquals(1, s.cleanDays)
        assertEquals(1, s.today.getValue(ActivityType.VISUAL)); assertEquals(1, s.today.getValue(ActivityType.TAMPER))
        assertEquals(listOf(false, true, false, false), s.logbook.map { it.second })
    }

    @Test fun `tamper attempts and breaths do not make a day unclean`() {
        val s = ActivityStats.summarize(listOf(at(d1, ActivityType.TAMPER), at(d1, ActivityType.BREATH)), d1, d1, zone)
        assertEquals(1, s.cleanDays)
    }
}

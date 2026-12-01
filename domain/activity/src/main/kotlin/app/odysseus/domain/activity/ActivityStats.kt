package app.odysseus.domain.activity

import app.odysseus.core.model.ActivityEvent
import app.odysseus.core.model.ActivityType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Days with one of these are not "calm". Tamper attempts and breaths are not the user's failures. */
private val FINDINGS = setOf(ActivityType.VISUAL, ActivityType.WEB, ActivityType.PRIVATE_TAB)

data class StatsSummary(
    val protectedDays: Int,
    val cleanDays: Int,
    val today: Map<ActivityType, Int>,
    /** One entry per protected day, oldest first: (day, calm?). */
    val logbook: List<Pair<LocalDate, Boolean>>,
)

object ActivityStats {
    fun summarize(events: List<ActivityEvent>, protectedSince: LocalDate, today: LocalDate, zone: ZoneId): StatsSummary {
        val byDay = events.groupBy { Instant.ofEpochMilli(it.atEpochMillis).atZone(zone).toLocalDate() }
        val days = (0..ChronoUnit.DAYS.between(protectedSince, today).coerceAtLeast(0)).map { protectedSince.plusDays(it) }
        val logbook = days.map { d -> d to byDay[d].orEmpty().none { it.type in FINDINGS } }
        val todayCounts = byDay[today].orEmpty().groupingBy { it.type }.eachCount().withDefault { 0 }
        return StatsSummary(days.size, logbook.count { it.second }, todayCounts, logbook)
    }
}

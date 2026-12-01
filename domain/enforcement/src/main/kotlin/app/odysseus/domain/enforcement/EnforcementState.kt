package app.odysseus.domain.enforcement

import app.odysseus.core.model.Countdown
import app.odysseus.core.model.PackageName
import java.time.LocalDate

/** All runtime enforcement memory. Owned by one writer (the monitor's single thread). */
data class EnforcementState(
    val day: LocalDate,
    val strikes: Map<PackageName, Int>,
    val privateTabWarned: Set<PackageName>,
    /** Apps whose screen was hidden (FLAG_SECURE) once today; the next time they are anchored. */
    val unobservableWarned: Set<PackageName>,
    val suspensions: Map<PackageName, Countdown>,
) {
    fun strikesFor(pkg: PackageName) = strikes[pkg] ?: 0
    fun suspensionOf(pkg: PackageName) = suspensions[pkg]?.takeUnless(Countdown::isDone)

    companion object {
        fun empty(day: LocalDate) = EnforcementState(day, emptyMap(), emptySet(), emptySet(), emptyMap())
    }
}

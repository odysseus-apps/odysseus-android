package app.odysseus.domain.enforcement

import app.odysseus.core.model.AppMode
import app.odysseus.core.model.Clock
import app.odysseus.core.model.Countdown
import app.odysseus.core.model.Finding
import app.odysseus.core.model.Intervention
import app.odysseus.core.model.PackageName
import app.odysseus.core.model.ProtectionConfig
import java.time.LocalDate

typealias Outcome = Pair<EnforcementState, Intervention?>

/** Turns findings and tamper attempts into interventions. Pure: same input, same output. */
object EnforcementEngine {
    private const val UNOBSERVABLE_SECONDS = 5

    fun onFinding(s: EnforcementState, f: Finding, config: ProtectionConfig, clock: Clock, today: LocalDate): Outcome {
        if (config.apps.isExempt(f.pkg)) return s to null
        val state = tick(s, clock, today)
        state.suspensionOf(f.pkg)?.let { return state to Intervention.Suspended(f.pkg, it.remaining) }
        return when (f) {
            is Finding.Unobservable -> unobservable(state, f.pkg, config, clock)
            is Finding.PrivateBrowsing -> privateTab(state, f.pkg, config, clock)
            is Finding.Visual, is Finding.Web -> strike(state, f.pkg, config, clock)
        }
    }

    /** Called when an app comes to the front. */
    fun onForeground(s: EnforcementState, pkg: PackageName, config: ProtectionConfig? = null): Outcome = when {
        config?.apps?.modeOf(pkg) == AppMode.BLOCKED -> s to Intervention.AppBlocked(pkg)
        else -> s to s.suspensionOf(pkg)?.let { Intervention.Suspended(pkg, it.remaining) }
    }

    /**
     * A tamper attempt pauses [pkgs] (Settings) exactly like an app penalty, for [penalty]. A pause already running is
     * kept, not extended. The caller chooses [penalty] (shorter of the app-penalty length and the session time left).
     */
    fun onTamper(s: EnforcementState, pkgs: Set<PackageName>, penalty: kotlin.time.Duration, clock: Clock): Outcome {
        val running = pkgs.mapNotNull { p -> s.suspensions[p]?.tick(clock.now, clock.boot)?.takeUnless(Countdown::isDone)?.let { p to it } }.toMap()
        val fresh = (pkgs - running.keys).associateWith { Countdown.start(penalty, clock.now, clock.boot) }
        val all = running + fresh
        return s.copy(suspensions = s.suspensions + all) to Intervention.TamperBlocked(all.values.maxOf { it.remaining })
    }

    fun tick(s: EnforcementState, clock: Clock, today: LocalDate): EnforcementState {
        val suspensions = s.suspensions.mapValues { it.value.tick(clock.now, clock.boot) }.filterValues { !it.isDone }
        val ticked = s.copy(suspensions = suspensions)
        return if (today == s.day) ticked else ticked.copy(day = today, strikes = emptyMap(), privateTabWarned = emptySet(), unobservableWarned = emptySet())
    }

    private fun strike(s: EnforcementState, pkg: PackageName, config: ProtectionConfig, clock: Clock): Outcome {
        val count = s.strikesFor(pkg) + 1
        val allowed = config.enforcement.warningsBeforeSuspend
        val counted = s.copy(strikes = s.strikes + (pkg to count))
        return if (count <= allowed) counted to Intervention.Warning(count, allowed) else suspend(counted, pkg, config, clock)
    }

    private fun privateTab(s: EnforcementState, pkg: PackageName, config: ProtectionConfig, clock: Clock): Outcome =
        if (pkg in s.privateTabWarned) suspend(s, pkg, config, clock)
        else s.copy(privateTabWarned = s.privateTabWarned + pkg) to Intervention.PrivateTabWarning(pkg)

    /** A normal app hiding its screen: countdown then back, once a day; the next time it is anchored. */
    private fun unobservable(s: EnforcementState, pkg: PackageName, config: ProtectionConfig, clock: Clock): Outcome =
        if (pkg in s.unobservableWarned) suspend(s, pkg, config, clock)
        else s.copy(unobservableWarned = s.unobservableWarned + pkg) to Intervention.Countdown(UNOBSERVABLE_SECONDS)

    private fun suspend(s: EnforcementState, pkg: PackageName, config: ProtectionConfig, clock: Clock): Outcome {
        val countdown = Countdown.start(config.enforcement.suspendFor, clock.now, clock.boot)
        return s.copy(suspensions = s.suspensions + (pkg to countdown)) to Intervention.Suspended(pkg, countdown.remaining)
    }
}

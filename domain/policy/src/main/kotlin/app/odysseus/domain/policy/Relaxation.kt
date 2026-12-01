package app.odysseus.domain.policy

import app.odysseus.core.model.AppMode
import app.odysseus.core.model.AppRules
import app.odysseus.core.model.DetectionSettings
import app.odysseus.core.model.DnsConfig
import app.odysseus.core.model.Effect
import app.odysseus.core.model.EnforcementPolicy
import app.odysseus.core.model.PackageName
import app.odysseus.core.model.ProtectionConfig
import app.odysseus.core.model.WebFilterConfig

enum class ChangeClass { TIGHTEN, RELAX, NEUTRAL }

/** Decides whether a config change makes protection weaker. Any relaxing part makes the whole change relaxing. */
object Relaxation {
    fun classify(old: ProtectionConfig, new: ProtectionConfig): ChangeClass {
        val votes = detection(old.detection, new.detection) + enforcement(old.enforcement, new.enforcement) +
            apps(old.apps, new.apps) + web(old.web, new.web)
        return when {
            ChangeClass.RELAX in votes -> ChangeClass.RELAX
            ChangeClass.TIGHTEN in votes -> ChangeClass.TIGHTEN
            else -> ChangeClass.NEUTRAL
        }
    }

    /** Turning a protection on tightens, turning it off relaxes. */
    private fun flag(old: Boolean, new: Boolean) = when {
        old == new -> emptyList()
        new -> listOf(ChangeClass.TIGHTEN)
        else -> listOf(ChangeClass.RELAX)
    }

    /** Growing a set of protections tightens, shrinking it relaxes. */
    private fun <T> grows(old: Set<T>, new: Set<T>) = buildList {
        if ((new - old).isNotEmpty()) add(ChangeClass.TIGHTEN)
        if ((old - new).isNotEmpty()) add(ChangeClass.RELAX)
    }

    private fun detection(o: DetectionSettings, n: DetectionSettings) = flag(o.revealing, n.revealing) + flag(o.borderline, n.borderline)

    /** For a limit where a smaller value is stricter (warnings before suspension). */
    private fun <T : Comparable<T>> fewerIsStricter(old: T, new: T) = when {
        new < old -> listOf(ChangeClass.TIGHTEN)
        new > old -> listOf(ChangeClass.RELAX)
        else -> emptyList()
    }

    /** For a penalty where a larger value is stricter (suspension, lockout length). */
    private fun <T : Comparable<T>> moreIsStricter(old: T, new: T) = fewerIsStricter(new, old)

    private fun enforcement(o: EnforcementPolicy, n: EnforcementPolicy) =
        fewerIsStricter(o.warningsBeforeSuspend, n.warningsBeforeSuspend) + moreIsStricter(o.suspendFor, n.suspendFor) +
            moreIsStricter(o.settingsLock, n.settingsLock)


    private fun apps(o: AppRules, n: AppRules) =
        grows(o.packagesWith(AppMode.BLOCKED), n.packagesWith(AppMode.BLOCKED)) +
            grows(n.packagesWith(AppMode.EXEMPT), o.packagesWith(AppMode.EXEMPT)) +
            (if (o.journal != n.journal) listOf(ChangeClass.RELAX) else emptyList())

    private fun AppRules.packagesWith(mode: AppMode): Set<PackageName> = modes.filterValues { it == mode }.keys

    private fun web(o: WebFilterConfig, n: WebFilterConfig) =
        grows(o.urlRules.filter { it.effect == Effect.DENY }.toSet(), n.urlRules.filter { it.effect == Effect.DENY }.toSet()) +
            grows(n.urlRules.filter { it.effect == Effect.ALLOW }.toSet(), o.urlRules.filter { it.effect == Effect.ALLOW }.toSet()) +
            grows(o.builtInLists, n.builtInLists) + grows(o.siteLists, n.siteLists) + grows(o.personalTerms, n.personalTerms) + dns(o.dns, n.dns)

    private fun dns(o: DnsConfig, n: DnsConfig) = when {
        o == n -> emptyList()
        o == DnsConfig.None -> listOf(ChangeClass.TIGHTEN)
        else -> listOf(ChangeClass.RELAX)
    }
}

package app.odysseus.core.model

import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

/** What protection covers. Explicit content is always detected; the rest are opt-in. */
data class DetectionSettings(val revealing: Boolean, val borderline: Boolean, val testMode: Boolean) {
    companion object { val DEFAULT = DetectionSettings(revealing = true, borderline = false, testMode = false) }
}

enum class DetectionCategory { EXPLICIT, REVEALING, BORDERLINE, TEST }

/** Warning ladder for visual and web findings. */
/**
 * How Odysseus responds. [suspendFor] pauses an app after the warnings; [settingsLock] pauses Settings after an
 * attempt to switch Odysseus off (never longer than the session).
 */
class EnforcementPolicy private constructor(val warningsBeforeSuspend: Int, val suspendFor: Duration, val settingsLock: Duration) {
    override fun equals(other: Any?) = other is EnforcementPolicy && other.warningsBeforeSuspend == warningsBeforeSuspend &&
        other.suspendFor == suspendFor && other.settingsLock == settingsLock
    override fun hashCode() = (31 * warningsBeforeSuspend + suspendFor.hashCode()) * 31 + settingsLock.hashCode()
    override fun toString() = "EnforcementPolicy(warnings=$warningsBeforeSuspend, suspendFor=$suspendFor, settingsLock=$settingsLock)"
    fun withWarnings(w: Int) = of(w, suspendFor, settingsLock)
    fun withSuspendFor(d: Duration) = of(warningsBeforeSuspend, d, settingsLock)
    fun withSettingsLock(d: Duration) = of(warningsBeforeSuspend, suspendFor, d)
    companion object {
        val WARNINGS = 0..3
        val SUSPEND = 5.minutes..120.minutes
        val SETTINGS_LOCK = 5.minutes..24.hours
        val DEFAULT = EnforcementPolicy(2, 15.minutes, 15.minutes)
        fun of(warnings: Int, suspendFor: Duration, settingsLock: Duration): EnforcementPolicy? =
            if (warnings in WARNINGS && suspendFor in SUSPEND && settingsLock in SETTINGS_LOCK) EnforcementPolicy(warnings, suspendFor, settingsLock) else null
    }
}

enum class AppMode { BLOCKED, EXEMPT, JOURNAL }

/** Per-app rules. The journal app lives in its own slot, so it can never also be blocked. */
data class AppRules private constructor(val modes: Map<PackageName, AppMode>, val journal: PackageName?) {
    fun modeOf(pkg: PackageName): AppMode? = if (pkg == journal) AppMode.JOURNAL else modes[pkg]
    fun withMode(pkg: PackageName, mode: AppMode): AppRules {
        require(mode != AppMode.JOURNAL) { "use withJournal" }
        return if (pkg == journal) this else copy(modes = modes + (pkg to mode))
    }
    fun without(pkg: PackageName) = copy(modes = modes - pkg)
    fun withJournal(pkg: PackageName?) = AppRules(if (pkg == null) modes else modes - pkg, pkg)
    fun isExempt(pkg: PackageName) = modeOf(pkg).let { it == AppMode.EXEMPT || it == AppMode.JOURNAL }
    companion object { val EMPTY = AppRules(emptyMap(), null) }
}

enum class UrlRuleKind { DOMAIN, URL_PREFIX, WILDCARD }
enum class Effect { DENY, ALLOW }

/** A website rule as the user entered it, normalised once here. */
data class UrlRule private constructor(val kind: UrlRuleKind, val pattern: String, val effect: Effect) {
    companion object {
        fun parse(kind: UrlRuleKind, raw: String, effect: Effect): UrlRule? {
            val p = raw.trim().lowercase().removePrefix("https://").removePrefix("http://").removePrefix("www.").trimEnd('/')
            return if (p.isEmpty() || p.any(Char::isWhitespace)) null else UrlRule(kind, p, effect)
        }
    }
}

enum class BuiltInList { EN_CORE, AR_CORE, AR_DIALECT }

/** Shipped lists of whole websites, matched by domain (with subdomains). */
enum class SiteList { ADULT, GAMBLING, SOCIAL }

sealed interface DnsConfig {
    data object None : DnsConfig
    data class PrivateDns(val hostname: Hostname) : DnsConfig
}

data class WebFilterConfig(
    val urlRules: List<UrlRule>,
    val builtInLists: Set<BuiltInList>,
    val personalTerms: Set<String>,
    val dns: DnsConfig,
    val siteLists: Set<SiteList> = setOf(SiteList.ADULT),
) {
    companion object { val DEFAULT = WebFilterConfig(emptyList(), setOf(BuiltInList.EN_CORE, BuiltInList.AR_CORE), emptySet(), DnsConfig.None, setOf(SiteList.ADULT)) }
}

enum class Lang { EN, AR }
enum class Theme { HOPE, STRIVING, AWE }
enum class QuoteCollection { ENGLISH, ARABIC, ISLAMIC, IMPORTED, PERSONAL }

data class SupportConfig(val collections: Set<QuoteCollection>, val themes: Set<Theme>, val uiLang: Lang) {
    companion object { val DEFAULT = SupportConfig(QuoteCollection.entries.toSet(), setOf(Theme.HOPE, Theme.STRIVING), Lang.EN) }
}

/** Everything the user configures. One aggregate, one writer (the PolicyGate). */
data class ProtectionConfig(
    val detection: DetectionSettings,
    val enforcement: EnforcementPolicy,
    val apps: AppRules,
    val web: WebFilterConfig,
    val support: SupportConfig,
    val revision: Long,
) {
    companion object {
        val DEFAULT = ProtectionConfig(DetectionSettings.DEFAULT, EnforcementPolicy.DEFAULT, AppRules.EMPTY, WebFilterConfig.DEFAULT, SupportConfig.DEFAULT, 0)
    }
}


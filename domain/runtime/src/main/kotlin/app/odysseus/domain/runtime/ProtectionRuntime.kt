package app.odysseus.domain.runtime

import app.odysseus.core.model.*
import app.odysseus.domain.commitment.CommitmentMachine
import app.odysseus.domain.detection.CaptureScheduler
import app.odysseus.domain.detection.EvaluatorMemory
import app.odysseus.domain.detection.FrameEvaluator
import app.odysseus.domain.enforcement.EnforcementEngine
import app.odysseus.domain.support.QuoteSelector
import app.odysseus.domain.tamper.GuardAction
import app.odysseus.domain.tamper.GuardEngine
import app.odysseus.domain.tamper.GuardHit
import app.odysseus.domain.tamper.GuardRule
import app.odysseus.domain.tamper.GuardRules
import app.odysseus.domain.tamper.NodeMatcher
import app.odysseus.domain.webfilter.WebFilter
import kotlin.random.Random

/**
 * Wires the domain engines to the screen. **Single writer:** every public function must be called from
 * one coroutine (the monitor's event channel); that is what keeps state changes race-free.
 */
class ProtectionRuntime(
    private val stores: RuntimeStores,
    private val device: DeviceActions,
    private val presenter: Presenter,
    private val vision: Vision,
    private val assets: RuntimeAssets,
    private val clock: RuntimeClock,
    private val quotes: suspend () -> List<Quote>,
    private val ownPackage: PackageName? = null,
    private val random: Random = Random.Default,
) {
    private val allRules = GuardRules.parse(assets.guardRules).rules
    private var guards: Pair<DnsConfig, GuardEngine>? = null
    private var web: Pair<Long, WebFilter>? = null
    private var scheduler = CaptureScheduler.INITIAL
    private var memory = EvaluatorMemory.EMPTY
    private var current: ScreenEvent? = null
    private val planned = ArrayDeque<Pair<Long, PackageName>>()
    private val recentQuotes = ArrayDeque<Quote>()
    private var blackStreak: Pair<PackageName, Int>? = null
    private var wasBound = false

    /** Rule errors in the shipped files are a build bug; exposed for a startup assertion. */
    val ruleErrors = GuardRules.parse(assets.guardRules).errors

    suspend fun handle(e: ScreenEvent) {
        val now = clock.now()
        val commitment = stores.commitment.update { CommitmentMachine.observeClock(CommitmentMachine.tick(it, now), clock.epochMillis(), now) }
        // Untied means free: nothing is enforced. On the moment of untying, close what is on screen and drop pending checks.
        if (!commitment.isBound) {
            if (wasBound) { presenter.dismiss(); planned.clear(); memory = EvaluatorMemory.EMPTY; blackStreak = null }
            wasBound = false
            return
        }
        wasBound = true
        val config = stores.config.get()
        val enforcement = stores.enforcement.update { EnforcementEngine.tick(it, now, clock.today()) }
        val previous = current; current = e
        if (e.tree.pkg == ownPackage) return
        guardEngine(config).evaluate(e.tree, commitment.isBound)?.let { return onTamper(it, e, commitment, config, now) }
        if (e.newWindow || previous?.tree?.pkg != e.tree.pkg) {
            val (_, gate) = EnforcementEngine.onForeground(enforcement, e.tree.pkg, config)
            if (gate != null) return act(gate, config)
        }
        webFilter(config).evaluate(e.tree, device.isDarkTheme())?.let { return enforce(it, config, now) }
        if (!e.isKeyboard && !e.inCall && !e.isSystemSurface && !config.apps.isExempt(e.tree.pkg)) plan(e, now.now.millis)
    }

    /** Milliseconds until the next planned capture, or null when none is pending. */
    fun nextCaptureInMs(nowMs: Long): Long? = planned.firstOrNull()?.let { (it.first - nowMs).coerceAtLeast(0) }

    /** Runs every planned capture due at [upToMs]. Captures planned for an app that is no longer in front are dropped. */
    suspend fun runScheduledCaptures(upToMs: Long = Long.MAX_VALUE) {
        if (!stores.commitment.get().isBound) { planned.clear(); return }
        while (planned.isNotEmpty() && planned.first().first <= upToMs) {
            val (_, pkg) = planned.removeFirst()
            val e = current?.takeIf { it.tree.pkg == pkg } ?: continue
            capture(e)
        }
    }

    private suspend fun capture(e: ScreenEvent) {
        val config = stores.config.get(); val now = clock.now()
        val web = webFilter(config)
        if (e.isSystemSurface || web.isAllowed(e.tree)) return
        val urlBar = assets.browsers.addressBar(e.tree.nodes())
        when (val r = vision.look(e.tree.root, urlBar)) {
            is VisionResult.Unavailable -> Unit
            VisionResult.Unobservable -> confirmHidden(e, urlBar != null, config, now)
            is VisionResult.Frames -> {
                if (r.blackFraction >= BLACK_FRAME) { confirmHidden(e, urlBar != null, config, now); return }
                blackStreak = null
                if (urlBar != null && r.toolbarLuminance != null) {
                    web.evaluate(e.tree, device.isDarkTheme(), r.toolbarLuminance)?.let { return enforce(it, config, now) }
                }
                val (m, finding) = FrameEvaluator.evaluate(memory, e.tree.pkg, r.crops, config.detection)
                memory = m
                finding?.let { enforce(it, config, now) }
            }
        }
    }

    /**
     * A screenshot taken while the user is leaving an app (recents, home) can fail or come back black, so one hidden
     * look is not enough: the same app must look hidden twice in a row. Any other result resets the count.
     */
    private suspend fun confirmHidden(e: ScreenEvent, browser: Boolean, config: ProtectionConfig, now: Clock) {
        val streak = if (blackStreak?.first == e.tree.pkg) blackStreak!!.second + 1 else 1
        blackStreak = e.tree.pkg to streak
        if (streak >= BLACK_FRAMES_TO_CONFIRM) { blackStreak = null; hidden(e, browser, config, now) }
    }

    /** A hidden screen: in a browser it is a private tab (Chromium and Firefox hide those), elsewhere an unobservable app. */
    private suspend fun hidden(e: ScreenEvent, browser: Boolean, config: ProtectionConfig, now: Clock) =
        enforce(if (browser) Finding.PrivateBrowsing(e.tree.pkg) else Finding.Unobservable(e.tree.pkg), config, now)

    private fun plan(e: ScreenEvent, nowMs: Long) {
        val (s, times) = scheduler.plan(nowMs, e.newWindow); scheduler = s
        if (e.newWindow) planned.removeAll { it.second != e.tree.pkg }
        times.forEach { planned.addLast(it to e.tree.pkg) }
    }

    /**
     * Stop the attempt (Cancel / back), then pause the whole of Settings like an app, for the shorter of the
     * configured Settings lock and the time left in the session.
     */
    private suspend fun onTamper(hit: GuardHit, e: ScreenEvent, commitment: Commitment, config: ProtectionConfig, now: Clock) {
        when (hit.action) {
            GuardAction.CLICK -> if (!device.click(hit.target)) device.back()
            GuardAction.EVICT, GuardAction.CANCEL_DIALOG -> device.back()
        }
        device.home()
        val sessionLeft = (commitment.state as? CommitmentState.Locked)?.session?.remaining ?: kotlin.time.Duration.ZERO
        val penalty = minOf(config.enforcement.settingsLock, sessionLeft)
        var shown: Intervention? = null
        if (penalty > kotlin.time.Duration.ZERO) {
            stores.enforcement.update { s -> EnforcementEngine.onTamper(s, pauseTargets(e.tree.pkg), penalty, now).also { shown = it.second }.first }
        }
        stores.log.append(ActivityEvent(ActivityType.TAMPER, e.tree.pkg, clock.epochMillis()))
        shown?.let { presenter.show(it, quote(it.moment, config)) }
    }

    /** Settings, plus the screen's own app when it is a settings-type app; never the launcher or the package installer. */
    private fun pauseTargets(pkg: PackageName): Set<PackageName> =
        SETTINGS_PACKAGES + listOfNotNull(pkg.takeIf { p -> SETTINGS_LIKE.any { p.value.contains(it) } })

    private suspend fun enforce(f: Finding, config: ProtectionConfig, now: Clock) {
        var shown: Intervention? = null
        stores.enforcement.update { s -> EnforcementEngine.onFinding(s, f, config, now, clock.today()).also { shown = it.second }.first }
        val i = shown ?: return
        stores.log.append(ActivityEvent(activityOf(f), f.pkg, clock.epochMillis()))
        if (i is Intervention.Suspended) stores.log.append(ActivityEvent(ActivityType.SUSPENSION, f.pkg, clock.epochMillis()))
        act(i, config)
    }

    private suspend fun act(i: Intervention, config: ProtectionConfig) {
        when (i) {
            is Intervention.Warning, is Intervention.PrivateTabWarning -> device.back()
            is Intervention.Suspended, is Intervention.AppBlocked -> device.home()
            is Intervention.Countdown, is Intervention.TamperBlocked -> Unit
        }
        planned.clear() // every intervention changes the screen; pending frames are stale
        presenter.show(i, quote(i.moment, config))
    }

    private suspend fun quote(moment: Moment, config: ProtectionConfig): Quote? =
        QuoteSelector.pick(assets.builtInQuotes + quotes(), moment, config.support, recentQuotes.toList(), random)?.also {
            recentQuotes.addLast(it); if (recentQuotes.size > RECENT) recentQuotes.removeFirst()
        }

    /**
     * Shipped rules plus one generated rule: while a filtering DNS is configured, any Settings screen showing its
     * hostname counts as an attempt to change or remove it. Shipped `rule:dns-…` rules also only
     * apply then. Rebuilt only when the DNS setting changes.
     */
    private fun guardEngine(config: ProtectionConfig): GuardEngine {
        val dns = config.web.dns
        guards?.takeIf { it.first == dns }?.let { return it.second }
        val shipped = allRules.filter { dns != DnsConfig.None || !it.id.value.startsWith("dns-") }
        val host = (dns as? DnsConfig.PrivateDns)?.let {
            // The configured hostname anywhere in Settings (network page summary, Private DNS dialog) = an attempt to change it.
            GuardRule(RuleId("dns-hostname"), SETTINGS_PACKAGES, listOf(NodeMatcher.TextContains(it.hostname.value)), emptyList(), emptyList(), GuardAction.EVICT)
        }
        return GuardEngine(shipped + listOfNotNull(host)).also { guards = dns to it }
    }

    private fun webFilter(config: ProtectionConfig): WebFilter {
        web?.takeIf { it.first == config.revision }?.let { return it.second }
        return WebFilter(config.web, assets.lists, assets.browsers, assets.sites).also { web = config.revision to it }
    }

    private fun activityOf(f: Finding) = when (f) {
        is Finding.Visual -> ActivityType.VISUAL
        is Finding.Web -> ActivityType.WEB
        is Finding.PrivateBrowsing -> ActivityType.PRIVATE_TAB
        is Finding.Unobservable -> ActivityType.UNOBSERVABLE
    }

    private companion object {
        const val RECENT = 10
        /** Settings apps (stock / Samsung / Xiaomi use com.android.settings); paused as a whole after a tamper attempt. */
        val SETTINGS_LIKE = listOf("settings", "accessibility", "securitycenter")
        val SETTINGS_PACKAGES = listOf("com.android.settings", "com.coloros.settings", "com.oplus.settings").mapNotNull(PackageName::parse).toSet()
        /** Share of pure-black pixels that marks a hidden (FLAG_SECURE) window in a display screenshot. */
        const val BLACK_FRAME = 0.98f
        /** Two frames in a row, so a briefly black video does not count. */
        const val BLACK_FRAMES_TO_CONFIRM = 2
    }
}

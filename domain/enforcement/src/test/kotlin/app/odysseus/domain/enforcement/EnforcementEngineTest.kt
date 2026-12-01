package app.odysseus.domain.enforcement

import app.odysseus.core.model.AppMode
import app.odysseus.core.model.BootId
import app.odysseus.core.model.Clock
import app.odysseus.core.model.DetectionCategory
import app.odysseus.core.model.EnforcementPolicy
import app.odysseus.core.model.Finding
import app.odysseus.core.model.Intervention
import app.odysseus.core.model.MonoInstant
import app.odysseus.core.model.PackageName
import app.odysseus.core.model.ProtectionConfig
import app.odysseus.core.model.WebReason
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes

class EnforcementEngineTest {
    private val boot = BootId("b")
    private fun at(min: Long) = Clock(MonoInstant(min * 60_000), boot)
    private val day = LocalDate.of(2026, 11, 27)
    private val browser = PackageName.parse("com.android.chrome")!!
    private val journal = PackageName.parse("com.journal.app")!!
    private val config = ProtectionConfig.DEFAULT.copy(
        enforcement = EnforcementPolicy.of(2, 15.minutes, 15.minutes)!!,
        apps = ProtectionConfig.DEFAULT.apps.withJournal(journal),
    )
    private val visual = Finding.Visual(browser, DetectionCategory.EXPLICIT, .9f)

    private fun run(vararg findings: Finding, start: EnforcementState = EnforcementState.empty(day)): Pair<EnforcementState, List<Intervention?>> {
        var s = start; val out = mutableListOf<Intervention?>()
        findings.forEach { f -> val (n, i) = EnforcementEngine.onFinding(s, f, config, at(0), day); s = n; out += i }
        return s to out
    }

    @Test fun `two warnings, then the app is suspended`() {
        val (_, shown) = run(visual, Finding.Web(browser, WebReason.KEYWORD), visual)
        assertEquals(Intervention.Warning(1, 2), shown[0])
        assertEquals(Intervention.Warning(2, 2), shown[1])
        assertEquals(Intervention.Suspended(browser, 15.minutes), shown[2])
    }

    @Test fun `zero warnings suspends at once`() {
        val strict = config.copy(enforcement = EnforcementPolicy.of(0, 5.minutes, 15.minutes)!!)
        val (_, i) = EnforcementEngine.onFinding(EnforcementState.empty(day), visual, strict, at(0), day)
        assertEquals(Intervention.Suspended(browser, 5.minutes), i)
    }

    @Test fun `a suspended app is closed whenever it comes to the front, until time is up`() {
        val (s, _) = run(visual, visual, visual)
        assertEquals(Intervention.Suspended(browser, 5.minutes), EnforcementEngine.onForeground(EnforcementEngine.tick(s, at(10), day), browser).second)
        val later = EnforcementEngine.tick(s, at(15), day)
        assertNull(EnforcementEngine.onForeground(later, browser).second)
    }

    @Test fun `exempt and journal apps are never enforced`() {
        val (_, shown) = run(Finding.Visual(journal, DetectionCategory.EXPLICIT, 1f))
        assertNull(shown.single())
        val exempt = config.copy(apps = config.apps.withMode(browser, AppMode.EXEMPT))
        assertNull(EnforcementEngine.onFinding(EnforcementState.empty(day), visual, exempt, at(0), day).second)
    }

    @Test fun `blocked apps are closed on sight`() {
        val blocked = config.copy(apps = config.apps.withMode(browser, AppMode.BLOCKED))
        assertEquals(Intervention.AppBlocked(browser), EnforcementEngine.onForeground(EnforcementState.empty(day), browser, blocked).second)
    }

    @Test fun `private tabs get one warning a day, then the browser is suspended`() {
        val (_, shown) = run(Finding.PrivateBrowsing(browser), Finding.PrivateBrowsing(browser))
        assertEquals(Intervention.PrivateTabWarning(browser), shown[0])
        assertEquals(Intervention.Suspended(browser, 15.minutes), shown[1])
    }

    @Test fun `unobservable screens get a five second countdown and no strike`() {
        val (s, shown) = run(Finding.Unobservable(browser))
        assertEquals(Intervention.Countdown(5), shown.single())
        assertEquals(0, s.strikesFor(browser))
    }

    @Test fun `an app that hides its screen again the same day is anchored`() {
        val (s, shown) = run(Finding.Unobservable(browser), Finding.Unobservable(browser))
        assertEquals(Intervention.Countdown(5), shown[0])
        assertEquals(Intervention.Suspended(browser, 15.minutes), shown[1])
        assertEquals(Intervention.Countdown(5), EnforcementEngine.onFinding(EnforcementEngine.tick(s.copy(suspensions = emptyMap()), at(1), day.plusDays(1)), Finding.Unobservable(browser), config, at(1), day.plusDays(1)).second)
    }

    @Test fun `a tamper attempt pauses settings like an app, and a second attempt does not extend it`() {
        val settings = PackageName.parse("com.android.settings")!!
        val (s1, i1) = EnforcementEngine.onTamper(EnforcementState.empty(day), setOf(settings), 15.minutes, at(0))
        assertEquals(Intervention.TamperBlocked(15.minutes), i1)
        assertEquals(Intervention.Suspended(settings, 15.minutes), EnforcementEngine.onForeground(s1, settings).second)
        val (_, i2) = EnforcementEngine.onTamper(EnforcementEngine.tick(s1, at(5), day), setOf(settings), 15.minutes, at(5))
        assertEquals(Intervention.TamperBlocked(10.minutes), i2)
    }

    @Test fun `strikes reset on a new day`() {
        val (s, _) = run(visual, visual)
        assertEquals(0, EnforcementEngine.tick(s, at(1), day.plusDays(1)).strikesFor(browser))
    }

}

package app.odysseus.domain.runtime

import app.odysseus.core.model.*
import app.odysseus.domain.detection.Scores
import app.odysseus.domain.enforcement.EnforcementState
import app.odysseus.domain.webfilter.BrowserProfiles
import app.odysseus.domain.webfilter.KeywordList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

private data class N(override val viewId: String? = null, override val text: String? = null, override val description: String? = null,
                     override val children: List<UiNode> = emptyList(), override val className: String? = null) : UiNode

private class Mem<T>(start: T) : StateStore<T> {
    val state = MutableStateFlow(start)
    override val flow = state
    override suspend fun get() = state.value
    override suspend fun update(transform: (T) -> T) = transform(state.value).also { state.value = it }
}

private class FakeDevice : DeviceActions {
    val calls = mutableListOf<String>()
    override fun back() { calls += "back" }
    override fun home() { calls += "home" }
    override fun click(node: UiNode) = true.also { calls += "click:${node.text}" }
    override fun isDarkTheme() = false
}

private class FakePresenter : Presenter {
    val shown = mutableListOf<Intervention>()
    var dismissed = 0
    override fun show(intervention: Intervention, quote: Quote?) { shown += intervention }
    override fun dismiss() { dismissed++ }
}

private class FakeVision(var next: VisionResult = VisionResult.Frames(emptyList(), null, 0f)) : Vision {
    override suspend fun look(root: UiNode, urlBar: UiNode?) = next
}

private class FakeLog : ActivityLog {
    val events = mutableListOf<ActivityEvent>()
    override suspend fun append(event: ActivityEvent) { events += event }
    override fun since(epochMillis: Long) = MutableStateFlow(events.toList())
}

class ProtectionRuntimeTest {
    private val settings = PackageName.parse("com.android.settings")!!
    private val chrome = PackageName.parse("com.android.chrome")!!
    private val rules = """
        rule:admin-deactivate pkg:com.android.settings textcontains:"ODY-ADMIN" action:evict
    """.trimIndent()
    private val day = LocalDate.of(2026, 11, 27)
    private var nowMin = 0L
    private val bound = Commitment(CommitmentState.Locked(Countdown.start(60.minutes, MonoInstant(0), BootId("b"))), null, PinThrottle.CLEAR)

    private val device = FakeDevice(); private val presenter = FakePresenter(); private val vision = FakeVision(); private val log = FakeLog()
    private val config = Mem(ProtectionConfig.DEFAULT)
    private val commitment = Mem(bound)
    private val enforcement = Mem(EnforcementState.empty(day))

    private fun runtime() = ProtectionRuntime(
        RuntimeStores(config, commitment, enforcement, log), device, presenter, vision,
        RuntimeAssets(guardRules = rules, lists = mapOf(BuiltInList.EN_CORE to KeywordList.parse("badword")), browsers = BrowserProfiles.DEFAULT, builtInQuotes = emptyList()),
        RuntimeClock(now = { Clock(MonoInstant(nowMin * 60_000), BootId("b")) }, today = { day }, epochMillis = { nowMin * 60_000 }),
        quotes = { emptyList() },
    )

    private fun event(pkg: PackageName, vararg nodes: UiNode, newWindow: Boolean = true, system: Boolean = false) =
        ScreenEvent(UiTree(pkg, N(children = nodes.toList())), newWindow, isKeyboard = false, inCall = false, isSystemSurface = system)

    @Test fun `deactivating our device admin is stopped and settings is paused for the app penalty time`() = runTest {
        runtime().handle(event(settings, N(text = "Holds the mast ⚓ Watch ID · ODY-ADMIN")))
        assertEquals(listOf("back", "home"), device.calls)
        assertEquals(Intervention.TamperBlocked(15.minutes), presenter.shown.single())
        assertEquals(ActivityType.TAMPER, log.events.single().type)
    }

    @Test fun `after an attempt the whole of settings is paused like an app`() = runTest {
        val rt = runtime()
        rt.handle(event(settings, N(text = "ODY-ADMIN")))
        device.calls.clear(); presenter.shown.clear()
        nowMin = 5
        rt.handle(event(settings, N(text = "Wi-Fi")))
        assertEquals(listOf("home"), device.calls)
        assertEquals(Intervention.Suspended(settings, 10.minutes), presenter.shown.single())
    }

    @Test fun `the settings lock has its own length, separate from the app penalty`() = runTest {
        config.state.value = config.state.value.copy(enforcement = EnforcementPolicy.of(2, 15.minutes, 40.minutes)!!)
        runtime().handle(event(settings, N(text = "ODY-ADMIN")))
        assertEquals(Intervention.TamperBlocked(40.minutes), presenter.shown.single())
    }

    @Test fun `the settings penalty never outlasts the session`() = runTest {
        commitment.state.value = bound.copy(state = CommitmentState.Locked(Countdown.start(4.minutes, MonoInstant(0), BootId("b"))))
        runtime().handle(event(settings, N(text = "ODY-ADMIN")))
        assertEquals(Intervention.TamperBlocked(4.minutes), presenter.shown.single())
    }

    @Test fun `a keyword in the address bar warns and goes back`() = runTest {
        runtime().handle(event(chrome, N(viewId = "com.android.chrome:id/url_bar", text = "search.example/?q=badword")))
        assertEquals(listOf("back"), device.calls)
        assertEquals(Intervention.Warning(1, 2), presenter.shown.single())
        assertEquals(ActivityType.WEB, log.events.single().type)
    }

    @Test fun `a suspended app is sent home when it comes back`() = runTest {
        val rt = runtime()
        repeat(3) { rt.handle(event(chrome, N(viewId = "com.android.chrome:id/url_bar", text = "x.example/?q=badword"))) }
        assertIs<Intervention.Suspended>(presenter.shown.last())
        device.calls.clear()
        rt.handle(event(chrome, N(text = "anything")))
        assertEquals(listOf("home"), device.calls)
    }

    @Test fun `a confident frame becomes a warning`() = runTest {
        vision.next = VisionResult.Frames(listOf(Scores(0f, 0f, .01f, .99f, 0f)), null, 0f)
        val rt = runtime()
        rt.handle(event(PackageName.parse("com.feed.app")!!, N(text = "feed")))
        rt.runScheduledCaptures()
        assertEquals(Intervention.Warning(1, 2), presenter.shown.first())
    }

    @Test fun `a site the user allowed is never scanned for images`() = runTest {
        config.state.value = config.state.value.copy(web = config.state.value.web.copy(urlRules = listOf(UrlRule.parse(UrlRuleKind.DOMAIN, "video.example", Effect.ALLOW)!!)))
        vision.next = VisionResult.Frames(listOf(Scores(0f, .95f, 0f, .05f, 0f)), null, 0f)
        val rt = runtime(); val chrome = PackageName.parse("com.android.chrome")!!
        val bar = { url: String -> N(viewId = "com.android.chrome:id/url_bar", text = url) }
        rt.handle(event(chrome, bar("https://www.video.example/watch?v=1"), newWindow = false)); rt.runScheduledCaptures()
        assertTrue(presenter.shown.isEmpty(), "allowed site")
        nowMin = 1
        rt.handle(event(chrome, bar("https://other.example/watch?v=1"), newWindow = false)); rt.runScheduledCaptures()
        assertEquals(Intervention.Warning(1, 2), presenter.shown.first())
    }

    @Test fun `a screen that forbids screenshots gets the fog countdown`() = runTest {
        vision.next = VisionResult.Unobservable
        val rt = runtime()
        val bank = PackageName.parse("com.bank.app")!!
        rt.handle(event(bank, N(text = "balance"), newWindow = false))
        rt.runScheduledCaptures()
        assertTrue(presenter.shown.isEmpty(), "one unobservable look is not enough: it may be a screen transition")
        nowMin = 1
        rt.handle(event(bank, N(text = "balance"), newWindow = false))
        rt.runScheduledCaptures()
        assertEquals(Intervention.Countdown(5), presenter.shown.first())
    }

    @Test fun `a browser whose window is hidden is in a private tab`() = runTest {
        vision.next = VisionResult.Unobservable
        val rt = runtime()
        val cromite = PackageName.parse("org.cromite.cromite")!!
        val page = N(viewId = "org.cromite.cromite:id/url_bar", text = "example.org")
        rt.handle(event(cromite, page, newWindow = false)); rt.runScheduledCaptures()
        nowMin = 1
        rt.handle(event(cromite, page, newWindow = false)); rt.runScheduledCaptures()
        assertEquals(Intervention.PrivateTabWarning(cromite), presenter.shown.first())
    }

    @Test fun `launcher, lock screen, shade and recents are never treated as hidden screens`() = runTest {
        val rt = runtime()
        for (pkg in listOf("com.google.android.apps.nexuslauncher", "com.android.systemui")) {
            vision.next = VisionResult.Unobservable
            repeat(3) { i -> nowMin = i.toLong(); rt.handle(event(PackageName.parse(pkg)!!, N(text = "x"), newWindow = i == 0, system = true)); rt.runScheduledCaptures() }
            vision.next = VisionResult.Frames(listOf(Scores(0f, 0f, 1f, 0f, 0f)), null, blackFraction = 1f)
            repeat(3) { i -> nowMin = 10L + i; rt.handle(event(PackageName.parse(pkg)!!, N(text = "x"), newWindow = false, system = true)); rt.runScheduledCaptures() }
        }
        assertTrue(presenter.shown.isEmpty() && device.calls.isEmpty())
    }

    @Test fun `a hidden look at one app followed by another app does not count against the first`() = runTest {
        val rt = runtime()
        val a = PackageName.parse("com.feed.app")!!; val b = PackageName.parse("com.other.app")!!
        vision.next = VisionResult.Unobservable
        rt.handle(event(a, N(text = "a"), newWindow = false)); rt.runScheduledCaptures()
        nowMin = 1
        rt.handle(event(b, N(text = "b"), newWindow = false)); rt.runScheduledCaptures()
        assertTrue(presenter.shown.isEmpty(), "one look each is one look, not two")
    }

    @Test fun `two black frames in a row mean the screen is hidden, one is not enough`() = runTest {
        val app = PackageName.parse("com.secret.app")!!
        vision.next = VisionResult.Frames(listOf(Scores(0f, 0f, 1f, 0f, 0f)), null, blackFraction = .995f)
        val rt = runtime()
        rt.handle(event(app, N(text = "secret"), newWindow = false))
        rt.runScheduledCaptures()
        assertTrue(presenter.shown.isEmpty())
        nowMin = 1
        rt.handle(event(app, N(text = "secret"), newWindow = false))
        rt.runScheduledCaptures()
        assertEquals(Intervention.Countdown(5), presenter.shown.single())
    }

    @Test fun `any settings screen showing the configured dns hostname is an attempt to change it`() = runTest {
        config.state.value = config.state.value.copy(web = config.state.value.web.copy(dns = DnsConfig.PrivateDns(Hostname.parse("family.dns.example")!!)))
        runtime().handle(event(settings, N(text = "Network & internet"), N(text = "Private DNS"), N(text = "Family.DNS.example")))
        assertEquals(listOf("back", "home"), device.calls)
        assertEquals(Intervention.TamperBlocked(15.minutes), presenter.shown.single())
    }

    @Test fun `the dns hostname guard needs a configured dns and a bound user`() = runTest {
        runtime().handle(event(settings, N(text = "family.dns.example"), N(viewId = "android:id/button1")))
        assertTrue(device.calls.isEmpty())
        config.state.value = config.state.value.copy(web = config.state.value.web.copy(dns = DnsConfig.PrivateDns(Hostname.parse("family.dns.example")!!)))
        commitment.state.value = bound.copy(state = CommitmentState.Unlocked)
        runtime().handle(event(settings, N(text = "family.dns.example"), N(viewId = "android:id/button1")))
        assertTrue(device.calls.isEmpty())
    }

    @Test fun `nothing is enforced before the user commits`() = runTest {
        commitment.state.value = Commitment.INITIAL
        runtime().handle(event(settings, N(text = "ODY-ADMIN")))
        runtime().handle(event(chrome, N(viewId = "com.android.chrome:id/url_bar", text = "x.example/?q=badword")))
        assertTrue(device.calls.isEmpty() && presenter.shown.isEmpty())
    }

    @Test fun `while untied nothing is enforced, not even sirens`() = runTest {
        commitment.state.value = bound.copy(state = CommitmentState.Unlocked)
        vision.next = VisionResult.Frames(listOf(Scores(0f, 0f, 0f, 1f, 0f)), null, 0f)
        val rt = runtime()
        rt.handle(event(settings, N(text = "ODY-ADMIN")))
        rt.handle(event(chrome, N(viewId = "com.android.chrome:id/url_bar", text = "x.example/?q=badword")))
        rt.handle(event(PackageName.parse("com.feed.app")!!, N(text = "feed")))
        rt.runScheduledCaptures()
        assertTrue(device.calls.isEmpty() && presenter.shown.isEmpty())
    }

    @Test fun `untying closes any intervention on screen and drops pending checks`() = runTest {
        vision.next = VisionResult.Frames(listOf(Scores(0f, 0f, 0f, 1f, 0f)), null, 0f)
        val rt = runtime()
        rt.handle(event(PackageName.parse("com.feed.app")!!, N(text = "feed")))
        commitment.state.value = bound.copy(state = CommitmentState.Unlocked)
        rt.handle(event(PackageName.parse("com.feed.app")!!, N(text = "feed"), newWindow = false))
        rt.runScheduledCaptures()
        assertEquals(1, presenter.dismissed)
        assertTrue(presenter.shown.isEmpty())
    }

    @Test fun `the keyboard and calls are never captured`() = runTest {
        vision.next = VisionResult.Frames(listOf(Scores(0f, 0f, 0f, 1f, 0f)), null, 0f)
        val rt = runtime()
        rt.handle(ScreenEvent(UiTree(PackageName.parse("com.feed.app")!!, N()), newWindow = true, isKeyboard = true, inCall = false))
        rt.handle(ScreenEvent(UiTree(PackageName.parse("com.feed.app")!!, N()), newWindow = true, isKeyboard = false, inCall = true))
        rt.runScheduledCaptures()
        assertTrue(presenter.shown.isEmpty())
    }
}

package app.odysseus.domain.runtime

import app.odysseus.core.model.PackageName
import app.odysseus.core.model.RuleId
import app.odysseus.core.model.UiNode
import app.odysseus.core.model.UiTree
import app.odysseus.domain.support.QuoteImport
import app.odysseus.domain.tamper.GuardEngine
import app.odysseus.domain.tamper.GuardRules
import app.odysseus.domain.webfilter.DomainSet
import app.odysseus.domain.webfilter.KeywordList
import app.odysseus.domain.webfilter.TextNormalizer
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The files in app/src/main/assets are data the runtime trusts; check them here instead of on a phone. */
class ShippedAssetsTest {
    private val assets = File(System.getProperty("user.dir"), "../../app/src/main/assets")
    private fun read(path: String) = File(assets, path).readText()
    private data class N(override val viewId: String? = null, override val text: String? = null, override val description: String? = null,
                         override val children: List<UiNode> = emptyList(), override val className: String? = null) : UiNode

    @Test fun `every guard rule file parses without errors`() {
        val files = File(assets, "guards").listFiles { f -> f.extension == "rules" }!!.sortedBy { it.name }
        assertTrue(files.size >= 5)
        files.forEach { f -> assertEquals(emptyList(), GuardRules.parse(f.readText()).errors, f.name) }
    }

    private val engine by lazy { GuardEngine(GuardRules.parse(File(assets, "guards").listFiles()!!.sortedBy { it.name }.joinToString("\n") { it.readText() }).rules) }
    private val settingsPkg = PackageName.parse("com.android.settings")!!
    private fun page(pkg: String, vararg nodes: N) = UiTree(PackageName.parse(pkg)!!, N(children = nodes.toList()))
    private fun settingsPage(vararg nodes: N) = UiTree(settingsPkg, N(children = nodes.toList()))
    private fun hit(t: UiTree) = engine.evaluate(t, bound = true)

    @Test fun `1 uninstalling odysseus is cancelled`() {
        assertEquals(app.odysseus.domain.tamper.GuardAction.CANCEL_DIALOG,
            hit(page("com.google.android.packageinstaller", N(text = "Odysseus"), N(text = "Do you want to uninstall this app?"), N(text = "OK")))?.action)
    }

    @Test fun `2 deactivating odysseus as device admin is stopped in english, arabic and any language`() {
        listOf("Holds the mast.\n\n⚓ Watch ID · ODY-ADMIN", "يمنع حذف Odysseus.\n\n⚓ Watch ID · ODY-ADMIN").forEach {
            assertTrue(hit(settingsPage(N(text = "Device admin app"), N(text = it), N(text = "Cancel"))) != null)
        }
        assertTrue(hit(settingsPage(N(text = "Odysseus"), N(text = "Deactivate & uninstall"))) != null)
    }

    @Test fun `3 the stop odysseus dialog is cancelled`() {
        val cancel = N(viewId = "android:id/button2", text = "Cancel")
        val h = hit(settingsPage(N(text = "Stop Odysseus?"), N(text = "Tapping Stop will stop Odysseus."), N(viewId = "android:id/button1", text = "Stop"), cancel))
        assertEquals(app.odysseus.domain.tamper.GuardAction.CLICK, h?.action); assertEquals(cancel, h?.target)
    }

    @Test fun `4 the private dns dialog is cancelled once a dns is configured`() {
        val rule = GuardRules.parse(read("guards/aosp.rules")).rules.single { it.id.value == "dns-private" }
        assertTrue(GuardEngine(listOf(rule)).evaluate(settingsPage(N(text = "Private DNS"), N(viewId = "android:id/button1", text = "Save")), bound = true) != null)
    }

    @Test fun `everything else in settings stays usable`() {
        listOf(
            settingsPage(N(text = "Odysseus"), N(text = "Use Odysseus"), N(className = "android.widget.Switch"), N(text = "Watches the screen ⚓ Watch ID · ODY-M4ST")),
            settingsPage(N(text = "App info"), N(text = "Odysseus"), N(text = "Uninstall"), N(text = "Force stop")),
            settingsPage(N(text = "Device admin apps"), N(text = "Odysseus"), N(className = "android.widget.Switch")),
            settingsPage(N(text = "Users"), N(text = "Add user")),
            settingsPage(N(text = "Developer options"), N(text = "USB debugging")),
            settingsPage(N(text = "Network & internet"), N(text = "Private DNS")),
            settingsPage(N(text = "TalkBack"), N(text = "Use TalkBack"), N(className = "android.widget.Switch")),
            settingsPage(N(text = "Stop TalkBack?"), N(viewId = "android:id/button2", text = "Cancel")),
        ).forEach { assertEquals(null, hit(it), it.toString()) }
    }

    @Test fun `every quote file parses cleanly`() {
        listOf("english", "arabic", "islamic").forEach { name ->
            val r = QuoteImport.csv(read("quotes/$name.csv"))
            assertEquals(emptyList(), r.errors, name); assertTrue(r.quotes.size >= 8, name)
        }
    }

    @Test fun `word lists hit real terms and spare the exceptions`() {
        assertTrue(en.matches(TextNormalizer.tokens("site.example/?q=pornhub+video")))
        assertTrue(en.matches(TextNormalizer.tokens("sex")), "a bare search typed into the address bar")
        assertFalse(en.matches(TextNormalizer.tokens("weather in sussex and essex")))
        assertFalse(en.matches(TextNormalizer.tokens("ford escort review")))
        assertTrue(ar.matches(TextNormalizer.tokens("بحث عن افلام سكس")))
        assertFalse(ar.matches(TextNormalizer.tokens("درجة الحرارة ساخنة اليوم")))
    }

    private val en by lazy { KeywordList.parse(read("lists/en_core.txt")) }
    private val ar by lazy { KeywordList.parse(read("lists/ar_core.txt")) }
    private val franco by lazy { KeywordList.parse(read("lists/ar_dialect.txt")) }
    private fun hit(list: KeywordList, url: String) = list.matches(TextNormalizer.tokens(url))

    @Test fun `the sourced word lists catch explicit addresses in all three scripts`() {
        assertTrue(hit(en, "search.example/?q=blue+waffle"))
        assertTrue(hit(en, "x.example/video/reverse-cowgirl"))
        assertTrue(hit(ar, "x.example/?q=%D8%A7%D9%81%D9%84%D8%A7%D9%85+%D8%B3%D9%83%D8%B3"))
        assertTrue(hit(ar, "x.example/شرموطة"))
        assertTrue(hit(franco, "x.example/?q=nikmok"))
    }

    @Test fun `everyday, medical and religious pages are not caught`() {
        listOf("en.wikipedia.org/wiki/Moby-Dick", "news.example/this-phone-sucks", "health.example/breast-cancer-screening",
            "shop.example/ford-escort", "en.wikipedia.org/wiki/Analysis").forEach { assertFalse(hit(en, it), it) }
        listOf("news.example/محنة-اللاجئين", "shop.example/مكواة-بخار", "islamweb.net/fatwa/المحارم", "islamqa.info/احكام-الجماع",
            "id.example/الجنس-ذكر", "math.example/العدد-السالب", "maps.example/ابو-فرج").forEach { assertFalse(hit(ar, it), it) }
    }

    private fun sites(name: String) = DomainSet.parse(read("sites/$name.txt"))

    @Test fun `site lists are real-sized and cover what they claim`() {
        val adult = sites("adult"); val gambling = sites("gambling"); val social = sites("social")
        assertTrue(adult.size > 50_000 && gambling.size > 20_000 && social.size > 2_000, "${adult.size} ${gambling.size} ${social.size}")
        assertTrue(adult.contains("www.pornhub.com"))
        assertTrue(gambling.contains("www.bet365.com"))
        listOf("facebook.com", "m.facebook.com", "x.com", "instagram.com", "quora.com", "t.me", "web.telegram.org", "reddit.com", "www.threads.net", "threads.com", "tiktok.com")
            .forEach { assertTrue(social.contains(it), it) }
    }

    @Test fun `no site list blocks everyday sites`() {
        val all = listOf(sites("adult"), sites("gambling"), sites("social"))
        listOf("google.com", "www.youtube.com", "wikipedia.org", "github.com", "islamweb.net", "quran.com", "amazon.com", "bing.com", "duckduckgo.com")
            .forEach { host -> assertTrue(all.none { it.contains(host) }, host) }
    }
}

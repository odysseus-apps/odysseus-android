package app.odysseus.domain.webfilter

import app.odysseus.core.model.BuiltInList
import app.odysseus.core.model.SiteList
import app.odysseus.core.model.Effect
import app.odysseus.core.model.Finding
import app.odysseus.core.model.PackageName
import app.odysseus.core.model.UiNode
import app.odysseus.core.model.UiTree
import app.odysseus.core.model.UrlRule
import app.odysseus.core.model.UrlRuleKind
import app.odysseus.core.model.WebFilterConfig
import app.odysseus.core.model.WebReason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

private data class Node(override val viewId: String? = null, override val text: String? = null, override val description: String? = null,
                        override val children: List<UiNode> = emptyList(), override val className: String? = null) : UiNode

class WebFilterTest {
    private val chrome = PackageName.parse("com.android.chrome")!!
    private fun page(url: String, vararg extra: UiNode) =
        UiTree(chrome, Node(children = listOf(Node(viewId = "com.android.chrome:id/url_bar", text = url)) + extra))
    private val lists = mapOf(
        BuiltInList.EN_CORE to KeywordList.parse("badword\nsiren*\n*xyzzy*\n!sirenix"),
        BuiltInList.AR_CORE to KeywordList.parse("كلمة\nممنوع"),
    )
    private val sites = mapOf(SiteList.ADULT to DomainSet.parse("0.0.0.0 adult.example"), SiteList.GAMBLING to DomainSet.parse("casino.example"))
    private fun filter(cfg: WebFilterConfig = WebFilterConfig.DEFAULT) = WebFilter(cfg, lists, BrowserProfiles.DEFAULT, sites)

    @Test fun `a site on a chosen site list is blocked, with its subdomains`() {
        assertEquals(Finding.Web(chrome, WebReason.SITE_LIST), filter().evaluate(page("https://m.adult.example/x"), false))
        assertNull(filter().evaluate(page("casino.example"), false))
        val gambling = WebFilterConfig.DEFAULT.copy(siteLists = setOf(SiteList.GAMBLING))
        assertEquals(Finding.Web(chrome, WebReason.SITE_LIST), filter(gambling).evaluate(page("casino.example/play"), false))
    }

    @Test fun `an allowed site wins over a site list`() {
        val cfg = WebFilterConfig.DEFAULT.copy(urlRules = listOf(UrlRule.parse(UrlRuleKind.DOMAIN, "adult.example", Effect.ALLOW)!!))
        assertNull(filter(cfg).evaluate(page("adult.example"), false))
    }

    @Test fun `phrases match consecutive words in the address`() {
        val f = WebFilter(WebFilterConfig.DEFAULT.copy(builtInLists = setOf(BuiltInList.EN_CORE)), mapOf(BuiltInList.EN_CORE to KeywordList.parse("blue waffle")), BrowserProfiles.DEFAULT)
        assertEquals(Finding.Web(chrome, WebReason.KEYWORD), f.evaluate(page("search.example/?q=blue+waffle+pics"), false))
        assertNull(f.evaluate(page("search.example/?q=blue+sky+waffle"), false))
    }
    private val deny = { p: String, k: UrlRuleKind -> UrlRule.parse(k, p, Effect.DENY)!! }

    @Test fun `a blocked domain covers its subdomains`() {
        val f = filter(WebFilterConfig.DEFAULT.copy(urlRules = listOf(deny("bad.example", UrlRuleKind.DOMAIN))))
        assertEquals(Finding.Web(chrome, WebReason.URL_RULE), f.evaluate(page("m.bad.example/path"), darkTheme = false))
        assertNull(f.evaluate(page("notbad.example"), darkTheme = false))
    }

    @Test fun `allow rules override deny rules`() {
        val cfg = WebFilterConfig.DEFAULT.copy(urlRules = listOf(deny("example.com", UrlRuleKind.DOMAIN), UrlRule.parse(UrlRuleKind.URL_PREFIX, "example.com/docs", Effect.ALLOW)!!))
        assertNull(filter(cfg).evaluate(page("https://example.com/docs/intro"), false))
        assertIs<Finding.Web>(filter(cfg).evaluate(page("https://example.com/other"), false))
    }

    @Test fun `wildcards match across the whole address`() {
        val f = filter(WebFilterConfig.DEFAULT.copy(urlRules = listOf(deny("video.example/*?q=*", UrlRuleKind.WILDCARD))))
        assertIs<Finding.Web>(f.evaluate(page("video.example/search?q=anything"), false))
        assertNull(f.evaluate(page("video.example/home"), false))
    }

    @Test fun `keywords match whole words, prefixes and substrings, but not exceptions`() {
        val f = filter()
        assertEquals(Finding.Web(chrome, WebReason.KEYWORD), f.evaluate(page("search.example/?q=BadWord"), false))
        assertIs<Finding.Web>(f.evaluate(page("site.example/sirens-song"), false))
        assertIs<Finding.Web>(f.evaluate(page("abcxyzzydef.example"), false))
        assertNull(f.evaluate(page("site.example/sirenix"), false))
        assertNull(f.evaluate(page("site.example/badwords-are-different"), false))
    }

    @Test fun `arabic keywords match through percent-encoding and letter variants`() {
        val f = filter()
        assertIs<Finding.Web>(f.evaluate(page("search.example/?q=%D9%83%D9%84%D9%85%D8%A9"), false))
        assertIs<Finding.Web>(f.evaluate(page("search.example/?q=كَلِمَة"), false))
        assertIs<Finding.Web>(f.evaluate(page("search.example/?q=ممنـــوع"), false))
    }

    @Test fun `personal terms count, disabled lists do not`() {
        val cfg = WebFilterConfig.DEFAULT.copy(builtInLists = setOf(BuiltInList.AR_CORE), personalTerms = setOf("mytrigger"))
        assertNull(filter(cfg).evaluate(page("search.example/?q=badword"), false))
        assertIs<Finding.Web>(filter(cfg).evaluate(page("search.example/?q=MyTrigger"), false))
    }

    @Test fun `private tabs are detected from on-screen cues or a dark toolbar in light theme`() {
        assertEquals(Finding.PrivateBrowsing(chrome), filter().evaluate(page("example.org", Node(text = "Incognito")), false))
        assertEquals(Finding.PrivateBrowsing(chrome), filter().evaluate(page("example.org"), darkTheme = false, toolbarLuminance = 20f))
        assertNull(filter().evaluate(page("example.org"), darkTheme = true, toolbarLuminance = 20f))
    }

    @Test fun `any chromium fork is recognised by its address bar, cromite included`() {
        listOf("org.cromite.cromite", "com.kiwibrowser.browser", "app.vanadium.browser").forEach { pkg ->
            val tree = UiTree(PackageName.parse(pkg)!!, Node(children = listOf(Node(viewId = "$pkg:id/url_bar", text = "badword"))))
            assertEquals(Finding.Web(tree.pkg, WebReason.KEYWORD), filter().evaluate(tree, false), pkg)
        }
    }

    @Test fun `new firefox exposes its address bar as ADDRESSBAR_URL_BOX`() {
        val ff = PackageName.parse("org.mozilla.firefox")!!
        assertIs<Finding.Web>(filter().evaluate(UiTree(ff, Node(children = listOf(Node(viewId = "ADDRESSBAR_URL_BOX", text = "search.example/?q=badword")))), false))
    }

    @Test fun `isBrowser tells whether a window shows an address bar`() {
        assertEquals(true, filter().isBrowser(page("example.org")))
        assertEquals(false, filter().isBrowser(UiTree(PackageName.parse("com.other.app")!!, Node(text = "hello"))))
    }

    @Test fun `apps without a browser profile are ignored`() {
        val other = UiTree(PackageName.parse("com.other.app")!!, Node(text = "badword"))
        assertNull(filter().evaluate(other, false))
    }

    @Test fun `normalisation folds arabic forms and strips diacritics and tatweel`() {
        assertEquals("الي مدرسه", TextNormalizer.normalize("إلى مدرسة"))
        assertEquals("كلمه", TextNormalizer.normalize("كَلِمَـــة"))
        assertEquals(listOf("abc", "123", "كلمه"), TextNormalizer.tokens("ABC-123 كلمة"))
    }
}

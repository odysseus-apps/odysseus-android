package app.odysseus.domain.webfilter

import app.odysseus.core.model.BuiltInList
import app.odysseus.core.model.SiteList
import app.odysseus.core.model.Effect
import app.odysseus.core.model.Finding
import app.odysseus.core.model.UiTree
import app.odysseus.core.model.UrlRule
import app.odysseus.core.model.UrlRuleKind
import app.odysseus.core.model.WebFilterConfig
import app.odysseus.core.model.WebReason
import app.odysseus.core.model.nodes

/** Reads the browser's address and decides whether it is off the chart. Built once per config revision. */
class WebFilter(config: WebFilterConfig, lists: Map<BuiltInList, KeywordList>, private val browsers: BrowserProfiles, sites: Map<SiteList, DomainSet> = emptyMap()) {
    private val deny = config.urlRules.filter { it.effect == Effect.DENY }.map(::compile)
    private val allow = config.urlRules.filter { it.effect == Effect.ALLOW }.map(::compile)
    private val siteLists = config.siteLists.mapNotNull(sites::get)
    private val keywordLists = config.builtInLists.mapNotNull(lists::get) + KeywordList.of(config.personalTerms)

    /** True when the window shows an address bar, i.e. it is a browser. */
    fun isBrowser(tree: UiTree) = browsers.addressBar(tree.nodes()) != null

    /** True when the browser is showing a page the user explicitly allowed: such pages are not scanned at all. */
    fun isAllowed(tree: UiTree): Boolean {
        val url = browsers.addressBar(tree.nodes())?.text?.let(Address::parse) ?: return false
        return allow.any { it(url) }
    }

    fun evaluate(tree: UiTree, darkTheme: Boolean, toolbarLuminance: Float? = null): Finding? {
        val nodes = tree.nodes()
        val bar = browsers.addressBar(nodes) ?: return null
        val private = nodes.any(browsers::isPrivateCue) || (!darkTheme && toolbarLuminance != null && toolbarLuminance < DARK_TOOLBAR)
        if (private) return Finding.PrivateBrowsing(tree.pkg)
        val url = bar.text?.let(Address::parse) ?: return null
        return when {
            allow.any { it(url) } -> null
            deny.any { it(url) } -> Finding.Web(tree.pkg, WebReason.URL_RULE)
            siteLists.any { it.contains(url.host) } -> Finding.Web(tree.pkg, WebReason.SITE_LIST)
            keywordLists.any { it.matches(TextNormalizer.tokens(url.full)) } -> Finding.Web(tree.pkg, WebReason.KEYWORD)
            else -> null
        }
    }

    private fun compile(rule: UrlRule): (Address) -> Boolean = when (rule.kind) {
        UrlRuleKind.DOMAIN -> { a -> a.host == rule.pattern || a.host.endsWith("." + rule.pattern) }
        UrlRuleKind.URL_PREFIX -> { a -> a.full.startsWith(rule.pattern) }
        UrlRuleKind.WILDCARD -> rule.pattern.split('*').joinToString(".*") { Regex.escape(it) }.toRegex().let { r -> { a -> r.matches(a.full) } }
    }

    private companion object { const val DARK_TOOLBAR = 40f }
}

/** An address as shown in a URL bar, lowercased, without scheme or `www.`. */
internal data class Address(val host: String, val full: String) {
    companion object {
        fun parse(raw: String): Address? {
            val full = raw.trim().lowercase().substringAfter("://").removePrefix("www.").ifEmpty { return null }
            return Address(full.substringBefore('/').substringBefore('?').substringBefore(':'), full)
        }
    }
}

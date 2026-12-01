package app.odysseus.domain.webfilter

import app.odysseus.core.model.UiNode

/**
 * A browser is any window that shows an address bar. Recognising the bar by its view id (instead of a list of
 * browser packages) covers every Chromium fork (Cromite, Vanadium, Kiwi, Brave, Edge…) and Firefox builds at once.
 */
class BrowserProfiles(
    private val exactIds: Set<String>,
    private val idSuffixes: List<String>,
    /** Exact on-screen labels that mean a private tab. */
    val privateCues: List<String>,
    /** View ids that only exist in private mode. */
    private val privateIdSuffixes: List<String>,
) {
    fun isAddressBar(viewId: String?) = viewId != null && (viewId in exactIds || idSuffixes.any(viewId::endsWith))
    fun addressBar(nodes: List<UiNode>): UiNode? = nodes.firstOrNull { isAddressBar(it.viewId) }
    fun isPrivateCue(n: UiNode) =
        privateCues.any { n.text.equals(it, true) || n.description.equals(it, true) } || n.viewId?.let { id -> privateIdSuffixes.any(id::endsWith) } == true

    companion object {
        val DEFAULT = BrowserProfiles(
            exactIds = setOf("ADDRESSBAR_URL_BOX"),
            idSuffixes = listOf(":id/url_bar", ":id/url_field", ":id/location_bar_edit_text", ":id/omnibarTextInput",
                ":id/mozac_browser_toolbar_url_view", ":id/mozac_browser_toolbar_edit_url_view", ":id/search_box_text"),
            privateCues = listOf("Incognito", "Incognito tab", "New Incognito tab", "You've gone Incognito", "You’ve gone Incognito", "InPrivate",
                "Private", "Private tab", "Private browsing", "التصفح المتخفي", "علامة تبويب التصفح المتخفي"),
            privateIdSuffixes = listOf(":id/incognito_badge"),
        )
    }
}

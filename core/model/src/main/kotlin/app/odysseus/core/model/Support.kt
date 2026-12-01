package app.odysseus.core.model

enum class Origin(val weight: Int) { BUILTIN(1), IMPORTED(2), PERSONAL(3) }

data class Quote(
    val text: String,
    val author: String?,
    val source: String?,
    val lang: Lang,
    val themes: Set<Theme>,
    val origin: Origin,
    val collection: QuoteCollection,
) {
    init { require(text.isNotBlank()) { "quote text" }; require(themes.isNotEmpty()) { "quote themes" } }
}

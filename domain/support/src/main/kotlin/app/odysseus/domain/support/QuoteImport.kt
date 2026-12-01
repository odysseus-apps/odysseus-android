package app.odysseus.domain.support

import app.odysseus.core.model.Lang
import app.odysseus.core.model.Origin
import app.odysseus.core.model.Quote
import app.odysseus.core.model.QuoteCollection
import app.odysseus.core.model.Theme

data class ImportError(val line: Int, val reason: String)
data class ImportResult(val quotes: List<Quote>, val errors: List<ImportError>)

/** Parses user-supplied quote files once, at the boundary. */
object QuoteImport {
    private val ARABIC = Regex("[\\u0600-\\u06FF]")
    private val DASH = Regex("\\s+[—–-]\\s+")

    /** `text,author,source,lang,themes` with a header row; themes separated by `|`. */
    fun csv(source: String): ImportResult {
        val quotes = mutableListOf<Quote>(); val errors = mutableListOf<ImportError>()
        source.lines().drop(1).forEachIndexed { i, line ->
            if (line.isBlank()) return@forEachIndexed
            runCatching { row(fields(line)) }.fold(quotes::add) { errors += ImportError(i + 2, it.message ?: "invalid row") }
        }
        return ImportResult(quotes, errors)
    }

    /** One quote per line; optional ` — author` suffix; themes default to HOPE. */
    fun txt(source: String): ImportResult = ImportResult(source.lines().map(String::trim).filter(String::isNotEmpty).map { line ->
        val parts = line.split(DASH, limit = 2)
        Quote(parts[0], parts.getOrNull(1), null, langOf(parts[0]), setOf(Theme.HOPE), Origin.IMPORTED, QuoteCollection.IMPORTED)
    }, emptyList())

    fun personal(text: String, theme: Theme): Quote? = text.trim().takeIf(String::isNotEmpty)?.let {
        Quote(it, null, null, langOf(it), setOf(theme), Origin.PERSONAL, QuoteCollection.PERSONAL)
    }

    private fun row(f: List<String>): Quote {
        val text = f.getOrNull(0)?.trim().orEmpty(); require(text.isNotEmpty()) { "empty text" }
        val themes = f.getOrNull(4).orEmpty().split('|').map(String::trim).filter(String::isNotEmpty)
            .map { t -> Theme.entries.firstOrNull { it.name.equals(t, true) } ?: error("unknown theme '$t'") }.toSet().ifEmpty { setOf(Theme.HOPE) }
        val lang = when (f.getOrNull(3)?.trim()?.lowercase()) { "ar" -> Lang.AR; "en" -> Lang.EN; else -> langOf(text) }
        return Quote(text, f.getOrNull(1)?.trim()?.ifEmpty { null }, f.getOrNull(2)?.trim()?.ifEmpty { null }, lang, themes, Origin.IMPORTED, QuoteCollection.IMPORTED)
    }

    /** RFC-4180 style: commas inside double quotes, `""` for a literal quote. */
    private fun fields(line: String): List<String> {
        val out = mutableListOf<String>(); val cur = StringBuilder(); var quoted = false; var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                c == '"' && quoted && line.getOrNull(i + 1) == '"' -> { cur.append('"'); i++ }
                c == '"' -> quoted = !quoted
                c == ',' && !quoted -> { out += cur.toString(); cur.clear() }
                else -> cur.append(c)
            }
            i++
        }
        return out + cur.toString()
    }

    private fun langOf(text: String) = if (ARABIC.containsMatchIn(text)) Lang.AR else Lang.EN
}

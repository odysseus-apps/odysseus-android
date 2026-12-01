package app.odysseus.domain.webfilter

import java.net.URLDecoder
import java.text.Normalizer
import java.util.Locale

/** One normalisation for URLs, page text and every word list (EN + AR). */
object TextNormalizer {
    private val ARABIC_MARKS = Regex("[\\u064B-\\u065F\\u0670\\u0640]")
    private val TOKEN = Regex("[\\p{L}\\p{N}]+")
    private val LETTERS = mapOf('أ' to 'ا', 'إ' to 'ا', 'آ' to 'ا', 'ى' to 'ي', 'ة' to 'ه', 'ؤ' to 'و', 'ئ' to 'ي')

    fun normalize(raw: String): String {
        val decoded = runCatching { URLDecoder.decode(raw, Charsets.UTF_8) }.getOrDefault(raw)
        val folded = Normalizer.normalize(decoded, Normalizer.Form.NFKC).lowercase(Locale.ROOT).replace(ARABIC_MARKS, "")
        return buildString(folded.length) { folded.forEach { append(LETTERS[it] ?: it) } }
    }

    fun tokens(raw: String): List<String> = TOKEN.findAll(normalize(raw)).map { it.value }.toList()
}

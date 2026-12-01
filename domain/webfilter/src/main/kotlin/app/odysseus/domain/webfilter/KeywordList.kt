package app.odysseus.domain.webfilter

enum class MatchMode { WORD, PREFIX, SUBSTRING, PHRASE }
data class Term(val text: String, val mode: MatchMode)

/**
 * A parsed word list. Line syntax: `word`, `prefix*`, `*substring*`, `two words` (consecutive), `!exception`, `# comment`.
 * Exceptions are tokens that must never match (the "Scunthorpe" problem).
 */
class KeywordList private constructor(val terms: List<Term>, val exceptions: Set<String>) {
    private val words = terms.filter { it.mode == MatchMode.WORD }.mapTo(HashSet()) { it.text }
    private val prefixes = terms.filter { it.mode == MatchMode.PREFIX }.map { it.text }
    private val parts = terms.filter { it.mode == MatchMode.SUBSTRING }.map { it.text }
    private val phrases = terms.filter { it.mode == MatchMode.PHRASE }.map { it.text.split(' ') }

    fun matches(tokens: List<String>): Boolean = tokens.any { t ->
        t !in exceptions && (t in words || prefixes.any(t::startsWith) || parts.any(t::contains))
    } || phrases.any { p -> tokens.windowed(p.size).any { it == p } }

    companion object {
        fun parse(source: String): KeywordList {
            val terms = mutableListOf<Term>(); val exceptions = HashSet<String>()
            source.lineSequence().map(String::trim).filter { it.isNotEmpty() && !it.startsWith("#") }.forEach { line ->
                when {
                    line.startsWith("!") -> exceptions += TextNormalizer.normalize(line.drop(1))
                    line.startsWith("*") && line.endsWith("*") && line.length > 2 -> terms += Term(TextNormalizer.normalize(line.trim('*')), MatchMode.SUBSTRING)
                    ' ' in line.trim('*') -> terms += Term(TextNormalizer.tokens(line).joinToString(" "), MatchMode.PHRASE)
                    line.endsWith("*") -> terms += Term(TextNormalizer.normalize(line.trimEnd('*')), MatchMode.PREFIX)
                    else -> terms += Term(TextNormalizer.normalize(line), MatchMode.WORD)
                }
            }
            return KeywordList(terms.filter { it.text.isNotEmpty() }, exceptions)
        }

        fun of(words: Collection<String>) = parse(words.joinToString("\n"))
    }
}

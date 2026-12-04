package app.odysseus.domain.partner

/** What a link, a pasted message or a bare key means. */
sealed interface Incoming {
    data class Pair(val token: String) : Incoming
    data class Untie(val code: String) : Incoming
    data object None : Incoming
}

/**
 * Reads the pairing and untie links (the shared https form, the odysseus:// form) and bare keys or codes. Strict about
 * hosts and shape: a look-alike host or an extra path is ignored. Parsing never acts on anything.
 */
object DeepLinkParser {
    const val TOKEN_LENGTH = 144
    private const val HOST = "odysseus-apps\\.github\\.io"
    private const val TOKEN = "[A-Za-z0-9_-]{$TOKEN_LENGTH}"
    private val web = Regex("""https://$HOST/([pu])#([A-Za-z0-9_-]+)""")
    private val app = Regex("""odysseus://(pair|untie)/([A-Za-z0-9_-]+)""", RegexOption.IGNORE_CASE)
    private val bareToken = Regex("(?<![A-Za-z0-9_-])$TOKEN(?![A-Za-z0-9_-])")
    private val bareCode = Regex("(?<![0-9])[0-9]{6}(?![0-9])")

    /** A link that arrives as the app's own intent: the whole string must be one link. */
    fun parseLink(raw: String): Incoming {
        val s = raw.trim()
        web.matchEntire(s)?.let { return build(it.groupValues[1] == "p", it.groupValues[2]) }
        app.matchEntire(s)?.let { return build(it.groupValues[1].lowercase() == "pair", it.groupValues[2]) }
        return Incoming.None
    }

    /** Pasted text: a whole message, a link, or just the key or code. */
    fun parseText(raw: String): Incoming {
        val s = normalizeDigits(raw)
        web.find(s)?.let { build(it.groupValues[1] == "p", it.groupValues[2]).takeIf { r -> r != Incoming.None }?.let { r -> return r } }
        app.find(s)?.let { build(it.groupValues[1].lowercase() == "pair", it.groupValues[2]).takeIf { r -> r != Incoming.None }?.let { r -> return r } }
        bareToken.find(s)?.let { return Incoming.Pair(it.value) }
        bareCode.find(s)?.let { return Incoming.Untie(it.value) }
        return Incoming.None
    }

    private fun build(pair: Boolean, payload: String): Incoming =
        if (pair) (if (payload.length == TOKEN_LENGTH) Incoming.Pair(payload) else Incoming.None)
        else (if (payload.length == 6 && payload.all { it in '0'..'9' }) Incoming.Untie(payload) else Incoming.None)

    /** Arabic-Indic (٠-٩) and Persian (۰-۹) digits become ASCII, so a code typed on an Arabic keyboard works. */
    fun normalizeDigits(s: String): String = buildString {
        for (c in s) append(when (c) { in '٠'..'٩' -> '0' + (c - '٠'); in '۰'..'۹' -> '0' + (c - '۰'); else -> c })
    }
}

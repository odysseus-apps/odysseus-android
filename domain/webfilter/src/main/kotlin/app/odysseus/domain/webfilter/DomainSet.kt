package app.odysseus.domain.webfilter

/**
 * A large site list (tens of thousands of domains) kept small in memory: one sorted 64-bit hash per domain
 * (~8 bytes each instead of a String). A listed domain also covers its subdomains.
 * Accepts hosts-file lines (`0.0.0.0 example.com`) and plain lines (`example.com`); `#` starts a comment.
 */
class DomainSet private constructor(private val hashes: LongArray) {
    val size get() = hashes.size

    fun contains(host: String): Boolean {
        var h = host.lowercase().trimEnd('.').removePrefix("www.")
        while ('.' in h) {
            if (hashes.binarySearch(hash(h)) >= 0) return true
            h = h.substringAfter('.')
        }
        return false
    }

    companion object {
        val EMPTY = DomainSet(LongArray(0))

        fun parse(source: String): DomainSet {
            val out = ArrayList<Long>()
            source.lineSequence().forEach { raw ->
                val parts = raw.substringBefore('#').trim().split(WHITESPACE).filter(String::isNotEmpty)
                val domain = when {
                    parts.isEmpty() -> null
                    parts.size >= 2 && parts[0] in SINK_ADDRESSES -> parts[1]
                    else -> parts[0]
                }?.lowercase()?.trimEnd('.')?.removePrefix("www.")
                if (domain != null && '.' in domain && !domain.all { it.isDigit() || it == '.' }) out += hash(domain)
            }
            return DomainSet(out.toLongArray().also { it.sort() }.distinct().toLongArray())
        }

        /** FNV-1a 64: stable across runs and devices; collisions at this size are negligible. */
        private fun hash(s: String): Long {
            var h = -0x340d631b7bdddcdbL
            for (c in s) { h = h xor c.code.toLong(); h *= 0x100000001b3L }
            return h
        }

        private val WHITESPACE = Regex("\\s+")
        private val SINK_ADDRESSES = setOf("0.0.0.0", "127.0.0.1", "::", "::1")
    }
}

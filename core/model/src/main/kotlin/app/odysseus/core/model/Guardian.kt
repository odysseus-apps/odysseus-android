package app.odysseus.core.model

/** One person this phone guards: the shared secret and the PIN check. The PIN itself is never kept. */
class GuardianEntry(val id: String, val name: String, val secret: ByteArray, val pin: PinCredential, val createdAtMs: Long) {
    override fun equals(other: Any?) = other is GuardianEntry && id == other.id && name == other.name && secret.contentEquals(other.secret) && pin == other.pin && createdAtMs == other.createdAtMs
    override fun hashCode() = id.hashCode()
}

/** Everyone this phone guards. Works on any phone: no permission, independent of the phone's own protection. */
data class GuardianBook(val entries: List<GuardianEntry> = emptyList()) {
    companion object { val EMPTY = GuardianBook() }
}

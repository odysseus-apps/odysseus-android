package app.odysseus.domain.partner

import app.odysseus.core.model.PinCredential
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** What a pairing key carries: the shared secret and the PIN check (salted hash), never the PIN. */
class PairingContent(val secret: ByteArray, val pin: PinCredential)

/**
 * The one string the partner sends. A fixed 80-byte block (version, flags, secret, PIN salt, rounds, PIN hash, padding)
 * sealed with AES-256-GCM into 108 bytes and written as 144 URL-safe characters, with nothing readable in it.
 *
 * The sealing key is fixed in the (open source) app, so this hides what the key is, it does not keep a secret from someone
 * who reads the code. The key is still as sensitive as the shared secret it carries.
 */
object PairingToken {
    private const val VERSION = 1
    private const val PLAIN = 80
    private const val NONCE = 12
    private const val TAG_BITS = 128
    const val SECRET_BYTES = 20
    private val key: SecretKeySpec by lazy { SecretKeySpec(hkdf("odysseus.partner.token.v1".toByteArray(), "odysseus".toByteArray(), "aes-256-gcm".toByteArray(), 32), "AES") }

    fun seal(content: PairingContent, random: SecureRandom = SecureRandom()): String {
        require(content.secret.size == SECRET_BYTES && content.pin.salt.size == 16 && content.pin.hash.size == 32)
        val plain = ByteArray(PLAIN).also(random::nextBytes) // padding stays random
        plain[0] = VERSION.toByte(); plain[1] = 0
        content.secret.copyInto(plain, 2)
        content.pin.salt.copyInto(plain, 22)
        for (i in 0 until 4) plain[38 + i] = (content.pin.iterations ushr (24 - 8 * i)).toByte()
        content.pin.hash.copyInto(plain, 42)
        val nonce = ByteArray(NONCE).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, nonce)) }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(nonce + cipher.doFinal(plain))
    }

    /** Null for anything that is not a well-formed, untampered key of a known version. */
    fun open(token: String): PairingContent? = try {
        val raw = Base64.getUrlDecoder().decode(token.trim())
        if (raw.size != NONCE + PLAIN + TAG_BITS / 8) null else {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, raw.copyOfRange(0, NONCE))) }
            val p = cipher.doFinal(raw, NONCE, raw.size - NONCE)
            if (p[0].toInt() != VERSION) null else {
                val rounds = (0 until 4).fold(0) { acc, i -> (acc shl 8) or (p[38 + i].toInt() and 0xFF) }
                if (rounds < 1) null else PairingContent(p.copyOfRange(2, 22), PinCredential(p.copyOfRange(42, 74), p.copyOfRange(22, 38), rounds))
            }
        }
    } catch (e: Exception) { null }

    /** HKDF-SHA256 (RFC 5869). */
    private fun hkdf(ikm: ByteArray, salt: ByteArray, info: ByteArray, length: Int): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(salt, "HmacSHA256")); val prk = mac.doFinal(ikm)
        mac.init(SecretKeySpec(prk, "HmacSHA256"))
        val out = java.io.ByteArrayOutputStream(); var block = ByteArray(0); var i = 1
        while (out.size() < length) { mac.update(block); mac.update(info); mac.update(i.toByte()); block = mac.doFinal(); out.write(block); i++ }
        return out.toByteArray().copyOf(length)
    }
}

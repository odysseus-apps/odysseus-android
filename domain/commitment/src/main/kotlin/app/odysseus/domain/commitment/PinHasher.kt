package app.odysseus.domain.commitment

import app.odysseus.core.model.PinCredential
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** PBKDF2-HMAC-SHA256 with a random 16-byte salt. Only the hash is ever stored. */
class PinHasher(private val iterations: Int = 210_000, private val random: SecureRandom = SecureRandom()) {
    fun hash(pin: String): PinCredential {
        val salt = ByteArray(16).also(random::nextBytes)
        return PinCredential(derive(pin, salt, iterations), salt, iterations)
    }

    fun verify(pin: String, credential: PinCredential): Boolean =
        MessageDigest.isEqual(derive(pin, credential.salt, credential.iterations), credential.hash)

    private fun derive(pin: String, salt: ByteArray, rounds: Int): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(pin.toCharArray(), salt, rounds, 256)).encoded
}

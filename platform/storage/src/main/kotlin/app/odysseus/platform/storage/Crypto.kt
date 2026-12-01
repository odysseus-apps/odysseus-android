package app.odysseus.platform.storage

import android.content.Context
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeyTemplates
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.integration.android.AndroidKeysetManager
import java.io.File
import java.security.SecureRandom

/** AES-256-GCM keyset wrapped by an Android Keystore master key. Nothing leaves the device. */
object Crypto {
    fun aead(context: Context): Aead {
        AeadConfig.register()
        return AndroidKeysetManager.Builder()
            .withSharedPref(context, "odysseus_keyset", "odysseus_crypto")
            .withKeyTemplate(KeyTemplates.get("AES256_GCM"))
            .withMasterKeyUri("android-keystore://odysseus_master")
            .build().keysetHandle.getPrimitive(Aead::class.java)
    }

    /** Random SQLCipher passphrase, created once and stored encrypted. Idempotent. */
    fun databasePassphrase(context: Context, aead: Aead): ByteArray {
        val file = File(context.noBackupFilesDir, "db.key")
        if (file.exists()) return aead.decrypt(file.readBytes(), AD)
        val key = ByteArray(32).also(SecureRandom()::nextBytes)
        file.writeBytes(aead.encrypt(key, AD))
        return key
    }

    private val AD = "odysseus-db".encodeToByteArray()
}

package app.odysseus.platform.storage

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import app.odysseus.core.model.StateStore
import com.google.crypto.tink.Aead
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.GeneralSecurityException

internal val JSON = Json { ignoreUnknownKeys = true; encodeDefaults = true }

/** DataStore of a serializable DTO, encrypted with Tink; mapped to a domain type at the boundary. */
class EncryptedStore<D, T>(
    context: Context, name: String, aead: Aead, serializer: KSerializer<D>,
    private val default: T, private val toDomain: (D) -> T, private val toDto: (T) -> D,
) : StateStore<T> {
    private val store: DataStore<D> = DataStoreFactory.create(
        serializer = Codec(aead, serializer, toDto(default), name.encodeToByteArray()),
        corruptionHandler = ReplaceFileCorruptionHandler { toDto(default) },
        produceFile = { File(context.noBackupFilesDir, "$name.bin") },
    )
    override val flow: Flow<T> = kotlinx.coroutines.flow.flow { store.data.collect { emit(toDomain(it)) } }
    override suspend fun get(): T = toDomain(store.data.first())
    override suspend fun update(transform: (T) -> T): T = toDomain(store.updateData { toDto(transform(toDomain(it))) })

    private class Codec<D>(private val aead: Aead, private val ser: KSerializer<D>, override val defaultValue: D, private val ad: ByteArray) : Serializer<D> {
        override suspend fun readFrom(input: InputStream): D {
            val bytes = input.readBytes()
            if (bytes.isEmpty()) return defaultValue
            return try { JSON.decodeFromString(ser, aead.decrypt(bytes, ad).decodeToString()) }
            catch (e: GeneralSecurityException) { throw CorruptionException("undecryptable", e) }
            catch (e: kotlinx.serialization.SerializationException) { throw CorruptionException("unreadable", e) }
        }
        override suspend fun writeTo(t: D, output: OutputStream) = output.write(aead.encrypt(JSON.encodeToString(ser, t).encodeToByteArray(), ad))
    }
}

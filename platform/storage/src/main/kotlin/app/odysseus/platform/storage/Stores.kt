package app.odysseus.platform.storage

import android.content.Context
import app.odysseus.core.model.ActivityLog
import app.odysseus.core.model.Commitment
import app.odysseus.core.model.GuardianBook
import app.odysseus.core.model.ProtectionConfig
import app.odysseus.core.model.QuoteRepository
import app.odysseus.core.model.StateStore
import app.odysseus.domain.enforcement.EnforcementState
import com.google.crypto.tink.Aead
import java.time.LocalDate

/** The storage boundary: callers get ports only; DTOs, serializers and Room stay inside this module. */
class Stores(private val context: Context) {
    private val aead: Aead by lazy { Crypto.aead(context) }
    private val db by lazy { OdysseusDatabase.open(context, Crypto.databasePassphrase(context, aead)) }

    fun config(): StateStore<ProtectionConfig> =
        EncryptedStore(context, "config", aead, ConfigDto.serializer(), ProtectionConfig.DEFAULT, ConfigMapper::toDomain, ConfigMapper::toDto)

    fun commitment(): StateStore<Commitment> =
        EncryptedStore(context, "commitment", aead, CommitmentDto.serializer(), Commitment.INITIAL, CommitmentMapper::toDomain, CommitmentMapper::toDto)

    fun guardian(): StateStore<GuardianBook> =
        EncryptedStore(context, "guardian", aead, GuardianDto.serializer(), GuardianBook.EMPTY, GuardianMapper::toDomain, GuardianMapper::toDto)

    fun enforcement(): StateStore<EnforcementState> =
        EncryptedStore(context, "enforcement", aead, EnforcementDto.serializer(), EnforcementState.empty(LocalDate.now()), EnforcementMapper::toDomain, EnforcementMapper::toDto)

    fun quotes(): QuoteRepository = RoomQuotes(db.quotes())
    fun activity(): ActivityLog = RoomActivityLog(db.activity())
}

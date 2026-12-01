package app.odysseus.platform.storage

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import app.odysseus.core.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Entity(tableName = "quotes")
data class QuoteRow(@PrimaryKey(autoGenerate = true) val id: Long = 0, val text: String, val author: String?, val source: String?,
                    val lang: String, val themes: String, val origin: String, val collection: String)

@Entity(tableName = "activity")
data class ActivityRow(@PrimaryKey(autoGenerate = true) val id: Long = 0, val type: String, val pkg: String?, val at: Long)

@Dao interface QuoteDao {
    @Query("SELECT * FROM quotes") fun all(): Flow<List<QuoteRow>>
    @Insert suspend fun insert(rows: List<QuoteRow>)
    @Query("DELETE FROM quotes WHERE text = :text AND origin = :origin") suspend fun delete(text: String, origin: String)
}

@Dao interface ActivityDao {
    @Insert suspend fun insert(row: ActivityRow)
    @Query("SELECT * FROM activity WHERE at >= :since ORDER BY at") fun since(since: Long): Flow<List<ActivityRow>>
}

@Database(entities = [QuoteRow::class, ActivityRow::class], version = 1, exportSchema = false)
abstract class OdysseusDatabase : RoomDatabase() {
    abstract fun quotes(): QuoteDao
    abstract fun activity(): ActivityDao

    companion object {
        /** Whole database encrypted with SQLCipher (I3). */
        fun open(context: Context, passphrase: ByteArray): OdysseusDatabase {
            System.loadLibrary("sqlcipher")
            return Room.databaseBuilder(context, OdysseusDatabase::class.java, "odysseus.db")
                .openHelperFactory(SupportOpenHelperFactory(passphrase)).build()
        }
    }
}

class RoomQuotes(private val dao: QuoteDao) : QuoteRepository {
    override val quotes: Flow<List<Quote>> = dao.all().map { rows -> rows.mapNotNull(::toQuote) }
    override suspend fun add(quotes: List<Quote>) = dao.insert(quotes.map { QuoteRow(0, it.text, it.author, it.source, it.lang.name, it.themes.joinToString("|") { t -> t.name }, it.origin.name, it.collection.name) })
    override suspend fun remove(quote: Quote) = dao.delete(quote.text, quote.origin.name)

    private fun toQuote(r: QuoteRow): Quote? = runCatching {
        Quote(r.text, r.author, r.source, Lang.valueOf(r.lang), r.themes.split('|').map(Theme::valueOf).toSet(), Origin.valueOf(r.origin), QuoteCollection.valueOf(r.collection))
    }.getOrNull()
}

class RoomActivityLog(private val dao: ActivityDao) : ActivityLog {
    override suspend fun append(event: ActivityEvent) = dao.insert(ActivityRow(0, event.type.name, event.pkg?.value, event.atEpochMillis))
    override fun since(epochMillis: Long): Flow<List<ActivityEvent>> = dao.since(epochMillis).map { rows ->
        rows.mapNotNull { r -> runCatching { ActivityEvent(ActivityType.valueOf(r.type), r.pkg?.let(PackageName::parse), r.at) }.getOrNull() }
    }
}

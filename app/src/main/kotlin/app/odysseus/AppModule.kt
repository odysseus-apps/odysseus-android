package app.odysseus

import android.content.ComponentName
import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import app.odysseus.core.model.*
import app.odysseus.domain.commitment.PinHasher
import app.odysseus.domain.enforcement.EnforcementState
import app.odysseus.domain.enforcement.UntieClearsPenalties
import app.odysseus.domain.runtime.RuntimeAssets
import app.odysseus.domain.runtime.RuntimeClock
import app.odysseus.domain.runtime.RuntimeStores
import app.odysseus.domain.support.QuoteImport
import app.odysseus.domain.webfilter.BrowserProfiles
import app.odysseus.domain.webfilter.DomainSet
import app.odysseus.domain.webfilter.KeywordList
import app.odysseus.platform.device.AndroidClock
import app.odysseus.platform.device.AppCatalog
import app.odysseus.platform.device.DeviceStatus
import app.odysseus.platform.device.PrivateDnsController
import app.odysseus.platform.monitor.MonitorDependencies
import app.odysseus.platform.monitor.MonitorService
import app.odysseus.platform.storage.Stores
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides @Singleton fun stores(@ApplicationContext c: Context) = Stores(c)
    @Provides @Singleton fun config(s: Stores): StateStore<ProtectionConfig> = s.config()
    /** Every writer of the commitment goes through this store, so untying (or turning off) always clears penalties. */
    @Provides @Singleton fun commitment(s: Stores, enforcement: StateStore<EnforcementState>): StateStore<Commitment> =
        UntieClearsPenalties(s.commitment(), enforcement, LocalDate::now)
    @Provides @Singleton fun guardian(s: Stores): StateStore<GuardianBook> = s.guardian()
    @Provides @Singleton fun enforcement(s: Stores): StateStore<EnforcementState> = s.enforcement()
    @Provides @Singleton fun quotes(s: Stores): QuoteRepository = s.quotes()
    @Provides @Singleton fun activity(s: Stores): ActivityLog = s.activity()

    @Provides @Singleton fun hasher() = PinHasher()
    @Provides @Singleton fun clock(@ApplicationContext c: Context) = AndroidClock(c)
    @Provides @Singleton fun status(@ApplicationContext c: Context) = DeviceStatus(c, ComponentName(c, MonitorService::class.java))
    @Provides @Singleton fun catalog(@ApplicationContext c: Context) = AppCatalog(c)
    @Provides @Singleton fun dns(@ApplicationContext c: Context) = PrivateDnsController(c)

    /** Shipped data, parsed once. Asset problems are caught by ShippedAssetsTest at build time. */
    @Provides @Singleton fun assets(@ApplicationContext c: Context): RuntimeAssets {
        fun read(path: String) = c.assets.open(path).bufferedReader().use { it.readText() }
        val rules = c.assets.list("guards").orEmpty().sorted().joinToString("\n") { read("guards/$it") }
        val lists = mapOf(BuiltInList.EN_CORE to "en_core", BuiltInList.AR_CORE to "ar_core", BuiltInList.AR_DIALECT to "ar_dialect")
            .mapValues { (_, f) -> KeywordList.parse(read("lists/$f.txt")) }
        val quotes = mapOf(QuoteCollection.ENGLISH to "english", QuoteCollection.ARABIC to "arabic", QuoteCollection.ISLAMIC to "islamic")
            .flatMap { (col, f) -> QuoteImport.csv(read("quotes/$f.csv")).quotes.map { it.copy(origin = Origin.BUILTIN, collection = col) } }
        val sites = mapOf(SiteList.ADULT to "adult", SiteList.GAMBLING to "gambling", SiteList.SOCIAL to "social")
            .mapValues { (_, f) -> DomainSet.parse(read("sites/$f.txt")) }
        return RuntimeAssets(rules, lists, BrowserProfiles.DEFAULT, quotes, sites)
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class MonitorBindings {
    @Binds abstract fun monitorDependencies(impl: AppMonitorDependencies): MonitorDependencies
}

class AppMonitorDependencies @Inject constructor(
    @ApplicationContext private val context: Context,
    private val config: StateStore<ProtectionConfig>,
    override val commitment: StateStore<Commitment>,
    enforcement: StateStore<EnforcementState>,
    log: ActivityLog,
    private val quotes: QuoteRepository,
    override val assets: RuntimeAssets,
    androidClock: AndroidClock,
) : MonitorDependencies {
    override val stores = RuntimeStores(config, commitment, enforcement, log)
    override val clock = RuntimeClock(now = androidClock::now, today = LocalDate::now, epochMillis = System::currentTimeMillis)
    override suspend fun userQuotes(): List<Quote> = quotes.quotes.first()
    override suspend fun journalApp(): PackageName? = config.get().apps.journal
    override suspend fun appLanguage(): String = AppCompatDelegate.getApplicationLocales().toLanguageTags().substringBefore(',')
}

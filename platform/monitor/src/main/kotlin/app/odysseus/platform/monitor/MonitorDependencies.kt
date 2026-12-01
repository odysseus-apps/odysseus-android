package app.odysseus.platform.monitor

import app.odysseus.core.model.Commitment
import app.odysseus.core.model.PackageName
import app.odysseus.core.model.Quote
import app.odysseus.core.model.StateStore
import app.odysseus.domain.runtime.RuntimeAssets
import app.odysseus.domain.runtime.RuntimeClock
import app.odysseus.domain.runtime.RuntimeStores

/** What the accessibility service needs from the app. Implemented and bound with Hilt in :app. */
interface MonitorDependencies {
    val stores: RuntimeStores
    val commitment: StateStore<Commitment>
    val assets: RuntimeAssets
    val clock: RuntimeClock
    suspend fun userQuotes(): List<Quote>
    suspend fun journalApp(): PackageName?
    /** The app language tag chosen by the user ("en", "ar"), or "" for the system language. */
    suspend fun appLanguage(): String
}

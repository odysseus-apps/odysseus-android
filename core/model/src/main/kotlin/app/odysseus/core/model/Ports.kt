package app.odysseus.core.model

import kotlinx.coroutines.flow.Flow

/** Persistent state with exactly one writer: [update] is atomic and serialised. */
interface StateStore<T> {
    val flow: Flow<T>
    suspend fun get(): T
    suspend fun update(transform: (T) -> T): T
}

interface QuoteRepository {
    val quotes: Flow<List<Quote>>
    suspend fun add(quotes: List<Quote>)
    suspend fun remove(quote: Quote)
}

interface ActivityLog {
    suspend fun append(event: ActivityEvent)
    fun since(epochMillis: Long): Flow<List<ActivityEvent>>
}

package app.odysseus.domain.enforcement

import app.odysseus.core.model.Commitment
import app.odysseus.core.model.StateStore
import java.time.LocalDate

/**
 * The commitment store, with one rule added: every switch between tied and untied (either direction) clears all
 * penalties — strikes, paused apps, private-tab and hidden-screen memory — so no session inherits the last one's.
 * Every writer (session end, partner PIN, tying) goes through this store, so the rule lives in one place.
 */
class UntieClearsPenalties(
    private val commitment: StateStore<Commitment>,
    private val enforcement: StateStore<EnforcementState>,
    private val today: () -> LocalDate,
) : StateStore<Commitment> by commitment {
    override suspend fun update(transform: (Commitment) -> Commitment): Commitment {
        var wasBound: Boolean? = null
        val after = commitment.update { old -> wasBound = old.isBound; transform(old) }
        if (wasBound != null && wasBound != after.isBound) enforcement.update { EnforcementState.empty(today()) }
        return after
    }
}

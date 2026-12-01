package app.odysseus.domain.policy

import app.odysseus.core.model.ProtectionConfig

sealed interface GateResult {
    data class Applied(val config: ProtectionConfig) : GateResult
    data object UnlockRequired : GateResult
}

/** The single writer of ProtectionConfig: tighten freely, relax only when not bound. */
object PolicyGate {
    fun apply(current: ProtectionConfig, proposed: ProtectionConfig, bound: Boolean): GateResult {
        val candidate = proposed.copy(revision = current.revision)
        if (candidate == current) return GateResult.Applied(current)
        if (bound && Relaxation.classify(current, candidate) == ChangeClass.RELAX) return GateResult.UnlockRequired
        return GateResult.Applied(candidate.copy(revision = current.revision + 1))
    }
}

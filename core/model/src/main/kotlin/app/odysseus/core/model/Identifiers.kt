package app.odysseus.core.model

/** An Android application id. Only [parse] can create one, so every instance is valid. */
@JvmInline
value class PackageName private constructor(val value: String) {
    companion object {
        private val RULE = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+$")
        /** The framework package; it owns system dialogs such as the safe-mode prompt. */
        private const val FRAMEWORK = "android"
        fun parse(raw: String): PackageName? = raw.trim().takeIf { RULE.matches(it) || it == FRAMEWORK }?.let(::PackageName)
    }
}

/** A DNS hostname (lowercase, no scheme, no spaces). */
@JvmInline
value class Hostname private constructor(val value: String) {
    companion object {
        private val RULE = Regex("^(?=.{1,253}$)([a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?)(\\.[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?)+$")
        fun parse(raw: String): Hostname? = raw.trim().lowercase().takeIf(RULE::matches)?.let(::Hostname)
    }
}

/** Point on the monotonic clock (`SystemClock.elapsedRealtime`), only comparable within one [BootId]. */
@JvmInline value class MonoInstant(val millis: Long)

/** Identity of one boot session; elapsed time never carries across boots. */
@JvmInline value class BootId(val value: String)

/** Identifier of a guard rule, e.g. `a11y-own-page`. */
@JvmInline value class RuleId(val value: String)

/** The only notion of "now" the domain uses: monotonic time inside one boot. */
data class Clock(val now: MonoInstant, val boot: BootId)

package app.odysseus.core.model

import kotlin.time.Duration

enum class WebReason { URL_RULE, SITE_LIST, KEYWORD }

/** Something a detector saw on screen. Never carries the image, the URL, or the matched word. */
sealed interface Finding {
    val pkg: PackageName
    data class Visual(override val pkg: PackageName, val category: DetectionCategory, val score: Float) : Finding
    data class Web(override val pkg: PackageName, val reason: WebReason) : Finding
    data class PrivateBrowsing(override val pkg: PackageName) : Finding
    data class Unobservable(override val pkg: PackageName) : Finding
}

enum class Moment { WARNING, SUSPENSION, TAMPER, PRIVATE_TAB, UNOBSERVABLE, CALM }

/** What enforcement shows. The presenter maps each to a screen; the domain never draws. */
sealed interface Intervention {
    val moment: Moment
    data class Warning(val step: Int, val of: Int) : Intervention { override val moment = Moment.WARNING }
    data class Suspended(val pkg: PackageName, val remaining: Duration) : Intervention { override val moment = Moment.SUSPENSION }
    data class AppBlocked(val pkg: PackageName) : Intervention { override val moment = Moment.SUSPENSION }
    data class PrivateTabWarning(val pkg: PackageName) : Intervention { override val moment = Moment.PRIVATE_TAB }
    data class Countdown(val seconds: Int) : Intervention { override val moment = Moment.UNOBSERVABLE }
    /** An attempt to switch Odysseus off was stopped; Settings is paused like an app for [remaining]. */
    data class TamperBlocked(val remaining: Duration) : Intervention { override val moment = Moment.TAMPER }
}

enum class ActivityType { VISUAL, WEB, PRIVATE_TAB, UNOBSERVABLE, SUSPENSION, TAMPER, UNLOCK_REQUEST, UNLOCK, BREATH }

/** Privacy by construction: type, optional package, wall-clock time. Nothing else. */
data class ActivityEvent(val type: ActivityType, val pkg: PackageName?, val atEpochMillis: Long)

package app.odysseus.domain.runtime

import app.odysseus.core.model.*
import app.odysseus.domain.detection.Scores
import app.odysseus.domain.enforcement.EnforcementState
import app.odysseus.domain.webfilter.BrowserProfiles
import app.odysseus.domain.webfilter.KeywordList
import java.time.LocalDate

/** Global actions the accessibility service can perform. */
interface DeviceActions {
    fun back()
    fun home()
    fun click(node: UiNode): Boolean
    fun isDarkTheme(): Boolean
}

/** Shows interventions (the overlay). */
interface Presenter {
    fun show(intervention: Intervention, quote: Quote?)
    fun dismiss()
}

sealed interface VisionResult {
    /**
     * Classifier scores per crop, the browser toolbar's luminance when an address bar was given, and the share of
     * pure-black pixels in the app area (a FLAG_SECURE window renders black in a display screenshot).
     */
    data class Frames(val crops: List<Scores>, val toolbarLuminance: Float?, val blackFraction: Float) : VisionResult
    /** The window refused the screenshot (FLAG_SECURE), reported directly by Android 14+. */
    data object Unobservable : VisionResult
    data class Unavailable(val reason: String) : VisionResult
}

/** Screenshot + classifier. */
fun interface Vision { suspend fun look(root: UiNode, urlBar: UiNode?): VisionResult }

/** One accessibility event, already copied off the binder thread. */
/**
 * [isSystemSurface]: the launcher / recents, lock screen, notification shade, quick settings, always-on display.
 * They are often black or uncapturable by design, so they are never scanned and never counted as hidden screens.
 */
data class ScreenEvent(val tree: UiTree, val newWindow: Boolean, val isKeyboard: Boolean, val inCall: Boolean, val isSystemSurface: Boolean = false)

data class RuntimeStores(
    val config: StateStore<ProtectionConfig>,
    val commitment: StateStore<Commitment>,
    val enforcement: StateStore<EnforcementState>,
    val log: ActivityLog,
)

/** Data files shipped in the APK, parsed once at the boundary. */
data class RuntimeAssets(val guardRules: String, val lists: Map<BuiltInList, KeywordList>, val browsers: BrowserProfiles, val builtInQuotes: List<Quote>,
                         val sites: Map<app.odysseus.core.model.SiteList, app.odysseus.domain.webfilter.DomainSet> = emptyMap())

data class RuntimeClock(val now: () -> Clock, val today: () -> LocalDate, val epochMillis: () -> Long)

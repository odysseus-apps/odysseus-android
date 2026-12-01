package app.odysseus.platform.monitor

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import java.util.Locale
import android.content.res.Configuration
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityNodeInfo
import app.odysseus.core.model.Intervention
import app.odysseus.core.model.PackageName
import app.odysseus.core.model.Quote
import app.odysseus.core.model.UiNode
import app.odysseus.domain.runtime.DeviceActions
import app.odysseus.domain.runtime.Presenter
import app.odysseus.domain.runtime.Vision
import app.odysseus.domain.runtime.VisionResult
import app.odysseus.feature.intervention.InterventionActions
import app.odysseus.feature.intervention.InterventionScreen
import app.odysseus.platform.capture.Capture
import app.odysseus.platform.capture.Crops
import app.odysseus.platform.capture.ScreenCapture
import app.odysseus.platform.ml.Classifier
import app.odysseus.platform.overlay.OverlayPresenter
import kotlinx.coroutines.withContext
import kotlin.coroutines.CoroutineContext

class ServiceActions(private val service: AccessibilityService) : DeviceActions {
    override fun back() { service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK) }
    override fun home() { service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME) }
    override fun click(node: UiNode) = (node as? NodeAdapter)?.info?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
    override fun isDarkTheme() = service.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
}

/** Shows interventions in the accessibility overlay. Called from the monitor thread; draws on the main thread. */
class OverlayAdapter(
    private val service: AccessibilityService, private val overlay: OverlayPresenter,
    private val journal: () -> PackageName?, private val language: () -> String,
) : Presenter {
    private val main = Handler(Looper.getMainLooper())
    private var localized: Pair<String, Context>? = null

    /** The service context in the app's chosen language (the overlay is not an activity, so it is not localised for us). */
    private fun contextFor(tag: String): Context = localized?.takeIf { it.first == tag }?.second
        ?: (if (tag.isEmpty()) service else service.createConfigurationContext(Configuration(service.resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) }))
            .also { localized = tag to it }

    override fun show(intervention: Intervention, quote: Quote?) {
        val journalPkg = journal(); val ctx = contextFor(language())
        val ar = ctx.resources.configuration.locales[0].language == "ar"
        main.post {
            val actions = InterventionActions(
                back = { dismissNow(); service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK) },
                home = { dismissNow(); service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME) },
                journal = journalPkg?.let { pkg -> { dismissNow(); openJournal(pkg) } },
            )
            overlay.show(ctx) { InterventionScreen(intervention, quote, ar, actions) }
        }
    }

    override fun dismiss() { main.post(::dismissNow) }
    private fun dismissNow() = overlay.dismiss()

    private fun openJournal(pkg: PackageName) {
        service.packageManager.getLaunchIntentForPackage(pkg.value)?.let { service.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}

/** Screenshot → three crops → classifier, all on the single vision thread. Nothing touches disk. */
class ScreenVision(private val capture: ScreenCapture, private val classifier: Classifier, private val visionThread: CoroutineContext) : Vision {
    override suspend fun look(root: UiNode, urlBar: UiNode?): VisionResult = withContext(visionThread) {
        if (classifier is Classifier.Unavailable) return@withContext VisionResult.Unavailable(classifier.reason)
        val window = (root as? NodeAdapter)?.info?.window
        val c = if (Build.VERSION.SDK_INT >= 34 && window != null) capture.captureWindow(window.id) else capture.capture()
        when (c) {
            Capture.Unobservable -> VisionResult.Unobservable
            is Capture.Failed -> VisionResult.Unavailable("screenshot failed (${c.code})")
            is Capture.Frame -> try {
                val origin = if (Build.VERSION.SDK_INT >= 34 && window != null) Rect().also(window::getBoundsInScreen) else Rect()
                val scores = Crops.of(c.bitmap, Classifier.SIZE).map { crop -> (classifier as Classifier.Ready).classify(crop).also { crop.recycle() } }
                val toolbar = (urlBar as? NodeAdapter)?.boundsInScreen()?.let { b -> Rect(0, b.top - origin.top, c.bitmap.width, b.bottom - origin.top) }
                VisionResult.Frames(scores, toolbar?.let { Crops.luminance(c.bitmap, it) }, Crops.blackFraction(c.bitmap))
            } finally { c.bitmap.recycle() }
        }
    }
}

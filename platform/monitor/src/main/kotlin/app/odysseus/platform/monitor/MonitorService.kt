package app.odysseus.platform.monitor

import android.accessibilityservice.AccessibilityService
import android.media.AudioManager
import android.content.Intent
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import app.odysseus.core.model.PackageName
import app.odysseus.core.model.UiTree
import app.odysseus.domain.runtime.ProtectionRuntime
import app.odysseus.domain.runtime.ScreenEvent
import app.odysseus.platform.capture.ScreenCapture
import app.odysseus.platform.ml.Classifier
import app.odysseus.platform.overlay.OverlayPresenter
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.Executors
import javax.inject.Inject

/**
 * The Watch. Binder callbacks only enqueue; one consumer coroutine on a single thread reads the window
 * and drives [ProtectionRuntime] — the runtime's single writer.
 */
@AndroidEntryPoint
class MonitorService : AccessibilityService() {
    @Inject lateinit var deps: MonitorDependencies

    private val monitorThread = Executors.newSingleThreadExecutor { Thread(it, "odysseus-monitor") }
    private val visionThread = Executors.newSingleThreadExecutor { Thread(it, "odysseus-vision") }
    private val scope = CoroutineScope(SupervisorJob() + monitorThread.asCoroutineDispatcher())
    private val inbox = Channel<Int>(Channel.CONFLATED)
    private var newWindowPending = false
    private lateinit var runtime: ProtectionRuntime
    private lateinit var overlay: OverlayPresenter

    override fun onServiceConnected() {
        overlay = OverlayPresenter(this)
        val classifier = Classifier.load(this)
        var journal: PackageName? = null; var language = ""
        runtime = ProtectionRuntime(
            deps.stores, ServiceActions(this), OverlayAdapter(this, overlay, { journal }, { language }),
            ScreenVision(ScreenCapture(this, visionThread), classifier, visionThread.asCoroutineDispatcher()),
            deps.assets, deps.clock, deps::userQuotes, PackageName.parse(packageName),
        )
        check(runtime.ruleErrors.isEmpty()) { "shipped guard rules have errors: ${runtime.ruleErrors}" }
        KeepAliveService.tryStart(this)
        scope.launch {
            while (true) {
                journal = deps.journalApp(); language = deps.appLanguage()
                val wait = runtime.nextCaptureInMs(SystemClock.elapsedRealtime()) ?: IDLE_MS
                val type = withTimeoutOrNull(wait) { inbox.receive() }
                // One bad event or frame must not end protection for the rest of the session.
                try {
                    if (type != null) currentEvent(type)?.let { runtime.handle(it) }
                    runtime.runScheduledCaptures(SystemClock.elapsedRealtime())
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Diagnostics.record(this@MonitorService, "monitor-loop", e)
                }
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) newWindowPending = true
        inbox.trySend(event.eventType)
    }

    /** Reads the active window on the monitor thread. */
    private fun currentEvent(type: Int): ScreenEvent? {
        val root = rootInActiveWindow ?: return null
        val pkg = root.packageName?.toString()?.let(PackageName::parse) ?: return null
        val newWindow = newWindowPending.also { newWindowPending = false } || type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        return ScreenEvent(UiTree(pkg, NodeAdapter(root)), newWindow, isKeyboard = pkg.value == defaultKeyboard(), inCall = inCall(),
            isSystemSurface = isSystemSurface(pkg.value))
    }

    /**
     * Surfaces the system draws itself: the home launcher (which also hosts Recents), System UI (lock screen,
     * notification shade, quick settings) and always-on-display services. They are black or uncapturable by design.
     */
    private fun isSystemSurface(pkg: String) =
        pkg == "android" || pkg.contains("systemui") || pkg.contains("aodservice") || pkg in homePackages()

    private var homeCache: Pair<Long, Set<String>>? = null
    private fun homePackages(): Set<String> {
        val now = SystemClock.elapsedRealtime()
        homeCache?.takeIf { now - it.first < 60_000 }?.let { return it.second }
        val homes = packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
            .map { it.activityInfo.packageName }.toSet()
        homeCache = now to homes
        return homes
    }

    private fun defaultKeyboard() = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)?.substringBefore('/')
    private fun inCall() = getSystemService(AudioManager::class.java).mode.let { it == AudioManager.MODE_IN_CALL || it == AudioManager.MODE_IN_COMMUNICATION }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (::overlay.isInitialized) overlay.dismiss()
        scope.cancel()
        monitorThread.shutdown(); visionThread.shutdown()
        super.onDestroy()
    }

    private companion object { const val IDLE_MS = 5_000L }
}

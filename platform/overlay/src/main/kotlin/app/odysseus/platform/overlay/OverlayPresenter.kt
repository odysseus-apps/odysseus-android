package app.odysseus.platform.overlay

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.PixelFormat
import android.os.Bundle
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

/**
 * Full-screen Compose content in a TYPE_ACCESSIBILITY_OVERLAY window: above other apps' overlays,
 * not dismissable with Back. Main thread only. Showing again replaces the current content (idempotent).
 */
class OverlayPresenter(private val service: AccessibilityService) {
    private val wm = service.getSystemService(WindowManager::class.java)
    private var view: ComposeView? = null
    private var owner: Owner? = null

    /** [context] decides language and layout direction (it may be a localised copy of the service context). */
    fun show(context: Context = service, content: @Composable () -> Unit) {
        val existing = view
        if (existing != null && existing.context === context) { existing.setContent(content); return }
        if (existing != null) dismiss()
        val o = Owner().also { owner = it }
        val v = ComposeView(context).apply {
            setViewTreeLifecycleOwner(o); setViewTreeSavedStateRegistryOwner(o); setContent(content)
        }
        wm.addView(v, params()); view = v
        o.registry.currentState = Lifecycle.State.RESUMED
    }

    fun dismiss() {
        view?.let { runCatching { wm.removeView(it) } }
        owner?.registry?.currentState = Lifecycle.State.DESTROYED
        view = null; owner = null
    }

    val isShowing get() = view != null

    private fun params() = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.OPAQUE,
    )

    private class Owner : LifecycleOwner, SavedStateRegistryOwner {
        val registry = LifecycleRegistry(this)
        private val saved = SavedStateRegistryController.create(this).apply { performRestore(Bundle()) }
        override val lifecycle: Lifecycle get() = registry
        override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry
        init { registry.currentState = Lifecycle.State.CREATED }
    }
}

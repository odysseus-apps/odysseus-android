package app.odysseus.platform.capture

import android.accessibilityservice.AccessibilityService
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import android.view.Display
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.Executor
import kotlin.coroutines.resume

sealed interface Capture {
    /** Software bitmap of the whole display. Lives only in RAM; caller recycles it. */
    class Frame(val bitmap: Bitmap) : Capture
    /** The foreground window forbids screenshots (FLAG_SECURE). */
    data object Unobservable : Capture
    data class Failed(val code: Int) : Capture
}

/**
 * Accessibility screenshots (API 30+). Android allows about three per second.
 * A whole-display screenshot renders FLAG_SECURE windows black; on Android 14+ a per-window screenshot
 * reports them as [Capture.Unobservable] instead, which is why [captureWindow] is preferred there.
 */
class ScreenCapture(private val service: AccessibilityService, private val executor: Executor) {
    suspend fun capture(): Capture = suspendCancellableCoroutine { cont -> service.takeScreenshot(Display.DEFAULT_DISPLAY, executor, callback(cont)) }

    @androidx.annotation.RequiresApi(34)
    suspend fun captureWindow(windowId: Int): Capture = suspendCancellableCoroutine { cont -> service.takeScreenshotOfWindow(windowId, executor, callback(cont)) }

    private fun callback(cont: kotlinx.coroutines.CancellableContinuation<Capture>) = object : AccessibilityService.TakeScreenshotCallback {
            override fun onSuccess(result: AccessibilityService.ScreenshotResult) {
                val hw = result.hardwareBuffer
                try {
                    val bmp = Bitmap.wrapHardwareBuffer(hw, result.colorSpace)?.copy(Bitmap.Config.ARGB_8888, false)
                    cont.resume(if (bmp != null) Capture.Frame(bmp) else Capture.Failed(-1))
                } finally { hw.close() }
            }
            override fun onFailure(errorCode: Int) = cont.resume(
                if (errorCode == AccessibilityService.ERROR_TAKE_SCREENSHOT_SECURE_WINDOW) Capture.Unobservable else Capture.Failed(errorCode),
            )
        }
}

object Crops {
    /**
     * Three square tiles along the long side (start, middle, end), each scaled to [size]×[size].
     * Squares keep the picture's proportions: squashing a wide strip (the half of a landscape video frame) distorts faces
     * and skin and made the classifier see explicit content in ordinary videos. Tiles overlap on tall and wide screens,
     * so every part of the screen is covered and small images in feeds survive.
     */
    fun of(frame: Bitmap, size: Int): List<Bitmap> {
        val w = frame.width; val h = frame.height; val s = minOf(w, h)
        val rects = if (h >= w) listOf(0, (h - s) / 2, h - s).map { Rect(0, it, s, it + s) } else listOf(0, (w - s) / 2, w - s).map { Rect(it, 0, it + s, s) }
        return rects.map { r -> Bitmap.createScaledBitmap(Bitmap.createBitmap(frame, r.left, r.top, s, s), size, size, true) }
    }

    /** Share (0–1) of pure-black pixels in the app area, skipping status and navigation bars. */
    fun blackFraction(frame: Bitmap): Float {
        val top = frame.height * 8 / 100; val bottom = frame.height * 92 / 100
        var black = 0; var n = 0
        for (y in top until bottom step 6) for (x in 0 until frame.width step 6) {
            val c = frame.getPixel(x, y); n++
            if (Color.red(c) <= 3 && Color.green(c) <= 3 && Color.blue(c) <= 3) black++
        }
        return if (n == 0) 0f else black.toFloat() / n
    }

    /** Average perceived luminance (0–255) of a region, e.g. the browser toolbar behind the address bar. */
    fun luminance(frame: Bitmap, region: Rect): Float {
        val r = Rect(region).apply { intersect(0, 0, frame.width, frame.height) }
        if (r.isEmpty) return 255f
        var sum = 0.0; var n = 0
        for (y in r.top until r.bottom step 4) for (x in r.left until r.right step 4) {
            val c = frame.getPixel(x, y); sum += 0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c); n++
        }
        return if (n == 0) 255f else (sum / n).toFloat()
    }
}

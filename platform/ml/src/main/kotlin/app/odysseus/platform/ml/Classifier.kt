package app.odysseus.platform.ml

import android.content.Context
import android.graphics.Bitmap
import app.odysseus.domain.detection.Scores
import org.tensorflow.lite.Interpreter
import java.io.FileNotFoundException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel

/** On-device 5-class image classifier. Not thread-safe: call from the single vision thread only. */
sealed interface Classifier {
    data class Ready(private val interpreter: Interpreter) : Classifier {
        private val input = ByteBuffer.allocateDirect(4 * SIZE * SIZE * 3).order(ByteOrder.nativeOrder())
        private val pixels = IntArray(SIZE * SIZE)
        private val output = Array(1) { FloatArray(5) }

        /** [crop] must already be SIZE×SIZE. Output order is the model's: drawings, hentai, neutral, porn, sexy. */
        fun classify(crop: Bitmap): Scores {
            input.rewind(); crop.getPixels(pixels, 0, SIZE, 0, 0, SIZE, SIZE)
            for (p in pixels) { input.putFloat((p shr 16 and 0xFF) / 255f); input.putFloat((p shr 8 and 0xFF) / 255f); input.putFloat((p and 0xFF) / 255f) }
            interpreter.run(input, output)
            val o = output[0]
            return Scores(drawings = o[0], hentai = o[1], neutral = o[2], porn = o[3], sexy = o[4])
        }
    }

    /** The model asset is missing or broken; vision is off and the checklist says so. */
    data class Unavailable(val reason: String) : Classifier

    companion object {
        const val SIZE = 224
        const val ASSET = "nsfw_mobilenet_v2_224.tflite"

        fun load(context: Context): Classifier = try {
            context.assets.openFd(ASSET).use { fd ->
                val buffer = fd.createInputStream().channel.map(FileChannel.MapMode.READ_ONLY, fd.startOffset, fd.declaredLength)
                Ready(Interpreter(buffer, Interpreter.Options().setNumThreads(2)))
            }
        } catch (e: FileNotFoundException) {
            Unavailable("model asset $ASSET missing")
        } catch (e: IllegalArgumentException) {
            Unavailable("model asset $ASSET invalid: ${e.message}")
        }
    }
}

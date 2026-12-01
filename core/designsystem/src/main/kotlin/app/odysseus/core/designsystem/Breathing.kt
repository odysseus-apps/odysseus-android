package app.odysseus.core.designsystem

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/** The breathing wave: one 8-second cycle (4 s in, 4 s out). Shared by interventions and the Breathe screen. */
@Composable
fun BreathingWave(modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.onBackground
    val phase by rememberInfiniteTransition(label = "wave").animateFloat(0f, (2 * PI).toFloat(),
        infiniteRepeatable(tween(8_000), RepeatMode.Restart), label = "phase")
    Canvas(modifier.fillMaxWidth().height(72.dp)) {
        val path = Path(); val mid = size.height / 2
        for (x in 0..size.width.toInt() step 4) {
            val y = mid + sin(x / size.width * 2 * PI.toFloat() * 1.5f + phase) * mid * 0.7f
            if (x == 0) path.moveTo(0f, y) else path.lineTo(x.toFloat(), y)
        }
        drawPath(path, color, style = Stroke(width = 3.dp.toPx()))
    }
}

package app.odysseus.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * Press and hold to confirm a weighty action. It owns its touch handling (no Button underneath that would
 * consume the press), fills while held, confirms the moment the fill completes, and resets when released early.
 * Screen-reader users confirm with the long-press action.
 */
@Composable
fun HoldToConfirmButton(text: String, enabled: Boolean, onConfirmed: () -> Unit, modifier: Modifier = Modifier, holdMillis: Int = 3_000, holdingText: String = text) {
    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(0f) }
    val confirm by rememberUpdatedState(onConfirmed)
    val fg = MaterialTheme.colorScheme.primary
    val onFg = MaterialTheme.colorScheme.onPrimary
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier.fillMaxWidth().height(56.dp).clip(shape).background(if (enabled) fg else fg.copy(alpha = 0.3f))
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    val fill = scope.launch {
                        progress.animateTo(1f, tween((holdMillis * (1f - progress.value)).toInt(), easing = LinearEasing))
                        confirm()
                    }
                    waitForUpOrCancellation()
                    fill.cancel()
                    scope.launch { progress.animateTo(0f, tween(200)) }
                }
            }
            .semantics {
                role = Role.Button
                if (enabled) onLongClick(label = text) { confirm(); true }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.align(Alignment.CenterStart).fillMaxHeight().fillMaxWidth(progress.value).background(onFg.copy(alpha = 0.25f)))
        Text(if (progress.value > 0f) holdingText else text, color = onFg, style = MaterialTheme.typography.labelLarge)
    }
}

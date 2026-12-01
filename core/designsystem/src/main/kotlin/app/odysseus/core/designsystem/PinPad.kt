package app.odysseus.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** One circle per digit: filled as digits are entered; outlined in error after a wrong PIN. */
@Composable
fun PinDots(length: Int, filled: Int, modifier: Modifier = Modifier) {
    val fg = MaterialTheme.colorScheme.onBackground
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(modifier.fillMaxWidth().semantics { contentDescription = "$filled / $length" }, horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally)) {
            repeat(length) { i ->
                Box(Modifier.size(16.dp).clip(CircleShape).background(if (i < filled) fg else Color.Transparent).border(2.dp, fg, CircleShape))
            }
        }
    }
}

/** Large phone-style number pad. Keeps 1-2-3 order even in right-to-left languages. */
@Composable
fun NumberPad(onDigit: (Char) -> Unit, onDelete: () -> Unit, enabled: Boolean = true, modifier: Modifier = Modifier) {
    val rows = listOf("123", "456", "789", " 0⌫")
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    row.forEach { key ->
                        val action: (() -> Unit)? = when (key) { ' ' -> null; '⌫' -> onDelete; else -> { { onDigit(key) } } }
                        Box(Modifier.size(72.dp).clip(CircleShape)
                            .then(if (action != null) Modifier.background(MaterialTheme.colorScheme.surface).clickable(enabled = enabled, onClick = action) else Modifier),
                            contentAlignment = Alignment.Center) {
                            if (key != ' ') Text(key.toString(), fontSize = if (key == '⌫') 22.sp else 28.sp,
                                color = if (enabled) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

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

/** The ten digits in a random order, for a PIN pad that does not show the PIN to someone watching fingers. */
fun shuffledDigits(random: java.security.SecureRandom = java.security.SecureRandom()): String = "0123456789".toList().shuffled(random).joinToString("")

/** Large phone-style number pad. Keeps 1-2-3 order even in right-to-left languages unless [digits] says otherwise. */
@Composable
fun NumberPad(onDigit: (Char) -> Unit, onDelete: () -> Unit, enabled: Boolean = true, modifier: Modifier = Modifier, digits: String = "1234567890") {
    require(digits.length == 10 && digits.toSet().size == 10)
    val rows = listOf(digits.substring(0, 3), digits.substring(3, 6), digits.substring(6, 9), " ${digits[9]}⌫")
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


/** A row of boxes showing a short code as it is typed. Always left to right, like the digits themselves. */
@Composable
fun CodeBoxes(value: String, length: Int = 6, modifier: Modifier = Modifier) {
    val fg = MaterialTheme.colorScheme.onBackground
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(modifier.fillMaxWidth().semantics { contentDescription = "${value.length} / $length" }, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            repeat(length) { i ->
                Box(Modifier.size(width = 44.dp, height = 56.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp)).border(2.dp, fg, androidx.compose.foundation.shape.RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center) {
                    if (i < value.length) Text(value[i].toString(), fontSize = 26.sp, color = fg)
                }
            }
        }
    }
}

/** While this is on screen the window cannot be captured: no screenshots, screen recording or casting. */
@Composable
fun SecureScreen() {
    val context = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.DisposableEffect(Unit) {
        var c: android.content.Context = context
        while (c is android.content.ContextWrapper && c !is android.app.Activity) c = c.baseContext
        val window = (c as? android.app.Activity)?.window
        window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE) }
    }
}

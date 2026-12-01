package app.odysseus.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

private val Shape = RoundedCornerShape(12.dp)

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) =
    Button(onClick, modifier.fillMaxWidth().height(52.dp), enabled = enabled, shape = Shape,
        colors = ButtonDefaults.buttonColors(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary)) {
        Text(text, style = MaterialTheme.typography.labelLarge)
    }

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) =
    OutlinedButton(onClick, modifier.fillMaxWidth().height(52.dp), enabled = enabled, shape = Shape,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onBackground)) {
        Text(text, style = MaterialTheme.typography.labelLarge)
    }

/** Wide-tracked wordmark (Inter ExtraBold). The name is never translated. */
@Composable
fun Wordmark(modifier: Modifier = Modifier, size: Int = 14) =
    Text("ODYSSEUS", modifier, style = MaterialTheme.typography.labelLarge.copy(fontFamily = Inter, fontWeight = FontWeight.ExtraBold, fontSize = size.sp, letterSpacing = 0.42.em))

@Composable
fun LogoMark(size: Dp, modifier: Modifier = Modifier) =
    Image(painterResource(R.drawable.logo_mark), contentDescription = null, modifier.size(size),
        colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onBackground))

@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier) =
    Text(text.uppercase(), modifier, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
fun Headline(text: String, modifier: Modifier = Modifier, center: Boolean = false) =
    Text(text, modifier.fillMaxWidth(), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground,
        textAlign = if (center) TextAlign.Center else TextAlign.Start)

@Composable
fun Body(text: String, modifier: Modifier = Modifier, center: Boolean = false, muted: Boolean = true) =
    Text(text, modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyLarge,
        color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onBackground,
        textAlign = if (center) TextAlign.Center else TextAlign.Start)

/** A settings-style row: label on the start side, value or control on the end side. */
@Composable
fun SettingRow(label: String, modifier: Modifier = Modifier, trailing: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth()) {
        androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
            trailing()
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
    }
}

/** Standard screen: eyebrow, headline, scrollable body, actions pinned at the bottom. */
@Composable
fun ScreenScaffold(
    eyebrow: String?, title: String, modifier: Modifier = Modifier, center: Boolean = false,
    actions: @Composable ColumnScope.() -> Unit = {}, body: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().padding(horizontal = 24.dp, vertical = 16.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = if (center) Alignment.CenterHorizontally else Alignment.Start) {
            Spacer(Modifier.height(8.dp))
            eyebrow?.let { Eyebrow(it) }
            Headline(title, center = center)
            body()
        }
        Column(Modifier.fillMaxWidth().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = actions)
    }
}

/** A result line after an action: a filled check for success, an outlined mark for a refusal. */
@Composable
fun Banner(text: String, success: Boolean, modifier: Modifier = Modifier) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)
    androidx.compose.foundation.layout.Row(
        modifier.fillMaxWidth().clip(shape)
            .background(if (success) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.onBackground, shape).padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        val fg = if (success) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onBackground
        Text(if (success) "✓" else "!", color = fg, style = MaterialTheme.typography.titleMedium)
        Text(text, color = fg, style = MaterialTheme.typography.bodyMedium)
    }
}

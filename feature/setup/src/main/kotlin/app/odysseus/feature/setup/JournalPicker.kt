package app.odysseus.feature.setup

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.drawable.toBitmap
import app.odysseus.core.designsystem.Body
import app.odysseus.core.designsystem.SecondaryButton
import app.odysseus.core.model.PackageName
import app.odysseus.platform.device.InstalledApp

/** The chosen journal app (or none) with a Choose / Change button. While tied the choice is read-only. */
@Composable
internal fun JournalCard(current: InstalledApp?, canChange: Boolean, onChoose: () -> Unit) {
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surface)
        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(context, current?.pkg, 40)
            Text(current?.label ?: stringResource(R.string.journal_none), Modifier.weight(1f).padding(horizontal = 12.dp), style = MaterialTheme.typography.titleMedium)
        }
        if (canChange) SecondaryButton(stringResource(if (current == null) R.string.journal_choose else R.string.journal_change), onChoose)
        else Body(stringResource(R.string.journal_locked))
    }
}

/** Full-height list of launchable apps with search; "None" clears the choice. */
@Composable
fun JournalPicker(apps: List<InstalledApp>, current: PackageName?, onDismiss: () -> Unit, onPick: (PackageName?) -> Unit) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    val shown = apps.filter { query.isBlank() || it.label.contains(query.trim(), ignoreCase = true) }
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.9f).padding(horizontal = 16.dp).clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.background).border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.journal_pick_title), style = MaterialTheme.typography.titleLarge)
            Field(query, { query = it }, stringResource(R.string.journal_search))
            LazyColumn(Modifier.weight(1f)) {
                item { PickRow(context, null, stringResource(R.string.journal_none), current == null) { onPick(null) } }
                items(shown, key = { it.pkg.value }) { app -> PickRow(context, app.pkg, app.label, app.pkg == current) { onPick(app.pkg) } }
            }
            SecondaryButton(stringResource(R.string.cancel), onDismiss)
        }
    }
}

@Composable
private fun PickRow(context: Context, pkg: PackageName?, label: String, selected: Boolean, onClick: () -> Unit) =
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick)
        .then(if (selected) Modifier.background(MaterialTheme.colorScheme.surface) else Modifier).padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        AppIcon(context, pkg, 32)
        Text(label, Modifier.weight(1f).padding(horizontal = 12.dp), style = MaterialTheme.typography.bodyLarge, maxLines = 1)
        if (selected) Text("✓", style = MaterialTheme.typography.titleMedium)
    }

@Composable
private fun AppIcon(context: Context, pkg: PackageName?, sizeDp: Int) {
    val icon = remember(pkg) { pkg?.let { appIcon(context, it) } }
    if (icon != null) Image(icon, null, Modifier.size(sizeDp.dp).clip(RoundedCornerShape(8.dp)))
    else Box(Modifier.size(sizeDp.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.outline))
}

private fun appIcon(context: Context, pkg: PackageName): ImageBitmap? =
    runCatching { context.packageManager.getApplicationIcon(pkg.value).toBitmap(96, 96).asImageBitmap() }.getOrNull()

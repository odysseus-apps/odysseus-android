package app.odysseus.feature.setup

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import app.odysseus.core.designsystem.SettingRow

@Composable
internal fun Toggle(label: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) =
    SettingRow(label) {
        Switch(checked, onChange, enabled = enabled, colors = SwitchDefaults.colors(
            checkedThumbColor = MaterialTheme.colorScheme.background, checkedTrackColor = MaterialTheme.colorScheme.onBackground,
            uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant, uncheckedTrackColor = Color.Transparent))
    }

/** Pill chips; exactly-one or many selection is the caller's choice. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> Chips(options: List<Pair<T, String>>, selected: (T) -> Boolean, onTap: (T) -> Unit) =
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (value, label) ->
            val on = selected(value)
            Text(label, Modifier.clip(RoundedCornerShape(50))
                .background(if (on) MaterialTheme.colorScheme.onBackground else Color.Transparent)
                .border(1.dp, if (on) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.outline, RoundedCornerShape(50))
                .clickable { onTap(value) }.padding(horizontal = 14.dp, vertical = 8.dp),
                color = if (on) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onBackground,
                style = MaterialTheme.typography.labelLarge)
        }
    }

@Composable
internal fun Section(text: String) =
    Text(text, Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)

@Composable
internal fun Field(value: String, onChange: (String) -> Unit, hint: String, secret: Boolean = false, digits: Boolean = false, enabled: Boolean = true) =
    OutlinedTextField(value, onChange, Modifier.fillMaxWidth(), enabled = enabled, placeholder = { Text(hint) }, singleLine = true,
        visualTransformation = if (secret) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = if (digits) KeyboardType.NumberPassword else KeyboardType.Text))

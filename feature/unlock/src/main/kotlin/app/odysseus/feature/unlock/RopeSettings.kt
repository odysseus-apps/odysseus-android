package app.odysseus.feature.unlock

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import app.odysseus.core.designsystem.Banner
import app.odysseus.core.designsystem.Body
import app.odysseus.core.designsystem.PrimaryButton
import app.odysseus.core.designsystem.ScreenScaffold
import app.odysseus.core.designsystem.SecondaryButton
import app.odysseus.domain.commitment.CommitmentMachine
import app.odysseus.domain.commitment.PinChange
import kotlinx.coroutines.launch

/**
 * Partner PIN in Settings. Untied: set, change (no current PIN) or remove it. Tied: change it with the current PIN;
 * removing or adding one waits until untied. Each action ends with a clear result banner.
 */
@Composable
fun RopeSettingsScreen(vm: UnlockViewModel, onAddPartner: () -> Unit = {}, onDone: () -> Unit) {
    val c by vm.commitment.collectAsState()
    val commitment = c ?: return
    val scope = rememberCoroutineScope()
    var current by remember { mutableStateOf("") }; var new by remember { mutableStateOf("") }; var again by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<Pair<Int, Boolean>?>(null) }
    val hasPin = commitment.partnerPin != null
    val tied = commitment.isBound
    val needsCurrent = tied && hasPin
    ScreenScaffold(stringResource(R.string.rope_eyebrow), stringResource(R.string.rope_settings_title), actions = {
        result?.let { (msg, ok) -> Banner(stringResource(msg), ok) }
        SecondaryButton(stringResource(R.string.done), onDone)
    }) {
        Body(stringResource(R.string.rope_explain))
        if (!tied) SecondaryButton(stringResource(R.string.rope_add_partner), onAddPartner)
        if (commitment.partner != null) Body(stringResource(R.string.rope_has_partner))
        if (tied && !hasPin) { Body(stringResource(R.string.rope_none_tied), muted = false); return@ScreenScaffold }
        Text(stringResource(if (hasPin) R.string.rope_change_pin else R.string.rope_add_pin), style = MaterialTheme.typography.titleMedium)
        if (hasPin) Body(stringResource(if (tied) R.string.rope_tied_change else R.string.rope_untied_change))
        if (needsCurrent) PinField(current, { current = it }, stringResource(R.string.rope_current_pin))
        PinField(new, { new = it }, stringResource(R.string.rope_new_pin))
        PinField(again, { again = it }, stringResource(R.string.rope_new_pin_again))
        val six = CommitmentMachine.PIN_LENGTH
        val ready = (!needsCurrent || current.length == six) && new.length == six && again == new
        if (again.length == six && again != new) Body(stringResource(R.string.rope_pins_differ))
        PrimaryButton(stringResource(if (hasPin) R.string.rope_change_pin else R.string.rope_add_pin), {
            scope.launch {
                result = outcome(vm.setPin(current.takeIf { needsCurrent }, new))
                current = ""; new = ""; again = ""
            }
        }, enabled = ready)
        if (hasPin) {
            if (tied) Body(stringResource(R.string.rope_remove_tied))
            else SecondaryButton(stringResource(R.string.rope_remove), { scope.launch { result = outcome(vm.removePin()) } })
        }
    }
}

private fun outcome(r: PinChange): Pair<Int, Boolean> = when (r) {
    PinChange.CHANGED -> R.string.rope_pin_changed to true
    PinChange.REMOVED -> R.string.rope_removed to true
    PinChange.WRONG_PIN -> R.string.pin_wrong to false
    PinChange.BLOCKED -> R.string.pin_blocked to false
    PinChange.UNTIE_FIRST -> R.string.rope_untie_first to false
    PinChange.INVALID -> R.string.rope_pin_invalid to false
}

@Composable
private fun PinField(value: String, onChange: (String) -> Unit, hint: String) =
    OutlinedTextField(value, { onChange(it.filter(Char::isDigit).take(CommitmentMachine.PIN_LENGTH)) }, Modifier.fillMaxWidth(),
        placeholder = { Text(hint) }, singleLine = true, visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))

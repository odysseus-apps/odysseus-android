package app.odysseus.feature.unlock

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.odysseus.core.designsystem.Body
import app.odysseus.core.designsystem.NumberPad
import app.odysseus.core.designsystem.PinDots
import androidx.compose.foundation.layout.height
import androidx.compose.ui.unit.dp
import app.odysseus.core.designsystem.PrimaryButton
import app.odysseus.core.designsystem.ScreenScaffold
import app.odysseus.core.designsystem.SecondaryButton
import app.odysseus.core.model.Commitment
import app.odysseus.core.model.StateStore
import app.odysseus.domain.commitment.CommitmentMachine
import app.odysseus.domain.commitment.PinChange
import app.odysseus.domain.commitment.PinHasher
import app.odysseus.platform.device.AndroidClock
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class UnlockViewModel @Inject constructor(private val store: StateStore<Commitment>, private val clock: AndroidClock, private val hasher: PinHasher) : ViewModel() {
    val commitment: StateFlow<Commitment?> = store.flow.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** True when the PIN untied. Hashing runs inside the store update, off the main thread. */
    suspend fun enterPin(pin: String): Boolean {
        var ok = false
        store.update { c -> CommitmentMachine.enterPin(c, pin, hasher, clock.now()).also { ok = it.second }.first }
        return ok
    }

    /** The PIN is optional; it can be removed while untied. */
    suspend fun removePin(): PinChange {
        var r = PinChange.UNTIE_FIRST
        store.update { c -> CommitmentMachine.removePin(c).also { r = it.second }.first }
        return r
    }

    /** True while repeated wrong PINs have paused further tries. */
    suspend fun isBlocked(): Boolean = store.get().pinThrottle.blocked != null

    suspend fun setPin(current: String?, new: String): PinChange {
        var r = PinChange.INVALID
        store.update { c -> CommitmentMachine.setPin(c, current, new, hasher, clock.now()).also { r = it.second }.first }
        return r
    }
}

/** Untie early with the partner PIN: six dots, a number pad, and Untie only once all six digits are in. */
@Composable
fun UnlockScreen(vm: UnlockViewModel, onDone: () -> Unit) {
    val c by vm.commitment.collectAsState()
    val commitment = c ?: return
    if (!commitment.isBound) { LaunchedEffect(Unit) { onDone() }; return }
    val scope = rememberCoroutineScope()
    var pin by remember { mutableStateOf("") }; var error by remember { mutableStateOf<Int?>(null) }; var checking by remember { mutableStateOf(false) }
    UnlockContent(pin, error, checking, onDigit = { d -> if (pin.length < CommitmentMachine.PIN_LENGTH) { pin += d; error = null } },
        onDelete = { pin = pin.dropLast(1) }, onStay = onDone, onUntie = {
            checking = true
            scope.launch {
                val ok = vm.enterPin(pin)
                checking = false
                if (!ok) { error = if (vm.isBlocked()) R.string.pin_blocked else R.string.pin_wrong; pin = "" }
            }
        })
}

/** The stateless PIN screen: six dots, a number pad, and Untie only once all six digits are in. */
@Composable
fun UnlockContent(pin: String, @androidx.annotation.StringRes error: Int?, checking: Boolean, onDigit: (Char) -> Unit, onDelete: () -> Unit, onUntie: () -> Unit, onStay: () -> Unit) {
    ScreenScaffold(stringResource(R.string.untie_eyebrow), stringResource(R.string.pin_title), center = true, actions = {
        PrimaryButton(stringResource(if (checking) R.string.checking else R.string.unlock), onUntie, enabled = pin.length == CommitmentMachine.PIN_LENGTH && !checking)
        SecondaryButton(stringResource(R.string.stay_bound), onStay)
    }) {
        Body(stringResource(R.string.pin_hint), center = true)
        androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.height(8.dp))
        PinDots(CommitmentMachine.PIN_LENGTH, pin.length)
        Body(error?.let { stringResource(it) } ?: " ", center = true, muted = false)
        NumberPad(onDigit = onDigit, onDelete = onDelete, enabled = !checking)
    }
}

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
import app.odysseus.core.designsystem.Banner
import app.odysseus.core.designsystem.Body
import app.odysseus.core.designsystem.CodeBoxes
import app.odysseus.core.designsystem.NumberPad
import app.odysseus.core.designsystem.SecureScreen
import app.odysseus.core.designsystem.shuffledDigits
import app.odysseus.core.designsystem.PinDots
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.unit.dp
import app.odysseus.core.designsystem.PrimaryButton
import app.odysseus.core.designsystem.ScreenScaffold
import app.odysseus.core.designsystem.SecondaryButton
import app.odysseus.core.model.Commitment
import app.odysseus.core.model.StateStore
import app.odysseus.domain.commitment.CodeOutcome
import app.odysseus.domain.commitment.CommitmentMachine
import app.odysseus.domain.commitment.PartnerAdd
import app.odysseus.domain.partner.DeepLinkParser
import app.odysseus.domain.partner.Incoming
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

    /** The result of a one-time code. A correct code unties inside the same store update. */
    suspend fun enterCode(code: String): CodeOutcome {
        var r = CodeOutcome.WRONG
        store.update { c -> CommitmentMachine.enterCode(c, DeepLinkParser.normalizeDigits(code), System.currentTimeMillis(), clock.now()).also { r = it.second }.first }
        return r
    }

    suspend fun addPartner(token: String): PartnerAdd {
        var r = PartnerAdd.INVALID
        store.update { c -> CommitmentMachine.addPartner(c, token).also { r = it.second }.first }
        return r
    }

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
    var digits by remember { mutableStateOf(shuffledDigits()) }
    SecureScreen()
    UnlockContent(pin, error, checking, digits = digits, onDigit = { d -> if (pin.length < CommitmentMachine.PIN_LENGTH) { pin += d; error = null } },
        onDelete = { pin = pin.dropLast(1) }, onStay = onDone, onUntie = {
            checking = true
            scope.launch {
                val ok = vm.enterPin(pin)
                checking = false
                if (!ok) { error = if (vm.isBlocked()) R.string.pin_blocked else R.string.pin_wrong; pin = ""; digits = shuffledDigits() }
            }
        })
}

/** The stateless PIN screen: six dots, a number pad, and Untie only once all six digits are in. */
@Composable
fun UnlockContent(pin: String, @androidx.annotation.StringRes error: Int?, checking: Boolean, onDigit: (Char) -> Unit, onDelete: () -> Unit, onUntie: () -> Unit, onStay: () -> Unit, digits: String = "1234567890") {
    ScreenScaffold(stringResource(R.string.untie_eyebrow), stringResource(R.string.pin_title), center = true, actions = {
        PrimaryButton(stringResource(if (checking) R.string.checking else R.string.unlock), onUntie, enabled = pin.length == CommitmentMachine.PIN_LENGTH && !checking)
        SecondaryButton(stringResource(R.string.stay_bound), onStay)
    }) {
        Body(stringResource(R.string.pin_hint), center = true)
        androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.height(8.dp))
        PinDots(CommitmentMachine.PIN_LENGTH, pin.length)
        Body(error?.let { stringResource(it) } ?: " ", center = true, muted = false)
        NumberPad(onDigit = onDigit, onDelete = onDelete, enabled = !checking, digits = digits)
    }
}

/** Asks how to untie when a partner has been added: with the partner here (PIN) or away (code). Without one, goes straight to the PIN. */
@Composable
fun UnlockChooserScreen(vm: UnlockViewModel, onHere: () -> Unit, onAway: () -> Unit, onDone: () -> Unit) {
    val c by vm.commitment.collectAsState()
    val commitment = c ?: return
    if (!commitment.isBound) { LaunchedEffect(Unit) { onDone() }; return }
    if (commitment.partner == null) { LaunchedEffect(Unit) { onHere() }; return }
    ScreenScaffold(stringResource(R.string.untie_eyebrow), stringResource(R.string.choose_title), actions = {
        SecondaryButton(stringResource(R.string.stay_bound), onDone)
    }) {
        PrimaryButton(stringResource(R.string.label_partner_here), onHere)
        Body(stringResource(R.string.choose_here_hint))
        androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.height(8.dp))
        PrimaryButton(stringResource(R.string.label_partner_away), onAway)
        Body(stringResource(R.string.choose_away_hint))
    }
}

/** Untie with the partner's one-time code. [prefill] comes from a tapped link; nothing is submitted until Untie is pressed. */
@Composable
fun CodeEntryScreen(vm: UnlockViewModel, prefill: String?, onDone: () -> Unit) {
    val c by vm.commitment.collectAsState()
    val commitment = c ?: return
    val scope = rememberCoroutineScope()
    var code by remember { mutableStateOf(prefill.orEmpty().filter(Char::isDigit).take(6)) }
    var error by remember { mutableStateOf<Int?>(null) }; var checking by remember { mutableStateOf(false) }
    SecureScreen()
    if (!commitment.isBound) { LaunchedEffect(Unit) { onDone() }; return }
    if (commitment.partner == null) { error = R.string.code_no_partner }
    ScreenScaffold(stringResource(R.string.untie_eyebrow), stringResource(R.string.code_title), center = true, actions = {
        PrimaryButton(stringResource(if (checking) R.string.checking else R.string.unlock), {
            checking = true
            scope.launch {
                val r = vm.enterCode(code)
                checking = false
                if (r != CodeOutcome.OK) {
                    error = when (r) {
                        CodeOutcome.USED -> R.string.code_used
                        CodeOutcome.BLOCKED -> R.string.pin_blocked
                        CodeOutcome.CLOCK_BEHIND, CodeOutcome.CLOCK_DRIFT -> R.string.code_clock
                        CodeOutcome.NO_PARTNER -> R.string.code_no_partner
                        else -> R.string.code_wrong
                    }
                    code = ""
                }
            }
        }, enabled = code.length == 6 && !checking && commitment.partner != null)
        SecondaryButton(stringResource(R.string.stay_bound), onDone)
    }) {
        Body(stringResource(R.string.code_hint), center = true)
        androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.height(8.dp))
        CodeBoxes(code)
        Body(error?.let { stringResource(it) } ?: " ", center = true, muted = false)
        NumberPad(onDigit = { d -> if (code.length < 6) { code += d; error = null } }, onDelete = { code = code.dropLast(1) }, enabled = !checking)
    }
}

/** Adds a paired partner. A link or message arrives pre-filled and asks for confirmation; nothing changes until Add is pressed. */
@Composable
fun AddPartnerScreen(vm: UnlockViewModel, initialText: String?, onDone: () -> Unit) {
    val c by vm.commitment.collectAsState()
    val commitment = c ?: return
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf(initialText.orEmpty()) }
    var result by remember { mutableStateOf<PartnerAdd?>(null) }
    val parsed = DeepLinkParser.parseText(text)
    val token = (parsed as? Incoming.Pair)?.token
    ScreenScaffold(stringResource(R.string.rope_eyebrow), stringResource(if (token != null) R.string.partner_confirm_title else R.string.partner_add_title), actions = {
        if (result == PartnerAdd.ADDED) PrimaryButton(stringResource(R.string.done), onDone)
        else {
            PrimaryButton(stringResource(if (token != null) R.string.label_add else R.string.partner_continue), {
                if (token != null) scope.launch { result = vm.addPartner(token) }
            }, enabled = token != null && commitment.isBound.not())
            SecondaryButton(stringResource(R.string.partner_cancel), onDone)
        }
    }) {
        when {
            result == PartnerAdd.ADDED -> Banner(stringResource(R.string.partner_added), true)
            commitment.isBound || result == PartnerAdd.TIED -> Banner(stringResource(R.string.partner_tied), false)
            result == PartnerAdd.INVALID -> Banner(stringResource(R.string.partner_bad), false)
            token != null -> {
                Body(stringResource(R.string.partner_confirm_body))
                if (commitment.partnerPin != null) Body(stringResource(R.string.partner_replace_warn), muted = false)
            }
            else -> {
                Body(stringResource(R.string.partner_add_hint))
                androidx.compose.material3.OutlinedTextField(text, { text = it; result = null }, androidx.compose.ui.Modifier.fillMaxWidth(),
                    placeholder = { androidx.compose.material3.Text(stringResource(R.string.partner_paste_hint)) }, minLines = 3)
                if (text.isNotBlank() && token == null) Body(stringResource(R.string.partner_bad), muted = false)
            }
        }
    }
}

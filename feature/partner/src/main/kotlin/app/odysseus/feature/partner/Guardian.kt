package app.odysseus.feature.partner

import android.app.Activity
import android.app.KeyguardManager
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PersistableBundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.odysseus.core.designsystem.Banner
import app.odysseus.core.designsystem.Body
import app.odysseus.core.designsystem.PrimaryButton
import app.odysseus.core.designsystem.ScreenScaffold
import app.odysseus.core.designsystem.SecondaryButton
import app.odysseus.core.designsystem.SecureScreen
import app.odysseus.core.designsystem.SettingRow
import app.odysseus.core.model.GuardianBook
import app.odysseus.core.model.GuardianEntry
import app.odysseus.core.model.StateStore
import app.odysseus.domain.commitment.PinHasher
import app.odysseus.domain.partner.Base32
import app.odysseus.domain.partner.PairingContent
import app.odysseus.domain.partner.PairingToken
import app.odysseus.domain.partner.PinPolicy
import app.odysseus.domain.partner.Totp
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.security.SecureRandom
import java.util.UUID
import javax.inject.Inject
import app.odysseus.feature.setup.R as SetupR
import app.odysseus.feature.unlock.R as UnlockR

private const val LINK_HOST = "https://odysseus-apps.github.io"

/** Everything the guardian side keeps: who is guarded, with a secret and a PIN check each. No permission is needed. */
@HiltViewModel
class GuardianViewModel @Inject constructor(private val store: StateStore<GuardianBook>, private val hasher: PinHasher) : ViewModel() {
    val book: StateFlow<GuardianBook?> = store.flow.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** The new entry's id, or null when the PIN is too easy. Hashing runs off the main thread. */
    suspend fun create(name: String, pin: String): String? {
        if (!PinPolicy.isAcceptable(pin)) return null
        val credential = withContext(Dispatchers.Default) { hasher.hash(pin) }
        val entry = GuardianEntry(UUID.randomUUID().toString(), name.trim(), ByteArray(PairingToken.SECRET_BYTES).also(SecureRandom()::nextBytes), credential, System.currentTimeMillis())
        store.update { it.copy(entries = it.entries + entry) }
        return entry.id
    }

    suspend fun checkPin(entry: GuardianEntry, pin: String): Boolean = withContext(Dispatchers.Default) { hasher.verify(pin, entry.pin) }
    suspend fun remove(id: String) { store.update { b -> b.copy(entries = b.entries.filterNot { it.id == id }) } }
}

fun pairLink(entry: GuardianEntry) = "$LINK_HOST/p#" + PairingToken.seal(PairingContent(entry.secret, entry.pin))
fun untieLink(code: String) = "$LINK_HOST/u#$code"
fun otpAuthUri(entry: GuardianEntry): String =
    "otpauth://totp/Odysseus:" + Uri.encode(entry.name) + "?secret=" + Base32.encode(entry.secret) + "&issuer=Odysseus&algorithm=SHA1&digits=6&period=30"

/** The people this phone guards. */
@Composable
fun GuardianHomeScreen(vm: GuardianViewModel, onAdd: () -> Unit, onOpen: (String) -> Unit, onDone: () -> Unit) {
    val book by vm.book.collectAsState()
    val entries = (book ?: return).entries
    ScreenScaffold(stringResource(R.string.guardian_eyebrow), stringResource(R.string.guardian_title), actions = {
        PrimaryButton(stringResource(R.string.guardian_add), onAdd)
        SecondaryButton(stringResource(R.string.guardian_back), onDone)
    }) {
        Body(stringResource(R.string.guardian_intro))
        if (entries.isEmpty()) Body(stringResource(R.string.guardian_empty), muted = false)
        entries.forEach { e -> SettingRow(e.name, Modifier.clickable { onOpen(e.id) }) { Text("›") } }
    }
}

/** Name and PIN. The PIN is hashed here and only the hash is kept and sent. */
@Composable
fun AddGuardianScreen(vm: GuardianViewModel, onCreated: (String) -> Unit, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }; var pin by remember { mutableStateOf("") }
    var show by remember { mutableStateOf(false) }; var busy by remember { mutableStateOf(false) }; var easy by remember { mutableStateOf(false) }
    SecureScreen()
    ScreenScaffold(stringResource(R.string.guardian_eyebrow), stringResource(R.string.guardian_add_title), actions = {
        PrimaryButton(stringResource(if (busy) R.string.guardian_creating else R.string.guardian_create), {
            busy = true
            scope.launch {
                val id = vm.create(name, pin)
                busy = false
                if (id == null) easy = true else onCreated(id)
            }
        }, enabled = name.isNotBlank() && pin.length == PinPolicy.LENGTH && !busy)
        SecondaryButton(stringResource(R.string.guardian_back), onBack)
    }) {
        OutlinedTextField(name, { name = it.take(40) }, Modifier.fillMaxWidth(), placeholder = { Text(stringResource(R.string.guardian_name_hint)) }, singleLine = true)
        OutlinedTextField(pin, { pin = app.odysseus.domain.partner.DeepLinkParser.normalizeDigits(it).filter(Char::isDigit).take(PinPolicy.LENGTH); easy = false }, Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.guardian_pin_hint)) }, singleLine = true,
            visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
        SecondaryButton(stringResource(if (show) R.string.guardian_hide else R.string.guardian_show), { show = !show })
        Body(stringResource(R.string.guardian_pin_note))
        if (easy) Body(stringResource(R.string.guardian_pin_easy), muted = false)
    }
}

/** One guarded person: the live code, the authenticator link, the two Send buttons, and a PIN check. Behind the phone lock. */
@Composable
fun GuardianCardScreen(vm: GuardianViewModel, id: String, onBack: () -> Unit) {
    val book by vm.book.collectAsState()
    val entry = (book ?: return).entries.firstOrNull { it.id == id } ?: run { LaunchedEffect(Unit) { onBack() }; return }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var unlocked by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { if (it.resultCode == Activity.RESULT_OK) unlocked = true }
    val lock = remember { { val intent = context.getSystemService(KeyguardManager::class.java).createConfirmDeviceCredentialIntent(null, null); if (intent == null) unlocked = true else launcher.launch(intent) } }
    SecureScreen()
    if (!unlocked) {
        ScreenScaffold(stringResource(R.string.guardian_eyebrow), entry.name, actions = {
            PrimaryButton(stringResource(R.string.guardian_unlock), lock)
            SecondaryButton(stringResource(R.string.guardian_back), onBack)
        }) {}
        LaunchedEffect(Unit) { lock() }
        return
    }
    val now by produceState(System.currentTimeMillis()) { while (true) { value = System.currentTimeMillis(); delay(1_000) } }
    val code = Totp.code(entry.secret, Totp.stepAt(now))
    var manual by remember { mutableStateOf(false) }; var copied by remember { mutableStateOf(false) }
    var pinText by remember { mutableStateOf("") }; var checked by remember { mutableStateOf<Boolean?>(null) }
    var confirmRemove by remember { mutableStateOf(false) }
    LaunchedEffect(copied) { if (copied) { delay(60_000); runCatching { context.getSystemService(ClipboardManager::class.java).clearPrimaryClip() }; copied = false } }
    ScreenScaffold(stringResource(R.string.guardian_eyebrow), stringResource(R.string.guardian_code_for, entry.name), actions = {
        SecondaryButton(stringResource(R.string.guardian_back), onBack)
    }) {
        Text("${code.substring(0, 3)} ${code.substring(3)}", style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.onBackground)
        Body(stringResource(R.string.guardian_seconds, Totp.secondsLeft(now)))
        PrimaryButton(stringResource(R.string.guardian_send_pair, entry.name), { share(context, pairMessage(context, entry)) })
        SecondaryButton(stringResource(R.string.guardian_send_code, entry.name), { share(context, codeMessage(context, code)) })
        SecondaryButton(stringResource(R.string.guardian_add_auth), {
            try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(otpAuthUri(entry))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            catch (e: ActivityNotFoundException) { manual = true }
        })
        if (manual) {
            Text(stringResource(R.string.guardian_manual_title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
            Body(stringResource(R.string.guardian_manual_body))
            Text(Base32.grouped(entry.secret), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
            SecondaryButton(stringResource(if (copied) R.string.guardian_copied else R.string.guardian_copy), { copySecret(context, Base32.encode(entry.secret)); copied = true })
        }
        Text(stringResource(R.string.guardian_check_title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
        OutlinedTextField(pinText, { pinText = it.filter(Char::isDigit).take(PinPolicy.LENGTH); checked = null }, Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.guardian_check_hint)) }, singleLine = true, visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
        SecondaryButton(stringResource(R.string.guardian_check_button), { scope.launch { checked = vm.checkPin(entry, pinText); pinText = "" } }, enabled = pinText.length == PinPolicy.LENGTH)
        checked?.let { Banner(stringResource(if (it) R.string.guardian_check_ok else R.string.guardian_check_no), it) }
        if (confirmRemove) Body(stringResource(R.string.guardian_remove_confirm, entry.name), muted = false)
        SecondaryButton(stringResource(R.string.guardian_remove, entry.name), { if (confirmRemove) scope.launch { vm.remove(entry.id); onBack() } else confirmRemove = true })
    }
}

/** The text shared for pairing, in the app's language. The three screen names come from the app's own strings. */
fun pairMessage(context: Context, e: GuardianEntry) = context.getString(R.string.share_pair_message, pairLink(e),
    context.getString(SetupR.string.settings_title), context.getString(UnlockR.string.label_partner), context.getString(UnlockR.string.rope_add_partner))

/** The text shared with a one-time code, in the app's language. */
fun codeMessage(context: Context, code: String) = context.getString(R.string.share_code_message, code, untieLink(code),
    context.getString(UnlockR.string.label_untie_early), context.getString(UnlockR.string.label_partner_away))

private fun share(context: Context, text: String) =
    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

private fun copySecret(context: Context, text: String) {
    val clip = ClipData.newPlainText("setup key", text)
    if (Build.VERSION.SDK_INT >= 33) clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
}

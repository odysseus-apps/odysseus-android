package app.odysseus.feature.setup

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.odysseus.core.model.*
import app.odysseus.domain.commitment.CommitmentMachine
import app.odysseus.domain.commitment.PinHasher
import app.odysseus.domain.policy.GateResult
import app.odysseus.domain.policy.PolicyGate
import app.odysseus.domain.support.ImportResult
import app.odysseus.domain.support.QuoteImport
import app.odysseus.platform.device.AppCatalog
import app.odysseus.platform.device.DeviceStatus
import app.odysseus.platform.device.InstalledApp
import app.odysseus.platform.device.PrivateDnsController
import app.odysseus.platform.device.Requirement
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import javax.inject.Inject

enum class SaveOutcome { SAVED, UNLOCK_REQUIRED }

@HiltViewModel
class SetupViewModel @Inject constructor(
    private val config: StateStore<ProtectionConfig>,
    private val commitment: StateStore<Commitment>,
    private val quotes: QuoteRepository,
    private val hasher: PinHasher,
    val status: DeviceStatus,
    val dns: PrivateDnsController,
    private val catalog: AppCatalog,
    val clock: app.odysseus.platform.device.AndroidClock,
) : ViewModel() {
    /** Edits accumulate here; nothing is stored until [save] passes the PolicyGate. */
    val draft = MutableStateFlow(ProtectionConfig.DEFAULT)
    val bound: StateFlow<Boolean> = commitment.flow.map { it.isBound }.stateIn(viewModelScope, SharingStarted.Eagerly, false)
    val apps = MutableStateFlow<List<InstalledApp>>(emptyList())
    val requirements = MutableStateFlow<Map<Requirement, Boolean>>(emptyMap())

    init {
        viewModelScope.launch { draft.value = config.get() }
        viewModelScope.launch { apps.value = withContext(Dispatchers.IO) { catalog.launchable() } }
        refreshRequirements()
    }

    /** Session length for the next tie. */
    val sessionLength = MutableStateFlow(SessionLength.of(kotlin.time.Duration.parse("1d"))!!)
    /** A partner PIN is set once; these fields are used only when none exists yet. */
    val hasPartnerPin: StateFlow<Boolean> = commitment.flow.map { it.partnerPin != null }.stateIn(viewModelScope, SharingStarted.Eagerly, false)
    val pin = MutableStateFlow("")
    val pinAgain = MutableStateFlow("")
    private val pinEntered get() = pin.value.isNotEmpty()
    val pinProblem get() = pinEntered && (pin.value.length != PIN_LENGTH || pin.value != pinAgain.value)

    fun edit(change: (ProtectionConfig) -> ProtectionConfig) = draft.update(change)

    /** Drops unsaved edits: the draft becomes what is stored. */
    suspend fun reload() { draft.value = config.get() }

    fun refreshRequirements() { requirements.value = Requirement.entries.associateWith(status::isMet) }

    /** Tighten freely; loosening while bound is refused and the draft is reset to what is stored. */
    suspend fun save(): SaveOutcome {
        val current = config.get()
        // Release builds have no test mode: it can never be saved as on.
        if (!DebugOptions.ENABLED && draft.value.detection.testMode) draft.update { it.copy(detection = it.detection.copy(testMode = false)) }
        return when (val r = PolicyGate.apply(current, draft.value, commitment.get().isBound)) {
            is GateResult.Applied -> {
                config.update { r.config }
                (r.config.web.dns as? DnsConfig.PrivateDns)?.let { dns.apply(it.hostname) }
                draft.value = r.config
                SaveOutcome.SAVED
            }
            GateResult.UnlockRequired -> { draft.value = current; SaveOutcome.UNLOCK_REQUIRED }
        }
    }

    suspend fun importQuotes(resolver: ContentResolver, uri: Uri): ImportResult = withContext(Dispatchers.IO) {
        val text = resolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
        val type = resolver.getType(uri).orEmpty()
        val result = if (type.contains("csv") || uri.toString().endsWith(".csv", true)) QuoteImport.csv(text) else QuoteImport.txt(text)
        quotes.add(result.quotes)
        result
    }

    suspend fun addPersonalQuote(text: String, theme: Theme) { QuoteImport.personal(text, theme)?.let { quotes.add(listOf(it)) } }

    /** Saves the configuration, stores a first partner PIN if one was entered, and starts the session. */
    suspend fun tie(clock: app.odysseus.core.model.Clock): Boolean {
        if (pinProblem || save() != SaveOutcome.SAVED) return false
        val newPin = pin.value.takeIf { it.isNotEmpty() }
        commitment.update { c ->
            // PBKDF2 runs inside the store update, which DataStore executes off the main thread.
            val withPin = if (newPin != null && c.partnerPin == null) CommitmentMachine.setPin(c, null, newPin, hasher, clock).first else c
            CommitmentMachine.tie(withPin, sessionLength.value, clock, LocalDate.now())
        }
        pin.value = ""; pinAgain.value = ""
        return commitment.get().isBound
    }

    companion object { const val PIN_LENGTH = CommitmentMachine.PIN_LENGTH }
}

package app.odysseus

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import app.odysseus.core.designsystem.Banner
import app.odysseus.core.designsystem.Body
import app.odysseus.core.designsystem.Eyebrow
import app.odysseus.core.designsystem.LogoMark
import app.odysseus.core.designsystem.OdysseusTheme
import app.odysseus.core.designsystem.SecondaryButton
import app.odysseus.feature.setup.SaveOutcome
import app.odysseus.feature.setup.R as SetupR
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import app.odysseus.core.designsystem.ScreenScaffold
import app.odysseus.core.designsystem.SettingRow
import app.odysseus.core.model.Commitment
import app.odysseus.core.model.CommitmentState
import app.odysseus.core.model.StateStore
import app.odysseus.feature.home.BreatheScreen
import app.odysseus.feature.home.HomeScreen
import app.odysseus.feature.setup.EditableSteps
import app.odysseus.feature.setup.SetupStep
import app.odysseus.feature.setup.SetupStepScreen
import app.odysseus.feature.setup.SetupViewModel
import app.odysseus.feature.unlock.UnlockScreen
import app.odysseus.feature.unlock.UnlockChooserScreen
import app.odysseus.feature.unlock.CodeEntryScreen
import app.odysseus.feature.unlock.AddPartnerScreen
import app.odysseus.feature.partner.GuardianHomeScreen
import app.odysseus.feature.partner.AddGuardianScreen
import app.odysseus.feature.partner.GuardianCardScreen
import app.odysseus.feature.partner.R as PartnerR
import app.odysseus.domain.partner.DeepLinkParser
import app.odysseus.domain.partner.Incoming
import android.content.Intent
import androidx.navigation.NavType
import androidx.navigation.navArgument
import app.odysseus.feature.unlock.RopeSettingsScreen
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    @Inject lateinit var commitment: StateStore<Commitment>
    /** A tapped link, a Shared message or a pasted key waiting to be shown on the right screen. Never acted on by itself. */
    private val incoming = mutableStateOf<Incoming>(Incoming.None)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) readIntent(intent)
        val arabic = resources.configuration.locales[0].language == "ar"
        setContent { OdysseusTheme(arabic = arabic) { AppNav(this, commitment, incoming.value) { incoming.value = Incoming.None } } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readIntent(intent)
    }

    private fun readIntent(i: Intent?) {
        incoming.value = when (i?.action) {
            Intent.ACTION_VIEW -> DeepLinkParser.parseLink(i.dataString.orEmpty())
            Intent.ACTION_SEND -> DeepLinkParser.parseText(i.getStringExtra(Intent.EXTRA_TEXT).orEmpty())
            else -> Incoming.None
        }
    }

    /** A visible activity may always start the keep-alive service, so start it here too. */
    override fun onResume() {
        super.onResume()
        app.odysseus.platform.monitor.KeepAliveService.tryStart(this)
    }
}

@Composable
private fun AppNav(activity: ComponentActivity, commitment: StateStore<Commitment>, incoming: Incoming, onHandled: () -> Unit) {
    var start by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { start = if (commitment.get().state == CommitmentState.Setup) "setup/${SetupStep.LANGUAGE}" else "home" }
    val first = start ?: return
    val nav = rememberNavController()
    // One SetupViewModel for the whole wizard (rope choices must survive from Rope to Tie).
    val setup: SetupViewModel = hiltViewModel(activity)
    LaunchedEffect(incoming) {
        when (incoming) {
            is Incoming.Pair -> nav.navigate("settings/partner/add?text=${incoming.token}")
            is Incoming.Untie -> nav.navigate("unlock/code?code=${incoming.code}")
            Incoming.None -> return@LaunchedEffect
        }
        onHandled()
    }
    NavHost(nav, startDestination = first) {
        composable("setup/{step}") { entry ->
            val step = SetupStep.valueOf(entry.arguments?.getString("step") ?: SetupStep.LANGUAGE.name)
            SetupStepScreen(step, setup, wizard = true, onGuardian = { nav.navigate("guardian") }) {
                val next = SetupStep.entries.getOrNull(step.ordinal + 1)
                if (next != null) nav.navigate("setup/$next") else nav.navigate("home") { popUpTo(0) }
            }
        }
        composable("home") { HomeScreen(hiltViewModel(), onSettings = { nav.navigate("settings") }, onUntie = { nav.navigate("unlock") }, onBreathe = { nav.navigate("breathe") },
            onTie = { nav.navigate("tie") }) }
        composable("tie") { SetupStepScreen(SetupStep.TIE, setup, wizard = false) { nav.popBackStack() } }
        composable("settings/rope") { RopeSettingsScreen(hiltViewModel(), onAddPartner = { nav.navigate("settings/partner/add") }) { nav.popBackStack() } }
        composable("settings/partner/add?text={text}", arguments = listOf(navArgument("text") { type = NavType.StringType; nullable = true; defaultValue = null })) { entry ->
            AddPartnerScreen(hiltViewModel(), entry.arguments?.getString("text")) { nav.popBackStack() }
        }
        composable("guardian") { GuardianHomeScreen(hiltViewModel(), onAdd = { nav.navigate("guardian/add") }, onOpen = { nav.navigate("guardian/card/$it") }) { nav.popBackStack() } }
        composable("guardian/add") { AddGuardianScreen(hiltViewModel(), onCreated = { id -> nav.navigate("guardian/card/$id") { popUpTo("guardian/add") { inclusive = true } } }) { nav.popBackStack() } }
        composable("guardian/card/{id}") { entry -> GuardianCardScreen(hiltViewModel(), entry.arguments?.getString("id").orEmpty()) { nav.popBackStack() } }
        composable("breathe") { BreatheScreen { nav.popBackStack() } }
        composable("unlock") {
            UnlockChooserScreen(hiltViewModel(), onHere = { nav.navigate("unlock/pin") { popUpTo("unlock") { inclusive = true } } },
                onAway = { nav.navigate("unlock/code") { popUpTo("unlock") { inclusive = true } } }) { nav.popBackStack() }
        }
        composable("unlock/pin") { UnlockScreen(hiltViewModel()) { nav.popBackStack() } }
        composable("unlock/code?code={code}", arguments = listOf(navArgument("code") { type = NavType.StringType; nullable = true; defaultValue = null })) { entry ->
            CodeEntryScreen(hiltViewModel(), entry.arguments?.getString("code")) { nav.popBackStack() }
        }
        composable("settings") { entry ->
            // A page saved with Save comes back here with its outcome, shown once as a banner.
            val handle = entry.savedStateHandle
            val outcome by handle.getStateFlow<String?>(SAVE_RESULT, null).collectAsState()
            SettingsList(commitment, outcome?.let(SaveOutcome::valueOf), onShown = { handle[SAVE_RESULT] = null },
                onRope = { nav.navigate("settings/rope") }, onAbout = { nav.navigate("settings/about") }, onGuardian = { nav.navigate("guardian") }) { step -> nav.navigate("settings/$step") }
        }
        composable("settings/about") { AboutScreen { nav.popBackStack() } }
        composable("settings/{step}") { entry ->
            SetupStepScreen(SetupStep.valueOf(entry.arguments?.getString("step")!!), setup, wizard = false,
                onSaved = { r -> nav.previousBackStackEntry?.savedStateHandle?.set(SAVE_RESULT, r.name); nav.popBackStack() }) { nav.popBackStack() }
        }
    }
}

private const val SAVE_RESULT = "save_result"

@Composable
private fun SettingsList(commitment: StateStore<Commitment>, outcome: SaveOutcome?, onShown: () -> Unit, onRope: () -> Unit, onAbout: () -> Unit, onGuardian: () -> Unit, open: (SetupStep) -> Unit) {
    val tied by commitment.flow.map { it.isBound }.collectAsState(false)
    // Keep the banner visible for a few seconds, then clear it so it is not shown again.
    var shown by remember { mutableStateOf<SaveOutcome?>(null) }
    LaunchedEffect(outcome) { if (outcome != null) { shown = outcome; onShown(); delay(4_000); shown = null } }
    SettingsListContent(tied, shown, onRope, onAbout, open, onGuardian)
}

@Composable
internal fun SettingsListContent(tied: Boolean, shown: SaveOutcome?, onRope: () -> Unit, onAbout: () -> Unit, open: (SetupStep) -> Unit, onGuardian: () -> Unit = {}) {
    val labels = mapOf(SetupStep.LANGUAGE to R.string.settings_language, SetupStep.FILTER to R.string.settings_filter, SetupStep.RESPONSE to R.string.settings_response,
        SetupStep.APPS to R.string.settings_apps, SetupStep.CHART to R.string.settings_chart, SetupStep.HARBOR to R.string.settings_harbor)
    ScreenScaffold(null, stringResource(SetupR.string.settings_title)) {
        shown?.let { Banner(stringResource(if (it == SaveOutcome.SAVED) SetupR.string.saved else SetupR.string.untie_first), it == SaveOutcome.SAVED) }
        if (tied) Body(stringResource(SetupR.string.settings_bound))
        (listOf(SetupStep.LANGUAGE) + EditableSteps).forEach { step -> SettingRow(stringResource(labels.getValue(step)), Modifier.clickable { open(step) }) { Text("›") } }
        SettingRow(stringResource(R.string.settings_rope), Modifier.clickable(onClick = onRope)) { Text("›") }
        SettingRow(stringResource(PartnerR.string.guardian_entry), Modifier.clickable(onClick = onGuardian)) { Text("›") }
        SettingRow(stringResource(R.string.settings_about), Modifier.clickable(onClick = onAbout)) { Text("›") }
    }
}

/** What Odysseus is, how it treats your data, and whose work it builds on. */
@Composable
internal fun AboutScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty() }
    ScreenScaffold(null, stringResource(R.string.about_title), actions = { SecondaryButton(stringResource(SetupR.string.done), onDone) }) {
        LogoMark(88.dp)
        Body(stringResource(R.string.about_version, version))
        listOf(R.string.about_idea_title to R.string.about_idea, R.string.about_privacy_title to R.string.about_privacy,
            R.string.about_how_title to R.string.about_how, R.string.about_credits_title to R.string.about_credits).forEach { (title, body) ->
            Eyebrow(stringResource(title))
            Body(stringResource(body), muted = false)
        }
    }
}

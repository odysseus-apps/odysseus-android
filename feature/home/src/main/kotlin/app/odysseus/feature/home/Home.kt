package app.odysseus.feature.home

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.border
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import app.odysseus.core.designsystem.LogoMark
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import app.odysseus.core.designsystem.Body
import app.odysseus.core.designsystem.countdownText
import app.odysseus.core.designsystem.BreathingWave
import app.odysseus.core.designsystem.Eyebrow
import app.odysseus.core.designsystem.PrimaryButton
import app.odysseus.core.designsystem.ScreenScaffold
import app.odysseus.core.designsystem.SecondaryButton
import app.odysseus.core.designsystem.Wordmark
import app.odysseus.core.designsystem.SettingRow
import app.odysseus.core.model.ActivityLog
import app.odysseus.core.model.ActivityType
import app.odysseus.core.model.Commitment
import app.odysseus.core.model.CommitmentState
import app.odysseus.core.model.PackageName
import app.odysseus.core.model.ProtectionConfig
import app.odysseus.core.model.StateStore
import app.odysseus.domain.activity.ActivityStats
import app.odysseus.domain.activity.StatsSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.delay
import app.odysseus.domain.enforcement.EnforcementState
import app.odysseus.platform.device.AndroidClock
import kotlin.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/** A paused app and the time left on its penalty. */
data class PausedApp(val pkg: PackageName, val left: Duration)

data class HomeState(
    val commitment: Commitment, val stats: StatsSummary?, val journal: PackageName?,
    /** Time left in the current session (the timer chosen when tying), live. */
    val sessionLeft: Duration?,
    /** One timer per paused app, live. */
    val paused: List<PausedApp>,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    commitment: StateStore<Commitment>, config: StateStore<ProtectionConfig>, enforcement: StateStore<EnforcementState>,
    log: ActivityLog, clock: AndroidClock,
) : ViewModel() {
    private val ticker = flow { while (true) { emit(Unit); delay(1_000) } }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val stats: Flow<StatsSummary> = commitment.flow.flatMapLatest { c ->
        val since = c.boundSince ?: LocalDate.now(); val zone = ZoneId.systemDefault()
        log.since(since.atStartOfDay(zone).toInstant().toEpochMilli()).map { ActivityStats.summarize(it, since, LocalDate.now(), zone) }
    }

    val state: Flow<HomeState> = combine(commitment.flow, config.flow, enforcement.flow, stats, ticker) { c, cfg, e, st, _ ->
        val now = clock.now()
        val session = (c.state as? CommitmentState.Locked)?.session?.tick(now.now, now.boot)?.remaining
        val paused = e.suspensions.mapNotNull { (pkg, cd) -> cd.tick(now.now, now.boot).takeUnless { it.isDone }?.let { PausedApp(pkg, it.remaining) } }
        HomeState(c, st, cfg.apps.journal, session, paused.sortedBy { it.left })
    }
}

@Composable
fun HomeScreen(vm: HomeViewModel, onSettings: () -> Unit, onUntie: () -> Unit, onBreathe: () -> Unit, onTie: () -> Unit) {
    val s by vm.state.collectAsState(null)
    val context = LocalContext.current
    s?.let { HomeContent(it, onSettings, onUntie, onBreathe, onTie, onJournal = { pkg -> openApp(context, pkg) }) }
}

/** Stateless home, so it can be previewed and screenshot-tested. */
@Composable
fun HomeContent(state: HomeState, onSettings: () -> Unit, onUntie: () -> Unit, onBreathe: () -> Unit, onTie: () -> Unit, onJournal: (PackageName) -> Unit) {
    val context = LocalContext.current
    val tied = state.commitment.isBound
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().padding(horizontal = 20.dp)) {
        // Header
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Wordmark(Modifier.weight(1f))
            Text(stringResource(R.string.settings), Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onSettings)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(50)).padding(horizontal = 14.dp, vertical = 6.dp),
                style = MaterialTheme.typography.labelLarge)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            StatusCard(tied, state.sessionLeft, hasPin = state.commitment.partnerPin != null)
            if (tied && state.paused.isNotEmpty()) PausedCard(state.paused, context)
            state.stats?.let { st ->
                Eyebrow(stringResource(R.string.voyage))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Tile(st.protectedDays, stringResource(R.string.days_at_sea), Modifier.weight(1f))
                    Tile(st.cleanDays, stringResource(R.string.calm_days), Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Tile(listOf(ActivityType.VISUAL, ActivityType.WEB, ActivityType.PRIVATE_TAB).sumOf { st.today.getValue(it) }, stringResource(R.string.steered_today), Modifier.weight(1f))
                    Tile(st.today.getValue(ActivityType.TAMPER), stringResource(R.string.rope_pulls), Modifier.weight(1f))
                }
            }
        }
        // Actions
        Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f)) { SecondaryButton(stringResource(R.string.breathe), onBreathe) }
                state.journal?.let { j -> Box(Modifier.weight(1f)) { SecondaryButton(stringResource(R.string.journal), { onJournal(j) }) } }
            }
            when {
                !tied -> PrimaryButton(stringResource(R.string.tie_again), onTie)
                state.commitment.partnerPin != null -> PrimaryButton(stringResource(R.string.untie), onUntie)
            }
        }
    }
}

/** The heart of home: tied with the session clock, or free. */
@Composable
private fun StatusCard(tied: Boolean, left: Duration?, hasPin: Boolean) =
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surface)
        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp)).padding(vertical = 28.dp, horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LogoMark(72.dp)
        Text(stringResource(if (tied) R.string.on_watch else R.string.untied_status),
            Modifier.clip(RoundedCornerShape(50)).border(1.dp, MaterialTheme.colorScheme.onBackground, RoundedCornerShape(50)).padding(horizontal = 14.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelSmall)
        if (tied && left != null) {
            Text(clock(left), style = MaterialTheme.typography.displaySmall.copy(fontSize = 44.sp))
            Text(stringResource(R.string.session_left), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!hasPin) Text(stringResource(R.string.unties_by_itself), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        } else {
            Text(stringResource(R.string.free_title), style = MaterialTheme.typography.headlineMedium)
            Text(stringResource(R.string.free_caption), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }

/** One row per paused app: icon, name, its own timer. */
@Composable
private fun PausedCard(paused: List<PausedApp>, context: Context) =
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surface)
        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Eyebrow(stringResource(R.string.paused_apps))
        paused.forEach { p ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                appIcon(context, p.pkg)?.let { Image(it, null, Modifier.size(32.dp).clip(RoundedCornerShape(8.dp))) }
                    ?: Box(Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.outline))
                Text(appLabel(context, p.pkg), Modifier.weight(1f).padding(horizontal = 12.dp), style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                Text(clock(p.left), style = MaterialTheme.typography.titleMedium)
            }
        }
    }

@Composable
private fun Tile(value: Int, label: String, modifier: Modifier) =
    Column(modifier.clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surface)
        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp)).padding(16.dp)) {
        Text(value.toString(), style = MaterialTheme.typography.headlineMedium)
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

private fun appIcon(context: Context, pkg: PackageName): ImageBitmap? =
    runCatching { context.packageManager.getApplicationIcon(pkg.value).toBitmap(96, 96).asImageBitmap() }.getOrNull()

private fun appLabel(context: Context, pkg: PackageName): String =
    runCatching { context.packageManager.getApplicationLabel(context.packageManager.getApplicationInfo(pkg.value, 0)).toString() }.getOrDefault(pkg.value)

@Composable
fun BreatheScreen(onClose: () -> Unit) =
    ScreenScaffold(null, stringResource(R.string.breathe_title), center = true, actions = { PrimaryButton(stringResource(R.string.close), onClose) }) {
        BreathingWave(); Body(stringResource(R.string.breathe_body), center = true)
    }

private fun clock(d: Duration): String = countdownText(d)

private fun openApp(context: Context, pkg: PackageName) {
    context.packageManager.getLaunchIntentForPackage(pkg.value)?.let { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

package app.odysseus.feature.intervention

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import app.odysseus.core.designsystem.Body
import app.odysseus.core.designsystem.countdownText
import app.odysseus.core.designsystem.BreathingWave
import app.odysseus.core.designsystem.OdysseusTheme
import app.odysseus.core.designsystem.PrimaryButton
import app.odysseus.core.designsystem.ScreenScaffold
import app.odysseus.core.designsystem.SecondaryButton
import app.odysseus.core.model.Intervention
import app.odysseus.core.model.Quote
import kotlinx.coroutines.delay
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** What the user can do from an intervention. Every action also dismisses the overlay. */
data class InterventionActions(val back: () -> Unit, val home: () -> Unit, val journal: (() -> Unit)?)

/** The white screen shown over the app. Interventions are the only white screens in Odysseus. */
@Composable
fun InterventionScreen(intervention: Intervention, quote: Quote?, arabic: Boolean, actions: InterventionActions) {
    OdysseusTheme(arabic = arabic, inverted = true) {
        when (intervention) {
            is Intervention.Warning -> Warning(intervention, quote, actions)
            is Intervention.Suspended -> Timed(stringResource(R.string.iv_suspended_eyebrow), stringResource(R.string.iv_suspended_title),
                stringResource(R.string.iv_suspended_body), intervention.remaining, quote, actions)
            is Intervention.AppBlocked -> Simple(stringResource(R.string.iv_blocked_eyebrow), stringResource(R.string.iv_blocked_title), stringResource(R.string.iv_blocked_body), quote, actions)
            is Intervention.PrivateTabWarning -> Simple(stringResource(R.string.iv_private_eyebrow), stringResource(R.string.iv_private_title), stringResource(R.string.iv_private_body), quote, actions)
            is Intervention.Countdown -> Fog(intervention.seconds, actions)
            is Intervention.TamperBlocked -> Timed(stringResource(R.string.iv_tamper_eyebrow), stringResource(R.string.iv_tamper_title),
                stringResource(R.string.iv_tamper_body), intervention.remaining, quote, actions)
        }
    }
}

@Composable
private fun Warning(w: Intervention.Warning, quote: Quote?, a: InterventionActions) {
    var left by remember { mutableIntStateOf(BREATH_SECONDS) }
    LaunchedEffect(Unit) { while (left > 0) { delay(1_000); left-- } }
    ScreenScaffold(stringResource(R.string.iv_warning_eyebrow, w.step, w.of), stringResource(R.string.iv_warning_title), center = true, actions = {
        PrimaryButton(stringResource(R.string.iv_go_back), a.back, enabled = left == 0)
        a.journal?.let { SecondaryButton(stringResource(R.string.iv_journal), it) }
    }) {
        Body(stringResource(R.string.iv_warning_body), center = true)
        BreathingWave()
        Text(if (left > 0) left.toString() else "✓", style = MaterialTheme.typography.displaySmall)
        Body(stringResource(if ((BREATH_SECONDS - left) % 8 < 4) R.string.iv_breathe_in else R.string.iv_breathe_out), center = true)
        QuoteBlock(quote)
    }
}

@Composable
private fun Timed(eyebrow: String, title: String, body: String, remaining: Duration, quote: Quote?, a: InterventionActions) {
    var left by remember(remaining) { mutableStateOf(remaining) }
    LaunchedEffect(remaining) { while (left > Duration.ZERO) { delay(1_000); left -= 1.seconds } }
    ScreenScaffold(eyebrow, title, center = true, actions = {
        PrimaryButton(stringResource(R.string.iv_home), a.home)
        a.journal?.let { SecondaryButton(stringResource(R.string.iv_journal), it) }
    }) {
        Text(clock(left), style = MaterialTheme.typography.displaySmall)
        Body(body, center = true)
        QuoteBlock(quote)
    }
}

@Composable
private fun Simple(eyebrow: String, title: String, body: String, quote: Quote?, a: InterventionActions) =
    ScreenScaffold(eyebrow, title, center = true, actions = {
        PrimaryButton(stringResource(R.string.iv_safe_waters), a.back)
        a.journal?.let { SecondaryButton(stringResource(R.string.iv_journal), it) }
    }) { Body(body, center = true); QuoteBlock(quote) }

@Composable
private fun Fog(seconds: Int, a: InterventionActions) {
    var left by remember { mutableIntStateOf(seconds) }
    LaunchedEffect(Unit) { while (left > 0) { delay(1_000); left-- }; a.back() }
    ScreenScaffold(stringResource(R.string.iv_fog_eyebrow), stringResource(R.string.iv_fog_title), center = true,
        actions = { PrimaryButton(stringResource(R.string.iv_go_back), a.back); a.journal?.let { SecondaryButton(stringResource(R.string.iv_journal), it) } }) {
        Body(stringResource(R.string.iv_fog_body, left), center = true)
    }
}

@Composable
private fun QuoteBlock(quote: Quote?) {
    quote ?: return
    Text(quote.text, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
    listOfNotNull(quote.author, quote.source).joinToString(" · ").takeIf(String::isNotEmpty)?.let { Body(it, center = true) }
}

private fun clock(d: Duration): String = countdownText(d)

private const val BREATH_SECONDS = 10

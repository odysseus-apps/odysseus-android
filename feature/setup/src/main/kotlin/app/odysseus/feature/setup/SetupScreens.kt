package app.odysseus.feature.setup

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.clickable
import androidx.core.os.LocaleListCompat
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.odysseus.core.designsystem.Body
import app.odysseus.core.designsystem.HoldToConfirmButton
import app.odysseus.core.designsystem.LogoMark
import app.odysseus.core.designsystem.PrimaryButton
import app.odysseus.core.designsystem.ScreenScaffold
import app.odysseus.core.designsystem.SecondaryButton
import app.odysseus.core.designsystem.SettingRow
import app.odysseus.core.model.*
import app.odysseus.platform.device.Requirement
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

/** Wizard order. The editable steps are reused as settings pages. */
enum class SetupStep { LANGUAGE, STORY, SHIP, FILTER, RESPONSE, APPS, CHART, HARBOR, ROPE, TIE }
val EditableSteps = listOf(SetupStep.FILTER, SetupStep.RESPONSE, SetupStep.APPS, SetupStep.CHART, SetupStep.HARBOR)

/** True during the first-run tour: titles use the mythic voice. Settings and the rest of the app use practical words. */
internal val LocalTour = staticCompositionLocalOf { false }

/** Mythic wording in the tour, practical wording everywhere else. */
@Composable
internal fun tourText(tour: Int, plain: Int): String = stringResource(if (LocalTour.current) tour else plain)

/**
 * [wizard] = the first-run tour: Continue saves and moves on. Otherwise (Settings) Save stores the page and hands the
 * outcome to [onSaved], which returns to the Settings list and shows it there.
 */
@Composable
fun SetupStepScreen(step: SetupStep, vm: SetupViewModel, wizard: Boolean, onSaved: (SaveOutcome) -> Unit = {}, onGuardian: (() -> Unit)? = null, onNext: () -> Unit) {
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    val refused = stringResource(R.string.untie_first)
    // A Settings page starts from what is stored, so leaving one page unsaved never leaks into the next.
    LaunchedEffect(step, wizard) { if (!wizard) vm.reload() }
    val eyebrow = if (wizard) stringResource(R.string.step, step.ordinal + 1, SetupStep.entries.size) else null
    val save: () -> Unit = { scope.launch {
        val r = vm.save()
        when { !wizard -> onSaved(r); r == SaveOutcome.SAVED -> onNext(); else -> message = refused }
    } }
    val primary: @Composable () -> Unit = { PrimaryButton(stringResource(if (wizard) R.string.continue_ else R.string.save), save) }
    CompositionLocalProvider(LocalTour provides wizard) { StepContent(step, vm, wizard, eyebrow, message, primary, onNext, onGuardian) }
}

@Composable
private fun StepContent(step: SetupStep, vm: SetupViewModel, wizard: Boolean, eyebrow: String?, message: String?, primary: @Composable () -> Unit, onNext: () -> Unit, onGuardian: (() -> Unit)? = null) {
    when (step) {
        SetupStep.LANGUAGE -> Language(eyebrow, wizard, onNext, onGuardian)
        SetupStep.STORY -> Story(onNext)
        SetupStep.SHIP -> Ship(vm, eyebrow, onNext)
        SetupStep.FILTER -> Filter(vm, eyebrow, message, primary)
        SetupStep.RESPONSE -> Response(vm, eyebrow, message, primary)
        SetupStep.APPS -> Apps(vm, eyebrow, message, primary)
        SetupStep.CHART -> Chart(vm, eyebrow, message, primary)
        SetupStep.HARBOR -> Harbor(vm, eyebrow, message, primary)
        SetupStep.ROPE -> Rope(eyebrow, onNext, vm)
        SetupStep.TIE -> Tie(vm, eyebrow, onNext)
    }
}

private const val ARABIC_LATIN_DIGITS = "ar-u-nu-latn"

/** App language: system default (preselected), English or Arabic. Stored by AndroidX per-app locales; applying recreates the screen. */
@Composable
private fun Language(eyebrow: String?, wizard: Boolean, onNext: () -> Unit, onGuardian: (() -> Unit)? = null) {
    var selected by remember { mutableStateOf(AppCompatDelegate.getApplicationLocales().toLanguageTags().substringBefore(',').let { if (it == "ar") ARABIC_LATIN_DIGITS else it }) }
    ScreenScaffold(eyebrow, stringResource(R.string.language_title), actions = {
        PrimaryButton(stringResource(if (wizard) R.string.continue_ else R.string.done), onNext)
        if (wizard && onGuardian != null) SecondaryButton(stringResource(R.string.guardian_link), onGuardian)
    }) {
        // Arabic with Latin digits ("-u-nu-latn"): the user chose Western 0-9 for the Arabic UI.
        Chips(listOf("" to stringResource(R.string.language_system), "en" to "English", ARABIC_LATIN_DIGITS to "العربية"), { it == selected }) { tag ->
            selected = tag
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
        }
    }
}

@Composable
private fun Story(onNext: () -> Unit) {
    var page by remember { mutableStateOf(0) }
    StoryContent(page, onNext = { if (page < STORY_PAGES - 1) page++ else onNext() })
}

private const val STORY_PAGES = 3

/** One page of the first-run tour (0..2). Mythic voice by design. */
@Composable
fun StoryContent(page: Int, onNext: () -> Unit) {
    val pages = listOf(
        Triple(R.string.story1_eyebrow, R.string.story1_title, R.string.story1_body),
        Triple(R.string.story2_eyebrow, R.string.story2_title, R.string.story2_body),
        Triple(R.string.story3_eyebrow, R.string.story3_title, R.string.story3_body),
    )
    val (e, t, b) = pages[page]
    ScreenScaffold(stringResource(e), stringResource(t), actions = {
        PrimaryButton(stringResource(if (page == pages.lastIndex) R.string.set_sail else R.string.continue_), onNext)
    }) {
        if (page == 0) LogoMark(120.dp)
        Body(stringResource(b))
        Text("●".repeat(page + 1) + "○".repeat(pages.size - page - 1), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Ship(vm: SetupViewModel, eyebrow: String?, onNext: () -> Unit) {
    val context = LocalContext.current
    val met by vm.requirements.collectAsState()
    LifecycleResumeEffect(Unit) { vm.refreshRequirements(); onPauseOrDispose { } }
    val labels = requirementLabels()
    ScreenScaffold(eyebrow, tourText(R.string.ship_title_tour, R.string.ship_title), actions = { PrimaryButton(stringResource(R.string.continue_), onNext) }) {
        if (vm.status.needsRestrictedSettingsStep && met[Requirement.ACCESSIBILITY] != true) {
            Text(stringResource(R.string.restricted_title), style = MaterialTheme.typography.titleMedium)
            Body(stringResource(R.string.restricted_body))
            SecondaryButton(stringResource(R.string.open_app_info), { context.startActivity(vm.status.appInfoIntent()) })
        }
        labels.forEach { (req, label) ->
            SettingRow(label, Modifier.clickable { if (met[req] != true) context.startActivity(vm.status.fixIntent(req)) }) {
                Text(stringResource(if (met[req] == true) R.string.done else R.string.set_up), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun Filter(vm: SetupViewModel, eyebrow: String?, message: String?, primary: @Composable () -> Unit) {
    val c by vm.draft.collectAsState()
    ScreenScaffold(eyebrow, tourText(R.string.filter_title_tour, R.string.filter_title), actions = { message?.let { Body(it) }; primary() }) {
        Toggle(stringResource(R.string.filter_explicit), checked = true, enabled = false) {}
        Toggle(stringResource(R.string.filter_revealing), c.detection.revealing) { v -> vm.edit { it.copy(detection = it.detection.copy(revealing = v)) } }
        Toggle(stringResource(R.string.filter_borderline), c.detection.borderline) { v -> vm.edit { it.copy(detection = it.detection.copy(borderline = v)) } }
        DebugToggles(vm)
    }
}

@Composable
private fun Response(vm: SetupViewModel, eyebrow: String?, message: String?, primary: @Composable () -> Unit) {
    val c by vm.draft.collectAsState()
    ScreenScaffold(eyebrow, tourText(R.string.response_title_tour, R.string.response_title), actions = { message?.let { Body(it) }; primary() }) {
        if (LocalTour.current) Body(stringResource(R.string.response_intro_tour))
        Section(stringResource(R.string.response_warnings))
        Chips(EnforcementPolicy.WARNINGS.map { it to it.toString() }, { it == c.enforcement.warningsBeforeSuspend }) { w ->
            c.enforcement.withWarnings(w)?.let { p -> vm.edit { it.copy(enforcement = p) } }
        }
        Section(stringResource(R.string.response_anchor))
        Chips(listOf(5, 15, 30, 60, 120).map { it.minutes to durationLabel(it.minutes) }, { it == c.enforcement.suspendFor }) { d ->
            c.enforcement.withSuspendFor(d)?.let { p -> vm.edit { it.copy(enforcement = p) } }
        }
        Section(stringResource(R.string.response_settings_lock))
        Chips(listOf(5.minutes, 15.minutes, 30.minutes, 1.hours, 2.hours, 6.hours, 24.hours).map { it to durationLabel(it) }, { it == c.enforcement.settingsLock }) { d ->
            c.enforcement.withSettingsLock(d)?.let { p -> vm.edit { it.copy(enforcement = p) } }
        }
        Body(stringResource(R.string.response_settings_lock_note))
    }
}

@Composable
private fun Apps(vm: SetupViewModel, eyebrow: String?, message: String?, primary: @Composable () -> Unit) {
    val c by vm.draft.collectAsState(); val apps by vm.apps.collectAsState(); val bound by vm.bound.collectAsState()
    var picking by remember { mutableStateOf(false) }
    ScreenScaffold(eyebrow, tourText(R.string.apps_title_tour, R.string.apps_title), actions = { message?.let { Body(it) }; primary() }) {
        Section(stringResource(R.string.journal_pick))
        Body(stringResource(R.string.journal_explain))
        JournalCard(apps.firstOrNull { it.pkg == c.apps.journal }, canChange = !bound, onChoose = { picking = true })
        Section(stringResource(R.string.apps_section))
        Body(stringResource(R.string.apps_body))
        apps.filter { it.pkg != c.apps.journal }.forEach { app ->
            val mode = c.apps.modeOf(app.pkg)
            SettingRow(app.label, Modifier.clickable { vm.edit { it.copy(apps = cycle(it.apps, app.pkg, mode)) } }) {
                Text(when (mode) {
                    AppMode.BLOCKED -> stringResource(R.string.mode_blocked)
                    AppMode.EXEMPT -> stringResource(R.string.mode_exempt)
                    else -> ""
                }, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    if (picking) JournalPicker(apps, c.apps.journal, onDismiss = { picking = false }) { pkg ->
        vm.edit { it.copy(apps = it.apps.withJournal(pkg)) }; picking = false
    }
}

private fun cycle(rules: AppRules, pkg: PackageName, mode: AppMode?) = when (mode) {
    null -> rules.withMode(pkg, AppMode.BLOCKED)
    AppMode.BLOCKED -> rules.withMode(pkg, AppMode.EXEMPT)
    else -> rules.without(pkg)
}

@Composable
private fun Chart(vm: SetupViewModel, eyebrow: String?, message: String?, primary: @Composable () -> Unit) {
    val c by vm.draft.collectAsState(); val context = LocalContext.current
    var word by remember { mutableStateOf("") }; var site by remember { mutableStateOf("") }
    var host by remember(c.web.dns) { mutableStateOf((c.web.dns as? DnsConfig.PrivateDns)?.hostname?.value.orEmpty()) }
    ScreenScaffold(eyebrow, tourText(R.string.chart_title_tour, R.string.chart_title), actions = { message?.let { Body(it) }; primary() }) {
        if (LocalTour.current) Body(stringResource(R.string.chart_intro_tour))
        Section(stringResource(R.string.chart_lists))
        Chips(listOf(BuiltInList.EN_CORE to stringResource(R.string.list_en), BuiltInList.AR_CORE to stringResource(R.string.list_ar),
            BuiltInList.AR_DIALECT to stringResource(R.string.list_dialect)), { it in c.web.builtInLists }) { l ->
            vm.edit { it.copy(web = it.web.copy(builtInLists = if (l in it.web.builtInLists) it.web.builtInLists - l else it.web.builtInLists + l)) }
        }
        Section(stringResource(R.string.chart_site_lists))
        Body(stringResource(R.string.chart_site_lists_body))
        Chips(listOf(SiteList.ADULT to stringResource(R.string.sites_adult), SiteList.GAMBLING to stringResource(R.string.sites_gambling),
            SiteList.SOCIAL to stringResource(R.string.sites_social)), { it in c.web.siteLists }) { l ->
            vm.edit { it.copy(web = it.web.copy(siteLists = if (l in it.web.siteLists) it.web.siteLists - l else it.web.siteLists + l)) }
        }
        Section(stringResource(R.string.chart_words))
        Field(word, { word = it }, "…")
        SecondaryButton(stringResource(R.string.add), { if (word.isNotBlank()) { vm.edit { it.copy(web = it.web.copy(personalTerms = it.web.personalTerms + word.trim().lowercase())) }; word = "" } })
        Chips(c.web.personalTerms.sorted().map { it to "✕ $it" }, { false }) { t -> vm.edit { it.copy(web = it.web.copy(personalTerms = it.web.personalTerms - t)) } }
        Section(stringResource(R.string.chart_sites))
        Field(site, { site = it }, stringResource(R.string.site_hint))
        SecondaryButton(stringResource(R.string.site_block), { addSite(vm, site, Effect.DENY); site = "" })
        SecondaryButton(stringResource(R.string.site_allow), { addSite(vm, site, Effect.ALLOW); site = "" })
        Chips(c.web.urlRules.map { it to "✕ ${if (it.effect == Effect.ALLOW) "✓" else "⛔"} ${it.pattern}" }, { false }) { r -> vm.edit { it.copy(web = it.web.copy(urlRules = it.web.urlRules - r)) } }
        DnsGuide(vm, c, host) { host = it }
    }
}

/**
 * Private DNS is set by the user in the phone's own Settings; Odysseus only stores the same hostname to recognise
 * an attempt to change it. While tied, a saved hostname is read-only.
 */
@Composable
private fun DnsGuide(vm: SetupViewModel, c: ProtectionConfig, host: String, onHost: (String) -> Unit) {
    val context = LocalContext.current; val bound by vm.bound.collectAsState()
    val saved = (c.web.dns as? DnsConfig.PrivateDns)?.hostname?.value
    val locked = bound && saved != null
    Section(stringResource(R.string.chart_dns))
    Body(stringResource(R.string.dns_why))
    listOf(R.string.dns_step1, R.string.dns_step2, R.string.dns_step3).forEachIndexed { n, step ->
        androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
            Text("${n + 1}", style = MaterialTheme.typography.titleMedium)
            Body(stringResource(step), muted = false)
        }
    }
    SecondaryButton(stringResource(R.string.dns_open), { context.startActivity(vm.dns.settingsIntent()) })
    if (locked) {
        Text(saved!!, style = MaterialTheme.typography.titleMedium)
        Body(stringResource(R.string.dns_locked))
        return
    }
    Body(stringResource(R.string.dns_examples))
    Chips(DNS_EXAMPLES.map { it to it }, { it == host }) { onHost(it) }
    Field(host, onHost, stringResource(R.string.dns_hint))
    val parsed = Hostname.parse(host)
    if (host.isNotBlank() && parsed == null) Body(stringResource(R.string.dns_invalid))
    val scope = rememberCoroutineScope()
    var feedback by remember { mutableStateOf<String?>(null) }
    val savedFmt = stringResource(R.string.dns_saved); val removed = stringResource(R.string.dns_removed); val refused = stringResource(R.string.untie_first)
    SecondaryButton(stringResource(if (saved == null) R.string.dns_save else R.string.dns_update), {
        scope.launch {
            vm.edit { it.copy(web = it.web.copy(dns = parsed?.let { h -> DnsConfig.PrivateDns(h) } ?: DnsConfig.None)) }
            feedback = when {
                vm.save() != SaveOutcome.SAVED -> refused
                parsed != null -> savedFmt.format(parsed.value)
                else -> removed
            }
        }
    }, enabled = host.isBlank() || parsed != null)
    feedback?.let { Body(it, muted = false) }
}

/** Well-known family filters (DNS-over-TLS hostnames) the user can type into Private DNS. */
private val DNS_EXAMPLES = listOf("family.cloudflare-dns.com", "family.adguard-dns.com", "adult-filter-dns.cleanbrowsing.org")

private fun addSite(vm: SetupViewModel, raw: String, effect: Effect) {
    val kind = when { raw.contains('*') -> UrlRuleKind.WILDCARD; raw.contains('/') -> UrlRuleKind.URL_PREFIX; else -> UrlRuleKind.DOMAIN }
    UrlRule.parse(kind, raw, effect)?.let { r -> vm.edit { it.copy(web = it.web.copy(urlRules = it.web.urlRules + r)) } }
}

@Composable
private fun Harbor(vm: SetupViewModel, eyebrow: String?, message: String?, primary: @Composable () -> Unit) {
    val c by vm.draft.collectAsState(); val context = LocalContext.current; val scope = rememberCoroutineScope()
    var info by remember { mutableStateOf<String?>(null) }; var own by remember { mutableStateOf("") }
    val importedFmt = stringResource(R.string.harbor_imported)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch { val r = vm.importQuotes(context.contentResolver, uri); info = importedFmt.format(r.quotes.size, r.errors.size) }
    }
    ScreenScaffold(eyebrow, tourText(R.string.harbor_title_tour, R.string.harbor_title), actions = { message?.let { Body(it) }; primary() }) {
        if (LocalTour.current) Body(stringResource(R.string.harbor_intro_tour))
        Section(stringResource(R.string.harbor_collections))
        Chips(listOf(QuoteCollection.ENGLISH to R.string.col_english, QuoteCollection.ARABIC to R.string.col_arabic, QuoteCollection.ISLAMIC to R.string.col_islamic,
            QuoteCollection.IMPORTED to R.string.col_imported, QuoteCollection.PERSONAL to R.string.col_personal).map { it.first to stringResource(it.second) }, { it in c.support.collections }) { q ->
            vm.edit { it.copy(support = it.support.copy(collections = if (q in it.support.collections) it.support.collections - q else it.support.collections + q)) }
        }
        Section(stringResource(R.string.harbor_themes))
        Chips(listOf(Theme.HOPE to R.string.theme_hope, Theme.STRIVING to R.string.theme_striving, Theme.AWE to R.string.theme_awe).map { it.first to stringResource(it.second) }, { it in c.support.themes }) { t ->
            vm.edit { it.copy(support = it.support.copy(themes = if (t in it.support.themes) it.support.themes - t else it.support.themes + t)) }
        }
        SecondaryButton(stringResource(R.string.harbor_import), { picker.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain")) })
        info?.let { Body(it) }
        Section(stringResource(R.string.harbor_personal))
        Field(own, { own = it }, "…")
        SecondaryButton(stringResource(R.string.add), { scope.launch { vm.addPersonalQuote(own, Theme.HOPE); own = "" } })
    }
}

@Composable
private fun Rope(eyebrow: String?, onNext: () -> Unit, vm: SetupViewModel) {
    val hasPin by vm.hasPartnerPin.collectAsState(); val pin by vm.pin.collectAsState(); val again by vm.pinAgain.collectAsState()
    ScreenScaffold(eyebrow, tourText(R.string.rope_title_tour, R.string.rope_title), actions = {
        if (vm.pinProblem) Body(stringResource(R.string.rope_pins_differ))
        PrimaryButton(stringResource(R.string.continue_), { if (!vm.pinProblem) onNext() })
    }) {
        Body(tourText(R.string.rope_explain_tour, R.string.rope_explain))
        if (hasPin) Body(stringResource(R.string.rope_pin_set))
        else {
            Section(stringResource(R.string.rope_pin))
            Field(pin, { vm.pin.value = it.filter(Char::isDigit).take(SetupViewModel.PIN_LENGTH) }, stringResource(R.string.rope_pin_hint), secret = true, digits = true)
            Field(again, { vm.pinAgain.value = it.filter(Char::isDigit).take(SetupViewModel.PIN_LENGTH) }, stringResource(R.string.rope_pin_again), secret = true, digits = true)
            Body(stringResource(R.string.rope_skip))
        }
    }
}

@Composable
private fun Tie(vm: SetupViewModel, eyebrow: String?, onDone: () -> Unit) {
    val met by vm.requirements.collectAsState(); val length by vm.sessionLength.collectAsState()
    val scope = rememberCoroutineScope(); val context = LocalContext.current
    LifecycleResumeEffect(Unit) { vm.refreshRequirements(); onPauseOrDispose { } }
    val labels = requirementLabels(); val hasPin by vm.hasPartnerPin.collectAsState(); val newPin by vm.pin.collectAsState()
    val missing = listOf(Requirement.ACCESSIBILITY, Requirement.DEVICE_ADMIN).filter { met[it] != true }
    var problem by remember { mutableStateOf<Int?>(null) }; var tying by remember { mutableStateOf(false) }
    ScreenScaffold(eyebrow, tourText(R.string.tie_title_tour, R.string.tie_title), actions = {
        if (missing.isNotEmpty()) {
            Body(stringResource(R.string.tie_needs))
            missing.forEach { req -> SecondaryButton(stringResource(R.string.tie_fix, labels.getValue(req)), { context.startActivity(vm.status.fixIntent(req)) }) }
        }
        problem?.let { Body(stringResource(it)) }
        HoldToConfirmButton(if (tying) stringResource(R.string.tie_working) else tourText(R.string.tie_hold_tour, R.string.tie_hold), enabled = missing.isEmpty() && !tying,
            holdingText = stringResource(R.string.tie_keep_holding), onConfirmed = {
                tying = true
                scope.launch {
                    val ok = try { vm.tie(vm.clock.now()) } catch (e: Exception) { problem = R.string.tie_error; false }
                    tying = false
                    if (ok) onDone() else if (problem == null) problem = R.string.tie_error
                }
            })
    }) {
        Section(stringResource(R.string.tie_length))
        Chips(listOf(1.hours, 6.hours, 1.days, 3.days, 7.days, 30.days).mapNotNull { d -> SessionLength.of(d)?.let { it to durationLabel(d) } }, { it == length }) { vm.sessionLength.value = it }
        Body(stringResource(R.string.tie_length_explain))
        if (!hasPin && newPin.isEmpty()) Body(stringResource(R.string.tie_no_pin), muted = false)
    }
}

@Composable
private fun requirementLabels(): Map<Requirement, String> = mapOf(
    Requirement.ACCESSIBILITY to tourText(R.string.req_accessibility_tour, R.string.req_accessibility),
    Requirement.DEVICE_ADMIN to tourText(R.string.req_admin_tour, R.string.req_admin),
    Requirement.NOTIFICATIONS to tourText(R.string.req_notifications_tour, R.string.req_notifications),
    Requirement.BATTERY to tourText(R.string.req_battery_tour, R.string.req_battery),
)

@Composable
internal fun durationLabel(d: Duration): String = when {
    d >= 1.days && d.inWholeHours % 24 == 0L -> stringResource(R.string.days, d.inWholeDays.toInt())
    d >= 1.hours -> stringResource(R.string.hours, d.inWholeHours.toInt())
    else -> stringResource(R.string.minutes, d.inWholeMinutes.toInt())
}


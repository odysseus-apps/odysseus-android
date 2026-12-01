package app.odysseus

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import app.odysseus.core.designsystem.OdysseusTheme
import app.odysseus.core.model.*
import app.odysseus.domain.activity.StatsSummary
import app.odysseus.feature.home.HomeContent
import app.odysseus.feature.home.HomeState
import app.odysseus.feature.home.PausedApp
import app.odysseus.feature.intervention.InterventionActions
import app.odysseus.feature.intervention.InterventionScreen
import app.odysseus.feature.setup.SaveOutcome
import app.odysseus.feature.setup.StoryContent
import app.odysseus.feature.unlock.UnlockContent
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

/**
 * Renders the real screens to PNG for the README. Runs only when README_SHOTS_DIR is set
 * (tools/readme_screenshots.sh), so ordinary test runs never write into the repository.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class ReadmeScreenshotsTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val out = System.getenv("README_SHOTS_DIR")
    private val noop = InterventionActions({}, {}, {})
    private val stats = StatsSummary(41, 37, mapOf(ActivityType.VISUAL to 2, ActivityType.TAMPER to 1).withDefault { 0 }, emptyList())
    private val tied = Commitment(CommitmentState.Locked(Countdown(23.hours + 41.minutes, MonoInstant(0), BootId("b"))), null, PinThrottle.CLEAR, LocalDate.now())
    private val pkg = { s: String -> PackageName.parse(s)!! }
    private val quoteEn = Quote("Every day is a chance to begin again.", null, null, Lang.EN, setOf(Theme.HOPE), Origin.BUILTIN, QuoteCollection.ENGLISH)
    private val quoteAr = Quote("ومن يتق الله يجعل له مخرجًا", "القرآن الكريم", "سورة الطلاق: 2", Lang.AR, setOf(Theme.HOPE), Origin.BUILTIN, QuoteCollection.ISLAMIC)

    private fun shot(name: String, arabic: Boolean = false, content: @Composable () -> Unit) {
        assumeTrue("set README_SHOTS_DIR to render", out != null)
        rule.mainClock.autoAdvance = false
        rule.setContent { OdysseusTheme(arabic = arabic) { content() } }
        rule.mainClock.advanceTimeBy(500)
        rule.runOnIdle { }
        val root = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File(out!!).apply { mkdirs() }.resolve("$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun home(c: Commitment, journal: Boolean = true, paused: List<PausedApp> = emptyList(), left: kotlin.time.Duration? = 23.hours + 41.minutes) =
        HomeState(c, stats, if (journal) pkg("com.example.journal") else null, left, paused)

    @Test fun tour() = shot("01-tour") { StoryContent(1) {} }
    @Test fun homeTied() = shot("02-home-tied") { HomeContent(home(tied, paused = listOf(PausedApp(pkg("com.example.social"), 12.minutes))), {}, {}, {}, {}, {}) }
    @Test fun homeUntied() = shot("03-home-untied") { HomeContent(home(tied.copy(state = CommitmentState.Unlocked), left = null), {}, {}, {}, {}, {}) }
    @Test fun warning() = shot("04-warning") { InterventionScreen(Intervention.Warning(1, 2), quoteEn, false, noop) }
    @Test fun paused() = shot("05-app-paused") { InterventionScreen(Intervention.Suspended(pkg("com.example.social"), 14.minutes), quoteEn, false, noop) }
    @Test fun tamper() = shot("06-settings-locked") { InterventionScreen(Intervention.TamperBlocked(15.minutes), quoteEn, false, noop) }
    @Test fun pin() = shot("07-untie-pin") { UnlockContent("482", null, false, {}, {}, {}, {}) }
    @Test fun settings() = shot("08-settings") { SettingsListContent(true, SaveOutcome.SAVED, {}, {}, {}) }
    @Test fun about() = shot("09-about") { AboutScreen {} }

    @Test @Config(qualifiers = "ar-w411dp-h891dp-xxhdpi") fun homeTiedAr() = shot("ar-02-home-tied", true) { HomeContent(home(tied, paused = listOf(PausedApp(pkg("com.example.social"), 12.minutes))), {}, {}, {}, {}, {}) }
    @Test @Config(qualifiers = "ar-w411dp-h891dp-xxhdpi") fun warningAr() = shot("ar-04-warning", true) { InterventionScreen(Intervention.Warning(1, 2), quoteAr, true, noop) }
    @Test @Config(qualifiers = "ar-w411dp-h891dp-xxhdpi") fun pinAr() = shot("ar-07-untie-pin", true) { UnlockContent("482", null, false, {}, {}, {}, {}) }
    @Test @Config(qualifiers = "ar-w411dp-h891dp-xxhdpi") fun settingsAr() = shot("ar-08-settings", true) { SettingsListContent(true, SaveOutcome.SAVED, {}, {}, {}) }
    @Test @Config(qualifiers = "ar-w411dp-h891dp-xxhdpi") fun tourAr() = shot("ar-01-tour", true) { StoryContent(1) {} }
}

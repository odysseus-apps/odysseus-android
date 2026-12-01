package app.odysseus.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import app.odysseus.core.designsystem.OdysseusTheme
import app.odysseus.core.model.*
import app.odysseus.domain.activity.StatsSummary
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import java.time.LocalDate
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

/** Renders home for a visual check (PNG under build/screenshots). Not a pixel-diff test. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class HomeScreenshotTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val stats = StatsSummary(41, 37, mapOf(ActivityType.VISUAL to 2, ActivityType.TAMPER to 1).withDefault { 0 }, emptyList())
    private val tied = Commitment(CommitmentState.Locked(Countdown(23.hours + 41.minutes, MonoInstant(0), BootId("b"))), null, PinThrottle.CLEAR, LocalDate.now())

    private fun shot(name: String, state: HomeState, arabic: Boolean = false) = render(name, arabic) { HomeContent(state, {}, {}, {}, {}, {}) }

    private fun render(name: String, arabic: Boolean = false, content: @androidx.compose.runtime.Composable () -> Unit) {
        rule.mainClock.autoAdvance = false
        rule.setContent { OdysseusTheme(arabic = arabic) { content() } }
        rule.mainClock.advanceTimeBy(500)
        val out = File("build/screenshots").apply { mkdirs() }
        rule.runOnIdle { }
        val root = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun tied() = shot("home-tied", HomeState(tied, stats, PackageName.parse("com.journal.app"),
        23.hours + 41.minutes, listOf(PausedApp(PackageName.parse("com.android.settings")!!, 12.minutes), PausedApp(PackageName.parse("com.feed.app")!!, 4.minutes))))

    @Test fun untied() = shot("home-untied", HomeState(tied.copy(state = CommitmentState.Unlocked), stats, null, null, emptyList()))

    @Test @Config(qualifiers = "ar-w411dp-h891dp-xxhdpi")
    fun tiedArabic() = shot("home-tied-ar", HomeState(tied, stats, PackageName.parse("com.journal.app"), 23.hours + 41.minutes, emptyList()), arabic = true)

    @Test fun pinPad() = render("pin-pad") {
        androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.fillMaxSize().background(androidx.compose.material3.MaterialTheme.colorScheme.background).padding(androidx.compose.ui.unit.Dp(24f)), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(androidx.compose.ui.unit.Dp(24f))) {
            app.odysseus.core.designsystem.Headline("Ask your partner for the PIN.", center = true)
            app.odysseus.core.designsystem.PinDots(6, 4)
            app.odysseus.core.designsystem.NumberPad({}, {})
            app.odysseus.core.designsystem.PrimaryButton("Untie", {}, enabled = false)
        }
    }
}

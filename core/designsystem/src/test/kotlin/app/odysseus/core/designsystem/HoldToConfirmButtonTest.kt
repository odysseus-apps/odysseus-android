package app.odysseus.core.designsystem

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HoldToConfirmButtonTest {
    @get:Rule val rule = createComposeRule()

    private fun hold(ms: Long, enabled: Boolean = true): Int {
        var confirmed = 0
        rule.mainClock.autoAdvance = false
        rule.setContent { OdysseusTheme { HoldToConfirmButton("Hold to tie", enabled = enabled, onConfirmed = { confirmed++ }) } }
        rule.onNodeWithText("Hold to tie").performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(ms)
        rule.onNodeWithText("Hold to tie").performTouchInput { up() }
        rule.mainClock.advanceTimeBy(500)
        return confirmed
    }

    @Test fun holdingForTheFullTimeConfirmsOnce() = assertEquals(1, hold(3_300))
    @Test fun releasingEarlyDoesNotConfirm() = assertEquals(0, hold(1_000))
    @Test fun confirmsWhileStillHeldWithoutWaitingForRelease() {
        var confirmed = 0
        rule.mainClock.autoAdvance = false
        rule.setContent { OdysseusTheme { HoldToConfirmButton("Hold to tie", enabled = true, onConfirmed = { confirmed++ }) } }
        rule.onNodeWithText("Hold to tie").performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(3_300)
        assertEquals(1, confirmed)
    }

    @Test fun aDisabledButtonNeverConfirms() = assertEquals(0, hold(3_300, enabled = false))
}

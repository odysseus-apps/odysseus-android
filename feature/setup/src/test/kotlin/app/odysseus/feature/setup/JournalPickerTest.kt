package app.odysseus.feature.setup

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import app.odysseus.core.designsystem.OdysseusTheme
import app.odysseus.core.model.PackageName
import app.odysseus.platform.device.InstalledApp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class JournalPickerTest {
    @get:Rule val rule = createComposeRule()
    private val notes = InstalledApp(PackageName.parse("com.notes.app")!!, "Daily Notes")
    private val chat = InstalledApp(PackageName.parse("com.chat.app")!!, "Chat")
    private var picked: PackageName? = PackageName.parse("x.unset")
    private fun show(current: PackageName? = null) = rule.setContent {
        OdysseusTheme { JournalPicker(listOf(chat, notes), current, onDismiss = {}) { picked = it } }
    }

    @Test fun `searching narrows the list and tapping an app chooses it`() {
        show()
        rule.onNodeWithText("Search apps").performTextInput("notes")
        rule.onNodeWithText("Chat").assertDoesNotExist()
        rule.onNodeWithText("Daily Notes").performClick()
        assertEquals(notes.pkg, picked)
    }

    @Test fun `none clears the choice`() {
        show(current = notes.pkg)
        rule.onNodeWithText("Not chosen").assertIsDisplayed().performClick()
        assertEquals(null, picked)
    }
}

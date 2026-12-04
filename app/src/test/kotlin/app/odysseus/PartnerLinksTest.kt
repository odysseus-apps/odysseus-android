package app.odysseus

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import app.odysseus.core.model.GuardianEntry
import app.odysseus.core.model.PinCredential
import app.odysseus.domain.partner.DeepLinkParser
import app.odysseus.domain.partner.Incoming
import app.odysseus.feature.partner.codeMessage
import app.odysseus.feature.partner.pairLink
import app.odysseus.feature.partner.pairMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale
import app.odysseus.feature.home.R as HomeR
import app.odysseus.feature.setup.R as SetupR
import app.odysseus.feature.unlock.R as UnlockR

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class PartnerLinksTest {
    private val base: Context get() = ApplicationProvider.getApplicationContext()
    private fun localized(tag: String): Context = base.createConfigurationContext(Configuration(base.resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) })
    private val entry = GuardianEntry("id", "Sam", ByteArray(20) { it.toByte() }, PinCredential(ByteArray(32) { 1 }, ByteArray(16) { 2 }, 1_000), 0)

    private fun resolves(intent: Intent) = base.packageManager.queryIntentActivities(intent, 0).any { it.activityInfo.name == "app.odysseus.MainActivity" }

    @Test fun `the shared links and the odysseus links open the app`() {
        listOf("https://odysseus-apps.github.io/p#abc", "https://odysseus-apps.github.io/u#123456", "odysseus://pair/abc", "odysseus://untie/123456")
            .forEach { assertTrue(it, resolves(Intent(Intent.ACTION_VIEW, Uri.parse(it)).addCategory(Intent.CATEGORY_BROWSABLE))) }
    }

    @Test fun `other hosts and paths do not`() {
        listOf("https://example.com/p#abc", "https://odysseus-apps.github.io/x#abc", "odysseus://other/abc")
            .forEach { assertFalse(it, resolves(Intent(Intent.ACTION_VIEW, Uri.parse(it)).addCategory(Intent.CATEGORY_BROWSABLE))) }
    }

    @Test fun `shared text can be sent to the app`() = assertTrue(resolves(Intent(Intent.ACTION_SEND).setType("text/plain")))

    @Test fun `the pairing message names the screens exactly as the app does, in both languages`() {
        for (tag in listOf("en", "ar")) {
            val c = localized(tag); val m = pairMessage(c, entry)
            listOf(c.getString(SetupR.string.settings_title), c.getString(UnlockR.string.label_partner), c.getString(UnlockR.string.rope_add_partner)).forEach { assertTrue("$tag: $it", it in m) }
            val parsed = DeepLinkParser.parseText(m)
            assertTrue("$tag: $parsed", parsed is Incoming.Pair && parsed.token.length == DeepLinkParser.TOKEN_LENGTH)
            val link = m.lines().single { it.startsWith("https://") }
            assertTrue("no hidden characters in the link", link.all { it.code in 33..126 })
        }
    }

    @Test fun `the code message names the screens and carries a tappable link, in both languages`() {
        for (tag in listOf("en", "ar")) {
            val c = localized(tag); val m = codeMessage(c, "482173")
            listOf(c.getString(UnlockR.string.label_untie_early), c.getString(UnlockR.string.label_partner_away)).forEach { assertTrue("$tag: $it", it in m) }
            assertEquals(Incoming.Untie("482173"), DeepLinkParser.parseText(m))
            assertTrue("https://odysseus-apps.github.io/u#482173" in m.lines())
        }
    }

    @Test fun `screens that appear under two resource names read the same`() {
        for (tag in listOf("en", "ar")) {
            val c = localized(tag)
            assertEquals(tag, c.getString(HomeR.string.untie), c.getString(UnlockR.string.label_untie_early))
            assertEquals(tag, c.getString(R.string.settings_rope), c.getString(UnlockR.string.label_partner))
        }
    }
}

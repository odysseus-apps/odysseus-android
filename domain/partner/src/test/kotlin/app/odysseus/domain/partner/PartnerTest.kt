package app.odysseus.domain.partner

import app.odysseus.core.model.BootId
import app.odysseus.core.model.Clock
import app.odysseus.core.model.MonoInstant
import app.odysseus.core.model.PartnerLink
import app.odysseus.core.model.PinCredential
import java.security.SecureRandom
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class Base32Test {
    @Test fun `matches the RFC 4648 vectors`() {
        assertEquals("MZXW6YTBOI", Base32.encode("foobar".toByteArray()))
        assertEquals("MZXQ", Base32.encode("fo".toByteArray()))
        assertContentEquals("foobar".toByteArray(), Base32.decode("mzxw 6ytb-oi=="))
    }
    @Test fun `refuses characters outside the alphabet`() = assertNull(Base32.decode("MZX1"))
    @Test fun `groups of four for typing by hand`() = assertEquals("MZXW 6YTB OI", Base32.grouped("foobar".toByteArray()))
}

class TotpTest {
    private val rfc = "12345678901234567890".toByteArray()
    private fun at(seconds: Long) = Totp.code(rfc, seconds / 30)

    @Test fun `matches the RFC 6238 test vectors (last six digits)`() {
        assertEquals("287082", at(59)); assertEquals("081804", at(1111111109)); assertEquals("050471", at(1111111111))
        assertEquals("005924", at(1234567890)); assertEquals("279037", at(2000000000))
    }

    @Test fun `a code is accepted once, and an older one never`() {
        val link = PartnerLink(rfc); val now = 1_000_000_000L
        val (after, ok) = Totp.verify(link, Totp.code(rfc, Totp.stepAt(now)), now)
        assertEquals(CodeResult.OK, ok)
        assertEquals(CodeResult.USED, Totp.verify(after, Totp.code(rfc, Totp.stepAt(now)), now).second)
        assertEquals(CodeResult.USED, Totp.verify(after, Totp.code(rfc, Totp.stepAt(now) - 1), now).second)
    }

    @Test fun `one step either side is allowed, two is not`() {
        val link = PartnerLink(rfc); val now = 1_000_000_000L; val s = Totp.stepAt(now)
        assertEquals(CodeResult.OK, Totp.verify(link, Totp.code(rfc, s - 1), now).second)
        assertEquals(CodeResult.OK, Totp.verify(link, Totp.code(rfc, s + 1), now).second)
        assertEquals(CodeResult.WRONG, Totp.verify(link, Totp.code(rfc, s + 2), now).second)
        assertEquals(CodeResult.WRONG, Totp.verify(link, Totp.code(rfc, s - 2), now).second)
    }

    @Test fun `a wrong code leaves the link unchanged`() {
        val link = PartnerLink(rfc, lastStep = 5)
        val (same, r) = Totp.verify(link, "000000", 1_000_000_000L)
        assertEquals(CodeResult.WRONG, r); assertEquals(link, same)
    }

    @Test fun `seconds left counts down inside a step`() {
        assertEquals(30, Totp.secondsLeft(60_000)); assertEquals(1, Totp.secondsLeft(89_000))
    }
}

class ClockGuardTest {
    private val boot = BootId("b")
    private fun clock(ms: Long, b: BootId = boot) = Clock(MonoInstant(ms), b)
    private val link = PartnerLink(ByteArray(20))

    @Test fun `normal time passing is fine`() {
        val (l1, v1) = ClockGuard.observe(link, 1_000_000, clock(0))
        val (_, v2) = ClockGuard.observe(l1, 1_060_000, clock(60_000))
        assertEquals(ClockGuard.Verdict.OK, v1); assertEquals(ClockGuard.Verdict.OK, v2)
    }

    @Test fun `moving the clock back is refused`() {
        val (l1, _) = ClockGuard.observe(link, 1_000_000, clock(0))
        val (l2, _) = ClockGuard.observe(l1, 1_600_000, clock(600_000))
        assertEquals(ClockGuard.Verdict.BEHIND, ClockGuard.observe(l2, 1_100_000, clock(610_000)).second)
    }

    @Test fun `wall time that falls behind the monotonic clock is refused`() {
        val (l1, _) = ClockGuard.observe(link, 1_000_000, clock(0))
        assertEquals(ClockGuard.Verdict.DRIFT, ClockGuard.observe(l1, 1_000_000 + 20_000, clock(200_000)).second)
    }

    @Test fun `moving the clock forward is accepted and becomes the new anchor`() {
        val (l1, _) = ClockGuard.observe(link, 1_000_000, clock(0))
        val (l2, v) = ClockGuard.observe(l1, 9_000_000, clock(10_000))
        assertEquals(ClockGuard.Verdict.OK, v); assertEquals(9_000_000, l2.maxWallMs)
    }

    @Test fun `a new boot re-anchors but still may not go behind`() {
        val (l1, _) = ClockGuard.observe(link, 5_000_000, clock(0))
        assertEquals(ClockGuard.Verdict.OK, ClockGuard.observe(l1, 5_100_000, clock(1_000, BootId("c"))).second)
        assertEquals(ClockGuard.Verdict.BEHIND, ClockGuard.observe(l1, 4_000_000, clock(1_000, BootId("c"))).second)
    }
}

class PinPolicyTest {
    @Test fun `ordinary PINs pass`() { listOf("482913", "907351", "310478").forEach { assertTrue(PinPolicy.isAcceptable(it), it) } }
    @Test fun `very easy PINs are refused`() {
        listOf("000000", "111111", "123456", "654321", "121212", "123123", "112233", "12345", "1234567", "12a456").forEach { assertFalse(PinPolicy.isAcceptable(it), it) }
    }
}

class DeepLinkParserTest {
    private val token = "A".repeat(144)
    @Test fun `reads the shared pair link, the app link and a bare key`() {
        assertEquals(Incoming.Pair(token), DeepLinkParser.parseLink("https://odysseus-apps.github.io/p#$token"))
        assertEquals(Incoming.Pair(token), DeepLinkParser.parseLink("odysseus://pair/$token"))
        assertEquals(Incoming.Pair(token), DeepLinkParser.parseText(token))
    }
    @Test fun `reads untie links and codes, including Arabic and Persian digits`() {
        assertEquals(Incoming.Untie("482173"), DeepLinkParser.parseLink("https://odysseus-apps.github.io/u#482173"))
        assertEquals(Incoming.Untie("482173"), DeepLinkParser.parseLink("odysseus://untie/482173"))
        assertEquals(Incoming.Untie("482173"), DeepLinkParser.parseText("٤٨٢١٧٣"))
        assertEquals(Incoming.Untie("482173"), DeepLinkParser.parseText("۴۸۲۱۷۳"))
    }
    @Test fun `finds the link inside a whole message`() {
        val msg = "Odysseus: tap the link to add me as your partner.\nhttps://odysseus-apps.github.io/p#$token\nOr copy the link, open Odysseus, then Settings, then Partner, then Add, and paste it."
        assertEquals(Incoming.Pair(token), DeepLinkParser.parseText(msg))
        assertEquals(Incoming.Untie("123456"), DeepLinkParser.parseText("Your Odysseus code (valid for about a minute): 123456\nhttps://odysseus-apps.github.io/u#123456"))
    }
    @Test fun `refuses look-alike hosts, wrong paths, queries, wrong lengths and bad characters`() {
        listOf(
            "https://odysseus-apps.github.io.evil.com/p#$token", "https://evil.com/p#$token", "http://odysseus-apps.github.io/p#$token",
            "https://odysseus-apps.github.io/x#$token", "https://odysseus-apps.github.io/p/extra#$token", "https://odysseus-apps.github.io/p?a=1#$token",
            "https://odysseus-apps.github.io/p#${token.dropLast(1)}", "https://odysseus-apps.github.io/u#12345", "https://odysseus-apps.github.io/u#1234567",
            "odysseus://pair/short", "odysseus://other/$token", "odysseus://untie/12345a", "",
        ).forEach { assertEquals(Incoming.None, DeepLinkParser.parseLink(it), it) }
    }
    @Test fun `a link in the middle of other text is not a strict link`() = assertEquals(Incoming.None, DeepLinkParser.parseLink("hello odysseus://untie/123456"))
}

class PairingTokenTest {
    private val random = SecureRandom()
    private fun content() = PairingContent(ByteArray(20).also(random::nextBytes), PinCredential(ByteArray(32).also(random::nextBytes), ByteArray(16).also(random::nextBytes), 210_000))

    @Test fun `round trips the secret and the PIN check`() {
        val c = content(); val opened = assertNotNull(PairingToken.open(PairingToken.seal(c)))
        assertContentEquals(c.secret, opened.secret); assertContentEquals(c.pin.hash, opened.pin.hash)
        assertContentEquals(c.pin.salt, opened.pin.salt); assertEquals(210_000, opened.pin.iterations)
    }

    @Test fun `is 144 URL-safe characters with nothing readable in it`() {
        val t = PairingToken.seal(content())
        assertEquals(DeepLinkParser.TOKEN_LENGTH, t.length); assertTrue(t.all { it.isLetterOrDigit() || it == '-' || it == '_' })
        assertEquals(Incoming.Pair(t), DeepLinkParser.parseText(t))
    }

    @Test fun `two keys for the same content differ`() { val c = content(); assertNotEquals(PairingToken.seal(c), PairingToken.seal(c)) }

    @Test fun `a changed, cut or foreign string is refused`() {
        val t = PairingToken.seal(content())
        assertNull(PairingToken.open(t.dropLast(1)))
        assertNull(PairingToken.open(t.replaceRange(60, 61, if (t[60] == 'A') "B" else "A")))
        assertNull(PairingToken.open("A".repeat(144)))
        assertNull(PairingToken.open("not a key"))
    }
}

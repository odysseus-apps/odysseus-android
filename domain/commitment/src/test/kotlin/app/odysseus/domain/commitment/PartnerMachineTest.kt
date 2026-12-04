package app.odysseus.domain.commitment

import app.odysseus.core.model.BootId
import app.odysseus.core.model.Clock
import app.odysseus.core.model.Commitment
import app.odysseus.core.model.CommitmentState
import app.odysseus.core.model.MonoInstant
import app.odysseus.core.model.SessionLength
import app.odysseus.domain.partner.PairingContent
import app.odysseus.domain.partner.PairingToken
import app.odysseus.domain.partner.Totp
import java.security.SecureRandom
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours

class PartnerMachineTest {
    private val boot = BootId("b")
    private fun at(min: Long) = Clock(MonoInstant(min * 60_000), boot)
    private val hasher = PinHasher(iterations = 1_000)
    private val secret = ByteArray(20).also(SecureRandom()::nextBytes)
    private val token = PairingToken.seal(PairingContent(secret, hasher.hash("482913")))
    private val day = LocalDate.of(2026, 12, 4)
    private val wall0 = 1_800_000_000_000L
    private fun code(wallMs: Long) = Totp.code(secret, Totp.stepAt(wallMs))
    private val paired = CommitmentMachine.addPartner(Commitment.INITIAL, token).first
    private val tied = CommitmentMachine.tie(paired, SessionLength.of(24.hours)!!, at(0), day)

    @Test fun `adding a partner sets the PIN check and the secret`() {
        val (c, r) = CommitmentMachine.addPartner(Commitment.INITIAL, token)
        assertEquals(PartnerAdd.ADDED, r); assertNotNull(c.partner); assertNotNull(c.partnerPin)
        assertTrue(hasher.verify("482913", c.partnerPin!!)); assertTrue(!hasher.verify("482914", c.partnerPin!!))
    }

    @Test fun `a bad key changes nothing`() = assertEquals(PartnerAdd.INVALID, CommitmentMachine.addPartner(Commitment.INITIAL, "nope").second)

    @Test fun `adding a partner is refused while tied`() {
        val (c, r) = CommitmentMachine.addPartner(tied, token)
        assertEquals(PartnerAdd.TIED, r); assertEquals(tied, c)
    }

    @Test fun `the PIN from the key unties on the usual path`() {
        val (c, ok) = CommitmentMachine.enterPin(tied, "482913", hasher, at(1))
        assertTrue(ok); assertEquals(CommitmentState.Unlocked, c.state)
    }

    @Test fun `a correct code unties and a repeat of it is refused`() {
        val (c, r) = CommitmentMachine.enterCode(tied, code(wall0), wall0, at(1))
        assertEquals(CodeOutcome.OK, r); assertEquals(CommitmentState.Unlocked, c.state)
        val retied = CommitmentMachine.tie(c, SessionLength.of(24.hours)!!, at(2), day)
        assertEquals(CodeOutcome.USED, CommitmentMachine.enterCode(retied, code(wall0), wall0 + 5_000, at(2)).second)
    }

    @Test fun `a wrong code counts toward the block`() {
        var c = tied
        repeat(5) { c = CommitmentMachine.enterCode(c, "000000", wall0, at(1)).first }
        assertNotNull(c.pinThrottle.blocked)
        assertEquals(CodeOutcome.BLOCKED, CommitmentMachine.enterCode(c, code(wall0), wall0, at(1)).second)
    }

    @Test fun `wrong PINs and wrong codes share one block`() {
        var c = tied
        repeat(3) { c = CommitmentMachine.enterPin(c, "000001", hasher, at(1)).first }
        repeat(2) { c = CommitmentMachine.enterCode(c, "000000", wall0, at(1)).first }
        assertNotNull(c.pinThrottle.blocked)
    }

    @Test fun `a clock moved back is refused and does not count against the user`() {
        val seen = CommitmentMachine.observeClock(tied, wall0, at(1))
        val later = CommitmentMachine.observeClock(seen, wall0 + 600_000, at(11))
        val (c, r) = CommitmentMachine.enterCode(later, code(wall0), wall0, at(12))
        assertEquals(CodeOutcome.CLOCK_BEHIND, r); assertEquals(0, c.pinThrottle.failures); assertIs<CommitmentState.Locked>(c.state)
    }

    @Test fun `no paired partner means no code path`() {
        val withPin = CommitmentMachine.setPin(Commitment.INITIAL, null, "482913", hasher, at(0)).first
        val t = CommitmentMachine.tie(withPin, SessionLength.of(24.hours)!!, at(0), day)
        assertEquals(CodeOutcome.NO_PARTNER, CommitmentMachine.enterCode(t, "123456", wall0, at(1)).second)
    }

    @Test fun `typing a PIN or removing it while untied drops the paired partner`() {
        assertNull(CommitmentMachine.setPin(paired, null, "907351", hasher, at(0)).first.partner)
        assertNull(CommitmentMachine.removePin(paired).first.partner)
    }
}

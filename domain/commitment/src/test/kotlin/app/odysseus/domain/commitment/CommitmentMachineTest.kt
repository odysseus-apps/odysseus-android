package app.odysseus.domain.commitment

import app.odysseus.core.model.BootId
import app.odysseus.core.model.Clock
import app.odysseus.core.model.Commitment
import app.odysseus.core.model.CommitmentState
import app.odysseus.core.model.MonoInstant
import app.odysseus.core.model.SessionLength
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours

class CommitmentMachineTest {
    private val boot = BootId("b")
    private fun at(min: Long) = Clock(MonoInstant(min * 60_000), boot)
    private val hasher = PinHasher(iterations = 1_000)
    private val day = LocalDate.of(2026, 11, 28)
    private val day1 = SessionLength.of(24.hours)!!
    private val withPin = CommitmentMachine.setPin(Commitment.INITIAL, null, "482913", hasher, at(0)).first
    private val tied = CommitmentMachine.tie(withPin, day1, at(0), day)

    @Test fun `tying starts the session timer at once`() {
        val s = assertIs<CommitmentState.Locked>(tied.state)
        assertEquals(24.hours, s.session.remaining)
        assertTrue(tied.isBound)
    }

    @Test fun `when the session ends the user is untied by itself`() {
        assertTrue(CommitmentMachine.tick(tied, at(23 * 60)).isBound)
        assertEquals(CommitmentState.Unlocked, CommitmentMachine.tick(tied, at(24 * 60)).state)
    }

    @Test fun `the partner pin unties early`() {
        val (open, ok) = CommitmentMachine.enterPin(tied, "482913", hasher, at(5))
        assertTrue(ok); assertEquals(CommitmentState.Unlocked, open.state)
    }

    @Test fun `the pin is set once and reused for every tie`() {
        val open = CommitmentMachine.enterPin(tied, "482913", hasher, at(5)).first
        val again = CommitmentMachine.tie(open, SessionLength.of(6.hours)!!, at(10), day.plusDays(3))
        assertTrue(again.isBound)
        assertTrue(CommitmentMachine.enterPin(again, "482913", hasher, at(11)).second)
    }

    @Test fun `days are counted from the first tie`() {
        val open = CommitmentMachine.enterPin(tied, "482913", hasher, at(5)).first
        assertEquals(day, CommitmentMachine.tie(open, day1, at(10), day.plusDays(9)).boundSince)
    }

    @Test fun `tying while already tied changes nothing`() {
        assertEquals(tied, CommitmentMachine.tie(tied, SessionLength.of(1.hours)!!, at(1), day))
    }

    @Test fun `five wrong pins block further tries for five minutes, then ten`() {
        var c = tied
        repeat(5) { c = CommitmentMachine.enterPin(c, "000000", hasher, at(0)).first }
        assertTrue(!CommitmentMachine.enterPin(c, "482913", hasher, at(1)).second)
        val open = CommitmentMachine.enterPin(c, "482913", hasher, at(6))
        assertTrue(open.second)
        var again = CommitmentMachine.tie(open.first, day1, at(7), day)
        repeat(5) { again = CommitmentMachine.enterPin(again, "111111", hasher, at(10)).first }
        assertTrue(!CommitmentMachine.enterPin(again, "482913", hasher, at(19)).second)
        assertTrue(CommitmentMachine.enterPin(again, "482913", hasher, at(21)).second)
    }

    @Test fun `while tied, changing the pin needs the current one`() {
        assertEquals(PinChange.WRONG_PIN, CommitmentMachine.setPin(tied, "000000", "111222", hasher, at(0)).second)
        val (changed, r) = CommitmentMachine.setPin(tied, "482913", "111222", hasher, at(0))
        assertEquals(PinChange.CHANGED, r); assertTrue(changed.isBound)
        assertTrue(CommitmentMachine.enterPin(changed, "111222", hasher, at(1)).second)
    }

    private val open get() = CommitmentMachine.enterPin(tied, "482913", hasher, at(1)).first

    @Test fun `while untied, the pin can be changed without the current one`() {
        val (changed, r) = CommitmentMachine.setPin(open, null, "333444", hasher, at(2))
        assertEquals(PinChange.CHANGED, r)
        assertTrue(CommitmentMachine.enterPin(CommitmentMachine.tie(changed, day1, at(3), day), "333444", hasher, at(4)).second)
    }

    @Test fun `the pin is optional and can be removed only while untied`() {
        assertEquals(PinChange.UNTIE_FIRST, CommitmentMachine.removePin(tied).second)
        val (removed, r) = CommitmentMachine.removePin(open)
        assertEquals(PinChange.REMOVED, r); assertEquals(null, removed.partnerPin)
        val noWayOut = CommitmentMachine.tie(removed, day1, at(5), day)
        assertTrue(noWayOut.isBound)
        assertEquals(false, CommitmentMachine.enterPin(noWayOut, "482913", hasher, at(6)).second)
    }

    @Test fun `wrong current pins count toward the same block`() {
        var c = tied
        repeat(5) { c = CommitmentMachine.setPin(c, "000000", "111222", hasher, at(0)).first }
        assertEquals(PinChange.BLOCKED, CommitmentMachine.setPin(c, "482913", "111222", hasher, at(1)).second)
    }

    @Test fun `a first pin can be added only while untied, because it adds a way out`() {
        val noPin = CommitmentMachine.tie(Commitment.INITIAL, day1, at(0), day)
        assertEquals(PinChange.UNTIE_FIRST, CommitmentMachine.setPin(noPin, null, "123456", hasher, at(0)).second)
        assertEquals(PinChange.CHANGED, CommitmentMachine.setPin(Commitment.INITIAL, null, "123456", hasher, at(0)).second)
    }

    @Test fun `a pin is six digits`() {
        assertEquals(PinChange.INVALID, CommitmentMachine.setPin(Commitment.INITIAL, null, "12ab", hasher, at(0)).second)
    }

    @Test fun `pins are hashed with a random salt`() {
        val a = hasher.hash("1234"); val b = hasher.hash("1234")
        assertTrue(!a.salt.contentEquals(b.salt)); assertTrue(hasher.verify("1234", a)); assertTrue(!hasher.verify("4321", a))
    }
}

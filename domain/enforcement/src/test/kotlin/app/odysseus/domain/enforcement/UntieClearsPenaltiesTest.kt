package app.odysseus.domain.enforcement

import app.odysseus.core.model.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

private class Mem<T>(start: T) : StateStore<T> {
    val state = MutableStateFlow(start)
    override val flow = state
    override suspend fun get() = state.value
    override suspend fun update(transform: (T) -> T) = transform(state.value).also { state.value = it }
}

class UntieClearsPenaltiesTest {
    private val day = LocalDate.of(2026, 11, 28)
    private val app = PackageName.parse("com.some.app")!!
    private val session = Countdown.start(24.hours, MonoInstant(0), BootId("b"))
    private val penalised = EnforcementState(day, mapOf(app to 2), setOf(app), setOf(app), mapOf(app to Countdown.start(15.minutes, MonoInstant(0), BootId("b"))))
    private val tied = Commitment(CommitmentState.Locked(session), null, PinThrottle.CLEAR)
    private val untied = tied.copy(state = CommitmentState.Unlocked)

    private val enforcement = Mem(penalised)

    @Test fun `untying clears every penalty`() = runTest {
        UntieClearsPenalties(Mem(tied), enforcement) { day }.update { untied }
        assertEquals(EnforcementState.empty(day), enforcement.get())
    }

    @Test fun `tying again starts a clean session`() = runTest {
        UntieClearsPenalties(Mem(untied), enforcement) { day }.update { tied }
        assertEquals(EnforcementState.empty(day), enforcement.get())
    }

    @Test fun `ticking inside a session keeps its penalties`() = runTest {
        UntieClearsPenalties(Mem(tied), enforcement) { day }.update { it.copy(state = CommitmentState.Locked(session.copy(remaining = 23.hours))) }
        assertEquals(penalised, enforcement.get())
    }

    @Test fun `reads go straight through`() = runTest {
        assertEquals(tied, UntieClearsPenalties(Mem(tied), enforcement) { day }.get())
    }
}

package app.odysseus.domain.detection

import app.odysseus.core.model.DetectionCategory
import app.odysseus.core.model.DetectionSettings
import app.odysseus.core.model.Finding
import app.odysseus.core.model.PackageName
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FrameEvaluatorTest {
    private val app = PackageName.parse("com.feed.app")!!
    private val all = DetectionSettings(revealing = true, borderline = true, testMode = true)
    private fun s(porn: Float = 0f, hentai: Float = 0f, sexy: Float = 0f, drawings: Float = 0f) =
        Scores(drawings = drawings, hentai = hentai, neutral = 1f - porn - hentai - sexy - drawings, porn = porn, sexy = sexy)

    @Test fun `one very confident frame is enough`() {
        val (_, f) = FrameEvaluator.evaluate(EvaluatorMemory.EMPTY, app, listOf(s(porn = .6f, hentai = .3f)), all)
        assertEquals(DetectionCategory.EXPLICIT, (f as Finding.Visual).category)
    }

    @Test fun `a soft score needs two frames in a row in the same app`() {
        val (m1, f1) = FrameEvaluator.evaluate(EvaluatorMemory.EMPTY, app, listOf(s(porn = .75f)), all)
        assertNull(f1)
        val (_, f2) = FrameEvaluator.evaluate(m1, app, listOf(s(porn = .72f)), all)
        assertEquals(DetectionCategory.EXPLICIT, (f2 as Finding.Visual).category)
        val other = PackageName.parse("com.other.app")!!
        assertNull(FrameEvaluator.evaluate(m1, other, listOf(s(porn = .72f)), all).second)
    }

    @Test fun `the highest crop decides`() {
        val (_, f) = FrameEvaluator.evaluate(EvaluatorMemory.EMPTY, app, listOf(s(), s(), s(porn = .9f)), all)
        assertEquals(DetectionCategory.EXPLICIT, (f as Finding.Visual).category)
    }

    @Test fun `revealing, borderline and test only count when switched on`() {
        val none = DetectionSettings(revealing = false, borderline = false, testMode = false)
        assertNull(FrameEvaluator.evaluate(EvaluatorMemory.EMPTY, app, listOf(s(sexy = .95f)), none).second)
        assertEquals(DetectionCategory.REVEALING, (FrameEvaluator.evaluate(EvaluatorMemory.EMPTY, app, listOf(s(sexy = .95f)), all).second as Finding.Visual).category)
        assertNull(FrameEvaluator.evaluate(EvaluatorMemory.EMPTY, app, listOf(s(drawings = .9f)), none).second)
        assertEquals(DetectionCategory.TEST, (FrameEvaluator.evaluate(EvaluatorMemory.EMPTY, app, listOf(s(drawings = .9f)), all).second as Finding.Visual).category)
    }

    @Test fun `borderline needs two frames and is ignored when off`() {
        val (m, f) = FrameEvaluator.evaluate(EvaluatorMemory.EMPTY, app, listOf(s(porn = .5f)), all)
        assertNull(f)
        assertEquals(DetectionCategory.BORDERLINE, (FrameEvaluator.evaluate(m, app, listOf(s(porn = .5f)), all).second as Finding.Visual).category)
        val off = all.copy(borderline = false)
        assertNull(FrameEvaluator.evaluate(FrameEvaluator.evaluate(EvaluatorMemory.EMPTY, app, listOf(s(porn = .5f)), off).first, app, listOf(s(porn = .5f)), off).second)
    }

    @Test fun `a clean frame clears the pending soft hit`() {
        val (m1, _) = FrameEvaluator.evaluate(EvaluatorMemory.EMPTY, app, listOf(s(porn = .75f)), all)
        val (m2, _) = FrameEvaluator.evaluate(m1, app, listOf(s()), all)
        assertNull(FrameEvaluator.evaluate(m2, app, listOf(s(porn = .75f)), all).second)
    }
}

class CaptureSchedulerTest {
    @Test fun `a new window gets a burst of three frames 500 ms apart`() {
        assertEquals(listOf(10_000L, 10_500L, 11_000L), CaptureScheduler.INITIAL.plan(10_000, newWindow = true).second)
    }

    @Test fun `events are throttled to one frame a second with one trailing frame`() {
        val (s1, t1) = CaptureScheduler.INITIAL.plan(0, newWindow = false)
        assertEquals(listOf(0L), t1)
        val (s2, t2) = s1.plan(300, newWindow = false)
        assertEquals(listOf(1_000L), t2)
        val (_, t3) = s2.plan(600, newWindow = false)
        assertEquals(emptyList(), t3)
    }

    @Test fun `after a quiet second the next event captures at once`() {
        val (s1, _) = CaptureScheduler.INITIAL.plan(0, newWindow = false)
        assertEquals(listOf(5_000L), s1.plan(5_000, newWindow = false).second)
    }
}

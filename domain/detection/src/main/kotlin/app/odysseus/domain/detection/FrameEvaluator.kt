package app.odysseus.domain.detection

import app.odysseus.core.model.DetectionCategory
import app.odysseus.core.model.DetectionSettings
import app.odysseus.core.model.Finding
import app.odysseus.core.model.PackageName

/** Output of the 5-class classifier for one crop. */
data class Scores(val drawings: Float, val hentai: Float, val neutral: Float, val porn: Float, val sexy: Float) {
    val explicit get() = porn + hentai
}

/** All tunables in one place; tuned on a labelled set before release. */
data class Thresholds(val hard: Float = .85f, val soft: Float = .70f, val borderline: Float = .45f, val test: Float = .80f)

/** A soft hit waiting for a second frame from the same app. */
data class EvaluatorMemory(val pending: Pair<PackageName, DetectionCategory>?) {
    companion object { val EMPTY = EvaluatorMemory(null) }
}

private enum class Strength { HARD, SOFT }
private data class Candidate(val category: DetectionCategory, val score: Float, val strength: Strength)

object FrameEvaluator {
    fun evaluate(
        memory: EvaluatorMemory, pkg: PackageName, crops: List<Scores>, settings: DetectionSettings, t: Thresholds = Thresholds(),
    ): Pair<EvaluatorMemory, Finding.Visual?> {
        val best = crops.mapNotNull { candidate(it, settings, t) }.minWithOrNull(compareBy({ it.strength }, { it.category }))
            ?: return EvaluatorMemory.EMPTY to null
        val confirmed = best.strength == Strength.HARD || memory.pending == (pkg to best.category)
        return if (confirmed) EvaluatorMemory.EMPTY to Finding.Visual(pkg, best.category, best.score)
        else EvaluatorMemory(pkg to best.category) to null
    }

    /** Strongest candidate in one crop; categories are listed in priority order. */
    private fun candidate(s: Scores, settings: DetectionSettings, t: Thresholds): Candidate? = listOfNotNull(
        grade(DetectionCategory.EXPLICIT, s.explicit, t),
        if (settings.revealing) grade(DetectionCategory.REVEALING, s.sexy, t) else null,
        if (settings.borderline && s.explicit >= t.borderline) Candidate(DetectionCategory.BORDERLINE, s.explicit, Strength.SOFT) else null,
        if (settings.testMode && s.drawings >= t.test) Candidate(DetectionCategory.TEST, s.drawings, Strength.HARD) else null,
    ).minWithOrNull(compareBy({ it.strength }, { it.category }))

    private fun grade(c: DetectionCategory, score: Float, t: Thresholds) = when {
        score >= t.hard -> Candidate(c, score, Strength.HARD)
        score >= t.soft -> Candidate(c, score, Strength.SOFT)
        else -> null
    }
}

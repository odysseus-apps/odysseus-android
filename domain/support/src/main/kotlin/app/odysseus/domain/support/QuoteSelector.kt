package app.odysseus.domain.support

import app.odysseus.core.model.Moment
import app.odysseus.core.model.Quote
import app.odysseus.core.model.SupportConfig
import app.odysseus.core.model.Theme
import kotlin.random.Random

/** Picks the quote shown at a moment: weighted random, matched to the moment, never self-blaming. */
object QuoteSelector {
    private const val MOMENT_FIT = 3

    private val preferred = mapOf(
        Moment.WARNING to setOf(Theme.STRIVING),
        Moment.SUSPENSION to setOf(Theme.HOPE),
        Moment.TAMPER to setOf(Theme.AWE),
        Moment.PRIVATE_TAB to setOf(Theme.STRIVING),
        Moment.UNOBSERVABLE to setOf(Theme.STRIVING),
        Moment.CALM to Theme.entries.toSet(),
    )

    fun pick(quotes: List<Quote>, moment: Moment, config: SupportConfig, recent: List<Quote>, random: Random): Quote? {
        val want = preferred.getValue(moment)
        val weighted = quotes.filter { eligible(it, config) && it !in recent }.map { q ->
            q to q.origin.weight * (if (q.themes.any(want::contains)) MOMENT_FIT else 1)
        }
        val total = weighted.sumOf { it.second }
        if (total == 0) return null
        var roll = random.nextInt(total)
        return weighted.first { (_, w) -> roll -= w; roll < 0 }.first
    }

    /** Awe is only shown together with hope. */
    private fun eligible(q: Quote, c: SupportConfig) =
        q.collection in c.collections && q.themes.any(c.themes::contains) && (Theme.AWE !in q.themes || Theme.HOPE in q.themes)
}

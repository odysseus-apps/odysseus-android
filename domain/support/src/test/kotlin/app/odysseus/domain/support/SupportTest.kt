package app.odysseus.domain.support

import app.odysseus.core.model.Lang
import app.odysseus.core.model.Moment
import app.odysseus.core.model.Origin
import app.odysseus.core.model.Quote
import app.odysseus.core.model.QuoteCollection
import app.odysseus.core.model.SupportConfig
import app.odysseus.core.model.Theme
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class QuoteSelectorTest {
    private fun q(text: String, vararg themes: Theme, origin: Origin = Origin.BUILTIN, col: QuoteCollection = QuoteCollection.ENGLISH) =
        Quote(text, null, null, Lang.EN, themes.toSet(), origin, col)
    private val cfg = SupportConfig(QuoteCollection.entries.toSet(), setOf(Theme.HOPE, Theme.STRIVING, Theme.AWE), Lang.EN)

    private fun counts(quotes: List<Quote>, moment: Moment, config: SupportConfig = cfg): Map<String, Int> {
        val r = Random(1); val out = HashMap<String, Int>()
        repeat(6_000) { QuoteSelector.pick(quotes, moment, config, emptyList(), r)?.let { out.merge(it.text, 1, Int::plus) } }
        return out
    }

    @Test fun `a warning prefers striving quotes`() {
        val c = counts(listOf(q("strive", Theme.STRIVING), q("hope", Theme.HOPE)), Moment.WARNING)
        assertTrue(c.getValue("strive") > 2 * c.getValue("hope"))
    }

    @Test fun `personal quotes weigh three times built-in ones`() {
        val c = counts(listOf(q("mine", Theme.HOPE, origin = Origin.PERSONAL, col = QuoteCollection.PERSONAL), q("builtin", Theme.HOPE)), Moment.SUSPENSION)
        val ratio = c.getValue("mine").toDouble() / c.getValue("builtin")
        assertTrue(ratio in 2.5..3.5, "ratio $ratio")
    }

    @Test fun `awe is only shown when it also carries hope`() {
        val c = counts(listOf(q("fear only", Theme.AWE), q("fear and hope", Theme.AWE, Theme.HOPE)), Moment.TAMPER)
        assertNull(c["fear only"]); assertTrue(c.getValue("fear and hope") > 0)
    }

    @Test fun `unselected collections and themes are skipped, recent quotes are not repeated`() {
        val only = cfg.copy(collections = setOf(QuoteCollection.ISLAMIC), themes = setOf(Theme.HOPE))
        val islamic = q("i", Theme.HOPE, col = QuoteCollection.ISLAMIC)
        assertEquals(setOf("i"), counts(listOf(q("e", Theme.HOPE), islamic, q("s", Theme.STRIVING, col = QuoteCollection.ISLAMIC)), Moment.CALM, only).keys)
        assertNull(QuoteSelector.pick(listOf(islamic), Moment.CALM, only, listOf(islamic), Random(1)))
    }
}

class QuoteImportTest {
    @Test fun `csv rows with quotes, pipes and commas inside text`() {
        val r = QuoteImport.csv("text,author,source,lang,themes\n\"Endure, my heart\",Homer,Odyssey 20,en,HOPE|STRIVING\nلليوم فقط,,,ar,STRIVING")
        assertEquals(2, r.quotes.size)
        assertEquals("Endure, my heart", r.quotes[0].text); assertEquals(setOf(Theme.HOPE, Theme.STRIVING), r.quotes[0].themes)
        assertEquals(Lang.AR, r.quotes[1].lang); assertNull(r.quotes[1].author)
        assertTrue(r.quotes.all { it.origin == Origin.IMPORTED && it.collection == QuoteCollection.IMPORTED })
    }

    @Test fun `csv errors keep their line numbers`() {
        val r = QuoteImport.csv("text,author,source,lang,themes\n,x,y,en,HOPE\nok,,,en,JOY")
        assertEquals(listOf(2, 3), r.errors.map { it.line }); assertTrue(r.quotes.isEmpty())
    }

    @Test fun `txt is one quote per line with an optional author after a dash`() {
        val r = QuoteImport.txt("Just for today — Recovery slogan\n\nيومًا بيوم\n")
        assertEquals(2, r.quotes.size)
        assertEquals("Just for today", r.quotes[0].text); assertEquals("Recovery slogan", r.quotes[0].author)
        assertEquals(Lang.AR, r.quotes[1].lang); assertEquals(setOf(Theme.HOPE), r.quotes[1].themes)
    }

    @Test fun `personal quotes are typed in the app`() {
        val p = QuoteImport.personal("Keep sailing", Theme.STRIVING)
        assertEquals(Origin.PERSONAL, p?.origin); assertNull(QuoteImport.personal("   ", Theme.HOPE))
    }
}

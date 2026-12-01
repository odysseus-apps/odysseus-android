package app.odysseus.domain.webfilter

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DomainSetTest {
    private val set = DomainSet.parse("""
        # a comment
        0.0.0.0 bad.example
        0.0.0.0 www.casino.example
        plain.example
        0.0.0.0 0.0.0.0
    """.trimIndent())

    @Test fun `a listed domain and its subdomains match, in hosts or plain format`() {
        assertTrue(set.contains("bad.example")); assertTrue(set.contains("m.video.bad.example"))
        assertTrue(set.contains("casino.example")); assertTrue(set.contains("plain.example"))
    }

    @Test fun `similar or parent domains do not match`() {
        assertFalse(set.contains("notbad.example")); assertFalse(set.contains("example")); assertFalse(set.contains("bad.example.org"))
        assertFalse(set.contains("0.0.0.0"))
    }

    @Test fun `size counts unique domains`() = kotlin.test.assertEquals(3, set.size)
}

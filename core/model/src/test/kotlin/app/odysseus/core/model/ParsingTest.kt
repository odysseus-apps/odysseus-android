package app.odysseus.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

class ParsingTest {
    @Test fun `package names follow the android rules`() {
        assertNotNull(PackageName.parse("com.example.app"))
        assertNull(PackageName.parse("noDots"))
        assertNotNull(PackageName.parse("android"), "the framework package owns system dialogs such as safe mode")
        assertNull(PackageName.parse("com..double"))
        assertNull(PackageName.parse("1com.bad"))
        assertNull(PackageName.parse(""))
    }

    @Test fun `hostnames are lowercased and validated`() {
        assertEquals("family.dns.example", Hostname.parse(" Family.DNS.example ")?.value)
        assertNull(Hostname.parse("not a host"))
        assertNull(Hostname.parse("http://x.com"))
    }

    @Test fun `enforcement policy keeps warnings in 0 to 3 and suspension in 5 to 120 minutes`() {
        assertNotNull(EnforcementPolicy.of(warnings = 2, suspendFor = 15.minutes, settingsLock = 15.minutes))
        assertNull(EnforcementPolicy.of(warnings = 4, suspendFor = 15.minutes, settingsLock = 15.minutes))
        assertNull(EnforcementPolicy.of(warnings = 1, suspendFor = 4.minutes, settingsLock = 15.minutes))
        assertNull(EnforcementPolicy.of(warnings = 1, suspendFor = 121.minutes, settingsLock = 15.minutes))
        assertNotNull(EnforcementPolicy.of(warnings = 1, suspendFor = 15.minutes, settingsLock = 24.hours))
        assertNull(EnforcementPolicy.of(warnings = 1, suspendFor = 15.minutes, settingsLock = 4.minutes))
        assertNull(EnforcementPolicy.of(warnings = 1, suspendFor = 15.minutes, settingsLock = 25.hours))
    }

    @Test fun `a session lasts between fifteen minutes and thirty days`() {
        assertNotNull(SessionLength.of(24.hours))
        assertNull(SessionLength.of(10.minutes))
        assertNull(SessionLength.of(31.hours * 24))
    }

    @Test fun `an app cannot be both blocked and the journal`() {
        val pkg = PackageName.parse("com.journal.app")!!
        val rules = AppRules.EMPTY.withMode(pkg, AppMode.BLOCKED).withJournal(pkg)
        assertEquals(pkg, rules.journal)
        assertNull(rules.modes[pkg])
        assertEquals(AppMode.JOURNAL, rules.modeOf(pkg))
    }

    @Test fun `url rules reject empty patterns`() {
        assertNull(UrlRule.parse(UrlRuleKind.DOMAIN, "  ", Effect.DENY))
        assertEquals("example.com", UrlRule.parse(UrlRuleKind.DOMAIN, "Example.COM", Effect.DENY)?.pattern)
    }
}

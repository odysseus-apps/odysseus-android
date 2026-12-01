package app.odysseus.domain.policy

import app.odysseus.core.model.SiteList
import app.odysseus.core.model.AppMode
import app.odysseus.core.model.BuiltInList
import app.odysseus.core.model.DnsConfig
import app.odysseus.core.model.Effect
import app.odysseus.core.model.EnforcementPolicy
import app.odysseus.core.model.Hostname
import app.odysseus.core.model.PackageName
import app.odysseus.core.model.ProtectionConfig
import app.odysseus.core.model.Theme
import app.odysseus.core.model.UrlRule
import app.odysseus.core.model.UrlRuleKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.minutes

class PolicyGateTest {
    private val base = ProtectionConfig.DEFAULT
    private val app = PackageName.parse("com.some.app")!!
    private val deny = UrlRule.parse(UrlRuleKind.DOMAIN, "bad.example", Effect.DENY)!!
    private val allow = UrlRule.parse(UrlRuleKind.DOMAIN, "ok.example", Effect.ALLOW)!!

    private fun cls(change: (ProtectionConfig) -> ProtectionConfig) = Relaxation.classify(base, change(base))

    @Test fun `tightening changes`() {
        assertEquals(ChangeClass.TIGHTEN, cls { it.copy(detection = it.detection.copy(borderline = true)) })
        assertEquals(ChangeClass.TIGHTEN, cls { it.copy(apps = it.apps.withMode(app, AppMode.BLOCKED)) })
        assertEquals(ChangeClass.TIGHTEN, cls { it.copy(web = it.web.copy(urlRules = listOf(deny))) })
        assertEquals(ChangeClass.TIGHTEN, cls { it.copy(web = it.web.copy(personalTerms = setOf("word"))) })
        assertEquals(ChangeClass.TIGHTEN, cls { it.copy(web = it.web.copy(builtInLists = it.web.builtInLists + BuiltInList.AR_DIALECT)) })
        assertEquals(ChangeClass.TIGHTEN, cls { it.copy(web = it.web.copy(siteLists = it.web.siteLists + SiteList.SOCIAL)) })
        assertEquals(ChangeClass.TIGHTEN, cls { it.copy(enforcement = EnforcementPolicy.of(1, 30.minutes, 15.minutes)!!) })
        assertEquals(ChangeClass.TIGHTEN, cls { it.copy(enforcement = EnforcementPolicy.of(2, 15.minutes, 60.minutes)!!) })
        assertEquals(ChangeClass.TIGHTEN, cls { it.copy(web = it.web.copy(dns = DnsConfig.PrivateDns(Hostname.parse("f.dns.example")!!))) })
    }

    @Test fun `relaxing changes`() {
        assertEquals(ChangeClass.RELAX, cls { it.copy(detection = it.detection.copy(revealing = false)) })
        assertEquals(ChangeClass.RELAX, cls { it.copy(apps = it.apps.withMode(app, AppMode.EXEMPT)) })
        assertEquals(ChangeClass.RELAX, cls { it.copy(apps = it.apps.withJournal(app)) })
        assertEquals(ChangeClass.RELAX, cls { it.copy(web = it.web.copy(urlRules = listOf(allow))) })
        assertEquals(ChangeClass.RELAX, cls { it.copy(web = it.web.copy(builtInLists = emptySet())) })
        assertEquals(ChangeClass.RELAX, cls { it.copy(web = it.web.copy(siteLists = emptySet())) })
        assertEquals(ChangeClass.RELAX, cls { it.copy(enforcement = EnforcementPolicy.of(3, 15.minutes, 15.minutes)!!) })
        assertEquals(ChangeClass.RELAX, cls { it.copy(enforcement = EnforcementPolicy.of(2, 10.minutes, 15.minutes)!!) })
        assertEquals(ChangeClass.RELAX, cls { it.copy(enforcement = EnforcementPolicy.of(2, 15.minutes, 5.minutes)!!) })
    }

    @Test fun `removing a blocked app or a dns setting relaxes`() {
        val strict = base.copy(apps = base.apps.withMode(app, AppMode.BLOCKED), web = base.web.copy(dns = DnsConfig.PrivateDns(Hostname.parse("f.dns.example")!!)))
        assertEquals(ChangeClass.RELAX, Relaxation.classify(strict, strict.copy(apps = strict.apps.without(app))))
        assertEquals(ChangeClass.RELAX, Relaxation.classify(strict, strict.copy(web = strict.web.copy(dns = DnsConfig.None))))
    }

    @Test fun `support settings are neutral`() {
        assertEquals(ChangeClass.NEUTRAL, cls { it.copy(support = it.support.copy(themes = setOf(Theme.AWE))) })
    }

    @Test fun `a mixed change counts as relaxing`() {
        assertEquals(ChangeClass.RELAX, cls { it.copy(detection = it.detection.copy(borderline = true, revealing = false)) })
    }

    @Test fun `while bound only non-relaxing changes are applied, with a new revision`() {
        val tightened = PolicyGate.apply(base, base.copy(detection = base.detection.copy(borderline = true)), bound = true)
        assertIs<GateResult.Applied>(tightened); assertEquals(1, tightened.config.revision)
        assertIs<GateResult.UnlockRequired>(PolicyGate.apply(base, base.copy(detection = base.detection.copy(revealing = false)), bound = true))
        assertIs<GateResult.Applied>(PolicyGate.apply(base, base.copy(detection = base.detection.copy(revealing = false)), bound = false))
    }

    @Test fun `applying an unchanged config keeps the revision`() {
        val r = PolicyGate.apply(base, base, bound = true)
        assertIs<GateResult.Applied>(r); assertEquals(base, r.config)
    }
}

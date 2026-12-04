package app.odysseus.platform.storage

import app.odysseus.core.model.*
import app.odysseus.domain.enforcement.EnforcementState
import kotlinx.serialization.Serializable
import java.time.LocalDate
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds

/* Storage shapes. Stored values are re-parsed through the domain's validating constructors on the way in. */

@Serializable data class CountdownDto(val remainingMs: Long, val lastTick: Long, val boot: String)
private fun Countdown.dto() = CountdownDto(remaining.inWholeMilliseconds, lastTick.millis, boot.value)
private fun CountdownDto.domain() = Countdown(remainingMs.milliseconds, MonoInstant(lastTick), BootId(boot))

@Serializable data class UrlRuleDto(val kind: String, val pattern: String, val effect: String)

@Serializable data class ConfigDto(
    val revealing: Boolean = true, val borderline: Boolean = false, val testMode: Boolean = false,
    val warnings: Int = 2, val suspendMs: Long = 900_000, val settingsLockMs: Long = 900_000,
    val modes: Map<String, String> = emptyMap(), val journal: String? = null,
    val urlRules: List<UrlRuleDto> = emptyList(), val lists: Set<String> = setOf("EN_CORE", "AR_CORE"),
    val personalTerms: Set<String> = emptySet(), val privateDns: String? = null,
    val collections: Set<String> = QuoteCollection.entries.map { it.name }.toSet(), val themes: Set<String> = setOf("HOPE", "STRIVING"),
    val uiLang: String = "EN", val revision: Long = 0,
    /** Missing in configs saved before site lists existed: they start with the adult list on. */
    val sites: Set<String> = setOf("ADULT"),
)

private inline fun <reified E : Enum<E>> enumOrNull(s: String?) = enumValues<E>().firstOrNull { it.name == s }

object ConfigMapper {
    fun toDto(c: ProtectionConfig) = ConfigDto(
        c.detection.revealing, c.detection.borderline, c.detection.testMode,
        c.enforcement.warningsBeforeSuspend, c.enforcement.suspendFor.inWholeMilliseconds, c.enforcement.settingsLock.inWholeMilliseconds,
        c.apps.modes.entries.associate { it.key.value to it.value.name }, c.apps.journal?.value,
        c.web.urlRules.map { UrlRuleDto(it.kind.name, it.pattern, it.effect.name) }, c.web.builtInLists.map { it.name }.toSet(),
        c.web.personalTerms, (c.web.dns as? DnsConfig.PrivateDns)?.hostname?.value,
        c.support.collections.map { it.name }.toSet(), c.support.themes.map { it.name }.toSet(), c.support.uiLang.name, c.revision,
        c.web.siteLists.map { it.name }.toSet(),
    )

    fun toDomain(d: ConfigDto): ProtectionConfig {
        val apps = d.modes.entries.fold(AppRules.EMPTY) { acc, (pkg, mode) ->
            val p = PackageName.parse(pkg); val m = enumOrNull<AppMode>(mode)
            if (p != null && m != null && m != AppMode.JOURNAL) acc.withMode(p, m) else acc
        }.withJournal(d.journal?.let(PackageName::parse))
        return ProtectionConfig(
            DetectionSettings(d.revealing, d.borderline, d.testMode),
            EnforcementPolicy.of(d.warnings, d.suspendMs.milliseconds, d.settingsLockMs.milliseconds) ?: EnforcementPolicy.DEFAULT,
            apps,
            WebFilterConfig(
                d.urlRules.mapNotNull { r -> val k = enumOrNull<UrlRuleKind>(r.kind); val e = enumOrNull<Effect>(r.effect); if (k != null && e != null) UrlRule.parse(k, r.pattern, e) else null },
                d.lists.mapNotNull { enumOrNull<BuiltInList>(it) }.toSet(), d.personalTerms,
                d.privateDns?.let(Hostname::parse)?.let { DnsConfig.PrivateDns(it) } ?: DnsConfig.None,
                d.sites.mapNotNull { enumOrNull<SiteList>(it) }.toSet(),
            ),
            SupportConfig(d.collections.mapNotNull { enumOrNull<QuoteCollection>(it) }.toSet(), d.themes.mapNotNull { enumOrNull<Theme>(it) }.toSet(), enumOrNull<Lang>(d.uiLang) ?: Lang.EN),
            d.revision,
        )
    }
}

@Serializable data class PinDto(val hash: String, val salt: String, val iterations: Int)
@Serializable data class PartnerDto(
    val secret: String, val lastStep: Long = -1, val maxWallMs: Long = 0,
    val anchorWallMs: Long? = null, val anchorMono: Long = 0, val anchorBoot: String = "",
)
@Serializable data class CommitmentDto(
    val state: String = "SETUP", val countdown: CountdownDto? = null, val pin: PinDto? = null,
    val failures: Int = 0, val blocked: CountdownDto? = null, val boundSinceEpochDay: Long? = null,
    val partner: PartnerDto? = null,
)

@OptIn(kotlin.io.encoding.ExperimentalEncodingApi::class)
object CommitmentMapper {
    private val b64 = kotlin.io.encoding.Base64
    fun toDto(c: Commitment): CommitmentDto {
        val (name, cd) = when (val s = c.state) {
            CommitmentState.Setup -> "SETUP" to null
            is CommitmentState.Locked -> "LOCKED" to s.session.dto()
            CommitmentState.Unlocked -> "UNLOCKED" to null
        }
        val pin = c.partnerPin?.let { PinDto(b64.encode(it.hash), b64.encode(it.salt), it.iterations) }
        val partner = c.partner?.let { p -> PartnerDto(b64.encode(p.secret), p.lastStep, p.maxWallMs, p.anchor?.wallMs, p.anchor?.mono?.millis ?: 0, p.anchor?.boot?.value ?: "") }
        return CommitmentDto(name, cd, pin, c.pinThrottle.failures, c.pinThrottle.blocked?.dto(), c.boundSince?.toEpochDay(), partner)
    }

    fun toDomain(d: CommitmentDto): Commitment {
        val state = when (d.state) {
            "SETUP" -> CommitmentState.Setup
            "UNLOCKED", "DISABLED" -> CommitmentState.Unlocked
            // Locked (or an older "pending" record): keep the user tied. A record without a timer gets one day.
            else -> CommitmentState.Locked(d.countdown?.domain() ?: Countdown(24.hours, MonoInstant(0), BootId("migrated")))
        }
        val pin = d.pin?.let { PinCredential(b64.decode(it.hash), b64.decode(it.salt), it.iterations) }
        val partner = d.partner?.let { p -> PartnerLink(b64.decode(p.secret), p.lastStep, p.maxWallMs, p.anchorWallMs?.let { TimeAnchor(it, MonoInstant(p.anchorMono), BootId(p.anchorBoot)) }) }
        return Commitment(state, pin, PinThrottle(d.failures, d.blocked?.domain()), d.boundSinceEpochDay?.let(LocalDate::ofEpochDay), partner)
    }
}

@Serializable data class EnforcementDto(
    val day: String, val strikes: Map<String, Int> = emptyMap(), val privateWarned: Set<String> = emptySet(), val unobservableWarned: Set<String> = emptySet(),
    val suspensions: Map<String, CountdownDto> = emptyMap(),
)

object EnforcementMapper {
    fun toDto(s: EnforcementState) = EnforcementDto(
        s.day.toString(), s.strikes.mapKeys { it.key.value }, s.privateTabWarned.map { it.value }.toSet(), s.unobservableWarned.map { it.value }.toSet(),
        s.suspensions.entries.associate { it.key.value to it.value.dto() },
    )
    fun toDomain(d: EnforcementDto) = EnforcementState(
        runCatching { LocalDate.parse(d.day) }.getOrDefault(LocalDate.now()),
        d.strikes.mapNotNull { (k, v) -> PackageName.parse(k)?.let { it to v } }.toMap(),
        d.privateWarned.mapNotNull(PackageName::parse).toSet(),
        d.unobservableWarned.mapNotNull(PackageName::parse).toSet(),
        d.suspensions.mapNotNull { (k, v) -> PackageName.parse(k)?.let { it to v.domain() } }.toMap(),
    )
}

@Serializable data class GuardianEntryDto(val id: String, val name: String, val secret: String, val pin: PinDto, val createdAtMs: Long)
@Serializable data class GuardianDto(val entries: List<GuardianEntryDto> = emptyList())

@OptIn(kotlin.io.encoding.ExperimentalEncodingApi::class)
object GuardianMapper {
    private val b64 = kotlin.io.encoding.Base64
    fun toDto(g: GuardianBook) = GuardianDto(g.entries.map { GuardianEntryDto(it.id, it.name, b64.encode(it.secret), PinDto(b64.encode(it.pin.hash), b64.encode(it.pin.salt), it.pin.iterations), it.createdAtMs) })
    fun toDomain(d: GuardianDto) = GuardianBook(d.entries.map { GuardianEntry(it.id, it.name, b64.decode(it.secret), PinCredential(b64.decode(it.pin.hash), b64.decode(it.pin.salt), it.pin.iterations), it.createdAtMs) })
}

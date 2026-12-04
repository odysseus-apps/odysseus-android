package app.odysseus.domain.partner

import app.odysseus.core.model.PartnerLink
import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

enum class CodeResult { OK, WRONG, USED, CLOCK_BEHIND, CLOCK_DRIFT }

/** RFC 6238 time-based one-time codes: HMAC-SHA1, 6 digits, 30-second step (what every authenticator app uses). */
object Totp {
    const val STEP_MS = 30_000L
    const val DIGITS = 6
    private const val DRIFT_STEPS = 1

    fun stepAt(wallMs: Long) = Math.floorDiv(wallMs, STEP_MS)

    /** The code for [step] (RFC 4226 dynamic truncation). */
    fun code(secret: ByteArray, step: Long): String {
        val mac = Mac.getInstance("HmacSHA1").apply { init(SecretKeySpec(secret, "HmacSHA1")) }
        val counter = ByteArray(8) { i -> (step ushr (56 - 8 * i)).toByte() }
        val h = mac.doFinal(counter)
        val o = h[h.size - 1].toInt() and 0x0F
        val bin = ((h[o].toInt() and 0x7F) shl 24) or ((h[o + 1].toInt() and 0xFF) shl 16) or ((h[o + 2].toInt() and 0xFF) shl 8) or (h[o + 3].toInt() and 0xFF)
        return (bin % 1_000_000).toString().padStart(DIGITS, '0')
    }

    /** How many seconds are left in the current step, for the countdown ring. */
    fun secondsLeft(wallMs: Long) = ((STEP_MS - Math.floorMod(wallMs, STEP_MS)) / 1000).toInt()

    /**
     * Checks [entered] at [wallMs]. A code is accepted for the current step and one on each side, and only if its step is
     * newer than the last accepted one, so each code works once. The caller stores the returned link and applies the throttle.
     */
    fun verify(link: PartnerLink, entered: String, wallMs: Long): Pair<PartnerLink, CodeResult> {
        val now = stepAt(wallMs)
        var matched: Long? = null
        for (s in (now - DRIFT_STEPS)..(now + DRIFT_STEPS)) {
            if (MessageDigest.isEqual(code(link.secret, s).toByteArray(), entered.toByteArray())) matched = s
        }
        val step = matched ?: return link to CodeResult.WRONG
        if (step <= link.lastStep) return link to CodeResult.USED
        return link.copy(lastStep = step) to CodeResult.OK
    }
}

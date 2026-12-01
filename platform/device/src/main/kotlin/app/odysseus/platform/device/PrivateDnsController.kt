package app.odysseus.platform.device

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import app.odysseus.core.model.Hostname

/**
 * Private DNS (DNS-over-TLS hostname). Odysseus needs no network permission for this: Android does the lookups.
 * With WRITE_SECURE_SETTINGS (granted once via ADB) it is applied and re-applied automatically;
 * otherwise the user sets it and the Private DNS page is guarded while bound.
 */
class PrivateDnsController(private val context: Context) {
    val canWrite get() = context.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS") == PackageManager.PERMISSION_GRANTED

    fun current(): Hostname? = runCatching {
        val cr = context.contentResolver
        if (Settings.Global.getString(cr, MODE) == "hostname") Settings.Global.getString(cr, SPECIFIER)?.let(Hostname::parse) else null
    }.getOrNull()

    /** Idempotent: writing the same hostname twice changes nothing. Returns whether the setting now matches. */
    fun apply(host: Hostname): Boolean {
        if (current() == host) return true
        if (!canWrite) return false
        val cr = context.contentResolver
        Settings.Global.putString(cr, SPECIFIER, host.value)
        Settings.Global.putString(cr, MODE, "hostname")
        return current() == host
    }

    fun settingsIntent(): Intent = Intent(Settings.ACTION_WIRELESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    val adbGrantCommand get() = "adb shell pm grant ${context.packageName} android.permission.WRITE_SECURE_SETTINGS"

    private companion object { const val MODE = "private_dns_mode"; const val SPECIFIER = "private_dns_specifier" }
}

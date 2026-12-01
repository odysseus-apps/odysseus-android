package app.odysseus.platform.device

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat

enum class Requirement { ACCESSIBILITY, DEVICE_ADMIN, NOTIFICATIONS, BATTERY }

/** What the "Ready the ship" checklist shows, and the intent that fixes each item. */
class DeviceStatus(private val context: Context, private val accessibilityService: ComponentName) {
    fun isMet(r: Requirement): Boolean = when (r) {
        Requirement.ACCESSIBILITY -> Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?.split(':')?.any { ComponentName.unflattenFromString(it) == accessibilityService } == true
        Requirement.DEVICE_ADMIN -> context.getSystemService(DevicePolicyManager::class.java).isAdminActive(ProtectionAdminReceiver.component(context))
        Requirement.NOTIFICATIONS -> NotificationManagerCompat.from(context).areNotificationsEnabled()
        Requirement.BATTERY -> context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)
    }

    /**
     * Started from an activity (the checklist). Must NOT carry FLAG_ACTIVITY_NEW_TASK: Settings' DeviceAdminAdd
     * finishes immediately when it sees that flag ("Cannot start ADD_DEVICE_ADMIN as a new task").
     */
    fun fixIntent(r: Requirement): Intent = when (r) {
        Requirement.ACCESSIBILITY -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        Requirement.DEVICE_ADMIN -> Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
            .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, ProtectionAdminReceiver.component(context))
            .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, context.getString(R.string.device_admin_description))
        Requirement.NOTIFICATIONS -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        Requirement.BATTERY -> Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))
    }

    /** Android 13+ blocks accessibility for sideloaded apps until "Allow restricted settings" is tapped in App info. */
    val needsRestrictedSettingsStep: Boolean
        get() = Build.VERSION.SDK_INT >= 33 && runCatching {
            context.packageManager.getInstallSourceInfo(context.packageName).installingPackageName !in STORES
        }.getOrDefault(true)

    fun appInfoIntent(): Intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private companion object { val STORES = setOf("com.android.vending", "org.fdroid.fdroid", "org.fdroid.basic") }
}

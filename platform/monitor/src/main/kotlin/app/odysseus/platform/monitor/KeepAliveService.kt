package app.odysseus.platform.monitor

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import app.odysseus.platform.device.DeviceStatus
import app.odysseus.platform.device.Requirement
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Foreground "on watch" notification + watchdog that alerts if the accessibility service stops while bound. */
@AndroidEntryPoint
class KeepAliveService : LifecycleService() {
    @Inject lateinit var deps: MonitorDependencies

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        channels()
        ServiceCompat.startForeground(this, WATCH_ID, watchNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        lifecycleScope.launch {
            val status = DeviceStatus(this@KeepAliveService, ComponentName(this@KeepAliveService, MonitorService::class.java))
            while (true) {
                val bound = deps.commitment.get().isBound
                val nm = getSystemService(NotificationManager::class.java)
                if (bound && !status.isMet(Requirement.ACCESSIBILITY)) nm.notify(ALERT_ID, alertNotification()) else nm.cancel(ALERT_ID)
                delay(WATCHDOG_MS)
            }
        }
        return Service.START_STICKY
    }

    private fun channels() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(WATCH, getString(R.string.watch_channel), NotificationManager.IMPORTANCE_MIN))
        nm.createNotificationChannel(NotificationChannel(ALERT, getString(R.string.alert_channel), NotificationManager.IMPORTANCE_HIGH))
    }

    private fun watchNotification(): Notification = NotificationCompat.Builder(this, WATCH)
        .setSmallIcon(app.odysseus.core.designsystem.R.drawable.logo_mark).setContentTitle(getString(R.string.watch_title))
        .setOngoing(true).setSilent(true).setCategory(NotificationCompat.CATEGORY_SERVICE).build()

    private fun alertNotification(): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, ALERT).setSmallIcon(app.odysseus.core.designsystem.R.drawable.logo_mark)
            .setContentTitle(getString(R.string.alert_title)).setContentText(getString(R.string.alert_body))
            .setPriority(NotificationCompat.PRIORITY_MAX).setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(open).setFullScreenIntent(open, true).setOngoing(true).build()
    }

    companion object {
        private const val WATCH = "watch"; private const val ALERT = "watch_alert"
        private const val WATCH_ID = 1; private const val ALERT_ID = 2
        private const val WATCHDOG_MS = 15_000L
        fun start(context: Context) = ContextCompat.startForegroundService(context, Intent(context, KeepAliveService::class.java))

        /**
         * Android 12+ may refuse a foreground-service start from the background (ForegroundServiceStartNotAllowedException,
         * an IllegalStateException). That is an expected platform condition: the app starts it again whenever it is opened.
         */
        fun tryStart(context: Context) = try { start(context) } catch (e: IllegalStateException) { Diagnostics.record(context, "keepalive-start", e) }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) KeepAliveService.tryStart(context)
    }
}

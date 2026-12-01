package app.odysseus.platform.device

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import app.odysseus.core.model.BootId
import app.odysseus.core.model.Clock
import app.odysseus.core.model.MonoInstant

/** Monotonic time plus a boot identity, so countdowns never count time while the phone was off. */
class AndroidClock(private val context: Context) {
    fun now(): Clock = Clock(MonoInstant(SystemClock.elapsedRealtime()), BootId(bootCount()))
    private fun bootCount() = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0).toString()
}

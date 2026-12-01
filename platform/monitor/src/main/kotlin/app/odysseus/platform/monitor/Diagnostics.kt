package app.odysseus.platform.monitor

import android.content.Context
import android.util.Log
import java.io.File

/**
 * Local record of monitor failures (exception type, message, top frame — never screen content), kept in
 * no-backup storage and capped. Lets a failure be found instead of silently ending protection.
 */
object Diagnostics {
    private const val MAX_LINES = 200

    fun record(context: Context, where: String, e: Throwable) {
        Log.w("Odysseus", where, e)
        runCatching {
            val f = File(context.noBackupFilesDir, "diagnostics.log")
            val line = "${System.currentTimeMillis()} $where ${e.javaClass.name}: ${e.message?.take(160)} @ ${e.stackTrace.firstOrNull()}"
            val kept = (if (f.exists()) f.readLines() else emptyList()).takeLast(MAX_LINES - 1) + line
            f.writeText(kept.joinToString("\n", postfix = "\n"))
        }
    }
}

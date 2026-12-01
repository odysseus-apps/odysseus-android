package app.odysseus.platform.device

import android.content.Context
import android.content.Intent
import app.odysseus.core.model.PackageName

data class InstalledApp(val pkg: PackageName, val label: String)

/** Launchable apps via a launcher-intent query (manifest `<queries>`), so no QUERY_ALL_PACKAGES. */
class AppCatalog(private val context: Context) {
    fun launchable(): List<InstalledApp> {
        val pm = context.packageManager
        return pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .mapNotNull { ri -> PackageName.parse(ri.activityInfo.packageName)?.let { InstalledApp(it, ri.loadLabel(pm).toString()) } }
            .filter { it.pkg.value != context.packageName }
            .distinctBy { it.pkg }.sortedBy { it.label.lowercase() }
    }
}

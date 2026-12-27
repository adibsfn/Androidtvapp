package com.androidtvapp.hub.remote

import android.content.Context
import android.content.Intent
import org.json.JSONArray
import org.json.JSONObject

data class TvAppInfo(
    val label: String,
    val packageName: String
)

object TvAppLauncher {
    /**
     * Mengambil daftar aplikasi yang bisa dijalankan di Android TV (Leanback + Launcher biasa).
     */
    fun getInstalledApps(context: Context): List<TvAppInfo> {
        val pm = context.packageManager
        val seen = linkedMapOf<String, TvAppInfo>()

        val categories = listOf(Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER)
        for (category in categories) {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(category)
            val resolved = pm.queryIntentActivities(intent, 0)
            for (info in resolved) {
                val pkg = info.activityInfo.packageName
                if (pkg == context.packageName || seen.containsKey(pkg)) continue
                val label = info.loadLabel(pm).toString().ifBlank { pkg }
                seen[pkg] = TvAppInfo(label = label, packageName = pkg)
            }
        }

        return seen.values.sortedBy { it.label.lowercase() }
    }

    fun getInstalledAppsJson(context: Context): String {
        val array = JSONArray()
        for (app in getInstalledApps(context)) {
            array.put(
                JSONObject()
                    .put("label", app.label)
                    .put("packageName", app.packageName)
            )
        }
        return JSONObject().put("apps", array).toString()
    }

    /**
     * Membuka aplikasi berdasarkan package name (mencoba Leanback launch intent lebih dulu).
     */
    fun launchApp(context: Context, packageName: String): Boolean {
        val pm = context.packageManager
        val intent = pm.getLeanbackLaunchIntentForPackage(packageName)
            ?: pm.getLaunchIntentForPackage(packageName)
            ?: return false

        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}

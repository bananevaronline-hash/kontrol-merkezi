package com.kemal.kontrolmerkezi

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import org.json.JSONArray
import org.json.JSONObject

/** Bir düğme: ya bir uygulama (paket adı) ya da bir site adresi. */
data class Btn(val type: String, val target: String, val label: String) {
    fun toJson(): JSONObject = JSONObject().put("t", type).put("v", target).put("l", label)

    companion object {
        const val APP = "app"
        const val URL = "url"
        fun fromJson(o: JSONObject) = Btn(o.getString("t"), o.getString("v"), o.getString("l"))
    }
}

/** Düğme listelerini tablette saklar. */
class Store(private val ctx: Context) {
    private val prefs = ctx.getSharedPreferences("kontrol", Context.MODE_PRIVATE)

    var apps: MutableList<Btn>
        get() = read("apps")
        set(v) = write("apps", v)

    var tv: MutableList<Btn>
        get() = read("tv")
        set(v) = write("tv", v)

    fun ensureDefaults() {
        if (prefs.getBoolean("hazir", false)) return
        val pm = ctx.packageManager

        val appCandidates = listOf(
            "com.anthropic.claude",
            "com.google.android.apps.bard",
            "net.thunderbird.android",
            "com.android.chrome",
            "com.yandex.browser",
            "com.spotify.music",
        )
        apps = appCandidates.mapNotNull { appBtn(pm, it) }.toMutableList()

        val tvList = mutableListOf<Btn>()
        // TV+ paket adını bilmediğimiz için adı "TV+" içeren uygulamayı arıyoruz
        installedApps(pm).firstOrNull { it.label.contains("tv+", ignoreCase = true) }?.let { tvList.add(it) }
        listOf("com.netflix.mediaclient", "com.google.android.youtube")
            .mapNotNull { appBtn(pm, it) }
            .forEach { tvList.add(it) }
        tv = tvList

        prefs.edit().putBoolean("hazir", true).apply()
    }

    private fun appBtn(pm: PackageManager, pkg: String): Btn? = try {
        val info = pm.getApplicationInfo(pkg, 0)
        if (pm.getLaunchIntentForPackage(pkg) == null) null
        else Btn(Btn.APP, pkg, pm.getApplicationLabel(info).toString())
    } catch (e: Exception) {
        null
    }

    private fun read(key: String): MutableList<Btn> {
        val raw = prefs.getString(key, "[]") ?: "[]"
        val arr = JSONArray(raw)
        return MutableList(arr.length()) { Btn.fromJson(arr.getJSONObject(it)) }
    }

    private fun write(key: String, list: List<Btn>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        prefs.edit().putString(key, arr.toString()).apply()
    }

    companion object {
        /** Tabletteki açılabilir tüm uygulamalar, ada göre sıralı. */
        fun installedApps(pm: PackageManager): List<Btn> {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            return pm.queryIntentActivities(intent, 0)
                .map { Btn(Btn.APP, it.activityInfo.packageName, it.loadLabel(pm).toString()) }
                .distinctBy { it.target }
                .sortedBy { it.label.lowercase() }
        }
    }
}

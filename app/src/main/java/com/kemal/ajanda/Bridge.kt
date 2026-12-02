package com.kemal.ajanda

import android.content.Context
import android.content.Intent
import android.util.Base64
import android.webkit.JavascriptInterface
import java.io.File

/** Sayfa (index.html) ile telefon arasındaki köprü. Her şey cihazda saklanır. */
class Bridge(private val ctx: Context) {

    @JavascriptInterface
    fun load(key: String): String = Store.read(ctx, key) ?: ""

    @JavascriptInterface
    fun save(key: String, value: String) {
        Store.write(ctx, key, value)
        if (key == "todos") {
            Reminders.schedule(ctx)
            TodayWidget.refreshAll(ctx)
        }
    }

    /** data:image/...;base64,... alır, dosyaya yazar, file:// adresini döner. */
    @JavascriptInterface
    fun saveImage(dataUrl: String): String {
        val comma = dataUrl.indexOf(',')
        val head = dataUrl.substring(0, maxOf(comma, 0))
        val ext = if (head.contains("png")) "png" else "jpg"
        val bytes = Base64.decode(dataUrl.substring(comma + 1), Base64.DEFAULT)
        val dir = File(ctx.filesDir, "gorseller").apply { mkdirs() }
        val f = File(dir, "g_" + System.currentTimeMillis() + "_" + (1000..9999).random() + "." + ext)
        f.writeBytes(bytes)
        return "file://" + f.absolutePath
    }

    @JavascriptInterface
    fun readDataUrl(url: String): String {
        val f = safeFile(url) ?: return ""
        if (!f.exists()) return ""
        val mime = if (f.name.endsWith(".png")) "image/png" else "image/jpeg"
        return "data:$mime;base64," + Base64.encodeToString(f.readBytes(), Base64.NO_WRAP)
    }

    @JavascriptInterface
    fun deleteFile(url: String) {
        safeFile(url)?.delete()
    }

    @JavascriptInterface
    fun share(text: String) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(send, "Notu paylaş").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(chooser)
    }

    /** Sadece uygulamanın kendi görsel klasöründeki dosyalara izin ver. */
    private fun safeFile(url: String): File? {
        val path = url.removePrefix("file://")
        val dir = File(ctx.filesDir, "gorseller").canonicalPath
        val f = File(path)
        return if (f.canonicalPath.startsWith(dir + File.separator)) f else null
    }
}

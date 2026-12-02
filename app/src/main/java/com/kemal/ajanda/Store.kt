package com.kemal.ajanda

import android.content.Context
import java.io.File

/** Görev, not, başlık ve ayarları uygulamanın kendi klasöründe JSON dosyası olarak tutar. */
object Store {
    private val lock = Any()

    private fun file(ctx: Context, key: String): File {
        val safe = key.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val dir = File(ctx.filesDir, "veri").apply { mkdirs() }
        return File(dir, "$safe.json")
    }

    fun read(ctx: Context, key: String): String? = synchronized(lock) {
        val f = file(ctx, key)
        if (f.exists()) f.readText() else null
    }

    fun write(ctx: Context, key: String, value: String) = synchronized(lock) {
        val f = file(ctx, key)
        val tmp = File(f.parentFile, f.name + ".tmp")
        tmp.writeText(value)
        if (!tmp.renameTo(f)) {
            f.writeText(value)
            tmp.delete()
        }
    }
}

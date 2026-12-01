package com.kemal.kontrolmerkezi

import android.app.Activity
import android.app.ActivityOptions
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/**
 * Deneme sürümü: sağ şerit.
 * - Uygulama düğmeleri: basınca uygulama ekranın diğer yarısında (solda) açılır.
 * - TV düğmeleri: basınca uygulama sağ üst köşede küçük pencere olarak açılmaya çalışır.
 * - "+" ile düğme eklenir, basılı tutunca sırası değişir veya kaldırılır.
 */
class MainActivity : Activity() {

    private lateinit var store: Store
    private lateinit var tvBox: LinearLayout
    private lateinit var appBox: LinearLayout

    private val bg = Color.parseColor("#F2F1EE")
    private val card = Color.WHITE
    private val textMain = Color.parseColor("#222222")
    private val textSoft = Color.parseColor("#777777")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)
        store.ensureDefaults()
        setContentView(buildUi())
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    // ---------- Arayüz ----------

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radiusDp: Int = 12, dashed: Boolean = false) =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radiusDp).toFloat()
            if (dashed) setStroke(dp(1), Color.parseColor("#BBBBBB"), dp(6).toFloat(), dp(4).toFloat())
        }

    private fun header(text: String) = TextView(this).apply {
        this.text = text
        textSize = 13f
        setTextColor(textSoft)
        setPadding(dp(4), dp(14), 0, dp(6))
    }

    private fun buildUi(): View {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(24))
        }

        col.addView(header("TV köşesi"))
        tvBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(Color.TRANSPARENT, 12, dashed = true)
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }
        col.addView(tvBox)

        col.addView(header("Bugün"))
        col.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(card)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            addView(TextView(context).apply {
                text = "— adet · — TL"
                textSize = 20f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(textMain)
            })
            addView(TextView(context).apply {
                text = "Bekleyen sipariş · İade · Uyarılar"
                textSize = 13f
                setTextColor(textSoft)
            })
            addView(TextView(context).apply {
                text = "(panelalb bağlantısı tam sürümde gelecek)"
                textSize = 11f
                setTextColor(textSoft)
            })
        })

        col.addView(header("Uygulamalar"))
        appBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(appBox)

        return ScrollView(this).apply {
            setBackgroundColor(bg)
            addView(col)
        }
    }

    private fun refresh() {
        fillGrid(tvBox, store.tv, isTv = true)
        fillGrid(appBox, store.apps, isTv = false)
    }

    /** Düğmeleri 3'lü satırlar halinde dizer, sona "+" koyar. */
    private fun fillGrid(box: LinearLayout, list: List<Btn>, isTv: Boolean) {
        box.removeAllViews()
        val cells = list.mapIndexed { i, b -> buttonView(b, i, isTv) } + addButtonView(isTv)
        cells.chunked(3).forEach { rowCells ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            rowCells.forEach { cell ->
                row.addView(cell, LinearLayout.LayoutParams(0, dp(86), 1f).apply {
                    setMargins(dp(4), dp(4), dp(4), dp(4))
                })
            }
            repeat(3 - rowCells.size) {
                row.addView(View(this), LinearLayout.LayoutParams(0, dp(86), 1f).apply {
                    setMargins(dp(4), dp(4), dp(4), dp(4))
                })
            }
            box.addView(row)
        }
    }

    private fun cell(label: String, iconView: View): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = rounded(card)
            setPadding(dp(4), dp(6), dp(4), dp(6))
            addView(iconView, LinearLayout.LayoutParams(dp(40), dp(40)))
            addView(TextView(context).apply {
                text = label
                textSize = 12f
                setTextColor(textMain)
                gravity = Gravity.CENTER
                maxLines = 1
                setPadding(0, dp(4), 0, 0)
            })
        }

    private fun buttonView(b: Btn, index: Int, isTv: Boolean): View {
        val icon = ImageView(this)
        if (b.type == Btn.APP) {
            try {
                icon.setImageDrawable(packageManager.getApplicationIcon(b.target))
            } catch (e: Exception) {
                icon.setImageResource(android.R.drawable.sym_def_app_icon)
            }
        } else {
            icon.setImageResource(android.R.drawable.ic_menu_compass)
        }
        return cell(b.label, icon).apply {
            setOnClickListener { open(b, isTv) }
            setOnLongClickListener { editMenu(index, isTv); true }
        }
    }

    private fun addButtonView(isTv: Boolean): View {
        val plus = TextView(this).apply {
            text = "+"
            textSize = 26f
            gravity = Gravity.CENTER
            setTextColor(textSoft)
        }
        return cell("Ekle", plus).apply { setOnClickListener { addDialog(isTv) } }
    }

    // ---------- Açma ----------

    private fun open(b: Btn, isTv: Boolean) {
        val intent: Intent? = when (b.type) {
            Btn.APP -> packageManager.getLaunchIntentForPackage(b.target)
            else -> Intent(Intent.ACTION_VIEW, Uri.parse(b.target))
        }
        if (intent == null) {
            toast("${b.label} bulunamadı. Silinmiş olabilir.")
            return
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        try {
            if (isTv) {
                // Sağ üst köşe: ekran genişliğinin yaklaşık üçte biri, 16:9
                val screen = windowManager.maximumWindowMetrics.bounds
                val w = (screen.width() * 0.32).toInt()
                val h = w * 9 / 16
                val m = dp(12)
                val rect = Rect(screen.width() - w - m, m, screen.width() - m, m + h)
                val opts = ActivityOptions.makeBasic().setLaunchBounds(rect)
                startActivity(intent, opts.toBundle())
            } else {
                // Bölünmüş ekranda diğer yarıda aç
                intent.addFlags(Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)
                startActivity(intent)
            }
        } catch (e: Exception) {
            toast("Açılamadı: ${e.message}")
        }
    }

    // ---------- Ekleme / düzenleme ----------

    private fun addDialog(isTv: Boolean) {
        val apps = Store.installedApps(packageManager)
        val items = (listOf("Site adresi ekle…") + apps.map { it.label }).toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(if (isTv) "TV köşesine ekle" else "Düğme ekle")
            .setItems(items) { _, which ->
                if (which == 0) urlDialog(isTv) else save(isTv) { it.add(apps[which - 1]) }
            }
            .setNegativeButton("Vazgeç", null)
            .show()
    }

    private fun urlDialog(isTv: Boolean) {
        val name = EditText(this).apply { hint = "Ad (ör. panelalb)" }
        val url = EditText(this).apply {
            hint = "Adres (ör. https://...)"
            inputType = InputType.TYPE_TEXT_VARIATION_URI
        }
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(name)
            addView(url)
        }
        AlertDialog.Builder(this)
            .setTitle("Site adresi ekle")
            .setView(form)
            .setPositiveButton("Ekle") { _, _ ->
                var u = url.text.toString().trim()
                val n = name.text.toString().trim()
                if (u.isEmpty() || n.isEmpty()) {
                    toast("Ad ve adres boş olamaz")
                    return@setPositiveButton
                }
                if (!u.startsWith("http")) u = "https://$u"
                save(isTv) { it.add(Btn(Btn.URL, u, n)) }
            }
            .setNegativeButton("Vazgeç", null)
            .show()
    }

    private fun editMenu(index: Int, isTv: Boolean) {
        val list = if (isTv) store.tv else store.apps
        val label = list.getOrNull(index)?.label ?: return
        AlertDialog.Builder(this)
            .setTitle(label)
            .setItems(arrayOf("Öne al", "Geriye al", "Kaldır")) { _, which ->
                save(isTv) { l ->
                    when (which) {
                        0 -> if (index > 0) l.add(index - 1, l.removeAt(index))
                        1 -> if (index < l.size - 1) l.add(index + 1, l.removeAt(index))
                        2 -> l.removeAt(index)
                    }
                }
            }
            .setNegativeButton("Vazgeç", null)
            .show()
    }

    private fun save(isTv: Boolean, change: (MutableList<Btn>) -> Unit) {
        val list = if (isTv) store.tv else store.apps
        change(list)
        if (isTv) store.tv = list else store.apps = list
        refresh()
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
}

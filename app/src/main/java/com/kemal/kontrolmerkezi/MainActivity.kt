package com.kemal.kontrolmerkezi

import android.app.Activity
import android.app.ActivityOptions
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.view.KeyEvent
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextClock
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
    private lateinit var tvSlot: View
    private lateinit var workArea: View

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

    // Taslaktaki gibi başlık yok, sadece küçük boşluk
    private fun header(@Suppress("UNUSED_PARAMETER") text: String) = View(this).apply {
        minimumHeight = dp(8)
    }

    private fun buildUi(): View {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(24))
        }

        // Sağ üstte tarih ve saat
        col.addView(TextClock(this).apply {
            format24Hour = "HH:mm"
            format12Hour = "HH:mm"
            textSize = 26f
            setTextColor(textMain)
            gravity = Gravity.END
        })
        col.addView(TextClock(this).apply {
            format24Hour = "d MMMM yyyy, EEEE"
            format12Hour = "d MMMM yyyy, EEEE"
            textSize = 14f
            setTextColor(textSoft)
            gravity = Gravity.END
        })
        col.addView(TextView(this).apply {
            text = "Sürüm " + packageManager.getPackageInfo(packageName, 0).versionName
            textSize = 11f
            setTextColor(textSoft)
            gravity = Gravity.END
        })

        // TV penceresinin oturacağı yuva (genişliğe göre 16:9)
        tvSlot = TextView(this).apply {
            text = "TV burada açılır"
            textSize = 12f
            setTextColor(textSoft)
            gravity = Gravity.CENTER
            background = rounded(Color.TRANSPARENT, 12, dashed = true)
        }
        col.addView(tvSlot, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(200)).apply {
            topMargin = dp(8)
        })
        tvSlot.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
            val want = v.width * 9 / 16
            if (v.width > 0 && v.layoutParams.height != want) {
                v.layoutParams = v.layoutParams.apply { height = want }
            }
        }

        col.addView(header("TV seçimi"))
        tvBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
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

        // Spotify: çalanı kontrol eden düğmeler, adına dokununca Spotify açılır
        col.addView(header("Spotify"))
        col.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(card)
            setPadding(dp(14), dp(6), dp(8), dp(6))
            addView(TextView(context).apply {
                text = "Spotify'ı aç"
                textSize = 15f
                setTextColor(textMain)
                setOnClickListener { open(Btn(Btn.APP, "com.spotify.music", "Spotify"), isTv = false) }
            }, LinearLayout.LayoutParams(0, dp(48), 1f).apply { })
            listOf(
                "⏮" to KeyEvent.KEYCODE_MEDIA_PREVIOUS,
                "⏯" to KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                "⏭" to KeyEvent.KEYCODE_MEDIA_NEXT,
            ).forEach { (sym, key) ->
                addView(TextView(context).apply {
                    text = sym
                    textSize = 24f
                    gravity = Gravity.CENTER
                    setTextColor(textMain)
                    setOnClickListener { mediaKey(key) }
                }, LinearLayout.LayoutParams(dp(56), dp(48)))
            }
        })

        col.addView(header("Uygulamalar"))
        appBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(appBox)

        // Sol: uygulamaların pencere olarak açılacağı alan
        workArea = TextView(this).apply {
            text = "Uygulama alanı\nSağdan bir uygulama seç"
            textSize = 15f
            setTextColor(textSoft)
            gravity = Gravity.CENTER
            background = rounded(Color.TRANSPARENT, 16, dashed = true)
        }
        val strip = ScrollView(this).apply { addView(col) }

        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(bg)
            fitsSystemWindows = true
            setPadding(dp(12), dp(8), 0, dp(8))
            addView(workArea, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 0.64f).apply {
                topMargin = dp(4); bottomMargin = dp(4)
            })
            addView(strip, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 0.36f))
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
        val cols = if (isTv) 5 else 3
        val h = if (isTv) dp(56) else dp(78)
        cells.chunked(cols).forEach { rowCells ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            rowCells.forEach { cell ->
                row.addView(cell, LinearLayout.LayoutParams(0, h, 1f).apply {
                    setMargins(dp(4), dp(4), dp(4), dp(4))
                })
            }
            repeat(cols - rowCells.size) {
                row.addView(View(this), LinearLayout.LayoutParams(0, h, 1f).apply {
                    setMargins(dp(4), dp(4), dp(4), dp(4))
                })
            }
            box.addView(row)
        }
    }

    private fun cell(label: String, iconView: View, small: Boolean = false): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = rounded(card)
            setPadding(dp(4), dp(6), dp(4), dp(6))
            val size = if (small) dp(36) else dp(40)
            addView(iconView, LinearLayout.LayoutParams(size, size))
            if (!small) addView(TextView(context).apply {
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
        return cell(b.label, icon, small = isTv).apply {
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
        return cell("Ekle", plus, small = isTv).apply { setOnClickListener { addDialog(isTv) } }
    }

    // ---------- Açma ----------

    /** Bir görünümün ekrandaki gerçek yeri. Pencereler tam bu alanın üstüne açılır. */
    private fun screenRect(v: View): Rect {
        val loc = IntArray(2)
        v.getLocationOnScreen(loc)
        return Rect(loc[0], loc[1], loc[0] + v.width, loc[1] + v.height)
    }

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
            // TV'ler sağ üstteki yuvaya, diğer her şey soldaki uygulama alanına pencere olarak açılır
            val target = screenRect(if (isTv) tvSlot else workArea)
            val opts = ActivityOptions.makeBasic().setLaunchBounds(target)
            startActivity(intent, opts.toBundle())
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

    /** Çalan müziğe (Spotify vb.) oynat/duraklat/ileri/geri komutu gönderir. */
    private fun mediaKey(code: Int) {
        val am = getSystemService(AUDIO_SERVICE) as AudioManager
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
}

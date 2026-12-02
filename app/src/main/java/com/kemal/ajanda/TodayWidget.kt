package com.kemal.ajanda

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.view.View
import android.widget.RemoteViews
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Ana ekran widget'ı: Bugünün Ajandası (bugünün ve gecikmiş açık işleri). */
class TodayWidget : AppWidgetProvider() {

    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        for (id in ids) mgr.updateAppWidget(id, build(ctx))
    }

    companion object {
        private val rows = intArrayOf(R.id.r1, R.id.r2, R.id.r3, R.id.r4, R.id.r5, R.id.r6)
        private val tr = Locale("tr", "TR")

        fun refreshAll(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, TodayWidget::class.java))
            if (ids.isNotEmpty()) for (id in ids) mgr.updateAppWidget(id, build(ctx))
        }

        fun build(ctx: Context): RemoteViews {
            val v = RemoteViews(ctx.packageName, R.layout.widget_today)
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            v.setTextViewText(R.id.wDate, SimpleDateFormat("d MMMM EEEE", tr).format(Date()))

            val list = Reminders.openTasks(ctx)
                .filter { it.due <= today }
                .sortedWith(compareBy({ it.due }, { if (it.time.isEmpty()) "99" else it.time }))

            for ((i, rid) in rows.withIndex()) {
                if (i < list.size) {
                    val t = list[i]
                    val late = t.due < today
                    val label = when {
                        late -> shortDate(t.due) + "  " + t.text
                        t.time.isNotEmpty() -> t.time + "  " + t.text
                        else -> "•  " + t.text
                    }
                    v.setTextViewText(rid, label)
                    v.setTextColor(rid, if (late) Color.parseColor("#A5342B") else Color.parseColor("#26292D"))
                    v.setViewVisibility(rid, View.VISIBLE)
                } else {
                    v.setViewVisibility(rid, View.GONE)
                }
            }
            when {
                list.isEmpty() -> { v.setTextViewText(R.id.wFoot, "Bugün için görev yok"); v.setViewVisibility(R.id.wFoot, View.VISIBLE) }
                list.size > rows.size -> { v.setTextViewText(R.id.wFoot, "+" + (list.size - rows.size) + " iş daha"); v.setViewVisibility(R.id.wFoot, View.VISIBLE) }
                else -> v.setViewVisibility(R.id.wFoot, View.GONE)
            }

            val open = PendingIntent.getActivity(
                ctx, 0,
                Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            v.setOnClickPendingIntent(R.id.wRoot, open)
            return v
        }

        private fun shortDate(due: String): String = try {
            SimpleDateFormat("d MMM", tr).format(SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(due)!!)
        } catch (_: Exception) { due }
    }
}

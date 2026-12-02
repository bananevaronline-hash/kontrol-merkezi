package com.kemal.ajanda

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Hatırlatmalar: saatli işler o saatte, saatsiz işler o gün 09:00'da.
 * Uygulama kapalıyken de AlarmManager ile çalışır.
 */
object Reminders {
    private const val CHANNEL = "hatirlatma"
    private const val PREFS = "hatirlatma"
    private const val SENT = "gonderilen"
    private const val WINDOW_MS = 12L * 60 * 60 * 1000

    data class Task(val id: String, val text: String, val due: String, val time: String, val at: Long, val notified: Boolean)

    private val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)

    fun openTasks(ctx: Context): List<Task> {
        val raw = Store.read(ctx, "todos") ?: return emptyList()
        val out = mutableListOf<Task>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                if (o.optBoolean("done")) continue
                val due = o.optString("due")
                if (due.isEmpty()) continue
                val time = o.optString("time")
                val at = try { fmt.parse("$due ${if (time.isEmpty()) "09:00" else time}")?.time ?: continue } catch (_: Exception) { continue }
                out.add(Task(o.optString("id"), o.optString("text"), due, time, at, o.optBoolean("notified")))
            }
        } catch (_: Exception) {}
        return out
    }

    /** Vakti gelmiş işlerin bildirimini gönderir ve bir sonraki alarmı kurar. */
    fun schedule(ctx: Context) {
        val now = System.currentTimeMillis()
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val sent = prefs.getStringSet(SENT, emptySet())!!.toMutableSet()
        val tasks = openTasks(ctx)

        for (t in tasks) {
            val key = t.id + "|" + t.at
            if (t.at <= now && t.at >= now - WINDOW_MS && !t.notified && key !in sent) {
                notify(ctx, t)
                sent.add(key)
            }
        }
        // Eski kayıtları temizle
        val alive = tasks.map { it.id + "|" + it.at }.toSet()
        sent.retainAll(alive)
        prefs.edit().putStringSet(SENT, sent).apply()

        val next = tasks.filter { it.at > now }.minOfOrNull { it.at }
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(
            ctx, 1, Intent(ctx, ReminderReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        am.cancel(pi)
        if (next != null) {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pi)
            }
        }
    }

    private fun notify(ctx: Context, t: Task) {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL) == null) {
            val ch = NotificationChannel(CHANNEL, "Hatırlatmalar", NotificationManager.IMPORTANCE_HIGH)
            ch.description = "Kemal-Ajanda görev hatırlatmaları"
            ch.enableVibration(true)
            nm.createNotificationChannel(ch)
        }
        val open = PendingIntent.getActivity(
            ctx, t.id.hashCode(),
            Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val title = if (t.time.isEmpty()) "Bugün yapılacak" else "Hatırlatma, ${t.time}"
        val b = Notification.Builder(ctx, CHANNEL)
        val n = b.setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(title)
            .setContentText(t.text)
            .setStyle(Notification.BigTextStyle().bigText(t.text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_REMINDER)
            .build()
        try { nm.notify(t.id.hashCode(), n) } catch (_: SecurityException) {}
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Reminders.schedule(ctx)
        TodayWidget.refreshAll(ctx)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Reminders.schedule(ctx)
        TodayWidget.refreshAll(ctx)
    }
}

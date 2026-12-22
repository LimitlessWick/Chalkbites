package app.macrolog.data

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.macrolog.MainActivity
import app.macrolog.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Daily meal reminders. Each one is an inexact alarm (no special permission needed) that fires within
 * ten minutes of its time; when it fires, it notifies only if that meal isn't logged yet today,
 * then books itself for tomorrow.
 */
object Reminders {
    const val CHANNEL = "meal_reminders"
    const val EXTRA_OPEN = "open"

    fun schedule(context: Context, list: List<Reminder>) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        DEFAULT_REMINDERS.forEachIndexed { i, d ->
            val r = list.firstOrNull { it.type == d.type } ?: d
            val pi = pending(context, r.type, i)
            am.cancel(pi)
            val at = if (r.type == CHECKIN) nextSunday(r.time) else nextTrigger(r.time)
            if (r.on) am.setWindow(AlarmManager.RTC_WAKEUP, at, 10 * 60 * 1000L, pi)
        }
    }

    private fun pending(context: Context, type: String, i: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context, 100 + i,
            Intent(context, ReminderReceiver::class.java).putExtra("type", type),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    fun nextTrigger(time: String): Long {
        val t = runCatching { LocalTime.parse(time) }.getOrDefault(LocalTime.NOON)
        var at = LocalDate.now().atTime(t)
        if (!at.isAfter(LocalDateTime.now())) at = at.plusDays(1)
        return at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    fun nextSunday(time: String): Long {
        val t = runCatching { LocalTime.parse(time) }.getOrDefault(LocalTime.of(18, 0))
        var at = LocalDate.now().with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)).atTime(t)
        if (!at.isAfter(LocalDateTime.now())) at = at.plusWeeks(1)
        return at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm?.createNotificationChannel(
            NotificationChannel(CHANNEL, "Meal reminders", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "A nudge when a meal hasn't been logged yet"
            }
        )
    }

    fun canNotify(context: Context): Boolean =
        (Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun notify(context: Context, type: String) {
        if (!canNotify(context)) return
        ensureChannel(context)
        val checkin = type == CHECKIN
        val open = PendingIntent.getActivity(
            context, if (checkin) 201 else 200,
            Intent(context, MainActivity::class.java).putExtra(EXTRA_OPEN, if (checkin) "checkin" else "log")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_chalkbites)
            .setContentTitle(if (checkin) "Your weekly check-in" else "Log your ${type.lowercase()}?")
            .setContentText(
                if (checkin) "See how your week went and whether your goals need a tweak."
                else "You haven't logged ${type.lowercase()} yet. Snap a photo or tap a favorite."
            )
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(300 + DEFAULT_REMINDERS.indexOfFirst { it.type == type }.coerceAtLeast(0), n)
        } catch (e: SecurityException) {
            // Notifications were turned off between the check and the post.
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val type = intent.getStringExtra("type") ?: return
        val done = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val s = SettingsRepo(context).flow.first()
                Reminders.schedule(context, s.reminders) // books tomorrow's
                val on = s.reminders.firstOrNull { it.type == type }?.on == true
                if (on && (type == CHECKIN || AppDb.get(context).meals().countOfType(LocalDate.now().toString(), type) == 0)) {
                    Reminders.notify(context, type)
                }
            } finally {
                done.finish()
            }
        }
    }
}

/** Alarms are cleared on reboot, app update or a clock change, so book them again. */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in ALLOWED_ACTIONS) return
        val done = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                Reminders.schedule(context, SettingsRepo(context).flow.first().reminders)
            } finally {
                done.finish()
            }
        }
    }

    companion object {
        private val ALLOWED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
        )
    }
}

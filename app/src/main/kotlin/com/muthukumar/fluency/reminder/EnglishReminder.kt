package com.muthukumar.fluency.reminder

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.muthukumar.fluency.R
import com.muthukumar.fluency.data.ProgressDb
import com.muthukumar.fluency.data.loadSettings
import com.muthukumar.fluency.domain.Streaks
import com.muthukumar.fluency.nav.FluencyNav
import java.time.LocalDate
import java.util.Calendar

/** Daily "time to practise" notification, skipped when today's lesson is already done. */
object EnglishReminder {
    private const val CHANNEL = "english_reminder"
    private const val REQUEST = 2201

    /** Receivers run in a cold process: only SharedPreferences here, never the 34 MB content DB. */
    fun sync(context: Context) {
        val settings = loadSettings(context.applicationContext)
        val am = context.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(
            context, REQUEST, Intent(context, EnglishReminderReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        am.cancel(pi)
        if (!settings.reminder) return
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, settings.reminderHour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }
        am.setInexactRepeating(AlarmManager.RTC_WAKEUP, cal.timeInMillis, AlarmManager.INTERVAL_DAY, pi)
    }

    /** Also called on boot, app update, timezone and clock changes: alarms do not survive any of them. */
    fun syncIfEnabled(context: Context) {
        if (loadSettings(context.applicationContext).reminder) sync(context)
    }

    fun show(context: Context) {
        val today = LocalDate.now().toEpochDay()
        val db = ProgressDb(context.applicationContext)
        val stats = try {
            db.days()
        } finally {
            db.close()
        }
        if ((stats.firstOrNull { it.day == today }?.xp ?: 0) > 0) return

        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "English practice", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(context, REQUEST, FluencyNav.open(context), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val streak = Streaks.current(stats.filter { it.xp > 0 }.map { it.day }.toSet(), today)
        val text = if (streak > 0) "Keep your $streak-day streak going — five minutes is enough."
        else "A few new words and a quick quiz. Five minutes makes a difference."
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.english_ic_notification)
            .setContentTitle("Time for your English lesson")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(REQUEST, n)
        } catch (_: SecurityException) {
            // Notification permission not granted.
        }
    }
}

class EnglishReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = EnglishReminder.show(context)
}

class EnglishBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED -> EnglishReminder.syncIfEnabled(context)
        }
    }
}

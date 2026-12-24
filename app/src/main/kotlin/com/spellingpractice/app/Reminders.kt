package com.spellingpractice.app

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.spellingpractice.core.DataFile
import com.spellingpractice.core.Reminder
import com.spellingpractice.core.nextReminder
import com.spellingpractice.core.reminderText
import java.time.LocalDate
import java.time.ZonedDateTime

private const val CHANNEL = "practice"
private const val NOTIFICATION_ID = 1
private const val ACTION_REMIND = "com.spellingpractice.app.REMIND"

/** Sets the next daily reminder, or clears it when reminders are off. */
fun scheduleReminder(context: Context, reminder: Reminder) {
    val alarms = context.getSystemService(AlarmManager::class.java)
    val intent = Intent(context, ReminderReceiver::class.java).setAction(ACTION_REMIND)
    val alarm = PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    if (reminder.enabled) {
        val time = nextReminder(ZonedDateTime.now(), reminder).toInstant().toEpochMilli()
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, alarm)
    } else {
        alarms.cancel(alarm)
    }
}

fun clearReminder(context: Context) = NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)

/** Shows the reminder. Also sets it again after a restart, an app update or a clock change, which all clear it. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val data = DataFile((context.applicationContext as SpellingApplication).dataFile).load()
        scheduleReminder(context, data.reminder)
        if (intent.action != ACTION_REMIND || !data.reminder.enabled) return
        reminderText(data, LocalDate.now().toEpochDay())?.let { show(context, it) }
    }

    private fun show(context: Context, text: String) {
        val allowed = android.os.Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!allowed) return
        val channel = NotificationChannel(CHANNEL, "Practice reminders", NotificationManager.IMPORTANCE_DEFAULT)
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_star)
            .setContentTitle("Time for spelling practice")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }
}

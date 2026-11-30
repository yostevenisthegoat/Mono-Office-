package com.example.monooffice.features.suite

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.monooffice.core.database.CalendarEventEntity
import java.text.SimpleDateFormat
import java.util.Locale

class CalendarReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "Calendar Reminder"
        val body = intent.getStringExtra(EXTRA_BODY) ?: "Upcoming MonoOffice event"
        val notifId = intent.getIntExtra(EXTRA_NOTIF_ID, 1001)

        CalendarReminderHelper.ensureChannel(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPending = PendingIntent.getActivity(
            context,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CalendarReminderHelper.CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPending)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm?.notify(notifId, notification)
    }

    companion object {
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_BODY = "extra_body"
        const val EXTRA_NOTIF_ID = "extra_notif_id"
    }
}

object CalendarReminderHelper {
    const val CHANNEL_ID = "monooffice_calendar_reminders"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    "Calendar Reminders",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Local offline calendar event reminders"
                }
                nm.createNotificationChannel(ch)
            }
        }
    }

    fun scheduleReminder(context: Context, event: CalendarEventEntity): Boolean {
        if (event.reminderMinutes <= 0) {
            cancelReminder(context, event.id)
            return false
        }
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val parsedMs = runCatching {
            fmt.parse("${event.dateIso} ${event.startTime}")?.time
        }.getOrNull() ?: return false

        val triggerAt = parsedMs - event.reminderMinutes * 60_000L
        if (triggerAt <= System.currentTimeMillis()) {
            return false
        }

        ensureChannel(context)
        val reqCode = event.id.hashCode()
        val intent = Intent(context, CalendarReminderReceiver::class.java).apply {
            putExtra(CalendarReminderReceiver.EXTRA_TITLE, event.title)
            putExtra(
                CalendarReminderReceiver.EXTRA_BODY,
                "${event.dateIso} ${event.startTime}" +
                    if (event.location.isNotBlank()) " • ${event.location}" else ""
            )
            putExtra(CalendarReminderReceiver.EXTRA_NOTIF_ID, reqCode)
        }
        val pending = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        return true
    }

    fun cancelReminder(context: Context, eventId: String) {
        val intent = Intent(context, CalendarReminderReceiver::class.java)
        val pending = PendingIntent.getBroadcast(
            context,
            eventId.hashCode(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        am.cancel(pending)
    }
}

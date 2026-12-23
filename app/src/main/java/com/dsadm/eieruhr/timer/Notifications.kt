package com.dsadm.eieruhr.timer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.media.AudioAttributes
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.text.format.DateFormat
import com.dsadm.eieruhr.MainActivity
import com.dsadm.eieruhr.R
import com.dsadm.eieruhr.domain.Doneness
import com.dsadm.eieruhr.labelRes
import com.dsadm.eieruhr.labels
import java.util.Date

object Notifications {
    private const val CHANNEL_COUNTDOWN = "countdown"
    private const val CHANNEL_ALARM = "alarm"
    private const val ID_COUNTDOWN = 1
    private const val ID_ALARM = 2
    private const val ID_REMOVE_PROMPT = 3
    private const val ID_BOILING = 5
    private val VIBRATION = longArrayOf(0, 600, 300, 600, 300, 900, 800)

    private fun manager(context: Context): NotificationManager =
        context.getSystemService(NotificationManager::class.java)

    private fun ensureChannels(context: Context) {
        val countdown = NotificationChannel(
            CHANNEL_COUNTDOWN,
            context.getString(R.string.channel_countdown),
            NotificationManager.IMPORTANCE_LOW,
        )
        // USAGE_ALARM: klingelt über die Wecker-Lautstärke, auch wenn das Handy stumm ist.
        val alarm = NotificationChannel(
            CHANNEL_ALARM,
            context.getString(R.string.channel_alarm),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            setSound(
                Settings.System.DEFAULT_ALARM_ALERT_URI,
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            enableVibration(true)
            vibrationPattern = VIBRATION
        }
        manager(context).createNotificationChannels(listOf(countdown, alarm))
    }

    private fun openApp(context: Context): PendingIntent =
        PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun action(context: Context, labelRes: Int, action: String): Notification.Action =
        Notification.Action.Builder(
            null as Icon?,
            context.getString(labelRes),
            TimerReceiver.pendingIntent(context, action),
        ).build()

    /** Laufender Countdown; das System zählt selbst herunter, ohne dass die App läuft. */
    fun showCountdown(context: Context, state: TimerState.Running) {
        ensureChannels(context)
        // Der Timer rechnet mit elapsedRealtime, die Benachrichtigung braucht die Uhrzeit.
        val offset = System.currentTimeMillis() - SystemClock.elapsedRealtime()
        val timeFormat = DateFormat.getTimeFormat(context)
        val endWallClockMillis = state.endElapsedMillis + offset
        val doneAt = timeFormat.format(Date(endWallClockMillis))
        val next = state.removals.firstOrNull()
        val text = if (next != null) {
            context.getString(
                R.string.notif_next_removal,
                context.getString(next.doneness.labelRes),
                timeFormat.format(Date(next.atElapsedMillis + offset)),
                doneAt,
            )
        } else {
            context.getString(R.string.done_at, doneAt)
        }
        val builder = Notification.Builder(context, CHANNEL_COUNTDOWN)
            .setSmallIcon(R.drawable.ic_egg)
            .setContentTitle(context.getString(R.string.notif_running_title))
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(Notification.CATEGORY_STOPWATCH)
            .setShowWhen(true)
            .setWhen(endWallClockMillis)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setContentIntent(openApp(context))
            .addAction(action(context, R.string.cancel, TimerReceiver.ACTION_CANCEL))
        if (Build.VERSION.SDK_INT >= 36) {
            // Android 16 Live Update: Chip in der Statusleiste, Sperrbildschirm, AOD.
            builder.addExtras(
                Bundle().apply { putBoolean(Notification.EXTRA_REQUEST_PROMOTED_ONGOING, true) },
            )
        }
        manager(context).notify(ID_COUNTDOWN, builder.build())
    }

    fun cancelCountdown(context: Context) = manager(context).cancel(ID_COUNTDOWN)

    /** Klingelt in Schleife, bis gestoppt wird. */
    fun showAlarm(context: Context) {
        ensureChannels(context)
        val notification = Notification.Builder(context, CHANNEL_ALARM)
            .setSmallIcon(R.drawable.ic_egg)
            .setContentTitle(context.getString(R.string.notif_done_title))
            .setContentText(context.getString(R.string.done_text))
            .setCategory(Notification.CATEGORY_ALARM)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setContentIntent(openApp(context))
            // Ab Android 14 lässt sich auch ein Daueralarm wegwischen: das zählt als "Stopp".
            .setDeleteIntent(TimerReceiver.pendingIntent(context, TimerReceiver.ACTION_STOP))
            .addAction(action(context, R.string.stop, TimerReceiver.ACTION_STOP))
            .build()
        notification.flags = notification.flags or Notification.FLAG_INSISTENT
        manager(context).notify(ID_ALARM, notification)
    }

    fun cancelAlarm(context: Context) = manager(context).cancel(ID_ALARM)

    /** Zwischenruf beim gestaffelten Kochen: klingelt, bis die Eier als „raus“ bestätigt sind. */
    fun showRemovePrompt(context: Context, donenesses: List<Doneness>) {
        ensureChannels(context)
        val notification = Notification.Builder(context, CHANNEL_ALARM)
            .setSmallIcon(R.drawable.ic_egg)
            .setContentTitle(context.getString(R.string.remove_now, donenesses.labels(context)))
            .setContentText(context.getString(R.string.remove_now_text))
            .setCategory(Notification.CATEGORY_ALARM)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setContentIntent(openApp(context))
            .setDeleteIntent(TimerReceiver.pendingIntent(context, TimerReceiver.ACTION_REMOVED))
            .addAction(action(context, R.string.removed, TimerReceiver.ACTION_REMOVED))
            .build()
        notification.flags = notification.flags or Notification.FLAG_INSISTENT
        manager(context).notify(ID_REMOVE_PROMPT, notification)
    }

    fun cancelRemovePrompt(context: Context) = manager(context).cancel(ID_REMOVE_PROMPT)

    /** Siede-Erkennung hat angeschlagen: klingelt, bis bestätigt oder der Timer gestartet wird. */
    fun showBoiling(context: Context) {
        ensureChannels(context)
        val notification = Notification.Builder(context, CHANNEL_ALARM)
            .setSmallIcon(R.drawable.ic_egg)
            .setContentTitle(context.getString(R.string.boil_detected))
            .setCategory(Notification.CATEGORY_ALARM)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setContentIntent(openApp(context))
            .addAction(action(context, R.string.ok, TimerReceiver.ACTION_BOIL_OK))
            .build()
        notification.flags = notification.flags or Notification.FLAG_INSISTENT
        manager(context).notify(ID_BOILING, notification)
    }

    fun cancelBoiling(context: Context) = manager(context).cancel(ID_BOILING)

    fun isAlarmShowing(context: Context): Boolean =
        manager(context).activeNotifications.any { it.id == ID_ALARM }

    fun areEnabled(context: Context): Boolean = manager(context).areNotificationsEnabled()
}

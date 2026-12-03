package com.dsadm.eieruhr.timer

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.dsadm.eieruhr.data.EggPrefs

class TimerReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        TimerController.ensureLoaded(context)
        when (intent.action) {
            ACTION_FIRE -> TimerController.onAlarmFired(context)
            ACTION_CANCEL -> TimerController.cancel(context)
            ACTION_STOP -> TimerController.stopRinging(context)
            ACTION_QUENCH -> TimerController.stopRinging(context, EggPrefs.quenchSeconds(context))
            ACTION_ADDED -> TimerController.confirmAdded(context)
            ACTION_BOIL_OK -> Notifications.cancelBoiling(context)
            // Läuft schon einer oder fehlen Benachrichtigungen, bleibt der Tipp ohne Wirkung.
            ACTION_START_FAVORITE -> QuickStart.start(context)
        }
    }

    companion object {
        const val ACTION_FIRE = "com.dsadm.eieruhr.action.FIRE"
        const val ACTION_CANCEL = "com.dsadm.eieruhr.action.CANCEL"
        const val ACTION_STOP = "com.dsadm.eieruhr.action.STOP"
        const val ACTION_QUENCH = "com.dsadm.eieruhr.action.QUENCH"
        const val ACTION_ADDED = "com.dsadm.eieruhr.action.ADDED"
        const val ACTION_BOIL_OK = "com.dsadm.eieruhr.action.BOIL_OK"
        const val ACTION_START_FAVORITE = "com.dsadm.eieruhr.action.START_FAVORITE"

        fun pendingIntent(context: Context, action: String): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                0,
                Intent(context, TimerReceiver::class.java).setAction(action),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
    }
}

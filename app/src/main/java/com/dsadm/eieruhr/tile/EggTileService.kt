package com.dsadm.eieruhr.tile

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.text.format.DateFormat
import com.dsadm.eieruhr.MainActivity
import com.dsadm.eieruhr.R
import com.dsadm.eieruhr.favoriteSummary
import com.dsadm.eieruhr.timer.QuickStart
import com.dsadm.eieruhr.timer.QuickStartResult
import com.dsadm.eieruhr.timer.TimerController
import com.dsadm.eieruhr.timer.TimerState
import java.util.Date

/** Schnelleinstellungs-Kachel: startet das Lieblingsei, stoppt den Alarm. */
class EggTileService : TileService() {

    override fun onStartListening() {
        TimerController.ensureLoaded(this)
        refresh()
    }

    override fun onClick() {
        TimerController.ensureLoaded(this)
        when (TimerController.state.value) {
            TimerState.Idle ->
                // Ohne Benachrichtigungen würde der Timer stumm ablaufen: erst in der App erlauben.
                if (QuickStart.start(this) == QuickStartResult.NeedsNotifications) openApp()
            is TimerState.Running -> openApp()
            TimerState.Ringing -> TimerController.stopRinging(this)
        }
        refresh()
    }

    private fun refresh() {
        val tile = qsTile ?: return
        when (val state = TimerController.state.value) {
            TimerState.Idle -> {
                tile.state = Tile.STATE_INACTIVE
                tile.subtitle = favoriteSummary(this)
            }
            is TimerState.Running -> {
                val doneAt = System.currentTimeMillis() + (state.endElapsedMillis - SystemClock.elapsedRealtime())
                tile.state = Tile.STATE_ACTIVE
                tile.subtitle = getString(R.string.done_at, DateFormat.getTimeFormat(this).format(Date(doneAt)))
            }
            TimerState.Ringing -> {
                tile.state = Tile.STATE_ACTIVE
                tile.subtitle = getString(R.string.tap_to_stop)
            }
        }
        tile.updateTile()
    }

    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(
                PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE),
            )
        } else {
            @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated")
            startActivityAndCollapse(intent)
        }
    }
}

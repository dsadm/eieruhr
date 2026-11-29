package com.dsadm.eieruhr.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.dsadm.eieruhr.MainActivity
import com.dsadm.eieruhr.R
import com.dsadm.eieruhr.favoriteSummary
import com.dsadm.eieruhr.labels
import com.dsadm.eieruhr.timer.Notifications
import com.dsadm.eieruhr.timer.Phase
import com.dsadm.eieruhr.timer.TimerController
import com.dsadm.eieruhr.timer.TimerReceiver
import com.dsadm.eieruhr.timer.TimerState

/** Homescreen-Widget: zeigt das Lieblingsei, startet es per Tipp und zählt dann herunter. */
class EggWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        manager.updateAppWidget(ids, buildViews(context))
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == Intent.ACTION_LOCALE_CHANGED) updateAll(context)
    }

    companion object {
        fun updateAll(context: Context) {
            val app = context.applicationContext
            val manager = AppWidgetManager.getInstance(app) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(app, EggWidgetProvider::class.java))
            if (ids.isNotEmpty()) manager.updateAppWidget(ids, buildViews(app))
        }

        private fun buildViews(context: Context): RemoteViews {
            TimerController.ensureLoaded(context)
            val views = RemoteViews(context.packageName, R.layout.widget_egg)
            val openApp = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            when (val state = TimerController.state.value) {
                TimerState.Idle -> {
                    views.setTextViewText(R.id.widget_title, context.getString(R.string.widget_start))
                    views.setTextViewText(R.id.widget_subtitle, favoriteSummary(context))
                    showCountdown(views, false)
                    // Ohne Benachrichtigungen würde der Timer stumm ablaufen: erst in der App erlauben.
                    views.setOnClickPendingIntent(
                        R.id.widget_root,
                        if (Notifications.areEnabled(context)) {
                            TimerReceiver.pendingIntent(context, TimerReceiver.ACTION_START_FAVORITE)
                        } else {
                            openApp
                        },
                    )
                }
                is TimerState.Running -> {
                    views.setChronometer(R.id.widget_countdown, state.endElapsedMillis, null, true)
                    views.setChronometerCountDown(R.id.widget_countdown, true)
                    showCountdown(views, true)
                    if (state.prompt.isNotEmpty()) {
                        // Gestaffeltes Kochen: Tipp bestätigt, dass das nächste Ei drin ist.
                        views.setTextViewText(
                            R.id.widget_title,
                            context.getString(R.string.add_now, state.prompt.labels(context)),
                        )
                        views.setOnClickPendingIntent(
                            R.id.widget_root,
                            TimerReceiver.pendingIntent(context, TimerReceiver.ACTION_ADDED),
                        )
                    } else {
                        views.setTextViewText(
                            R.id.widget_title,
                            context.getString(
                                if (state.phase == Phase.QUENCH) R.string.quench_title else R.string.notif_running_title,
                            ),
                        )
                        views.setOnClickPendingIntent(R.id.widget_root, openApp)
                    }
                }
                TimerState.Ringing -> {
                    views.setTextViewText(R.id.widget_title, context.getString(R.string.done_title))
                    views.setTextViewText(R.id.widget_subtitle, context.getString(R.string.tap_to_stop))
                    showCountdown(views, false)
                    views.setOnClickPendingIntent(
                        R.id.widget_root,
                        TimerReceiver.pendingIntent(context, TimerReceiver.ACTION_STOP),
                    )
                }
            }
            return views
        }

        private fun showCountdown(views: RemoteViews, show: Boolean) {
            views.setViewVisibility(R.id.widget_countdown, if (show) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.widget_subtitle, if (show) View.GONE else View.VISIBLE)
        }
    }
}

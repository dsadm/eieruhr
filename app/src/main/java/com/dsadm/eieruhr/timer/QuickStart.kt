package com.dsadm.eieruhr.timer

import android.content.Context
import com.dsadm.eieruhr.data.FavoriteEgg
import com.dsadm.eieruhr.domain.Doneness

enum class QuickStartResult {
    Started,

    /** Es läuft oder klingelt schon ein Timer; er bleibt unberührt. */
    Busy,

    /** Ohne Benachrichtigungen würde der Timer stumm ablaufen: erst in der App erlauben. */
    NeedsNotifications,
}

/**
 * Startet das Lieblingsei von außerhalb der App (Kachel, Widget, Shortcuts). Anders als in der App
 * gibt es hier keinen Erlaubnis-Dialog, deshalb startet ohne Benachrichtigungen nichts.
 */
object QuickStart {
    /** [donenesses] ersetzt die gemerkten Garstufen, z. B. für einen Shortcut. */
    fun start(context: Context, donenesses: Set<Doneness>? = null): QuickStartResult {
        TimerController.ensureLoaded(context)
        if (TimerController.state.value != TimerState.Idle) return QuickStartResult.Busy
        if (!Notifications.areEnabled(context)) return QuickStartResult.NeedsNotifications
        val favorite = FavoriteEgg.load(context)
        val choice = if (donenesses == null) favorite else favorite.copy(donenesses = donenesses)
        return if (TimerController.start(context, FavoriteEgg.plan(context, choice))) {
            QuickStartResult.Started
        } else {
            QuickStartResult.Busy
        }
    }
}

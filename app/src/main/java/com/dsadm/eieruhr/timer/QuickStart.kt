package com.dsadm.eieruhr.timer

import android.content.Context
import com.dsadm.eieruhr.data.EggPrefs
import com.dsadm.eieruhr.data.FavoriteEgg
import com.dsadm.eieruhr.domain.Doneness

/** Startet das Lieblingsei ohne Umweg über die Oberfläche (Kachel, Widget, Shortcuts). */
object QuickStart {
    /** [donenesses] ersetzt die gemerkten Garstufen, z. B. für einen Shortcut. */
    fun start(context: Context, donenesses: Set<Doneness>? = null) {
        val favorite = FavoriteEgg.load(context)
        val choice = if (donenesses == null) favorite else favorite.copy(donenesses = donenesses)
        EggPrefs.setLastRunDoneness(context, choice.donenesses.singleOrNull())
        TimerController.start(context, FavoriteEgg.plan(context, choice))
    }
}

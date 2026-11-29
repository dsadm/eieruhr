package com.dsadm.eieruhr.timer

import android.content.Context
import com.dsadm.eieruhr.data.EggPrefs
import com.dsadm.eieruhr.domain.Doneness

/** Startet das Lieblingsei ohne Umweg über die Oberfläche (Kachel, Widget, Shortcuts). */
object QuickStart {
    fun start(context: Context, donenesses: Set<Doneness> = EggPrefs.donenesses(context)) {
        EggPrefs.setLastRunDoneness(context, donenesses.singleOrNull())
        TimerController.start(context, EggPrefs.plan(context, donenesses))
    }
}

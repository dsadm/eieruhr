package com.dsadm.eieruhr

import android.content.Context
import com.dsadm.eieruhr.data.EggPrefs
import com.dsadm.eieruhr.domain.Doneness
import com.dsadm.eieruhr.domain.EggSize
import com.dsadm.eieruhr.domain.StartTemp
import java.util.Locale

val Doneness.labelRes: Int
    get() = when (this) {
        Doneness.SOFT -> R.string.doneness_soft
        Doneness.MEDIUM -> R.string.doneness_medium
        Doneness.HARD -> R.string.doneness_hard
    }

val StartTemp.labelRes: Int
    get() = when (this) {
        StartTemp.FRIDGE -> R.string.start_temp_fridge
        StartTemp.ROOM -> R.string.start_temp_room
    }

/** Z. B. "Wachsweich + Hart". */
fun Iterable<Doneness>.labels(context: Context): String =
    joinToString(" + ") { context.getString(it.labelRes) }

fun formatDuration(millis: Long): String {
    val totalSeconds = millis / 1000
    return String.format(Locale.ROOT, "%d:%02d", totalSeconds / 60, totalSeconds % 60)
}

/** Dauer des Abschreck-Timers, z. B. "30 s" oder "1 min". */
fun quenchLabel(context: Context, seconds: Int): String =
    if (seconds % 60 == 0) {
        context.getString(R.string.quench_minutes, seconds / 60)
    } else {
        context.getString(R.string.quench_seconds, seconds)
    }

/** Gewichtsklasse oder gewogenes Gewicht, z. B. "M" oder "62 g". */
fun weightLabel(context: Context, size: EggSize, weighedGrams: Int?): String =
    weighedGrams?.let { context.getString(R.string.grams_value, it) } ?: size.name

/** Kurzbeschreibung des Lieblingseis für Kachel und Widget, z. B. "Wachsweich · M · 6:35". */
fun favoriteSummary(context: Context): String = context.getString(
    R.string.favorite_summary,
    EggPrefs.donenesses(context).labels(context),
    weightLabel(context, EggPrefs.size(context), EggPrefs.weighedGrams(context)),
    formatDuration(EggPrefs.plan(context).totalSeconds * 1000L),
)

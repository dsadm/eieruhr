package com.dsadm.eieruhr.data

import android.content.Context
import android.content.SharedPreferences
import com.dsadm.eieruhr.domain.CookingTally
import com.dsadm.eieruhr.domain.Doneness
import com.dsadm.eieruhr.domain.EggCalculator
import com.dsadm.eieruhr.domain.PendingFeedback
import com.dsadm.eieruhr.widget.EggWidgetProvider

/** Einstellungen neben dem [FavoriteEgg]: Siedepunkt, Höhe, gelernte Korrekturen und Merker rund um den Timer. */
object EggPrefs {
    /** Wählbare Dauern für den Abschreck-Timer in Sekunden, angeboten beim Alarm. */
    val QUENCH_OPTIONS_SECONDS = listOf(30, 60, 120)

    /** Zuletzt gewählte Abschreck-Dauer; die Alarm-Benachrichtigung bietet sie direkt an. */
    fun quenchSeconds(context: Context): Int =
        prefs(context).getInt("quenchSeconds", 60).takeIf { it in QUENCH_OPTIONS_SECONDS } ?: 60

    fun setQuenchSeconds(context: Context, value: Int) {
        prefs(context).edit().putInt("quenchSeconds", value).apply()
    }

    const val CORRECTION_STEP_SECONDS = 15
    private const val CORRECTION_LIMIT_SECONDS = 180

    internal fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private inline fun <reified T : Enum<T>> SharedPreferences.enum(key: String, default: T): T =
        getString(key, null)?.let { name -> enumValues<T>().firstOrNull { it.name == name } } ?: default

    /** Zuletzt in der App gemessener Siedepunkt; Kachel und Widget haben keinen eigenen Sensorzugriff. */
    fun boilingPointC(context: Context): Double =
        prefs(context).getFloat("boilingPointC", EggCalculator.STANDARD_BOILING_POINT_C.toFloat()).toDouble()

    /** Wie [boilingPointC], aber null, solange noch nie gemessen wurde. */
    fun savedBoilingPointC(context: Context): Double? =
        prefs(context).takeIf { it.contains("boilingPointC") }?.let { boilingPointC(context) }

    /** Von Hand eingegebene Höhe in Metern für Geräte ohne Barometer; null = nicht eingegeben. */
    fun altitudeM(context: Context): Int? =
        prefs(context).getInt("altitudeM", -1).takeIf { it in EggCalculator.ALTITUDE_RANGE_M }

    fun setAltitudeM(context: Context, value: Int) {
        prefs(context).edit().putInt("altitudeM", value).apply()
    }

    /** Ob wir schon einmal um die Benachrichtigungs-Erlaubnis gebeten haben. */
    fun notificationsAsked(context: Context): Boolean = prefs(context).getBoolean("notificationsAsked", false)

    fun setNotificationsAsked(context: Context) {
        prefs(context).edit().putBoolean("notificationsAsked", true).apply()
    }

    fun setBoilingPointC(context: Context, value: Double) {
        prefs(context).edit().putFloat("boilingPointC", value.toFloat()).apply()
        EggWidgetProvider.updateAll(context)
    }

    /** Gelernte Abweichung in Sekunden für eine Garstufe (positiv = länger kochen). */
    fun correctionSeconds(context: Context, doneness: Doneness): Int =
        prefs(context).getInt("correction_${doneness.name}", 0)

    fun adjustCorrection(context: Context, doneness: Doneness, deltaSeconds: Int) {
        val value = (correctionSeconds(context, doneness) + deltaSeconds)
            .coerceIn(-CORRECTION_LIMIT_SECONDS, CORRECTION_LIMIT_SECONDS)
        setCorrection(context, doneness, value)
    }

    /** Gelernte Korrekturen aller Garstufen. */
    fun corrections(context: Context): Map<Doneness, Int> =
        Doneness.entries.associateWith { correctionSeconds(context, it) }

    fun resetCorrection(context: Context, doneness: Doneness) = setCorrection(context, doneness, 0)

    private fun setCorrection(context: Context, doneness: Doneness, value: Int) {
        prefs(context).edit().putInt("correction_${doneness.name}", value).apply()
        EggWidgetProvider.updateAll(context)
    }

    /**
     * Garstufe des zuletzt gestarteten Timers, für die Rückfrage nach dem Kochen.
     * Null, wenn mehrere Garstufen zusammen gekocht wurden.
     */
    fun lastRunDoneness(context: Context): Doneness? =
        prefs(context).getString("lastRunDoneness", null)
            ?.let { name -> Doneness.entries.firstOrNull { it.name == name } }

    fun setLastRunDoneness(context: Context, value: Doneness?) {
        prefs(context).edit().putString("lastRunDoneness", value?.name).apply()
    }

    /** Härteste Garstufe des zuletzt gestarteten Timers; bestimmt, wie das animierte Ei am Ende aussieht. */
    fun lastTarget(context: Context): Doneness = prefs(context).enum("lastTarget", Doneness.MEDIUM)

    fun setLastTarget(context: Context, value: Doneness) {
        prefs(context).edit().putString("lastTarget", value.name).apply()
    }

    /** Alle Garstufen des zuletzt gestarteten Laufs; kommen in die Bilanz, sobald er fertig ist. */
    fun setLastRunDonenesses(context: Context, value: List<Doneness>) {
        prefs(context).edit().putString("lastRunDonenesses", value.joinToString(",") { it.name }).apply()
    }

    private fun lastRunDonenesses(context: Context): List<Doneness> =
        prefs(context).getString("lastRunDonenesses", null).orEmpty().split(",")
            .mapNotNull { name -> Doneness.entries.firstOrNull { it.name == name } }

    /** Bilanz der fertig gekochten Läufe für die Info-Seite. */
    fun tally(context: Context): CookingTally {
        val prefs = prefs(context)
        return CookingTally(
            runs = prefs.getInt("tallyRuns", 0),
            byDoneness = Doneness.entries.associateWith { prefs.getInt("tally_${it.name}", 0) },
        )
    }

    /** Garstufe, nach der die App jetzt fragen soll; null, wenn nichts offen ist oder es noch zu früh ist. */
    fun dueFeedback(context: Context): Doneness? {
        val prefs = prefs(context)
        val doneness = prefs.getString("feedbackDoneness", null)
            ?.let { name -> Doneness.entries.firstOrNull { it.name == name } } ?: return null
        return PendingFeedback(doneness, prefs.getLong("feedbackCookedAt", 0))
            .takeIf { it.isDue(System.currentTimeMillis()) }?.doneness
    }

    /** Die Rückfrage ist beantwortet oder übersprungen. */
    fun clearFeedback(context: Context) {
        prefs(context).edit().remove("feedbackDoneness").remove("feedbackCookedAt").apply()
    }

    /** Zählt den zuletzt gestarteten Lauf in die Bilanz, genau einmal, und merkt die Rückfrage dazu vor. */
    fun countCooked(context: Context) {
        val updated = tally(context).plus(lastRunDonenesses(context))
        // Bei mehreren Garstufen wäre unklar, welche gemeint ist: dann null und keine Rückfrage.
        val feedback = lastRunDoneness(context)
        prefs(context).edit().apply {
            putInt("tallyRuns", updated.runs)
            updated.byDoneness.forEach { (doneness, count) -> putInt("tally_${doneness.name}", count) }
            remove("lastRunDonenesses")
            putString("feedbackDoneness", feedback?.name)
            putLong("feedbackCookedAt", System.currentTimeMillis())
        }.apply()
    }
}

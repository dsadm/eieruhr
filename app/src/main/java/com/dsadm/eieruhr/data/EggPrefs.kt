package com.dsadm.eieruhr.data

import android.content.Context
import android.content.SharedPreferences
import com.dsadm.eieruhr.domain.CookingPlan
import com.dsadm.eieruhr.domain.Doneness
import com.dsadm.eieruhr.domain.EggCalculator
import com.dsadm.eieruhr.domain.EggSize
import com.dsadm.eieruhr.domain.StartTemp
import com.dsadm.eieruhr.widget.EggWidgetProvider
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Gespeicherte Kombination, z. B. "David: wachsweich, L, Kühlschrank". */
data class Profile(
    val name: String,
    val donenesses: Set<Doneness>,
    val size: EggSize,
    val startTemp: StartTemp,
    /** Selbst gewogenes Gewicht; null, wenn die Gewichtsklasse [size] gilt. */
    val weighedGrams: Int? = null,
)

/** Gewicht, mit dem gerechnet wird: das gewogene, sonst das der Gewichtsklasse. */
fun eggGrams(size: EggSize, weighedGrams: Int?): Double = weighedGrams?.toDouble() ?: size.grams

/** Gemerkte Auswahl ("Lieblingsei"), Profile, letzter Siedepunkt und gelernte Korrekturen. */
object EggPrefs {
    /** Wählbare Dauern für den Abschreck-Timer in Sekunden, angeboten beim Alarm. */
    val QUENCH_OPTIONS_SECONDS = listOf(30, 60, 120)

    /** Zuletzt gewählte Abschreck-Dauer; die Alarm-Benachrichtigung bietet sie direkt an. */
    fun quenchSeconds(context: Context): Int =
        prefs(context).getInt("quenchSeconds", 60).takeIf { it in QUENCH_OPTIONS_SECONDS } ?: 60

    fun setQuenchSeconds(context: Context, value: Int) {
        prefs(context).edit().putInt("quenchSeconds", value).apply()
    }

    fun profiles(context: Context): List<Profile> {
        val json = prefs(context).getString("profiles", null) ?: return emptyList()
        return try {
            val array = JSONArray(json)
            (0 until array.length()).mapNotNull { index ->
                val item = array.getJSONObject(index)
                val names = item.getString("donenesses").split(',')
                Profile(
                    name = item.getString("name"),
                    donenesses = Doneness.entries.filter { it.name in names }.toSet()
                        .ifEmpty { return@mapNotNull null },
                    size = EggSize.entries.firstOrNull { it.name == item.getString("size") }
                        ?: return@mapNotNull null,
                    startTemp = StartTemp.entries.firstOrNull { it.name == item.getString("startTemp") }
                        ?: return@mapNotNull null,
                    weighedGrams = item.optInt("weighedGrams", 0)
                        .takeIf { it in EggCalculator.WEIGHED_GRAMS_RANGE },
                )
            }
        } catch (e: JSONException) {
            emptyList()
        }
    }

    /** Speichert ein Profil; ein vorhandenes mit gleichem Namen wird ersetzt. */
    fun saveProfile(context: Context, profile: Profile): List<Profile> {
        val existing = profiles(context)
        val updated = if (existing.any { it.name == profile.name }) {
            existing.map { if (it.name == profile.name) profile else it }
        } else {
            existing + profile
        }
        return storeProfiles(context, updated)
    }

    fun deleteProfile(context: Context, name: String): List<Profile> =
        storeProfiles(context, profiles(context).filterNot { it.name == name })

    private fun storeProfiles(context: Context, profiles: List<Profile>): List<Profile> {
        val array = JSONArray()
        profiles.forEach {
            array.put(
                JSONObject()
                    .put("name", it.name)
                    .put("donenesses", it.donenesses.joinToString(",") { d -> d.name })
                    .put("size", it.size.name)
                    .put("startTemp", it.startTemp.name)
                    .apply { it.weighedGrams?.let { grams -> put("weighedGrams", grams) } },
            )
        }
        prefs(context).edit().putString("profiles", array.toString()).apply()
        return profiles
    }

    const val CORRECTION_STEP_SECONDS = 15
    private const val CORRECTION_LIMIT_SECONDS = 180

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private inline fun <reified T : Enum<T>> SharedPreferences.enum(key: String, default: T): T =
        getString(key, null)?.let { name -> enumValues<T>().firstOrNull { it.name == name } } ?: default

    /** Gewählte Garstufen; mehrere bedeuten gestaffeltes Kochen. Nie leer. */
    fun donenesses(context: Context): Set<Doneness> {
        val p = prefs(context)
        val names = p.getString("donenesses", null)?.split(',')
            ?: return setOf(p.enum("doneness", Doneness.MEDIUM)) // Auswahl aus älteren Versionen
        return Doneness.entries.filter { it.name in names }.toSet().ifEmpty { setOf(Doneness.MEDIUM) }
    }

    fun setDonenesses(context: Context, value: Set<Doneness>) =
        putString(context, "donenesses", value.joinToString(",") { it.name })

    fun size(context: Context): EggSize = prefs(context).enum("size", EggSize.M)
    fun startTemp(context: Context): StartTemp = prefs(context).enum("startTemp", StartTemp.FRIDGE)

    fun setSize(context: Context, value: EggSize) = putString(context, "size", value.name)

    /** Selbst gewogenes Gewicht in Gramm; null, wenn die Gewichtsklasse gilt. */
    fun weighedGrams(context: Context): Int? = prefs(context).getInt("weighedGrams", 0)
        .takeIf { it in EggCalculator.WEIGHED_GRAMS_RANGE }

    /** Zuletzt eingegebenes Gewicht, auch wenn gerade eine Gewichtsklasse gewählt ist. */
    fun lastWeighedGrams(context: Context): Int? = prefs(context).getInt("lastWeighedGrams", 0)
        .takeIf { it in EggCalculator.WEIGHED_GRAMS_RANGE }

    fun setWeighedGrams(context: Context, value: Int?) {
        prefs(context).edit().apply {
            if (value == null) {
                remove("weighedGrams")
            } else {
                putInt("weighedGrams", value)
                putInt("lastWeighedGrams", value)
            }
        }.apply()
        EggWidgetProvider.updateAll(context)
    }
    fun setStartTemp(context: Context, value: StartTemp) = putString(context, "startTemp", value.name)

    private fun putString(context: Context, key: String, value: String) {
        prefs(context).edit().putString(key, value).apply()
        EggWidgetProvider.updateAll(context)
    }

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

    /** Ablauf für das Lieblingsei, optional mit abweichenden Garstufen. */
    fun plan(context: Context, donenesses: Set<Doneness> = donenesses(context)): CookingPlan {
        val grams = eggGrams(size(context), weighedGrams(context))
        val startTemp = startTemp(context)
        val water = boilingPointC(context)
        return EggCalculator.plan(
            donenesses.associateWith {
                EggCalculator.cookingTimeSeconds(it, grams, startTemp, water, correctionSeconds(context, it))
            },
        )
    }
}

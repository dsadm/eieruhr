package com.dsadm.eieruhr.data

import android.content.Context
import android.content.SharedPreferences
import com.dsadm.eieruhr.domain.CookingPlan
import com.dsadm.eieruhr.domain.Doneness
import com.dsadm.eieruhr.domain.EggCalculator
import com.dsadm.eieruhr.domain.EggChoice
import com.dsadm.eieruhr.domain.EggSize
import com.dsadm.eieruhr.domain.EggWeight
import com.dsadm.eieruhr.domain.StartTemp
import com.dsadm.eieruhr.widget.EggWidgetProvider
import kotlin.math.abs
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Gespeicherte Auswahl unter einem Namen, z. B. "David: wachsweich, L, Kühlschrank". */
data class Profile(val name: String, val choice: EggChoice)

/**
 * Das Lieblingsei: die zuletzt gewählte Auswahl, die Kachel, Widget und Shortcuts starten,
 * und die gespeicherten Profile.
 */
object FavoriteEgg {
    private const val KEY_DONENESSES = "donenesses"
    private const val KEY_LEGACY_DONENESS = "doneness"
    private const val KEY_SIZE = "size"
    private const val KEY_WEIGHED_GRAMS = "weighedGrams"
    private const val KEY_LAST_WEIGHED_GRAMS = "lastWeighedGrams"
    private const val KEY_START_TEMP = "startTemp"
    private const val KEY_PROFILES = "profiles"

    private val DEFAULT_DONENESS = Doneness.MEDIUM

    fun load(context: Context): EggChoice {
        val p = prefs(context)
        val donenesses = p.getString(KEY_DONENESSES, null)?.let(::decodeDonenesses)
            // Auswahl aus älteren Versionen, die nur eine Garstufe kannten
            ?: setOf(enumOrNull<Doneness>(p.getString(KEY_LEGACY_DONENESS, null)) ?: DEFAULT_DONENESS)
        val weight = validGrams(p.getInt(KEY_WEIGHED_GRAMS, 0))?.let { EggWeight.Weighed(it) }
            ?: EggWeight.SizeClass(enumOrNull<EggSize>(p.getString(KEY_SIZE, null)) ?: EggSize.M)
        val startTemp = enumOrNull<StartTemp>(p.getString(KEY_START_TEMP, null)) ?: StartTemp.FRIDGE
        return EggChoice(donenesses, weight, startTemp)
    }

    /** Merkt [choice] als Lieblingsei. Bei gewogenem Gewicht bleibt die gespeicherte Gewichtsklasse stehen. */
    fun save(context: Context, choice: EggChoice) {
        prefs(context).edit().apply {
            putString(KEY_DONENESSES, choice.donenesses.joinToString(",") { it.name })
            putString(KEY_START_TEMP, choice.startTemp.name)
            when (val weight = choice.weight) {
                is EggWeight.SizeClass -> {
                    putString(KEY_SIZE, weight.size.name)
                    remove(KEY_WEIGHED_GRAMS)
                }
                is EggWeight.Weighed -> {
                    putInt(KEY_WEIGHED_GRAMS, weight.value)
                    putInt(KEY_LAST_WEIGHED_GRAMS, weight.value)
                }
            }
        }.apply()
        EggWidgetProvider.updateAll(context)
    }

    /** Zuletzt eingegebenes Gewicht in Gramm, auch wenn gerade eine Gewichtsklasse gewählt ist. */
    fun lastWeighedGrams(context: Context): Int? = validGrams(prefs(context).getInt(KEY_LAST_WEIGHED_GRAMS, 0))

    /** Ablauf für [choice], mit den gelernten Korrekturen und dem zuletzt gemessenen Siedepunkt. */
    fun plan(
        context: Context,
        choice: EggChoice = load(context),
        boilingPointC: Double = EggPrefs.boilingPointC(context),
    ): CookingPlan = EggCalculator.plan(choice, boilingPointC, EggPrefs.corrections(context))

    fun profiles(context: Context): List<Profile> = decodeProfiles(prefs(context).getString(KEY_PROFILES, null))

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
        prefs(context).edit().putString(KEY_PROFILES, encodeProfiles(profiles)).apply()
        return profiles
    }

    internal fun encodeProfiles(profiles: List<Profile>): String {
        val array = JSONArray()
        profiles.forEach { profile ->
            val choice = profile.choice
            val item = JSONObject()
                .put("name", profile.name)
                .put("donenesses", choice.donenesses.joinToString(",") { it.name })
                .put("startTemp", choice.startTemp.name)
            when (val weight = choice.weight) {
                is EggWeight.SizeClass -> item.put("size", weight.size.name)
                is EggWeight.Weighed -> item
                    // Die nächstliegende Gewichtsklasse, damit ältere Versionen das Profil noch lesen können.
                    .put("size", EggSize.entries.minBy { abs(it.grams - weight.grams) }.name)
                    .put("weighedGrams", weight.value)
            }
            array.put(item)
        }
        return array.toString()
    }

    /** Liest Profile aus [json]; unlesbare Einträge fallen weg. */
    internal fun decodeProfiles(json: String?): List<Profile> {
        if (json == null) return emptyList()
        return try {
            val array = JSONArray(json)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val donenesses = decodeDonenesses(item.optString("donenesses")) ?: return@mapNotNull null
                val size = enumOrNull<EggSize>(item.optString("size")) ?: return@mapNotNull null
                val startTemp = enumOrNull<StartTemp>(item.optString("startTemp")) ?: return@mapNotNull null
                val name = item.optString("name").ifEmpty { return@mapNotNull null }
                val weight = validGrams(item.optInt("weighedGrams", 0))?.let { EggWeight.Weighed(it) }
                    ?: EggWeight.SizeClass(size)
                Profile(name, EggChoice(donenesses, weight, startTemp))
            }
        } catch (e: JSONException) {
            emptyList()
        }
    }

    /** Null, wenn keine bekannte Garstufe darin steht. */
    private fun decodeDonenesses(value: String): Set<Doneness>? {
        val names = value.split(',')
        return Doneness.entries.filter { it.name in names }.toSet().ifEmpty { null }
    }

    private fun validGrams(value: Int): Int? = value.takeIf { it in EggCalculator.WEIGHED_GRAMS_RANGE }

    private inline fun <reified T : Enum<T>> enumOrNull(name: String?): T? =
        enumValues<T>().firstOrNull { it.name == name }

    private fun prefs(context: Context): SharedPreferences = EggPrefs.prefs(context)
}

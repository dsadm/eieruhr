package com.dsadm.eieruhr.data

import com.dsadm.eieruhr.domain.Doneness
import com.dsadm.eieruhr.domain.EggChoice
import com.dsadm.eieruhr.domain.EggSize
import com.dsadm.eieruhr.domain.EggWeight
import com.dsadm.eieruhr.domain.StartTemp
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Test

class FavoriteEggProfilesTest {

    private val bySize = Profile(
        "Frühstück",
        EggChoice(setOf(Doneness.MEDIUM), EggWeight.SizeClass(EggSize.L), StartTemp.FRIDGE),
    )
    private val weighed = Profile(
        "Wachtel",
        EggChoice(setOf(Doneness.SOFT, Doneness.HARD), EggWeight.Weighed(12), StartTemp.ROOM),
    )

    @Test
    fun roundTripKeepsProfiles() {
        val profiles = listOf(bySize, weighed)
        assertEquals(profiles, FavoriteEgg.decodeProfiles(FavoriteEgg.encodeProfiles(profiles)))
    }

    @Test
    fun weighedProfileAlsoStoresNearestSizeForOlderVersions() {
        val heavy = weighed.copy(choice = weighed.choice.copy(weight = EggWeight.Weighed(70)))
        val item = JSONArray(FavoriteEgg.encodeProfiles(listOf(heavy))).getJSONObject(0)
        assertEquals("L", item.getString("size"))
        assertEquals(70, item.getInt("weighedGrams"))
    }

    @Test
    fun readsProfileFromVersion01WithoutWeight() {
        val json = """[{"name":"Alt","donenesses":"SOFT","size":"S","startTemp":"ROOM"}]"""
        assertEquals(
            listOf(Profile("Alt", EggChoice(setOf(Doneness.SOFT), EggWeight.SizeClass(EggSize.S), StartTemp.ROOM))),
            FavoriteEgg.decodeProfiles(json),
        )
    }

    @Test
    fun readsProfileFromVersion02WithWeight() {
        val json = """[{"name":"Gewogen","donenesses":"MEDIUM,HARD","size":"M","startTemp":"FRIDGE","weighedGrams":63}]"""
        assertEquals(
            EggChoice(setOf(Doneness.MEDIUM, Doneness.HARD), EggWeight.Weighed(63), StartTemp.FRIDGE),
            FavoriteEgg.decodeProfiles(json).single().choice,
        )
    }

    @Test
    fun weightOutsideRangeFallsBackToSize() {
        val json = """[{"name":"X","donenesses":"HARD","size":"XL","startTemp":"FRIDGE","weighedGrams":500}]"""
        assertEquals(EggWeight.SizeClass(EggSize.XL), FavoriteEgg.decodeProfiles(json).single().choice.weight)
    }

    @Test
    fun skipsBrokenEntriesAndKeepsTheRest() {
        val json = """[
            {"name":"Ohne Garstufe","donenesses":"","size":"M","startTemp":"FRIDGE"},
            {"name":"Unbekannte Größe","donenesses":"SOFT","size":"XXL","startTemp":"FRIDGE"},
            {"donenesses":"SOFT","size":"M","startTemp":"FRIDGE"},
            "kein Objekt",
            {"name":"Gut","donenesses":"SOFT","size":"M","startTemp":"FRIDGE"}
        ]"""
        assertEquals(listOf("Gut"), FavoriteEgg.decodeProfiles(json).map { it.name })
    }

    @Test
    fun unreadableJsonGivesNoProfiles() {
        assertEquals(emptyList<Profile>(), FavoriteEgg.decodeProfiles("{kaputt"))
        assertEquals(emptyList<Profile>(), FavoriteEgg.decodeProfiles(null))
    }
}

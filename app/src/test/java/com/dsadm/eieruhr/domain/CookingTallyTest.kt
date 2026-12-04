package com.dsadm.eieruhr.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CookingTallyTest {
    @Test
    fun emptyTallyHasNoFavorite() {
        assertEquals(0, CookingTally().runs)
        assertNull(CookingTally().favorite)
    }

    @Test
    fun aFinishedRunCountsOnceAndEachDonenessOnce() {
        val tally = CookingTally().plus(listOf(Doneness.HARD, Doneness.MEDIUM, Doneness.MEDIUM))
        assertEquals(1, tally.runs)
        assertEquals(1, tally.count(Doneness.HARD))
        assertEquals(1, tally.count(Doneness.MEDIUM))
        assertEquals(0, tally.count(Doneness.SOFT))
    }

    @Test
    fun aRunWithoutDonenessesChangesNothing() {
        val tally = CookingTally(runs = 2, byDoneness = mapOf(Doneness.SOFT to 2))
        assertEquals(tally, tally.plus(emptyList()))
    }

    @Test
    fun favoriteIsTheMostCookedDoneness() {
        val tally = CookingTally()
            .plus(listOf(Doneness.MEDIUM))
            .plus(listOf(Doneness.MEDIUM, Doneness.HARD))
            .plus(listOf(Doneness.SOFT))
        assertEquals(3, tally.runs)
        assertEquals(Doneness.MEDIUM, tally.favorite)
    }

    @Test
    fun aTieAtTheTopHasNoFavorite() {
        val tally = CookingTally().plus(listOf(Doneness.SOFT)).plus(listOf(Doneness.HARD))
        assertNull(tally.favorite)
    }
}

package com.dsadm.eieruhr.domain

import com.dsadm.eieruhr.domain.BoilingPoint.Source
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EggCalculatorTest {

    // ── Welcher Siedepunkt gilt ──

    @Test
    fun measuredValueWins() {
        assertEquals(
            BoilingPoint(97.3, Source.Measured),
            EggCalculator.boilingPoint(measuredC = 97.3, hasBarometer = true, altitudeM = 1500),
        )
    }

    @Test
    fun barometerWithoutReadingWaitsWithStandardAndIgnoresAltitude() {
        val point = EggCalculator.boilingPoint(measuredC = null, hasBarometer = true, altitudeM = 1500)
        assertEquals(BoilingPoint(100.0, Source.AwaitingBarometer), point)
        assertFalse(point.shouldStore)
        assertFalse(point.altitudeEditable)
    }

    @Test
    fun withoutBarometerAltitudeCounts() {
        val point = EggCalculator.boilingPoint(measuredC = null, hasBarometer = false, altitudeM = 1000)
        assertEquals(BoilingPoint(96.7, Source.Altitude(1000)), point)
        assertTrue(point.shouldStore)
        assertTrue(point.altitudeEditable)
    }

    @Test
    fun withoutBarometerOrAltitudeStandardIsStoredAndEditable() {
        val point = EggCalculator.boilingPoint(measuredC = null, hasBarometer = false, altitudeM = null)
        assertEquals(BoilingPoint(100.0, Source.Standard), point)
        assertTrue(point.shouldStore)
        assertTrue(point.altitudeEditable)
    }

    @Test
    fun measuredIsStoredButNotEditable() {
        val point = EggCalculator.boilingPoint(measuredC = 98.0, hasBarometer = true, altitudeM = null)
        assertTrue(point.shouldStore)
        assertFalse(point.altitudeEditable)
    }

    @Test
    fun boilingPointIsRoundedToTenth() {
        assertEquals(97.3, EggCalculator.boilingPoint(97.26, hasBarometer = true, altitudeM = null).celsius, 0.0)
        val fromSensor = EggCalculator.boilingPointFromPressure(900.0)!!
        assertEquals(Math.round(fromSensor * 10) / 10.0, fromSensor, 0.0)
    }

    @Test
    fun pressureOutliersAreIgnored() {
        assertNull(EggCalculator.boilingPointFromPressure(299.9))
        assertNull(EggCalculator.boilingPointFromPressure(1100.1))
        assertEquals(100.0, EggCalculator.boilingPointFromPressure(1013.25)!!, 0.0)
        assertTrue(EggCalculator.boilingPointFromPressure(300.0) != null)
        assertTrue(EggCalculator.boilingPointFromPressure(1100.0) != null)
    }

    @Test
    fun boilingPointAtSeaLevelIs100() {
        assertEquals(100.0, EggCalculator.boilingPointC(1013.25), 0.05)
    }

    @Test
    fun boilingPointDropsWithLowerPressure() {
        // ca. 1500 m über Meer
        val high = EggCalculator.boilingPointC(845.0)
        assertTrue("war $high", high in 94.0..96.0)
    }

    @Test
    fun boilingPointAtSeaLevelAltitudeIs100() {
        assertEquals(100.0, EggCalculator.boilingPointAtAltitudeC(0), 0.05)
    }

    @Test
    fun boilingPointDropsAboutOneDegreePer300Metres() {
        assertEquals(96.7, EggCalculator.boilingPointAtAltitudeC(1000), 0.1)
        assertEquals(93.4, EggCalculator.boilingPointAtAltitudeC(2000), 0.2)
    }

    @Test
    fun altitudeAgreesWithMeasuredPressure() {
        // 1500 m entsprechen in der Standardatmosphäre etwa 845 hPa.
        assertEquals(
            EggCalculator.boilingPointC(845.0),
            EggCalculator.boilingPointAtAltitudeC(1500),
            0.1,
        )
    }

    @Test
    fun typicalTimesArePlausible() {
        val soft = EggCalculator.cookingTimeSeconds(Doneness.SOFT, EggSize.M.grams, StartTemp.FRIDGE)
        val medium = EggCalculator.cookingTimeSeconds(Doneness.MEDIUM, EggSize.M.grams, StartTemp.FRIDGE)
        val hard = EggCalculator.cookingTimeSeconds(Doneness.HARD, EggSize.M.grams, StartTemp.FRIDGE)
        assertTrue("weich: $soft", soft in 240..330)
        assertTrue("wachsweich: $medium", medium in 330..450)
        assertTrue("hart: $hard", hard in 540..720)
    }

    @Test
    fun biggerEggsTakeLonger() {
        val times = EggSize.entries.map {
            EggCalculator.cookingTimeSeconds(Doneness.MEDIUM, it.grams, StartTemp.FRIDGE)
        }
        assertEquals(times.sorted(), times)
        assertEquals(times.size, times.distinct().size)
    }

    @Test
    fun warmerEggsAreFaster() {
        val fridge = EggCalculator.cookingTimeSeconds(Doneness.MEDIUM, EggSize.L.grams, StartTemp.FRIDGE)
        val room = EggCalculator.cookingTimeSeconds(Doneness.MEDIUM, EggSize.L.grams, StartTemp.ROOM)
        assertTrue(room < fridge)
    }

    @Test
    fun lowerBoilingPointTakesLonger() {
        val seaLevel = EggCalculator.cookingTimeSeconds(Doneness.HARD, EggSize.L.grams, StartTemp.FRIDGE, 100.0)
        val mountain = EggCalculator.cookingTimeSeconds(Doneness.HARD, EggSize.L.grams, StartTemp.FRIDGE, 95.0)
        assertTrue(mountain > seaLevel)
    }

    @Test
    fun resultIsRoundedToFiveSeconds() {
        for (d in Doneness.entries) for (s in EggSize.entries) for (t in StartTemp.entries) {
            assertEquals(0, EggCalculator.cookingTimeSeconds(d, s.grams, t, 98.7) % 5)
        }
    }

    @Test
    fun correctionIsAddedAndNeverDropsBelowMinimum() {
        val base = EggCalculator.cookingTimeSeconds(Doneness.SOFT, EggSize.M.grams, StartTemp.FRIDGE)
        assertEquals(base + 30, EggCalculator.cookingTimeSeconds(Doneness.SOFT, EggSize.M.grams, StartTemp.FRIDGE, correctionSeconds = 30))
        assertEquals(base - 15, EggCalculator.cookingTimeSeconds(Doneness.SOFT, EggSize.M.grams, StartTemp.FRIDGE, correctionSeconds = -15))
        assertEquals(30, EggCalculator.cookingTimeSeconds(Doneness.SOFT, EggSize.M.grams, StartTemp.FRIDGE, correctionSeconds = -10_000))
    }

    @Test
    fun planStaggersSoAllFinishTogether() {
        val plan = EggCalculator.plan(
            mapOf(Doneness.SOFT to 300, Doneness.HARD to 660, Doneness.MEDIUM to 400),
        )
        assertEquals(660, plan.totalSeconds)
        assertEquals(
            listOf(
                CookingStep(Doneness.HARD, 0),
                CookingStep(Doneness.MEDIUM, 260),
                CookingStep(Doneness.SOFT, 360),
            ),
            plan.steps,
        )
    }

    @Test
    fun planWithSingleDonenessHasOneImmediateStep() {
        val plan = EggCalculator.plan(mapOf(Doneness.MEDIUM to 400))
        assertEquals(CookingPlan(400, listOf(CookingStep(Doneness.MEDIUM, 0))), plan)
    }

    @Test
    fun planPutsEqualTimesIntoTheWaterTogether() {
        val plan = EggCalculator.plan(mapOf(Doneness.SOFT to 400, Doneness.MEDIUM to 400))
        assertEquals(listOf(0, 0), plan.steps.map { it.delaySeconds })
    }

    @Test
    fun staysFiniteWhenWaterBarelyReachesTarget() {
        val seconds = EggCalculator.cookingTimeSeconds(Doneness.HARD, EggSize.L.grams, StartTemp.FRIDGE, 80.0)
        assertTrue(seconds in 1..7200)
    }

    @Test
    fun planForChoiceUsesWeightTemperatureAndBoilingPoint() {
        val choice = EggChoice(setOf(Doneness.MEDIUM), EggWeight.SizeClass(EggSize.L), StartTemp.ROOM)
        val plan = EggCalculator.plan(choice, boilingPointC = 97.5)
        assertEquals(
            EggCalculator.cookingTimeSeconds(Doneness.MEDIUM, EggSize.L.grams, StartTemp.ROOM, 97.5),
            plan.totalSeconds,
        )
        assertEquals(listOf(CookingStep(Doneness.MEDIUM, 0)), plan.steps)
    }

    @Test
    fun weighedChoiceMatchesSizeClassOfSameWeight() {
        for (size in EggSize.entries) {
            val bySize = EggChoice(setOf(Doneness.SOFT), EggWeight.SizeClass(size), StartTemp.FRIDGE)
            val byWeight = bySize.copy(weight = EggWeight.Weighed(size.grams.toInt()))
            assertEquals(EggCalculator.plan(bySize), EggCalculator.plan(byWeight))
        }
    }

    @Test
    fun planForChoiceAddsCorrectionPerDoneness() {
        val choice = EggChoice(setOf(Doneness.SOFT, Doneness.HARD), EggWeight.Weighed(62), StartTemp.FRIDGE)
        val base = EggCalculator.plan(choice)
        val corrected = EggCalculator.plan(choice, corrections = mapOf(Doneness.SOFT to 30))
        val hard = base.totalSeconds
        val soft = hard - base.steps.single { it.doneness == Doneness.SOFT }.delaySeconds
        // Hart bestimmt die Gesamtzeit; das weiche Ei kommt 30 s früher ins Wasser.
        assertEquals(hard, corrected.totalSeconds)
        assertEquals(hard - (soft + 30), corrected.steps.single { it.doneness == Doneness.SOFT }.delaySeconds)
    }

    @Test
    fun planForChoiceStaggersSeveralDonenesses() {
        val choice = EggChoice(Doneness.entries.toSet(), EggWeight.SizeClass(EggSize.M), StartTemp.FRIDGE)
        val plan = EggCalculator.plan(choice)
        assertEquals(listOf(Doneness.HARD, Doneness.MEDIUM, Doneness.SOFT), plan.steps.map { it.doneness })
        assertEquals(0, plan.steps.first().delaySeconds)
    }

    @Test
    fun heavierWeighedEggTakesLonger() {
        val light = EggCalculator.cookingTimeSeconds(Doneness.SOFT, 55.0, StartTemp.FRIDGE)
        val heavy = EggCalculator.cookingTimeSeconds(Doneness.SOFT, 65.0, StartTemp.FRIDGE)
        assertTrue(heavy > light)
    }

    @Test
    fun weighedRangeGivesPlausibleTimes() {
        val quail = EggCalculator.cookingTimeSeconds(
            Doneness.SOFT, EggCalculator.WEIGHED_GRAMS_RANGE.first.toDouble(), StartTemp.FRIDGE,
        )
        val huge = EggCalculator.cookingTimeSeconds(
            Doneness.HARD, EggCalculator.WEIGHED_GRAMS_RANGE.last.toDouble(), StartTemp.FRIDGE,
        )
        assertTrue("Wachtelei: $quail", quail in 60..180)
        assertTrue("sehr groß: $huge", huge in 720..1200)
    }
}

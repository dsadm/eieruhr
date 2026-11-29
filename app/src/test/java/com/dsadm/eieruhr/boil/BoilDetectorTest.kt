package com.dsadm.eieruhr.boil

import com.dsadm.eieruhr.boil.BoilDetector.Stage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BoilDetectorTest {

    private fun BoilDetector.feed(levelDb: Float, seconds: Int): List<Stage> =
        List(seconds) { addSecond(levelDb).stage }

    private fun BoilDetector.ramp(from: Float, to: Float, seconds: Int) {
        repeat(seconds) { addSecond(from + (to - from) * it / seconds) }
    }

    @Test
    fun detectsRiseFollowedBySustainedDrop() {
        val detector = BoilDetector()
        detector.feed(-60f, 5)
        detector.ramp(-60f, -45f, 60)
        assertEquals(Stage.HEATING, detector.feed(-45f, 20).last())
        val stages = detector.feed(-51f, 30)
        assertEquals(Stage.BOILING, stages.last())
        // Nicht sofort: erst nach Glättung und Haltezeit.
        assertTrue(stages.indexOf(Stage.BOILING) >= BoilDetector.HOLD_SECONDS)
    }

    @Test
    fun staysBoilingOnceDetected() {
        val detector = BoilDetector()
        detector.feed(-60f, 5)
        detector.feed(-45f, 30)
        detector.feed(-51f, 30)
        assertEquals(Stage.BOILING, detector.feed(-70f, 5).last())
    }

    @Test
    fun shortBurstDoesNotTrigger() {
        val detector = BoilDetector()
        detector.feed(-60f, 5)
        detector.feed(-60f, 30)
        detector.feed(-40f, 4)
        assertTrue(detector.feed(-60f, 60).none { it == Stage.BOILING })
    }

    @Test
    fun noiseThatEndsCompletelyDoesNotTrigger() {
        // Z. B. ein Gespräch: danach ist es wieder so leise wie vorher, kein Topf zu hören.
        val detector = BoilDetector()
        detector.feed(-60f, 5)
        detector.feed(-45f, 30)
        assertTrue(detector.feed(-60f, 60).none { it == Stage.BOILING })
    }

    @Test
    fun heatingWithoutDropDoesNotTrigger() {
        val detector = BoilDetector()
        detector.feed(-60f, 5)
        detector.ramp(-60f, -45f, 60)
        assertEquals(Stage.HEATING, detector.feed(-45f, 120).last())
    }

    @Test
    fun quietRoomStaysListening() {
        val detector = BoilDetector()
        assertEquals(Stage.CALIBRATING, detector.feed(-60f, 4).last())
        assertEquals(Stage.LISTENING, detector.feed(-59f, 60).last())
    }
}

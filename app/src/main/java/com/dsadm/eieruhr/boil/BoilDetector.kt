package com.dsadm.eieruhr.boil

import kotlin.math.max

/**
 * Erkennt sprudelndes Kochen am Lautstärkeverlauf: Wasser rauscht beim Aufheizen
 * immer lauter und wird wieder leiser, sobald es richtig kocht.
 *
 * Bekommt einen Pegel pro Sekunde (in dB). Die Schwellen sind Schätzwerte und
 * nicht an echten Töpfen kalibriert – die Erkennung ist experimentell.
 */
class BoilDetector {
    enum class Stage { CALIBRATING, LISTENING, HEATING, BOILING }

    /** [aboveBaselineDb]: Pegel über der Ruhe-Umgebung; [belowPeakDb]: Abfall seit dem lautesten Moment. */
    data class Reading(val stage: Stage, val aboveBaselineDb: Float = 0f, val belowPeakDb: Float = 0f)

    private val calibration = ArrayList<Float>()
    private val window = ArrayDeque<Float>()
    private var baseline = Float.NaN
    private var peak = Float.NEGATIVE_INFINITY
    private var heldSeconds = 0

    var reading = Reading(Stage.CALIBRATING)
        private set

    fun addSecond(levelDb: Float): Reading {
        if (reading.stage == Stage.BOILING) return reading
        if (baseline.isNaN()) {
            calibration += levelDb
            if (calibration.size >= CALIBRATION_SECONDS) baseline = median(calibration)
            return reading
        }
        window.addLast(levelDb)
        if (window.size > WINDOW_SECONDS) window.removeFirst()
        if (window.size < WINDOW_SECONDS / 2) {
            return Reading(Stage.LISTENING).also { reading = it }
        }
        // Der Median über einige Sekunden ignoriert kurze Geräusche wie Geschirrklappern.
        val level = median(window)
        peak = max(peak, level)
        val above = level - baseline
        val below = peak - level
        val heated = peak - baseline >= RISE_DB
        // Leiser als der Höhepunkt, aber der Topf ist noch klar zu hören.
        val candidate = heated && below >= DROP_DB && above >= FLOOR_DB
        heldSeconds = if (candidate) heldSeconds + 1 else 0
        val stage = when {
            heldSeconds >= HOLD_SECONDS -> Stage.BOILING
            heated -> Stage.HEATING
            else -> Stage.LISTENING
        }
        return Reading(stage, above, below).also { reading = it }
    }

    private fun median(values: Collection<Float>): Float = values.sorted()[values.size / 2]

    companion object {
        const val CALIBRATION_SECONDS = 5
        const val WINDOW_SECONDS = 10
        const val HOLD_SECONDS = 8

        /** So viel lauter als die Umgebung muss das Aufheizen gewesen sein. */
        const val RISE_DB = 8f

        /** So viel leiser als der Höhepunkt gilt als "kocht". */
        const val DROP_DB = 4f

        /** Mindestens so viel über der Umgebung muss es beim Kochen noch sein. */
        const val FLOOR_DB = 4f
    }
}

package com.dsadm.eieruhr.domain

import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

/** Garstufe mit der Zieltemperatur an der Grenze zwischen Eiweiß und Dotter. */
enum class Doneness(val yolkTempC: Double) {
    SOFT(65.0),
    MEDIUM(72.0),
    HARD(85.0),
}

/** EU-Gewichtsklassen mit einem typischen Gewicht je Klasse. */
enum class EggSize(val grams: Double) {
    S(50.0),
    M(58.0),
    L(68.0),
    XL(78.0),
}

enum class StartTemp(val celsius: Double) {
    FRIDGE(6.0),
    ROOM(20.0),
}

/** Eine Garstufe, deren Eier [atSeconds] nach dem Start fertig sind und aus dem Wasser kommen. */
data class CookingStep(val doneness: Doneness, val atSeconds: Int)

/** Ablauf für eine oder mehrere Garstufen; [steps] ist nach Zeitpunkt sortiert und endet bei [totalSeconds]. */
data class CookingPlan(val totalSeconds: Int, val steps: List<CookingStep>)

object EggCalculator {
    const val STANDARD_BOILING_POINT_C = 100.0

    /** Erlaubtes selbst gewogenes Gewicht in Gramm, von Wachtelei bis sehr großes Hühnerei. */
    val WEIGHED_GRAMS_RANGE = 10..120

    /**
     * Alle Eier kommen zusammen ins Wasser und nacheinander heraus, die kürzeste Zeit zuerst.
     * So sind die Eier im Topf immer gleich weit, und es ist egal, welche man herausnimmt.
     */
    fun plan(timesSeconds: Map<Doneness, Int>): CookingPlan {
        require(timesSeconds.isNotEmpty()) { "Mindestens eine Garstufe nötig" }
        val steps = timesSeconds
            .map { (doneness, seconds) -> CookingStep(doneness, seconds) }
            .sortedWith(compareBy({ it.atSeconds }, { it.doneness.ordinal }))
        return CookingPlan(steps.last().atSeconds, steps)
    }

    /**
     * Ablauf für eine Auswahl beim gegebenen Siedepunkt. [corrections] sind die gelernten
     * Abweichungen je Garstufe in Sekunden; fehlt eine Garstufe, gilt 0.
     */
    fun plan(
        choice: EggChoice,
        boilingPointC: Double = STANDARD_BOILING_POINT_C,
        corrections: Map<Doneness, Int> = emptyMap(),
    ): CookingPlan = plan(
        choice.donenesses.associateWith {
            cookingTimeSeconds(it, choice.weight.grams, choice.startTemp, boilingPointC, corrections[it] ?: 0)
        },
    )

    /** Siedepunkt von Wasser beim gegebenen Luftdruck (Antoine-Gleichung). */
    fun boilingPointC(pressureHpa: Double): Double {
        val mmHg = pressureHpa * 0.750062
        return 1730.63 / (8.07131 - log10(mmHg)) - 233.426
    }

    /** Luftdruck, der auf der Erde vorkommen kann; alles außerhalb ist ein Ausreißer des Sensors. */
    val PLAUSIBLE_PRESSURE_HPA = 300.0..1100.0

    /** Siedepunkt aus einem Messwert des Barometers, auf 0,1 °C gerundet; null bei einem Ausreißer. */
    fun boilingPointFromPressure(pressureHpa: Double): Double? =
        pressureHpa.takeIf { it in PLAUSIBLE_PRESSURE_HPA }?.let { boilingPointC(it).roundedToTenth() }

    /**
     * Welcher Siedepunkt gilt: gemessen, sonst ohne Barometer aus der eingegebenen Höhe, sonst 100 °C.
     * [measuredC] ist der letzte Messwert des Barometers (auch ein gespeicherter), null, solange keiner da ist.
     * Eine eingegebene Höhe zählt nur ohne Barometer.
     */
    fun boilingPoint(measuredC: Double?, hasBarometer: Boolean, altitudeM: Int?): BoilingPoint = when {
        measuredC != null -> BoilingPoint(measuredC.roundedToTenth(), BoilingPoint.Source.Measured)
        hasBarometer -> BoilingPoint(STANDARD_BOILING_POINT_C, BoilingPoint.Source.AwaitingBarometer)
        altitudeM != null -> BoilingPoint(
            boilingPointAtAltitudeC(altitudeM).roundedToTenth(),
            BoilingPoint.Source.Altitude(altitudeM),
        )
        else -> BoilingPoint(STANDARD_BOILING_POINT_C, BoilingPoint.Source.Standard)
    }

    private fun Double.roundedToTenth(): Double = (this * 10).roundToInt() / 10.0

    /** Erlaubte Höhe in Metern über dem Meer für Geräte ohne Barometer. */
    val ALTITUDE_RANGE_M = 0..5000

    /**
     * Siedepunkt in der gegebenen Höhe, für Geräte ohne Barometer. Der Luftdruck kommt aus der
     * barometrischen Höhenformel der Standardatmosphäre; das Wetter bleibt dabei unberücksichtigt.
     */
    fun boilingPointAtAltitudeC(altitudeM: Int): Double {
        val pressureHpa = 1013.25 * (1 - 2.25577e-5 * altitudeM).pow(5.25588)
        return boilingPointC(pressureHpa)
    }

    /**
     * Kochzeit in Sekunden nach der Formel von Charles Williams,
     * für Eier, die in bereits kochendes Wasser gegeben werden.
     * Das Ergebnis ist auf 5 Sekunden gerundet; [correctionSeconds] ist die
     * persönliche, gelernte Abweichung und wird danach addiert.
     */
    fun cookingTimeSeconds(
        doneness: Doneness,
        grams: Double,
        startTemp: StartTemp,
        waterTempC: Double = STANDARD_BOILING_POINT_C,
        correctionSeconds: Int = 0,
    ): Int {
        // Liegt der Siedepunkt kaum über der Zieltemperatur, wächst die Zeit ins Unendliche.
        val water = waterTempC.coerceAtLeast(doneness.yolkTempC + 3.0)
        val ratio = 0.76 * (startTemp.celsius - water) / (doneness.yolkTempC - water)
        val minutes = 0.451 * grams.pow(2.0 / 3.0) * ln(ratio)
        return ((minutes * 60 / 5).roundToInt() * 5 + correctionSeconds).coerceAtLeast(30)
    }
}

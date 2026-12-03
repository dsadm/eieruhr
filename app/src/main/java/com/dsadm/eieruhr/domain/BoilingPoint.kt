package com.dsadm.eieruhr.domain

/** Siedepunkt am Standort und woher er stammt. */
data class BoilingPoint(val celsius: Double, val source: Source) {
    sealed interface Source {
        /** Vom Barometer, bis zum ersten neuen Messwert der zuletzt gemessene. */
        data object Measured : Source

        /** Das Gerät hat ein Barometer, das aber noch nie gemessen hat. */
        data object AwaitingBarometer : Source

        /** Kein Barometer: aus der eingegebenen Höhe geschätzt. */
        data class Altitude(val metres: Int) : Source

        /** Kein Barometer und keine Höhe eingegeben. */
        data object Standard : Source
    }

    /** Ohne Barometer lässt sich die Höhe eingeben. */
    val altitudeEditable: Boolean get() = source is Source.Altitude || source == Source.Standard

    /**
     * Ob Kachel, Widget und Shortcuts mit diesem Wert rechnen sollen; die haben keinen eigenen Sensorzugriff.
     * Nicht, solange das Barometer noch nichts gemessen hat: dann gilt besser der zuletzt gespeicherte Wert.
     */
    val shouldStore: Boolean get() = source != Source.AwaitingBarometer
}

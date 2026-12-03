package com.dsadm.eieruhr.domain

/** Gewicht, mit dem gerechnet wird: eine Gewichtsklasse oder ein selbst gewogenes Gewicht, nie beides. */
sealed interface EggWeight {
    val grams: Double

    data class SizeClass(val size: EggSize) : EggWeight {
        override val grams: Double get() = size.grams
    }

    /** [value] in Gramm, innerhalb von [EggCalculator.WEIGHED_GRAMS_RANGE]. */
    data class Weighed(val value: Int) : EggWeight {
        override val grams: Double get() = value.toDouble()
    }
}

/** Alles, was der Nutzer über die Eier festlegt. [donenesses] ist nie leer; mehrere bedeuten gestaffeltes Kochen. */
data class EggChoice(
    val donenesses: Set<Doneness>,
    val weight: EggWeight,
    val startTemp: StartTemp,
)

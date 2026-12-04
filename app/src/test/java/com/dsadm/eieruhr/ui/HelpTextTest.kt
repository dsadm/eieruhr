package com.dsadm.eieruhr.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class HelpTextTest {
    @Test
    fun blankLinesSeparateParagraphs() {
        val parsed = parseHelp("First.\n\nSecond.\nThird.")
        assertEquals(
            listOf(
                listOf(HelpLine.Plain("First.")),
                listOf(HelpLine.Plain("Second."), HelpLine.Plain("Third.")),
            ),
            parsed,
        )
    }

    @Test
    fun numberedLinesAreSteps() {
        assertEquals(
            listOf(listOf(HelpLine.Step(1, "Boil water."), HelpLine.Step(2, "Press “Start”."))),
            parseHelp("1. Boil water.\n2. Press “Start”."),
        )
    }

    @Test
    fun aShortLabelBeforeAColonIsATerm() {
        assertEquals(
            listOf(listOf(HelpLine.Term("App-Symbol", "Lange darauf drücken."), HelpLine.Term("App icon", "long-press it."))),
            parseHelp("App-Symbol: Lange darauf drücken.\nApp icon: long-press it."),
        )
    }

    @Test
    fun aColonInsideASentenceStaysPlain() {
        val sentence = "Den Siedepunkt misst sie über das Barometer: In der Höhe kocht Wasser kühler."
        assertEquals(listOf(listOf(HelpLine.Plain(sentence))), parseHelp(sentence))
    }
}

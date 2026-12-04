package com.dsadm.eieruhr.ui

/**
 * Gliederung eines Anleitungstexts aus help.xml: Absätze trennt eine Leerzeile, Zeilen ein
 * Zeilenumbruch. „1. …“ ist ein Schritt, „Begriff: …“ mit kurzem Begriff eine Erklärung.
 */
sealed interface HelpLine {
    data class Step(val number: Int, val text: String) : HelpLine
    data class Term(val term: String, val text: String) : HelpLine
    data class Plain(val text: String) : HelpLine
}

private val StepPattern = Regex("""^(\d+)\.\s+(.+)$""")
private val TermPattern = Regex("""^([^:]{1,24}):\s+(.+)$""")

/** Ein Begriff hat höchstens zwei Wörter, sonst ist der Doppelpunkt Teil eines Satzes. */
private const val MAX_TERM_WORDS = 2

fun parseHelp(text: String): List<List<HelpLine>> =
    text.split("\n\n")
        .map { paragraph -> paragraph.lines().filter { it.isNotBlank() }.map(::parseLine) }
        .filter { it.isNotEmpty() }

private fun parseLine(line: String): HelpLine {
    val trimmed = line.trim()
    StepPattern.matchEntire(trimmed)?.let { m ->
        return HelpLine.Step(m.groupValues[1].toInt(), m.groupValues[2])
    }
    TermPattern.matchEntire(trimmed)?.let { m ->
        val term = m.groupValues[1]
        if (term.trim().split(' ').size <= MAX_TERM_WORDS) {
            return HelpLine.Term(term, m.groupValues[2])
        }
    }
    return HelpLine.Plain(trimmed)
}

package com.dsadm.eieruhr.domain

/** Eine offene Rückfrage zum zuletzt fertig gekochten Ei. [cookedAtMillis] ist die Uhrzeit des Alarms. */
data class PendingFeedback(val doneness: Doneness, val cookedAtMillis: Long) {
    /**
     * Ob die App jetzt fragen darf: erst, wenn das Ei wohl schon gegessen ist. Eine Uhr, die seitdem
     * zurückgestellt wurde, hält die Frage nicht auf.
     */
    fun isDue(nowMillis: Long): Boolean = nowMillis - cookedAtMillis !in 0 until MIN_AGE_MILLIS

    companion object {
        const val MIN_AGE_MILLIS = 5 * 60_000L
    }
}

package com.dsadm.eieruhr.domain

/**
 * Bilanz der fertig gekochten Läufe für die Info-Seite: wie oft die Eieruhr bis zum Ende lief
 * und wie oft dabei jede Garstufe dabei war. Abgebrochene Läufe zählen nicht.
 */
data class CookingTally(val runs: Int = 0, val byDoneness: Map<Doneness, Int> = emptyMap()) {
    fun count(doneness: Doneness): Int = byDoneness[doneness] ?: 0

    /** Ein fertiger Lauf mit diesen Garstufen; jede zählt einmal, auch wenn sie doppelt genannt ist. */
    fun plus(donenesses: Collection<Doneness>): CookingTally {
        if (donenesses.isEmpty()) return this
        val counted = byDoneness + donenesses.distinct().associateWith { count(it) + 1 }
        return CookingTally(runs + 1, counted)
    }

    /** Die am häufigsten gekochte Garstufe; null ohne Läufe oder bei Gleichstand an der Spitze. */
    val favorite: Doneness?
        get() {
            val top = byDoneness.values.maxOrNull()?.takeIf { it > 0 } ?: return null
            return byDoneness.filterValues { it == top }.keys.singleOrNull()
        }
}

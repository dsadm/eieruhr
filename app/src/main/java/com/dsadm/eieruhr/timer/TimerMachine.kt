package com.dsadm.eieruhr.timer

import com.dsadm.eieruhr.domain.CookingPlan
import com.dsadm.eieruhr.domain.Doneness

/** Eier, die vor dem Ende aus dem Wasser kommen; die Zeit bezieht sich auf die Uhr seit dem Gerätestart. */
data class Removal(val atElapsedMillis: Long, val doneness: Doneness)

sealed interface TimerState {
    data object Idle : TimerState

    /**
     * [endElapsedMillis] bezieht sich auf die Uhr seit dem Gerätestart.
     * [removals] sind die Eier, die noch vor dem Ende herauskommen (nach Zeit sortiert),
     * [prompt] die, die jetzt herausmüssen und noch nicht bestätigt sind.
     */
    data class Running(
        val endElapsedMillis: Long,
        val totalMillis: Long,
        val removals: List<Removal> = emptyList(),
        val prompt: List<Doneness> = emptyList(),
    ) : TimerState

    data object Ringing : TimerState
}

/** Was von außen mit dem Timer passiert. */
sealed interface TimerEvent {
    /** Startet nur aus [TimerState.Idle]; ein laufender oder klingelnder Timer bleibt unberührt. */
    data class Start(val plan: CookingPlan) : TimerEvent

    /** Der eingeplante Alarm ist gekommen: nächste Eier heraus oder Ende. */
    data object AlarmFired : TimerEvent

    /** Der Nutzer hat die fälligen Eier herausgenommen. */
    data object ConfirmRemoved : TimerEvent

    data object StopRinging : TimerEvent

    data object Cancel : TimerEvent
}

/** Was nach einem Übergang an Alarmen, Benachrichtigungen und Merkern passieren muss. */
sealed interface TimerEffect {
    /** Den einen Weckalarm (nächste Eier heraus oder Ende) auf diese Zeit setzen. */
    data class ScheduleAlarm(val atElapsedMillis: Long) : TimerEffect
    data object CancelScheduledAlarm : TimerEffect
    data class ShowCountdown(val state: TimerState.Running) : TimerEffect
    data object HideCountdown : TimerEffect
    data class ShowRemovePrompt(val donenesses: List<Doneness>) : TimerEffect
    data object HideRemovePrompt : TimerEffect

    /** Der Daueralarm „Fertig!“. */
    data object Ring : TimerEffect
    data object StopRing : TimerEffect

    /**
     * Den gestarteten Lauf merken: [target] ist die härteste Garstufe und bestimmt, wie das animierte Ei
     * am Ende aussieht; [single] ist die Garstufe für die Rückfrage nach dem Kochen, null bei mehreren;
     * [donenesses] sind alle Garstufen des Laufs, für die Bilanz, sobald er fertig ist.
     */
    data class RememberRun(val target: Doneness, val single: Doneness?, val donenesses: List<Doneness>) : TimerEffect

    /** Der gemerkte Lauf ist bis zum Ende gekocht: in die Bilanz zählen. */
    data object CountCooked : TimerEffect
}

data class Transition(val state: TimerState, val effects: List<TimerEffect> = emptyList())

/** So steht ein Timer in den Einstellungen; null-Felder fehlen dort. */
data class StoredTimer(
    val status: String? = null,
    val endElapsedMillis: Long? = null,
    val totalMillis: Long? = null,
    val removals: String? = null,
    val prompt: String? = null,
    /** Wie oft das Gerät bis zum Start gebootet hatte; null, wenn unbekannt. */
    val bootCount: Int? = null,
)

/**
 * Die Regeln des Timers ohne Android: Herausnehmen bei mehreren Garstufen, Klingeln
 * und das Wiederherstellen nach einem beendeten App-Prozess. Zeiten in Millisekunden seit dem Gerätestart.
 */
object TimerMachine {
    /** So lange nach dem Ende gilt ein gespeicherter Timer noch als laufend; der Alarm kommt gleich. */
    const val GRACE_MILLIS = 60_000L

    /** Ereignisse, die so knapp beieinander liegen, gelten als gleichzeitig. */
    const val TOLERANCE_MILLIS = 1_000L

    private const val STATUS_RUNNING = "running"
    private const val STATUS_RINGING = "ringing"

    fun next(state: TimerState, event: TimerEvent, nowMillis: Long): Transition = when (event) {
        is TimerEvent.Start -> if (state == TimerState.Idle) start(event.plan, nowMillis) else Transition(state)
        TimerEvent.AlarmFired -> alarmFired(state, nowMillis)
        TimerEvent.ConfirmRemoved -> Transition(
            if (state is TimerState.Running && state.prompt.isNotEmpty()) state.copy(prompt = emptyList()) else state,
            listOf(TimerEffect.HideRemovePrompt),
        )
        TimerEvent.StopRinging -> stopRinging(state)
        TimerEvent.Cancel -> Transition(
            TimerState.Idle,
            listOf(TimerEffect.CancelScheduledAlarm, TimerEffect.HideCountdown, TimerEffect.HideRemovePrompt),
        )
    }

    private fun start(plan: CookingPlan, now: Long): Transition {
        val total = plan.totalSeconds * 1000L
        val removals = plan.steps
            .filter { it.atSeconds < plan.totalSeconds }
            .map { Removal(now + it.atSeconds * 1000L, it.doneness) }
        val effects = buildList {
            add(TimerEffect.StopRing)
            add(TimerEffect.HideRemovePrompt)
            // Die Schritte enden mit der am längsten kochenden Garstufe.
            plan.steps.lastOrNull()?.let {
                add(
                    TimerEffect.RememberRun(
                        it.doneness,
                        plan.steps.singleOrNull()?.doneness,
                        plan.steps.map { step -> step.doneness },
                    ),
                )
            }
        }
        return running(TimerState.Running(now + total, total, removals), effects)
    }

    private fun alarmFired(state: TimerState, now: Long): Transition {
        if (state is TimerState.Running &&
            state.removals.isNotEmpty() &&
            now < state.endElapsedMillis - TOLERANCE_MILLIS
        ) {
            // Zwischenschritt: die ersten Eier sind fertig, der Timer läuft für die übrigen weiter.
            val (due, later) = state.removals.partition { it.atElapsedMillis <= now + TOLERANCE_MILLIS }
            if (due.isEmpty()) return running(state)
            val prompt = state.prompt + due.map { it.doneness }
            return running(state.copy(removals = later, prompt = prompt), listOf(TimerEffect.ShowRemovePrompt(prompt)))
        }
        val hide = listOf(TimerEffect.HideCountdown, TimerEffect.HideRemovePrompt)
        // Nur ein laufender Kochvorgang kommt in die Bilanz, kein verirrter Alarm.
        val count = if (state is TimerState.Running) listOf(TimerEffect.CountCooked) else emptyList()
        return Transition(TimerState.Ringing, hide + TimerEffect.Ring + count)
    }

    /** Kommt „Stopp“ verspätet ein zweites Mal, bleibt ein inzwischen laufender Timer unberührt. */
    private fun stopRinging(state: TimerState): Transition =
        Transition(if (state is TimerState.Running) state else TimerState.Idle, listOf(TimerEffect.StopRing))

    /** Läuft weiter: nächstes Ereignis einplanen und den Countdown zeigen. */
    private fun running(state: TimerState.Running, before: List<TimerEffect> = emptyList()): Transition {
        val next = state.removals.firstOrNull()?.atElapsedMillis ?: state.endElapsedMillis
        return Transition(
            state,
            before + TimerEffect.ScheduleAlarm(minOf(next, state.endElapsedMillis)) + TimerEffect.ShowCountdown(state),
        )
    }

    /** [bootCount] ist der aktuelle Boot-Zähler des Geräts, null, wenn unbekannt. */
    fun encode(state: TimerState, bootCount: Int? = null): StoredTimer = when (state) {
        TimerState.Idle -> StoredTimer()
        is TimerState.Running -> StoredTimer(
            status = STATUS_RUNNING,
            endElapsedMillis = state.endElapsedMillis,
            totalMillis = state.totalMillis,
            removals = state.removals.joinToString(";") { "${it.atElapsedMillis}:${it.doneness.name}" },
            prompt = state.prompt.joinToString(",") { it.name },
            bootCount = bootCount,
        )
        TimerState.Ringing -> StoredTimer(status = STATUS_RINGING)
    }

    /**
     * Zustand nach dem Start des App-Prozesses. Ein laufender Timer zählt nur, solange das Gerät seitdem
     * nicht neu gestartet wurde und seine Restzeit plausibel ist; ein klingelnder nur, solange die
     * Alarm-Benachrichtigung noch zu sehen ist.
     */
    fun restore(
        stored: StoredTimer,
        nowMillis: Long,
        alarmShowing: Boolean,
        bootCount: Int? = null,
    ): TimerState = when (stored.status) {
        STATUS_RUNNING -> {
            val end = stored.endElapsedMillis ?: 0
            val total = stored.totalMillis ?: 0
            // Nach einem Neustart ist der Alarm weg. Ohne Boot-Zähler bleibt nur die Restzeit als Hinweis:
            // Die Uhr beginnt wieder bei 0, die Restzeit wird meist größer als die ganze Kochzeit.
            val sameBoot = stored.bootCount == null || bootCount == null || stored.bootCount == bootCount
            if (sameBoot && end - nowMillis in -GRACE_MILLIS..total) {
                TimerState.Running(
                    endElapsedMillis = end,
                    totalMillis = total,
                    removals = decodeRemovals(stored.removals),
                    prompt = decodeDonenesses(stored.prompt),
                )
            } else {
                TimerState.Idle
            }
        }
        STATUS_RINGING -> if (alarmShowing) TimerState.Ringing else TimerState.Idle
        else -> TimerState.Idle
    }

    private fun donenessOrNull(name: String): Doneness? = Doneness.entries.firstOrNull { it.name == name }

    private fun decodeDonenesses(value: String?): List<Doneness> =
        value.orEmpty().split(',').mapNotNull(::donenessOrNull)

    private fun decodeRemovals(value: String?): List<Removal> =
        value.orEmpty().split(';').mapNotNull { entry ->
            val at = entry.substringBefore(':').toLongOrNull() ?: return@mapNotNull null
            val doneness = donenessOrNull(entry.substringAfter(':')) ?: return@mapNotNull null
            Removal(at, doneness)
        }
}

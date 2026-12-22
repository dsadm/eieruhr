package com.dsadm.eieruhr.timer

import com.dsadm.eieruhr.domain.CookingPlan
import com.dsadm.eieruhr.domain.Doneness

/** Ein Ei, das später ins Wasser kommt; die Zeit bezieht sich auf die Uhr seit dem Gerätestart. */
data class Addition(val atElapsedMillis: Long, val doneness: Doneness)

/** Kochen oder der kurze Nachlauf zum Abschrecken. */
enum class Phase { COOK, QUENCH }

sealed interface TimerState {
    data object Idle : TimerState

    /**
     * [endElapsedMillis] bezieht sich auf die Uhr seit dem Gerätestart.
     * [additions] sind die noch ausstehenden Eier (nach Zeit sortiert),
     * [prompt] die Eier, die jetzt dazugegeben werden sollen und noch nicht bestätigt sind.
     */
    data class Running(
        val endElapsedMillis: Long,
        val totalMillis: Long,
        val additions: List<Addition> = emptyList(),
        val prompt: List<Doneness> = emptyList(),
        val phase: Phase = Phase.COOK,
    ) : TimerState

    data object Ringing : TimerState
}

/** Was von außen mit dem Timer passiert. */
sealed interface TimerEvent {
    /** Startet nur aus [TimerState.Idle]; ein laufender oder klingelnder Timer bleibt unberührt. */
    data class Start(val plan: CookingPlan) : TimerEvent

    /** Der eingeplante Alarm ist gekommen: nächste Zugabe oder Ende. */
    data object AlarmFired : TimerEvent

    /** Der Nutzer hat die fälligen Eier ins Wasser gegeben. */
    data object ConfirmAdded : TimerEvent

    /** Alarm aus; mit [quenchSeconds] > 0 läuft danach der Abschreck-Timer. */
    data class StopRinging(val quenchSeconds: Int = 0) : TimerEvent

    data object Cancel : TimerEvent
}

/** Was nach einem Übergang an Alarmen, Benachrichtigungen und Merkern passieren muss. */
sealed interface TimerEffect {
    /** Den einen Weckalarm (nächste Zugabe oder Ende) auf diese Zeit setzen. */
    data class ScheduleAlarm(val atElapsedMillis: Long) : TimerEffect
    data object CancelScheduledAlarm : TimerEffect
    data class ShowCountdown(val state: TimerState.Running) : TimerEffect
    data object HideCountdown : TimerEffect
    data class ShowAddPrompt(val donenesses: List<Doneness>) : TimerEffect
    data object HideAddPrompt : TimerEffect

    /** Der Daueralarm „Fertig!“. */
    data object Ring : TimerEffect
    data object StopRing : TimerEffect
    data object ShowQuenchDone : TimerEffect
    data object HideQuenchDone : TimerEffect

    /** Gewählte Abschreck-Dauer für das nächste Mal merken. */
    data class RememberQuench(val seconds: Int) : TimerEffect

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
    val additions: String? = null,
    val prompt: String? = null,
    val phase: String? = null,
    /** Wie oft das Gerät bis zum Start gebootet hatte; null, wenn unbekannt. */
    val bootCount: Int? = null,
)

/**
 * Die Regeln des Timers ohne Android: Zugaben beim gestaffelten Kochen, Klingeln, Abschrecken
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
        TimerEvent.ConfirmAdded -> Transition(
            if (state is TimerState.Running && state.prompt.isNotEmpty()) state.copy(prompt = emptyList()) else state,
            listOf(TimerEffect.HideAddPrompt),
        )
        is TimerEvent.StopRinging -> stopRinging(state, event.quenchSeconds, nowMillis)
        TimerEvent.Cancel -> Transition(
            TimerState.Idle,
            listOf(TimerEffect.CancelScheduledAlarm, TimerEffect.HideCountdown, TimerEffect.HideAddPrompt),
        )
    }

    private fun start(plan: CookingPlan, now: Long): Transition {
        val total = plan.totalSeconds * 1000L
        val additions = plan.steps
            .filter { it.delaySeconds > 0 }
            .map { Addition(now + it.delaySeconds * 1000L, it.doneness) }
        val effects = buildList {
            add(TimerEffect.StopRing)
            add(TimerEffect.HideAddPrompt)
            add(TimerEffect.HideQuenchDone)
            // Die Schritte beginnen mit der am längsten kochenden Garstufe.
            plan.steps.firstOrNull()?.let {
                add(
                    TimerEffect.RememberRun(
                        it.doneness,
                        plan.steps.singleOrNull()?.doneness,
                        plan.steps.map { step -> step.doneness },
                    ),
                )
            }
        }
        return running(TimerState.Running(now + total, total, additions), effects)
    }

    private fun alarmFired(state: TimerState, now: Long): Transition {
        if (state is TimerState.Running &&
            state.additions.isNotEmpty() &&
            now < state.endElapsedMillis - TOLERANCE_MILLIS
        ) {
            // Zwischenschritt: ein weiteres Ei muss ins Wasser, der Timer läuft weiter.
            val (due, later) = state.additions.partition { it.atElapsedMillis <= now + TOLERANCE_MILLIS }
            if (due.isEmpty()) return running(state)
            val prompt = state.prompt + due.map { it.doneness }
            return running(state.copy(additions = later, prompt = prompt), listOf(TimerEffect.ShowAddPrompt(prompt)))
        }
        val hide = listOf(TimerEffect.HideCountdown, TimerEffect.HideAddPrompt)
        // Abschrecken ist nur eine Erinnerung: kurzer Hinweis statt Daueralarm.
        return if (state is TimerState.Running && state.phase == Phase.QUENCH) {
            Transition(TimerState.Idle, hide + TimerEffect.ShowQuenchDone)
        } else {
            // Nur ein laufender Kochvorgang kommt in die Bilanz, kein verirrter Alarm.
            val count = if (state is TimerState.Running) listOf(TimerEffect.CountCooked) else emptyList()
            Transition(TimerState.Ringing, hide + TimerEffect.Ring + count)
        }
    }

    private fun stopRinging(state: TimerState, quenchSeconds: Int, now: Long): Transition {
        // Verspäteter zweiter Tipp: Es klingelt nicht mehr, der laufende Timer bleibt unberührt.
        if (state is TimerState.Running) return Transition(state, listOf(TimerEffect.StopRing))
        val quenchMillis = quenchSeconds * 1000L
        if (state != TimerState.Ringing || quenchMillis <= 0) {
            return Transition(TimerState.Idle, listOf(TimerEffect.StopRing))
        }
        return running(
            TimerState.Running(now + quenchMillis, quenchMillis, phase = Phase.QUENCH),
            listOf(TimerEffect.StopRing, TimerEffect.RememberQuench(quenchSeconds)),
        )
    }

    /** Läuft weiter: nächstes Ereignis einplanen und den Countdown zeigen. */
    private fun running(state: TimerState.Running, before: List<TimerEffect> = emptyList()): Transition {
        val next = state.additions.firstOrNull()?.atElapsedMillis ?: state.endElapsedMillis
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
            additions = state.additions.joinToString(";") { "${it.atElapsedMillis}:${it.doneness.name}" },
            prompt = state.prompt.joinToString(",") { it.name },
            phase = state.phase.name,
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
                    additions = decodeAdditions(stored.additions),
                    prompt = decodeDonenesses(stored.prompt),
                    phase = if (stored.phase == Phase.QUENCH.name) Phase.QUENCH else Phase.COOK,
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

    private fun decodeAdditions(value: String?): List<Addition> =
        value.orEmpty().split(';').mapNotNull { entry ->
            val at = entry.substringBefore(':').toLongOrNull() ?: return@mapNotNull null
            val doneness = donenessOrNull(entry.substringAfter(':')) ?: return@mapNotNull null
            Addition(at, doneness)
        }
}

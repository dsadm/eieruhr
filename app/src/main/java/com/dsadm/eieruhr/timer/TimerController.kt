package com.dsadm.eieruhr.timer

import android.app.AlarmManager
import android.content.Context
import android.os.SystemClock
import com.dsadm.eieruhr.data.EggPrefs
import com.dsadm.eieruhr.domain.CookingPlan
import com.dsadm.eieruhr.domain.Doneness
import com.dsadm.eieruhr.widget.EggWidgetProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Ein Ei, das später ins Wasser kommt; die Zeit bezieht sich auf [SystemClock.elapsedRealtime]. */
data class Addition(val atElapsedMillis: Long, val doneness: Doneness)

/** Kochen oder der kurze Nachlauf zum Abschrecken. */
enum class Phase { COOK, QUENCH }

sealed interface TimerState {
    data object Idle : TimerState

    /**
     * [endElapsedMillis] bezieht sich auf [SystemClock.elapsedRealtime].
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

/**
 * Einzige Quelle für den Timer-Zustand. Der Alarm selbst liegt beim AlarmManager,
 * deshalb klingelt es auch, wenn der App-Prozess inzwischen beendet wurde.
 * Es ist immer nur das jeweils nächste Ereignis eingeplant (nächstes Ei oder Ende).
 */
object TimerController {
    private const val PREFS = "timer"
    private const val KEY_STATUS = "status"
    private const val KEY_END = "endElapsed"
    private const val KEY_TOTAL = "total"
    private const val KEY_ADDITIONS = "additions"
    private const val KEY_PROMPT = "prompt"
    private const val KEY_PHASE = "phase"
    private const val STATUS_RUNNING = "running"
    private const val STATUS_RINGING = "ringing"
    private const val GRACE_MILLIS = 60_000L
    private const val TOLERANCE_MILLIS = 1_000L

    private val _state = MutableStateFlow<TimerState>(TimerState.Idle)
    val state: StateFlow<TimerState> = _state.asStateFlow()

    private var loaded = false

    @Synchronized
    fun ensureLoaded(context: Context) {
        if (loaded) return
        loaded = true
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _state.value = when (prefs.getString(KEY_STATUS, null)) {
            STATUS_RUNNING -> {
                val end = prefs.getLong(KEY_END, 0)
                val total = prefs.getLong(KEY_TOTAL, 0)
                val remaining = end - SystemClock.elapsedRealtime()
                // Nach einem Neustart beginnt elapsedRealtime bei 0 und der Alarm ist weg.
                if (remaining in -GRACE_MILLIS..total) {
                    TimerState.Running(
                        endElapsedMillis = end,
                        totalMillis = total,
                        additions = decodeAdditions(prefs.getString(KEY_ADDITIONS, null)),
                        prompt = decodeDonenesses(prefs.getString(KEY_PROMPT, null)),
                        phase = if (prefs.getString(KEY_PHASE, null) == Phase.QUENCH.name) Phase.QUENCH else Phase.COOK,
                    )
                } else {
                    TimerState.Idle
                }
            }
            STATUS_RINGING -> if (Notifications.isAlarmShowing(app)) TimerState.Ringing else TimerState.Idle
            else -> TimerState.Idle
        }
    }

    fun start(context: Context, plan: CookingPlan) {
        val app = context.applicationContext
        ensureLoaded(app)
        val now = SystemClock.elapsedRealtime()
        val total = plan.totalSeconds * 1000L
        val additions = plan.steps
            .filter { it.delaySeconds > 0 }
            .map { Addition(now + it.delaySeconds * 1000L, it.doneness) }
        Notifications.cancelAlarm(app)
        Notifications.cancelAddPrompt(app)
        Notifications.cancelQuenchDone(app)
        // Die Schritte beginnen mit der am längsten kochenden Garstufe.
        plan.steps.firstOrNull()?.let { EggPrefs.setLastTarget(app, it.doneness) }
        applyRunning(app, TimerState.Running(now + total, total, additions))
    }

    fun cancel(context: Context) {
        val app = context.applicationContext
        ensureLoaded(app)
        app.getSystemService(AlarmManager::class.java)
            .cancel(TimerReceiver.pendingIntent(app, TimerReceiver.ACTION_FIRE))
        Notifications.cancelCountdown(app)
        Notifications.cancelAddPrompt(app)
        setState(app, TimerState.Idle)
    }

    fun onAlarmFired(context: Context) {
        val app = context.applicationContext
        ensureLoaded(app)
        val current = _state.value
        val now = SystemClock.elapsedRealtime()
        if (current is TimerState.Running &&
            current.additions.isNotEmpty() &&
            now < current.endElapsedMillis - TOLERANCE_MILLIS
        ) {
            // Zwischenschritt: ein weiteres Ei muss ins Wasser, der Timer läuft weiter.
            val (due, later) = current.additions.partition { it.atElapsedMillis <= now + TOLERANCE_MILLIS }
            if (due.isEmpty()) {
                applyRunning(app, current)
                return
            }
            val prompt = current.prompt + due.map { it.doneness }
            Notifications.showAddPrompt(app, prompt)
            applyRunning(app, current.copy(additions = later, prompt = prompt))
            return
        }
        Notifications.cancelCountdown(app)
        Notifications.cancelAddPrompt(app)
        if (current is TimerState.Running && current.phase == Phase.QUENCH) {
            // Abschrecken ist nur eine Erinnerung: kurzer Hinweis statt Daueralarm.
            Notifications.showQuenchDone(app)
            setState(app, TimerState.Idle)
            return
        }
        Notifications.showAlarm(app)
        setState(app, TimerState.Ringing)
    }

    /** Der Nutzer hat das nächste Ei ins Wasser gegeben; das Klingeln dafür hört auf. */
    fun confirmAdded(context: Context) {
        val app = context.applicationContext
        ensureLoaded(app)
        Notifications.cancelAddPrompt(app)
        val current = _state.value
        if (current is TimerState.Running && current.prompt.isNotEmpty()) {
            setState(app, current.copy(prompt = emptyList()))
        }
    }

    /** Stoppt den Alarm; mit [quenchSeconds] > 0 läuft danach der Abschreck-Timer. */
    fun stopRinging(context: Context, quenchSeconds: Int = 0) {
        val app = context.applicationContext
        ensureLoaded(app)
        Notifications.cancelAlarm(app)
        val quenchMillis = quenchSeconds * 1000L
        if (_state.value == TimerState.Ringing && quenchMillis > 0) {
            EggPrefs.setQuenchSeconds(app, quenchSeconds)
            val end = SystemClock.elapsedRealtime() + quenchMillis
            applyRunning(app, TimerState.Running(end, quenchMillis, phase = Phase.QUENCH))
        } else {
            setState(app, TimerState.Idle)
        }
    }

    /** Plant das nächste Ereignis ein und aktualisiert die Countdown-Benachrichtigung. */
    private fun applyRunning(app: Context, state: TimerState.Running) {
        val next = state.additions.firstOrNull()?.atElapsedMillis ?: state.endElapsedMillis
        app.getSystemService(AlarmManager::class.java).setExactAndAllowWhileIdle(
            AlarmManager.ELAPSED_REALTIME_WAKEUP,
            minOf(next, state.endElapsedMillis),
            TimerReceiver.pendingIntent(app, TimerReceiver.ACTION_FIRE),
        )
        Notifications.showCountdown(app, state)
        setState(app, state)
    }

    private fun setState(app: Context, state: TimerState) {
        val editor = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        when (state) {
            TimerState.Idle -> editor.clear()
            is TimerState.Running -> editor
                .putString(KEY_STATUS, STATUS_RUNNING)
                .putLong(KEY_END, state.endElapsedMillis)
                .putLong(KEY_TOTAL, state.totalMillis)
                .putString(KEY_ADDITIONS, state.additions.joinToString(";") { "${it.atElapsedMillis}:${it.doneness.name}" })
                .putString(KEY_PROMPT, state.prompt.joinToString(",") { it.name })
                .putString(KEY_PHASE, state.phase.name)
            TimerState.Ringing -> editor.clear().putString(KEY_STATUS, STATUS_RINGING)
        }
        editor.apply()
        _state.value = state
        EggWidgetProvider.updateAll(app)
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

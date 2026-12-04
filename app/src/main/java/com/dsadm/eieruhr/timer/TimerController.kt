package com.dsadm.eieruhr.timer

import android.app.AlarmManager
import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import android.provider.Settings
import com.dsadm.eieruhr.data.EggPrefs
import com.dsadm.eieruhr.domain.CookingPlan
import com.dsadm.eieruhr.widget.EggWidgetProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Einzige Quelle für den Timer-Zustand. Die Regeln stehen in [TimerMachine]; hier werden ihre
 * Effekte ausgeführt und der Zustand gespeichert. Der Alarm selbst liegt beim AlarmManager,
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
    private const val KEY_BOOT_COUNT = "bootCount"

    private val _state = MutableStateFlow<TimerState>(TimerState.Idle)
    val state: StateFlow<TimerState> = _state.asStateFlow()

    private var loaded = false

    @Synchronized
    fun ensureLoaded(context: Context) {
        if (loaded) return
        loaded = true
        val app = context.applicationContext
        val prefs = prefs(app)
        val stored = StoredTimer(
            status = prefs.getString(KEY_STATUS, null),
            endElapsedMillis = prefs.getLong(KEY_END, 0),
            totalMillis = prefs.getLong(KEY_TOTAL, 0),
            additions = prefs.getString(KEY_ADDITIONS, null),
            prompt = prefs.getString(KEY_PROMPT, null),
            phase = prefs.getString(KEY_PHASE, null),
            bootCount = prefs.getInt(KEY_BOOT_COUNT, -1).takeIf { it >= 0 },
        )
        _state.value = TimerMachine.restore(
            stored,
            SystemClock.elapsedRealtime(),
            Notifications.isAlarmShowing(app),
            bootCount(app),
        )
    }

    /** Startet nur, wenn kein Timer läuft oder klingelt; true, wenn gestartet wurde. */
    fun start(context: Context, plan: CookingPlan): Boolean = handle(context, TimerEvent.Start(plan))

    fun cancel(context: Context) {
        handle(context, TimerEvent.Cancel)
    }

    fun onAlarmFired(context: Context) {
        handle(context, TimerEvent.AlarmFired)
    }

    /** Der Nutzer hat das nächste Ei ins Wasser gegeben; das Klingeln dafür hört auf. */
    fun confirmAdded(context: Context) {
        handle(context, TimerEvent.ConfirmAdded)
    }

    /** Stoppt den Alarm; mit [quenchSeconds] > 0 läuft danach der Abschreck-Timer. */
    fun stopRinging(context: Context, quenchSeconds: Int = 0) {
        handle(context, TimerEvent.StopRinging(quenchSeconds))
    }

    /** Führt [event] aus; true, wenn sich der Zustand geändert hat. */
    @Synchronized
    private fun handle(context: Context, event: TimerEvent): Boolean {
        val app = context.applicationContext
        ensureLoaded(app)
        val before = _state.value
        val transition = TimerMachine.next(before, event, SystemClock.elapsedRealtime())
        transition.effects.forEach { run(app, it) }
        if (transition.state == before) return false
        save(app, transition.state)
        return true
    }

    private fun run(app: Context, effect: TimerEffect) {
        when (effect) {
            is TimerEffect.ScheduleAlarm -> app.getSystemService(AlarmManager::class.java).setExactAndAllowWhileIdle(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                effect.atElapsedMillis,
                TimerReceiver.pendingIntent(app, TimerReceiver.ACTION_FIRE),
            )
            TimerEffect.CancelScheduledAlarm -> app.getSystemService(AlarmManager::class.java)
                .cancel(TimerReceiver.pendingIntent(app, TimerReceiver.ACTION_FIRE))
            is TimerEffect.ShowCountdown -> Notifications.showCountdown(app, effect.state)
            TimerEffect.HideCountdown -> Notifications.cancelCountdown(app)
            is TimerEffect.ShowAddPrompt -> Notifications.showAddPrompt(app, effect.donenesses)
            TimerEffect.HideAddPrompt -> Notifications.cancelAddPrompt(app)
            TimerEffect.Ring -> Notifications.showAlarm(app)
            TimerEffect.StopRing -> Notifications.cancelAlarm(app)
            TimerEffect.ShowQuenchDone -> Notifications.showQuenchDone(app)
            TimerEffect.HideQuenchDone -> Notifications.cancelQuenchDone(app)
            is TimerEffect.RememberQuench -> EggPrefs.setQuenchSeconds(app, effect.seconds)
            is TimerEffect.RememberRun -> {
                EggPrefs.setLastTarget(app, effect.target)
                EggPrefs.setLastRunDoneness(app, effect.single)
                EggPrefs.setLastRunDonenesses(app, effect.donenesses)
            }
            TimerEffect.CountCooked -> EggPrefs.countCooked(app)
        }
    }

    private fun save(app: Context, state: TimerState) {
        val stored = TimerMachine.encode(state, bootCount(app))
        prefs(app).edit().clear().apply {
            stored.status?.let { putString(KEY_STATUS, it) }
            stored.endElapsedMillis?.let { putLong(KEY_END, it) }
            stored.totalMillis?.let { putLong(KEY_TOTAL, it) }
            stored.additions?.let { putString(KEY_ADDITIONS, it) }
            stored.prompt?.let { putString(KEY_PROMPT, it) }
            stored.phase?.let { putString(KEY_PHASE, it) }
            stored.bootCount?.let { putInt(KEY_BOOT_COUNT, it) }
        }.apply()
        _state.value = state
        EggWidgetProvider.updateAll(app)
    }

    /** Wie oft das Gerät schon gebootet hat; null, wenn das System es nicht verrät. */
    private fun bootCount(app: Context): Int? =
        Settings.Global.getInt(app.contentResolver, Settings.Global.BOOT_COUNT, -1).takeIf { it >= 0 }

    private fun prefs(app: Context): SharedPreferences = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

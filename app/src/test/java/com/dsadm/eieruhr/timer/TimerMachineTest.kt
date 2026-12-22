package com.dsadm.eieruhr.timer

import com.dsadm.eieruhr.domain.CookingPlan
import com.dsadm.eieruhr.domain.CookingStep
import com.dsadm.eieruhr.domain.Doneness
import com.dsadm.eieruhr.timer.TimerEffect.CancelScheduledAlarm
import com.dsadm.eieruhr.timer.TimerEffect.HideAddPrompt
import com.dsadm.eieruhr.timer.TimerEffect.CountCooked
import com.dsadm.eieruhr.timer.TimerEffect.HideCountdown
import com.dsadm.eieruhr.timer.TimerEffect.HideQuenchDone
import com.dsadm.eieruhr.timer.TimerEffect.RememberQuench
import com.dsadm.eieruhr.timer.TimerEffect.RememberRun
import com.dsadm.eieruhr.timer.TimerEffect.Ring
import com.dsadm.eieruhr.timer.TimerEffect.ScheduleAlarm
import com.dsadm.eieruhr.timer.TimerEffect.ShowAddPrompt
import com.dsadm.eieruhr.timer.TimerEffect.ShowCountdown
import com.dsadm.eieruhr.timer.TimerEffect.ShowQuenchDone
import com.dsadm.eieruhr.timer.TimerEffect.StopRing
import org.junit.Assert.assertEquals
import org.junit.Test

class TimerMachineTest {

    private val now = 1_000_000L

    /** Hart 600 s, wachsweich 400 s (kommt nach 200 s), weich 300 s (kommt nach 300 s). */
    private val staggered = CookingPlan(
        600,
        listOf(
            CookingStep(Doneness.HARD, 0),
            CookingStep(Doneness.MEDIUM, 200),
            CookingStep(Doneness.SOFT, 300),
        ),
    )

    private fun runningStaggered() = TimerState.Running(
        endElapsedMillis = now + 600_000,
        totalMillis = 600_000,
        additions = listOf(
            Addition(now + 200_000, Doneness.MEDIUM),
            Addition(now + 300_000, Doneness.SOFT),
        ),
    )

    private fun next(state: TimerState, event: TimerEvent, at: Long = now) = TimerMachine.next(state, event, at)

    // ── Start ──

    @Test
    fun startWithOneDonenessSchedulesTheEnd() {
        val plan = CookingPlan(385, listOf(CookingStep(Doneness.MEDIUM, 0)))
        val result = next(TimerState.Idle, TimerEvent.Start(plan))
        val expected = TimerState.Running(now + 385_000, 385_000)
        assertEquals(expected, result.state)
        assertEquals(
            listOf(
                StopRing, HideAddPrompt, HideQuenchDone, RememberRun(Doneness.MEDIUM, single = Doneness.MEDIUM, donenesses = listOf(Doneness.MEDIUM)),
                ScheduleAlarm(now + 385_000), ShowCountdown(expected),
            ),
            result.effects,
        )
    }

    @Test
    fun startStaggeredSchedulesFirstAdditionAndRemembersHardestEgg() {
        val result = next(TimerState.Idle, TimerEvent.Start(staggered))
        assertEquals(runningStaggered(), result.state)
        // Ziel-Ei ist das härteste; bei mehreren Garstufen gibt es keine Rückfrage.
        assertEquals(
            RememberRun(Doneness.HARD, single = null, donenesses = staggered.steps.map { it.doneness }),
            result.effects[3],
        )
        assertEquals(ScheduleAlarm(now + 200_000), result.effects[4])
    }

    @Test
    fun startDoesNotTouchARunningOrRingingTimer() {
        for (state in listOf(runningStaggered(), TimerState.Ringing)) {
            assertEquals(Transition(state), next(state, TimerEvent.Start(staggered), now + 50_000))
        }
    }

    // ── Zugaben ──

    @Test
    fun alarmAtAdditionPromptsAndSchedulesTheNext() {
        val at = now + 200_000
        val result = next(runningStaggered(), TimerEvent.AlarmFired, at)
        val expected = runningStaggered().copy(
            additions = listOf(Addition(now + 300_000, Doneness.SOFT)),
            prompt = listOf(Doneness.MEDIUM),
        )
        assertEquals(expected, result.state)
        assertEquals(
            listOf(ShowAddPrompt(listOf(Doneness.MEDIUM)), ScheduleAlarm(now + 300_000), ShowCountdown(expected)),
            result.effects,
        )
    }

    @Test
    fun alarmSlightlyEarlyStillCountsTheAddition() {
        val result = next(runningStaggered(), TimerEvent.AlarmFired, now + 200_000 - 900)
        assertEquals(listOf(Doneness.MEDIUM), (result.state as TimerState.Running).prompt)
    }

    @Test
    fun alarmWithNothingDueOnlyReschedules() {
        val state = runningStaggered()
        val result = next(state, TimerEvent.AlarmFired, now + 100_000)
        assertEquals(state, result.state)
        assertEquals(listOf(ScheduleAlarm(now + 200_000), ShowCountdown(state)), result.effects)
    }

    @Test
    fun unconfirmedPromptsAccumulate() {
        val afterMedium = next(runningStaggered(), TimerEvent.AlarmFired, now + 200_000).state
        val afterSoft = next(afterMedium, TimerEvent.AlarmFired, now + 300_000)
        val state = afterSoft.state as TimerState.Running
        assertEquals(listOf(Doneness.MEDIUM, Doneness.SOFT), state.prompt)
        assertEquals(emptyList<Addition>(), state.additions)
        assertEquals(ShowAddPrompt(listOf(Doneness.MEDIUM, Doneness.SOFT)), afterSoft.effects.first())
        assertEquals(ScheduleAlarm(now + 600_000), afterSoft.effects[1])
    }

    @Test
    fun confirmAddedClearsThePrompt() {
        val prompting = runningStaggered().copy(prompt = listOf(Doneness.MEDIUM))
        val result = next(prompting, TimerEvent.ConfirmAdded)
        assertEquals(prompting.copy(prompt = emptyList()), result.state)
        assertEquals(listOf(HideAddPrompt), result.effects)
    }

    @Test
    fun confirmAddedWithoutPromptChangesNothing() {
        val state = runningStaggered()
        assertEquals(state, next(state, TimerEvent.ConfirmAdded).state)
        assertEquals(TimerState.Idle, next(TimerState.Idle, TimerEvent.ConfirmAdded).state)
    }

    @Test
    fun additionAtTheEndRingsInsteadOfPrompting() {
        val state = TimerState.Running(
            endElapsedMillis = now + 600_000,
            totalMillis = 600_000,
            additions = listOf(Addition(now + 599_500, Doneness.SOFT)),
        )
        val result = next(state, TimerEvent.AlarmFired, now + 599_500)
        assertEquals(TimerState.Ringing, result.state)
        assertEquals(listOf(HideCountdown, HideAddPrompt, Ring, CountCooked), result.effects)
    }

    // ── Ende, Klingeln, Abschrecken ──

    @Test
    fun alarmAtTheEndRings() {
        val result = next(runningStaggered().copy(additions = emptyList()), TimerEvent.AlarmFired, now + 600_000)
        assertEquals(Transition(TimerState.Ringing, listOf(HideCountdown, HideAddPrompt, Ring, CountCooked)), result)
    }

    @Test
    fun aStrayAlarmWithoutRunningTimerRingsButCountsNothing() {
        val result = next(TimerState.Idle, TimerEvent.AlarmFired, now)
        assertEquals(Transition(TimerState.Ringing, listOf(HideCountdown, HideAddPrompt, Ring)), result)
    }

    @Test
    fun stopRingingWithoutQuenchGoesIdle() {
        assertEquals(
            Transition(TimerState.Idle, listOf(StopRing)),
            next(TimerState.Ringing, TimerEvent.StopRinging()),
        )
    }

    @Test
    fun stopRingingWithQuenchStartsTheQuenchTimer() {
        val result = next(TimerState.Ringing, TimerEvent.StopRinging(60))
        val expected = TimerState.Running(now + 60_000, 60_000, phase = Phase.QUENCH)
        assertEquals(expected, result.state)
        assertEquals(
            listOf(StopRing, RememberQuench(60), ScheduleAlarm(now + 60_000), ShowCountdown(expected)),
            result.effects,
        )
    }

    @Test
    fun quenchOnlyStartsFromRinging() {
        assertEquals(TimerState.Idle, next(TimerState.Idle, TimerEvent.StopRinging(60)).state)
    }

    @Test
    fun aLateSecondStopLeavesARunningTimerAlone() {
        val quench = TimerState.Running(now + 60_000, 60_000, phase = Phase.QUENCH)
        for (running in listOf(quench, runningStaggered())) {
            for (seconds in listOf(0, 60)) {
                assertEquals(Transition(running, listOf(StopRing)), next(running, TimerEvent.StopRinging(seconds)))
            }
        }
    }

    @Test
    fun endOfQuenchShowsShortNoticeInsteadOfRinging() {
        val quench = TimerState.Running(now + 60_000, 60_000, phase = Phase.QUENCH)
        assertEquals(
            Transition(TimerState.Idle, listOf(HideCountdown, HideAddPrompt, ShowQuenchDone)),
            next(quench, TimerEvent.AlarmFired, now + 60_000),
        )
    }

    @Test
    fun cancelGoesIdleFromEveryState() {
        val expected = Transition(TimerState.Idle, listOf(CancelScheduledAlarm, HideCountdown, HideAddPrompt))
        for (state in listOf(TimerState.Idle, runningStaggered(), TimerState.Ringing)) {
            assertEquals(expected, next(state, TimerEvent.Cancel))
        }
    }

    // ── Speichern und Wiederherstellen ──

    @Test
    fun encodeAndRestoreRoundTrip() {
        val state = runningStaggered().copy(prompt = listOf(Doneness.MEDIUM), phase = Phase.COOK)
        assertEquals(state, TimerMachine.restore(TimerMachine.encode(state), now + 1_000, alarmShowing = false))
        val quench = TimerState.Running(now + 60_000, 60_000, phase = Phase.QUENCH)
        assertEquals(quench, TimerMachine.restore(TimerMachine.encode(quench), now, alarmShowing = false))
    }

    @Test
    fun restoreKeepsTimerShortlyAfterItsEnd() {
        val stored = TimerMachine.encode(runningStaggered())
        val justOver = now + 600_000 + TimerMachine.GRACE_MILLIS
        assertEquals(runningStaggered(), TimerMachine.restore(stored, justOver, alarmShowing = false))
    }

    @Test
    fun restoreDropsTimerLongOver() {
        val stored = TimerMachine.encode(runningStaggered())
        val longOver = now + 600_000 + TimerMachine.GRACE_MILLIS + 1
        assertEquals(TimerState.Idle, TimerMachine.restore(stored, longOver, alarmShowing = false))
    }

    @Test
    fun restoreDropsTimerWithMoreLeftThanItsTotal() {
        // Typisch nach einem Neustart, wenn die Uhr wieder bei 0 beginnt.
        val stored = TimerMachine.encode(runningStaggered())
        assertEquals(TimerState.Idle, TimerMachine.restore(stored, 5_000, alarmShowing = false))
    }

    @Test
    fun restoreDropsTimerFromBeforeARestart() {
        // Nach dem Neustart passt die Restzeit zufällig noch, aber der Alarm ist mit dem Neustart verloren.
        val stored = TimerMachine.encode(runningStaggered(), bootCount = 7)
        assertEquals(TimerState.Idle, TimerMachine.restore(stored, now + 1_000, alarmShowing = false, bootCount = 8))
    }

    @Test
    fun restoreKeepsTimerFromTheSameBoot() {
        val stored = TimerMachine.encode(runningStaggered(), bootCount = 7)
        assertEquals(
            runningStaggered(),
            TimerMachine.restore(stored, now + 1_000, alarmShowing = false, bootCount = 7),
        )
    }

    @Test
    fun restoreWithUnknownBootCountFallsBackToRemainingTime() {
        // Ältere Versionen haben keinen Zähler gespeichert; manche Geräte liefern keinen.
        val withoutCount = TimerMachine.encode(runningStaggered())
        assertEquals(
            runningStaggered(),
            TimerMachine.restore(withoutCount, now + 1_000, alarmShowing = false, bootCount = 8),
        )
        val withCount = TimerMachine.encode(runningStaggered(), bootCount = 7)
        assertEquals(
            runningStaggered(),
            TimerMachine.restore(withCount, now + 1_000, alarmShowing = false, bootCount = null),
        )
    }

    @Test
    fun restoreRingingOnlyWhileAlarmIsShowing() {
        val stored = TimerMachine.encode(TimerState.Ringing)
        assertEquals(TimerState.Ringing, TimerMachine.restore(stored, now, alarmShowing = true))
        assertEquals(TimerState.Idle, TimerMachine.restore(stored, now, alarmShowing = false))
    }

    @Test
    fun restoreNothingStoredIsIdle() {
        assertEquals(TimerState.Idle, TimerMachine.restore(TimerMachine.encode(TimerState.Idle), now, true))
    }

    @Test
    fun restoreSkipsBrokenAdditionsAndPrompts() {
        val stored = StoredTimer(
            status = "running",
            endElapsedMillis = now + 10_000,
            totalMillis = 600_000,
            additions = "x:SOFT;${now + 5_000}:HARD;${now + 6_000}:EXTRA;",
            prompt = "MEDIUM,,UNKNOWN",
            phase = "UNKNOWN",
        )
        assertEquals(
            TimerState.Running(
                endElapsedMillis = now + 10_000,
                totalMillis = 600_000,
                additions = listOf(Addition(now + 5_000, Doneness.HARD)),
                prompt = listOf(Doneness.MEDIUM),
                phase = Phase.COOK,
            ),
            TimerMachine.restore(stored, now, alarmShowing = false),
        )
    }
}

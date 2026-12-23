package com.dsadm.eieruhr.timer

import com.dsadm.eieruhr.domain.CookingPlan
import com.dsadm.eieruhr.domain.CookingStep
import com.dsadm.eieruhr.domain.Doneness
import com.dsadm.eieruhr.timer.TimerEffect.CancelScheduledAlarm
import com.dsadm.eieruhr.timer.TimerEffect.HideRemovePrompt
import com.dsadm.eieruhr.timer.TimerEffect.CountCooked
import com.dsadm.eieruhr.timer.TimerEffect.HideCountdown
import com.dsadm.eieruhr.timer.TimerEffect.RememberRun
import com.dsadm.eieruhr.timer.TimerEffect.Ring
import com.dsadm.eieruhr.timer.TimerEffect.ScheduleAlarm
import com.dsadm.eieruhr.timer.TimerEffect.ShowRemovePrompt
import com.dsadm.eieruhr.timer.TimerEffect.ShowCountdown
import com.dsadm.eieruhr.timer.TimerEffect.StopRing
import org.junit.Assert.assertEquals
import org.junit.Test

class TimerMachineTest {

    private val now = 1_000_000L

    /** Weich kommt nach 200 s heraus, wachsweich nach 300 s, hart am Ende nach 600 s. */
    private val staggered = CookingPlan(
        600,
        listOf(
            CookingStep(Doneness.SOFT, 200),
            CookingStep(Doneness.MEDIUM, 300),
            CookingStep(Doneness.HARD, 600),
        ),
    )

    private fun runningStaggered() = TimerState.Running(
        endElapsedMillis = now + 600_000,
        totalMillis = 600_000,
        removals = listOf(
            Removal(now + 200_000, Doneness.SOFT),
            Removal(now + 300_000, Doneness.MEDIUM),
        ),
    )

    private fun next(state: TimerState, event: TimerEvent, at: Long = now) = TimerMachine.next(state, event, at)

    // ── Start ──

    @Test
    fun startWithOneDonenessSchedulesTheEnd() {
        val plan = CookingPlan(385, listOf(CookingStep(Doneness.MEDIUM, 385)))
        val result = next(TimerState.Idle, TimerEvent.Start(plan))
        val expected = TimerState.Running(now + 385_000, 385_000)
        assertEquals(expected, result.state)
        assertEquals(
            listOf(
                StopRing, HideRemovePrompt, RememberRun(Doneness.MEDIUM, single = Doneness.MEDIUM, donenesses = listOf(Doneness.MEDIUM)),
                ScheduleAlarm(now + 385_000), ShowCountdown(expected),
            ),
            result.effects,
        )
    }

    @Test
    fun startStaggeredSchedulesFirstRemovalAndRemembersHardestEgg() {
        val result = next(TimerState.Idle, TimerEvent.Start(staggered))
        assertEquals(runningStaggered(), result.state)
        // Ziel-Ei ist das härteste; bei mehreren Garstufen gibt es keine Rückfrage.
        assertEquals(
            RememberRun(Doneness.HARD, single = null, donenesses = staggered.steps.map { it.doneness }),
            result.effects[2],
        )
        assertEquals(ScheduleAlarm(now + 200_000), result.effects[3])
    }

    @Test
    fun startDoesNotTouchARunningOrRingingTimer() {
        for (state in listOf(runningStaggered(), TimerState.Ringing)) {
            assertEquals(Transition(state), next(state, TimerEvent.Start(staggered), now + 50_000))
        }
    }

    // ── Herausnehmen ──

    @Test
    fun alarmAtRemovalPromptsAndSchedulesTheNext() {
        val at = now + 200_000
        val result = next(runningStaggered(), TimerEvent.AlarmFired, at)
        val expected = runningStaggered().copy(
            removals = listOf(Removal(now + 300_000, Doneness.MEDIUM)),
            prompt = listOf(Doneness.SOFT),
        )
        assertEquals(expected, result.state)
        assertEquals(
            listOf(ShowRemovePrompt(listOf(Doneness.SOFT)), ScheduleAlarm(now + 300_000), ShowCountdown(expected)),
            result.effects,
        )
    }

    @Test
    fun alarmSlightlyEarlyStillCountsTheRemoval() {
        val result = next(runningStaggered(), TimerEvent.AlarmFired, now + 200_000 - 900)
        assertEquals(listOf(Doneness.SOFT), (result.state as TimerState.Running).prompt)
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
        val afterSoft = next(runningStaggered(), TimerEvent.AlarmFired, now + 200_000).state
        val afterMedium = next(afterSoft, TimerEvent.AlarmFired, now + 300_000)
        val state = afterMedium.state as TimerState.Running
        assertEquals(listOf(Doneness.SOFT, Doneness.MEDIUM), state.prompt)
        assertEquals(emptyList<Removal>(), state.removals)
        assertEquals(ShowRemovePrompt(listOf(Doneness.SOFT, Doneness.MEDIUM)), afterMedium.effects.first())
        assertEquals(ScheduleAlarm(now + 600_000), afterMedium.effects[1])
    }

    @Test
    fun confirmRemovedClearsThePrompt() {
        val prompting = runningStaggered().copy(prompt = listOf(Doneness.SOFT))
        val result = next(prompting, TimerEvent.ConfirmRemoved)
        assertEquals(prompting.copy(prompt = emptyList()), result.state)
        assertEquals(listOf(HideRemovePrompt), result.effects)
    }

    @Test
    fun confirmRemovedWithoutPromptChangesNothing() {
        val state = runningStaggered()
        assertEquals(state, next(state, TimerEvent.ConfirmRemoved).state)
        assertEquals(TimerState.Idle, next(TimerState.Idle, TimerEvent.ConfirmRemoved).state)
    }

    @Test
    fun removalAtTheEndRingsInsteadOfPrompting() {
        val state = TimerState.Running(
            endElapsedMillis = now + 600_000,
            totalMillis = 600_000,
            removals = listOf(Removal(now + 599_500, Doneness.MEDIUM)),
        )
        val result = next(state, TimerEvent.AlarmFired, now + 599_500)
        assertEquals(TimerState.Ringing, result.state)
        assertEquals(listOf(HideCountdown, HideRemovePrompt, Ring, CountCooked), result.effects)
    }

    // ── Ende, Klingeln ──

    @Test
    fun alarmAtTheEndRings() {
        val result = next(runningStaggered().copy(removals = emptyList()), TimerEvent.AlarmFired, now + 600_000)
        assertEquals(Transition(TimerState.Ringing, listOf(HideCountdown, HideRemovePrompt, Ring, CountCooked)), result)
    }

    @Test
    fun aStrayAlarmWithoutRunningTimerRingsButCountsNothing() {
        val result = next(TimerState.Idle, TimerEvent.AlarmFired, now)
        assertEquals(Transition(TimerState.Ringing, listOf(HideCountdown, HideRemovePrompt, Ring)), result)
    }

    @Test
    fun stopRingingGoesIdle() {
        assertEquals(Transition(TimerState.Idle, listOf(StopRing)), next(TimerState.Ringing, TimerEvent.StopRinging))
    }

    @Test
    fun aLateSecondStopLeavesARunningTimerAlone() {
        assertEquals(
            Transition(runningStaggered(), listOf(StopRing)),
            next(runningStaggered(), TimerEvent.StopRinging),
        )
    }

    @Test
    fun equalTimesRingOnceAtTheEnd() {
        val plan = CookingPlan(400, listOf(CookingStep(Doneness.SOFT, 400), CookingStep(Doneness.MEDIUM, 400)))
        val result = next(TimerState.Idle, TimerEvent.Start(plan))
        assertEquals(TimerState.Running(now + 400_000, 400_000), result.state)
    }

    @Test
    fun cancelGoesIdleFromEveryState() {
        val expected = Transition(TimerState.Idle, listOf(CancelScheduledAlarm, HideCountdown, HideRemovePrompt))
        for (state in listOf(TimerState.Idle, runningStaggered(), TimerState.Ringing)) {
            assertEquals(expected, next(state, TimerEvent.Cancel))
        }
    }

    // ── Speichern und Wiederherstellen ──

    @Test
    fun encodeAndRestoreRoundTrip() {
        val state = runningStaggered().copy(prompt = listOf(Doneness.MEDIUM))
        assertEquals(state, TimerMachine.restore(TimerMachine.encode(state), now + 1_000, alarmShowing = false))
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
    fun restoreSkipsBrokenRemovalsAndPrompts() {
        val stored = StoredTimer(
            status = "running",
            endElapsedMillis = now + 10_000,
            totalMillis = 600_000,
            removals = "x:SOFT;${now + 5_000}:HARD;${now + 6_000}:EXTRA;",
            prompt = "MEDIUM,,UNKNOWN",
        )
        assertEquals(
            TimerState.Running(
                endElapsedMillis = now + 10_000,
                totalMillis = 600_000,
                removals = listOf(Removal(now + 5_000, Doneness.HARD)),
                prompt = listOf(Doneness.MEDIUM),
            ),
            TimerMachine.restore(stored, now, alarmShowing = false),
        )
    }
}

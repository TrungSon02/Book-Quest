package data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class HabitRulesTest {

    private fun active(stage: HabitStage, day: Int) =
        HabitState(stage, day, HabitStatus.ACTIVE)

    // AC-partial: UC-008/AC-2, UC-008/AC-3, UC-008/AC-4
    @Test
    fun completingADayMovesToTheNextDay() {
        assertEquals(
            active(HabitStage.INITIAL, 3),
            HabitRules.completeDay(active(HabitStage.INITIAL, 2))
        )
    }

    // AC: UC-008/AC-5
    @Test
    fun completingDaySevenOfInitialStartsReadingStage() {
        assertEquals(
            active(HabitStage.READING, 1),
            HabitRules.completeDay(active(HabitStage.INITIAL, 7))
        )
    }

    // AC: UC-008/AC-5
    @Test
    fun completingDaySevenOfReadingStartsNormalStage() {
        assertEquals(
            active(HabitStage.NORMAL, 1),
            HabitRules.completeDay(active(HabitStage.READING, 7))
        )
    }

    // AC-partial: UC-008/AC-8
    @Test
    fun completingDaySevenOfNormalFinishesTheProgram() {
        assertEquals(
            HabitState(HabitStage.NORMAL, 7, HabitStatus.COMPLETED),
            HabitRules.completeDay(active(HabitStage.NORMAL, 7))
        )
    }

    @Test
    fun aFinishedProgramDoesNotAdvance() {
        val finished = HabitState(HabitStage.NORMAL, 7, HabitStatus.COMPLETED)
        assertEquals(finished, HabitRules.completeDay(finished))
    }

    @Test
    fun twentyOneCompletedDaysFinishTheProgram() {
        var state = HabitRules.newProgram()
        repeat(20) { state = HabitRules.completeDay(state) }
        assertEquals(HabitStatus.ACTIVE, state.status)

        state = HabitRules.completeDay(state)
        assertEquals(HabitStatus.COMPLETED, state.status)
        assertEquals(HabitStage.NORMAL, state.stage)
    }

    // AC-partial: UC-008/AC-6
    @Test
    fun oneMissedDayKeepsTheCurrentDay() {
        assertEquals(
            HabitState(HabitStage.READING, 5, HabitStatus.ACTIVE, 1),
            HabitRules.applyMissedDays(active(HabitStage.READING, 5), 1)
        )
    }

    // AC-partial: UC-008/AC-6
    @Test
    fun twoMissedDaysResetTheCurrentStage() {
        assertEquals(
            HabitState(HabitStage.READING, 1, HabitStatus.ACTIVE, 2),
            HabitRules.applyMissedDays(active(HabitStage.READING, 5), 2)
        )
    }

    @Test
    fun fourMissedDaysStillOnlyResetTheStage() {
        assertEquals(
            HabitState(HabitStage.NORMAL, 1, HabitStatus.ACTIVE, 4),
            HabitRules.applyMissedDays(active(HabitStage.NORMAL, 6), 4)
        )
    }

    // AC-partial: UC-008/AC-7
    @Test
    fun fiveMissedDaysResetTheWholeProgram() {
        assertEquals(
            HabitState(HabitStage.INITIAL, 1, HabitStatus.ACTIVE, 5),
            HabitRules.applyMissedDays(active(HabitStage.NORMAL, 6), 5)
        )
    }

    @Test
    fun aFinishedProgramIgnoresMissedDays() {
        val finished = HabitState(HabitStage.NORMAL, 7, HabitStatus.COMPLETED)
        assertEquals(finished, HabitRules.applyMissedDays(finished, 9))
    }

    @Test
    fun missedDaysCountsOnlyWholeDaysBetween() {
        val today = LocalDate.of(2026, 12, 10)
        assertEquals(0, HabitRules.missedDays(today, today))
        assertEquals(0, HabitRules.missedDays(today.minusDays(1), today))
        assertEquals(2, HabitRules.missedDays(today.minusDays(3), today))
        assertEquals(0, HabitRules.missedDays(today.plusDays(2), today))
    }

    @Test
    fun justCompletedIsThePreviousDayInTheSameStage() {
        assertEquals(
            HabitDayRef(HabitStage.INITIAL, 3),
            HabitRules.justCompleted(active(HabitStage.INITIAL, 4))
        )
    }

    @Test
    fun justCompletedAfterReadingStageStartsIsDaySevenOfInitial() {
        assertEquals(
            HabitDayRef(HabitStage.INITIAL, 7),
            HabitRules.justCompleted(active(HabitStage.READING, 1))
        )
    }

    @Test
    fun justCompletedAfterNormalStageStartsIsDaySevenOfReading() {
        assertEquals(
            HabitDayRef(HabitStage.READING, 7),
            HabitRules.justCompleted(active(HabitStage.NORMAL, 1))
        )
    }

    @Test
    fun justCompletedOnTheFirstDayOfTheProgramStaysOnDayOne() {
        assertEquals(
            HabitDayRef(HabitStage.INITIAL, 1),
            HabitRules.justCompleted(active(HabitStage.INITIAL, 1))
        )
    }
}
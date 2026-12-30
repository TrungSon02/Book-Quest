package data

import java.time.LocalDate

enum class HabitStage(val label: String, val task: String) {
    INITIAL("Initial Stage", "Open the app"),
    READING("Reading Stage", "Read at least 200 words"),
    NORMAL("Normal Stage", "Answer one question correctly")
}

enum class HabitStatus {
    ACTIVE,
    COMPLETED
}

data class HabitState(
    val stage: HabitStage,
    val day: Int,
    val status: HabitStatus,
    val missedDays: Int = 0
)

data class HabitDayRef(
    val stage: HabitStage,
    val day: Int
)

object HabitRules {
    const val DAYS_PER_STAGE = 7
    const val WORDS_REQUIRED = 200
    const val COMPLETION_COINS = 100
    const val COMPLETION_DESCRIPTION = "21-Day Habit Formation completed"
    const val STAGE_RESET_AFTER_MISSED_DAYS = 2
    const val PROGRAM_RESET_AFTER_MISSED_DAYS = 5

    // BR-002: in the first two stages a correct answer is not what qualifies the streak
    fun answerQualifiesStreak(habitMode: Boolean, stage: String?): Boolean =
        !habitMode || stage == HabitStage.NORMAL.name

    fun newProgram(): HabitState =
        HabitState(HabitStage.INITIAL, 1, HabitStatus.ACTIVE)

    fun missedDays(anchor: LocalDate, today: LocalDate): Int =
        maxOf(0, (today.toEpochDay() - anchor.toEpochDay()).toInt() - 1)

    fun applyMissedDays(state: HabitState, missedDays: Int): HabitState {
        if (state.status != HabitStatus.ACTIVE) return state

        return when {
            missedDays >= PROGRAM_RESET_AFTER_MISSED_DAYS ->
                newProgram().copy(missedDays = missedDays)
            missedDays >= STAGE_RESET_AFTER_MISSED_DAYS ->
                state.copy(day = 1, missedDays = missedDays)
            else -> state.copy(missedDays = missedDays)
        }
    }

    fun completeDay(state: HabitState): HabitState {
        if (state.status != HabitStatus.ACTIVE) return state

        if (state.day < DAYS_PER_STAGE) {
            return state.copy(day = state.day + 1, missedDays = 0)
        }

        return when (state.stage) {
            HabitStage.INITIAL -> HabitState(HabitStage.READING, 1, HabitStatus.ACTIVE)
            HabitStage.READING -> HabitState(HabitStage.NORMAL, 1, HabitStatus.ACTIVE)
            HabitStage.NORMAL -> HabitState(HabitStage.NORMAL, DAYS_PER_STAGE, HabitStatus.COMPLETED)
        }
    }

    fun justCompleted(state: HabitState): HabitDayRef {
        if (state.day > 1) return HabitDayRef(state.stage, state.day - 1)

        return when (state.stage) {
            HabitStage.INITIAL -> HabitDayRef(HabitStage.INITIAL, 1)
            HabitStage.READING -> HabitDayRef(HabitStage.INITIAL, DAYS_PER_STAGE)
            HabitStage.NORMAL -> HabitDayRef(HabitStage.READING, DAYS_PER_STAGE)
        }
    }
}
package data

import data.dao.HabitDao
import data.dao.RewardDao
import data.dao.StreakReward
import data.dao.UserDao
import data.entity.HabitProgressEntity
import data.entity.UserEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate

sealed interface HabitUiState {
    data object Loading : HabitUiState
    data object Off : HabitUiState
    data object Completed : HabitUiState
    data class Active(
        val stage: HabitStage,
        val day: Int,
        val doneToday: Boolean,
        val nextStage: HabitStage
    ) : HabitUiState
}

class HabitRepository(
    private val userDao: UserDao,
    private val habitDao: HabitDao,
    private val rewardDao: RewardDao,
    private val store: HabitDayStore,
    // Runs the block in one database transaction
    private val inTransaction: suspend (suspend () -> Unit) -> Unit
) {
    private val lock = Mutex()

    private class Synced(
        val today: LocalDate,
        val state: HabitState?,
        val notices: List<String>
    )

    suspend fun onAppOpened(userId: Long): List<String> =
        record(userId, HabitStage.INITIAL) { true }

    suspend fun onCorrectAnswer(userId: Long): List<String> =
        record(userId, HabitStage.NORMAL) { true }

    suspend fun onWordsRead(userId: Long, words: Int): List<String> =
        record(userId, HabitStage.READING) { today ->
            store.addWords(userId, today, words) >= HabitRules.WORDS_REQUIRED
        }

    fun observeState(userId: Long): Flow<HabitUiState> =
        combine<HabitProgressEntity?, UserEntity?, Int, HabitUiState>(
            habitDao.observeProgress(userId),
            userDao.observeUserById(userId),
            store.changes
        ) { row, user, _ ->
            when {
                user == null -> HabitUiState.Loading
                row != null && row.status == HabitStatus.COMPLETED.name -> HabitUiState.Completed
                !user.habit21dEnabled -> HabitUiState.Off
                row == null -> HabitUiState.Loading
                else -> {
                    val state = row.toState()
                    val today = StreakRules.today(user.timezone)
                    if (store.anchor(userId) == today) {
                        val last = HabitRules.justCompleted(state)
                        HabitUiState.Active(last.stage, last.day, true, state.stage)
                    } else {
                        HabitUiState.Active(state.stage, state.day, false, state.stage)
                    }
                }
            }
        }.flowOn(Dispatchers.IO)

    private suspend fun record(
        userId: Long,
        stage: HabitStage,
        qualifies: (LocalDate) -> Boolean
    ): List<String> = withContext(Dispatchers.IO) {
        lock.withLock {
            val synced = sync(userId) ?: return@withLock emptyList<String>()
            val notices = synced.notices.toMutableList()
            val state = synced.state
            val alreadyDone = store.anchor(userId) == synced.today

            if (state != null &&
                state.status == HabitStatus.ACTIVE &&
                state.stage == stage &&
                !alreadyDone &&
                qualifies(synced.today)
            ) {
                notices.addAll(complete(userId, state, synced.today))
            }

            notices
        }
    }

    private suspend fun sync(userId: Long): Synced? {
        val user = userDao.getUserById(userId) ?: return null
        val today = StreakRules.today(user.timezone)
        val row = habitDao.getProgress(userId)

        if (!user.habit21dEnabled) {
            if (row != null && row.status == HabitStatus.ACTIVE.name) {
                habitDao.deleteProgress(userId)
                store.clear(userId)
            }
            return Synced(today, null, emptyList())
        }

        if (row == null || row.status == HabitStatus.COMPLETED.name) {
            store.clear(userId)
            val fresh = HabitRules.newProgram()
            habitDao.saveProgress(fresh.toEntity(userId))
            store.setAnchor(userId, today.minusDays(1))
            return Synced(today, fresh, emptyList())
        }

        val current = row.toState()
        val anchor = store.anchor(userId)
            ?: today.minusDays(1).also { store.setAnchor(userId, it) }
        val missed = HabitRules.missedDays(anchor, today)
        val updated = HabitRules.applyMissedDays(current, missed)

        if (updated == current) return Synced(today, current, emptyList())

        habitDao.saveProgress(updated.toEntity(userId))

        val wasReset = updated.stage != current.stage || updated.day != current.day
        val notices = when {
            !wasReset -> emptyList()
            missed >= HabitRules.PROGRAM_RESET_AFTER_MISSED_DAYS -> listOf(
                "You missed $missed days in a row. The program restarted from Day 1 of the Initial Stage."
            )
            else -> listOf(
                "You missed $missed days in a row. This stage restarted from Day 1."
            )
        }
        return Synced(today, updated, notices)
    }

    private suspend fun complete(userId: Long, state: HabitState, today: LocalDate): List<String> {
        val next = HabitRules.completeDay(state)
        var rewarded = false
        var streak: StreakReward? = null

        // Program progress, streak, daily activity and coins are saved together or not at all
        inTransaction {
            rewarded = habitDao.saveAdvance(next.toEntity(userId))
            // The Normal stage claims its streak with the correct answer (RewardDao)
            if (state.stage != HabitStage.NORMAL) {
                streak = rewardDao.claimTodayStreak(userId)
            }
        }
        store.setAnchor(userId, today)

        val progressNotice = when {
            next.status == HabitStatus.COMPLETED && rewarded ->
                "+${HabitRules.COMPLETION_COINS} coins · ${HabitRules.COMPLETION_DESCRIPTION}"
            next.status == HabitStatus.COMPLETED ->
                HabitRules.COMPLETION_DESCRIPTION
            next.stage != state.stage ->
                "${state.stage.label} complete · Next: ${next.stage.label}"
            else ->
                "Day ${state.day} of ${HabitRules.DAYS_PER_STAGE} complete · ${state.stage.label}"
        }
        val streakNotice = streak?.takeIf { it.coinsEarned > 0 }?.let {
            "+${it.coinsEarned} coins · Reading streak: ${it.streak} days"
        }
        return listOfNotNull(progressNotice, streakNotice)
    }
}

private fun HabitProgressEntity.toState(): HabitState = HabitState(
    stage = HabitStage.entries.firstOrNull { it.name == stage } ?: HabitStage.INITIAL,
    day = day.coerceIn(1, HabitRules.DAYS_PER_STAGE),
    status = HabitStatus.entries.firstOrNull { it.name == status } ?: HabitStatus.ACTIVE,
    missedDays = missedDays
)

private fun HabitState.toEntity(userId: Long): HabitProgressEntity = HabitProgressEntity(
    userId = userId,
    stage = stage.name,
    day = day,
    missedDays = missedDays,
    status = status.name
)
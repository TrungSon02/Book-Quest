package com.example.bookquest.ui.challenge

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import data.AppDatabase
import data.StreakRules
import data.ChallengeType
import data.dao.TodayChallenge
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.random.Random
import data.entity.DailyChallengeEntity
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// The four things the challenge card can be showing
sealed interface ChallengeUiState {
    data object Loading : ChallengeUiState
    data object NoChallenge : ChallengeUiState
    data class Ready(val today: TodayChallenge) : ChallengeUiState
    data object Error : ChallengeUiState
}

class ChallengeViewModel(application: Application) : AndroidViewModel(application) {

    private val challengeDao = AppDatabase.get(application).challengeDao()

    // The calendar day the card follows. It changes after midnight, when refresh() runs again.
    private val shownDate = MutableStateFlow<String?>(null)

    // Set when today's challenge has just been assigned, so the app can show it once in a dialog
    private val _newChallenge = MutableStateFlow<DailyChallengeEntity?>(null)
    val newChallenge: StateFlow<DailyChallengeEntity?> = _newChallenge.asStateFlow()

    fun dismissNewChallenge() {
        _newChallenge.value = null
    }
    private val assignFailed = MutableStateFlow(false)

    // Makes sure the user has today's challenge, then shows today's date.
    // Safe to call as often as needed: an existing challenge is never replaced (UC-014 AC-10).
    fun refresh(userId: Long) {
        viewModelScope.launch {
            try {
                val timezone = challengeDao.getTimezone(userId) ?: "UTC"
                val date = StreakRules.today(timezone).toString()

                val assigned = challengeDao.assignIfMissing(userId, date, Random.Default)
                if (assigned != null) {
                    _newChallenge.value = assigned
                }

                assignFailed.value = false
                shownDate.value = date
            } catch (error: Exception) {
                if (error is CancellationException) throw error

                Log.e("ChallengeViewModel", "Could not assign today's challenge", error)
                assignFailed.value = true
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observe(userId: Long): Flow<ChallengeUiState> {
        return combine(shownDate, assignFailed) { date, failed -> date to failed }
            .flatMapLatest { (date, failed) ->
                when {
                    failed -> flowOf<ChallengeUiState>(ChallengeUiState.Error)
                    date == null -> flowOf<ChallengeUiState>(ChallengeUiState.Loading)
                    else -> challengeDao.observeToday(userId, date)
                        .map<TodayChallenge?, ChallengeUiState> { today ->
                            if (today == null) {
                                ChallengeUiState.NoChallenge
                            } else {
                                ChallengeUiState.Ready(today)
                            }
                        }
                        .catch { error ->
                            Log.e("ChallengeViewModel", "Could not load today's challenge", error)
                            emit(ChallengeUiState.Error)
                        }
                }
            }
    }

    // A correct answer counts as 1 towards "Answer 3 Questions Correctly"
    fun onQuestionAnswered(
        userId: Long,
        correct: Boolean,
        notify: (message: String, isError: Boolean) -> Unit
    ) {
        if (!correct) return

        recordProgress(userId, ChallengeType.ANSWER_QUESTIONS, 1, notify)
    }

    // Words from pages the reader spent enough time on count towards "Read at Least 500 Words"
    fun onWordsRead(
        userId: Long,
        words: Int,
        notify: (message: String, isError: Boolean) -> Unit
    ) {
        recordProgress(userId, ChallengeType.READ_WORDS, words, notify)
    }

    private fun recordProgress(
        userId: Long,
        type: ChallengeType,
        amount: Int,
        notify: (message: String, isError: Boolean) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val timezone = challengeDao.getTimezone(userId) ?: "UTC"
                val date = StreakRules.today(timezone).toString()

                val reward = challengeDao.recordProgress(
                    userId = userId,
                    date = date,
                    type = type,
                    amount = amount,
                    keepBest = false,
                    random = Random.Default
                )

                // If midnight passed, the card follows the new day
                shownDate.value = date

                if (reward != null) {
                    notify("Challenge complete: ${reward.challengeName} · +${reward.coins} coins", false)
                }
            } catch (error: Exception) {
                if (error is CancellationException) throw error

                // Nothing was saved, because the whole update is one transaction
                Log.e("ChallengeViewModel", "Could not update the daily challenge", error)
                notify("Could not update your daily challenge. Your coins were not changed.", true)
            }
        }
    }

}
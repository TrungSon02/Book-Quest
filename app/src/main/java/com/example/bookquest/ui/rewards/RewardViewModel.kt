package com.example.bookquest.ui.rewards

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import data.AppDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// One message for the reward banner, like "+15 coins · Correct answer"
data class RewardNotice(
    val id: Long,
    val message: String,
    val isError: Boolean = false
)

class RewardViewModel(application: Application) : AndroidViewModel(application) {

    private val rewardDao = AppDatabase.get(application).rewardDao()
    private var nextNoticeId = 0L

    // Messages waiting to be shown, oldest first. The banner (step 5) reads this.
    private val _notices = MutableStateFlow<List<RewardNotice>>(emptyList())
    val notices: StateFlow<List<RewardNotice>> = _notices.asStateFlow()

    // Called every time the user answers a comprehension question
    fun onQuestionAnswered(userId: Long, correct: Boolean) {
        // BR-003: incorrect answers earn no coins and don't qualify the streak
        if (!correct) return

        viewModelScope.launch {
            try {
                val reward = rewardDao.rewardCorrectAnswer(userId)
                if (reward.saversUsed > 0) {
                    addNotice("Used ${reward.saversUsed} Streak Saver(s). Your streak is protected.")
                }

                addNotice("+${reward.questionCoins} coins · Correct answer")

                // Streaks shorter than 3 days earn no coins, so there is nothing to show
                val streak = reward.streak
                if (streak != null && streak.coinsEarned > 0) {
                    addNotice("+${streak.coinsEarned} coins · Reading streak: ${streak.streak} days")
                }
            } catch (error: Exception) {
                if (error is CancellationException) throw error

                // Nothing was saved, because the whole reward is one transaction
                Log.e("RewardViewModel", "Could not add coins for a correct answer", error)
                addNotice("Could not add your coins. Your balance was not changed.", isError = true)
            }
        }
    }

    // Called by the banner when a message has been shown long enough
    fun dismiss(noticeId: Long) {
        _notices.update { notices -> notices.filterNot { notice -> notice.id == noticeId } }
    }

    // Called when the user logs out, so the next user doesn't see old messages
    fun clear() {
        _notices.value = emptyList()
    }

    fun addNotice(message: String, isError: Boolean = false) {
        val notice = RewardNotice(id = nextNoticeId++, message = message, isError = isError)
        _notices.update { notices -> notices + notice }
    }
}
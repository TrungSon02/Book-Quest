package com.example.bookquest.ui.settings

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import data.AppDatabase
import data.entity.CoinTransactionEntity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

// The three things the history page can be showing
sealed interface CoinHistoryState {
    data object Loading : CoinHistoryState
    data class Success(val transactions: List<CoinTransactionEntity>) : CoinHistoryState
    data object Error : CoinHistoryState
}

class CoinHistoryViewModel(
    application: Application,
    private val userId: Long
) : AndroidViewModel(application) {

    private val rewardDao = AppDatabase.get(application).rewardDao()

    // Changing this number restarts the query (used by the Retry button)
    private val retryCount = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<CoinHistoryState> = retryCount
        .flatMapLatest {
            rewardDao.observeTransactions(userId)
                // The explicit types let us emit Loading and Error below
                .map<List<CoinTransactionEntity>, CoinHistoryState> { transactions ->
                    CoinHistoryState.Success(transactions)
                }
                .onStart { emit(CoinHistoryState.Loading) }
                .catch { error ->
                    Log.e("CoinHistoryViewModel", "Could not load the coin history", error)
                    emit(CoinHistoryState.Error)
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = CoinHistoryState.Loading
        )

    fun retry() {
        retryCount.value = retryCount.value + 1
    }

    companion object {
        fun factory(context: Context, userId: Long) = viewModelFactory {
            initializer {
                CoinHistoryViewModel(
                    application = context.applicationContext as Application,
                    userId = userId
                )
            }
        }
    }
}
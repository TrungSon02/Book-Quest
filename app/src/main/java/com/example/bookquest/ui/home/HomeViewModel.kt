package com.example.bookquest.ui.home

import android.app.Application
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.bookquest.ui.browse.RecommendationRepository
import com.example.bookquest.ui.browse.RankSnapshot
import com.example.bookquest.ui.browse.orderVisibleBooks
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onStart
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import data.AppDatabase
import data.entity.BookWithGenres
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

// The three things the book grid can be showing
sealed interface BooksUiState {
    data object Loading : BooksUiState
    data class Success(val books: List<BookWithGenres>, val message: String = "") : BooksUiState
    data class Error(val message: String) : BooksUiState
}

// Everything the user can change that affects the list
private data class BookFilters(
    val searchText: String,
    val genre: String?,
    val level: String?,
    val recommendationsOn: Boolean
)

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(application: Application, private val userId: Long? = null) : AndroidViewModel(application) {
    private val repository = RecommendationRepository(application, userId)
    private val retryVersion = MutableStateFlow(0)
    private val _genreError = MutableStateFlow(false)
    val genreError = _genreError.asStateFlow()
    fun retry() { retryVersion.value += 1 }

    private val ranking = retryVersion.flatMapLatest {
        repository.observeRanking().map<RankSnapshot, RankSnapshot?> { it }
            .onStart { emit(null) }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.e("HomeViewModel", "AI ranking unavailable", error)
                emit(RankSnapshot(null, "AI unavailable · showing A–Z"))
            }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(0, replayExpirationMillis = 0), null)

    companion object {
        fun factory(context: Context, userId: Long?) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                require(modelClass == HomeViewModel::class.java)
                return HomeViewModel(context.applicationContext as Application, userId) as T
            }
        }
    }

    // ----- What the user has chosen -----

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _genre = MutableStateFlow<String?>(null)
    val genre: StateFlow<String?> = _genre.asStateFlow()

    private val _level = MutableStateFlow<String?>(null)
    val level: StateFlow<String?> = _level.asStateFlow()

    // UC-003: AI recommendations are enabled by default
    private val _recommendationsOn = MutableStateFlow(true)
    val recommendationsOn: StateFlow<Boolean> = _recommendationsOn.asStateFlow()

    fun onQueryChange(newQuery: String) {
        _query.value = newQuery
    }

    fun onGenreChange(newGenre: String?) {
        _genre.value = newGenre
    }

    fun onLevelChange(newLevel: String?) {
        _level.value = newLevel
    }

    fun onRecommendationsToggle() {
        _recommendationsOn.value = !_recommendationsOn.value
    }

    // ----- What the screen shows -----

    // Genre names for the dropdown. If reading them fails, the dropdown is just empty.
    val genreNames: StateFlow<List<String>> = retryVersion.flatMapLatest {
        repository.genres().onStart { _genreError.value = false }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.e("HomeViewModel", "Could not load genres", error)
                _genreError.value = true
                emit(emptyList())
            }
    }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val booksState: StateFlow<BooksUiState> =
        combine(_query, _genre, _level, _recommendationsOn) { query, genre, level, recommendationsOn ->
            BookFilters(
                searchText = query.trim(),
                genre = genre,
                level = level,
                recommendationsOn = recommendationsOn
            )
        }
            // Every time a filter changes, switch to a fresh query
            .combine(retryVersion) { filters, _ -> filters }
            .flatMapLatest { filters ->
                val order: Flow<RankSnapshot?> = if (filters.recommendationsOn) ranking
                    else flowOf(RankSnapshot(null, "Alphabetical A–Z"))
                combine(repository.search(filters.searchText, filters.genre, filters.level), order) { books, rank ->
                    val state: BooksUiState = BooksUiState.Success(
                        orderVisibleBooks(books, rank?.ids, { it.book.id }, { it.book.title }),
                        rank?.message ?: "Preparing recommendations…"
                    )
                    state
                }.onStart { emit(BooksUiState.Loading) }
                    .catch { error ->
                        if (error is CancellationException) throw error
                        Log.e("HomeViewModel", "Could not load books", error)
                        emit(BooksUiState.Error("Something went wrong while loading the books."))
                    }.flowOn(Dispatchers.Default)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = BooksUiState.Loading
            )


}
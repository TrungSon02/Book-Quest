package com.example.bookquest.ui.home

import android.app.Application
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
    data class Success(val books: List<BookWithGenres>) : BooksUiState
    data class Error(val message: String) : BooksUiState
}

// Everything the user can change that affects the list
private data class BookFilters(
    val searchText: String,
    val genre: String?,
    val level: String?,
    val recommendationsOn: Boolean
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val bookDao = AppDatabase.get(application).bookDao()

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
    val genreNames: StateFlow<List<String>> = bookDao.getGenreNames()
        .catch { error ->
            Log.e("HomeViewModel", "Could not load genres", error)
            emit(emptyList())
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
            .flatMapLatest { filters ->
                bookDao.searchBooks(
                    searchText = filters.searchText,
                    level = filters.level,
                    genreName = filters.genre
                )
                    // The explicit types let us emit Error from catch below
                    .map<List<BookWithGenres>, BooksUiState> { books ->
                        BooksUiState.Success(
                            applyRecommendationOrder(books, filters.recommendationsOn)
                        )
                    }
                    // UC-003: "Book collection cannot be retrieved" shows an error message
                    .catch { error ->
                        Log.e("HomeViewModel", "Could not load books", error)
                        emit(BooksUiState.Error("Something went wrong while loading the books."))
                    }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = BooksUiState.Loading
            )

    private fun applyRecommendationOrder(
        books: List<BookWithGenres>,
        recommendationsOn: Boolean
    ): List<BookWithGenres> {

        if (!recommendationsOn) {
            // Toggle off: alphabetical by title. The DAO query already sorts this way.
            return books
        }

        // TODO: toggle on should sort by AI relevance (UC-003, main flow steps 3 and 4).
        // No recommendation data exists yet, so for now we fall back to alphabetical,
        // which is what the spec says to do when the recommendation model fails.
        return books
    }
}
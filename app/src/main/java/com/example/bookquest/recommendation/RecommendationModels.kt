package com.example.bookquest.recommendation

/** Standalone domain types; map Room entities into these during Phase 3. */
data class RecommendationGenre(val id: Long, val name: String)

data class RecommendationBook(
    val id: Long,
    val title: String,
    val author: String,
    val description: String,
    val level: String?,
    val genres: List<RecommendationGenre>
)

data class ReadingSignal(
    val bookId: Long,
    val status: ReadingStatus,
    val isFavorite: Boolean = false
)

enum class ReadingStatus { WANT_TO_READ, READING, COMPLETED, UNKNOWN }

data class RecommendationProfile(
    val preferredGenreIds: Set<Long> = emptySet(),
    val englishLevel: String? = null,
    val history: List<ReadingSignal> = emptyList()
)

data class RankedBook(
    val book: RecommendationBook,
    val score: Double?,
    val semanticScore: Double? = null,
    val genreScore: Double? = null,
    val levelScore: Double? = null
)

enum class RankingMode { PERSONALIZED, ALPHABETICAL, FALLBACK }

data class RankingResult(
    val books: List<RankedBook>,
    val mode: RankingMode,
    val reason: String? = null
)

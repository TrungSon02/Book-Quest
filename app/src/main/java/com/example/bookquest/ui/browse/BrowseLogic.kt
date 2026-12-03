package com.example.bookquest.ui.browse

import com.example.bookquest.recommendation.ReadingSignal
import com.example.bookquest.recommendation.ReadingStatus
import com.example.bookquest.recommendation.RecommendationProfile
import java.util.Locale

/** Only explicit library completion is treated as completion; a chapter at 100% is not a completed book. */
internal data class LibrarySignal(val bookId: Long, val status: String, val favorite: Boolean)

internal fun buildProfile(
    level: String?, genres: List<Long>, library: List<LibrarySignal>, activeBookIds: List<Long>
): RecommendationProfile = RecommendationProfile(
    preferredGenreIds = genres.filter { it > 0 }.toSet(),
    englishLevel = level,
    history = library.map { entry ->
        val status = when (entry.status.trim().uppercase(Locale.ROOT)) {
            "WANT_TO_READ" -> ReadingStatus.WANT_TO_READ
            "READING" -> ReadingStatus.READING
            "COMPLETED" -> ReadingStatus.COMPLETED
            else -> ReadingStatus.UNKNOWN
        }
        ReadingSignal(entry.bookId, status, entry.favorite)
    } + activeBookIds.distinct().map { ReadingSignal(it, ReadingStatus.READING) }
)

/** Apply a FULL-catalog ranking to the already-filtered list. Never remove or add a book. */
internal fun <T> orderVisibleBooks(
    visible: List<T>, rankedIds: List<Long>?, id: (T) -> Long?, title: (T) -> String
): List<T> {
    val alphabetical = compareBy<T> { title(it).lowercase(Locale.ROOT) }
        .thenBy { title(it) }.thenBy { id(it) ?: Long.MAX_VALUE }
    if (rankedIds == null) return visible.sortedWith(alphabetical)
    val positions = rankedIds.withIndex().associate { (index, bookId) -> bookId to index }
    // A concurrent catalog change may temporarily introduce an unranked book. Keep it visible.
    return visible.sortedWith(compareBy<T> { positions[id(it)] ?: Int.MAX_VALUE }.then(alphabetical))
}

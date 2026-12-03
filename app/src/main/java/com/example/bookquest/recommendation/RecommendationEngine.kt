package com.example.bookquest.recommendation

import java.util.Locale
import kotlin.math.abs

/** Pure Kotlin ranking. No Android, database, network or model runtime dependency. */
class RecommendationEngine {
    private val alphabetical = compareBy<RankedBook> { it.book.title.lowercase(Locale.ROOT) }
        .thenBy { it.book.title }.thenBy { it.book.id }
    private val levels = listOf("A1", "A2", "B1", "B2", "C1", "C2")

    fun rank(
        catalog: List<RecommendationBook>,
        profile: RecommendationProfile,
        aiEnabled: Boolean = true,
        embeddings: EmbeddingStore? = null
    ): RankingResult {
        fun alphabetically(mode: RankingMode, reason: String? = null) = RankingResult(
            catalog.map { RankedBook(it, null) }.sortedWith(alphabetical), mode, reason
        )
        if (!aiEnabled || catalog.isEmpty()) return alphabetically(RankingMode.ALPHABETICAL)
        if (embeddings == null) return alphabetically(RankingMode.FALLBACK, "AI embeddings unavailable")
        try {
            embeddings.validateCatalog(catalog)
        } catch (e: IllegalArgumentException) {
            return alphabetically(RankingMode.FALLBACK, e.message)
        }

        // Deduplicate events by book and keep strongest evidence. Ignore deleted books.
        val ids = catalog.map { it.id }.toHashSet()
        val weights = mutableMapOf<Long, Double>()
        for (signal in profile.history) {
            if (signal.bookId !in ids) continue
            val weight = when {
                signal.isFavorite -> 3.0
                signal.status == ReadingStatus.COMPLETED -> 2.0
                signal.status == ReadingStatus.READING -> 1.0
                else -> 0.0
            }
            if (weight > 0) weights[signal.bookId] = maxOf(weights[signal.bookId] ?: 0.0, weight)
        }
        val historyVectors = weights.mapValues { embeddings.vector(it.key)!! }
        val historySum = DoubleArray(EmbeddingStore.DIMENSION)
        var totalWeight = 0.0
        for ((id, weight) in weights.toSortedMap()) {
            val v = historyVectors.getValue(id)
            for (i in v.indices) historySum[i] += weight * v[i]
            totalWeight += weight
        }
        val userLevel = levelIndex(profile.englishLevel)
        if (totalWeight == 0.0 && profile.preferredGenreIds.isEmpty() && userLevel == null) {
            return alphabetically(RankingMode.ALPHABETICAL, "No personalization signals")
        }
        val ranked = catalog.map { book ->
            val semantic = semanticScore(embeddings.vector(book.id)!!, historySum,
                totalWeight, weights[book.id] ?: 0.0, historyVectors[book.id])
            val bookGenreIds = book.genres.map { it.id }.toSet()
            val genre = if (profile.preferredGenreIds.isEmpty()) null else
                if (bookGenreIds.isEmpty()) 0.0 else
                    bookGenreIds.count { it in profile.preferredGenreIds }.toDouble() / bookGenreIds.size
            val bookLevel = levelIndex(book.level)
            // A missing candidate level earns no compatibility credit rather than boosting its score.
            val level = if (userLevel == null) null else if (bookLevel == null) 0.0 else when (abs(userLevel - bookLevel)) {
                0 -> 1.0
                1 -> 0.7
                2 -> 0.3
                else -> 0.0
            }
            var sum = 0.0
            var availableWeight = 0.0
            if (semantic != null) { sum += 0.5 * semantic; availableWeight += 0.5 }
            if (genre != null) { sum += 0.3 * genre; availableWeight += 0.3 }
            if (level != null) { sum += 0.2 * level; availableWeight += 0.2 }
            RankedBook(book, if (availableWeight > 0.0) sum / availableWeight else 0.0,
                semantic, genre, level)
        }.sortedWith(compareByDescending<RankedBook> { it.score ?: 0.0 }.then(alphabetical))
        return RankingResult(ranked, RankingMode.PERSONALIZED)
    }

    private fun levelIndex(level: String?): Int? = levels.indexOf(level?.trim()?.uppercase(Locale.ROOT)).takeIf { it >= 0 }

    /** Weighted mean cosine similarity, excluding the candidate's own history entry.
     * Converts [-1, 1] to [0, 1]. Null means there is no other history signal.
     */
    private fun semanticScore(candidate: FloatArray, sum: DoubleArray,
                              totalWeight: Double, ownWeight: Double, own: FloatArray?): Double? {
        val remaining = totalWeight - ownWeight
        if (remaining <= 0.0) return null
        var dot = 0.0
        for (i in candidate.indices) {
            val history = sum[i] - if (own == null) 0.0 else ownWeight * own[i]
            dot += candidate[i] * history
        }
        return ((dot / remaining).coerceIn(-1.0, 1.0) + 1.0) / 2.0
    }
}

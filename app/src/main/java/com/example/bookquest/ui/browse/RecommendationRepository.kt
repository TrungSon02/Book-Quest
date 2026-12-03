package com.example.bookquest.ui.browse

import android.content.Context
import com.example.bookquest.recommendation.EmbeddingStore
import com.example.bookquest.recommendation.RankingMode
import com.example.bookquest.recommendation.RecommendationBook
import com.example.bookquest.recommendation.RecommendationEngine
import com.example.bookquest.recommendation.RecommendationGenre
import com.example.bookquest.recommendation.RecommendationProfile
import data.AppDatabase
import data.entity.BookWithGenres
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext

private data class UserLevel(val level: String?)

internal data class RankSnapshot(val ids: List<Long>?, val message: String)

/** Read-only access to existing Room data. The only user ID is the caller's active account. */
internal class RecommendationRepository(
    context: Context, private val userId: Long?
) {
    private val app = context.applicationContext
    private val db = AppDatabase.get(app)
    private val bookDao = db.bookDao()
    private val userDao = db.userDao()
    private val readingDao = db.readingDao()
    private val engine = RecommendationEngine()
    private var cachedStore: EmbeddingStore? = null

    fun search(query: String, genre: String?, level: String?) =
        bookDao.searchBooks(query.trim(), level, genre)

    fun genres() = bookDao.getGenreNames()

    private fun observeProfile(): Flow<RecommendationProfile?> {
        val id = userId ?: return flowOf(null)
        return combine(
            userDao.observeUserById(id).map { user -> user?.let { UserLevel(it.englishLevel) } }.distinctUntilChanged(),
            userDao.observeUserGenreIds(id),
            readingDao.observeUserLibrary(id),
            readingDao.observeActiveReadingBookIds(id)
        ) { user, genres, library, active ->
            if (user == null) null else buildProfile(user.level, genres,
                library.map { LibrarySignal(it.bookId, it.status, it.isFavorite) }, active)
        }.distinctUntilChanged()
    }

    /** Full catalog is essential: the Phase 2 store validates the exact set of book IDs. */
    fun observeRanking(): Flow<RankSnapshot> {
        if (userId == null) return flowOf(RankSnapshot(null, "AI on · sign in to personalize"))
        return combine(bookDao.searchBooks("", null, null), observeProfile()) { catalog, profile ->
            if (profile == null) RankSnapshot(null, "AI on · user profile unavailable; showing A–Z")
            else rank(catalog, profile)
        }.distinctUntilChanged().flowOn(Dispatchers.IO)
    }

    private suspend fun rank(catalog: List<BookWithGenres>, profile: RecommendationProfile): RankSnapshot {
        if (catalog.isEmpty()) return RankSnapshot(null, "No books available")
        val books = catalog.map { row ->
            RecommendationBook(
                id = requireNotNull(row.book.id), title = row.book.title, author = row.book.author,
                description = row.book.description, level = row.book.level,
                genres = row.genres.map { RecommendationGenre(requireNotNull(it.id), it.name) }
            )
        }
        val store = try {
            cachedStore ?: withContext(Dispatchers.IO) {
                EmbeddingStore.load(app.assets.open("recommendation/book_embeddings.bin"))
            }.also { cachedStore = it }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return RankSnapshot(null, "AI unavailable · showing A–Z (embedding asset missing or invalid)")
        }
        val result = withContext(Dispatchers.Default) { engine.rank(books, profile, true, store) }
        return when (result.mode) {
            RankingMode.PERSONALIZED -> RankSnapshot(result.books.map { it.book.id }, "Personalized for you")
            RankingMode.ALPHABETICAL -> RankSnapshot(null, "AI on · no personalization signals; showing A–Z")
            RankingMode.FALLBACK -> RankSnapshot(null, "AI unavailable · showing A–Z (catalog or embedding mismatch)")
        }
    }
}

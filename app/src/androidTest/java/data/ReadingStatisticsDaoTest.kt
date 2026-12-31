package data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import data.entity.ReadingProgressEntity
import data.entity.ReadingSessionEntity
import data.entity.UserEntity
import data.model.ReadingStatistics
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReadingStatisticsDaoTest {
    private lateinit var db: AppDatabase

    @Before
    fun setup() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        for (id in 1L..2L) {
            db.userDao().insertUser(UserEntity(
                id = id, username = "reader$id", email = "reader$id@example.test",
                passwordHash = "test-only", englishLevel = "B1"
            ))
        }
        // BookDao has no insertion method; seed only the required columns in this
        // isolated test database, never the packaged or user's real database.
        for (id in 1L..3L) {
            db.openHelper.writableDatabase.execSQL(
                """INSERT INTO books (book_id, author_name, title, description,
                    english_level, word_count, cover_image_url, publication_date, created_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)""",
                arrayOf<Any>(id, "Author", "Book $id", "Test", "B1", 1000,
                    "cover.png", "2020-01-01", "2020-01-01 00:00:00")
            )
        }
    }

    @After
    fun tearDown() { db.close() }

    private suspend fun stats(user: Long): ReadingStatistics? = withTimeout(5_000L) {
        db.readingStatisticsDao().observeReadingStatistics(user).first()
    }

    private suspend fun progress(user: Long, book: Long, percent: Double) {
        db.readingDao().saveReadingProgress(ReadingProgressEntity(
            userId = user, bookId = book, progressPercent = percent
        ))
    }

    private suspend fun session(user: Long, book: Long, start: String, end: String?, words: Int): Long =
        db.readingDao().insertReadingSession(ReadingSessionEntity(
            userId = user, bookId = book, startedAt = start, endedAt = end, wordsRead = words
        ))

    // AC-partial: UC-006/AC-3
    @Test fun emptyAndMissingAccountsAreDifferent() = runBlocking {
        assertEquals(ReadingStatistics(), stats(1))
        assertNull(stats(999))
    }

    // AC: UC-006/AC-1
    @Test fun aggregatesAllEightMetricsWithoutJoinMultiplication() = runBlocking {
        progress(1, 1, 100.0)
        progress(1, 2, 45.0)
        session(1, 1, "2026-12-09 00:00:00", "2026-12-09 00:05:00", 200)
        session(1, 1, "2026-12-09 01:00:00", "2026-12-09 01:10:00", 400)
        session(1, 2, "2026-12-09 02:00:00", "2026-12-09 02:15:00", 600)
        db.rewardDao().saveStreak(1, 3, 7, "2026-12-09")
        assertEquals(ReadingStatistics(2, 1, 1800, 3, 1200, 3, 7, 900), stats(1))
    }

    @Test fun userIsolationAndIndependentAggregates() = runBlocking {
        progress(1, 1, 100.0)
        session(2, 1, "2026-12-09 00:00:00", "2026-12-09 00:01:00", 100)
        db.rewardDao().saveStreak(2, 1, 5, "2026-12-09")
        assertEquals(ReadingStatistics(totalBooksStarted = 1, totalBooksCompleted = 1), stats(1))
        assertEquals(ReadingStatistics(totalReadingSeconds = 60, totalReadingSessions = 1,
            totalWordsRead = 100, currentStreak = 1, longestStreak = 5, longestSessionSeconds = 60), stats(2))
    }

    @Test fun midnightNullAndReversedTimestamps() = runBlocking {
        session(1, 1, "2026-12-08 23:59:00", "2026-12-09 00:01:00", 10)
        session(1, 1, "2026-12-09 00:00:00", null, 20)
        session(1, 1, "2026-12-09 01:00:00", "2026-12-09 00:59:00", 30)
        assertEquals(ReadingStatistics(totalReadingSeconds = 120, totalReadingSessions = 3,
            totalWordsRead = 60, longestSessionSeconds = 120), stats(1))
    }

    @Test fun checkpointRetriesReplaceTotalsAndAreScopedToTheSessionOwnerAndBook() = runBlocking {
        val readingDao = db.readingDao()
        val sessionId = session(1, 1, "2026-12-09 00:00:00", null, 0)
        val endedAt = "2026-12-09 00:01:00"
        repeat(2) {
            assertEquals(1, readingDao.updateSessionCheckpoint(sessionId, 1, 1, endedAt, 80))
        }
        assertEquals(0, readingDao.updateSessionCheckpoint(sessionId, 2, 1, endedAt, 900))
        assertEquals(0, readingDao.updateSessionCheckpoint(sessionId, 1, 2, endedAt, 900))
        assertEquals(
            ReadingStatistics(totalReadingSeconds = 60, totalReadingSessions = 1,
                totalWordsRead = 80, longestSessionSeconds = 60),
            stats(1)
        )
    }

    @Test fun clearingProgressDoesNotEraseSessionsAndViewingDoesNotWrite() = runBlocking {
        progress(1, 1, 100.0)
        session(1, 1, "2026-12-09 00:00:00", "2026-12-09 00:01:00", 50)
        val before = db.readingDao().getSessionsForBook(1, 1)
        val saved = db.readingDao().getReadingProgress(1, 1)
        stats(1)
        assertEquals(saved, db.readingDao().getReadingProgress(1, 1))
        db.readingDao().deleteReadingProgress(1, 1)
        assertEquals(ReadingStatistics(totalReadingSeconds = 60, totalReadingSessions = 1,
            totalWordsRead = 50, longestSessionSeconds = 60), stats(1))
        assertEquals(before, db.readingDao().getSessionsForBook(1, 1))
    }
}

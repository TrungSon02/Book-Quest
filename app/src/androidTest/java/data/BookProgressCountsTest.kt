package data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import data.entity.ReadingProgressEntity
import data.entity.ReadingSessionEntity
import data.entity.UserEntity
import data.model.BookProgressCounts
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
class BookProgressCountsTest {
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

    private suspend fun save(user: Long, book: Long, percent: Double, page: Int = 0) {
        db.readingDao().saveReadingProgress(ReadingProgressEntity(
            userId = user, bookId = book, pageIndex = page, progressPercent = percent
        ))
    }

    private suspend fun counts(user: Long) = withTimeout(5_000L) {
        db.readingStatisticsDao().observeBookProgressCounts(user).first()
    }

    @Test
    fun emptyAccountHasZeroCounts() = runBlocking {
        assertEquals(BookProgressCounts(0, 0), counts(1))
    }

    // AC-partial: UC-006/AC-1
    @Test
    fun zeroPercentCountsAsStartedButOnlyExact100CountsAsCompleted() = runBlocking {
        save(1, 1, 0.0)
        save(1, 2, 99.999)
        save(1, 3, 100.0)
        assertEquals(BookProgressCounts(3, 1), counts(1))
    }

    @Test
    fun repeatedSavesDoNotDuplicateBooksAndLatestPositionIsPreserved() = runBlocking {
        save(1, 1, 20.0, 2)
        save(1, 1, 50.0, 5)
        save(1, 1, 100.0, 9)
        assertEquals(BookProgressCounts(1, 1), counts(1))
        assertEquals(9, db.readingDao().getReadingProgress(1, 1)?.pageIndex)
        save(1, 1, 50.0, 5)
        assertEquals(BookProgressCounts(1, 0), counts(1))
        assertEquals(5, db.readingDao().getReadingProgress(1, 1)?.pageIndex)
    }

    @Test
    fun usersAreIsolated() = runBlocking {
        save(1, 1, 100.0)
        save(2, 1, 30.0)
        save(2, 2, 100.0)
        assertEquals(BookProgressCounts(1, 1), counts(1))
        assertEquals(BookProgressCounts(2, 1), counts(2))
    }

    @Test
    fun sessionsAloneDoNotCountAsStartedAndClearingKeepsSessions() = runBlocking {
        repeat(2) {
            db.readingDao().insertReadingSession(ReadingSessionEntity(
                userId = 1, bookId = 1, startedAt = "2026-12-09 00:00:00",
                endedAt = "2026-12-09 00:01:00", wordsRead = 100
            ))
        }
        assertEquals(BookProgressCounts(0, 0), counts(1))
        save(1, 1, 100.0)
        assertEquals(BookProgressCounts(1, 1), counts(1))
        db.readingDao().deleteReadingProgress(1, 1)
        assertNull(db.readingDao().getReadingProgress(1, 1))
        assertEquals(BookProgressCounts(0, 0), counts(1))
        val sessions = db.readingDao().getSessionsForBook(1, 1)
        assertEquals(2, sessions.size)
        assertEquals(200, sessions.sumOf { it.wordsRead })
    }

    @Test
    fun reopeningAfterClearingCountsOneBookAgain() = runBlocking {
        save(1, 1, 100.0)
        db.readingDao().deleteReadingProgress(1, 1)
        save(1, 1, 10.0)
        assertEquals(BookProgressCounts(1, 0), counts(1))
    }
}

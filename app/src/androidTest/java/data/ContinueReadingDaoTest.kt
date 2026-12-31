package data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import data.entity.ReadingProgressEntity
import data.entity.UserEntity
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ContinueReadingDaoTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val name = "continue-${UUID.randomUUID()}.db"
    private val database = Room.databaseBuilder(context, AppDatabase::class.java, name)
        .createFromAsset("database/bookquest.db")
        .addMigrations(*SkinMigration.supported).build()

    @After fun close() {
        database.close()
        context.deleteDatabase(name)
    }

    // AC-partial: UC-005/AC-1, UC-005/AC-2, UC-005/AC-7, UC-005/AC-8
    @Test fun newestBookComesFirstAndClearingRemovesOnlyThatBook() = runBlocking {
        val id = database.userDao().insertUser(
            UserEntity(username = "c", email = "c@test.com", passwordHash = "x", englishLevel = "B1"))
        val dao = database.readingDao()
        dao.saveReadingProgress(ReadingProgressEntity(userId = id, bookId = 1, lastReadAt = "2026-01-01 00:00:00"))
        dao.saveReadingProgress(ReadingProgressEntity(userId = id, bookId = 2, lastReadAt = "2026-01-02 00:00:00"))
        assertEquals(listOf(2L, 1L), dao.observeReadingProgress(id).first().map { it.bookId })
        dao.deleteReadingProgress(id, 2)
        assertNull(dao.getReadingProgress(id, 2))
        assertEquals(listOf(1L), dao.observeReadingProgress(id).first().map { it.bookId })
    }
}

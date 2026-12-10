package data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import data.entity.DailyActivityEntity
import data.entity.UserEntity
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
class WeeklyActivityDaoTest {
    private lateinit var db: AppDatabase
    @Before fun setup() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext,
            AppDatabase::class.java).build()
        for (id in 1L..2L) {
            db.userDao().insertUser(UserEntity(id = id, username = "reader$id",
                email = "reader$id@example.test", passwordHash = "test-only", englishLevel = "B1",
                timezone = if (id == 1L) "Asia/Ho_Chi_Minh" else "UTC"))
        }
    }
    @After fun tearDown() { db.close() }
    private suspend fun days(user: Long): List<String> = withTimeout(5_000L) {
        db.readingStatisticsDao().observeQualifiedDays(user, "2026-12-07", "2026-12-14").first()
    }
    @Test fun emptyAndMissingUserAndTimezone() = runBlocking {
        assertEquals(emptyList<String>(), days(1))
        assertEquals("Asia/Ho_Chi_Minh", withTimeout(5_000) {
            db.readingStatisticsDao().observeActivityTimezone(1).first()
        })
        assertNull(withTimeout(5_000) { db.readingStatisticsDao().observeActivityTimezone(999).first() })
    }
    @Test fun datesAreScopedToUserAndHalfOpenWeek() = runBlocking {
        for (date in listOf("2026-12-06", "2026-12-07", "2026-12-09", "2026-12-13", "2026-12-14")) {
            db.rewardDao().insertDailyActivity(DailyActivityEntity(userId = 1, date = date))
        }
        db.rewardDao().insertDailyActivity(DailyActivityEntity(userId = 1, date = "2026-12-09"))
        db.rewardDao().insertDailyActivity(DailyActivityEntity(
            userId = 1, date = "2026-12-10", isCompleted = false
        ))
        db.rewardDao().insertDailyActivity(DailyActivityEntity(userId = 2, date = "2026-12-08"))
        assertEquals(listOf("2026-12-07", "2026-12-09", "2026-12-13"), days(1))
        assertEquals(listOf("2026-12-08"), days(2))
    }
    @Test fun viewingDoesNotClaimStreakOrGrantCoins() = runBlocking {
        val before = db.rewardDao().getStreakState(1)
        val coins = db.rewardDao().observeTransactions(1).first()
        days(1)
        assertEquals(before, db.rewardDao().getStreakState(1))
        assertEquals(coins, db.rewardDao().observeTransactions(1).first())
        assertEquals(emptyList<String>(), days(1))
    }
}

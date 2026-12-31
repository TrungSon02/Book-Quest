package data

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import data.entity.UserEntity
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HabitRepositoryTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
        .allowMainThreadQueries().build()

    @After fun close() = database.close()

    private suspend fun user(habit: Boolean = false) = database.userDao().insertUser(
        UserEntity(username = "t", email = "t@test.com", passwordHash = "x", englishLevel = "B1",
            habit21dEnabled = habit)
    )

    private val store = HabitDayStore(context)
    private val repository by lazy {
        HabitRepository(database.userDao(), database.habitDao(), database.rewardDao(), store) { block ->
            database.withTransaction { block() }
        }
    }
    private var id = 0L
    private val today: LocalDate get() = StreakRules.today("UTC")

    @Before fun setUp() = runBlocking {
        id = user(habit = true)
        store.clear(id)
    }

    private suspend fun progress() = database.habitDao().getProgress(id)!!

    // Makes the last completed day "daysAgo" days old
    private fun lastDone(daysAgo: Long) = store.setAnchor(id, today.minusDays(daysAgo))

    private suspend fun finishInitialStage() {
        repeat(7) {
            repository.onAppOpened(id)
            lastDone(1)
        }
    }

    // AC: UC-008/AC-2
    @Test fun openingTheAppCompletesAnInitialDayOnce() = runBlocking {
        repository.onAppOpened(id)
        assertEquals(2, progress().day)
        repository.onAppOpened(id)
        assertEquals(2, progress().day)
    }

    // AC: UC-008/AC-5, UC-008/AC-3
    @Test fun daySevenAdvancesAndReadingNeeds200Words() = runBlocking {
        finishInitialStage()
        assertEquals("READING", progress().stage)
        assertEquals(1, progress().day)
        repository.onWordsRead(id, 199)
        assertEquals(1, progress().day)
        repository.onWordsRead(id, 1)
        assertEquals(2, progress().day)
    }

    // AC: UC-008/AC-4, UC-008/AC-8
    @Test fun answersFinishTheNormalStageAndTheProgram() = runBlocking {
        finishInitialStage()
        repeat(7) {
            repository.onWordsRead(id, 200)
            lastDone(1)
        }
        assertEquals("NORMAL", progress().stage)
        repeat(7) {
            repository.onCorrectAnswer(id)
            lastDone(1)
        }
        assertEquals("COMPLETED", progress().status)
    }

    // AC: UC-008/AC-6
    @Test fun oneMissedDayKeepsTheDayAndTwoResetTheStage() = runBlocking {
        finishInitialStage()
        repository.onWordsRead(id, 200)
        lastDone(2)
        repository.onCorrectAnswer(id)
        assertEquals(2, progress().day)
        lastDone(3)
        repository.onCorrectAnswer(id)
        assertEquals("READING", progress().stage)
        assertEquals(1, progress().day)
    }

    // AC: UC-008/AC-7
    @Test fun fiveMissedDaysResetTheProgram() = runBlocking {
        finishInitialStage()
        lastDone(6)
        repository.onCorrectAnswer(id)
        assertEquals("INITIAL", progress().stage)
        assertEquals(1, progress().day)
    }

    // AC: UC-008/AC-9, UC-012/AC-11
    @Test fun turningTheModeOffAndOnStartsAgain() = runBlocking {
        repository.onAppOpened(id)
        database.preferenceDao().savePreferences(id, "B1", false, emptyList())
        assertNull(database.habitDao().getProgress(id))
        store.clear(id)
        assertTrue(database.preferenceDao().savePreferences(id, "B1", true, emptyList()))
        repository.onCorrectAnswer(id)
        assertEquals("INITIAL", progress().stage)
        assertEquals(1, progress().day)
    }
}

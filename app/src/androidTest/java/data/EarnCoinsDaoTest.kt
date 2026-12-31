package data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import data.entity.UserEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EarnCoinsDaoTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
        .allowMainThreadQueries().build()

    @After fun close() = database.close()

    private suspend fun user(habit: Boolean = false) = database.userDao().insertUser(
        UserEntity(username = "t", email = "t@test.com", passwordHash = "x", englishLevel = "B1",
            habit21dEnabled = habit)
    )

    private suspend fun balance(id: Long) = database.userDao().getUserById(id)!!.coinBalance
    private suspend fun history(id: Long) = database.rewardDao().observeTransactions(id).first()

    // AC: UC-009/AC-1, UC-009/AC-2, UC-009/AC-3, UC-013/AC-1
    @Test fun aCorrectAnswerPaysAndIsRecorded() = runBlocking {
        val id = user()
        database.rewardDao().rewardCorrectAnswer(id)
        assertEquals(CoinRules.QUESTION_REWARD, balance(id))
        assertEquals(CoinRules.QUESTION_REWARD, history(id).single().amount)
    }

    // AC-partial: UC-009/AC-7
    @Test fun aNewUserHasNoCoinsOrTransactions() = runBlocking {
        val id = user()
        assertEquals(0, balance(id))
        assertTrue(history(id).isEmpty())
    }

    // AC-partial: UC-009/AC-8
    @Test fun aFailedRewardChangesNothing() = runBlocking {
        val id = user()
        database.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_reward BEFORE INSERT ON coin_transactions BEGIN SELECT RAISE(ABORT,'test'); END")
        assertTrue(runCatching { database.rewardDao().rewardCorrectAnswer(id) }.isFailure)
        assertEquals(0, balance(id))
        assertTrue(history(id).isEmpty())
    }

    // AC: UC-013/AC-5
    @Test fun readingTheHistoryChangesNothing() = runBlocking {
        val id = user()
        database.rewardDao().earnCoins(id, 5, "test")
        val first = history(id)
        assertEquals(first, history(id))
        assertEquals(5, balance(id))
    }
}

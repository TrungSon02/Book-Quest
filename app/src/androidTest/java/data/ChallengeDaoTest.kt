package data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import data.dao.ChallengeDao
import data.dao.ChallengeReward
import data.entity.ReadingProgressEntity
import data.entity.UserEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.random.Random

@RunWith(AndroidJUnit4::class)
class ChallengeDaoTest {

    private lateinit var database: AppDatabase
    private lateinit var challengeDao: ChallengeDao
    private var userId = 0L

    private val today = "2026-12-10"
    private val random = Random(1)

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // A database that lives only in memory: your real app data is never touched
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        challengeDao = database.challengeDao()

        // The same four challenges as the real database
        database.openHelper.writableDatabase.execSQL(
            """
            INSERT INTO daily_challenges
                (challenge_id, challenge_name, description, requirement, reward_coins)
            VALUES
                (1, 'Answer 3 Questions Correctly', 'd', 3, 30),
                (2, 'Continue Reading', 'd', 1, 20),
                (3, 'Complete a 15-Minute Reading Session', 'd', 900, 40),
                (4, 'Read at Least 500 Words', 'd', 500, 30)
            """.trimIndent()
        )

        userId = runBlocking {
            database.userDao().insertUser(
                UserEntity(
                    username = "tester",
                    email = "tester@test.com",
                    passwordHash = "x",
                    englishLevel = "B1"
                )
            )
        }
    }

    @After
    fun tearDown() {
        database.close()
    }

    // ----- helpers -----

    // Gives the user a specific challenge for today, instead of a random one
    private fun forceChallenge(challengeId: Long, progress: Int = 0) {
        val db = database.openHelper.writableDatabase
        db.execSQL("DELETE FROM user_daily_challenges")
        db.execSQL(
            """
            INSERT INTO user_daily_challenges
                (user_id, challenge_id, assigned_date, progress, is_completed)
            VALUES ($userId, $challengeId, '$today', $progress, 0)
            """.trimIndent()
        )
    }

    private fun number(sql: String): Int {
        return database.openHelper.readableDatabase.query(sql).use { cursor ->
            cursor.moveToFirst()
            cursor.getInt(0)
        }
    }

    private fun coinBalance() = number("SELECT coin_balance FROM users WHERE user_id = $userId")

    private fun transactionCount() = number("SELECT COUNT(*) FROM coin_transactions")

    private suspend fun record(
        type: ChallengeType,
        amount: Int,
        keepBest: Boolean = false
    ): ChallengeReward? {
        return challengeDao.recordProgress(userId, today, type, amount, keepBest, random)
    }

    // ----- AC-1, AC-10: one challenge per date -----

    // AC: UC-014/AC-1, UC-014/AC-10
    @Test
    fun assignsExactlyOneChallengePerDate() = runBlocking {
        val first = challengeDao.assignIfMissing(userId, today, random)
        val second = challengeDao.assignIfMissing(userId, today, random)

        assertNotNull(first)
        assertNull(second)
        assertEquals(1, challengeDao.countAssignments(userId, today))
    }

    // ----- AC-9: a new date gets a new challenge -----

    // AC-partial: UC-014/AC-9
    @Test
    fun aNewDateGetsANewChallenge() = runBlocking {
        challengeDao.assignIfMissing(userId, "2026-12-10", random)
        val next = challengeDao.assignIfMissing(userId, "2026-12-11", random)

        assertNotNull(next)
        assertEquals(1, challengeDao.countAssignments(userId, "2026-12-11"))
    }

    // AC: UC-014/AC-9
    @Test
    fun anUnfinishedChallengeExpiresWithoutReward() = runBlocking {
        forceChallenge(1, progress = 2)
        challengeDao.assignIfMissing(userId, "2026-12-11", random)

        assertEquals(0, coinBalance())
        assertEquals(0, transactionCount())
        assertEquals(1, challengeDao.countAssignments(userId, "2026-12-11"))
    }

    // ----- AC-3, AC-7: answers count, then the reward is paid -----

    // AC: UC-014/AC-3, UC-014/AC-7
    @Test
    fun threeCorrectAnswersCompleteTheChallengeAndPay() = runBlocking {
        forceChallenge(1)

        assertNull(record(ChallengeType.ANSWER_QUESTIONS, 1))
        assertNull(record(ChallengeType.ANSWER_QUESTIONS, 1))
        assertEquals(0, coinBalance())

        val reward = record(ChallengeType.ANSWER_QUESTIONS, 1)

        assertEquals(30, reward?.coins)
        assertEquals(30, coinBalance())
        assertEquals(1, transactionCount())
        assertTrue(challengeDao.getToday(userId, today)!!.assignment.isCompleted)
    }

    // ----- AC-8: no double payment -----

    // AC: UC-014/AC-8
    @Test
    fun aCompletedChallengeCannotBePaidTwice() = runBlocking {
        forceChallenge(1, progress = 2)
        assertNotNull(record(ChallengeType.ANSWER_QUESTIONS, 1))

        // The same kind of event again, after completion
        assertNull(record(ChallengeType.ANSWER_QUESTIONS, 1))
        assertNull(record(ChallengeType.ANSWER_QUESTIONS, 5))

        assertEquals(30, coinBalance())
        assertEquals(1, transactionCount())
    }

    // ----- only the matching challenge counts -----

    // AC-partial: UC-014/AC-3
    @Test
    fun aDifferentChallengeTypeIsIgnored() = runBlocking {
        forceChallenge(4)

        assertNull(record(ChallengeType.ANSWER_QUESTIONS, 1))

        assertEquals(0, challengeDao.getToday(userId, today)!!.assignment.progress)
        assertEquals(0, coinBalance())
    }

    // ----- AC-5: sessions are not combined -----

    // AC-partial: UC-014/AC-5
    @Test
    fun shortSessionsAreNotAddedTogether() = runBlocking {
        forceChallenge(3)

        assertNull(record(ChallengeType.LONG_SESSION, 600, keepBest = true))
        assertNull(record(ChallengeType.LONG_SESSION, 600, keepBest = true))
        assertNull(record(ChallengeType.LONG_SESSION, 300, keepBest = true))

        // The longest session so far, not the total
        assertEquals(600, challengeDao.getToday(userId, today)!!.assignment.progress)
        assertEquals(0, coinBalance())

        val reward = record(ChallengeType.LONG_SESSION, 900, keepBest = true)

        assertEquals(40, reward?.coins)
        assertEquals(40, coinBalance())
    }

    // ----- AC-6: words add up and stop at the target -----

    // AC: UC-014/AC-6
    // AC-partial: UC-014/AC-7
    @Test
    fun wordsAddUpAcrossPages() = runBlocking {
        forceChallenge(4)

        assertNull(record(ChallengeType.READ_WORDS, 300))
        assertNull(record(ChallengeType.READ_WORDS, 150))
        assertEquals(450, challengeDao.getToday(userId, today)!!.assignment.progress)

        val reward = record(ChallengeType.READ_WORDS, 100)

        assertEquals(30, reward?.coins)
        assertEquals(500, challengeDao.getToday(userId, today)!!.assignment.progress)
    }

    // ----- AC-4: only a previously started book counts -----

    // AC: UC-014/AC-4
    @Test
    fun continueReadingNeedsAStartedBook() = runBlocking {
        database.openHelper.writableDatabase.execSQL(
            """
            INSERT INTO books (book_id, author_name, title, description, english_level,
                               word_count, cover_image_url, publication_date, created_at)
            VALUES (1, 'a', 't', 'd', 'B1', 100, 'c', '2020-01-01', '2026-01-01 00:00:00')
            """.trimIndent()
        )
        forceChallenge(2)

        // A book with no saved progress does not count
        assertNull(challengeDao.recordContinueReading(userId, today, 1L, random))
        assertEquals(0, coinBalance())

        database.readingDao().saveReadingProgress(
            ReadingProgressEntity(userId = userId, bookId = 1L, progressPercent = 5.0)
        )

        // The same book, now with progress, completes it
        val reward = challengeDao.recordContinueReading(userId, today, 1L, random)

        assertEquals(20, reward?.coins)
        assertEquals(20, coinBalance())
    }

    // ----- AC-11: a failed payment changes nothing -----

    // AC-partial: UC-014/AC-11
    @Test
    fun aFailedPaymentRollsEverythingBack() = runBlocking {
        forceChallenge(1, progress = 2)

        // Break the payment step on purpose
        database.openHelper.writableDatabase.execSQL("DROP TABLE coin_transactions")

        var failed = false
        try {
            record(ChallengeType.ANSWER_QUESTIONS, 1)
        } catch (error: Exception) {
            failed = true
        }

        assertTrue(failed)

        // The challenge is still not completed, and nothing was paid
        val today = challengeDao.getToday(userId, today)!!.assignment
        assertFalse(today.isCompleted)
        assertEquals(2, today.progress)
        assertEquals(0, coinBalance())
    }
}
package data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import data.dao.BookPurchaseDao
import data.entity.UserEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BookPurchaseDaoTest {

    private lateinit var database: AppDatabase
    private lateinit var purchaseDao: BookPurchaseDao
    private var userId = 0L

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        purchaseDao = database.bookPurchaseDao()

        database.openHelper.writableDatabase.execSQL(
            """
            INSERT INTO books
                (book_id, author_name, title, description, english_level, word_count, cover_image_url, publication_date, price)
            VALUES
                (1, 'Free Author', 'Free Book', 'Desc', 'B1', 10000, 'cover1.jpg', '2020', 0),
                (2, 'Popular Author', 'Popular Hit', 'Desc', 'B2', 80000, 'cover2.jpg', '2021', 150)
            """.trimIndent()
        )

        userId = runBlocking {
            database.userDao().insertUser(
                UserEntity(
                    username = "buyer",
                    email = "buyer@bookquest.app",
                    passwordHash = "hash",
                    englishLevel = "B2",
                    coinBalance = 200
                )
            )
        }
    }

    @After
    fun tearDown() {
        database.close()
    }

    // AC: UC-010/AC-2
    @Test
    fun uc010_ac2_purchaseBookDeductsCoinsUnlocksBookAndLogsNegativeTransaction() = runBlocking {
        val result = purchaseDao.purchaseBook(userId, 2L)

        assertTrue(result is BookPurchaseResult.Success)
        val success = result as BookPurchaseResult.Success
        assertEquals(2L, success.bookId)
        assertEquals("Popular Hit", success.bookTitle)
        assertEquals(150, success.pricePaid)
        assertEquals(50, success.newBalance)

        assertEquals(50, purchaseDao.getCoinBalance(userId))
        assertTrue(purchaseDao.isBookUnlocked(userId, 2L))
        assertEquals(listOf(2L), purchaseDao.observeUnlockedBookIds(userId).first())

        val transactions = database.rewardDao().observeTransactions(userId).first()
        assertEquals(1, transactions.size)
        assertEquals(-150, transactions[0].amount)
        assertEquals("Purchased book: Popular Hit", transactions[0].description)
    }

    // AC-partial: UC-010/AC-13
    @Test
    fun uc010_ac13_insufficientCoinsDoesNotDeductOrUnlockOrLogTransaction() = runBlocking {
        // Deduct to leave only 100 coins
        database.openHelper.writableDatabase.execSQL(
            "UPDATE users SET coin_balance = 100 WHERE user_id = $userId"
        )

        val result = purchaseDao.purchaseBook(userId, 2L)

        assertTrue(result is BookPurchaseResult.InsufficientCoins)
        assertEquals(100, purchaseDao.getCoinBalance(userId))
        assertFalse(purchaseDao.isBookUnlocked(userId, 2L))
        assertTrue(database.rewardDao().observeTransactions(userId).first().isEmpty())
    }

    // AC: UC-010/AC-14
    @Test
    fun uc010_ac14_duplicatePurchaseDoesNotDeductCoinsAgain() = runBlocking {
        val first = purchaseDao.purchaseBook(userId, 2L)
        assertTrue(first is BookPurchaseResult.Success)
        assertEquals(50, purchaseDao.getCoinBalance(userId))

        // Give extra coins and attempt duplicate purchase
        database.rewardDao().addToBalance(userId, 300)
        val second = purchaseDao.purchaseBook(userId, 2L)

        assertTrue(second is BookPurchaseResult.AlreadyOwned)
        assertEquals(350, purchaseDao.getCoinBalance(userId))
        assertEquals(1, database.rewardDao().observeTransactions(userId).first().size)
    }

    @Test
    fun freeBookReturnsFreeBookWithoutSpendingCoins() = runBlocking {
        val result = purchaseDao.purchaseBook(userId, 1L)

        assertTrue(result is BookPurchaseResult.FreeBook)
        assertEquals(200, purchaseDao.getCoinBalance(userId))
        assertTrue(database.rewardDao().observeTransactions(userId).first().isEmpty())
    }
}

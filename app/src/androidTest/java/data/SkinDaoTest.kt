package data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import data.dao.PurchaseResult
import data.entity.UserEntity
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class SkinDaoTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val name = "skin-test-${UUID.randomUUID()}.db"
    private val path = context.getDatabasePath(name)
    private var handle: AppDatabase? = null

    private fun open(): AppDatabase {
        if (!path.exists()) {
            path.parentFile!!.mkdirs()
            context.assets.open("database/bookquest.db").use { src ->
                path.outputStream().use { src.copyTo(it) }
            }
        }
        return Room.databaseBuilder(context, AppDatabase::class.java, name)
            .addMigrations(SkinMigration(8), SkinMigration(9)).build().also { handle = it }
    }

    @After fun cleanup() {
        handle?.close()
        context.deleteDatabase(name)
    }

    private suspend fun AppDatabase.user(coins: Int): Long {
        val n = UUID.randomUUID().toString()
        val id = userDao().insertUser(UserEntity(username = n, email = "$n@example.org",
            passwordHash = "test", englishLevel = "B1", coinBalance = coins))
        skinDao().ensureDefault(id)
        return id
    }

    private fun AppDatabase.count(user: Long) = openHelper.readableDatabase.query(
        "SELECT count(*) FROM coin_transactions WHERE user_id = $user"
    ).use { it.moveToFirst(); it.getInt(0) }

    @Test fun parallelPurchaseChargesExactlyOnceAndRestoresPerAccount() = runBlocking {
        val db = open()
        val a = db.user(100)
        val b = db.user(60)
        val dao = db.skinDao()
        assertEquals(5, dao.observeSkins(a).first().size)
        assertEquals(PurchaseResult.PRICE_CHANGED, dao.purchase(a, 2, 1))
        assertEquals(PurchaseResult.INSUFFICIENT, dao.purchase(b, 2, 100))
        assertTrue(runCatching { dao.equip(b, 2) }.isFailure)
        assertEquals(0, db.count(b))
        val results = List(2) { async { dao.purchase(a, 2, 100) } }.awaitAll()
        assertEquals(setOf(PurchaseResult.UNLOCKED, PurchaseResult.OWNED), results.toSet())
        assertEquals(0, db.userDao().getUserById(a)!!.coinBalance)
        assertEquals(1, db.count(a))
        db.openHelper.readableDatabase.query(
            "SELECT amount, description, transaction_at FROM coin_transactions WHERE user_id = $a"
        ).use {
            assertTrue(it.moveToFirst())
            assertEquals(-100, it.getInt(0))
            assertTrue(it.getString(1).contains("Forest"))
            assertTrue(it.getString(2).isNotBlank())
        }
        assertEquals("skin_default", dao.observeActive(a).first())
        dao.equip(a, 2)
        db.close()
        val reopened = open().skinDao()
        reopened.ensureDefault(a)
        assertEquals("skin_forest", reopened.observeActive(a).first())
        assertEquals(1, reopened.observeSkins(a).first().count { it.active })
        assertEquals("skin_default", reopened.observeActive(b).first())
    }

    @Test fun failedWritesRollbackAndCanBeRetried() = runBlocking {
        val db = open()
        val id = db.user(350)
        val dao = db.skinDao()
        val sql = db.openHelper.writableDatabase
        sql.execSQL("CREATE TRIGGER fail_buy BEFORE INSERT ON coin_transactions BEGIN SELECT RAISE(ABORT,'test'); END")
        assertTrue(runCatching { dao.purchase(id, 4, 200) }.isFailure)
        assertEquals(350, db.userDao().getUserById(id)!!.coinBalance)
        assertFalse(dao.observeSkins(id).first().single { it.id == 4L }.owned)
        assertEquals(0, db.count(id))
        sql.execSQL("DROP TRIGGER fail_buy")
        assertEquals(PurchaseResult.UNLOCKED, dao.purchase(id, 4, 200))
        sql.execSQL("CREATE TRIGGER fail_apply BEFORE UPDATE ON user_app_skins WHEN NEW.skin_id = 4 BEGIN SELECT RAISE(ABORT,'test'); END")
        assertTrue(runCatching { dao.equip(id, 4) }.isFailure)
        assertEquals("skin_default", dao.observeActive(id).first())
        sql.execSQL("DROP TRIGGER fail_apply")
        dao.equip(id, 4)
        assertEquals("skin_sakura", dao.observeActive(id).first())
        assertEquals(150, db.userDao().getUserById(id)!!.coinBalance)
    }

    private fun verifyUpgrade(table: String, column: String) {
        path.parentFile!!.mkdirs()
        context.assets.open("database/bookquest.db").use { src ->
            path.outputStream().use { src.copyTo(it) }
        }
        SQLiteDatabase.openDatabase(path.path, null, SQLiteDatabase.OPEN_READWRITE).use {
            it.execSQL("INSERT INTO users(username,email,password_hash,english_level,timezone,account_role,coin_balance) VALUES ('upgrade','up@example.org','x','B1','UTC','learner',321)")
            it.execSQL("ALTER TABLE $table ADD COLUMN $column INTEGER NOT NULL DEFAULT 0")
            it.execSQL("UPDATE $table SET $column = 7")
            it.version = 9
        }
        val sql = open().openHelper.readableDatabase
        sql.query("SELECT $column FROM $table LIMIT 1").use {
            assertTrue(it.moveToFirst())
            assertEquals(7, it.getInt(0))
        }
        sql.query("SELECT coin_balance FROM users JOIN user_app_skins USING(user_id) WHERE username='upgrade' AND is_active=1").use {
            assertTrue(it.moveToFirst())
            assertEquals(321, it.getInt(0))
        }
    }

    @Test fun preservesStreakSaverBuild() = verifyUpgrade("users", "streak_savers")
    @Test fun preservesBookPriceBuild() = verifyUpgrade("books", "price")
}

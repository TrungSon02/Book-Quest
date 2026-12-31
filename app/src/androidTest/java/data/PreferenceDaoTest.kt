package data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import data.entity.UserEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PreferenceDaoTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
        .allowMainThreadQueries().build()

    @After fun close() = database.close()

    private suspend fun user(habit: Boolean = false) = database.userDao().insertUser(
        UserEntity(username = "t", email = "t@test.com", passwordHash = "x", englishLevel = "B1",
            habit21dEnabled = habit)
    )

    // AC-partial: UC-002/AC-3, UC-002/AC-4, UC-012/AC-8
    @Test fun savingPreferencesReplacesTheOldOnes() = runBlocking {
        database.openHelper.writableDatabase.execSQL(
            "INSERT INTO genres(genre_id, genre_name) VALUES (1,'A'), (2,'B')")
        val id = user()
        database.preferenceDao().savePreferences(id, "A2", false, listOf(1L))
        database.preferenceDao().savePreferences(id, "C1", false, listOf(2L))
        assertEquals("C1", database.userDao().getUserById(id)!!.englishLevel)
        val genres = database.openHelper.readableDatabase
            .query("SELECT genre_id FROM user_genres WHERE user_id = $id")
        genres.use {
            assertEquals(1, it.count)
            it.moveToFirst()
            assertEquals(2, it.getInt(0))
        }
    }
}

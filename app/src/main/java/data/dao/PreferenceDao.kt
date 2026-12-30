package data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import data.entity.GenreEntity
import data.entity.UserEntity
import data.entity.UserGenreCrossRef
import kotlinx.coroutines.flow.Flow

@Dao
interface PreferenceDao {
    //GET ALL GENRES (with ids, BookDao.getGenreNames only gives the names)
    @Query("SELECT * FROM genres ORDER BY genre_name")
    fun getGenres(): Flow<List<GenreEntity>>

    //LOAD SAVED PREFERENCES (pre-fills the page when the user edits them later)
    @Query("SELECT * FROM users WHERE user_id = :userId LIMIT 1")
    suspend fun getUser(userId: Long): UserEntity?

    @Query("SELECT genre_id FROM user_genres WHERE user_id = :userId")
    suspend fun getUserGenreIds(userId: Long): List<Long>

    //SAVE PREFERENCES
    @Query(
        """
    UPDATE users
    SET english_level = :level,
        habit_21d_enabled = :habitMode
    WHERE user_id = :userId
    """
    )
    suspend fun updatePreferences(userId: Long, level: String, habitMode: Boolean)

    @Query("DELETE FROM user_genres WHERE user_id = :userId")
    suspend fun clearUserGenres(userId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUserGenres(refs: List<UserGenreCrossRef>)

    @Query("DELETE FROM habit_program_progress WHERE user_id = :userId")
    suspend fun deleteHabitProgress(userId: Long)

    // Returns true if the 21-Day Mode switch changed
    @Transaction
    suspend fun savePreferences(
        userId: Long,
        level: String,
        habitMode: Boolean,
        genreIds: List<Long>
    ): Boolean {
        val habitChanged = getUser(userId)?.habit21dEnabled != habitMode
        // Off discards the program; back on must start from Day 1, not from an old row
        if (habitChanged) deleteHabitProgress(userId)

        updatePreferences(userId, level, habitMode)
        clearUserGenres(userId)
        insertUserGenres(genreIds.map { genreId -> UserGenreCrossRef(userId, genreId) })
        return habitChanged
    }

}
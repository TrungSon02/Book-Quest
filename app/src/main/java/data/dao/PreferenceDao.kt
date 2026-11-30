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
        habit_mode_enabled = :habitMode,
        preferences_completed = 1
    WHERE user_id = :userId
    """
    )
    suspend fun updatePreferences(userId: Long, level: String, habitMode: Boolean)

    @Query("DELETE FROM user_genres WHERE user_id = :userId")
    suspend fun clearUserGenres(userId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUserGenres(refs: List<UserGenreCrossRef>)

    @Transaction
    suspend fun savePreferences(
        userId: Long,
        level: String,
        habitMode: Boolean,
        genreIds: List<Long>
    ) {
        updatePreferences(userId, level, habitMode)
        clearUserGenres(userId)
        insertUserGenres(genreIds.map { genreId -> UserGenreCrossRef(userId, genreId) })
    }

}
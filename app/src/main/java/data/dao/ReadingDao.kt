package data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import data.entity.ReadingProgressEntity
import data.entity.ReadingProgressWithBook
import data.entity.ReadingSessionEntity
import data.entity.UserLibraryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ReadingDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertLibraryEntry(entry: UserLibraryEntity): Long

    @Update
    suspend fun updateLibraryEntry(entry: UserLibraryEntity)

    @Query("SELECT * FROM user_library WHERE user_id = :userId AND book_id = :bookId LIMIT 1")
    suspend fun getLibraryEntry(userId: Long, bookId: Long): UserLibraryEntity?

    @Query("SELECT * FROM user_library WHERE user_id = :userId ORDER BY added_at DESC")
    fun observeUserLibrary(userId: Long): Flow<List<UserLibraryEntity>>

    @Query("SELECT * FROM user_library WHERE user_id = :userId AND is_favorite = 1 ORDER BY added_at DESC")
    fun observeFavoriteBooks(userId: Long): Flow<List<UserLibraryEntity>>

    @Transaction
    suspend fun upsertLibraryEntry(entry: UserLibraryEntity): Long {
        val existing = getLibraryEntry(entry.userId, entry.bookId)
        return if (existing == null) {
            insertLibraryEntry(entry)
        } else {
            updateLibraryEntry(entry.copy(id = existing.id))
            existing.id ?: 0L
        }
    }

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertReadingSession(session: ReadingSessionEntity): Long

    @Update
    suspend fun updateReadingSession(session: ReadingSessionEntity)

    // Persist the cumulative snapshot from the serial session tracker.
    @Query("""
        UPDATE reading_sessions
        SET ended_at = :endedAt, words_read = :wordsRead
        WHERE session_id = :sessionId AND user_id = :userId AND book_id = :bookId
    """)
    suspend fun updateSessionCheckpoint(
        sessionId: Long,
        userId: Long,
        bookId: Long,
        endedAt: String,
        wordsRead: Int
    ): Int

    @Query("SELECT * FROM reading_sessions WHERE user_id = :userId AND book_id = :bookId ORDER BY started_at DESC")
    suspend fun getSessionsForBook(userId: Long, bookId: Long): List<ReadingSessionEntity>


    // UC-003: deduplicate meaningful activity by book, scoped to the active user.
    // Chapter completion alone does not imply that an entire book is completed.
    @Query("""
    SELECT book_id FROM reading_sessions
    WHERE user_id = :userId
    AND (words_read > 0
       OR CAST(strftime('%s', ended_at) AS INTEGER)
        - CAST(strftime('%s', started_at) AS INTEGER) > 0)
    UNION
    SELECT book_id FROM reading_progress
    WHERE user_id = :userId
      AND (chapter_index > 0 OR page_index > 0 OR progress_percent > 0)
    ORDER BY book_id
""")
    fun observeActiveReadingBookIds(userId: Long): Flow<List<Long>>

    // ----- Reading progress (UC-005): one row per user and book -----

    // Saves the position. The unique (user_id, book_id) index means REPLACE swaps the
// old row for the new one, so a book never has more than one progress row.
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveReadingProgress(progress: ReadingProgressEntity)

    // The saved position of one book, or null if it was never read (or was cleared)
    @Query("SELECT * FROM reading_progress WHERE user_id = :userId AND book_id = :bookId LIMIT 1")
    suspend fun getReadingProgress(userId: Long, bookId: Long): ReadingProgressEntity?

    // All saved positions, most recently read first (for the Continue Your Quest section)
    @Query("SELECT * FROM reading_progress WHERE user_id = :userId ORDER BY last_read_at DESC")
    fun observeReadingProgress(userId: Long): Flow<List<ReadingProgressEntity>>

    // Clears the saved position of one book
    @Query("DELETE FROM reading_progress WHERE user_id = :userId AND book_id = :bookId")
    suspend fun deleteReadingProgress(userId: Long, bookId: Long)

    // Saved positions together with their books, most recently read first
    @Transaction
    @Query("""
    SELECT * FROM reading_progress
    WHERE user_id = :userId
    ORDER BY last_read_at DESC, progress_id DESC
""")
    fun observeContinueReading(userId: Long): Flow<List<ReadingProgressWithBook>>
}

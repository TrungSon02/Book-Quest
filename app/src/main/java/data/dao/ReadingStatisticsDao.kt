package data.dao

import androidx.room.Dao
import androidx.room.Query
import data.model.BookProgressCounts
import data.model.ReadingStatistics
import kotlinx.coroutines.flow.Flow

@Dao
interface ReadingStatisticsDao {
    /** BR-004 rules 1 and 2: count saved progress, not reading sessions.
     * A zero-percent saved record still counts as started. Completion means 100%.
     * These are current-record counts: deleting progress or moving backwards can
     * reduce them. Permanent achievement history needs a separate team decision.
     */
    @Query("""
        SELECT COUNT(DISTINCT book_id) AS totalBooksStarted,
               COUNT(DISTINCT CASE WHEN progress_percent = 100.0 THEN book_id END)
                   AS totalBooksCompleted
        FROM reading_progress
        WHERE user_id = :userId
    """)
    fun observeBookProgressCounts(userId: Long): Flow<BookProgressCounts>
    /** All eight metrics in one SQLite snapshot. The two independent aggregates
     * avoid multiplying progress rows by session rows. No rows for a missing user.
     * Use strftime rather than unixepoch for older Android SQLite versions.
     */
    @Query("""
        SELECT p.totalBooksStarted, p.totalBooksCompleted,
               s.totalReadingSeconds, s.totalReadingSessions, s.totalWordsRead,
               u.current_reading_streak AS currentStreak,
               u.longest_streak AS longestStreak,
               s.longestSessionSeconds
        FROM users AS u
        CROSS JOIN (
            SELECT COUNT(DISTINCT book_id) AS totalBooksStarted,
                   COUNT(DISTINCT CASE WHEN progress_percent = 100.0 THEN book_id END)
                       AS totalBooksCompleted
            FROM reading_progress WHERE user_id = :userId
        ) AS p
        CROSS JOIN (
            SELECT COUNT(*) AS totalReadingSessions,
                   COALESCE(SUM(sessionSeconds), 0) AS totalReadingSeconds,
                   COALESCE(SUM(words_read), 0) AS totalWordsRead,
                   COALESCE(MAX(sessionSeconds), 0) AS longestSessionSeconds
            FROM (
                SELECT words_read,
                       COALESCE(MAX(0, CAST(strftime('%s', ended_at) AS INTEGER)
                                      - CAST(strftime('%s', started_at) AS INTEGER)), 0)
                           AS sessionSeconds
                FROM reading_sessions WHERE user_id = :userId
            ) AS durations
        ) AS s
        WHERE u.user_id = :userId
    """)
    fun observeReadingStatistics(userId: Long): Flow<ReadingStatistics?>
    /** Timezone must come from the authenticated user's profile, not the device. */
    @Query("SELECT timezone FROM users WHERE user_id = :userId")
    fun observeActivityTimezone(userId: Long): Flow<String?>

    /** Only completed daily activity qualifies for the weekly calendar. */
    @Query("""
        SELECT activity_date FROM daily_activity
        WHERE user_id = :userId
          AND is_completed = 1
          AND activity_date >= :startDate AND activity_date < :endExclusive
        ORDER BY activity_date
    """)
    fun observeQualifiedDays(
        userId: Long, startDate: String, endExclusive: String
    ): Flow<List<String>>
}

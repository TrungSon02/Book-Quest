package data.model

/** Read-only UC-006 result. Duration fields are seconds, not milliseconds.
 * Long totals avoid 32-bit overflow across a long reading history.
 * Streak fields reflect the shared streak system's persisted state.
 */
data class ReadingStatistics(
    val totalBooksStarted: Long = 0L,
    val totalBooksCompleted: Long = 0L,
    val totalReadingSeconds: Long = 0L,
    val totalReadingSessions: Long = 0L,
    val totalWordsRead: Long = 0L,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val longestSessionSeconds: Long = 0L
)

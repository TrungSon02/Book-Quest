package data.model

/** Read-only UC-006 projection, not a Room entity or an additional table. */
data class BookProgressCounts(
    val totalBooksStarted: Long = 0L,
    val totalBooksCompleted: Long = 0L
)

package data

/** BR-004: 10 seconds per 100 words on screen, at least 3 seconds. Shared by AI questions and statistics. */
object ReadingTimeRules {
    fun minimumMillis(words: Int): Long = maxOf(3_000L, words.coerceAtLeast(0) * 100L)
}

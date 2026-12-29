package data

/** Statistics credit words by page length. Quiz timing is separate (ReadingQuizSession.READ_MILLIS). */
object ReadingTimeRules {
    fun minimumMillis(words: Int): Long = maxOf(3000L, words.coerceAtLeast(0) * 100L)
}

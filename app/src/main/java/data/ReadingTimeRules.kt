package data

/** Shared with the AI quiz system; both features use the same time requirement. */
object ReadingTimeRules {
    fun minimumMillis(words: Int): Long = maxOf(3000L, words.coerceAtLeast(0) * 100L)
}

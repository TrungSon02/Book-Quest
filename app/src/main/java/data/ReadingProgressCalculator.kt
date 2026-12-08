package data

// How much of a whole book has been read, as a percentage.
// Plain Kotlin with no Android code, so it can be unit tested.
object ReadingProgressCalculator {
    // chapterLengths: the number of characters in each chapter's text
    // chapterIndex:   the chapter the reader is in
    // readUpTo:       how many characters of that chapter have been read
    //                 (the END of the current page)
    fun percent(chapterLengths: List<Int>, chapterIndex: Int, readUpTo: Int): Double {
        val totalCharacters = chapterLengths.sum()
        if (totalCharacters <= 0) return 0.0

        val safeChapter = chapterIndex.coerceIn(0, chapterLengths.lastIndex)

        // Everything in the chapters before this one counts as read
        val charactersBefore = chapterLengths.take(safeChapter).sum()
        val charactersInChapter = readUpTo.coerceIn(0, chapterLengths[safeChapter])

        val percent = (charactersBefore + charactersInChapter) * 100.0 / totalCharacters
        return percent.coerceIn(0.0, 100.0)
    }
}
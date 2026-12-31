package data

import org.junit.Assert.assertEquals
import org.junit.Test

class ReadingProgressCalculatorTest {

    // Three chapters, 500 characters in total
    private val lengths = listOf(100, 300, 100)

    @Test
    fun startOfTheBookIsZero() {
        assertEquals(0.0, ReadingProgressCalculator.percent(lengths, 0, 0), 0.001)
    }

    @Test
    fun partWayThroughTheFirstChapter() {
        assertEquals(10.0, ReadingProgressCalculator.percent(lengths, 0, 50), 0.001)
    }

    @Test
    fun earlierChaptersCountAsRead() {
        // 100 (chapter 1) + 150 of chapter 2 = 250 of 500
        assertEquals(50.0, ReadingProgressCalculator.percent(lengths, 1, 150), 0.001)
    }

    // AC-partial: UC-006/AC-1
    @Test
    fun endOfTheLastChapterIsOneHundred() {
        assertEquals(100.0, ReadingProgressCalculator.percent(lengths, 2, 100), 0.001)
    }

    @Test
    fun readingMoreThanTheChapterHasIsLimitedToTheChapter() {
        // 100 + all 300 of chapter 2 = 400 of 500
        assertEquals(80.0, ReadingProgressCalculator.percent(lengths, 1, 9999), 0.001)
    }

    @Test
    fun aChapterNumberOutOfRangeUsesTheLastChapter() {
        // The last chapter, nothing read in it: 400 of 500
        assertEquals(80.0, ReadingProgressCalculator.percent(lengths, 5, 0), 0.001)
    }

    @Test
    fun aBookWithNoTextIsZero() {
        assertEquals(0.0, ReadingProgressCalculator.percent(emptyList(), 0, 0), 0.001)
    }
}
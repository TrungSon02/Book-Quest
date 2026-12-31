package data

import org.junit.Assert.assertEquals
import org.junit.Test

class PageReadingTrackerTest {
    // AC-partial: UC-007/AC-1
    @Test fun sharedTimeRule() {
        assertEquals(3000L, ReadingTimeRules.minimumMillis(10))
        assertEquals(3000L, ReadingTimeRules.minimumMillis(30))
        assertEquals(25000L, ReadingTimeRules.minimumMillis(250))
    }

    // AC-partial: UC-007/AC-1, UC-007/AC-11
    @Test fun creditOnceAndReread() {
        val credits = mutableListOf<Int>()
        val tracker = PageReadingTracker { credits.add(it) }
        tracker.select(0, 0, 0, 100, 100, 0)
        val first = tracker.resume(0)
        assertEquals(1L, tracker.remainingMillis(first, 9999))
        assertEquals(emptyList<Int>(), credits)
        assertEquals(null, tracker.remainingMillis(first, 10000))
        tracker.pause(first, 15000)
        tracker.select(0, 0, 0, 150, 150, 15000) // zoom: same visit
        val zoom = tracker.resume(15000)
        assertEquals(null, tracker.remainingMillis(zoom, 100000))
        tracker.select(1, 0, 150, 200, 50, 100000)
        val quick = tracker.resume(100000)
        tracker.pause(quick, 100500)
        tracker.select(2, 0, 0, 100, 100, 100500) // deliberate revisit
        val reread = tracker.resume(100500)
        tracker.pause(reread, 110500) // credit even on exit/final page
        assertEquals(listOf(100, 100), credits)
    }

    @Test fun backgroundAndRotationDoNotDuplicateOrInflateTime() {
        val credits = mutableListOf<Int>()
        val tracker = PageReadingTracker { credits.add(it) }
        tracker.select(0, 3, 0, 100, 100, 0)
        val first = tracker.resume(0)
        tracker.pause(first, 4000)
        tracker.select(0, 3, 0, 100, 100, 104000)
        val resumed = tracker.resume(104000)
        tracker.pause(first, 104100) // stale cancellation cannot pause current run
        assertEquals(6000L, tracker.remainingMillis(resumed, 104000))
        tracker.pause(resumed, 110000)
        tracker.select(0, 3, 0, 100, 100, 120000)
        assertEquals(null, tracker.remainingMillis(tracker.resume(120000), 130000))
        assertEquals(listOf(100), credits)
    }

    @Test fun reflowBeforeCreditAndEmptyPage() {
        val credits = mutableListOf<Int>()
        val tracker = PageReadingTracker { credits.add(it) }
        tracker.select(0, 0, 0, 100, 100, 0)
        tracker.resume(0)
        tracker.select(0, 0, 0, 50, 50, 4000)
        val run = tracker.resume(4000)
        assertEquals(5000L, tracker.remainingMillis(run, 4000))
        tracker.pause(run, 9000)
        tracker.select(1, 0, 50, 50, 0, 9000)
        assertEquals(null, tracker.remainingMillis(tracker.resume(9000), 99999))
        assertEquals(listOf(50), credits)
    }
}

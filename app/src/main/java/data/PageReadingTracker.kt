package data

/** Main-thread-owned state for a single reader visit. The clock is monotonic. */
internal class PageReadingTracker(private val onCredit: (Int) -> Unit) {
    private data class Page(val chapter: Int, val start: Int, val end: Int, val words: Int)
    private var visit: Int? = null
    private var page: Page? = null
    private var accrued = 0L
    private var credited = false
    private var runningSince: Long? = null
    private var generation = 0L

    /** Explicit navigation starts a fresh visit. Reflow is not navigation. */
    fun select(visitId: Int, chapter: Int, start: Int, end: Int, words: Int, now: Long) {
        val next = Page(chapter, start, end, words.coerceAtLeast(0))
        if (visit == visitId && page == next) return
        pauseCurrent(now)
        if (visit != visitId) {
            visit = visitId
            credited = false
        }
        // If layout changes before credit, measure the new slice from zero. If already
        // credited, resizing/rotation must not grant another credit for the same visit.
        accrued = 0L
        page = next
    }

    /** Returns a handle so an old effect cannot pause a newer timer. */
    fun resume(now: Long): Long {
        pauseCurrent(now)
        val handle = ++generation
        if (!credited && (page?.words ?: 0) > 0) runningSince = now
        return handle
    }

    /** Null means no more timing is necessary for this run. Credits at the threshold. */
    fun remainingMillis(handle: Long, now: Long): Long? {
        if (handle != generation || credited) return null
        val start = runningSince ?: return null
        val current = page ?: return null
        val remaining = ReadingTimeRules.minimumMillis(current.words) - accrued - (now - start).coerceAtLeast(0L)
        if (remaining > 0) return remaining
        credited = true
        runningSince = null
        onCredit(current.words)
        return null
    }

    fun pause(handle: Long, now: Long) {
        if (handle == generation) pauseCurrent(now)
    }

    fun pauseCurrent(now: Long) {
        val start = runningSince
        if (start != null) {
            remainingMillis(generation, now)
            if (!credited) accrued += (now - start).coerceAtLeast(0L)
        }
        runningSince = null
        generation++
    }
}

package data

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingSessionTrackerTest {
    private class FakeStore : ReadingSessionStore {
        val rows = linkedMapOf<Long, ReadingSessionSnapshot>()
        var updates = 0
        var failNextInsert = false
        var failNextCheckpoint = false
        val firstCheckpoint = CompletableDeferred<ReadingSessionSnapshot>()
        override suspend fun insert(snapshot: ReadingSessionSnapshot): Long {
            if (failNextInsert) { failNextInsert = false; error("simulated insert failure") }
            return (rows.size + 1L).also { rows[it] = snapshot }
        }
        override suspend fun checkpoint(id: Long, snapshot: ReadingSessionSnapshot) {
            if (failNextCheckpoint) { failNextCheckpoint = false; error("simulated checkpoint failure") }
            check(rows.containsKey(id)); rows[id] = snapshot; updates++
            firstCheckpoint.complete(snapshot)
        }
    }

    @Test fun rotationCheckpointsBackgroundAndReopening() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val store = FakeStore()
        var now = SessionClockSample(1_767_225_600_000L, 0L)
        val errors = mutableListOf<Throwable>()
        val tracker = ReadingSessionTracker(scope, store, { now }, { errors.add(it) })
        fun advance(ms: Long) { now = SessionClockSample(now.wallMillis + ms, now.elapsedMillis + ms) }
        try {
            tracker.start("visit-1", 1, 7)
            tracker.awaitIdle()
            assertEquals(1, store.rows.size)
            assertEquals(store.rows.getValue(1).startedAt, store.rows.getValue(1).endedAt)
            advance(300_000)
            tracker.checkpoint("visit-1")
            tracker.awaitIdle()
            assertEquals("2026-01-01 00:05:00", store.rows.getValue(1).endedAt)
            tracker.start("visit-1", 1, 7) // Rotation.
            advance(120_000) // Time in background.
            tracker.finish("visit-1")
            tracker.finish("visit-1") // Disposal after back: no duplicate update.
            tracker.awaitIdle()
            assertEquals(1, store.rows.size)
            assertEquals("2026-01-01 00:07:00", store.rows.getValue(1).endedAt)
            assertEquals(2, store.updates)
            tracker.start("visit-2", 2, 7)
            advance(10_000)
            tracker.finish("visit-2")
            tracker.awaitIdle()
            assertEquals(2, store.rows.size)
            assertEquals(2L, store.rows.getValue(2).userId)
            assertEquals("2026-01-01 00:07:00", store.rows.getValue(2).startedAt)
            assertEquals("2026-01-01 00:07:10", store.rows.getValue(2).endedAt)
            assertTrue(errors.isEmpty())
        } finally { scope.cancel() }
    }

    @Test fun failedInsertRetriesAndWallClockChangesDoNotChangeDuration() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val store = FakeStore().apply { failNextInsert = true }
        var now = SessionClockSample(1_767_225_600_000L, 1000L)
        val errors = mutableListOf<Throwable>()
        val tracker = ReadingSessionTracker(scope, store, { now }, { errors.add(it) })
        try {
            tracker.start("visit", 1, 1)
            tracker.awaitIdle()
            assertEquals(0, store.rows.size)
            now = SessionClockSample(now.wallMillis - 3_600_000, now.elapsedMillis + 60_000)
            tracker.checkpoint("visit")
            tracker.awaitIdle()
            assertEquals(1, store.rows.size)
            assertEquals("2026-01-01 00:00:00", store.rows.getValue(1).startedAt)
            assertEquals("2026-01-01 00:01:00", store.rows.getValue(1).endedAt)
            assertEquals(1, errors.size)
        } finally { scope.cancel() }
    }

    // AC-partial: UC-006/AC-1
    @Test fun periodicCheckpointRunsWithoutUserNavigation() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val store = FakeStore()
        val initial = SessionClockSample(1_767_225_600_000L, 0L)
        val calls = java.util.concurrent.atomic.AtomicInteger()
        val tracker = ReadingSessionTracker(scope, store, {
            if (calls.getAndIncrement() == 0) initial
            else SessionClockSample(initial.wallMillis + 300_000, 300_000)
        }, { error -> throw AssertionError(error) }, checkpointMillis = 20L)
        try {
            tracker.start("visit", 1, 7)
            val saved = withTimeout(5_000L) { store.firstCheckpoint.await() }
            assertEquals("2026-01-01 00:05:00", saved.endedAt)
            tracker.finish("visit")
            tracker.awaitIdle()
            assertEquals(1, store.rows.size)
        } finally { scope.cancel() }
    }

    // AC-partial: UC-006/AC-1
    @Test fun wordsArePersistedImmediatelyAndScopedToSession() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val store = FakeStore().apply { failNextInsert = true }
        var now = SessionClockSample(1_767_225_600_000L, 0L)
        val errors = mutableListOf<Throwable>()
        val tracker = ReadingSessionTracker(scope, store, { now }, { errors.add(it) })
        try {
            tracker.start("first", 1, 7)
            tracker.awaitIdle()
            now = SessionClockSample(now.wallMillis + 10000, 10000)
            tracker.recordWords("first", 100)
            tracker.awaitIdle()
            assertEquals(100, store.rows.getValue(1).wordsRead)
            tracker.recordWords("first", 100)
            tracker.recordWords("first", 0)
            tracker.recordWords("first", -10)
            tracker.checkpoint("first")
            tracker.finish("first")
            tracker.start("second", 2, 7)
            tracker.recordWords("first", 999)
            tracker.recordWords("second", 50)
            tracker.finish("second")
            tracker.awaitIdle()
            assertEquals(200, store.rows.getValue(1).wordsRead)
            assertEquals(50, store.rows.getValue(2).wordsRead)
            assertEquals(1, errors.size)
        } finally { scope.cancel() }
    }

    @Test fun finalWriteRetriesWithoutExtendingDurationOrDuplicatingWords() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val store = FakeStore()
        val errors = mutableListOf<Throwable>()
        var now = SessionClockSample(1_767_225_600_000L, 0L)
        val tracker = ReadingSessionTracker(scope, store, { now }, { errors.add(it) })
        try {
            tracker.start("first", 1, 7)
            tracker.awaitIdle()
            now = SessionClockSample(now.wallMillis + 20_000, 20_000)
            tracker.recordWords("first", 100)
            tracker.awaitIdle()
            store.failNextCheckpoint = true
            now = SessionClockSample(now.wallMillis + 10_000, 30_000)
            tracker.finish("first")
            now = SessionClockSample(now.wallMillis + 90_000, 120_000)
            tracker.start("second", 2, 7)
            withTimeout(5_000L) { tracker.awaitIdle() }
            assertEquals(2, store.rows.size)
            assertEquals("2026-01-01 00:00:30", store.rows.getValue(1).endedAt)
            assertEquals(100, store.rows.getValue(1).wordsRead)
            assertEquals(0, store.rows.getValue(2).wordsRead)
            assertEquals(1, errors.size)
        } finally { scope.cancel() }
    }
}

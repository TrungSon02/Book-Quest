package data

import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal data class SessionClockSample(val wallMillis: Long, val elapsedMillis: Long)

internal data class ReadingSessionSnapshot(
    val userId: Long,
    val bookId: Long,
    val startedAt: String,
    val endedAt: String,
    val wordsRead: Int
)

internal interface ReadingSessionStore {
    suspend fun insert(snapshot: ReadingSessionSnapshot): Long
    suspend fun checkpoint(id: Long, snapshot: ReadingSessionSnapshot)
}

/** One serial command queue per app process. Survives reader recomposition and rotation. */
internal class ReadingSessionTracker(
    private val scope: CoroutineScope,
    private val store: ReadingSessionStore,
    private val clock: () -> SessionClockSample,
    private val reportError: (Throwable) -> Unit,
    private val checkpointMillis: Long = 300_000L
) {
    init { require(checkpointMillis > 0) }

    private sealed interface Event {
        data class Start(val token: String, val userId: Long, val bookId: Long,
                         val time: SessionClockSample) : Event
        data class Words(val token: String, val count: Int, val time: SessionClockSample) : Event
        data class Save(val token: String, val time: SessionClockSample, val finish: Boolean) : Event
        data class Barrier(val done: CompletableDeferred<Unit>) : Event
    }

    private class Active(val start: Event.Start) {
        var id: Long? = null
        var wordsRead = 0
        var lastElapsed = start.time.elapsedMillis
        var timer: Job? = null
    }

    private val events = Channel<Event>(Channel.UNLIMITED)
    private var active: Active? = null // Accessed only by the command consumer.
    private val timestamp = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
        .withZone(ZoneOffset.UTC)

    init {
        scope.launch {
            for (event in events) {
                when (event) {
                    is Event.Start -> startInternal(event)
                    is Event.Words -> active?.takeIf { it.start.token == event.token }?.let { session ->
                        session.wordsRead = (session.wordsRead.toLong() + event.count)
                            .coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                        // Persist the cumulative value, not an increment: retrying a write
                        // cannot double-count a qualified page.
                        persist(session, event.time)
                    }
                    is Event.Save -> active?.takeIf { it.start.token == event.token }?.let { session ->
                        if (event.finish) {
                            session.timer?.cancel()
                            persistFinal(session, event.time)
                            active = null
                        } else {
                            persist(session, event.time)
                        }
                    }
                    is Event.Barrier -> event.done.complete(Unit)
                }
            }
        }
    }

    fun start(token: String, userId: Long, bookId: Long) {
        events.trySend(Event.Start(token, userId, bookId, clock()))
    }

    fun recordWords(token: String, count: Int) {
        if (count > 0) events.trySend(Event.Words(token, count, clock()))
    }

    fun checkpoint(token: String) {
        events.trySend(Event.Save(token, clock(), false))
    }

    fun finish(token: String) {
        events.trySend(Event.Save(token, clock(), true))
    }

    // Test synchronization: all previously submitted events have been handled.
    suspend fun awaitIdle() {
        val done = CompletableDeferred<Unit>()
        events.send(Event.Barrier(done))
        done.await()
    }

    private suspend fun startInternal(event: Event.Start) {
        if (active?.start?.token == event.token) return // Rotation, not a new visit.
        active?.let { previous ->
            previous.timer?.cancel()
            persistFinal(previous, event.time)
        }
        val session = Active(event)
        active = session
        persist(session, event.time)
        session.timer = scope.launch {
            while (true) {
                delay(checkpointMillis)
                checkpoint(event.token)
            }
        }
    }

    // Retry transient errors before discarding a closed session. Use the same exit
    // timestamp on every attempt, so retry latency never counts as reading time.
    // A permanent failure remains logged; this is not a durable offline retry queue.
    private suspend fun persistFinal(session: Active, time: SessionClockSample) {
        repeat(3) { attempt ->
            if (persist(session, time)) return
            if (attempt < 2) delay(250L * (attempt + 1))
        }
    }

    private suspend fun persist(session: Active, time: SessionClockSample): Boolean {
        // Monotonic elapsed time includes sleep/background time; wall-clock edits do not
        // create negative or inflated durations. Both stored timestamps stay consistent.
        session.lastElapsed = maxOf(session.lastElapsed, time.elapsedMillis)
        val seconds = ((session.lastElapsed - session.start.time.elapsedMillis)
            .coerceAtLeast(0L) / 1000L).coerceAtMost(Int.MAX_VALUE.toLong())
        val startEpochSeconds = Math.floorDiv(session.start.time.wallMillis, 1000L)
        val snapshot = ReadingSessionSnapshot(
            userId = session.start.userId,
            bookId = session.start.bookId,
            startedAt = timestamp.format(Instant.ofEpochSecond(startEpochSeconds)),
            endedAt = timestamp.format(Instant.ofEpochSecond(startEpochSeconds + seconds)),
            wordsRead = session.wordsRead
        )
        try {
            val id = session.id
            if (id == null) session.id = store.insert(snapshot)
            else store.checkpoint(id, snapshot)
            return true
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: Exception) {
            // A failed start/checkpoint can be retried by a later checkpoint or exit.
            reportError(error)
            return false
        }
    }
}

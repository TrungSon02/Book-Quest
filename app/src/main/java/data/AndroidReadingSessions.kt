package data

import android.content.Context
import android.os.SystemClock
import android.util.Log
import data.entity.ReadingSessionEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** App-process-owned persistence: a normal back navigation cannot cancel queued writes. */
internal object AndroidReadingSessions {
    @Volatile private var instance: ReadingSessionTracker? = null

    fun get(context: Context): ReadingSessionTracker = instance ?: synchronized(this) {
        instance ?: create(context.applicationContext).also { instance = it }
    }

    private fun create(context: Context): ReadingSessionTracker {
        val dao = AppDatabase.get(context).readingDao()
        val challengeHooks = ChallengeSessionHooks(AppDatabase.get(context).challengeDao())

        val store = object : ReadingSessionStore {
            override suspend fun insert(snapshot: ReadingSessionSnapshot): Long {
                val id = dao.insertReadingSession(ReadingSessionEntity(
                    userId = snapshot.userId,
                    bookId = snapshot.bookId,
                    startedAt = snapshot.startedAt,
                    endedAt = snapshot.endedAt,
                    wordsRead = snapshot.wordsRead
                ))

                // A new session has started: may complete "Continue Reading"
                challengeHooks.onSessionStarted(snapshot.userId, snapshot.bookId)
                return id
            }

            override suspend fun checkpoint(id: Long, snapshot: ReadingSessionSnapshot) {
                check(dao.updateSessionCheckpoint(
                    sessionId = id,
                    userId = snapshot.userId,
                    bookId = snapshot.bookId,
                    endedAt = snapshot.endedAt,
                    wordsRead = snapshot.wordsRead
                ) == 1) { "Reading session no longer exists" }

                // The session got longer: may complete "Complete a 15-Minute Reading Session"
                challengeHooks.onSessionSaved(snapshot)
            }
        }
        return ReadingSessionTracker(
            scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
            store = store,
            clock = { SessionClockSample(System.currentTimeMillis(), SystemClock.elapsedRealtime()) },
            reportError = { Log.e("ReadingSessionTracker", "Could not persist reading session", it) }
        )
    }
}

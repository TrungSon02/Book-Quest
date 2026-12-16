package data

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

sealed interface ChallengeEvent {
    data class Completed(val challengeName: String, val coins: Int) : ChallengeEvent
    data object Failed : ChallengeEvent
}

// A process-wide mailbox. The reading session code lives outside any screen,
// so it drops events here, and MainActivity turns them into banner messages.
object ChallengeEvents {

    private val mutableEvents = MutableSharedFlow<ChallengeEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<ChallengeEvent> = mutableEvents.asSharedFlow()

    fun send(event: ChallengeEvent) {
        mutableEvents.tryEmit(event)
    }
}
package com.xenostar.zapfast.core.bridge

import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatSummary
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.SyncState
import com.xenostar.zapfast.core.model.TypingEvent
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import uniffi.zapfast_ffi.FfiCommand

/**
 * The one owner of the core in the app (TRD §6.3, changes 004 and 006). `state` keeps the latest state, so a screen
 * that comes back shows it at once; `errors` carries the core's error messages.
 */
interface CoreBridge {
    val state: StateFlow<CoreState>
    val errors: SharedFlow<String>

    /** The history sync's state (change 007); back to its default when the core stops. */
    val sync: StateFlow<SyncState>

    /** The linked account's phone number, digits only, once the core knows it; never logged (PRD F-SEC-8). */
    val ownNumber: StateFlow<String?>

    /**
     * The listed chats by id (change 015), folded from the core's events since it started; null until its first list,
     * and again once it stops or the link becomes unlinked or logged out. Unordered: the repository orders them.
     */
    val chats: StateFlow<Map<ChatId, ChatSummary>?>

    /** Typing and recording starts and stops, as they come; not kept. */
    val typing: SharedFlow<TypingEvent>

    /** Queues a start on the bridge's lifecycle dispatcher; it starts the core if the state is `Stopped` then. */
    fun start()

    /** Sends a command, in order, without blocking the caller; when the core is not running, `errors` says so. */
    fun send(command: FfiCommand)

    /**
     * Stops the core on the lifecycle dispatcher, never on the main thread; starts and stops run one at a time, in
     * call order. True when stopped (state `Stopped`); false when it missed the deadline (state
     * `Failed("The core did not stop in time")`).
     */
    suspend fun stop(deadline: Duration = STOP_DEADLINE): Boolean

    companion object {
        val STOP_DEADLINE: Duration = 10.seconds
    }
}

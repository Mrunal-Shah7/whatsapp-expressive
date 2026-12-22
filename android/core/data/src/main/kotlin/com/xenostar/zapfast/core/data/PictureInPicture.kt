package com.xenostar.zapfast.core.data

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/** The playing video's picture-in-picture wishes: whether it plays, and its size for the window's proportions. */
data class PipParams(val playing: Boolean, val width: Int, val height: Int)

/**
 * Picture-in-picture between the player and the activity (change 019). The player says what it plays and asks to
 * enter; the activity enters, reports the mode, and passes on the window's play button and its closing.
 */
@Singleton
class PictureInPicture @Inject constructor() {
    private val mutableActive = MutableStateFlow(false)
    private val mutableParams = MutableStateFlow<PipParams?>(null)
    private val mutableEnter = signal()
    private val mutablePlayPause = signal()
    private val mutableClosed = signal()

    /** The app is in a picture-in-picture window. */
    val active: StateFlow<Boolean> = mutableActive.asStateFlow()

    /** The video that may go into the window; null when none is shown. */
    val params: StateFlow<PipParams?> = mutableParams.asStateFlow()
    val enterRequests: SharedFlow<Unit> = mutableEnter.asSharedFlow()
    val playPause: SharedFlow<Unit> = mutablePlayPause.asSharedFlow()

    /** The window was closed (not expanded back to full screen). */
    val closed: SharedFlow<Unit> = mutableClosed.asSharedFlow()

    fun setActive(active: Boolean) {
        mutableActive.value = active
    }

    fun request(params: PipParams?) {
        mutableParams.value = params
    }

    fun requestEnter() {
        mutableEnter.tryEmit(Unit)
    }

    fun onPlayPause() {
        mutablePlayPause.tryEmit(Unit)
    }

    fun onClosed() {
        mutableClosed.tryEmit(Unit)
    }

    private companion object {
        fun signal() = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    }
}

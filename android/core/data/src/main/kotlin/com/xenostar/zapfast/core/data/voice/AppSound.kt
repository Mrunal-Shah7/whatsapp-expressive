package com.xenostar.zapfast.core.data.voice

import com.xenostar.zapfast.core.model.MediaKey
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** What makes sound in ZapFast, or listens (change 029). */
sealed interface SoundOwner {
    data class Voice(val key: MediaKey) : SoundOwner

    data class Audio(val key: MediaKey) : SoundOwner

    /** An inline video. */
    data class Video(val key: MediaKey) : SoundOwner

    data object Recording : SoundOwner

    /** Listening back to a recording that is not sent yet. */
    data object Preview : SoundOwner
}

/** One sound at a time (spec 029, "Rules and edge cases"): each owner stops when another claims. */
@Singleton
class AppSound
@Inject
constructor() {
    private val mutableOwner = MutableStateFlow<SoundOwner?>(null)
    val owner: StateFlow<SoundOwner?> = mutableOwner.asStateFlow()

    fun claim(owner: SoundOwner) {
        mutableOwner.value = owner
    }

    /** [owner] is over; does nothing once another has claimed. */
    fun release(owner: SoundOwner) {
        mutableOwner.compareAndSet(owner, null)
    }
}

package com.xenostar.zapfast.core.data.voice

import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.MediaKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** AC-19 (spec 029): one sound at a time. */
class AppSoundTest {
    @Test
    fun theLastToClaimHasIt() {
        val sound = AppSound()
        val video = SoundOwner.Video(MediaKey(ChatId("c"), "v"))
        sound.claim(video)
        sound.claim(SoundOwner.Recording)
        sound.release(video)
        assertEquals("another's is not given back", SoundOwner.Recording, sound.owner.value)
        sound.release(SoundOwner.Recording)
        assertNull(sound.owner.value)
    }
}

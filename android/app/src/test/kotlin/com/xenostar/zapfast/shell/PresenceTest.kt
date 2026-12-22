package com.xenostar.zapfast.shell

import com.xenostar.zapfast.core.data.PictureInPicture
import com.xenostar.zapfast.core.testing.FakeChatRepository
import com.xenostar.zapfast.core.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

/** AC-8 (spec 019): the owner is online while the shell is on screen, not while only the small video window is. */
@OptIn(ExperimentalCoroutinesApi::class)
class PresenceTest {
    @get:Rule
    val main = MainDispatcherRule()

    @Test
    fun offlineInPictureInPicture() = runTest(main.dispatcher) {
        val chats = FakeChatRepository()
        val pip = PictureInPicture()
        val presence = PresenceViewModel(chats, pip)
        runCurrent()
        assertNull("says nothing before the shell shows", chats.online)
        presence.shown(true)
        runCurrent()
        assertEquals(true, chats.online)
        pip.setActive(true)
        runCurrent()
        assertEquals(false, chats.online)
        pip.setActive(false)
        runCurrent()
        assertEquals(true, chats.online)
        presence.shown(false)
        runCurrent()
        assertEquals(false, chats.online)
    }
}

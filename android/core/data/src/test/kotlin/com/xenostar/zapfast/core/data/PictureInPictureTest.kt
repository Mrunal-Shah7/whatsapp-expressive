package com.xenostar.zapfast.core.data

import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Plan 019: the player and the activity meet here. */
class PictureInPictureTest {
    @Test
    fun stateAndSignals() = runTest {
        val pip = PictureInPicture()
        pip.request(PipParams(playing = true, width = 1280, height = 720))
        pip.setActive(true)
        assertEquals(PipParams(true, 1280, 720), pip.params.value)
        assertTrue(pip.active.value)

        val heard = mutableListOf<String>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            pip.enterRequests.collect { heard += "enter" }
        }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { pip.playPause.collect { heard += "play" } }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { pip.closed.collect { heard += "closed" } }
        pip.requestEnter()
        pip.onPlayPause()
        pip.onClosed()
        assertEquals(listOf("enter", "play", "closed"), heard)
    }
}

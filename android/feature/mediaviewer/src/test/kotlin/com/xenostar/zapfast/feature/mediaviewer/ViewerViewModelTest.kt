package com.xenostar.zapfast.feature.mediaviewer

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.data.PictureInPicture
import com.xenostar.zapfast.core.data.VisibleChat
import com.xenostar.zapfast.core.data.media.Handover
import com.xenostar.zapfast.core.data.media.MediaGone
import com.xenostar.zapfast.core.model.AlbumItem
import com.xenostar.zapfast.core.model.Attachment
import com.xenostar.zapfast.core.model.DownloadState
import com.xenostar.zapfast.core.model.MediaKey
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.ViewerRequest
import com.xenostar.zapfast.core.testing.FakeConversationRepository
import com.xenostar.zapfast.core.testing.FakeMediaRepository
import com.xenostar.zapfast.core.testing.MainDispatcherRule
import com.xenostar.zapfast.core.testing.SampleConversations
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Spec 019, "Viewer": the opened item, its download, the chat shown while the viewer is, and closing when it goes. */
@RunWith(AndroidJUnit4::class)
class ViewerViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val conversations = FakeConversationRepository()
    private val media = FakeMediaRepository()
    private val visible = VisibleChat()
    private val pip = PictureInPicture()
    private val chat = SampleConversations.maya.id
    private val opened = mutableListOf<String>()
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private val photo = SampleConversations.mayaMessages[0].copy(
        id = "p1",
        fromMe = true,
        content = MessageContent.Media(
            MediaKind.Photo,
            Attachment("image/jpeg", 184_000L, 1600, 1200, null, null, null, null, null),
            "The view from last time"
        )
    )

    private fun album(id: String, timeMs: Long, video: Boolean = false) =
        AlbumItem(id, timeMs, video, null, null, "", false, null, 1080, 1920, null, 0L, "image/jpeg")

    private fun test(
        pages: Map<String?, List<AlbumItem>> = emptyMap(),
        block: suspend TestScope.(ViewerViewModel) -> Unit
    ) = runTest(main.dispatcher) {
        media.albumPages += pages
        conversations.window(chat).value =
            conversations.window(chat).value.copy(messages = listOf(photo), loaded = true)
        val vm = ViewerViewModel(
            ViewerRequest(chat, "p1", single = false, startMs = 0),
            conversations,
            media,
            visible,
            pip,
            { path, _, _ ->
                opened += path
                Handover.Opened
            },
            context
        )
        backgroundScope.launch { vm.state.collect {} }
        runCurrent()
        block(vm)
    }

    @Test
    fun showsTheOpenedItemAndItsSavedFile() = test { vm ->
        val item = vm.state.value.items.single()
        assertEquals("You", item.sender)
        assertEquals("The view from last time", item.caption)
        assertNull(item.path)
        vm.download("p1")
        assertEquals(listOf(MediaKey(chat, "p1") to true), media.downloads)
        media.saved.emit(MediaKey(chat, "p1") to "/cache/p1.jpg")
        runCurrent()
        assertEquals("/cache/p1.jpg", vm.state.value.items.single().path)
        assertTrue(vm.openWith(vm.state.value.items.single()))
        assertEquals(listOf("/cache/p1.jpg"), opened)
    }

    /** Marking read continues while the viewer shows the chat, but not from the picture-in-picture window. */
    @Test
    fun showsTheChatWhileVisible() = test { vm ->
        vm.visible(true)
        runCurrent()
        assertEquals(chat, visible.chat.value)
        pip.setActive(true)
        runCurrent()
        assertNull(visible.chat.value)
        pip.setActive(false)
        vm.visible(false)
        runCurrent()
        assertNull(visible.chat.value)
    }

    /** AC-5: the album around the opened item grows at both ends as the owner nears them, and stops at each end. */
    @Test
    fun albumExtendsBothEndsAndStops() = test(
        mapOf(
            "p1" to listOf(album("s2", 20), album("p1", photo.timeMs), album("e1", photo.timeMs + 10)),
            "s2" to listOf(album("s1", 10), album("s2", 20)),
            "e1" to listOf(album("e1", photo.timeMs + 10), album("e2", photo.timeMs + 20, video = true)),
            "s1" to listOf(album("s1", 10))
        )
    ) { vm ->
        assertEquals(listOf("s2", "p1", "e1"), vm.state.value.items.map { it.id })
        assertEquals("p1", vm.state.value.current)
        vm.pageShown("p1")
        runCurrent()
        assertEquals(listOf("s1", "s2", "p1", "e1", "e2"), vm.state.value.items.map { it.id })
        assertEquals(MediaKind.Video, vm.state.value.items.last().kind)
        vm.pageShown("s1")
        runCurrent()
        vm.pageShown("s1")
        runCurrent()
        assertEquals(listOf<String?>("p1", "s2", "e1", "s1"), media.albums.map { it.second })
        assertEquals("s1", vm.state.value.current)
    }

    /** A message that leaves while shown moves the viewer to the next item. */
    @Test
    fun movesOnWhenTheShownItemGoes() = test(
        mapOf("p1" to listOf(album("p1", photo.timeMs), album("e1", photo.timeMs + 10)))
    ) { vm ->
        vm.pageShown("p1")
        runCurrent()
        media.gone.emit(MediaGone.Message(MediaKey(chat, "p1")))
        runCurrent()
        assertEquals(listOf("e1"), vm.state.value.items.map { it.id })
        assertEquals("e1", vm.state.value.current)
        assertFalse(vm.state.value.closed)
    }

    /** AC-4: a tap on a running download stops it. */
    @Test
    fun aTapOnARunningDownloadCancelsIt() = test { vm ->
        media.states.value = mapOf(MediaKey(chat, "p1") to DownloadState.Running(40))
        runCurrent()
        vm.download("p1")
        assertEquals(listOf(MediaKey(chat, "p1")), media.cancels)
        assertTrue(media.downloads.isEmpty())
    }

    @Test
    fun closesWhenTheMessageGoes() = test { vm ->
        assertFalse(vm.state.value.closed)
        media.gone.emit(MediaGone.Message(MediaKey(chat, "p1")))
        runCurrent()
        assertTrue(vm.state.value.closed)
    }
}

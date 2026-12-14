package com.xenostar.zapfast.feature.mediaviewer

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.data.PictureInPicture
import com.xenostar.zapfast.core.data.VisibleChat
import com.xenostar.zapfast.core.data.media.Handover
import com.xenostar.zapfast.core.data.media.MediaGone
import com.xenostar.zapfast.core.model.Attachment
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

    private fun test(block: suspend TestScope.(ViewerViewModel) -> Unit) = runTest(main.dispatcher) {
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

    @Test
    fun closesWhenTheMessageGoes() = test { vm ->
        assertFalse(vm.state.value.closed)
        media.gone.emit(MediaGone.Message(MediaKey(chat, "p1")))
        runCurrent()
        assertTrue(vm.state.value.closed)
    }
}

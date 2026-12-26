package com.xenostar.zapfast.feature.conversation

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.data.ReplyRequests
import com.xenostar.zapfast.core.data.VisibleChat
import com.xenostar.zapfast.core.data.media.Handover
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.samples.SampleChats
import com.xenostar.zapfast.core.samples.SampleConversations
import com.xenostar.zapfast.core.testing.FakeChatRepository
import com.xenostar.zapfast.core.testing.FakeComposerRepository
import com.xenostar.zapfast.core.testing.FakeConversationRepository
import com.xenostar.zapfast.core.testing.FakeForwardRepository
import com.xenostar.zapfast.core.testing.FakeLinkRepository
import com.xenostar.zapfast.core.testing.FakeMediaRepository
import com.xenostar.zapfast.core.testing.FakeMessageActionsRepository
import com.xenostar.zapfast.core.testing.FakePinRepository
import com.xenostar.zapfast.core.testing.FakeTextClipboard
import com.xenostar.zapfast.core.testing.FakeUploadRepository
import com.xenostar.zapfast.feature.conversation.voice.voiceParts
import java.time.Clock
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** AC-2 (spec 024): when the colours change, the open chat, the text typed and the place in it stay. */
@RunWith(AndroidJUnit4::class)
class ColourChangeTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val maya = SampleConversations.maya.copy(unread = 0)
    private val conversations = FakeConversationRepository()
    private val chats = FakeChatRepository().apply { chats.value = listOf(maya) }

    /** Enough messages to scroll. */
    private val long =
        SampleConversations.mayaConversation.copy(
            messages = List(40) { SampleConversations.mayaMessages[0].copy(id = "long-$it") }
        )
    private var source by mutableStateOf<SchemeSource>(SchemeSource.Fixed(0xFF7A6BC1.toInt(), 0.0))
    private lateinit var list: LazyListState
    private var accent = Color.Unspecified

    private val factory =
        viewModelFactory {
            initializer {
                ConversationViewModel(
                    maya.id.value,
                    conversations,
                    chats,
                    FakeLinkRepository(),
                    VisibleChat(),
                    { SampleChats.ZONE },
                    ApplicationProvider.getApplicationContext<Context>(),
                    Dispatchers.Main,
                    FakeComposerRepository(),
                    Clock.systemUTC(),
                    FakeMediaRepository(),
                    FakeMessageActionsRepository(),
                    FakeTextClipboard(),
                    ReplyRequests(), FakeForwardRepository(), FakePinRepository(), FakeUploadRepository(), attaching(),
                    keeping(),
                    voiceParts()
                ) { _, _, _ -> Handover.Opened }
            }
        }

    /** As the route does it: the view model lives in the activity's store, so it survives a rebuild of the screen. */
    private fun show() {
        rule.activityRule.scenario.onActivity { activity ->
            val viewModel = ViewModelProvider(activity, factory)[ConversationViewModel::class.java]
            activity.setContent {
                val state by viewModel.state.collectAsStateWithLifecycle()
                val composer by viewModel.composerUi.collectAsStateWithLifecycle()
                list = rememberLazyListState()
                ZapTheme(source = source) {
                    accent = MaterialTheme.colorScheme.primary
                    SampleConversationScreen(
                        state,
                        list,
                        composer = composer,
                        composerCallbacks = ComposerCallbacks(onValueChange = viewModel::onValueChange)
                    )
                }
            }
        }
        rule.waitForIdle()
    }

    private fun typeAndScroll(): Pair<Int, Int> {
        rule.onNode(hasSetTextAction()).performTextInput("half a thought")
        rule.onNodeWithTag(LIST_TAG).performTouchInput { swipeDown() }
        rule.waitForIdle()
        assertTrue("the list did not scroll", list.firstVisibleItemIndex + list.firstVisibleItemScrollOffset > 0)
        return list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset
    }

    private fun assertStill(place: Pair<Int, Int>) {
        rule.onNodeWithText("half a thought").assertExists()
        assertEquals(place, list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset)
    }

    /** Light and dark, and on most versions the accent and contrast: Android rebuilds the screen. */
    @Test
    fun aRebuiltScreenKeepsTextAndPlace() {
        conversations.window(maya.id).value = long
        show()
        val place = typeAndScroll()
        rule.activityRule.scenario.recreate()
        show()
        assertStill(place)
    }

    @Test
    fun aNewAccentInPlaceKeepsTextAndPlace() {
        conversations.window(maya.id).value = long
        show()
        val place = typeAndScroll()
        val before = accent
        source = SchemeSource.Fixed(0xFF00A884.toInt(), 1.0)
        rule.waitForIdle()
        assertNotEquals(before, accent)
        assertStill(place)
    }
}

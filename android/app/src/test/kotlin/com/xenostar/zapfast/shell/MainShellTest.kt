package com.xenostar.zapfast.shell

import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.component.rememberZapLargeTitleBarState
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ViewerRequest
import com.xenostar.zapfast.core.samples.SampleChats
import com.xenostar.zapfast.feature.chats.ChatsScreen
import com.xenostar.zapfast.feature.chats.ChatsUiState
import com.xenostar.zapfast.feature.chats.toRow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val NAV_BAR_TAG = "zap-nav-bar"
private const val SCROLLED_TO = 20
private const val START = 0.3f
private const val END = 0.9f

/** Many rows, so the list scrolls: the mock's chats eight times over. */
private val manyRows =
    (0 until 8).flatMap { round ->
        SampleChats.chats.map {
            toRow(it.copy(id = ChatId("${it.id.value}-$round")), null, SampleChats.NOW.toEpochMilli(), SampleChats.ZONE)
        }
    }

/** AC-1, AC-3 to AC-6 (spec 015): the shell's destinations, back, the nav bar and the kept scroll. */
@RunWith(AndroidJUnit4::class)
class MainShellTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private var listState: LazyListState? = null

    @Composable
    private fun Shell(viewModel: MainShellViewModel) = ZapTheme {
        MainShell(
            viewModel,
            chats = { scroll, bottom, open -> Chats(scroll, bottom, open) },
            conversation = { chatId, onTop, onBack, _ ->
                Text("Conversation $chatId on top $onTop", Modifier.clickable(onClick = onBack))
            },
            viewer = { request, onBack -> Text("Viewer ${request.messageId}", Modifier.clickable(onClick = onBack)) },
            pictureInPictureClosed = { emptyFlow() }
        )
    }

    @Composable
    private fun Chats(scroll: NestedScrollConnection, bottom: Dp, open: (ChatId) -> Unit) {
        val state = rememberLazyListState()
        listState = state
        ChatsScreen(
            state = ChatsUiState(rows = manyRows),
            is24Hour = true,
            onRefresh = {},
            titleBarState = rememberZapLargeTitleBarState(),
            listState = state,
            navBarScroll = scroll,
            bottomPadding = bottom,
            onOpenChat = open
        )
    }

    /** Taps the nav bar's item: the title can carry the same word. */
    private fun tap(name: String) = rule.onNode(hasText(name) and hasClickAction()).performClick()

    private fun show(viewModel: MainShellViewModel = MainShellViewModel()): MainShellViewModel {
        rule.setContent { Shell(viewModel) }
        return viewModel
    }

    @Test
    fun opensOnChats() {
        val viewModel = show()
        assertEquals(listOf(ChatsKey), viewModel.stack.toList())
        rule.onAllNodesWithText("Maya Rodriguez", useUnmergedTree = true).onFirst().assertExists()
    }

    @Test
    fun eachDestinationShows() {
        show()
        for (name in listOf("Updates", "Calls", "Settings")) {
            tap(name)
            rule.onNodeWithText("Coming in a later version").assertIsDisplayed()
        }
        tap("Chats")
        rule.onAllNodesWithText("Maya Rodriguez", useUnmergedTree = true).onFirst().assertExists()
    }

    @Test
    fun placeholdersShowTheirWords() {
        show()
        tap("Updates")
        rule.onNodeWithText("Updates will live here.").assertIsDisplayed()
        tap("Calls")
        rule.onNodeWithText("Your calls will live here.").assertIsDisplayed()
        tap("Settings")
        rule.onNodeWithText("Settings will live here.").assertIsDisplayed()
    }

    @Test
    fun backReturnsToChats() {
        val viewModel = show()
        tap("Calls")
        tap("Settings")
        assertEquals(listOf(ChatsKey, SettingsKey), viewModel.stack.toList())
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
        assertEquals(listOf(ChatsKey), viewModel.stack.toList())
    }

    @Test
    fun backFromChatsLeavesTheShell() {
        val viewModel = show()
        assertFalse(viewModel.back())
        assertFalse(rule.activity.onBackPressedDispatcher.hasEnabledCallbacks())
    }

    @Test
    fun barHidesOnScrollAndReturns() {
        show()
        rule.onRoot().performTouchInput { swipeUp() }
        rule.waitForIdle()
        rule.onNodeWithTag(NAV_BAR_TAG).assertIsNotDisplayed()
        // Starts below the title bar, on the list.
        rule.onRoot().performTouchInput { swipeDown(startY = height * START, endY = height * END) }
        rule.waitForIdle()
        rule.onNodeWithTag(NAV_BAR_TAG).assertIsDisplayed()
    }

    @Test
    fun chatsKeepsItsScroll() {
        show()
        // Scrolled in code, so the nav bar stays in view to be tapped.
        rule.runOnIdle { runBlocking { listState!!.scrollToItem(SCROLLED_TO) } }
        tap("Calls")
        rule.onNodeWithText("Your calls will live here.").assertIsDisplayed()
        tap("Chats")
        rule.runOnIdle { assertEquals(SCROLLED_TO, listState!!.firstVisibleItemIndex) }
    }

    @Test
    fun barShowsOnDestinationChange() {
        show()
        rule.onRoot().performTouchInput { swipeUp() }
        rule.waitForIdle()
        rule.onNodeWithTag(NAV_BAR_TAG).assertIsNotDisplayed()
        // The hidden bar's item, chosen through its click action (as a screen reader would).
        rule.onNode(hasText("Calls") and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        rule.onNodeWithTag(NAV_BAR_TAG).assertIsDisplayed()
    }

    @Test
    fun openAndBack() {
        val viewModel = show()
        rule.onAllNodesWithText("Maya Rodriguez", useUnmergedTree = true).onFirst().performClick()
        rule.waitForIdle()
        assertEquals(ConversationKey("maya-0"), viewModel.top)
        rule.onNodeWithText("Conversation maya-0 on top true").assertIsDisplayed()
        rule.onNodeWithTag(NAV_BAR_TAG).assertDoesNotExist()
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
        assertEquals(listOf(ChatsKey), viewModel.stack.toList())
        rule.onNodeWithTag(NAV_BAR_TAG).assertIsDisplayed()
    }

    @Test
    fun openReplacesAConversationOnTop() {
        val viewModel = MainShellViewModel()
        viewModel.open(ChatId("a"))
        viewModel.open(ChatId("b"))
        viewModel.open(ChatId("b"))
        assertEquals(listOf(ChatsKey, ConversationKey("b")), viewModel.stack.toList())
        viewModel.select(CallsKey)
        assertEquals(listOf(ChatsKey, CallsKey), viewModel.stack.toList())
    }

    @Test
    fun rotationKeepsTheTab() {
        val viewModel = MainShellViewModel()
        val tester = StateRestorationTester(rule)
        tester.setContent { Shell(viewModel) }
        tap("Calls")
        tester.emulateSavedInstanceStateRestore()
        rule.onNodeWithText("Your calls will live here.").assertIsDisplayed()
    }

    /** Change 019: the viewer opens over its conversation only, Back returns to it, and another chat closes it. */
    @Test
    fun theViewerSitsOverItsConversation() {
        val viewModel = MainShellViewModel()
        val chat = ChatId("15550001111@s.whatsapp.net")
        val request = ViewerRequest(chat, "m4", single = false, startMs = 0)
        viewModel.openViewer(request)
        assertEquals(listOf<ShellKey>(ChatsKey), viewModel.stack.toList())
        viewModel.open(chat)
        viewModel.openViewer(request)
        assertEquals(MediaViewerKey(request), viewModel.top)
        viewModel.openViewer(request.copy(messageId = "m5"))
        assertEquals(3, viewModel.stack.size)
        assertTrue(viewModel.back())
        assertEquals(ConversationKey(chat.value), viewModel.top)
        viewModel.openViewer(request)
        viewModel.open(ChatId("15550002222@s.whatsapp.net"))
        assertEquals(listOf(ChatsKey, ConversationKey("15550002222@s.whatsapp.net")), viewModel.stack.toList())
    }

    /** Change 019: closing the picture-in-picture window closes its viewer, and nothing else. */
    @Test
    fun closingThePictureInPictureWindowClosesTheViewer() {
        val viewModel = MainShellViewModel()
        val chat = ChatId("15550001111@s.whatsapp.net")
        viewModel.open(chat)
        viewModel.openViewer(ViewerRequest(chat, "m4", single = false, startMs = 0))
        viewModel.closeViewer()
        assertEquals(ConversationKey(chat.value), viewModel.top)
        viewModel.closeViewer()
        assertEquals(ConversationKey(chat.value), viewModel.top)
    }
}

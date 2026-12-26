package com.xenostar.zapfast.shell

import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedDispatcher
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.component.ShapeAvatar
import com.xenostar.zapfast.core.designsystem.component.rememberZapLargeTitleBarState
import com.xenostar.zapfast.core.designsystem.component.sharedAvatar
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ForwardRequest
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.ViewerRequest
import com.xenostar.zapfast.core.samples.SampleChats
import com.xenostar.zapfast.core.testing.setAnimatorScale
import com.xenostar.zapfast.feature.chats.ChatsScreen
import com.xenostar.zapfast.feature.chats.ChatsUiState
import com.xenostar.zapfast.feature.chats.toRow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val NAV_BAR_TAG = "zap-nav-bar"
private const val SCROLLED_TO = 20
private const val AVATAR = "bar-avatar"
private const val FIELD = "field"
private const val MESSAGES = "messages"
private const val CHAT_LENGTH = 60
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
            conversation = { chatId, onTop, exits ->
                if (chat) {
                    Chat(chatId)
                } else {
                    Text("Conversation $chatId on top $onTop", Modifier.clickable(onClick = exits.onBack))
                }
            },
            viewer = { request, onBack, _ ->
                Text("Viewer ${request.messageId}", Modifier.clickable(onClick = onBack))
            },
            forward = { request, onDone -> Text("Forward ${request.ids}", Modifier.clickable(onClick = onDone)) },
            info = { ref, onBack -> Text("Info ${ref.id}", Modifier.clickable(onClick = onBack)) },
            send = { to, onDone -> Text("Send to ${to.value}", Modifier.clickable(onClick = onDone)) },
            pictureInPictureClosed = { emptyFlow() },
            voice = { ShellVoice() }
        )
    }

    /** The conversation is [Chat], with a field and an avatar, instead of a line of text. */
    private var chat = false
    private var tapsOnTheChat = 0

    @Composable
    private fun Chat(chatId: String) {
        var typed by remember { mutableStateOf("") }
        Column(Modifier.fillMaxSize().clickable { tapsOnTheChat++ }) {
            ShapeAvatar(chatId, "Maya Rodriguez", 40.dp, Modifier.sharedAvatar("avatar-$chatId").testTag(AVATAR))
            BasicTextField(typed, { typed = it }, Modifier.testTag(FIELD).fillMaxWidth())
            LazyColumn(Modifier.testTag(MESSAGES).fillMaxWidth().height(200.dp)) {
                items(CHAT_LENGTH) { Text("Line $it") }
            }
        }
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

    private val request = ForwardRequest(ChatId("a"), listOf("m"), labelled = false)

    /** AC-19 (spec 022): over the viewer, sending or going back returns to it. */
    @Test
    fun forwardOverTheViewerComesBackToIt() {
        val shell = MainShellViewModel()
        shell.open(ChatId("a"))
        shell.openViewer(ViewerRequest(ChatId("a"), "p", single = true, startMs = 0L))
        rule.setContent { Shell(shell) }
        rule.runOnIdle { shell.openForward(request) }
        rule.onNodeWithText("Forward [m]").performClick()
        rule.onNodeWithText("Viewer p").assertIsDisplayed()
    }

    /** Spec 028, "Leaving the chat": only over its own chat, and gone with it. */
    @Test
    fun theSendPreviewIsOverItsChatOnly() {
        val shell = MainShellViewModel()
        shell.openSend(ChatId("a"))
        assertEquals(listOf<ShellKey>(ChatsKey), shell.stack.toList())
        shell.open(ChatId("a"))
        shell.openSend(ChatId("b"))
        assertEquals(ConversationKey("a"), shell.top)
        shell.openSend(ChatId("a"))
        rule.setContent { Shell(shell) }
        rule.onNodeWithText("Send to a").assertIsDisplayed()
        // A notification leads to another chat, and then back.
        rule.runOnIdle { shell.open(ChatId("b")) }
        assertEquals(listOf(ChatsKey, ConversationKey("b")), shell.stack.toList())
        rule.runOnIdle {
            shell.open(ChatId("a"))
            shell.openSend(ChatId("a"))
        }
        rule.onNodeWithText("Send to a").performClick()
        rule.waitForIdle()
        assertEquals(listOf(ChatsKey, ConversationKey("a")), shell.stack.toList())
    }

    /** Review of change 022: a second tap on a screen that is leaving closed the one under it too. */
    @Test
    fun aDoubleTapLeavesOneScreen() {
        val shell = MainShellViewModel()
        shell.open(ChatId("a"))
        shell.openForward(request)
        rule.setContent { Shell(shell) }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        val forward = rule.onNodeWithText("Forward [m]")
        forward.performClick()
        rule.mainClock.advanceTimeBy(80)
        forward.performClick()
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertEquals(listOf(ChatsKey, ConversationKey("a")), shell.stack.toList())
    }

    /** Review of change 022: opened again before the last one is gone, it must not find that one's state. */
    @Test
    fun eachOpeningIsItsOwnScreen() {
        val shell = MainShellViewModel()
        shell.open(ChatId("a"))
        var made = 0
        rule.setContent {
            ZapTheme {
                MainShell(
                    shell,
                    chats = { _, _, _ -> },
                    conversation = { _, _, _ -> },
                    forward = { _, _ -> Text("Forward ${rememberSaveable { ++made }}") },
                    pictureInPictureClosed = { emptyFlow() },
                    voice = { ShellVoice() }
                )
            }
        }
        rule.runOnIdle { shell.openForward(request) }
        rule.onNodeWithText("Forward 1").assertIsDisplayed()
        rule.mainClock.autoAdvance = false
        rule.runOnUiThread { shell.back() }
        rule.mainClock.advanceTimeBy(80)
        rule.runOnUiThread { shell.openForward(request) }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        rule.onNodeWithText("Forward 2").assertIsDisplayed()
    }

    @Test
    fun onlyOverTheirOwnChat() {
        val shell = MainShellViewModel()
        shell.openForward(request)
        shell.openInfo(MessageRef(ChatId("a"), "m"))
        shell.open(ChatId("b"))
        shell.openForward(request)
        shell.openInfo(MessageRef(ChatId("a"), "m"))
        assertEquals(listOf(ChatsKey, ConversationKey("b")), shell.stack.toList())
    }

    @Test
    fun openingAChatClosesWhatIsOverTheLast() {
        val shell = MainShellViewModel()
        shell.open(ChatId("a"))
        shell.openViewer(ViewerRequest(ChatId("a"), "p", single = true, startMs = 0L))
        shell.openForward(request)
        shell.open(ChatId("b"))
        assertEquals(listOf(ChatsKey, ConversationKey("b")), shell.stack.toList())
        shell.openInfo(MessageRef(ChatId("b"), "m"))
        shell.open(ChatId("b"))
        assertEquals(listOf(ChatsKey, ConversationKey("b")), shell.stack.toList())
    }

    @Test
    fun aClosedWindowTakesTheViewerAndWhatIsOverIt() {
        val shell = MainShellViewModel()
        shell.open(ChatId("a"))
        shell.openViewer(ViewerRequest(ChatId("a"), "p", single = true, startMs = 0L))
        shell.openForward(request)
        shell.closeViewer()
        assertEquals(listOf(ChatsKey, ConversationKey("a")), shell.stack.toList())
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

    // --- Change 025: opening a chat and going back ---

    @After
    fun restore() = setAnimatorScale(1f)

    /** The shell with [Chat]; the clock then moves by hand. */
    private fun showChat(direction: LayoutDirection = LayoutDirection.Ltr): MainShellViewModel {
        chat = true
        val viewModel = MainShellViewModel()
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides direction) { Shell(viewModel) }
        }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        return viewModel
    }

    private fun open() {
        rule.onAllNodesWithText("Maya Rodriguez", useUnmergedTree = true).onFirst().performClick()
        Snapshot.sendApplyNotifications()
    }

    private fun <T> frames(n: Int, look: () -> T): List<T> {
        Snapshot.sendApplyNotifications()
        return List(n) {
            rule.mainClock.advanceTimeByFrame()
            look()
        }
    }

    private fun settle() = frames(200) { }

    private fun fieldX() = rule.onAllNodesWithTag(FIELD).fetchSemanticsNodes().firstOrNull()?.positionInRoot?.x

    private fun bars() = rule.onAllNodesWithTag(NAV_BAR_TAG).fetchSemanticsNodes().size

    private fun back(action: (OnBackPressedDispatcher) -> Unit) {
        rule.runOnUiThread { action(rule.activity.onBackPressedDispatcher) }
        Snapshot.sendApplyNotifications()
        frames(3) { }
    }

    private fun event(progress: Float) = BackEventCompat(0f, 0f, progress, BackEventCompat.EDGE_LEFT)

    /** AC-6: a short way from the side, not the whole width; back the same way. */
    @Test
    fun aChatComesFromTheSideAndLeavesThatWay() {
        val viewModel = showChat()
        open()
        val coming = frames(60) { fieldX() }.filterNotNull()
        assertTrue("$coming", coming.max() in 10f..61f && coming.last() == 0f)
        rule.runOnUiThread { viewModel.back() }
        val leaving = frames(60) { fieldX() }.filterNotNull()
        assertTrue("$leaving", leaving.max() > 5f && leaving.min() >= -1f)
    }

    @Test
    fun rightToLeftItIsMirrored() {
        showChat(LayoutDirection.Rtl)
        open()
        val coming = frames(60) { fieldX() }.filterNotNull()
        assertTrue("$coming", coming.min() in -61f..-10f && coming.last() == 0f)
    }

    @Test
    fun withReducedMotionTheChatIsSimplyThere() {
        showChat()
        setAnimatorScale(0f)
        frames(3) { }
        open()
        val coming = frames(20) { fieldX() to bars() }
        assertTrue("$coming", coming.mapNotNull { it.first }.all { it == 0f })
        assertEquals(0, coming.last().second)
    }

    /** AC-6: both show while the finger moves; let go early, the chat is as it was, its text included. */
    @Test
    fun theBackGestureLetGoKeepsTheChat() {
        val viewModel = showChat()
        open()
        settle()
        rule.onNodeWithTag(FIELD).performTextInput("Half a thought")
        rule.mainClock.autoAdvance = true
        rule.onNodeWithTag(MESSAGES, useUnmergedTree = true).performScrollToIndex(30)
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("Line 30", useUnmergedTree = true).assertIsDisplayed()
        back { it.dispatchOnBackStarted(event(0f)) }
        back { it.dispatchOnBackProgressed(event(0.6f)) }
        assertTrue("the chat moves with the finger: ${fieldX()}", fieldX()!! > 1f)
        rule.onAllNodesWithText("Maya Rodriguez", useUnmergedTree = true).onFirst().assertExists()
        assertEquals("the bar waits", 0, bars())
        back { it.dispatchOnBackCancelled() }
        settle()
        assertEquals(ConversationKey("maya-0"), viewModel.top)
        assertEquals(0f, fieldX())
        rule.onNodeWithTag(FIELD).assertTextEquals("Half a thought")
        rule.onNodeWithText("Line 30", useUnmergedTree = true).assertIsDisplayed()
        assertEquals(0, bars())
    }

    @Test
    fun theBackGestureCompletedGoesBack() {
        val viewModel = showChat()
        open()
        settle()
        back { it.dispatchOnBackStarted(event(0f)) }
        back { it.dispatchOnBackProgressed(event(0.6f)) }
        back { it.onBackPressed() }
        settle()
        assertEquals(listOf(ChatsKey), viewModel.stack.toList())
        assertNull(fieldX())
        rule.onNodeWithTag(NAV_BAR_TAG).assertIsDisplayed()
    }

    /** AC-6: the avatar is on its way from its row to the top bar, and is there at the end. */
    @Test
    fun theAvatarFliesToTheTopBar() {
        showChat()
        open()
        val way = frames(80) {
            rule.onAllNodesWithTag(
                AVATAR,
                useUnmergedTree = true
            ).fetchSemanticsNodes().firstOrNull()?.positionInRoot?.y
        }.filterNotNull()
        assertTrue("$way", way.first() > 100f && way.last() == 0f)
        assertTrue("$way", way.count { it > 1f && it < way.max() } > 3)
    }

    /** AC-6: the bar fades, and a tap on it reaches neither the bar nor the chat. */
    @Test
    fun theFadingBarTakesNoTaps() {
        val viewModel = showChat()
        val bar = rule.onNodeWithTag(NAV_BAR_TAG).fetchSemanticsNode().boundsInRoot
        open()
        frames(4) { }
        assertEquals("not read out any more", 0, bars())
        rule.onRoot().performTouchInput { click(Offset(bar.center.x + bar.width / 8, bar.center.y)) }
        settle()
        assertEquals(ConversationKey("maya-0"), viewModel.top)
        assertEquals(0, tapsOnTheChat)
        rule.onRoot().performTouchInput { click(bar.center) }
        settle()
        assertEquals("once it is gone the chat takes them", 1, tapsOnTheChat)
    }

    /** A bar that was scrolled away does not cover the chat. */
    @Test
    fun aScrolledAwayBarLeavesTheChatItsTaps() {
        showChat()
        val bar = rule.onNodeWithTag(NAV_BAR_TAG).fetchSemanticsNode().boundsInRoot
        rule.onRoot().performTouchInput { swipeUp() }
        settle()
        rule.runOnIdle { runBlocking { listState!!.scrollToItem(0) } }
        settle()
        open()
        frames(4) { }
        rule.onRoot().performTouchInput { click(bar.center) }
        settle()
        assertEquals(1, tapsOnTheChat)
    }

    /** AC-6: the bar fades back in once the owner is on the list, not at once. */
    @Test
    fun theBarFadesInOnTheWayBack() {
        val viewModel = showChat()
        val bar = rule.onNodeWithTag(NAV_BAR_TAG).fetchSemanticsNode().boundsInRoot
        fun colour() = rule.onRoot().captureToImage().toPixelMap()[bar.center.x.toInt(), bar.top.toInt() + 30]
        val there = colour()
        open()
        settle()
        rule.runOnUiThread { viewModel.back() }
        val seen = frames(40) { colour() }
        assertEquals(there, seen.last())
        assertTrue("fades: ${seen.distinct().size} shades", seen.distinct().size > 4)
    }

    // --- Change 026: tabs fade through ---

    private fun tabLine(line: String) =
        rule.onAllNodesWithText(line).fetchSemanticsNodes().firstOrNull()?.boundsInRoot?.width

    /** The shell on Chats with the clock in the test's hands. */
    private fun showTabs(): MainShellViewModel {
        val viewModel = show()
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        return viewModel
    }

    private val updates = "Updates will live here."
    private val calls = "Your calls will live here."

    /** AC-7: the new screen grows from 92 % in its place while the bar stays where it is. */
    @Test
    fun aTabGrowsInAndTheBarStays() {
        showTabs()
        fun bar() = rule.onNodeWithTag(NAV_BAR_TAG).fetchSemanticsNode().boundsInRoot
        val before = bar()
        tap("Updates")
        val seen = frames(60) { tabLine(updates) to bar() }
        val sizes = seen.mapNotNull { it.first }
        assertEquals("$sizes", 0.92f, sizes.first() / sizes.last(), 0.03f)
        assertTrue("the bar stays", seen.all { it.second == before })
        assertTrue("within a third of a second: $sizes", sizes.drop(22).all { it / sizes.last() > 0.99f })
    }

    @Test
    fun aTabFadesInAndTheOldOneOut() {
        showTabs()
        fun colours() = rule.onRoot().captureToImage().toPixelMap().let { p ->
            // The title and the first rows, where both screens draw their own.
            (100 until 700 step 6).flatMap { y -> (0 until p.width step 4).map { p[it, y] } }
        }
        val chats = colours()
        tap("Calls")
        val seen = frames(40) { colours() }
        val between = seen.count { it != chats && it != seen.last() }
        assertTrue("$between frames between the two", between > 4)
    }

    /** The old screen fades too, it is not cut: a row's picture goes over to the background step by step. */
    @Test
    fun theOldTabFadesOut() {
        showTabs()
        val name = rule
            .onAllNodesWithText("Weekend hiking crew", useUnmergedTree = true)
            .fetchSemanticsNodes()
            .first()
            .boundsInRoot
        val x = name.left.toInt() - 50
        val y = name.bottom.toInt()
        fun picture() = rule.onRoot().captureToImage().toPixelMap()[x, y]
        val before = picture()
        tap("Calls")
        val seen = frames(40) { picture() }
        val between = seen.filter { it != before && it != seen.last() }
        assertTrue("$before $seen", before != seen.last() && between.distinct().size > 4)
    }

    /** While both are half faded, the app's own background is behind them, not the window's colour. */
    @Test
    fun betweenTabsTheBackgroundStays() {
        showTabs()
        fun edge() = rule.onRoot().captureToImage().toPixelMap().let { it[1, it.height / 2] }
        val background = edge()
        tap("Calls")
        val seen = frames(30) { edge() }
        assertTrue("$background $seen", seen.all { it == background })
    }

    @Test
    fun quickTapsEndOnTheLastTab() {
        val viewModel = showTabs()
        tap("Updates")
        frames(3) { }
        tap("Calls")
        frames(3) { }
        tap("Settings")
        settle()
        assertEquals(listOf(ChatsKey, SettingsKey), viewModel.stack.toList())
        rule.onNodeWithText("Settings will live here.").assertIsDisplayed()
        assertNull(tabLine(updates))
        assertNull(tabLine(calls))
    }

    /** AC-7: from a tab the back gesture shows Chats behind; let go early, the tab stays. */
    @Test
    fun theBackGestureFromATab() {
        val viewModel = showTabs()
        tap("Calls")
        settle()
        back { it.dispatchOnBackStarted(event(0f)) }
        back { it.dispatchOnBackProgressed(event(0.6f)) }
        rule.onAllNodesWithText("Maya Rodriguez", useUnmergedTree = true).onFirst().assertExists()
        assertTrue(tabLine(calls) != null)
        back { it.dispatchOnBackCancelled() }
        settle()
        assertEquals(CallsKey, viewModel.top)
        rule.onAllNodesWithText("Maya Rodriguez", useUnmergedTree = true).assertCountEquals(0)
        back { it.dispatchOnBackStarted(event(0f)) }
        back { it.dispatchOnBackProgressed(event(0.6f)) }
        back { it.onBackPressed() }
        settle()
        assertEquals(ChatsKey, viewModel.top)
        assertNull(tabLine(calls))
    }

    /** How large the Chats screen is drawn; 1 is full. */
    private fun chatsSize(full: Float): Float? = rule
        .onAllNodesWithText("Weekend hiking crew", useUnmergedTree = true)
        .fetchSemanticsNodes()
        .firstOrNull()
        ?.let { it.boundsInRoot.width / full }

    /** AC-7: going back to Chats does the same, by the bar, by Back and under the back gesture. */
    @Test
    fun chatsGrowsInOnTheWayBack() {
        val viewModel = showTabs()
        val full = rule
            .onAllNodesWithText("Weekend hiking crew", useUnmergedTree = true)
            .fetchSemanticsNodes()
            .first()
            .boundsInRoot
            .width
        for (goBack in listOf({ tap("Chats") }, { rule.runOnUiThread { viewModel.back() } })) {
            tap("Calls")
            settle()
            goBack()
            val sizes = frames(60) { chatsSize(full) }.filterNotNull()
            assertEquals("$sizes", 0.92f, sizes.first(), 0.03f)
            assertEquals("$sizes", 1f, sizes.last(), 0.001f)
        }
        tap("Calls")
        settle()
        back { it.dispatchOnBackStarted(event(0f)) }
        back { it.dispatchOnBackProgressed(event(0.3f)) }
        val under = chatsSize(full)!!
        assertTrue("$under", under in 0.915f..0.999f)
        back { it.dispatchOnBackCancelled() }
        settle()
    }

    @Test
    fun withReducedMotionATabIsSimplyThere() {
        showTabs()
        setAnimatorScale(0f)
        frames(3) { }
        tap("Updates")
        val sizes = frames(20) { tabLine(updates) }.filterNotNull()
        assertEquals("$sizes", 1, sizes.distinct().size)
    }

    /** AC-7: with the first row partly hidden and nothing changed, Chats is where it was. */
    @Test
    fun chatsKeepsItsPlaceToThePixel() {
        show()
        rule.runOnIdle { runBlocking { listState!!.scrollToItem(0, 40) } }
        tap("Calls")
        rule.waitForIdle()
        tap("Chats")
        rule.runOnIdle {
            assertEquals(0 to 40, listState!!.firstVisibleItemIndex to listState!!.firstVisibleItemScrollOffset)
        }
    }
}

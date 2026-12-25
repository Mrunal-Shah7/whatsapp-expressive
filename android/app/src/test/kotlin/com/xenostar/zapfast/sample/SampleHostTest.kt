package com.xenostar.zapfast.sample

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Looper
import androidx.activity.BackEventCompat
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import com.xenostar.zapfast.core.testing.setAnimatorScale
import java.time.Duration
import kotlin.coroutines.EmptyCoroutineContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/** From the row's side into a short bubble, in pixels. */
private const val BUBBLE_X = 60f

/** AC-14 and AC-18 (spec 023): the sample host's pages, what guards it, and that it starts nothing. */
@RunWith(AndroidJUnit4::class)
class SampleHostTest {
    @get:Rule
    val rule = createEmptyComposeRule()

    private val app get() = ApplicationProvider.getApplicationContext<Application>()
    private var scenario: ActivityScenario<SampleHostActivity>? = null

    private fun open(page: String) {
        scenario = ActivityScenario.launch(Intent(app, SampleHostActivity::class.java).putExtra("page", page))
        rule.waitForIdle()
    }

    /**
     * Pictures are decoded on the test's own thread. On Coil's threads, closing the viewer interrupts a decode. On CI
     * the test process once aborted in Robolectric's native code ("Class not found: java/nio/DoubleBuffer"), which
     * fits that; it was never reproduced here.
     */
    @OptIn(DelicateCoilApi::class)
    @Before
    fun decodeInline() = SingletonImageLoader.setUnsafe(
        ImageLoader
            .Builder(app)
            .fetcherCoroutineContext(EmptyCoroutineContext)
            .decoderCoroutineContext(EmptyCoroutineContext)
            .build()
    )

    /** Whatever a page did, no service was started. */
    @OptIn(DelicateCoilApi::class)
    @After
    fun startsNothing() {
        assertNull(shadowOf(app).nextStartedService)
        scenario?.close()
        setAnimatorScale(1f)
        SingletonImageLoader.reset()
    }

    /** Only a holder of DUMP, which Android gives its shell, may open it; it adds no launcher icon. */
    @Suppress("DEPRECATION")
    @Test
    fun onlyTheShellOpensIt() {
        val packages = app.packageManager
        val info = packages.getActivityInfo(ComponentName(app, SampleHostActivity::class.java), 0)
        assertEquals("android.permission.DUMP", info.permission)
        assertEquals("${app.packageName}:sample", info.processName)
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(app.packageName)
        val icons = packages.queryIntentActivities(launcher, PackageManager.MATCH_ALL).map { it.activityInfo.name }
        assertEquals(listOf("com.xenostar.zapfast.MainActivity"), icons)
    }

    @Test
    fun chatsWithItsNavBar() {
        open("chats")
        assertTrue(rule.onAllNodes(hasText("Maya Rodriguez", substring = true)).fetchSemanticsNodes().isNotEmpty())
        rule.onNode(hasText("Calls") and hasClickAction()).performClick()
        rule.onNodeWithText("Your calls will live here.").assertIsDisplayed()
    }

    /** Makes something happen on the open page, as adb does. */
    private fun event(name: String) {
        scenario!!.onActivity {
            val intent = Intent(app, SampleHostActivity::class.java).putExtra("do", name)
            InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(it, intent)
        }
        rule.waitForIdle()
        // The chat list waits until the host is on screen again.
        rule.mainClock.advanceTimeBy(500)
        rule.waitForIdle()
    }

    private fun bubbles(text: String) =
        rule.onAllNodes(hasContentDescription(text, substring = true, ignoreCase = true)).fetchSemanticsNodes().size

    /** Change 028: from the attach button over the preview to the bubble in the chat, on made-up files. */
    @Test
    fun filesAreSentInTheSampleChat() {
        open("conversation")
        rule.onNodeWithContentDescription("Attach").performClick()
        rule.onNodeWithText("Gallery").performClick()
        rule.onNodeWithText("Add a caption").assertIsDisplayed()
        rule.onNodeWithContentDescription("Send").performClick()
        rule.mainClock.advanceTimeBy(20_000)
        rule.waitForIdle()
        rule.onNodeWithText("Trail map.pdf", substring = true, useUnmergedTree = true).assertIsDisplayed()
        event("uploads")
        assertTrue(bubbles("Waiting for connection") > 0)
    }

    // --- The chat list's events (change 026) ---

    /** The rows in view from the top down, as TalkBack reads them. */
    private fun rows(): List<String> = rule
        .onAllNodes(hasClickAction() and hasContentDescription("", substring = true))
        .fetchSemanticsNodes()
        .filter { it.boundsInRoot.left == 0f && it.boundsInRoot.height > 0f }
        .sortedBy { it.positionInRoot.y }
        .map { it.config[SemanticsProperties.ContentDescription].single() }

    private fun nameOf(row: String) = row.substringBefore(",")

    /** Change 022: selecting works on made-up messages, and the way back leaves the chat as it was. */
    @Test
    fun aMessageIsSelectedStarredAndDeleted() {
        open("conversation")
        event("own")
        val line = hasContentDescription("On my way", substring = true)
        rule.onNode(line).performTouchInput { longClick(centerRight - Offset(BUBBLE_X, 0f)) }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Star").performClick()
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Star").assertDoesNotExist()
        rule.onNode(line).performTouchInput { longClick(centerRight - Offset(BUBBLE_X, 0f)) }
        rule.onNodeWithContentDescription("Unstar").assertExists()
        rule.onNodeWithContentDescription("Delete").performClick()
        rule.onNodeWithText("Cancel").performClick()
        assertEquals(1, bubbles("On my way"))
        rule.onNodeWithContentDescription("Delete").performClick()
        rule.onNodeWithText("Delete for me").performClick()
        rule.waitForIdle()
        assertEquals(0, bubbles("On my way"))
    }

    @Test
    fun aChatInViewGetsAMessage() {
        open("chats")
        val before = rows()
        event("chat-near")
        val after = rows()
        assertEquals(nameOf(before[4]), nameOf(after[0]))
        assertTrue(after[0], after[0].contains("Just packed the maps"))
        assertEquals(before.take(4), after.subList(1, 5))
    }

    @Test
    fun theFirstChatGetsAMessage() {
        open("chats")
        val before = rows()
        event("chat-first")
        assertEquals(before.map(::nameOf), rows().map(::nameOf))
        assertTrue(rows()[0], rows()[0].contains("Just packed the maps"))
    }

    @Test
    fun aChatFarDownGetsAMessage() {
        open("chats")
        val before = rows()
        event("chat-far")
        val after = rows()
        assertTrue(after[0], after[0].contains("Just packed the maps"))
        assertEquals(before.take(4), after.subList(1, 5))
    }

    @Test
    fun aChatIsRead() {
        open("chats")
        val unread = rows().first { it.contains("unread") }
        event("chat-read")
        val after = rows().first { nameOf(it) == nameOf(unread) }
        assertTrue(after, !after.contains("unread"))
    }

    @Test
    fun aChatLeaves() {
        open("chats")
        val before = rows()
        event("chat-gone")
        assertEquals(listOf(before[0]) + before.subList(2, 6), rows().take(5))
    }

    @Test
    fun tenChatsGetAMessageEach() {
        open("chats")
        val before = rows().map(::nameOf)
        event("chat-ten")
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
        rule.mainClock.advanceTimeBy(2_000)
        rule.waitForIdle()
        val after = rows()
        // The last to write is on top: the third row of before went up first and ends tenth.
        assertTrue("$before $after", after.take(5).all { it.contains("unread") } && nameOf(after[0]) != before[0])
    }

    /** Each row opens the conversation under its own name (change 025). */
    @Test
    fun aChatOpensAndCloses() {
        open("chats")
        rule.onAllNodesWithText("Maya Rodriguez", useUnmergedTree = true).onFirst().performClick()
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Record voice message").assertExists()
        rule.onNodeWithContentDescription("Back").performClick()
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Record voice message").assertDoesNotExist()
        rule.onNode(hasText("Calls") and hasClickAction()).assertIsDisplayed()
    }

    @Test
    fun aSentMessageStaysOnThePage() {
        open("conversation")
        rule.onAllNodes(hasSetTextAction()).onFirst().performTextInput("Made up")
        rule.onNodeWithContentDescription("Send").performClick()
        rule.onNodeWithContentDescription("Record voice message").assertExists()
        assertEquals(1, bubbles("Made up"))
    }

    @Test
    fun messagesArrive() {
        open("conversation")
        event("message")
        assertEquals(1, bubbles("Just packed the maps"))
        event("three")
        assertEquals(1, bubbles("The forecast changed again"))
        event("own")
        assertEquals(1, bubbles("On my way"))
    }

    @Test
    fun aReactionComesAndChanges() {
        open("conversation")
        event("react")
        rule.mainClock.advanceTimeBy(2_000)
        rule.onNodeWithText("❤️👍", useUnmergedTree = true).assertExists()
    }

    @Test
    fun aPreviewLoadsAndCloses() {
        open("conversation")
        event("preview")
        rule.mainClock.advanceTimeBy(2_000)
        rule.onNodeWithText("Eagle Ridge Trail — conditions").assertExists()
        rule.onNodeWithContentDescription("Remove preview").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Eagle Ridge Trail — conditions").assertDoesNotExist()
    }

    @Test
    fun aMessageFails() {
        open("conversation")
        event("fail")
        rule.mainClock.advanceTimeBy(2_000)
        assertEquals(1, bubbles("Can you hear me?"))
        assertEquals(1, bubbles("not sent"))
    }

    /** In the group only: a chat of two shows it in its top bar. */
    @Test
    fun someoneTypesAndWrites() {
        // The bubble's dots never rest otherwise.
        setAnimatorScale(0f)
        open("group")
        event("typing")
        rule.onNodeWithText("Jonas is typing…").assertExists()
        event("message")
        rule.onNodeWithText("Jonas is typing…").assertDoesNotExist()
        assertEquals(1, bubbles("Just packed the maps"))
    }

    @Test
    fun linkShowsAMadeUpCodeAndThenLinks() {
        open("link")
        rule.onNodeWithText("Get code").performScrollTo().performClick()
        rule.onNodeWithText("ZAPF-AST0").assertExists()
        rule.mainClock.advanceTimeBy(4_000)
        rule.onNodeWithText("Linked").assertExists()
    }

    /** Change 027: from Welcome to the chats, by hand and by adb; without motion, as Welcome never rests. */
    @Test
    fun onboardingFromWelcomeToTheChats() {
        setAnimatorScale(0f)
        open("onboarding")
        event("linked")
        rule.onNodeWithText("Get started").assertExists()
        rule.onNodeWithText("I understand the risk").performScrollTo().performClick()
        rule.onNodeWithText("Get started").performClick()
        rule.onAllNodesWithText("Allow").onFirst().performScrollTo().performClick()
        rule.onNodeWithText("Continue").performClick()
        rule.onNodeWithText("Link your account").assertExists()
        rule.onNodeWithContentDescription("Back").performClick()
        rule.onNodeWithText("Stay connected").assertExists()
        rule.onNodeWithText("Continue").performClick()
        event("code")
        rule.onNodeWithText("K7QX-29MD").assertExists()
        event("expire")
        rule.onNodeWithText("Code expired").assertExists()
        event("renew")
        rule.mainClock.advanceTimeBy(1_500)
        rule.onNodeWithText("ABCD-2345").assertExists()
        event("linked")
        rule.mainClock.advanceTimeBy(3_000)
        rule.onNodeWithText("62%").assertExists()
        event("synced")
        rule.onNodeWithText("Recent chats synced").assertExists()
        rule.onNodeWithText("Open chats").performClick()
        rule.onAllNodesWithText("Maya Rodriguez", useUnmergedTree = true).onFirst().assertExists()
        event("unlinked")
        rule.onNodeWithText("Link your account").assertExists()
    }

    @Test
    fun byHandTheRunGoesOnByItself() {
        setAnimatorScale(0f)
        open("onboarding")
        rule.onNodeWithText("I understand the risk").performScrollTo().performClick()
        rule.onNodeWithText("Get started").performClick()
        rule.onNodeWithText("Continue").performClick()
        rule.onNodeWithText("Phone number on WhatsApp").performTextInput("5550001111")
        rule.onNodeWithText("Get code").performScrollTo().performClick()
        rule.mainClock.advanceTimeBy(2_000)
        rule.onNodeWithText("K7QX-29MD").assertExists()
        rule.mainClock.advanceTimeBy(14_000)
        rule.onNodeWithText("You're linked").assertExists()
        rule.mainClock.advanceTimeBy(7_000)
        rule.onNodeWithText("Recent chats synced").assertExists()
    }

    @Test
    fun viewerAndPlayerOpen() {
        open("viewer")
        rule.onNodeWithText("The view from last time").assertExists()
        scenario?.close()
        open("player")
        rule.onNodeWithContentDescription("Mute").assertExists()
    }

    @Test
    fun tabsAndSubScreen() {
        open("motion")
        rule.onNodeWithText("Second tab").performScrollTo().performClick()
        rule.onNodeWithText("Second page").assertExists()
        rule.onNodeWithText("First tab").performClick()
        rule.onNodeWithText("First page").assertExists()
    }

    /** Predictive back (AC-18): both screens show while the finger moves; let go returns, completed goes back. */
    @Test
    fun theBackGestureIsFollowed() {
        open("motion")
        rule.onNodeWithText("Open sub-screen").performScrollTo().performClick()
        rule.onNodeWithText("Sub page").assertExists()
        back { it.dispatchOnBackStarted(event(0f)) }
        back { it.dispatchOnBackProgressed(event(0.5f)) }
        rule.onNodeWithText("First page").assertExists()
        rule.onNodeWithText("Sub page").assertExists()
        back { it.dispatchOnBackCancelled() }
        rule.onNodeWithText("Sub page").assertExists()
        rule.onNodeWithText("First page").assertDoesNotExist()
        back { it.dispatchOnBackStarted(event(0f)) }
        back { it.dispatchOnBackProgressed(event(0.5f)) }
        back { it.onBackPressed() }
        rule.onNodeWithText("First page").assertExists()
        rule.onNodeWithText("Sub page").assertDoesNotExist()
    }

    private fun event(progress: Float) = BackEventCompat(0f, 0f, progress, BackEventCompat.EDGE_LEFT)

    private fun back(action: (androidx.activity.OnBackPressedDispatcher) -> Unit) {
        scenario!!.onActivity { action(it.onBackPressedDispatcher) }
        rule.waitForIdle()
    }
}

package com.xenostar.zapfast.sample

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.BackEventCompat
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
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
        rule.onNodeWithText("Calls page").assertIsDisplayed()
    }

    @Test
    fun conversationDropsWhatIsSent() {
        open("conversation")
        rule.onAllNodes(hasSetTextAction()).onFirst().performTextInput("Hi")
        rule.onNodeWithContentDescription("Send").performClick()
        rule.onNodeWithContentDescription("Record voice message").assertExists()
        assertEquals(0, rule.onAllNodes(hasText("Hi")).fetchSemanticsNodes().size)
    }

    @Test
    fun linkShowsAMadeUpCodeAndThenLinks() {
        open("link")
        rule.onNodeWithText("Get code").performScrollTo().performClick()
        rule.onNodeWithText("ZAPF-AST0").assertExists()
        rule.mainClock.advanceTimeBy(4_000)
        rule.onNodeWithText("Linked").assertExists()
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

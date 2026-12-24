package com.xenostar.zapfast.feature.onboarding

import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedDispatcher
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.testing.setAnimatorScale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Android's duration scale, which a running animation follows. */
private class Scale : MotionDurationScale {
    override var scaleFactor = 1f
}

private const val WELCOME = "Welcome"
private const val PERMISSIONS = "Permissions"
private const val LINK = "Link"
private const val LINKED = "Linked"
private const val MAIN = "Main"

/** A second, in frames: whatever happened, taps work again by then. */
private const val A_SECOND = 62

/**
 * AC-3 to AC-5 and AC-14 (spec 027): how the screens change places, and when they take taps. Each screen is one large
 * button with its name, so a tap anywhere tells which screen took it.
 */
@RunWith(AndroidJUnit4::class)
class OnboardingMovesTest {
    private val scale = Scale()

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>(scale)

    private val stack = mutableStateListOf<OnboardingKey>(WelcomeKey)
    private val taps = mutableListOf<String>()
    private var direction by mutableStateOf(LayoutDirection.Ltr)
    private var size by mutableStateOf(DpSize(390.dp, 844.dp))

    @After
    fun restore() = setAnimatorScale(1f)

    private var background = Color.Unspecified

    @Composable
    private fun Screen(name: String) = Box(Modifier.fillMaxSize().clickable { taps += name }) { Text(name) }

    @Composable
    private fun Screens() = ZapTheme(source = SchemeSource.Preview) {
        background = MaterialTheme.colorScheme.background
        CompositionLocalProvider(LocalLayoutDirection provides direction) {
            Box(Modifier.wrapContentSize(Alignment.TopStart, unbounded = true).size(size)) {
                OnboardingScreens(
                    stack,
                    onBack = { stack.removeAt(stack.lastIndex) },
                    welcome = { Screen(WELCOME) },
                    permissions = { Screen(PERMISSIONS) },
                    link = { Screen(LINK) },
                    syncing = { Screen(LINKED) },
                    main = { Screen(MAIN) }
                )
            }
        }
    }

    private fun show(vararg keys: OnboardingKey) {
        stack.clear()
        stack += keys
        rule.mainClock.autoAdvance = false
        rule.setContent { Screens() }
        frames(5) { }
    }

    private fun <T> frames(count: Int, look: () -> T): List<T> = List(count) {
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeByFrame()
        look()
    }

    private fun node(name: String) = rule.onAllNodesWithText(name).fetchSemanticsNodes().firstOrNull()

    /** Where a screen's name is, or null while TalkBack does not find it. */
    private fun x(name: String) = node(name)?.boundsInRoot?.left

    /** A tap in the middle; the screen that took it, if any. */
    private fun tap(): String? {
        val before = taps.size
        rule.onRoot().performTouchInput { click(Offset(300f, 500f)) }
        return taps.getOrNull(before)
    }

    /** Taps in every frame: nothing reacts at first, then only [name], and by the end of a second it does. */
    private fun assertOpensUp(what: String, name: String) {
        val seen = mutableListOf<String?>()
        frames(A_SECOND + 20) {
            val tapped = tap()
            // Not before the move has ended: the screen that reacts stands in its place.
            if (tapped != null && seen.all { it == null }) assertEquals("$what: still moving", 0f, x(tapped))
            seen += tapped
        }
        val first = seen.indexOfFirst { it != null }
        assertTrue("$what: no tap works any more", first in 1..A_SECOND)
        assertTrue("$what: $seen", seen.drop(first).all { it == name })
    }

    private fun back(action: (OnBackPressedDispatcher) -> Unit) {
        rule.runOnUiThread { action(rule.activity.onBackPressedDispatcher) }
        frames(2) { }
    }

    private fun event(progress: Float) = BackEventCompat(0f, 0f, progress, BackEventCompat.EDGE_LEFT)

    private fun hold(progress: Float) {
        back { it.dispatchOnBackStarted(event(0f)) }
        back { it.dispatchOnBackProgressed(event(progress)) }
    }

    // --- How they move ---

    /** AC-3: a short way from the side, and back the same way. */
    @Test
    fun aStepComesFromTheSideAndGoesBack() {
        show(WelcomeKey)
        stack += PermissionsKey
        val coming = frames(A_SECOND) { x(PERMISSIONS) }.filterNotNull()
        assertTrue("$coming", coming.first() in 30f..61f && coming.last() == 0f)
        assertNull("what leaves is not read", x(WELCOME))
        stack.removeAt(1)
        val returning = frames(A_SECOND) { x(WELCOME) }.filterNotNull()
        assertTrue("$returning", returning.first() in -61f..-30f && returning.last() == 0f)
    }

    @Test
    fun rightToLeftTheSideIsTheOther() {
        direction = LayoutDirection.Rtl
        show(WelcomeKey)
        val rest = x(WELCOME)!!
        stack += PermissionsKey
        val coming = frames(A_SECOND) { x(PERMISSIONS) }.filterNotNull()
        assertTrue("$coming", coming.first() < rest - 30f || coming.first() < coming.last() - 30f)
    }

    /** "You're linked" takes everything's place, as the next step. */
    @Test
    fun linkedComesAsAStep() {
        show(WelcomeKey, PermissionsKey, LinkKey)
        stack.clear()
        stack += SyncKey
        val coming = frames(A_SECOND) { x(LINKED) }.filterNotNull()
        assertTrue("$coming", coming.first() in 30f..61f && coming.last() == 0f)
    }

    /**
     * AC-4: the main screens fade in and out in their place. They grow from 92 %, so the name starts to the side and
     * lower down as well, which a step from the side does not do.
     */
    @Test
    fun theMainScreensFade() {
        fun fades(name: String) {
            val seen = frames(A_SECOND) { node(name)?.boundsInRoot }.filterNotNull()
            assertTrue("$name $seen", seen.first().top > 30f && seen.last().top == 0f)
        }
        show(SyncKey)
        stack.clear()
        stack += MainKey
        fades(MAIN)
        stack.clear()
        stack += LinkKey
        fades(LINK)
        stack.clear()
        stack += MainKey
        fades(MAIN)
    }

    /** AC-3: the gesture moves both screens; let go early, everything is as before. */
    @Test
    fun theBackGesture() {
        show(WelcomeKey, PermissionsKey, LinkKey)
        hold(0.6f)
        val held = frames(10) { x(LINK) to stack.size }
        assertEquals(1, held.distinct().size)
        assertTrue("$held", held.last().first!! > 5f)
        back { it.dispatchOnBackCancelled() }
        frames(A_SECOND) { }
        assertEquals(0f, x(LINK))
        assertEquals(listOf(WelcomeKey, PermissionsKey, LinkKey), stack.toList())
        hold(0.6f)
        back { it.onBackPressed() }
        frames(A_SECOND) { }
        assertEquals(0f, x(PERMISSIONS))
        assertEquals(listOf(WelcomeKey, PermissionsKey), stack.toList())
    }

    /** AC-4: found linked while Link still slides in: the chats are there in the end, and nothing else. */
    @Test
    fun aMoveReplacedByAnother() {
        show(WelcomeKey, PermissionsKey)
        stack += LinkKey
        frames(8) { }
        stack.clear()
        stack += MainKey
        frames(A_SECOND) { }
        assertEquals(0f, x(MAIN))
        assertNull(x(LINK))
        assertNull(x(PERMISSIONS))
    }

    /** The app's colour is behind the screens, whatever they do. */
    @Test
    fun theBackgroundStays() {
        show(WelcomeKey)
        fun edge() = rule.onRoot().captureToImage().toPixelMap().let { it[it.width - 2, it.height / 2] }
        val colour = edge()
        assertEquals("the app's own", background, colour)
        stack += PermissionsKey
        assertTrue(frames(30) { edge() }.all { it == colour })
        stack.clear()
        stack += MainKey
        assertTrue(frames(30) { edge() }.all { it == colour })
    }

    // --- When they take taps (the riskiest rule: a guard that never lets go locks the user out) ---

    @Test
    fun aStepForwardAndBack() {
        show(WelcomeKey)
        assertEquals(WELCOME, tap())
        stack += PermissionsKey
        frames(1) { }
        assertOpensUp("forward", PERMISSIONS)
        stack.removeAt(1)
        frames(1) { }
        assertOpensUp("back", WELCOME)
    }

    @Test
    fun aGestureHeldThenLetGo() {
        show(WelcomeKey, PermissionsKey)
        frames(A_SECOND) { }
        hold(0.5f)
        assertTrue("held, nothing reacts", frames(40) { tap() }.all { it == null })
        back { it.dispatchOnBackCancelled() }
        assertOpensUp("let go", PERMISSIONS)
    }

    @Test
    fun aGestureCompleted() {
        show(WelcomeKey, PermissionsKey)
        frames(A_SECOND) { }
        hold(0.5f)
        back { it.onBackPressed() }
        assertOpensUp("completed", WELCOME)
    }

    @Test
    fun backDuringAStep() {
        show(WelcomeKey)
        stack += PermissionsKey
        frames(6) { }
        stack.removeAt(1)
        frames(1) { }
        assertOpensUp("turned back", WELCOME)
    }

    @Test
    fun anotherMoveDuringAStep() {
        show(WelcomeKey, PermissionsKey)
        stack += LinkKey
        frames(6) { }
        stack.clear()
        stack += MainKey
        frames(1) { }
        assertOpensUp("replaced", MAIN)
        stack.clear()
        stack += LinkKey
        frames(6) { }
        stack.clear()
        stack += SyncKey
        frames(6) { }
        stack.clear()
        stack += MainKey
        frames(1) { }
        assertOpensUp("replaced twice", MAIN)
    }

    /** Two gestures in a row, the second before the first has come to rest. */
    @Test
    fun aSecondGestureAtOnce() {
        show(WelcomeKey, PermissionsKey)
        frames(A_SECOND) { }
        hold(0.5f)
        back { it.dispatchOnBackCancelled() }
        frames(3) { }
        hold(0.3f)
        back { it.dispatchOnBackCancelled() }
        assertOpensUp("let go twice", PERMISSIONS)
    }

    /** Rotation as the app has it: the activity stays, the window gets another size in the middle of a move. */
    @Test
    fun rotationDuringAStep() {
        show(WelcomeKey)
        stack += PermissionsKey
        frames(6) { }
        size = DpSize(700.dp, 390.dp)
        frames(1) { }
        assertOpensUp("rotated", PERMISSIONS)
        assertEquals(0f, x(PERMISSIONS))
    }

    /** Dark mode and a new font size make the activity, and with it the screens, anew: also in the middle of a move. */
    @Test
    fun madeAnewDuringAStep() {
        val restorer = StateRestorationTester(rule)
        rule.mainClock.autoAdvance = false
        restorer.setContent { Screens() }
        frames(5) { }
        stack += PermissionsKey
        frames(6) { }
        restorer.emulateSavedInstanceStateRestore()
        frames(A_SECOND) { }
        assertEquals(0f, x(PERMISSIONS))
        assertEquals(PERMISSIONS, tap())
        stack.clear()
        stack += MainKey
        frames(6) { }
        restorer.emulateSavedInstanceStateRestore()
        frames(A_SECOND) { }
        assertEquals(MAIN, tap())
    }

    // --- Reduced motion ---

    @Test
    fun withReducedMotionAScreenIsSimplyThere() {
        setAnimatorScale(0f)
        scale.scaleFactor = 0f
        show(WelcomeKey)
        stack += PermissionsKey
        assertEquals(listOf(0f), frames(10) { x(PERMISSIONS) }.filterNotNull().distinct())
        assertEquals(PERMISSIONS, tap())
        stack.clear()
        stack += MainKey
        assertEquals(listOf(0f), frames(10) { node(MAIN)?.boundsInRoot?.top }.filterNotNull().distinct())
        assertEquals(MAIN, tap())
    }

    @Test
    fun switchedOnDuringAStepTheEndShowsAtOnce() {
        show(WelcomeKey)
        stack += PermissionsKey
        frames(6) { }
        assertTrue(x(PERMISSIONS)!! > 0f)
        setAnimatorScale(0f)
        scale.scaleFactor = 0f
        frames(2) { }
        assertEquals(0f, x(PERMISSIONS))
        frames(3) { }
        assertEquals(PERMISSIONS, tap())
    }
}

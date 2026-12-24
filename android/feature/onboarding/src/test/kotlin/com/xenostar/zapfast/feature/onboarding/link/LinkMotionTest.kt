package com.xenostar.zapfast.feature.onboarding.link

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.testing.setAnimatorScale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val HEADING = "Link your account"
private const val NUMBER = "Phone number on WhatsApp"
private const val WAITING = "Waiting for your phone…"
private const val QR_ONLY = "WhatsApp is on this same phone?"
private const val FIRST_STEP = "Open WhatsApp on your primary phone"
private const val HALF_WAY = 4
private const val REST = 60

/** AC-7 to AC-9 and AC-14 (spec 027): the Link screen's tabs, code card and refresh icon, frame by frame. */
@RunWith(AndroidJUnit4::class)
class LinkMotionTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private var font by mutableStateOf(1f)
    private var requests = 0
    private var state by mutableStateOf(
        LinkUiState(
            country = COUNTRIES[1],
            number = "4155550132",
            qr = ShownQr("qr-1", 14),
            status = LinkStatusLine.Waiting,
            ready = true
        )
    )

    @After
    fun restore() = setAnimatorScale(1f)

    private fun show() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f, font)) {
                ZapTheme(source = SchemeSource.Preview) {
                    Box(Modifier.size(390.dp, 844.dp)) {
                        LinkScreen(
                            state,
                            LinkActions(onTab = { state = state.copy(tab = it) }, onGetCode = { requests++ })
                        )
                    }
                }
            }
        }
        frames(5) { }
    }

    private fun <T> frames(count: Int, look: () -> T): List<T> = List(count) {
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeByFrame()
        look()
    }

    private fun top(text: String) = rule.onAllNodesWithText(text).fetchSemanticsNodes().firstOrNull()?.positionInRoot?.y

    private fun choose(tab: LinkTab) {
        state = state.copy(tab = tab)
    }

    // --- The tabs ---

    @Test
    fun atTheTopNothingAboveTheContentsMoves() {
        show()
        fun above() = listOf(HEADING, "Pairing code", "QR code", "STEP 2 OF 2").map { top(it) }
        val still = above()
        choose(LinkTab.Qr)
        val there = frames(REST) { above() }
        assertTrue("$there", there.all { it == still })
        assertNotNull(top(QR_ONLY))
        choose(LinkTab.Code)
        assertTrue(
            frames(REST) { listOf(HEADING, "Pairing code", "QR code", "STEP 2 OF 2").map { top(it) } }.all {
                it ==
                    still
            }
        )
        assertNotNull(top(NUMBER))
    }

    /** Half-way both are drawn, but only the new contents can be read and tapped; the status card goes with its tab. */
    @Test
    fun whatLeavesIsNeitherReadNorTapped() {
        show()
        val button = rule.onNode(hasText("Get code") and hasClickAction()).fetchSemanticsNode().boundsInRoot.center
        assertNotNull(top(WAITING))
        choose(LinkTab.Qr)
        frames(HALF_WAY) { }
        assertNull(top(NUMBER))
        assertNull(top(WAITING))
        assertNotNull(top(QR_ONLY))
        rule.onRoot().performTouchInput { click(button) }
        frames(2) { }
        assertEquals("a late tap on \"Get code\"", 0, requests)
        choose(LinkTab.Code)
        frames(HALF_WAY) { }
        assertNull(top(QR_ONLY))
        assertNotNull(top(WAITING))
    }

    /** It is a fade: half-way the QR code's white is neither there nor away. */
    @Test
    fun theNewContentsFadeIn() {
        show()
        fun white() = rule.onRoot().captureToImage().toPixelMap()[390, 720]
        val before = white()
        choose(LinkTab.Qr)
        val seen = frames(REST) { white() }
        assertTrue("$before $seen", seen.last() != before && seen.distinct().size > 5)
        choose(LinkTab.Code)
        val back = frames(REST) { white() }
        assertTrue("$back", back.last() == before && back.distinct().size > 5)
    }

    /** The button is disabled while a request runs and gone with the code: a tap in between asks for nothing. */
    @Test
    fun aTapAsTheCodeComesAsksForNothing() {
        show()
        val button = rule.onNode(hasText("Get code") and hasClickAction()).fetchSemanticsNode().boundsInRoot.center
        state = state.copy(pending = true)
        frames(3) { }
        code("K7QX29MD")
        rule.onRoot().performTouchInput { click(button) }
        frames(3) { }
        rule.onRoot().performTouchInput { click(button) }
        frames(REST) { }
        assertEquals(0, requests)
    }

    @Test
    fun quickTapsEndOnTheLastTab() {
        show()
        for (tab in listOf(LinkTab.Qr, LinkTab.Code, LinkTab.Qr)) {
            choose(tab)
            frames(2) { }
        }
        frames(REST) { }
        assertNotNull(top(QR_ONLY))
        assertNull(top(NUMBER))
        assertNull(top(WAITING))
    }

    /** "Use a pairing code instead" is the last thing on the QR tab: at 200 % the page is scrolled to reach it. */
    @Test
    fun aScrolledPageStandsAtTheNewEnd() {
        font = 2f
        show()
        choose(LinkTab.Qr)
        frames(REST) { }
        rule.onRoot().performTouchInput {
            repeat(12) {
                down(center)
                repeat(4) { moveBy(Offset(0f, -100f)) }
                up()
            }
        }
        frames(REST * 2) { }
        assertTrue("scrolled: ${top(HEADING)}", top(HEADING)!! < 0f)
        rule.onNode(hasText("Use a pairing code instead") and hasClickAction()).performTouchInput { click(center) }
        // At once at the new end, not only when the old contents are gone.
        val stands = frames(REST) { top(HEADING) }
        assertEquals("$stands", 1, stands.drop(1).distinct().size)
        assertEquals(LinkTab.Code, state.tab)
        assertNotNull(top("Type the code above"))
    }

    // --- The code card ---

    private fun code(text: String?) {
        state = state.copy(code = text?.let { ShownCode(it, 52) }, pending = false, codeExpired = false)
    }

    /** The steps below only move down, and never past their place. */
    @Test
    fun theCardOpensFromTheButton() {
        show()
        val before = top(FIRST_STEP)!!
        code("K7QX29MD")
        val tops = listOf(before) + frames(REST) { top(FIRST_STEP)!! }
        val steps = tops.zipWithNext { a, b -> b - a }
        assertTrue("$tops", steps.all { it >= 0f } && steps.count { it > 0.5f } > 5 && tops.last() > before + 50f)
        assertNotNull(top("K7QX-29MD"))
        assertEquals("the button is gone", 0, rule.onAllNodesWithText("Get code").fetchSemanticsNodes().size)
    }

    private fun assertAtOnce(what: String, change: () -> Unit) {
        change()
        val tops = frames(30) { top(FIRST_STEP)!! }
        assertEquals("$what: $tops", 1, tops.drop(1).distinct().size)
    }

    @Test
    fun everyOtherChangeOfTheCardIsAtOnce() {
        show()
        code("K7QX29MD")
        frames(REST) { }
        assertAtOnce("another code in the open card") { code("ABCD2345") }
        assertNotNull(top("ABCD-2345"))
        assertAtOnce("expired") { state = state.copy(code = null, codeExpired = true) }
        assertNotNull(top("Code expired"))
        assertAtOnce("a code after it") { code("EFGH6789") }
        assertAtOnce("the number changed") { code(null) }
        assertNull(top("EFGH-6789"))
        assertAtOnce("expired without a code") { state = state.copy(codeExpired = true) }
    }

    /** A renewal takes the card away for a moment, as before; it opens again with the new code. */
    @Test
    fun aRenewedCodeOpensAgain() {
        show()
        code("K7QX29MD")
        frames(REST) { }
        val open = top(FIRST_STEP)!!
        state = state.copy(code = null, pending = true)
        frames(20) { }
        val closed = top(FIRST_STEP)!!
        code("ABCD2345")
        val tops = frames(REST) { top(FIRST_STEP)!! }
        assertTrue("$closed $tops $open", tops.first() < open && tops.last() == open && tops.distinct().size > 5)
    }

    @Test
    fun aCodeThatCameOnTheOtherTabIsThere() {
        show()
        choose(LinkTab.Qr)
        frames(REST) { }
        code("K7QX29MD")
        frames(5) { }
        choose(LinkTab.Code)
        assertEquals(1, frames(REST) { top(FIRST_STEP) }.filterNotNull().distinct().size)
        assertNotNull(top("K7QX-29MD"))
    }

    /** The open country list does not outlive the screen. */
    @Test
    fun linkingClosesTheCountryList() {
        // The list is a window of its own, which only a running clock draws; nothing on Link turns without motion.
        setAnimatorScale(0f)
        show()
        rule.mainClock.autoAdvance = true
        rule.onNodeWithText("+1").performClick()
        rule.waitForIdle()
        assertTrue(rule.onAllNodesWithText("Other code…").fetchSemanticsNodes().isNotEmpty())
        state = state.copy(status = LinkStatusLine.Linked)
        rule.waitForIdle()
        assertTrue(rule.onAllNodesWithText("Other code…").fetchSemanticsNodes().isEmpty())
    }

    // --- The refresh icon ---

    private var angle = 0f
    private var payload by mutableStateOf<String?>("qr-1")

    private fun showTurn() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                payload?.let {
                    val turn = refreshTurn(it)
                    angle = turn.value
                    Text("$it ${turn.value}")
                }
            }
        }
        frames(5) { }
    }

    private fun angles(count: Int = REST) = frames(count) { angle }

    @Test
    fun anotherCodeTurnsTheIconOnce() {
        showTurn()
        assertTrue("the first code", angles().all { it == 0f })
        payload = "qr-2"
        val seen = angles(150)
        assertTrue("$seen", seen.max() > 300f && seen.last() == 0f)
        val turning = seen.takeWhile { it < 359f }
        assertTrue("one way, no bounce: $seen", turning.zipWithNext().all { (a, b) -> b >= a })
        assertTrue("then it rests", angles().all { it == 0f })
        payload = "qr-3"
        assertTrue("and again", angles(150).max() > 300f)
    }

    /** After a pause without a code, the next one is a first one. */
    @Test
    fun aCodeAfterAPauseDoesNotTurnIt() {
        showTurn()
        payload = null
        frames(10) { }
        payload = "qr-2"
        assertTrue(angles().all { it == 0f })
    }

    /** What changed while the user was in another app did not change on screen; the next change does turn it. */
    @Test
    fun aCodeThatCameWhileAwayDoesNotTurnIt() {
        showTurn()
        rule.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        frames(3) { }
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        payload = "qr-2"
        assertTrue(angles().all { it == 0f })
        payload = "qr-3"
        assertTrue(angles(150).max() > 300f)
    }

    // --- Reduced motion ---

    @Test
    fun withReducedMotionEverythingIsAtOnce() {
        setAnimatorScale(0f)
        show()
        assertAtOnce("the card") { code("K7QX29MD") }
        choose(LinkTab.Qr)
        frames(2) { }
        assertNull(top(NUMBER))
        assertNotNull(top(QR_ONLY))
    }

    @Test
    fun switchedOnInTheMiddleTheEndShowsAtOnce() {
        show()
        code("K7QX29MD")
        frames(HALF_WAY) { }
        setAnimatorScale(0f)
        frames(2) { }
        assertEquals(1, frames(20) { top(FIRST_STEP) }.distinct().size)
        setAnimatorScale(1f)
        frames(REST) { }
        choose(LinkTab.Qr)
        frames(HALF_WAY) { }
        setAnimatorScale(0f)
        frames(2) { }
        assertNull(top(NUMBER))
        assertNotNull(top(QR_ONLY))
    }

    @Test
    fun withReducedMotionTheIconRests() {
        setAnimatorScale(0f)
        showTurn()
        payload = "qr-2"
        assertTrue(angles().all { it == 0f })
    }
}

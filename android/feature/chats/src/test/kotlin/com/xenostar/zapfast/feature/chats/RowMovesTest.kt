package com.xenostar.zapfast.feature.chats

import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.IntOffset
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.motion.zapEffects
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.testing.setAnimatorScale
import kotlin.math.abs
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val FRAME_NANOS = 16_000_000L

/** A row's height in pixels. */
private const val ROW = 144

/** Left of the letters in a row's picture. */
private const val INSIDE_A_PICTURE = 50

/** AC-3 to AC-5, AC-12 and AC-13 (spec 026): how rows get to their place, frame by frame, and where the list stands. */
@RunWith(AndroidJUnit4::class)
class RowMovesTest {
    @get:Rule
    val rule = createComposeRule()

    private val list = LazyListState()
    private val moves = RowMoves()
    private val opened = mutableListOf<String>()
    private var rows by mutableStateOf(List(40) { row(it) })
    private var subtitle by mutableStateOf<ChatsSubtitle?>(null)

    @After
    fun restore() = setAnimatorScale(1f)

    private fun row(n: Int) =
        sampleRows.first { it.name == "Lena Fischer" }.copy(id = ChatId("c$n"), name = "Chat $n.", pinned = false)

    private fun show() {
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                SampleChatsScreen(
                    ChatsUiState(subtitle = subtitle, rows = rows),
                    listState = list,
                    moves = moves,
                    onOpenChat = { opened += it.value }
                )
            }
        }
        rule.waitForIdle()
        top(0)?.let { listTop = it.toInt() }
        rule.mainClock.autoAdvance = false
    }

    private fun scrollTo(index: Int, offset: Int = 0) {
        rule.runOnUiThread { runBlocking { list.scrollToItem(index, offset) } }
        frames(5) { }
    }

    /** Chat [n] gets a message: it goes to [place], under any pinned ones. */
    private fun message(n: Int, place: Int = 0) {
        val one = rows.first { it.id.value == "c$n" }
        rows = (rows - one).toMutableList().also { it.add(place, one) }
    }

    private fun top(n: Int): Float? = rule.onAllNodesWithName(n).firstOrNull()?.positionInRoot?.y

    private fun <T> frames(count: Int = 60, look: () -> T): List<T> {
        Snapshot.sendApplyNotifications()
        return List(count) {
            rule.mainClock.advanceTimeByFrame()
            look()
        }
    }

    /** Row [n] goes one way from where it was to where it ends, in more than a few steps and never past it. */
    private fun assertGlides(n: Int, tops: List<Float>) {
        val steps = tops.zipWithNext { a, b -> b - a }.filter { abs(it) > 0.01f }
        val way = tops.last() - tops.first()
        assertTrue("row $n moves: $tops", abs(way) > 10f && steps.size > 5)
        assertTrue("row $n turns or passes its place: $tops", steps.all { it * way > 0f })
        assertTrue("row $n jumps: $tops", steps.maxOf { abs(it) } < abs(way) / 2)
    }

    private fun assertAtTop() = assertEquals(0 to 0, list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset)

    /** Every row of [ns] is drawn only at its old or its new place. */
    private fun assertAtOnce(ns: List<Int>, change: () -> Unit) {
        val old = ns.map(::top)
        change()
        val seen = frames(30) { ns.map(::top) }
        seen.forEach { now ->
            now.forEachIndexed { i, y -> assertTrue("$old $seen", y == old[i] || y == seen.last()[i]) }
        }
    }

    // --- Gliding ---

    @Test
    fun aRowInViewGlidesUpAndTheOthersMakeRoom() {
        show()
        val ns = listOf(4, 0, 3)
        val before = ns.map { top(it)!! }
        message(4)
        val seen = frames { ns.map { top(it)!! } }
        ns.forEachIndexed { i, n -> assertGlides(n, listOf(before[i]) + seen.map { it[i] }) }
        assertEquals("row 5 only made no room", 1, frames(5) { top(5)!! }.distinct().size)
        assertAtTop()
        assertTrue(moves.marks.isEmpty())
    }

    /** Its place on the way is the default speed's effects spring, started with it. */
    @Test
    fun rowsGlideAtTheDefaultSpeed() {
        var spec: TargetBasedAnimation<IntOffset, *>? = null
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                spec = TargetBasedAnimation(zapEffects(), IntOffset.VectorConverter, IntOffset(0, 1000), IntOffset.Zero)
                SampleChatsScreen(ChatsUiState(rows = rows), listState = list, moves = moves)
            }
        }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        val from = top(5)!!
        message(5)
        val tops = frames(40) { top(5)!! }
        val way = from - tops.last()
        val moving = tops.dropWhile { it == from }
        moving.take(12).forEachIndexed { i, y ->
            val left = spec!!.getValueFromNanos((i + 1) * FRAME_NANOS).y / 1000f
            assertEquals("frame $i of $tops", left, (y - tops.last()) / way, 0.03f)
        }
    }

    @Test
    fun theFirstRowGlidesDownWhenItIsUnpinned() {
        rows = listOf(row(0).copy(pinned = true)) + rows.drop(1)
        show()
        val before = listOf(0, 1, 4).map { top(it)!! }
        rows = rows.drop(1).take(4) + row(0) + rows.drop(5)
        val seen = frames { listOf(0, 1, 4).map { top(it)!! } }
        listOf(0, 1, 4).forEachIndexed { i, n -> assertGlides(n, listOf(before[i]) + seen.map { it[i] }) }
        assertAtTop()
    }

    @Test
    fun neighboursSwapAndTheOneThatGoesUpIsOnTop() {
        show()
        message(1)
        frames(2) { }
        assertEquals(setOf("c1"), moves.marks.keys)
        val seen = frames { top(1)!! to top(0)!! }
        assertTrue(seen.last().first < seen.last().second)
        assertAtTop()
    }

    /** Out of view it does not fly across the list: it is at its place from the first frame, and fades in. */
    @Test
    fun aRowFromOutOfViewFadesInAtItsPlace() {
        show()
        val place = top(0)!!
        message(30)
        val seen = frames(40) { Triple(top(30), top(0)!!, moves.marks["c30"]?.fade?.value) }
        assertTrue("$seen", seen.mapNotNull { it.first }.all { abs(it - place) < 1f })
        assertGlides(0, listOf(place) + seen.map { it.second })
        val fade = seen.mapNotNull { it.third }
        assertTrue("$fade", fade.first() < 0.1f && fade.max() > 0.99f && fade.zipWithNext().all { (a, b) -> b >= a })
        assertAtTop()
    }

    /** What is drawn: the row's picture comes in over several frames, from out of view, new, and in a short list. */
    @Test
    fun aRowThatComesInIsSeenToFade() {
        show()
        assertFadesIn(place = 0) { message(30) }
        assertFadesIn(place = 0) { rows = listOf(row(99)) + rows }
        rows = rows.take(2)
        frames { }
        assertFadesIn(place = 2) { rows = rows + row(98) }
    }

    /** The colour inside the picture of the row at [place], where the row has not been before. */
    private fun assertFadesIn(place: Int, change: () -> Unit) {
        val y = (listTop + place * ROW + ROW / 2)
        change()
        val seen = frames(40) { rule.onRoot().captureToImage().toPixelMap()[INSIDE_A_PICTURE, y] }
        assertTrue("$seen", seen.first() != seen.last() && seen.distinct().size > 4)
    }

    private var listTop = 0

    @Test
    fun aNewChatFadesInAndOneThatLeavesClosesItsGap() {
        show()
        val place = top(0)!!
        rows = listOf(row(99)) + rows
        val seen = frames { top(99) to top(0)!! }
        assertTrue(seen.mapNotNull { it.first }.all { abs(it - place) < 1f })
        assertGlides(0, listOf(place) + seen.map { it.second })
        val before = top(3)!!
        rows = rows.filter { it.id.value != "c1" }
        assertGlides(3, listOf(before) + frames { top(3)!! })
        assertAtTop()
    }

    /** The second change comes four frames into the first glide. */
    @Test
    fun aSecondChangeGoesOnFromWhereTheRowsAre() {
        show()
        message(5)
        val first = frames(6) { listOf(top(5)!!, top(6)!!, top(0)!!) }
        message(6)
        val seen = first + frames { listOf(top(5)!!, top(6)!!, top(0)!!) }
        // In the frame of the second change a row goes on at about its pace: the first step of its new way, no more.
        for (i in 0..2) {
            val tops = seen.map { it[i] }
            val step = abs(tops[first.size] - tops[first.size - 1])
            val way = abs(tops.last() - tops[first.size - 1])
            val before = abs(tops[first.size - 1] - tops[first.size - 2])
            assertTrue("row $i, $step of $way after $before: $tops", step <= before + way * 0.2f)
        }
        assertTrue(seen.last()[1] < seen.last()[0] && seen.last()[0] < seen.last()[2])
        assertAtTop()
    }

    /** Two busy chats take turns: the second message restores the old order. */
    @Test
    fun goingBackToTheOldOrderGlidesToo() {
        show()
        message(1)
        val first = frames(5) { top(0)!! }
        message(0)
        val back = frames { top(0)!! }
        assertTrue("$first $back", abs(back.first() - first.last()) < 60f && back.distinct().size > 5)
        assertAtTop()
    }

    /** The row on its way covers the ones it passes: only its own letters show where they cross. */
    @Test
    fun theMovingRowCoversTheOthers() {
        show()
        message(5)
        var crossings = 0
        frames(14) {
            val y5 = top(5)!!
            val other = (0..4).firstOrNull { abs(top(it)!! - y5) < 40f } ?: return@frames
            val alone = moves.marks["c5"] != null
            assertTrue("row $other shows through", alone && background(y5) == 1)
            crossings++
        }
        assertTrue("$crossings crossings", crossings > 0)
    }

    /** How many colours lie in the row's empty strip, right of its avatar's edge and above its words. */
    private fun background(top: Float): Int {
        val map: PixelMap = rule.onRoot().captureToImage().toPixelMap()
        val y = (top + 4).toInt().coerceIn(0, map.height - 1)
        return (0 until map.width step 8).map { map[it, y] }.distinct().size
    }

    // --- At once ---

    @Test
    fun theFirstListIsSimplyThere() {
        val all = rows
        rows = emptyList()
        show()
        rows = all
        val seen = frames(20) { top(2) }.filterNotNull()
        assertEquals("$seen", 1, seen.distinct().size)
    }

    @Test
    fun whileSyncingRowsDoNotGlide() {
        subtitle = ChatsSubtitle.Syncing(20)
        show()
        assertAtOnce(listOf(0, 3, 5)) { message(5) }
        assertAtTop()
    }

    /** A chat that leaves is gone at once: it does not fade out behind the row that took its place. */
    @Test
    fun whileSyncingAChatThatLeavesIsGoneAtOnce() {
        subtitle = ChatsSubtitle.Syncing(20)
        // Longer than the others, so its words would show beside theirs.
        rows = rows.map { if (it.id.value == "c2") it.copy(name = "Chat 2. The long name of a group") else it }
        show()
        rows = rows.filter { it.id.value != "c2" }
        val from = top(2)!!.toInt()
        val seen = frames(20) { strip(from, from + ROW) }
        val changed = seen.map { differs(it, seen.last()) }
        assertTrue("changed pixels, frame by frame: $changed", changed.drop(1).all { it == 0 })
    }

    /** The colours of the screen from [top] down to [bottom], every few pixels. */
    private fun strip(top: Int, bottom: Int) = rule.onRoot().captureToImage().toPixelMap().let { map ->
        (top until bottom step 3).flatMap { y -> (0 until map.width step 4).map { x -> map[x, y] } }
    }

    private fun differs(a: List<Color>, b: List<Color>) = a.zip(b).count { (one, other) -> one != other }

    @Test
    fun aChangedPreviewOrBadgeMovesNothing() {
        show()
        val before = List(6) { top(it) }
        rows = rows.map { if (it.id.value == "c2") it.copy(unread = Badge.Count(3), preview = Preview.Typing) else it }
        assertTrue(frames(20) { List(6) { top(it) } }.all { it == before })
    }

    // --- Where the list stands ---

    @Test
    fun atTheTopUnderPinnedChatsTheChatIsInView() {
        rows = rows.mapIndexed { i, r -> if (i < 2) r.copy(pinned = true) else r }
        show()
        message(30, place = 2)
        frames { }
        assertAtTop()
        assertTrue(top(1)!! < top(30)!! && top(30)!! < top(2)!!)
    }

    @Test
    fun atTheTopTheFirstChatLeaves() {
        show()
        val before = top(1)!!
        rows = rows.drop(1)
        assertGlides(1, listOf(before) + frames { top(1)!! })
        assertAtTop()
    }

    /** The first row partly hidden: the list goes to its top, with the whole first row in view, without a glide. */
    @Test
    fun partlyHiddenTheListGoesToItsTopAtOnce() {
        for (change in listOf({ message(5) }, { message(30) }, { rows = rows.drop(1) })) {
            if (rule.mainClock.autoAdvance) show()
            scrollTo(0, 50)
            assertEquals(50, list.firstVisibleItemScrollOffset)
            assertAtOnce(listOf(2, 3), change)
            assertAtTop()
        }
    }

    /** Further down the rows above the gap stay, and the ones below close it. */
    @Test
    fun furtherDownOnlyTheGapCloses() {
        show()
        scrollTo(12, 30)
        val above = listOf(12, 13, 14).map { top(it)!! }
        val below = top(17)!!
        message(15)
        val seen = frames { listOf(12, 13, 14).map { top(it) } to top(17)!! }
        assertTrue("the rows above stay", seen.all { it.first == above })
        assertGlides(17, listOf(below) + seen.map { it.second })
        assertEquals(13 to 30, list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset)
    }

    /** Compose keeps the row that leaves for a while, partly over the first one in view: nothing of it may show. */
    @Test
    fun theRowThatLeavesDoesNotShowOverTheFirstOne() {
        val edge = topOfTheList()
        scrollTo(12, 100)
        val last = top(14)!!.toInt() - 1
        val before = strip(edge, last)
        message(15)
        val changed = frames(30) { differs(strip(edge, last), before) }
        assertTrue("changed pixels, frame by frame: $changed", changed.all { it == 0 })
    }

    private fun topOfTheList(): Int {
        show()
        return top(0)!!.toInt()
    }

    /** The first chat in view gets the message: the list does not follow it, and the gap closes at once. */
    @Test
    fun furtherDownTheListDoesNotFollowItsFirstRow() {
        show()
        scrollTo(12, 30)
        val place = top(12)!!
        message(12)
        frames(30) { }
        assertEquals("row 13 took its place", place, top(13)!!, 1f)
        assertEquals(13, list.firstVisibleItemIndex)
    }

    @Test
    fun furtherDownEveryRowMovesAndTheListStays() {
        subtitle = ChatsSubtitle.Syncing(20)
        show()
        scrollTo(12, 30)
        rows = rows.reversed()
        frames(30) { }
        assertTrue("${list.firstVisibleItemIndex}", list.firstVisibleItemIndex > 5)
    }

    /** A finger scrolls: the first row in view may not take the list with it. Once it lets go, the order is right. */
    @Test
    fun whileScrollingTheListDoesNotFollowItsFirstRow() {
        show()
        scrollTo(12, 30)
        rule.onRoot().performTouchInput {
            down(center)
            repeat(3) { moveBy(Offset(0f, -20f)) }
        }
        frames(2) { }
        assertTrue(list.isScrollInProgress)
        val index = list.firstVisibleItemIndex
        val offset = list.firstVisibleItemScrollOffset
        message(index)
        frames(10) { }
        assertEquals(index to offset, list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset)
        assertNotNull("still there", top(index))
        rule.onRoot().performTouchInput { up() }
        frames { }
        assertEquals("c$index", rows.first().id.value)
        assertNull("gone to the top", top(index))
        assertEquals(index + 1, list.firstVisibleItemIndex)
    }

    /** The held order holds back nothing else: a preview changes under a resting finger. */
    @Test
    fun whileTheOrderIsHeldARowStillChanges() {
        show()
        scrollTo(12, 30)
        rule.onRoot().performTouchInput {
            down(center)
            repeat(3) { moveBy(Offset(0f, -20f)) }
        }
        frames(2) { }
        message(list.firstVisibleItemIndex)
        rows = rows.map { if (it.id.value == "c15") it.copy(preview = Preview.Typing) else it }
        frames(5) { }
        rule.onAllNodesWithText("typing…", useUnmergedTree = true).assertCountEquals(1)
        rule.onRoot().performTouchInput { up() }
    }

    /** Gone within a moment of a message and back: the row is there, not at the start of its fade. */
    @Test
    fun leavingDuringAFadeLeavesNoMark() {
        show()
        message(30)
        frames(3) { }
        assertTrue(moves.marks.isNotEmpty())
        rule.runOnUiThread { moves.leave(list) }
        assertTrue(moves.marks.isEmpty())
    }

    /** The same with the finger gone and the list still running. */
    @Test
    fun duringAFlingTheListDoesNotFollowItsFirstRow() {
        show()
        scrollTo(8)
        rule.onRoot().performTouchInput {
            down(center)
            repeat(5) { moveBy(Offset(0f, -60f), delayMillis = 10) }
            up()
        }
        frames(3) { }
        assertTrue(list.isScrollInProgress)
        message(list.firstVisibleItemIndex)
        val seen = frames(120) { list.firstVisibleItemIndex }
        assertFalse(list.isScrollInProgress)
        assertTrue("$seen", seen.all { it >= 8 })
    }

    @Test
    fun whileScrollingAnotherRowMayMove() {
        show()
        scrollTo(12, 30)
        rule.onRoot().performTouchInput {
            down(center)
            repeat(3) { moveBy(Offset(0f, -20f)) }
        }
        frames(2) { }
        val first = list.firstVisibleItemIndex
        val offset = list.firstVisibleItemScrollOffset
        val place = top(first)!!
        message(first + 3)
        frames(20) { }
        assertEquals("the first row in view stays", place, top(first)!!, 1f)
        assertEquals(offset, list.firstVisibleItemScrollOffset)
        rule.onRoot().performTouchInput { up() }
    }

    // --- Reduced motion ---

    @Test
    fun withReducedMotionEveryChangeIsInstant() {
        setAnimatorScale(0f)
        show()
        assertAtOnce(listOf(0, 3, 5)) { message(5) }
        assertAtTop()
        scrollTo(12, 30)
        message(16)
        frames(20) { }
        assertEquals(13, list.firstVisibleItemIndex)
    }

    @Test
    fun switchedOnDuringAGlideTheNextChangeIsInstant() {
        show()
        message(5)
        frames(4) { }
        setAnimatorScale(0f)
        frames(40) { }
        assertAtOnce(listOf(0, 3, 7)) { message(7) }
    }

    // --- A finger on a row that moves ---

    /** AC-13: that chat, or nothing. */
    @Test
    fun aPressedRowThatMovesAwayOpensNoOtherChat() {
        show()
        val y = top(3)!! + 40f
        rule.onRoot().performTouchInput { down(Offset(center.x, y)) }
        frames(3) { }
        message(3)
        frames(25) { }
        rule.onRoot().performTouchInput { up() }
        frames(5) { }
        assertTrue("$opened", opened.all { it == "c3" })
    }

    @Test
    fun aPressedRowThatLeavesOpensNothing() {
        show()
        val y = top(3)!! + 40f
        rule.onRoot().performTouchInput { down(Offset(center.x, y)) }
        frames(3) { }
        rows = rows.filter { it.id.value != "c3" }
        frames(25) { }
        rule.onRoot().performTouchInput { up() }
        frames(5) { }
        assertTrue("$opened", opened.isEmpty())
    }

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithName(n: Int) =
        onAllNodes(androidx.compose.ui.test.hasContentDescription("Chat $n.", substring = true)).fetchSemanticsNodes()
}

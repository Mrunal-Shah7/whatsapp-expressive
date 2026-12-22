package com.xenostar.zapfast.feature.conversation

import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.motion.zapSpatial
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.Reaction
import com.xenostar.zapfast.core.model.Receipt
import com.xenostar.zapfast.core.samples.SampleConversations
import com.xenostar.zapfast.core.testing.setAnimatorScale
import com.xenostar.zapfast.feature.conversation.ComposerUi.Mode
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val SECOND = 1_000L
private const val FRAME_NANOS = 16_000_000L

/** 2 dp at the tests' density of 2. */
private const val MOST_PAST = 4f

/** AC-1, AC-2, AC-5, AC-9 and AC-14 (spec 025): what rises, what does not, and where everything is on the way. */
@RunWith(AndroidJUnit4::class)
class RiseTest {
    @get:Rule
    val rule = createComposeRule()

    private val rises = Rises()
    private val list = LazyListState()
    private val here = Session(1, 0L)
    private val sample = SampleConversations.mayaMessages.first()
    private var messages by mutableStateOf<List<ChatMessage>>(emptyList())
    private var typist by mutableStateOf<Pair<String, String>?>(null)
    private var session by mutableStateOf<Session?>(here)
    private var composer by mutableStateOf(ComposerUi())
    private var height by mutableStateOf(844.dp)

    @After
    fun restore() = setAnimatorScale(1f)

    private fun message(n: Int, mine: Boolean = false, text: String = "msg-$n.") = sample.copy(
        id = "n$n",
        timeMs = sample.timeMs + n * SECOND,
        content = MessageContent.Text(text),
        fromMe = mine,
        receipt = if (mine) Receipt.Sent else Receipt.None,
        reactions = emptyList()
    )

    /** The chat with [count] messages, settled; the clock then moves by hand. */
    private fun show(count: Int = 30, group: Boolean = false, last: ChatMessage? = null) {
        messages = List(count) { message(it) }.let { if (last == null) it else it.dropLast(1) + last }
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                val conversation = SampleConversations.mayaConversation.copy(messages = messages)
                Box(Modifier.height(height)) {
                    SampleConversationScreen(
                        mayaState.copy(
                            items = sampleItems(conversation, group, typist),
                            session = session
                        ),
                        listState = list,
                        composer = composer,
                        rises = rises
                    )
                }
            }
        }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
    }

    private fun arrive(vararg new: ChatMessage) {
        messages = messages + new
    }

    /** Where message [n] is drawn: its top and bottom; null while it is not there. */
    private fun place(n: Int): Pair<Float, Float>? =
        rule.onAllNodes(hasContentDescription("msg-$n.", substring = true)).fetchSemanticsNodes().firstOrNull()?.let {
            it.positionInRoot.y to it.positionInRoot.y + it.size.height
        }

    /** Frame by frame, [look]'s answer, until everything has settled. */
    private fun <T> frames(n: Int = 150, look: () -> T): List<T> {
        // The clock is moved by hand, so what the test has just set is handed on by hand too.
        Snapshot.sendApplyNotifications()
        return List(n) {
            rule.mainClock.advanceTimeByFrame()
            look()
        }
    }

    private fun rose(n: Int = 12): Boolean = frames(n) { rises.running.isNotEmpty() }.any { it }

    /** Drawn below its place on the way, at the default spring's pace, and at most 2 dp past it at the end. */
    private fun assertRises(fresh: List<Int>, old: List<Int>) {
        val seen =
            frames {
                // Until it moves the block is clear: nothing of it shows.
                val shows = rises.running.lastOrNull()?.left?.value != 1f
                val bottoms = fresh.map { n -> place(n)?.second.takeIf { shows } }
                Triple(old.map { place(it)?.first }, bottoms, list.atNewest())
            }
        assertTrue("always at the newest", seen.all { it.third })
        assertTrue("nothing is left half-way", rises.running.isEmpty())
        old.forEachIndexed { i, n ->
            val tops = seen.mapNotNull { it.first[i] }
            val end = tops.last()
            assertTrue("message $n passes its place: $tops", tops.all { it >= end - 0.5f })
            assertTrue("message $n goes back: $tops", tops.zipWithNext().all { (a, b) -> b <= a + 0.5f })
        }
        fresh.forEachIndexed { i, n ->
            val bottoms = seen.mapNotNull { it.second[i] }
            val end = bottoms.last()
            assertTrue("message $n does not start below: $bottoms", bottoms.first() > end + 20f)
            assertTrue("message $n goes too far: $bottoms", bottoms.all { it >= end - MOST_PAST - 0.5f })
        }
    }

    // --- What rises ---

    @Test
    fun oneRises() {
        show()
        arrive(message(30))
        assertRises(listOf(30), listOf(29, 28))
    }

    @Test
    fun threeRiseTogether() {
        show()
        arrive(message(30), message(31), message(32))
        assertRises(listOf(30, 31, 32), listOf(29, 28))
    }

    @Test
    fun anOwnOneRises() {
        show()
        arrive(message(30, mine = true))
        assertRises(listOf(30), listOf(29, 28))
    }

    /** Taller than the screen: it ends where it does today, its bottom at the box. */
    @Test
    fun aTallOneRises() {
        show()
        val bottom = place(29)!!.second
        arrive(message(30, text = "msg-30." + "\nline".repeat(60)))
        assertRises(listOf(30), emptyList())
        assertEquals(bottom, place(30)!!.second, 1f)
    }

    /** The list a little further up than the newest message, at rest. */
    private fun moveUp(px: Int) {
        rule.runOnIdle { runBlocking { list.scrollToItem(0, px) } }
        frames(5) { }
        assertEquals(px, list.firstVisibleItemScrollOffset)
    }

    @Test
    fun aPhotoRises() {
        show()
        val photo = SampleConversations.mayaMessages.first { it.id == "m4" }
        val content = (photo.content as MessageContent.Media).copy(caption = "msg-30.")
        arrive(message(30).copy(content = content))
        assertRises(listOf(30), listOf(29, 28))
    }

    /** Trying again makes a new message; the failed one stays where it is. */
    @Test
    fun aRetryRises() {
        show()
        arrive(message(30, mine = true).copy(receipt = Receipt.Failed))
        frames { }
        arrive(message(31, mine = true))
        assertRises(listOf(31), listOf(30, 29))
    }

    /** So near the newest that the list follows: everything glides, also what the list had moved away from the box. */
    @Test
    fun oneRisesHalfABubbleFromTheNewest() {
        show()
        moveUp(30)
        val before = place(29)!!.first
        arrive(message(30))
        val first = frames(1) { place(29)!!.first }.single()
        assertEquals("no jump", before, first, 1f)
        assertRises(listOf(30), listOf(29, 28))
    }

    /** The owner reads the upper part of a newest message taller than the screen. */
    @Test
    fun oneRisesUnderATallMessage() {
        show()
        arrive(message(29).copy(id = "tall", content = MessageContent.Text("msg-77." + "\nline".repeat(60))))
        frames { }
        moveUp(700)
        val before = place(77)!!.first
        arrive(message(30))
        val first = frames(1) { place(77)!!.first }.single()
        assertEquals("no jump", before, first, 1f)
        assertRises(listOf(30), listOf(77))
    }

    /** Further up by a few pixels while someone types: the bubble moves only that far. */
    @Test
    fun aTypingBubbleThatStaysMovesOnlyAsFarAsTheListWas() {
        show(group = true)
        typist = SampleConversations.JONAS to "Jonas"
        frames { }
        moveUp(20)
        val before = place(29)!!.first
        arrive(message(30))
        assertEquals("no jump", before, frames(1) { place(29)!!.first }.single(), 1f)
        val rise = rises.running.single()
        assertEquals(20f, rise.offset("typing", MOST_PAST), 1f)
        assertRises(listOf(30), listOf(29))
    }

    /** The jump button reads the newest page again, and a few old messages are still in it. */
    @Test
    fun aPageReadAgainDoesNotRise() {
        show()
        messages = messages.takeLast(5) + List(40) { message(30 + it) }
        assertFalse(rose())
    }

    @Test
    fun itRisesAtTheDefaultSpeed() {
        var expected: TargetBasedAnimation<Float, *>? = null
        rule.mainClock.autoAdvance = false
        messages = List(30) { message(it) }
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                expected = TargetBasedAnimation(zapSpatial(), Float.VectorConverter, 1f, 0f)
                val conversation = SampleConversations.mayaConversation.copy(messages = messages)
                SampleConversationScreen(
                    mayaState.copy(items = sampleItems(conversation, false), session = here),
                    listState = list,
                    rises = rises
                )
            }
        }
        frames(60) { }
        arrive(message(30))
        val left = frames(40) { rises.running.lastOrNull()?.left?.value }.filterNotNull().dropWhile { it == 1f }
        left.take(20).forEachIndexed { i, value ->
            assertEquals("frame $i", expected!!.getValueFromNanos((i + 1) * FRAME_NANOS), value, 0.03f)
        }
    }

    @Test
    fun severalSentQuicklyEachRise() {
        show()
        arrive(message(30, mine = true))
        frames(6) { }
        val first = rises.running.single()
        arrive(message(31, mine = true))
        val seen = frames { place(30)!!.first to rises.running.size }
        assertTrue("two at once", seen.any { it.second == 2 })
        assertTrue(first !in rises.running)
        val tops = seen.map { it.first }
        assertTrue("the first never jumps back: $tops", tops.zipWithNext().all { (a, b) -> b <= a + 1f })
        assertTrue(list.atNewest())
    }

    @Test
    fun aChatsFirstMessageRises() {
        show(count = 0)
        arrive(message(0))
        assertRises(listOf(0), emptyList())
    }

    /** A new day's pill comes up with its message; a call line on its own. */
    @Test
    fun theDatePillAndACallLineRise() {
        show()
        arrive(message(0).copy(id = "next", timeMs = sample.timeMs + 24 * 3_600 * SECOND))
        frames(1) { }
        val keys = rises.running.single().keys.toList()
        assertEquals("m:next", keys[0])
        assertTrue("$keys", keys.size == 2 && keys[1].startsWith("d:"))
        frames { }
        arrive(
            message(0).copy(
                id = "call",
                timeMs = sample.timeMs + 25 * 3_600 * SECOND,
                content = MessageContent.Call(video = false, missed = true, length = null)
            )
        )
        frames(1) { }
        assertEquals(setOf("s:call"), rises.running.single().keys)
    }

    /** Alone, a second time, and replaced by its writer's message. */
    @Test
    fun theTypingBubbleRises() {
        show(group = true)
        repeat(2) {
            typist = SampleConversations.JONAS to "Jonas"
            assertTrue(rose())
            frames { }
            typist = null
            assertFalse("leaving", rose())
            frames { }
        }
        typist = SampleConversations.JONAS to "Jonas"
        frames { }
        typist = null
        arrive(message(30))
        assertTrue(rose())
        frames { }
        assertTrue(list.atNewest())
    }

    /** One member still types while another's message arrives: the bubble stays, the message starts below it. */
    @Test
    fun aMessageRisesFromBehindATypingBubbleThatStays() {
        show(group = true)
        typist = SampleConversations.JONAS to "Jonas"
        frames { }
        arrive(message(30))
        val rise = frames(4) { rises.running.lastOrNull() }.filterNotNull().last()
        assertEquals(setOf("m:n30"), rise.keys)
        // The whole way: its own height and the typing bubble's.
        val sizes = list.layoutInfo.visibleItemsInfo.filter { it.index <= 1 }.sumOf { it.size }
        assertEquals(sizes * rise.left.value, rise.offset("m:n30", MOST_PAST), 0.5f)
        frames { }
        assertTrue(list.atNewest())
        assertEquals("typing", list.layoutInfo.visibleItemsInfo.first().key)
    }

    // --- What does not ---

    @Test
    fun openingDoesNotRise() {
        rule.mainClock.autoAdvance = false
        show()
        assertTrue(rises.running.isEmpty())
        assertFalse(rose())
    }

    @Test
    fun anOlderPageDoesNotRise() {
        show()
        messages = List(20) { message(it - 20).copy(id = "old$it") } + messages
        assertFalse(rose())
    }

    /** An empty chat's history: older than the chat has been on screen. */
    @Test
    fun loadedHistoryDoesNotRise() {
        session = Session(1, sample.timeMs + 10 * SECOND)
        show(count = 0)
        messages = List(5) { message(it) }
        assertFalse(rose())
        frames { }
        // From here on it is a chat like any other.
        arrive(message(12))
        assertTrue(rose())
    }

    /** The jump button can read the newest page again: none of the old messages is left. */
    @Test
    fun aReplacedWindowDoesNotRise() {
        show()
        messages = List(30) { message(it + 100) }
        assertFalse(rose())
    }

    @Test
    fun aMessageThatOnlyChangesDoesNotRise() {
        show()
        messages = messages.dropLast(1) + messages.last().copy(
            edited = true,
            reactions = listOf(Reaction("REACTOR_A", fromMe = false, emoji = "A"))
        )
        assertFalse(rose())
    }

    @Test
    fun whatArrivedWhileAwayDoesNotRise() {
        show()
        session = null
        arrive(message(30))
        assertFalse(rose())
        session = Session(2, 0L)
        assertFalse(rose())
        arrive(message(31))
        assertTrue(rose())
    }

    /** The return and the arrival in one state. */
    @Test
    fun whatComesWithANewSessionDoesNotRise() {
        show()
        session = Session(2, 0L)
        arrive(message(30))
        assertFalse(rose())
    }

    @Test
    fun leavingEndsARiseInPlace() {
        show()
        arrive(message(30))
        frames(5) { }
        assertEquals(1, rises.running.size)
        session = null
        frames(2) { }
        assertTrue(rises.running.isEmpty())
    }

    @Test
    fun scrolledUpNothingMoves() {
        show()
        rule.runOnIdle { runBlocking { list.scrollToItem(12) } }
        rule.mainClock.advanceTimeByFrame()
        val before = place(15)
        arrive(message(30))
        val seen = frames(40) { place(15) to rises.running.size }
        assertTrue("$before $seen", seen.all { it.first == before && it.second == 0 })
    }

    /** The scroll to an own message sent from further up has ended before the message comes. */
    @Test
    fun anOwnMessageAfterItsScrollDoesNotRise() {
        show()
        rises.sentFromAbove = true
        arrive(message(30, mine = true))
        assertFalse(rose())
        frames { }
        assertTrue(list.atNewest())
        arrive(message(31, mine = true))
        assertTrue("the next one does", rose())
    }

    @Test
    fun aFingerOnTheListWins() {
        show()
        rule.onNodeWithTag(LIST_TAG).performTouchInput {
            down(center)
            moveBy(Offset(0f, 60f))
        }
        rule.mainClock.advanceTimeByFrame()
        assertTrue(list.isScrollInProgress)
        arrive(message(30))
        assertFalse(rose(4))
        rule.onNodeWithTag(LIST_TAG).performTouchInput { up() }
    }

    // --- What only changes size: the messages keep their distance, so none slides over another ---

    /** The gaps between the messages [ns], oldest first, as they are drawn. */
    private fun gaps(ns: List<Int>) = ns.map { place(it) }.zipWithNext { a, b ->
        if (a == null || b == null) null else b.first - a.second
    }

    private fun assertGapsStay(ns: List<Int>, change: () -> Unit) {
        change()
        val seen = frames(60) { gaps(ns) }
        val end = seen.last()
        for (now in seen) {
            now.zip(end).forEach { (a, b) ->
                if (a != null &&
                    b != null
                ) {
                    assertEquals("$now, at the end $end", b, a, 1f)
                }
            }
        }
    }

    @Test
    fun aReactionPushesTheMessagesAboveSmoothly() {
        show()
        val before = place(28)!!.first
        val tops = mutableListOf(before)
        val reaction = Reaction("REACTOR_A", fromMe = false, emoji = "A")
        messages = messages.dropLast(1) + messages.last().copy(reactions = listOf(reaction))
        // The bubble's own node ends above its pill, so only the messages before it are compared with it.
        val gap = place(29)!!.first - place(28)!!.second
        frames(60) {
            tops += place(28)!!.first
            assertEquals(gap, place(29)!!.first - place(28)!!.second, 1f)
        }
        val steps = tops.zipWithNext { a, b -> a - b }
        assertTrue("moves up, never back: $tops", steps.sum() > 10f && steps.min() >= -0.5f)
        assertTrue("not in one jump: $tops", steps.max() < steps.sum() / 2)
    }

    /** The last one gives its room back the same way. */
    @Test
    fun theLastReactionLetsTheMessagesAboveDownSmoothly() {
        val reaction = Reaction("REACTOR_A", fromMe = false, emoji = "A")
        show(last = message(29).copy(reactions = listOf(reaction)))
        val tops = mutableListOf(place(28)!!.first)
        val gap = place(29)!!.first - place(28)!!.second
        messages = messages.dropLast(1) + message(29)
        frames(60) {
            tops += place(28)!!.first
            assertEquals(gap, place(29)!!.first - place(28)!!.second, 1f)
        }
        val steps = tops.zipWithNext { a, b -> b - a }
        assertTrue("moves down, never back: $tops", steps.sum() > 10f && steps.min() >= -0.5f)
        assertTrue("not in one jump: $tops", steps.max() < steps.sum() / 2)
    }

    /** At the chat's start the list has to follow a box that goes down as the keyboard closes. */
    @Test
    fun atTheTopTheMessagesKeepTheirDistanceWhenTheKeyboardCloses() {
        height = 440.dp
        show()
        rule.runOnIdle { runBlocking { list.scrollToItem(list.layoutInfo.totalItemsCount - 1) } }
        frames(5) { }
        // Also half a second after a message came: by then the glides of an arrival are over.
        arrive(message(30))
        frames(35) { }
        assertGapsStay(List(16) { it }) { height = 700.dp }
        assertTrue("more is in view", place(8) != null)
    }

    // --- Reduced motion ---

    @Test
    fun reducedMotionIsInstant() {
        show()
        setAnimatorScale(0f)
        frames(3) { }
        arrive(message(30))
        val seen = frames(20) { Triple(place(29)!!.first, place(30)?.second, rises.running.size) }
        assertTrue(seen.all { it.third == 0 })
        assertTrue("$seen", seen.drop(3).map { it.first to it.second }.distinct().size == 1)
        assertTrue(list.atNewest())
    }

    @Test
    fun switchingToReducedMotionEndsARise() {
        show()
        arrive(message(30))
        frames(5) { }
        setAnimatorScale(0f)
        frames(4) { }
        assertTrue(rises.running.isEmpty())
    }

    // --- Cards ---

    /** A card on the box moves the messages with it, whether at the newest one or further up. */
    @Test
    fun theNewestMessageStaysAtTheBoxWhileACardOpens() {
        show()
        val gap = box() - place(29)!!.second
        composer = ComposerUi(mode = Mode.Reply("n29", "Maya", "msg"))
        val seen = frames(60) { box() - place(29)!!.second }
        assertTrue("$gap $seen", seen.all { it in gap - 1f..gap + 1f })
        composer = ComposerUi()
        assertTrue(frames(60) { box() - place(29)!!.second }.all { it in gap - 1f..gap + 1f })
    }

    @Test
    fun scrolledUpTheMessagesMoveWithTheCard() {
        show()
        rule.runOnIdle { runBlocking { list.scrollToItem(12) } }
        rule.mainClock.advanceTimeByFrame()
        val gap = box() - place(15)!!.second
        composer = ComposerUi(mode = Mode.Reply("n15", "Maya", "msg"))
        assertTrue(frames(60) { box() - place(15)!!.second }.all { it in gap - 1f..gap + 1f })
    }

    /** The message box's top. */
    private fun box() = rule.onNodeWithTag(LIST_TAG).fetchSemanticsNode().let { it.positionInRoot.y + it.size.height }
}

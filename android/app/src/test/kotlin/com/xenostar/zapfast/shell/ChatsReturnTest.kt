package com.xenostar.zapfast.shell

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.viewModelScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.component.ShapeAvatar
import com.xenostar.zapfast.core.designsystem.component.sharedAvatar
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.samples.SampleChats
import com.xenostar.zapfast.core.testing.FakeChatRepository
import com.xenostar.zapfast.core.testing.FakeComposerRepository
import com.xenostar.zapfast.core.testing.FakeLinkRepository
import com.xenostar.zapfast.feature.chats.ChatsRoute
import com.xenostar.zapfast.feature.chats.ChatsViewModel
import java.time.Clock
import java.time.Duration
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.emptyFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/**
 * AC-4 and AC-6 (spec 026): the real chat list and its view model in the shell. What changed while the owner was away
 * is there in the first frame that shows the list, and nothing glides for it.
 */
@RunWith(AndroidJUnit4::class)
class ChatsReturnTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val before = SampleChats.chats

    /** Maya's chat, the first one, is read and moves to the fourth place; the third one gets a message. */
    private val after =
        (before.drop(1).toMutableList().also { it.add(3, before[0].copy(unread = 0)) }).map {
            if (it.id == before[2].id) it.copy(unread = 7) else it
        }
    private val chats = FakeChatRepository(before)
    private val shell = MainShellViewModel()
    private val viewModel by lazy {
        ChatsViewModel(
            chats,
            FakeLinkRepository(),
            FakeComposerRepository(),
            Clock.fixed(SampleChats.NOW, ZoneOffset.UTC),
            { SampleChats.ZONE },
            Dispatchers.Main
        )
    }

    /** What one frame shows of a chat's row. */
    private data class Seen(val top: Float, val weight: FontWeight?)

    @After
    fun stop() = viewModel.viewModelScope.cancel()

    private fun show() {
        rule.setContent {
            ZapTheme {
                MainShell(
                    shell,
                    chats = { scroll, bottom, open -> ChatsRoute(scroll, bottom, open, viewModel) },
                    conversation = { chatId, _, _ ->
                        Column(Modifier.fillMaxSize()) {
                            ShapeAvatar(chatId, "M", 40.dp, Modifier.sharedAvatar("avatar-$chatId"))
                        }
                    },
                    viewer = { _, _, _ -> },
                    pictureInPictureClosed = { emptyFlow() },
                    voice = { ShellVoice() }
                )
            }
        }
        rule.waitForIdle()
        assertEquals(before.take(4).map { it.name }, order(look()))
        rule.mainClock.autoAdvance = false
    }

    private fun weight(node: SemanticsNode): FontWeight? {
        val results = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action!!(results)
        return results.single().layoutInput.style.fontWeight
    }

    /** The first four chats, those of them that are drawn. */
    private fun look(): Map<String, Seen> = before.take(4).mapNotNull { chat ->
        val node = rule.onAllNodesWithText(chat.name, useUnmergedTree = true).fetchSemanticsNodes().firstOrNull()
        node?.let { chat.name to Seen(it.positionInRoot.y, weight(it)) }
    }.toMap()

    private fun <T> frames(count: Int, look: () -> T): List<T> {
        Snapshot.sendApplyNotifications()
        return List(count) {
            rule.mainClock.advanceTimeByFrame()
            look()
        }
    }

    /** Time passes on the main thread, where the view model waits; a state that is no longer kept stops after 5 s. */
    private fun awayFor(seconds: Long) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(seconds))
        chats.chats.value = after
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun order(rows: Map<String, Seen>) = rows.entries.sortedBy { it.value.top }.map { it.key }

    /** Where the rows lie between the first and the fourth one, from 0 to 1. */
    private fun spacing(names: List<String>, rows: Map<String, Seen>): List<Float> {
        val tops = names.map { rows.getValue(it).top }
        return tops.map { (it - tops.first()) / (tops.last() - tops.first()) }
    }

    /**
     * From the first frame with the list on, each row has the place and the weight it ends with. A tab grows in from
     * 92 %, so the places are compared by their distances: a gliding row would change those.
     */
    private fun assertRightFromTheStart(seen: List<Map<String, Seen>>) {
        val shown = seen.dropWhile { it.isEmpty() }
        val last = shown.last()
        val names = after.take(4).map { it.name }
        assertEquals(FontWeight(560), last.getValue(before[0].name).weight)
        assertEquals(FontWeight(700), last.getValue(before[2].name).weight)
        shown.forEachIndexed { frame, rows ->
            assertEquals("frame $frame", names, order(rows))
            assertEquals("frame $frame", last.mapValues { it.value.weight }, rows.mapValues { it.value.weight })
            spacing(names, rows).zip(spacing(names, last)) { now, end -> assertEquals("frame $frame", end, now, 0.01f) }
        }
    }

    private fun openMaya() {
        rule.runOnUiThread { shell.open(before[0].id) }
        frames(100) { }
        assertTrue("the list has left", look().isEmpty())
    }

    @Test
    fun fromAChatAfterTenSeconds() {
        show()
        openMaya()
        awayFor(seconds = 10)
        rule.runOnUiThread { shell.back() }
        assertRightFromTheStart(frames(100) { look() })
    }

    @Test
    fun fromAChatAfterASecond() {
        show()
        openMaya()
        awayFor(seconds = 1)
        rule.runOnUiThread { shell.back() }
        assertRightFromTheStart(frames(100) { look() })
    }

    /** The chat's picture flies to the row's new place, not to its old one. */
    @Test
    fun theAvatarFliesToTheNewPlace() {
        show()
        openMaya()
        awayFor(seconds = 10)
        rule.runOnUiThread { shell.back() }
        // The row's own picture is the one drawn on the way; the chat's says only "M" here.
        val seen =
            frames(100) {
                val node = rule.onAllNodesWithText("MR", useUnmergedTree = true).fetchSemanticsNodes().firstOrNull()
                node?.boundsInRoot?.center?.y
            }.filterNotNull()
        val rows = after.take(4).map { look().getValue(it.name).top }
        assertTrue("it comes from the top bar: $seen", seen.first() < rows[0])
        // Its spring passes the place by a little (DESIGN §7).
        assertTrue("it goes straight to its new row: $seen", seen.max() < seen.last() + 15f)
        assertTrue("it goes straight to its new row: $seen", seen.zipWithNext().all { (a, b) -> b >= a - 3f })
        // The middle of the picture against the top of the name; rows are 144 apart.
        assertEquals("$rows", rows[3], seen.last(), 60f)
    }

    @Test
    fun fromATabAfterTenSeconds() {
        show()
        tap("Calls")
        frames(100) { }
        assertTrue("the list has left", look().isEmpty())
        awayFor(seconds = 10)
        tap("Chats")
        assertRightFromTheStart(frames(100) { look() })
    }

    /** The list was still there all the time, behind the other app. */
    @Test
    fun fromAnotherApp() {
        show()
        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        awayFor(seconds = 10)
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        val seen = frames(100) { look() }
        val old = seen.first()
        // Until its first new frame Android shows the last one.
        assertRightFromTheStart(seen.dropWhile { it == old && it != seen.last() })
        assertTrue("within two frames", seen.indexOf(seen.last()) <= 2)
    }

    /** Back on the list for a moment, a message makes its chat glide again. */
    @Test
    fun onceBackRowsGlideAgain() {
        show()
        tap("Calls")
        frames(100) { }
        tap("Chats")
        frames(100) { }
        chats.chats.value = after
        shadowOf(Looper.getMainLooper()).idle()
        val tops = frames(60) { look()[before[1].name]?.top }.filterNotNull()
        assertTrue("$tops", tops.distinct().size > 5)
    }

    private fun tap(name: String) = rule.onNode(hasText(name) and hasClickAction()).performClick()
}

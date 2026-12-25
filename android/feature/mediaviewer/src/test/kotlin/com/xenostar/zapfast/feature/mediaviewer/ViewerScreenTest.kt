package com.xenostar.zapfast.feature.mediaviewer

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.data.PipParams
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.model.MediaKind
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The viewer's layout (spec 019, "Viewer"). */
@RunWith(AndroidJUnit4::class)
class ViewerScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private var state by mutableStateOf(ViewerUiState())
    private var backs = 0
    private val pages = mutableListOf<String>()
    private val pips = mutableListOf<PipParams?>()
    private val made = mutableListOf<VideoPlayback>()

    private fun show(items: List<ViewerItem>, current: String) {
        state = ViewerUiState(items = items, current = current)
        rule.setContent {
            CompositionLocalProvider(LocalOnPlayback provides { made += it }) {
                ZapTheme {
                    ViewerScreen(
                        state,
                        startMs = 0L,
                        onBack = { backs++ },
                        onDownload = {},
                        onOpenWith = {},
                        onPage = {
                            pages += it
                            state = state.copy(current = it)
                        },
                        openedId = current,
                        hooks = ViewerHooks(onPip = { pips += it })
                    )
                }
            }
        }
        rule.waitForIdle()
    }

    private fun drag(from: Offset, to: Offset) {
        rule.onNode(isRoot()).performTouchInput { swipe(from, to, durationMillis = 400) }
        rule.waitForIdle()
    }

    @Suppress("LongParameterList")
    private fun item(
        id: String,
        kind: MediaKind,
        timeMs: Long,
        caption: String? = null,
        path: String? = "/missing/$id",
        size: Long = 0L
    ) = ViewerItem(
        id = id,
        kind = kind,
        path = path,
        preview = null,
        mime = if (kind == MediaKind.Video) "video/mp4" else "image/jpeg",
        fileName = null,
        caption = caption,
        sender = "Maya Rodriguez",
        timeMs = timeMs,
        width = 1080,
        height = 1920,
        sizeBytes = size
    )

    /** Found on the phone (change 019): the strip covered the player's time and buttons. */
    @Test
    fun playerControlsSitAboveTheStrip() {
        val state = ViewerUiState(
            items = listOf(item("p1", MediaKind.Photo, 1_000L), item("v1", MediaKind.Video, 2_000L)),
            current = "v1"
        )
        rule.setContent {
            ZapTheme { ViewerScreen(state, startMs = 0L, onBack = {}, onDownload = {}, onOpenWith = {}) }
        }
        rule.waitForIdle()
        val time = rule.onNodeWithContentDescription("Back 10 seconds").getBoundsInRoot()
        val strip = rule.onNodeWithContentDescription("Video 2 of 2").getBoundsInRoot()
        assertTrue("time ends at ${time.bottom}, strip starts at ${strip.top}", time.bottom <= strip.top)
    }

    /** AC-5: a tap hides and shows the bars, the strip jumps, and the caption opens whole and formatted. */
    @Test
    fun barsCaptionAndStrip() {
        val long = "*Sunrise* over the ridge. " + "A long walk up. ".repeat(20) + "The end."
        show(
            listOf(item("p1", MediaKind.Photo, 1_000L, path = null), item("p2", MediaKind.Photo, 2_000L, long, null)),
            "p2"
        )
        rule.onNodeWithText("Maya Rodriguez").assertExists()
        rule.onNodeWithText(long).performClick()
        rule.waitForIdle()
        rule.onNodeWithText(long.replace("*", "")).assertExists()
        rule.onNodeWithContentDescription("Photo 1 of 2").performClick()
        rule.waitForIdle()
        assertEquals("p1", pages.last())
    }

    @Test
    fun aTapHidesTheBars() {
        show(listOf(item("g1", MediaKind.Gif, 1_000L)), "g1")
        rule.onNodeWithContentDescription("Back").assertExists()
        rule.onNode(isRoot()).performTouchInput { click(center) }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Back").assertDoesNotExist()
        rule.onNode(isRoot()).performTouchInput { click(center) }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Back").assertExists()
    }

    /** Only down closes it, as the spec says; a swipe up closed it too (review of change 019). */
    @Test
    fun swipeDownClosesAndUpDoesNot() {
        show(listOf(item("p1", MediaKind.Photo, 1_000L, path = null)), "p1")
        drag(Offset(200f, 500f), Offset(200f, 60f))
        assertEquals(0, backs)
        drag(Offset(200f, 60f), Offset(200f, 90f))
        assertEquals("too short", 0, backs)
        drag(Offset(200f, 60f), Offset(200f, 460f))
        assertEquals(1, backs)
    }

    @Test
    fun aPhotoNotDownloadedShowsItsSize() {
        show(listOf(item("p1", MediaKind.Photo, 1_000L, path = null, size = 2_400_000L)), "p1")
        rule.onNodeWithText("2.4 MB", useUnmergedTree = true).assertExists()
    }

    /** Review of change 019: swiping back to the opened video started it again by itself. */
    @Test
    fun theOpenedVideoStartsByItselfOnce() {
        show(listOf(item("p1", MediaKind.Photo, 1_000L, path = null), item("v1", MediaKind.Video, 2_000L)), "v1")
        assertEquals(listOf(true), made.map { it.player.playWhenReady })
        rule.onNodeWithContentDescription("Photo 1 of 2").performClick()
        rule.waitForIdle()
        assertEquals("a photo leaves nothing for picture-in-picture", null, pips.last())
        rule.onNodeWithContentDescription("Video 2 of 2").performClick()
        rule.waitForIdle()
        assertEquals("v1", pages.last())
        assertEquals("made again, and waiting for play", 2, made.size)
        assertEquals(false, made.last().player.playWhenReady)
    }

    /** Review of change 022: back from the forward screen it started again by itself, from the beginning. */
    @Test
    fun aVideoWaitsWhereItWasUnderAnotherScreen() {
        var covered by mutableStateOf(false)
        rule.setContent {
            val kept = rememberSaveableStateHolder()
            CompositionLocalProvider(LocalOnPlayback provides { made += it }) {
                ZapTheme {
                    if (!covered) {
                        kept.SaveableStateProvider("viewer") {
                            ViewerScreen(
                                ViewerUiState(items = listOf(item("v1", MediaKind.Video, 2_000L)), current = "v1"),
                                startMs = 0L,
                                onBack = {},
                                onDownload = {},
                                onOpenWith = {},
                                openedId = "v1"
                            )
                        }
                    }
                }
            }
        }
        rule.runOnIdle { made.single().player.seekTo(80_000L) }
        rule.mainClock.advanceTimeBy(300)
        rule.runOnIdle { covered = true }
        rule.runOnIdle { covered = false }
        rule.runOnIdle {
            assertEquals(2, made.size)
            assertEquals(80_000L, made.last().player.currentPosition)
            assertEquals(false, made.last().player.playWhenReady)
        }
    }

    /** While zoomed, a drag moves the picture and does not close the viewer; a second double tap fits it again. */
    @Test
    fun aZoomedPhotoPansInsteadOfClosing() {
        val file = File(ApplicationProvider.getApplicationContext<Context>().cacheDir, "zoom.png")
        val picture = Bitmap.createBitmap(40, 30, Bitmap.Config.ARGB_8888)
        file.outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
        show(listOf(item("p1", MediaKind.Photo, 1_000L, path = file.path)), "p1")
        rule.onNode(isRoot()).performTouchInput { doubleClick(center) }
        rule.waitForIdle()
        drag(Offset(200f, 60f), Offset(200f, 460f))
        assertEquals(0, backs)
        rule.onNode(isRoot()).performTouchInput { doubleClick(center) }
        rule.waitForIdle()
        drag(Offset(200f, 60f), Offset(200f, 460f))
        assertEquals(1, backs)
    }

    /** A video keeps its controls at the bottom: Reply, Forward, Star and Delete are in a menu (owner, 2026-12-24). */
    @Test
    fun aVideosActionsAreInTheMenu() {
        val done = mutableListOf<String>()
        rule.setContent {
            ZapTheme {
                ViewerScreen(
                    ViewerUiState(listOf(item("v1", MediaKind.Video, 1_000L)), "v1", canReply = true, online = true),
                    startMs = 0L,
                    onBack = {},
                    onDownload = {},
                    onOpenWith = {},
                    actions = ViewerActions(
                        onReply = { done += "reply" },
                        onStar = { done += "star" },
                        onForward = { done += "forward" },
                        onShare = { done += "share" },
                        onSave = { done += "save" },
                        onDelete = { done += "delete" }
                    )
                )
            }
        }
        rule.onNodeWithContentDescription("Reply").assertDoesNotExist()
        for (label in listOf("Reply", "Forward", "Share", "Save to phone", "Star", "Delete")) {
            rule.onNodeWithContentDescription("More options").performClick()
            rule.onNodeWithText(label).performClick()
        }
        assertEquals(listOf("reply", "forward", "share", "save", "star", "delete"), done)
    }

    /** AC-14 (spec 022): the toolbar under the strip, the star in the top bar, and the question. */
    @Test
    fun toolbarStarAndQuestion() {
        val done = mutableListOf<String>()
        var shown by mutableStateOf(
            ViewerUiState(
                listOf(item("p1", MediaKind.Photo, 1_000L), item("p2", MediaKind.Photo, 2_000L)),
                "p2",
                canReply = true,
                online = true
            )
        )
        rule.setContent {
            ZapTheme {
                ViewerScreen(
                    shown,
                    startMs = 0L,
                    onBack = {},
                    onDownload = {},
                    onOpenWith = {},
                    actions = ViewerActions(
                        onReply = { done += "reply ${it.id}" },
                        onStar = { done += "star ${it.id}" },
                        onForward = { done += "forward ${it.id}" },
                        onShare = { done += "share ${it.id}" },
                        onSave = { done += "save ${it.id}" },
                        onDelete = { done += "delete ${it.id}" },
                        onDeleteForMe = { done += "me" },
                        onKeep = { done += "keep" }
                    )
                )
            }
        }
        listOf("Reply", "Forward", "Share", "Save to phone", "Star", "Delete")
            .forEach { rule.onNodeWithContentDescription(it).performClick() }
        val strip = rule.onNodeWithContentDescription("Photo 2 of 2").getBoundsInRoot()
        val toolbar = rule.onNodeWithContentDescription("Reply").getBoundsInRoot()
        assertTrue("the toolbar is under the strip", toolbar.top >= strip.bottom)
        shown = shown.copy(deleting = false)
        rule.waitForIdle()
        rule.onNodeWithText("Delete for everyone").assertDoesNotExist()
        rule.onNodeWithText("Delete for me").performClick()
        rule.onNodeWithText("Cancel").performClick()
        assertEquals(
            listOf("reply p2", "forward p2", "share p2", "save p2", "star p2", "delete p2", "me", "keep"),
            done
        )
        shown = shown.copy(deleting = null, canReply = false)
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Reply").assertDoesNotExist()
        shown = shown.copy(items = shown.items.map { it.copy(path = null) })
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Forward").assertExists()
        for (label in listOf("Share", "Save to phone")) {
            rule.onNodeWithContentDescription(label).assertDoesNotExist()
        }
    }
}

package com.xenostar.zapfast.feature.mediaviewer

import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.model.MediaKind
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The viewer's layout (spec 019, "Viewer"). */
@RunWith(AndroidJUnit4::class)
class ViewerScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private fun item(id: String, kind: MediaKind, timeMs: Long) = ViewerItem(
        id = id,
        kind = kind,
        path = "/missing/$id",
        preview = null,
        mime = if (kind == MediaKind.Video) "video/mp4" else "image/jpeg",
        fileName = null,
        caption = null,
        sender = "Maya Rodriguez",
        timeMs = timeMs,
        width = 1080,
        height = 1920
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
        val time = rule.onNodeWithText(" / ", substring = true).getBoundsInRoot()
        val strip = rule.onNodeWithContentDescription("Video 2 of 2").getBoundsInRoot()
        assertTrue("time ends at ${time.bottom}, strip starts at ${strip.top}", time.bottom <= strip.top)
    }
}

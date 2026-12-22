package com.xenostar.zapfast.feature.mediaviewer

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.theme.OnBlackColors
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ThemeMode
import com.xenostar.zapfast.core.designsystem.theme.ThemePrefs
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.model.MediaKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val VIOLET = 0xFF7A6BC1

/** AC-9 (spec 024): in light mode the viewer is black and white, and its accents are the dark theme's. */
@RunWith(AndroidJUnit4::class)
class OnBlackTest {
    @get:Rule
    val rule = createComposeRule()

    private var contrast by mutableDoubleStateOf(0.0)
    private var light: ColorScheme? = null
    private var dark: ColorScheme? = null

    @Test
    fun blackWhiteAndTheDarkAccent() {
        val video =
            ViewerItem(
                id = "v",
                kind = MediaKind.Video,
                path = "/none.mp4",
                preview = null,
                mime = "video/mp4",
                fileName = null,
                caption = null,
                sender = "Lena Fischer",
                timeMs = 0L,
                width = 4,
                height = 3
            )
        rule.setContent {
            ZapTheme(ThemePrefs(ThemeMode.Light), SchemeSource.Fixed(VIOLET.toInt(), contrast)) {
                light = MaterialTheme.colorScheme
                OnBlackColors { dark = MaterialTheme.colorScheme }
                ViewerScreen(ViewerUiState(listOf(video), video.id), 0L, {}, {}, {})
            }
        }
        for (level in listOf(0.0, 1.0)) {
            contrast = level
            rule.waitForIdle()
            val pixels = rule.onRoot().captureToImage().toPixelMap()
            val seen = pixels.buffer.toSet()
            assertEquals(Color.Black, pixels[0, pixels.height / 4])
            assertTrue("no white at $level", Color.White.toArgb() in seen)
            assertTrue("no dark accent at $level", dark!!.primary.toArgb() in seen)
            assertTrue("a light accent at $level", light!!.primary.toArgb() !in seen)
        }
    }
}

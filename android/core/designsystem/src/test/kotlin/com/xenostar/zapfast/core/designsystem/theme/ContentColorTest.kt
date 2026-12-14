package com.xenostar.zapfast.core.designsystem.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * TR-046, found on the phone: the app has no `Surface` at its root, so text and icons without a colour of their own
 * took Compose's default black (the conversation's chat name, near-black on dark). The theme gives them `onSurface`.
 */
@RunWith(AndroidJUnit4::class)
class ContentColorTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun contentColourIsOnSurfaceInLight() = assertContentIsOnSurface()

    @Test
    @Config(qualifiers = "night")
    fun contentColourIsOnSurfaceInDark() = assertContentIsOnSurface()

    private fun assertContentIsOnSurface() {
        var content = Color.Unspecified
        var onSurface = Color.Unspecified
        compose.setContent {
            ZapTheme {
                content = LocalContentColor.current
                onSurface = MaterialTheme.colorScheme.onSurface
            }
        }
        compose.waitForIdle()
        assertEquals(onSurface, content)
    }
}

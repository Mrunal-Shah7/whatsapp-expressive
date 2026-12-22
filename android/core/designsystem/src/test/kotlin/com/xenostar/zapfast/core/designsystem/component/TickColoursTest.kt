package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.shape.BubblePosition
import com.xenostar.zapfast.core.designsystem.theme.OnBlackColors
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ThemeMode
import com.xenostar.zapfast.core.designsystem.theme.ThemePrefs
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

private const val VIOLET = 0xFF7A6BC1

/** Spec 024, "Own bubbles": which colour the read and the other ticks are drawn in, in the bubble and on a photo. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
class TickColoursTest {
    @get:Rule
    val rule = createComposeRule()

    private var ticks by mutableStateOf(MessageTicks.Read)
    private var onPhoto by mutableStateOf(false)
    private var text = Color.Unspecified
    private var bubble = Color.Unspecified
    private var accentOnBlack = Color.Unspecified

    private fun colours(): Set<Int> {
        rule.waitForIdle()
        return rule.onNodeWithTag(BUBBLE_TAG).captureToImage().toPixelMap().buffer.toSet()
    }

    @Test
    fun readIsTheTextColourAndTheOthersAreFaint() {
        rule.setContent {
            ZapTheme(ThemePrefs(ThemeMode.Light), SchemeSource.Fixed(VIOLET.toInt(), 0.0)) {
                text = MaterialTheme.colorScheme.onPrimaryContainer
                bubble = MaterialTheme.colorScheme.primaryContainer
                OnBlackColors { accentOnBlack = MaterialTheme.colorScheme.primary }
                MessageBubble(
                    outgoing = true,
                    position = BubblePosition.Single,
                    meta = { BubbleMeta("", ticks = ticks) },
                    mediaContent = if (onPhoto) ({ Box(Modifier.size(120.dp)) }) else null,
                    metaOnMedia = onPhoto
                ) {}
            }
        }
        val full = text.toArgb()
        val faint = text.copy(alpha = TICK_ALPHA).compositeOver(bubble).toArgb()
        assertTrue("read", full in colours())
        for (other in listOf(MessageTicks.Delivered, MessageTicks.Sent, MessageTicks.Pending)) {
            ticks = other
            val seen = colours()
            assertFalse("$other in the full colour", full in seen)
            assertTrue("$other not faint", near(faint, seen))
        }
        onPhoto = true
        ticks = MessageTicks.Read
        assertTrue("read on a photo", accentOnBlack.toArgb() in colours())
    }

    /** Blending rounds, so a channel may be one off. */
    private fun near(colour: Int, seen: Set<Int>) = seen.any { other ->
        listOf(0, 8, 16).all { shift -> kotlin.math.abs((colour shr shift and 0xFF) - (other shr shift and 0xFF)) <= 1 }
    }
}

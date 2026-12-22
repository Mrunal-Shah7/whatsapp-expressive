package com.xenostar.zapfast.core.designsystem.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.component.ComposerPill
import com.xenostar.zapfast.core.designsystem.component.ConnectionBanner
import com.xenostar.zapfast.core.designsystem.component.DatePill
import com.xenostar.zapfast.core.designsystem.component.FloatingOngoingCard
import com.xenostar.zapfast.core.designsystem.component.LinkCardBlock
import com.xenostar.zapfast.core.designsystem.component.MessageBubble
import com.xenostar.zapfast.core.designsystem.component.QuoteBlock
import com.xenostar.zapfast.core.designsystem.component.ReactionPill
import com.xenostar.zapfast.core.designsystem.component.SystemChip
import com.xenostar.zapfast.core.designsystem.component.UnreadDivider
import com.xenostar.zapfast.core.designsystem.component.ZapNavBar
import com.xenostar.zapfast.core.designsystem.component.ZapNavItem
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.shape.BubblePosition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

private const val PART = "part"
private const val VIOLET = 0xFF7A6BC1

/** AC-6 and AC-8 (spec 024): who gets the line at raised contrast, that nothing moves, and own bubbles' colours. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
class OutlineTest {
    @get:Rule
    val rule = createComposeRule()

    private var contrast by mutableDoubleStateOf(0.0)
    private var part by androidx.compose.runtime.mutableStateOf<@Composable () -> Unit>({})
    private var line = Color.Unspecified

    private val outlined: Map<String, @Composable () -> Unit> =
        mapOf(
            "nav bar" to { ZapNavBar(listOf(ZapNavItem(ZapIcons.Chat, "Chats")), 0, {}) },
            "message box" to { ComposerPill(TextFieldValue("Hi"), {}, {}, {}, {}) {} },
            "message box with a reply" to {
                ComposerPill(TextFieldValue("Hi"), {}, {}, {}, {}, replyCard = { Text("Maya") }) {}
            },
            "own bubble" to { Bubble(outgoing = true) },
            "received bubble" to { Bubble(outgoing = false) },
            "date pill" to { DatePill("Today") },
            "system chip" to { SystemChip("Messages disappear after 7 days") },
            "unread pill" to { UnreadDivider("2 unread messages") },
            "connection banner" to { ConnectionBanner(true, "Waiting for network") },
            "ongoing card" to { FloatingOngoingCard("Call", "0:42") }
        )

    private val plain: Map<String, @Composable () -> Unit> =
        mapOf(
            "reaction pill" to { ReactionPill(listOf("❤"), "", pop = false) },
            "quote" to { QuoteBlock("Maya", "Hey!") },
            "link card" to { LinkCardBlock("Eagle ridge", "Trail", "example.org", null, {}) }
        )

    @Composable
    private fun Bubble(outgoing: Boolean) =
        MessageBubble(outgoing, BubblePosition.Single, meta = { Text("12:40") }) { Text("Yes, dry all weekend") }

    private fun show() = rule.setContent {
        ZapTheme(ThemePrefs(ThemeMode.Dark), SchemeSource.Fixed(VIOLET.toInt(), contrast)) {
            line = MaterialTheme.colorScheme.outline
            Column { Box(Modifier.width(390.dp).testTag(PART)) { part() } }
        }
    }

    /** The size, and the longest unbroken run of the line's colour in one row: letters have only short ones. */
    private fun look(): Pair<Any, Int> {
        rule.waitForIdle()
        val node = rule.onNodeWithTag(PART)
        val pixels = node.captureToImage().toPixelMap()
        val longest =
            pixels.buffer.asList().chunked(pixels.width).maxOf { row ->
                var run = 0
                row.maxOf {
                    run = if (it == line.toArgb()) run + 1 else 0
                    run
                }
            }
        return node.fetchSemanticsNode().size to longest
    }

    @Test
    fun raisedContrastDrawsALineAndMovesNothing() {
        show()
        for ((name, content) in outlined) {
            part = content
            contrast = 0.0
            val before = look()
            contrast = 1.0
            val after = look()
            assertEquals(name, before.first, after.first)
            assertTrue("$name at standard: ${before.second}", before.second < LINE_PIXELS)
            assertTrue("$name: ${after.second} pixels", after.second > LINE_PIXELS)
        }
    }

    @Test
    fun theExceptionsGetNoLine() {
        show()
        contrast = 1.0
        for ((name, content) in plain) {
            part = content
            assertTrue(name, look().second < LINE_PIXELS)
        }
    }

    /** Own bubbles keep their standard colours; only the time line gets stronger. */
    @Test
    fun ownBubblesKeepTheirColours() {
        var inside = emptyList<Color>()
        var outside = Color.Unspecified
        var time = Color.Unspecified
        part = {
            outside = MaterialTheme.colorScheme.primary
            MessageBubble(true, BubblePosition.Single, meta = { time = LocalContentColor.current }) {
                val colors = MaterialTheme.colorScheme
                inside = listOf(colors.primaryContainer, colors.primary, colors.error, LocalContentColor.current)
            }
        }
        show()
        rule.waitForIdle()
        val standard = inside
        val standardOutside = outside
        assertEquals(0.85f, time.alpha, 0.01f)
        contrast = 1.0
        rule.waitForIdle()
        assertEquals(standard, inside)
        assertNotEquals(standardOutside, outside)
        assertEquals(1f, time.alpha, 0f)
    }

    private companion object {
        const val LINE_PIXELS = 50
    }
}

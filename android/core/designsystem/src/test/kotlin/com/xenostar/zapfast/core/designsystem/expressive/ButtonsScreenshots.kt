package com.xenostar.zapfast.core.designsystem.expressive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.testing.Variant
import com.xenostar.zapfast.core.testing.captureZap
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private val both = setOf(Variant.Dark, Variant.Light)
private const val PRESSED = "pressed"

/** AC-9 (spec 023): every size and style at rest and disabled, and each corner while pressed. */
@RunWith(AndroidJUnit4::class)
class ButtonsScreenshots {
    @get:Rule
    val rule = createComposeRule()

    @Composable
    private fun All(enabled: Boolean) = Column(
        Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        for (size in ZapButtonSize.entries) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                for (style in ZapButtonStyle.entries) {
                    ZapButton({}, size = size, style = style, enabled = enabled) { Text(style.name) }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ZapIconButton(ZapIcons.Close, "Close", {}, enabled = enabled)
            ZapIconButton(
                ZapIcons.Close,
                "Close, filled",
                {},
                enabled = enabled,
                container = MaterialTheme.colorScheme.surfaceContainerHighest
            )
            ZapTonalIconButton(ZapIcons.Settings, "Settings", {}, enabled = enabled)
        }
    }

    @Test
    fun rest() = rule.captureZap("Buttons", both + Variant.DarkLargeFont) { All(enabled = true) }

    @Test
    fun disabled() = rule.captureZap("Buttons-disabled", both) { All(enabled = false) }

    /** One finger can hold one button in one look, so each pressed corner has two images of its own. */
    private fun pressed(name: String, variant: Variant, content: @Composable (Modifier) -> Unit) = rule.captureZap(
        "Buttons-pressed-$name",
        setOf(variant),
        widthDp = 200,
        before = {
            onNodeWithTag(PRESSED).performTouchInput { down(center) }
            waitForIdle()
        }
    ) { Row(Modifier.padding(16.dp)) { content(Modifier.testTag(PRESSED)) } }

    private fun small(variant: Variant) = pressed("small", variant) { ZapButton({}, it) { Text("Small") } }

    private fun medium(variant: Variant) = pressed("medium", variant) {
        ZapButton({}, it, ZapButtonSize.Medium, ZapButtonStyle.Tonal) { Text("Medium") }
    }

    private fun primary(variant: Variant) = pressed("primary", variant) {
        ZapButton({}, it, ZapButtonSize.Primary) { Text("Primary") }
    }

    private fun icon(variant: Variant) = pressed("icon", variant) {
        ZapIconButton(
            ZapIcons.Close,
            "Close",
            {},
            it,
            container = MaterialTheme.colorScheme.surfaceContainerHighest
        )
    }

    private fun tonalIcon(variant: Variant) = pressed("tonal-icon", variant) {
        ZapTonalIconButton(ZapIcons.Settings, "Settings", {}, it)
    }

    /** The conversation's jump button (spec 025). */
    private fun jump(variant: Variant) = pressed("jump", variant) {
        ZapSmallFab(ZapIcons.KeyboardArrowDown, "Jump", {}, it)
    }

    @Test
    fun jumpPressedDark() = jump(Variant.Dark)

    @Test
    fun jumpPressedLight() = jump(Variant.Light)

    @Test
    fun smallPressedDark() = small(Variant.Dark)

    @Test
    fun smallPressedLight() = small(Variant.Light)

    @Test
    fun mediumPressedDark() = medium(Variant.Dark)

    @Test
    fun mediumPressedLight() = medium(Variant.Light)

    @Test
    fun primaryPressedDark() = primary(Variant.Dark)

    @Test
    fun primaryPressedLight() = primary(Variant.Light)

    @Test
    fun iconPressedDark() = icon(Variant.Dark)

    @Test
    fun iconPressedLight() = icon(Variant.Light)

    @Test
    fun tonalIconPressedDark() = tonalIcon(Variant.Dark)

    @Test
    fun tonalIconPressedLight() = tonalIcon(Variant.Light)
}

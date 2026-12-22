package com.xenostar.zapfast.feature.mediaviewer

import android.graphics.Insets
import android.view.WindowInsets
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.theme.ThemeMode
import com.xenostar.zapfast.core.designsystem.theme.ThemePrefs
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.testing.RaisedViolet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

private const val STATUS_BAR = 96
private const val NAVIGATION_BAR = 80

/** AC-6 (spec 024): the caption sheet's line follows the sheet's edge, with the phone's bars and a long caption. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
class CaptionSheetTest {
    @get:Rule
    val rule = createComposeRule()

    private var line = Color.Unspecified
    private var sheet = Color.Unspecified

    private fun show(caption: String, expand: Boolean = false): PixelMap {
        rule.setContent {
            ZapTheme(ThemePrefs(ThemeMode.Dark), RaisedViolet) {
                line = MaterialTheme.colorScheme.outline
                sheet = MaterialTheme.colorScheme.surfaceContainerLow
                CaptionSheet(caption) {}
            }
        }
        rule.waitForIdle()
        val bars =
            WindowInsets
                .Builder()
                .setInsets(WindowInsets.Type.statusBars(), Insets.of(0, STATUS_BAR, 0, 0))
                .setInsets(WindowInsets.Type.navigationBars(), Insets.of(0, 0, 0, NAVIGATION_BAR))
                .build()
        rule.runOnUiThread { ShadowDialog.getLatestDialog().window!!.decorView.dispatchApplyWindowInsets(bars) }
        rule.waitForIdle()
        if (expand) {
            rule
                .onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.Expand))
                .performSemanticsAction(SemanticsActions.Expand)
            rule.waitForIdle()
        }
        return rule.onNode(isDialog()).captureToImage().toPixelMap()
    }

    private fun check(pixels: PixelMap): Int {
        val middle = pixels.width / 2
        // Above the sheet is the scrim, so its first own pixel is the line itself.
        val top = (0 until pixels.height).first { pixels[middle, it] == line || pixels[middle, it] == sheet }
        assertEquals("the line is not at the sheet's top", line, pixels[middle, top])
        assertEquals("the side does not reach the bottom", line, pixels[0, pixels.height - 1])
        assertEquals(line, pixels[pixels.width - 1, pixels.height - 1])
        return top
    }

    @Test
    fun aShortCaption() {
        check(show("The view from last time"))
    }

    @Test
    fun aCaptionThatFillsTheScreenStaysBelowTheStatusBar() {
        val top = check(show("The view from last time, before the rain. ".repeat(200), expand = true))
        assertTrue("the sheet starts at $top", top in STATUS_BAR until STATUS_BAR * 2)
    }
}

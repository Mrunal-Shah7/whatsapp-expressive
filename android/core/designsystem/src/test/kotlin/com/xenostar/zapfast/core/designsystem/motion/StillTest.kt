package com.xenostar.zapfast.core.designsystem.motion

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** AC-5 and AC-7 (spec 027): content on its way takes no touch; what leaves cannot be read. */
@RunWith(AndroidJUnit4::class)
class StillTest {
    @get:Rule
    val rule = createComposeRule()

    private var still by mutableStateOf(false)
    private var silent by mutableStateOf(false)
    private var taps = 0

    private fun show() = rule.setContent {
        Box(Modifier.zapStill(still, silent)) {
            Box(Modifier.size(100.dp).clickable { taps++ }) { Text("Words") }
        }
    }

    private fun tap(): Int {
        rule.onRoot().performTouchInput { click(center) }
        rule.waitForIdle()
        return taps
    }

    /** As TalkBack finds it. */
    private fun read() = rule.onAllNodesWithText("Words").fetchSemanticsNodes().size

    @Test
    fun stillContentTakesNoTapAndTakesThemAgain() {
        show()
        assertEquals(1, tap())
        still = true
        rule.waitForIdle()
        assertEquals(1, tap())
        assertEquals("it can still be read", 1, read())
        still = false
        rule.waitForIdle()
        assertEquals(2, tap())
    }

    @Test
    fun silentContentIsNotRead() {
        show()
        silent = true
        rule.waitForIdle()
        assertEquals(0, read())
        silent = false
        rule.waitForIdle()
        assertEquals(1, read())
    }

    /** A finger that was down before loses its tap. */
    @Test
    fun aFingerAlreadyDownDoesNotTap() {
        show()
        rule.onRoot().performTouchInput { down(center) }
        still = true
        rule.waitForIdle()
        rule.onRoot().performTouchInput { up() }
        rule.waitForIdle()
        assertEquals(0, taps)
    }
}

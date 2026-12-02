package com.xenostar.zapfast.core.designsystem.type

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Whether Robolectric applies Roboto Flex's width axis, so the screenshots can show it (plan 005, step 3). */
@RunWith(AndroidJUnit4::class)
class FontAxesTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun theWidthAxisWidensTheText() {
        var normal = 0
        var wide = 0
        var monospace = 0
        rule.setContent {
            val measurer = rememberTextMeasurer()
            fun width(family: FontFamily) =
                measurer.measure("Chats", TextStyle(fontFamily = family, fontSize = 44.sp)).size.width
            normal = width(robotoFlex(760, 100f, 72f))
            wide = width(robotoFlex(760, 130f, 72f))
            monospace = width(FontFamily.Monospace)
        }
        rule.waitForIdle()
        assertNotEquals("Roboto Flex did not load", monospace, normal)
        assertTrue("width 130 is $wide px, width 100 is $normal px", wide >= normal * 1.10)
    }
}

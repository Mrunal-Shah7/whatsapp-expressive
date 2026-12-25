package com.xenostar.zapfast.feature.conversation

import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.model.PinFor
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** AC-20 and AC-24 (spec 022): 7 days to begin with, and what was chosen outlives a turn of the phone. */
@RunWith(AndroidJUnit4::class)
class PinTimePanelTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun turningThePhoneKeepsThePinTime() {
        val pinned = mutableListOf<PinFor>()
        val tester = StateRestorationTester(rule)
        tester.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                ConversationPanel(PanelUi.PinTime, SelectionCallbacks(onPin = { pinned += it }))
            }
        }
        rule.onNodeWithText("7 days").assertIsSelected()
        rule.onNodeWithText("30 days").performClick()
        tester.emulateSavedInstanceStateRestore()
        rule.onNodeWithText("30 days").assertIsSelected()
        rule.onNodeWithText("Pin").performClick()
        assertEquals(listOf(PinFor.Month), pinned)
    }
}

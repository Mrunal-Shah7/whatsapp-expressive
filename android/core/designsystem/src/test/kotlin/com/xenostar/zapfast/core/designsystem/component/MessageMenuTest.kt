package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Change 018: the long-press menu lists its items, runs the chosen one and closes. */
@RunWith(AndroidJUnit4::class)
class MessageMenuTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun choosingAnItemRunsItAndCloses() {
        val chosen = mutableListOf<String>()
        var expanded by mutableStateOf(true)
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                MessageMenu(
                    expanded = expanded,
                    onDismiss = { expanded = false },
                    items = listOf(
                        MenuItem("Reply", ZapIcons.Reply) { chosen += "reply" },
                        MenuItem("Edit", ZapIcons.Edit) { chosen += "edit" }
                    )
                )
            }
        }
        rule.onNodeWithText("Reply").assertExists()
        rule.onNodeWithText("Edit").performClick()
        rule.waitForIdle()
        assertEquals(listOf("edit"), chosen)
        assertEquals(false, expanded)
        rule.onNodeWithText("Reply").assertDoesNotExist()
    }

    @Test
    fun closedShowsNothing() {
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                MessageMenu(false, {}, listOf(MenuItem("Reply", ZapIcons.Reply) {}))
            }
        }
        rule.onNodeWithText("Reply").assertDoesNotExist()
    }
}

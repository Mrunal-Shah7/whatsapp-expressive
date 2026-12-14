package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Change 018: the bubble's link card shows its words and is one button. */
@RunWith(AndroidJUnit4::class)
class LinkCardBlockTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun showsWordsAndTakesTheTap() {
        var taps = 0
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                LinkCardBlock("Eagle Ridge Trail — conditions", "Dry and clear", "trails.example.org", null, { taps++ })
            }
        }
        rule.onNodeWithText("Dry and clear", useUnmergedTree = true).assertExists()
        rule.onNodeWithText("trails.example.org", useUnmergedTree = true).assertExists()
        val card = rule.onNodeWithText("Eagle Ridge Trail — conditions", substring = true)
        assertEquals(Role.Button, card.fetchSemanticsNode().config[SemanticsProperties.Role])
        card.performClick()
        assertEquals(1, taps)
    }

    @Test
    fun withoutTitleOrDescriptionShowsTheDomain() {
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) { LinkCardBlock(null, null, "trails.example.org", null, {}) }
        }
        rule.onNodeWithText("trails.example.org", useUnmergedTree = true).assertExists()
    }
}

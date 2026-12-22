package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.haptics.RecordingHaptics
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The app's four destinations with sample badges (DESIGN §11, Chats: the Calls badge is the missed count). */
internal val sampleNavItems =
    listOf(
        ZapNavItem(ZapIcons.Chat, "Chats"),
        ZapNavItem(ZapIcons.Autorenew, "Updates"),
        ZapNavItem(ZapIcons.Call, "Calls", badge = "3"),
        ZapNavItem(ZapIcons.Settings, "Settings")
    )

/** AC-11 (spec 005). */
@RunWith(AndroidJUnit4::class)
class NavBarTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun theSelectedIndicatorWidensAndBadgesShowTheCallersText() {
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                ZapNavBar(sampleNavItems.take(3) + ZapNavItem(ZapIcons.Settings, "Settings", "99+"), 1, {})
            }
        }
        rule.onNodeWithTag(navIndicatorTag(1), useUnmergedTree = true).assertWidthIsEqualTo(72.dp)
        rule.onNodeWithTag(navIndicatorTag(0), useUnmergedTree = true).assertWidthIsEqualTo(64.dp)
        rule.onNodeWithText("3", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithText("99+", useUnmergedTree = true).assertIsDisplayed()
    }

    /** AC-4 and AC-5 (spec 023): a tap that changes the tab ticks once; the app's own change and first show do not. */
    @Test
    fun aTapTicksOnceAndOnlyWhenItChangesTheTab() {
        val haptics = RecordingHaptics()
        var selected by mutableIntStateOf(0)
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                    ZapNavBar(sampleNavItems, selected, { selected = it })
                }
            }
        }
        rule.waitForIdle()
        assertEquals(emptyList<HapticFeedbackType>(), haptics.played)
        rule.onNodeWithText("Calls").performClick()
        rule.onNodeWithText("Calls").performClick()
        // Back returns to Chats without a tap on the bar.
        selected = 0
        rule.waitForIdle()
        assertEquals(listOf(HapticFeedbackType.SegmentTick), haptics.played)
    }

    /** AC-5 (spec 023). */
    @Test
    fun aRestoredBarIsSilent() {
        val haptics = RecordingHaptics()
        val restorer = StateRestorationTester(rule)
        restorer.setContent {
            var selected by rememberSaveable { mutableIntStateOf(2) }
            ZapTheme(source = SchemeSource.Preview) {
                CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                    ZapNavBar(sampleNavItems, selected, { selected = it })
                }
            }
        }
        restorer.emulateSavedInstanceStateRestore()
        assertEquals(emptyList<HapticFeedbackType>(), haptics.played)
    }

    @Test
    fun theBarHidesWhenTheContentScrollsDownAndReturnsWhenItScrollsUp() {
        val state = ZapNavBarState()
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                Box(Modifier.fillMaxSize()) {
                    LazyColumn(Modifier.fillMaxSize().nestedScroll(state.connection).testTag("list")) {
                        items(100) { Text("Row $it") }
                    }
                    ZapNavBar(sampleNavItems, 0, {}, Modifier.align(Alignment.BottomCenter), state)
                }
            }
        }
        val rootBottom = rule.onRoot().fetchSemanticsNode().boundsInRoot.bottom
        rule.onNodeWithTag("list").performTouchInput { swipeUp(startY = centerY, endY = top + 10f) }
        rule.waitForIdle()
        assertTrue(state.hidden)
        assertTrue(rule.onNodeWithTag(NAV_BAR_TAG).fetchSemanticsNode().boundsInRoot.top >= rootBottom - 1f)
        rule.onNodeWithTag("list").performTouchInput { swipeDown(startY = top + 10f, endY = centerY) }
        rule.waitForIdle()
        assertFalse(state.hidden)
        assertTrue(rule.onNodeWithTag(NAV_BAR_TAG).fetchSemanticsNode().boundsInRoot.bottom <= rootBottom)
    }
}

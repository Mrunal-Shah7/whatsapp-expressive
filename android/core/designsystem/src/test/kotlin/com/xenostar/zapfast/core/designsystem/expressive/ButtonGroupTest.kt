package com.xenostar.zapfast.core.designsystem.expressive

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.haptics.RecordingHaptics
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.designsystem.motion.setAnimatorScale
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.testing.Variant
import com.xenostar.zapfast.core.testing.captureZap
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private val labels = listOf("Pairing code", "QR code")

/** AC-4, AC-5 and AC-10 (spec 023): the button group, with the Link tabs' content at their 350 dp. */
@RunWith(AndroidJUnit4::class)
class ButtonGroupTest {
    @get:Rule
    val rule = createComposeRule()

    private val haptics = RecordingHaptics()
    private var selected by mutableIntStateOf(0)

    @After
    fun restore() = setAnimatorScale(1f)

    @Composable
    private fun Group(chosen: Int, onSelect: (Int) -> Unit) =
        ZapButtonGroup(2, chosen, onSelect, Modifier.width(350.dp)) { index ->
            Icon((if (index == 0) ZapIcons.Pin else ZapIcons.QrCode2).painter(), null, Modifier.size(24.dp))
            Text(labels[index], Modifier.padding(start = 8.dp), style = MaterialTheme.typography.titleMedium)
        }

    private fun show() = rule.setContent {
        ZapTheme(source = SchemeSource.Preview) {
            CompositionLocalProvider(LocalHapticFeedback provides haptics) { Group(selected) { selected = it } }
        }
    }

    private fun SemanticsNodeInteraction.width() = fetchSemanticsNode().boundsInRoot.width

    @Test
    fun aTapTicksOnceAndOnlyWhenItChangesTheOption() {
        show()
        rule.waitForIdle()
        assertEquals(emptyList<HapticFeedbackType>(), haptics.played)
        rule.onNodeWithText("QR code").performClick()
        assertEquals(listOf(HapticFeedbackType.SegmentTick), haptics.played)
        rule.onNodeWithText("QR code").performClick()
        selected = 0
        rule.waitForIdle()
        assertEquals(1, haptics.played.size)
    }

    @Test
    fun aRestoredGroupIsSilent() {
        val restorer = StateRestorationTester(rule)
        restorer.setContent {
            var chosen by rememberSaveable { mutableIntStateOf(1) }
            ZapTheme(source = SchemeSource.Preview) {
                CompositionLocalProvider(LocalHapticFeedback provides haptics) { Group(chosen) { chosen = it } }
            }
        }
        restorer.emulateSavedInstanceStateRestore()
        assertEquals(emptyList<HapticFeedbackType>(), haptics.played)
    }

    /** Plan 023: at 100 % font each Link tab has at least 8 dp to give, so the motion can be seen. */
    @Test
    fun aPressedTabWidensAndItsNeighbourGivesWay() {
        show()
        val tabs = labels.map { rule.onNodeWithText(it) }
        val rest = tabs.map { it.width() }
        val eight = with(rule.density) { 8.dp.toPx() }
        for (index in 0..1) {
            tabs[index].performTouchInput { down(center) }
            rule.waitForIdle()
            val gained = tabs[index].width() - rest[index]
            val lost = rest[1 - index] - tabs[1 - index].width()
            assertTrue("tab $index gained $gained px", gained >= eight)
            assertEquals(gained, lost, 1f)
            tabs[index].performTouchInput { cancel() }
            rule.waitForIdle()
            assertEquals(rest[index], tabs[index].width(), 1f)
        }
    }

    @Test
    fun reducedMotionKeepsTheTabsStill() {
        setAnimatorScale(0f)
        show()
        val tab = rule.onNodeWithText("QR code")
        val rest = tab.width()
        tab.performTouchInput { down(center) }
        rule.waitForIdle()
        assertEquals(rest, tab.width(), 0f)
    }

    @Test
    fun noOptionGetsNarrowerThanItsLabel() {
        assertEquals(listOf(115f, 85f), optionWidths(100f, listOf(50, 50), listOf(1f, 0f)))
        assertEquals(listOf(105f, 95f), optionWidths(100f, listOf(50, 95), listOf(1f, 0f)))
        assertEquals(listOf(100f, 100f), optionWidths(100f, listOf(150, 150), listOf(1f, 0f)))
        assertEquals(listOf(92.5f, 115f, 92.5f), optionWidths(100f, listOf(50, 50, 50), listOf(0f, 1f, 0f)))
    }

    private fun pressed(variant: Variant) = rule.captureZap(
        "ButtonGroup-pressed",
        setOf(variant),
        before = {
            onNodeWithText("QR code").performTouchInput { down(center) }
            waitForIdle()
        }
    ) { Group(0) {} }

    @Test
    fun pressedImage() = pressed(Variant.Dark)

    @Test
    fun pressedLargeFontImage() = pressed(Variant.DarkLargeFont)

    @Test
    fun pressedRtlImage() = pressed(Variant.DarkRtl)

    @Test
    fun restImages() = rule.captureZap("ButtonGroup", setOf(Variant.Dark, Variant.Light)) { Group(0) {} }
}

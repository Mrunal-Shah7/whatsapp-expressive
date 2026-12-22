@file:OptIn(ExperimentalMaterial3Api::class)

package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.designsystem.type.LocalZapSmoothTitle
import com.xenostar.zapfast.core.testing.Variant
import com.xenostar.zapfast.core.testing.captureZap
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private val both = setOf(Variant.Dark, Variant.Light)

@Composable
private fun Bar(collapsed: Boolean, withSubtitle: Boolean) {
    val state = rememberZapLargeTitleBarState()
    if (collapsed) SideEffect { state.collapse() }
    ZapLargeTitleBar(
        "Chats",
        state,
        subtitle =
            if (withSubtitle) {
                { iconSize ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(ZapIcons.WifiOff.painter(), null, Modifier.size(iconSize))
                        Text("Waiting for network")
                    }
                }
            } else {
                null
            }
    )
}

@Composable
private fun Half(smooth: Boolean) {
    val state = rememberZapLargeTitleBarState()
    SideEffect { state.behavior.state.heightOffset = state.behavior.state.heightOffsetLimit / 2 }
    CompositionLocalProvider(LocalZapSmoothTitle provides smooth) { ZapLargeTitleBar("Chats", state) }
}

/** The large title bar, expanded and collapsed, with and without a subtitle (change 015, plan step 4). */
@RunWith(AndroidJUnit4::class)
class ZapLargeTitleBarTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun expanded() = compose.captureZap("TitleBarExpanded", both) { Bar(collapsed = false, withSubtitle = false) }

    @Test
    fun expandedWithSubtitle() =
        compose.captureZap("TitleBarExpandedSubtitle", both) { Bar(collapsed = false, withSubtitle = true) }

    @Test
    fun collapsed() = compose.captureZap("TitleBarCollapsed", both) { Bar(collapsed = true, withSubtitle = false) }

    /** AC-11 (spec 023): halfway, the smooth title and the switch. */
    @Test
    fun halfway() = compose.captureZap("TitleBarHalf", setOf(Variant.Dark)) { Half(smooth = true) }

    @Test
    fun halfwaySwitched() = compose.captureZap("TitleBarHalfSwitch", setOf(Variant.Dark)) { Half(smooth = false) }

    /** At 200 % font nothing is clipped, expanded or collapsed. */
    @Test
    fun expandedLargeFont() = compose.captureZap("TitleBarExpandedSubtitle", setOf(Variant.DarkLargeFont)) {
        Bar(collapsed = false, withSubtitle = true)
    }

    @Test
    fun collapsedLargeFont() = compose.captureZap("TitleBarCollapsedSubtitle", setOf(Variant.DarkLargeFont)) {
        Bar(collapsed = true, withSubtitle = true)
    }

    @Test
    fun collapsedWithSubtitle() =
        compose.captureZap("TitleBarCollapsedSubtitle", both) { Bar(collapsed = true, withSubtitle = true) }
}

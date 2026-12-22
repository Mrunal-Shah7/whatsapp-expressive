package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.haptics.RecordingHaptics
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.testing.Variant
import com.xenostar.zapfast.core.testing.captureZap
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The pull-to-refresh indicator while refreshing (change 015, plan step 4). */
@RunWith(AndroidJUnit4::class)
class ZapPullToRefreshTest {
    @get:Rule
    val compose = createComposeRule()

    /**
     * AC-8 (spec 023): one threshold haptic a gesture, however often the point is crossed; a second finger adds none.
     */
    @Test
    fun aPullPlaysOneThresholdAGesture() {
        val haptics = RecordingHaptics()
        var refreshing by mutableStateOf(false)
        compose.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                    ZapPullToRefreshBox(refreshing, {}, Modifier.size(300.dp, 700.dp).testTag("pull")) {
                        LazyColumn(Modifier.fillMaxSize()) { item { Text("Maya Rodriguez") } }
                    }
                }
            }
        }
        // A refresh the app starts moves the indicator with no finger down.
        refreshing = true
        compose.waitForIdle()
        refreshing = false
        compose.waitForIdle()
        assertEquals(emptyList<HapticFeedbackType>(), haptics.played)
        val step = with(compose.density) { 30.dp.toPx() }
        repeat(2) { gesture ->
            compose.onNodeWithTag("pull").performTouchInput {
                down(0, topCenter)
                repeat(15) { moveBy(0, Offset(0f, step)) }
                down(1, center)
                up(1)
                repeat(14) { moveBy(0, Offset(0f, -step)) }
                repeat(14) { moveBy(0, Offset(0f, step)) }
                repeat(14) { moveBy(0, Offset(0f, -step)) }
                up(0)
            }
            compose.waitForIdle()
            assertEquals(List(gesture + 1) { HapticFeedbackType.GestureThresholdActivate }, haptics.played)
        }
    }

    /** AC-5 (spec 023): restored while refreshing, the indicator is out but nothing plays. */
    @Test
    fun aRestoredRefreshIsSilent() {
        val haptics = RecordingHaptics()
        val restorer = StateRestorationTester(compose)
        restorer.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                    ZapPullToRefreshBox(refreshing = true, onRefresh = {}, Modifier.size(300.dp, 700.dp)) {
                        LazyColumn(Modifier.fillMaxSize()) { item { Text("Maya Rodriguez") } }
                    }
                }
            }
        }
        restorer.emulateSavedInstanceStateRestore()
        assertEquals(emptyList<HapticFeedbackType>(), haptics.played)
    }

    @Test
    fun refreshing() =
        compose.captureZap("PullToRefreshRefreshing", setOf(Variant.Dark, Variant.Light), heightDp = 200) {
            ZapPullToRefreshBox(refreshing = true, onRefresh = {}, modifier = Modifier.fillMaxSize()) {
                LazyColumn(Modifier.fillMaxSize()) { item { Text("Maya Rodriguez") } }
            }
        }
}

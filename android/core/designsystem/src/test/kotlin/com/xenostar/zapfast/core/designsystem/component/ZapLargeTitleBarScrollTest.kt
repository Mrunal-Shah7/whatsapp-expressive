package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val BAR = "bar"

/** The bar collapses when its list scrolls down and expands again at the top (change 015). */
@RunWith(AndroidJUnit4::class)
class ZapLargeTitleBarScrollTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun collapsesAndExpandsWithTheList() = check(insideRefresh = false)

    @Test
    fun collapsesInsidePullToRefresh() = check(insideRefresh = true)

    private fun check(insideRefresh: Boolean) {
        lateinit var state: ZapLargeTitleBarState
        compose.setContent {
            ZapTheme {
                state = rememberZapLargeTitleBarState()
                Column(Modifier.fillMaxSize()) {
                    ZapLargeTitleBar("Chats", state, Modifier.testTag(BAR))
                    val list = @androidx.compose.runtime.Composable {
                        LazyColumn(Modifier.fillMaxSize().nestedScroll(state.nestedScrollConnection)) {
                            items(100) { Text("Row $it", Modifier.height(72.dp)) }
                        }
                    }
                    if (insideRefresh) {
                        ZapPullToRefreshBox(refreshing = false, onRefresh = {}, Modifier.weight(1f)) { list() }
                    } else {
                        list()
                    }
                }
            }
        }
        val raw = { "offset=${state.behavior.state.heightOffset} limit=${state.behavior.state.heightOffsetLimit}" }
        val expanded = compose.onNodeWithTag(BAR).getUnclippedBoundsInRoot().height
        compose.onRoot().performTouchInput { swipeUp() }
        compose.waitForIdle()
        assertEquals(raw(), 1f, state.collapsedFraction, 0.01f)
        // The bar itself redraws at its collapsed height, not just its state (the bug found on the phone).
        assertEquals(64f, compose.onNodeWithTag(BAR).getUnclippedBoundsInRoot().height.value, 0.5f)
        compose.onRoot().performTouchInput { swipeDown(startY = height * 0.3f, endY = height * 0.95f) }
        compose.onRoot().performTouchInput { swipeDown(startY = height * 0.3f, endY = height * 0.95f) }
        compose.waitForIdle()
        assertEquals(raw(), 0f, state.collapsedFraction, 0.01f)
        assertEquals(expanded, compose.onNodeWithTag(BAR).getUnclippedBoundsInRoot().height)
    }
}

package com.xenostar.zapfast.core.designsystem.motion

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.testing.setAnimatorScale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** AC-18 (spec 023): which way the screens move, mirrored, and not at all under reduced motion. */
@RunWith(AndroidJUnit4::class)
class ScreenTransitionsTest {
    @get:Rule
    val rule = createComposeRule()

    private var screen by mutableIntStateOf(0)

    @After
    fun restore() = setAnimatorScale(1f)

    /** Where the new screen's left edge is a few frames into [pick], in px from its place. */
    private fun midway(
        direction: LayoutDirection = LayoutDirection.Ltr,
        pick: (ZapScreenTransitions) -> () -> ContentTransform
    ): Float {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                ZapTheme(source = SchemeSource.Preview) {
                    val transform = pick(rememberZapScreenTransitions())
                    AnimatedContent(screen, Modifier.size(300.dp), transitionSpec = { transform() }, label = "t") {
                        Box(Modifier.fillMaxSize().testTag("screen-$it"))
                    }
                }
            }
        }
        rule.mainClock.advanceTimeBy(FRAME * 2)
        val rest = rule.onNodeWithTag("screen-0").fetchSemanticsNode().positionInRoot.x
        screen = 1
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(FRAME * 4)
        return rule.onNodeWithTag("screen-1").fetchSemanticsNode().positionInRoot.x - rest
    }

    @Test
    fun forwardComesFromTheEnd() = assertTrue(midway { it.forward } > 0f)

    @Test
    fun backComesFromTheStart() = assertTrue(midway { it.back } < 0f)

    @Test
    fun rightToLeftMirrors() = assertTrue(midway(LayoutDirection.Rtl) { it.forward } < 0f)

    /** Spec 026: a tab grows from 92 % in its place, no way to the side, and is there sooner than a sub-screen. */
    @Test
    fun tabsGrowInTheirPlace() {
        val start = midway { it.fadeThrough }
        assertTrue("$start", start in 0.5f..24f)
    }

    @Test
    fun reducedMotionJustChanges() {
        setAnimatorScale(0f)
        assertEquals(0f, midway { it.forward }, 0f)
        assertEquals(0, rule.onAllNodesWithTag("screen-0").fetchSemanticsNodes().size)
    }

    private companion object {
        const val FRAME = 16L
    }
}

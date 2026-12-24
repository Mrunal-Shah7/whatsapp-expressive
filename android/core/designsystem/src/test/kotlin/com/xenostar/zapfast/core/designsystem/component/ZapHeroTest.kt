package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.shape.HeroShape
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.testing.RecordingHaptics
import com.xenostar.zapfast.core.testing.setAnimatorScale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val HERO = "hero"
private const val FRAME = 16L

/** AC-6 (spec 027): the large shape under a finger. */
@RunWith(AndroidJUnit4::class)
class ZapHeroTest {
    @get:Rule
    val rule = createComposeRule()

    private val haptics = RecordingHaptics()
    private val scroll = ScrollState(0)

    @After
    fun restore() = setAnimatorScale(1f)

    private val hero get() = rule.onNodeWithTag(HERO)

    private fun progress() = hero.fetchSemanticsNode().config[ZapMorphProgressKey]

    private fun after(ms: Long): Float {
        // Frame by frame: a press is only seen by the frame after it.
        repeat((ms / FRAME).toInt()) {
            Snapshot.sendApplyNotifications()
            rule.mainClock.advanceTimeByFrame()
        }
        return progress()
    }

    private fun show() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                    Column(Modifier.height(400.dp).verticalScroll(scroll)) {
                        ZapHero(HeroShape.Cookie9, Color.Red, Modifier.testTag(HERO).size(160.dp)) {}
                        Box(Modifier.size(10.dp, 1_000.dp))
                    }
                }
            }
        }
        after(50)
    }

    @Test
    fun heldItIsACircleAndLetGoItIsItselfAgain() {
        show()
        assertEquals(0f, progress(), 0f)
        hero.performTouchInput { down(center) }
        val midway = after(100)
        assertTrue("$midway", midway > 0f && midway < 1f)
        assertEquals(1f, after(2_000), 0.001f)
        hero.performTouchInput { up() }
        assertEquals(0f, after(2_000), 0f)
        assertTrue("no haptic", haptics.played.isEmpty())
    }

    @Test
    fun aDragScrollsThePageAndEndsThePress() {
        show()
        hero.performTouchInput { down(center) }
        after(500)
        hero.performTouchInput { repeat(5) { moveBy(Offset(0f, -30f)) } }
        assertEquals("while the finger is still down", 0f, after(2_000), 0f)
        assertTrue("${scroll.value}", scroll.value > 50)
        hero.performTouchInput { up() }
    }

    @Test
    fun talkBackFindsNothing() {
        show()
        val config = hero.fetchSemanticsNode().config
        assertFalse(SemanticsActions.OnClick in config)
        assertFalse(SemanticsProperties.ContentDescription in config)
        assertFalse(SemanticsProperties.Text in config)
    }

    @Test
    fun withReducedMotionItStays() {
        setAnimatorScale(0f)
        show()
        hero.performTouchInput { down(center) }
        assertEquals(0f, after(500), 0f)
    }

    @Test
    fun switchedOffWhileHeldItIsItselfAtOnce() {
        show()
        hero.performTouchInput { down(center) }
        assertEquals(1f, after(2_000), 0.001f)
        setAnimatorScale(0f)
        assertEquals(0f, after(48), 0f)
    }
}

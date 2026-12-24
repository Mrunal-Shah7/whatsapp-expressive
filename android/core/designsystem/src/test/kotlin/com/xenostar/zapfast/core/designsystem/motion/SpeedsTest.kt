package com.xenostar.zapfast.core.designsystem.motion

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.component.MorphingActionButton
import com.xenostar.zapfast.core.designsystem.component.ShapeAvatar
import com.xenostar.zapfast.core.designsystem.component.ZapGrantBadge
import com.xenostar.zapfast.core.designsystem.component.ZapHero
import com.xenostar.zapfast.core.designsystem.component.ZapNavBar
import com.xenostar.zapfast.core.designsystem.component.ZapNavItem
import com.xenostar.zapfast.core.designsystem.expressive.ZapButtonGroup
import com.xenostar.zapfast.core.designsystem.expressive.pressProgress
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.shape.HeroShape
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.testing.setAnimatorScale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** AC-3 (spec 023): the three speeds, and which one each row of the spec's table asks for. */
@RunWith(AndroidJUnit4::class)
class SpeedsTest {
    @get:Rule
    val rule = createComposeRule()

    private val source = MutableInteractionSource()

    @After
    fun restore() = setAnimatorScale(1f)

    private fun asked(content: @Composable () -> Unit): Set<String> {
        val motion = RecordingMotion()
        rule.setContent { RecordingTheme(motion) { content() } }
        rule.waitForIdle()
        return motion.asked
    }

    @Test
    fun eachSpeedIsTheSchemesOwn() {
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                val scheme = MaterialTheme.motionScheme
                assertEquals(scheme.fastSpatialSpec<Float>(), zapSpatial<Float>(ZapSpeed.Fast))
                assertEquals(scheme.defaultSpatialSpec<Float>(), zapSpatial<Float>())
                assertEquals(scheme.slowSpatialSpec<Float>(), zapSpatial<Float>(ZapSpeed.Slow))
                assertEquals(scheme.fastEffectsSpec<Float>(), zapEffects<Float>(ZapSpeed.Fast))
                assertEquals(scheme.defaultEffectsSpec<Float>(), zapEffects<Float>())
                assertEquals(scheme.slowEffectsSpec<Float>(), zapEffects<Float>(ZapSpeed.Slow))
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun buttonPressesAreFast() = assertEquals(setOf("fast"), asked { pressProgress(source) })

    /** The library's own corners are fast too, so the default speed must be absent. */
    @Test
    fun theButtonGroupWidensFast() {
        val asked = asked { ZapButtonGroup(2, 0, {}) { Text("Option $it") } }
        assertTrue("$asked", "fast" in asked && "default" !in asked)
    }

    /** The bar's own offset is the default speed; only the indicator is fast. */
    @Test
    fun theNavIndicatorIsFast() {
        val asked = asked { ZapNavBar(listOf(ZapNavItem(ZapIcons.Chat, "Chats")), 0, {}) }
        assertTrue("$asked", asked.containsAll(setOf("fast", "default")))
    }

    @Test
    fun theMicIconCrossfadesFastWhileItsShapeKeepsTheDefault() {
        val asked = asked { MorphingActionButton(hasText = false, onSend = { true }) }
        // "fast" is the press (change 025); only the shape asks for the default speed.
        assertEquals(setOf("fast effects", "fast", "default"), asked)
    }

    @Test
    fun heroPressIsSlow() = assertEquals(
        setOf("slow"),
        asked {
            ShapeAvatar("c", "Maya Rodriguez", 148.dp, hero = true)
            ZapHero(HeroShape.Cookie9, Color.Red) {}
        }
    )

    @Test
    fun theStatusMorphIsSlow() = assertEquals(
        setOf("slow", "slow effects"),
        asked { ZapGrantBadge(false, HeroShape.Clover4, ZapIcons.Notifications) }
    )

    /** Tabs at the default speed, sub-screens at the slow one (spec 026). */
    @Test
    fun tabsAreDefaultAndSubScreensSlow() = assertEquals(
        setOf("default", "default effects", "slow", "slow effects"),
        asked { rememberZapScreenTransitions() }
    )

    @Test
    fun reducedMotionAsksForNoSpring() {
        setAnimatorScale(0f)
        val asked =
            asked {
                pressProgress(source)
                ZapNavBar(listOf(ZapNavItem(ZapIcons.Chat, "Chats")), 0, {})
                MorphingActionButton(hasText = false, onSend = { true })
                ShapeAvatar("c", "Maya Rodriguez", 148.dp, hero = true)
                ZapHero(HeroShape.Cookie9, Color.Red) {}
                ZapGrantBadge(false, HeroShape.Clover4, ZapIcons.Notifications)
            }
        assertEquals(emptySet<String>(), asked)
    }
}

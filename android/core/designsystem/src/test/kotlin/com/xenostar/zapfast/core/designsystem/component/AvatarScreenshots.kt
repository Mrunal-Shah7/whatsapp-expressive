package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.BrushPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.shape.HeroShape
import com.xenostar.zapfast.core.designsystem.shape.heroShapeFor
import com.xenostar.zapfast.core.testing.Variant
import com.xenostar.zapfast.core.testing.captureZap
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A stand-in photo: a gradient, never a real picture (DESIGN §12). */
private val samplePhoto = BrushPainter(Brush.linearGradient(listOf(Color(0xFFE8A87C), Color(0xFF85586F))))

/** One-letter chat IDs whose hashes (their character codes) select each hero shape in DESIGN §5.3's order. */
private val heroIds = listOf("f", "a", "b", "c", "d", "e")

/** AC-16 and AC-19 (spec 005): the shape avatar's states. */
@RunWith(AndroidJUnit4::class)
class AvatarScreenshots {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun theIdsCoverEveryHeroShape() = assertEquals(HeroShape.entries, heroIds.map(::heroShapeFor))

    @Test
    fun listAvatars() =
        rule.captureZap("Avatar", setOf(Variant.Dark, Variant.Light, Variant.Amoled, Variant.DarkLargeFont)) {
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ShapeAvatar("maya", "Maya Rodriguez", 52.dp, image = samplePhoto)
                ShapeAvatar("maya", "Maya Rodriguez", 52.dp)
                ShapeAvatar("crew", "Weekend hiking crew", 52.dp)
                ShapeAvatar("unknown", "+44 7700 900123", 52.dp)
                ShapeAvatar("jonas", "Jonas", 40.dp)
                ShapeAvatar("dad", "Dad", 32.dp)
            }
        }

    @Test
    fun heroShapes() = rule.captureZap("Avatar-heroes", setOf(Variant.Dark, Variant.Light)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            heroIds.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { ShapeAvatar(it, "Maya Rodriguez", 110.dp, hero = true) }
                }
            }
        }
    }

    private fun pressed(variant: Variant) = rule.captureZap(
        "Avatar-pressed",
        setOf(variant),
        before = {
            onNodeWithTag("hero").performTouchInput { down(center) }
            mainClock.advanceTimeBy(1_000)
            waitForIdle()
        }
    ) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            ShapeAvatar("f", "Maya Rodriguez", 110.dp, hero = true)
            ShapeAvatar("f", "Maya Rodriguez", 110.dp, Modifier.testTag("hero"), hero = true)
        }
    }

    // A held press cannot be repeated on one composition, so each look is its own test.
    @Test
    fun pressedDark() = pressed(Variant.Dark)

    @Test
    fun pressedLight() = pressed(Variant.Light)
}

package com.xenostar.zapfast.core.designsystem.shape

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** AC-6 (spec 005): the corner scale, the bubble shapes and the hero shapes. Outlines need Android's graphics. */
@RunWith(AndroidJUnit4::class)
class ShapesTest {
    private val density = Density(1f)
    private val size = Size(200f, 200f)

    /** Corner radii as top-left, top-right, bottom-right, bottom-left, in px at density 1 (= dp). */
    private fun radii(shape: Shape, direction: LayoutDirection = LayoutDirection.Ltr): List<Float> {
        val r = (shape.createOutline(size, direction, density) as Outline.Rounded).roundRect
        return listOf(
            r.topLeftCornerRadius.x,
            r.topRightCornerRadius.x,
            r.bottomRightCornerRadius.x,
            r.bottomLeftCornerRadius.x
        )
    }

    @Test
    fun theCornerScaleIsDesigns() {
        val expected =
            mapOf(
                ZapShapes.extraSmall to 4f,
                ZapShapes.small to 8f,
                ZapShapes.medium to 12f,
                ZapShapes.large to 16f,
                ZapShapes.largeIncreased to 20f,
                ZapShapes.extraLarge to 28f,
                ZapShapes.extraLargeIncreased to 32f,
                ZapShapes.extraExtraLarge to 48f
            )
        for ((shape, radius) in expected) assertEquals(List(4) { radius }, radii(shape))
    }

    @Test
    fun bubbleCornersFollowDesignSection52() {
        val r = 20.dp
        val t = 6.dp
        assertEquals(BubbleCorners(r, r, r, r), bubbleCorners(BubblePosition.Single, outgoing = false))
        assertEquals(BubbleCorners(r, r, r, t), bubbleCorners(BubblePosition.First, outgoing = false))
        assertEquals(BubbleCorners(t, r, r, t), bubbleCorners(BubblePosition.Middle, outgoing = false))
        assertEquals(BubbleCorners(t, r, r, r), bubbleCorners(BubblePosition.Last, outgoing = false))
        assertEquals(BubbleCorners(r, r, r, r), bubbleCorners(BubblePosition.Single, outgoing = true))
        assertEquals(BubbleCorners(r, r, t, r), bubbleCorners(BubblePosition.First, outgoing = true))
        assertEquals(BubbleCorners(r, t, t, r), bubbleCorners(BubblePosition.Middle, outgoing = true))
        assertEquals(BubbleCorners(r, t, r, r), bubbleCorners(BubblePosition.Last, outgoing = true))
    }

    @Test
    fun bubblesMirrorInRightToLeft() {
        val incomingFirst = bubbleShape(BubblePosition.First, outgoing = false)
        assertEquals(listOf(20f, 20f, 20f, 6f), radii(incomingFirst, LayoutDirection.Ltr))
        assertEquals(listOf(20f, 20f, 6f, 20f), radii(incomingFirst, LayoutDirection.Rtl))
    }

    @Test
    fun aChatAlwaysGetsTheSameHeroShape() {
        // String.hashCode is specified: "a" is 97, so index 1; this ID's hash is Int.MIN_VALUE, so floorMod gives 4.
        assertEquals(HeroShape.Clover4, heroShapeFor("a"))
        assertEquals(Int.MIN_VALUE, "polygenelubricants".hashCode())
        assertEquals(HeroShape.Cookie6, heroShapeFor("polygenelubricants"))
        val random = Random(42)
        repeat(10_000) {
            val id = random.nextLong().toString() + "@s.whatsapp.net"
            assertTrue(heroShapeFor(id) in HeroShape.entries)
            assertEquals(heroShapeFor(id), heroShapeFor(String(id.toCharArray())))
        }
    }
}

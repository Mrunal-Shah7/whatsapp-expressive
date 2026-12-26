package com.xenostar.zapfast.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val LEAST = 0.2f
private const val CLOSE = 0.0001f

/** AC-7 (spec 028): the frame turns with the photo and never leaves it. */
class CropFrameTest {
    private val frame = CropFrame(rect = CropRect(0.2f, 0.3f, 0.6f, 0.9f))

    private fun assertRect(expected: CropRect, actual: CropRect) {
        val pairs = listOf(
            expected.left to actual.left,
            expected.top to actual.top,
            expected.right to actual.right,
            expected.bottom to actual.bottom
        )
        assertTrue("$expected and $actual", pairs.all { (a, b) -> kotlin.math.abs(a - b) < CLOSE })
    }

    private fun CropFrame.drag(handle: CropHandle, dx: Float, dy: Float) = dragged(handle, dx, dy, LEAST, LEAST)

    /** Anticlockwise: what was at the top is at the left. */
    @Test
    fun theFrameTurnsAlong() {
        val once = frame.turned()
        assertEquals(1, once.turns)
        assertRect(CropRect(0.3f, 0.4f, 0.9f, 0.8f), once.rect)
    }

    @Test
    fun fourTurnsAreNone() {
        val round = frame.turned().turned().turned().turned()
        assertEquals(0, round.turns)
        assertRect(frame.rect, round.rect)
        assertNull(CropFrame().turned().turned().turned().turned().toEdit())
    }

    @Test
    fun aHandleMovesOnlyItsEdges() {
        assertRect(CropRect(0.1f, 0.2f, 0.6f, 0.9f), frame.drag(CropHandle.TopLeft, -0.1f, -0.1f).rect)
        assertRect(CropRect(0.2f, 0.2f, 0.6f, 0.9f), frame.drag(CropHandle.Top, -0.1f, -0.1f).rect)
        assertRect(CropRect(0.2f, 0.2f, 0.7f, 0.9f), frame.drag(CropHandle.TopRight, 0.1f, -0.1f).rect)
        assertRect(CropRect(0.2f, 0.3f, 0.7f, 0.9f), frame.drag(CropHandle.Right, 0.1f, 0.05f).rect)
        assertRect(CropRect(0.2f, 0.3f, 0.7f, 0.95f), frame.drag(CropHandle.BottomRight, 0.1f, 0.05f).rect)
        assertRect(CropRect(0.2f, 0.3f, 0.6f, 0.8f), frame.drag(CropHandle.Bottom, 0.1f, -0.1f).rect)
        assertRect(CropRect(0.3f, 0.3f, 0.6f, 0.8f), frame.drag(CropHandle.BottomLeft, 0.1f, -0.1f).rect)
        assertRect(CropRect(0.3f, 0.3f, 0.6f, 0.9f), frame.drag(CropHandle.Left, 0.1f, -0.1f).rect)
    }

    @Test
    fun noHandleLeavesThePhotoOrCrossesTheOther() {
        for (handle in CropHandle.entries) {
            for (far in listOf(-5f, 5f)) {
                val rect = frame.drag(handle, far, far).rect
                assertTrue("$handle $far", rect.left >= 0f && rect.top >= 0f && rect.right <= 1f && rect.bottom <= 1f)
                val wide = rect.right - rect.left
                val high = rect.bottom - rect.top
                assertTrue("$handle $far", wide >= LEAST - CLOSE && high >= LEAST - CLOSE)
            }
        }
    }

    @Test
    fun theInsideMovesTheWholeFrame() {
        assertRect(CropRect(0.6f, 0f, 1f, 0.6f), frame.drag(CropHandle.Inside, 5f, -5f).rect)
    }

    /** A narrow strip of a long photo, drawn small: the least the finger can hold is wider than the frame. */
    @Test
    fun aFrameSmallerThanTheLeastStays() {
        val small = CropFrame(rect = CropRect(0.4f, 0.4f, 0.5f, 0.5f))
        assertRect(small.rect, small.drag(CropHandle.TopLeft, 0.1f, 0.1f).rect)
        assertRect(CropRect(0.3f, 0.3f, 0.5f, 0.5f), small.drag(CropHandle.TopLeft, -0.1f, -0.1f).rect)
    }

    @Test
    fun anEditComesBackAsItWas() {
        assertNull(CropFrame().toEdit())
        assertEquals(PhotoEdit(1, null), CropFrame().turned().toEdit())
        assertEquals(PhotoEdit(0, frame.rect), frame.toEdit())
        assertEquals(frame.turned(), CropFrame.of(frame.turned().toEdit()))
        assertEquals(CropFrame(), CropFrame.of(null))
    }
}

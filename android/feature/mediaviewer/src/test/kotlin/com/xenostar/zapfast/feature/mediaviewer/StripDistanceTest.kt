package com.xenostar.zapfast.feature.mediaviewer

import androidx.compose.ui.unit.Density
import org.junit.Assert.assertEquals
import org.junit.Test

/** The strip's scroll (change 023): items are 44 dp with 6 dp gaps, the shown one 56 dp; here 1 dp is 1 px. */
class StripDistanceTest {
    private fun distance(target: Int, current: Int, first: Int, offset: Int) =
        stripDistance(target, current, first, offset, Density(1f))

    @Test
    fun forward() = assertEquals(150f, distance(target = 3, current = 5, first = 0, offset = 0), 0f)

    @Test
    fun fromPartOfAnItem() = assertEquals(130f, distance(target = 3, current = 5, first = 0, offset = 20), 0f)

    @Test
    fun alreadyThere() = assertEquals(0f, distance(target = 3, current = 5, first = 3, offset = 0), 0f)

    /** The way back crosses the larger, shown item. */
    @Test
    fun backPastTheShownItem() = assertEquals(-362f, distance(target = 3, current = 5, first = 10, offset = 0), 0f)
}

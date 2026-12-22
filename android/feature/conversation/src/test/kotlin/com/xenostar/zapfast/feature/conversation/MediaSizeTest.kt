package com.xenostar.zapfast.feature.conversation

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

/** AC-1: proportions kept, clamped; square when unknown. */
class MediaSizeTest {
    @Test
    fun proportions() {
        assertEquals(DpSize(200.dp, 150.dp), mediaSize(1600, 1200, 200.dp))
        assertEquals("very wide", DpSize(200.dp, 100.dp), mediaSize(4000, 500, 200.dp))
        assertEquals("very tall", DpSize(200.dp, 250.dp), mediaSize(500, 4000, 200.dp))
        assertEquals(DpSize(200.dp, 200.dp), mediaSize(null, 1200, 200.dp))
        assertEquals(DpSize(200.dp, 200.dp), mediaSize(0, 0, 200.dp))
    }
}

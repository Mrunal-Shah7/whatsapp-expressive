package com.xenostar.zapfast.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ProductTest {
    @Test
    fun applicationIdIsThePermanentId() {
        // PRD D-02. The app module's ApplicationIdTest checks the built app against this same constant.
        assertEquals("com.xenostar.zapfast", Product.APPLICATION_ID)
    }
}

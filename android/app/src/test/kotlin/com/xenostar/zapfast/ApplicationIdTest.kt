package com.xenostar.zapfast

import com.xenostar.zapfast.core.model.Product
import org.junit.Assert.assertEquals
import org.junit.Test

class ApplicationIdTest {
    @Test
    fun builtApplicationIdIsThePermanentOne() {
        // PRD D-02: the ID is permanent once installed. A different ID would install a second app beside the
        // first, without its archive or its link. BuildConfig comes from app/build.gradle.kts, so this fails if
        // that file and core:model ever disagree.
        assertEquals(Product.APPLICATION_ID, BuildConfig.APPLICATION_ID)
    }
}

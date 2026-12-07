package com.xenostar.zapfast

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BuildConfigTest {
    @Test
    fun coreCommitIsAFullSha() {
        // TRD §9.3: the core submodule's commit, read from git. "unknown" (git missing) fails this on purpose:
        // tests always run in a checkout.
        assertTrue(BuildConfig.CORE_COMMIT, Regex("^[0-9a-f]{40}$").matches(BuildConfig.CORE_COMMIT))
    }

    @Test
    fun debugVersionIsDev() {
        // Change 008: only a release tag sets the version; any other build is 0.0.0-dev, code 1.
        assertEquals("0.0.0-dev", BuildConfig.VERSION_NAME)
        assertEquals(1, BuildConfig.VERSION_CODE)
    }
}

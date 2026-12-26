package com.xenostar.zapfast.core.data.upload

import com.xenostar.zapfast.core.testing.FakeSendQualityStore
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** AC-2 (spec 028): one switch, shown at once and stored. */
class HdSwitchTest {
    @Test
    fun beginsAsStoredAndStoresEachTurn() = runTest {
        val store = FakeSendQualityStore(initial = true)
        val switch = HdSwitch(store, backgroundScope)
        runCurrent()
        assertTrue(switch.hd.value)
        switch.set(false)
        assertFalse("at once", switch.hd.value)
        runCurrent()
        assertFalse(store.hd.value)
        switch.set(true)
        switch.set(false)
        switch.set(true)
        runCurrent()
        assertTrue(switch.hd.value && store.hd.value)
    }

    @Test
    fun aTurnBeforeTheStoreAnswersStays() = runTest {
        val switch = HdSwitch(FakeSendQualityStore(initial = false), backgroundScope)
        switch.set(true)
        runCurrent()
        assertTrue(switch.hd.value)
    }
}

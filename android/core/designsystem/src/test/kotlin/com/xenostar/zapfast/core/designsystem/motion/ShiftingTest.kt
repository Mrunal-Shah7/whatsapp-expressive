package com.xenostar.zapfast.core.designsystem.motion

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** AC-3 (spec 026): how long the items of a list glide after a change. */
@RunWith(AndroidJUnit4::class)
class ShiftingTest {
    @get:Rule
    val rule = createComposeRule()

    private var keys by mutableStateOf(listOf("a", "b", "c"))
    private var shifting = false

    private fun pass(ms: Long): Boolean {
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(ms)
        return shifting
    }

    @Test
    fun aChangeLastsUntilTheGlidesAreOver() {
        rule.mainClock.autoAdvance = false
        rule.setContent { shifting = rememberShifting(keys) }
        assertFalse("the first keys are no change", pass(50))
        keys = listOf("b", "a", "c")
        assertTrue(pass(32))
        assertTrue(pass(300))
        assertFalse(pass(200))
    }

    /** Two chats that take turns at the top: the second change restores the first order. */
    @Test
    fun goingBackToTheOldOrderIsAChangeToo() {
        rule.mainClock.autoAdvance = false
        rule.setContent { shifting = rememberShifting(keys) }
        keys = listOf("b", "a", "c")
        assertTrue(pass(100))
        keys = listOf("a", "b", "c")
        assertTrue(pass(32))
        assertTrue("counted from the last change", pass(350))
        assertFalse(pass(200))
    }
}

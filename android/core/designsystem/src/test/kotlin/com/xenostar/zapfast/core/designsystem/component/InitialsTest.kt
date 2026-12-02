package com.xenostar.zapfast.core.designsystem.component

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** AC-19 (spec 005, question 4): the initials rule. */
class InitialsTest {
    @Test
    fun initials() {
        assertEquals("MR", initialsOf("Maya Rodriguez"))
        assertEquals("MR", initialsOf("  Maya  Ana   Rodriguez "))
        assertEquals("É", initialsOf("Élodie"))
        assertEquals("M", initialsOf("maya"))
        assertEquals("WC", initialsOf("Weekend hiking crew"))
        assertEquals("DS", initialsOf("Dad 2 (Spain)  Sol"))
        assertNull(initialsOf("+44 7700 900123"))
        assertNull(initialsOf(""))
        assertNull(initialsOf("   "))
    }
}

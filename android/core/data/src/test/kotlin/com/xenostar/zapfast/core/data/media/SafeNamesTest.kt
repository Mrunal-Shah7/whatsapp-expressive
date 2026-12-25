package com.xenostar.zapfast.core.data.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** AC-16 (spec 028): a name someone else chose cannot lead anywhere, or look like another. */
class SafeNamesTest {
    @Test
    fun anOrdinaryNameStays() {
        for (name in listOf("Beach.jpg", "Plan für Größe 2.pdf", "माया.pdf", "🏔️ hike.mp4", "archive.tar.gz")) {
            assertEquals(name, SafeNames.clean(name))
        }
    }

    @Test
    fun whatANameMustNotHoldGoes() {
        assertEquals("etcpasswd", SafeNames.clean("../../etc/passwd"))
        assertEquals("CWindowsa.txt", SafeNames.clean("C\\Windows\\a.txt"))
        assertEquals("ab.txt", SafeNames.clean("a\u0000\n\u007Fb.txt"))
        assertEquals("photogpj.exe", SafeNames.clean("photo\u202Egpj.exe"))
        assertEquals("ab", SafeNames.clean("\u200Ea\u061C\u2066\u2069b\u200F"))
        assertEquals("hidden", SafeNames.clean(" . .hidden. "))
    }

    @Test
    fun aLongNameKeepsItsExtension() {
        assertEquals("a".repeat(116) + ".pdf", SafeNames.clean("a".repeat(300) + ".pdf"))
        assertEquals("a".repeat(120), SafeNames.clean("a".repeat(300)))
        assertEquals("no extension of that length", 120, SafeNames.clean("a." + "b".repeat(300))!!.length)
        val emoji = SafeNames.clean("a" + "🏔".repeat(100) + ".jpg")!!
        assertTrue(emoji.length <= 120 && emoji.endsWith("🏔.jpg"))
    }

    @Test
    fun nothingLeftIsNoName() {
        for (name in listOf(null, "", "  ", "...", "/", "\u202E")) assertNull(SafeNames.clean(name))
    }
}

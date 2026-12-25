package com.xenostar.zapfast.core.media

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** AC-22 (spec 028): a photo keeps its picture and loses what it says about itself. */
class JpegCleanerTest {
    private val start = bytes(0xFF, 0xD8)
    private val end = bytes(0xFF, 0xD9)
    private val jfif = segment(0xE0, "JFIF\u0000".ascii() + bytes(1, 1, 0, 0, 1, 0, 1, 0, 0))
    private val profile = segment(0xE2, "ICC_PROFILE\u0000".ascii() + bytes(1, 1, 9, 9))
    private val adobe = segment(0xEE, "Adobe".ascii())
    private val tables = segment(0xDB, bytes(0, 1, 2, 3))
    private val frame = segment(0xC0, bytes(8, 0, 1, 0, 1, 1))

    // A stuffed prefix and a restart marker belong to the data.
    private val scan = segment(0xDA, bytes(1, 1, 0)) + bytes(5, 0xFF, 0x00, 6, 0xFF, 0xD3, 7)
    private val details = segment(0xE1, "Exif\u0000\u0000 GPS SECRET".ascii()) +
        segment(0xE1, "http://ns.adobe.com/xap/1.0/\u0000 SECRET".ascii()) +
        segment(0xED, "Photoshop 3.0\u0000 SECRET".ascii()) + segment(0xFE, "SECRET".ascii())
    private val clean = start + jfif + profile + adobe + tables + frame + scan + end

    private fun cleaned(file: ByteArray): ByteArray? {
        val output = ByteArrayOutputStream()
        return if (JpegCleaner.clean(ByteArrayInputStream(file), output)) output.toByteArray() else null
    }

    @Test
    fun aPhotoWithoutDetailsStaysAsItIs() = assertArrayEquals(clean, cleaned(clean))

    @Test
    fun detailsGoAndThePictureStays() {
        val file = start + jfif + details + profile + adobe + tables + frame + scan + end
        assertArrayEquals(clean, cleaned(file))
    }

    /** Thumbnails, other pictures' indexes and signed origins sit in the other application segments. */
    @Test
    fun aMakersOwnSegmentsGoToo() {
        val own = segment(0xE0, "JFXX\u0000 SECRET".ascii()) + segment(0xE2, "MPF\u0000 SECRET".ascii()) +
            segment(0xEB, "JP SECRET".ascii()) + segment(0xEC, "Ducky".ascii()) + segment(0xEF, "SECRET".ascii())
        assertArrayEquals(clean, cleaned(start + jfif + own + profile + adobe + tables + frame + scan + end))
    }

    /** It can show what was cut away. */
    @Test
    fun jfifsOwnSmallPictureGoes() {
        val head = "JFIF\u0000".ascii() + bytes(1, 1, 0, 0, 1, 0, 1)
        val with = segment(0xE0, head + bytes(1, 2) + "SECRET".ascii())
        assertArrayEquals(clean, cleaned(start + with + profile + adobe + tables + frame + scan + end))
    }

    /** A motion photo's video or a second picture. */
    @Test
    fun whatFollowsThePictureGoes() = assertArrayEquals(clean, cleaned(clean + "ftypmp42 SECRET".ascii() + clean))

    @Test
    fun aProgressivePhotoKeepsEveryScan() {
        val second = segment(0xC4, bytes(1, 2)) + segment(0xDA, bytes(1, 2, 0)) + bytes(8, 9)
        val whole = start + jfif + tables + frame + scan + second + end
        val between = start + jfif + tables + frame + scan + segment(0xE1, "SECRET".ascii()) +
            segment(0xFE, "SECRET".ascii()) + second + end
        assertArrayEquals(whole, cleaned(whole))
        assertArrayEquals(whole, cleaned(between))
    }

    /** Some cameras fill up with prefixes, and some files stop short of their end. */
    @Test
    fun oddButReadable() {
        assertArrayEquals(clean, cleaned(start + bytes(0xFF, 0xFF) + clean.drop(2).toByteArray()))
        assertArrayEquals(clean, cleaned(clean.dropLast(2).toByteArray()))
    }

    @Test
    fun whatIsNoJpegIsRefused() {
        val broken = mapOf(
            "empty" to ByteArray(0),
            "a PNG" to bytes(0x89, 0x50, 0x4E, 0x47),
            "a segment past the end" to start + bytes(0xFF, 0xE1, 0x40, 0x00, 1, 2),
            "a length that cannot be" to start + bytes(0xFF, 0xE1, 0x00, 0x01),
            "no marker" to start + bytes(1, 2, 3),
            "no picture" to start + jfif + end,
            "cut in its header" to (start + jfif + tables)
        )
        for ((name, file) in broken) assertFalse(name, cleaned(file) != null)
        assertTrue(cleaned(clean) != null)
    }

    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    private fun String.ascii() = toByteArray(Charsets.US_ASCII)

    private fun segment(code: Int, content: ByteArray): ByteArray {
        val length = content.size + 2
        return bytes(0xFF, code, length shr 8, length and 0xFF) + content
    }
}

package com.xenostar.zapfast.core.media

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val PLACE = "+12.9716+077.5946/"

/** AC-22 (spec 028): a video loses its place, and nothing in it moves. */
class Mp4LocationsTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val type = box("ftyp", "mp42".ascii())
    private val data = box("mdat", "the pictures $PLACE stay".ascii())
    private val xyz = box("\u00A9xyz", byteArrayOf(0, 18, 0, 0) + PLACE.ascii())
    private val title = box("\u00A9nam", "Beach".ascii())

    private fun removed(file: ByteArray): ByteArray {
        val video = folder.newFile()
        video.writeBytes(file)
        Mp4Locations.remove(video)
        return video.readBytes().also { video.delete() }
    }

    private fun emptied(box: ByteArray, header: Int = 8) =
        box.copyOf(4) + "free".ascii() + box.copyOfRange(8, header) + ByteArray(box.size - header)

    @Test
    fun aVideoWithoutAPlaceStaysAsItIs() {
        val file = type + box("moov", box("mvhd", ByteArray(20)) + box("udta", title)) + data
        assertArrayEquals(file, removed(file))
    }

    @Test
    fun placesInUserDataAreEmptied() {
        val loci = box("loci", PLACE.ascii())
        val xmp = box("XMP_", "<x>$PLACE</x>".ascii())
        fun file(place: ByteArray, three: ByteArray, words: ByteArray) =
            type + box("moov", box("trak", box("udta", three)) + box("udta", title + place + words)) + data
        assertArrayEquals(file(emptied(xyz), emptied(loci), emptied(xmp)), removed(file(xyz, loci, xmp)))
    }

    /** Apple's names stand apart from their values, before or after them, in a versioned box or a plain one. */
    @Test
    fun onlyThePlaceAmongApplesValuesGoes() {
        val names = box(
            "keys",
            int(0) + int(3) + key("com.apple.quicktime.make") +
                key("com.apple.quicktime.location.ISO6709") + key("com.apple.quicktime.location.accuracy.horizontal")
        )
        fun value(number: Int, words: String) = int(8 + words.length) + int(number) + words.ascii()
        val make = value(1, "Maker")
        val place = value(2, PLACE)
        val accuracy = value(3, "4.1")
        for (version in listOf(int(0), ByteArray(0))) {
            for (namesFirst in listOf(true, false)) {
                fun file(where: ByteArray, how: ByteArray): ByteArray {
                    val values = box("ilst", make + where + how)
                    val parts = if (namesFirst) names + values else box("hdlr", int(7)) + values + names
                    return type + data + box("moov", box("meta", version + parts))
                }
                assertArrayEquals(
                    "version ${version.size}, names first $namesFirst",
                    file(emptied(place), emptied(accuracy)),
                    removed(file(place, accuracy))
                )
            }
        }
    }

    @Test
    fun aWholeXmpBoxGoesAndAnotherUuidStays() {
        val id = "be7acfcb97a942e89c71999491e3afac".chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        val xmp = box("uuid", id + "<x>$PLACE</x>".ascii())
        val other = box("uuid", id.reversedArray() + "other".ascii())
        assertArrayEquals(type + emptied(xmp) + other + data, removed(type + xmp + other + data))
    }

    /** A drone's or an action camera's own track of places; the picture and the sound stay. */
    @Test
    fun aTrackThatIsNeitherPictureNorSoundGoes() {
        fun track(kind: String) = box(
            "trak",
            box("tkhd", ByteArray(8)) +
                box("mdia", box("mdhd", ByteArray(8)) + box("hdlr", int(0) + int(0) + kind.ascii() + ByteArray(12)))
        )
        val camera = track("meta")
        fun file(own: ByteArray) = type + data + box("moov", track("vide") + own + track("soun") + box("trak", int(8)))
        assertArrayEquals(file(emptied(camera)), removed(file(camera)))
    }

    /** A 64-bit size, a last box that runs to the end, and QuickTime's zero at the end of user data. */
    @Test
    fun everyWayToGiveASize() {
        fun long(name: String, content: ByteArray) = int(1) + name.ascii() + int(0) + int(16 + content.size) + content
        val longXyz = long("\u00A9xyz", PLACE.ascii())
        fun file(place: ByteArray, second: ByteArray) =
            long("mdat", "pictures".ascii()) + int(0) + "moov".ascii() + box("udta", place + second + int(0))
        assertArrayEquals(file(emptied(xyz), emptied(longXyz, header = 16)), removed(file(xyz, longXyz)))
    }

    /** Cut short, or with a size that cannot be: it is left as it is, and nothing hangs or grows. */
    @Test
    fun aBrokenFileIsNoTrouble() {
        val whole = type + box("moov", box("udta", title + xyz)) + data
        for (length in 0..whole.size step 3) {
            val cut = whole.copyOf(length)
            assertEquals(length, removed(cut).size)
        }
        val wrong = type + int(4) + "moov".ascii() + int(-1) + "udta".ascii()
        assertArrayEquals(wrong, removed(wrong))
        // The place is out even where its box was cut.
        val cut = removed((type + box("moov", box("udta", xyz))).dropLast(3).toByteArray())
        assertFalse(String(cut, Charsets.US_ASCII).contains("+12.9"))
    }

    private fun String.ascii() = toByteArray(Charsets.ISO_8859_1)

    private fun int(value: Int): ByteArray =
        ByteArrayOutputStream().also { DataOutputStream(it).writeInt(value) }.toByteArray()

    private fun box(name: String, content: ByteArray) = int(8 + content.size) + name.ascii() + content

    private fun key(name: String) = int(8 + name.length) + "mdta".ascii() + name.ascii()
}

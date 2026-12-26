package com.xenostar.zapfast.core.model

import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** AC-4, AC-6 and AC-8 (spec 028): what goes as what, and how large. */
class SendRulesTest {
    private val over = SendRules.MAX_BYTES + 1

    private fun item(mime: String, bytes: Long = 5L, origin: SendOrigin = SendOrigin.Gallery) =
        SendItem("content://1", mime, bytes, null, origin)

    @Test
    fun whatGoesAsWhat() {
        for (mime in listOf("image/jpeg", "image/png", "image/webp", "image/heic", "image/avif", "IMAGE/JPEG")) {
            assertEquals(mime, UploadKind.Photo, SendRules.kindOf(item(mime)))
        }
        assertEquals(UploadKind.Video, SendRules.kindOf(item("video/mp4")))
        for (mime in listOf("image/gif", "video/quicktime", "video/webm", "application/pdf", "audio/mpeg", "")) {
            assertEquals(mime, UploadKind.Document, SendRules.kindOf(item(mime)))
        }
        for (mime in listOf("image/jpeg", "video/mp4")) {
            assertEquals(mime, UploadKind.Document, SendRules.kindOf(item(mime, origin = SendOrigin.Document)))
        }
    }

    @Test
    fun onlyAVideoToBeShrunkMayBeOverTheLimit() {
        for (hd in listOf(false, true)) {
            for (mime in listOf("image/jpeg", "video/mp4", "application/pdf")) {
                assertTrue("$mime $hd", SendRules.admits(item(mime, SendRules.MAX_BYTES), hd))
            }
            assertFalse(SendRules.admits(item("image/jpeg", over), hd))
            assertFalse(SendRules.admits(item("application/pdf", over), hd))
            assertFalse(SendRules.admits(item("video/mp4", over, SendOrigin.Document), hd))
            assertEquals(!hd, SendRules.admits(item("video/mp4", over), hd))
        }
    }

    @Test
    fun aLargeVideoInHdBlocksSend() {
        val items = listOf(item("image/jpeg"), item("video/mp4", over))
        assertTrue(SendRules.blocksSend(items, hd = true))
        assertFalse(SendRules.blocksSend(items, hd = false))
        assertFalse(SendRules.blocksSend(listOf(item("video/mp4", SendRules.MAX_BYTES)), hd = true))
    }

    @Test
    fun viewOnceOnlyForOnePhotoSentAsMedia() {
        val photo = item("image/jpeg")
        assertTrue(SendRules.viewOnceAllowed(listOf(photo)))
        assertFalse(SendRules.viewOnceAllowed(emptyList()))
        assertFalse(SendRules.viewOnceAllowed(listOf(photo, photo)))
        assertFalse(SendRules.viewOnceAllowed(listOf(item("image/jpeg", origin = SendOrigin.Document))))
        assertFalse(SendRules.viewOnceAllowed(listOf(item("video/mp4"))))
        assertFalse(SendRules.viewOnceAllowed(listOf(item("image/gif"))))
    }

    @Test
    fun standardSizes() {
        assertEquals(PixelSize(1_600, 1_200), SendRules.photoTarget(4_000, 3_000))
        assertEquals(PixelSize(1_200, 1_600), SendRules.photoTarget(3_000, 4_000))
        assertEquals(PixelSize(1_600, 900), SendRules.photoTarget(1_600, 900))
        assertEquals("never nothing", PixelSize(1_600, 1), SendRules.photoTarget(16_000, 3))
        assertEquals(PixelSize(1_280, 720), SendRules.videoTarget(3_840, 2_160))
        assertEquals(PixelSize(720, 1_280), SendRules.videoTarget(1_080, 1_920))
        assertEquals(PixelSize(854, 480), SendRules.videoTarget(854, 480))
        assertEquals("both sides even", PixelSize(1_562, 720), SendRules.videoTarget(2_343, 1_080))
    }

    @Test
    fun aNameForAFileWithoutOne() {
        val zone = ZoneId.of("Asia/Kolkata")
        assertEquals("ZapFast 1970-01-01 05.30", SendRules.fallbackName(0L, zone, "ZapFast"))
        assertEquals("Document 1970-01-01 05.30", SendRules.fallbackName(0L, zone, "Document"))
    }
}

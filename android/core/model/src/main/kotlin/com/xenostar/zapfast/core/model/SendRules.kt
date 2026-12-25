package com.xenostar.zapfast.core.model

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class PixelSize(val width: Int, val height: Int)

/** What may be sent, as what, and how large (spec 028, "The send preview" and "Quality"). */
object SendRules {
    /** The most items of one send. */
    const val MAX_ITEMS = 30

    /** The largest file the core takes. */
    const val MAX_BYTES = 100L * 1024 * 1024

    private const val PHOTO_SIDE = 1_600
    private const val VIDEO_SIDE = 720
    private const val MP4 = "video/mp4"
    private const val GIF = "image/gif"

    /** Picked as a document, a GIF, a video WhatsApp does not play, or neither a picture nor a video. */
    fun goesAsDocument(item: SendItem): Boolean {
        val mime = item.mime.lowercase(Locale.ROOT)
        val media = (mime.startsWith("image/") && mime != GIF) || mime == MP4
        return item.origin == SendOrigin.Document || !media
    }

    fun kindOf(item: SendItem): UploadKind = when {
        goesAsDocument(item) -> UploadKind.Document
        item.mime.startsWith("video/", ignoreCase = true) -> UploadKind.Video
        else -> UploadKind.Photo
    }

    /** Whether the item can be sent at its size: only a video that will be shrunk may be over the limit. */
    fun admits(item: SendItem, hd: Boolean): Boolean =
        item.sizeBytes <= MAX_BYTES || (kindOf(item) == UploadKind.Video && !hd)

    /** Send waits while a video over the limit would go at its own size. */
    fun blocksSend(items: List<SendItem>, hd: Boolean): Boolean =
        hd && items.any { it.sizeBytes > MAX_BYTES && kindOf(it) == UploadKind.Video }

    /** View once is for one photo, sent as a photo. */
    fun viewOnceAllowed(items: List<SendItem>): Boolean = items.singleOrNull()?.let(::kindOf) == UploadKind.Photo

    /** A photo's standard size: its longer side at most 1,600 px. */
    fun photoTarget(width: Int, height: Int): PixelSize {
        val longer = max(width, height)
        if (longer <= PHOTO_SIDE) return PixelSize(width, height)
        val scale = PHOTO_SIDE.toDouble() / longer
        return PixelSize(scaled(width, scale), scaled(height, scale))
    }

    /** A video's standard size: its shorter side at most 720 px, and both sides even, as encoders need. */
    fun videoTarget(width: Int, height: Int): PixelSize {
        val shorter = min(width, height)
        if (shorter <= VIDEO_SIDE) return PixelSize(width, height)
        val scale = VIDEO_SIDE.toDouble() / shorter
        return PixelSize(scaled(width, scale, step = 2), scaled(height, scale, step = 2))
    }

    /** A name for a file that has none: "ZapFast 2026-12-22 14.05". */
    fun fallbackName(timeMs: Long, zone: ZoneId, prefix: String): String =
        "$prefix ${NameTime.format(Instant.ofEpochMilli(timeMs).atZone(zone))}"

    private fun scaled(side: Int, scale: Double, step: Int = 1): Int =
        ((side * scale / step).roundToInt() * step).coerceAtLeast(step)

    private val NameTime = DateTimeFormatter.ofPattern("yyyy-MM-dd HH.mm", Locale.ROOT)
}

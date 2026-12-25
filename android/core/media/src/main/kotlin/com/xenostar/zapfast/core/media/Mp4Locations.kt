package com.xenostar.zapfast.core.media

import java.io.File
import java.io.RandomAccessFile

private const val HEADER = 8L
private const val LONG_HEADER = 16L
private const val TO_THE_END = 0L
private const val LONG_SIZE = 1L
private const val UINT = 0xFFFFFFFFL
private const val UUID_BYTES = 16
private const val MOST_KEYS = 1_024
private const val LONGEST_KEY = 1_024L
private const val BLOCK = 8_192
private const val APPLE_LOCATION = "com.apple.quicktime.location."

private val Moov = type("moov")
private val Trak = type("trak")
private val Udta = type("udta")
private val Meta = type("meta")
private val Keys = type("keys")
private val Ilst = type("ilst")
private val Uuid = type("uuid")
private val Free = type("free")

/** Where a video was taken: QuickTime's text, 3GPP's box, and XMP, which can say it too. */
private val Places = setOf(type("\u00A9xyz"), type("loci"), type("XMP_"))
private val XmpUuid = "be7acfcb97a942e89c71999491e3afac".chunked(2).map { it.toInt(16).toByte() }.toByteArray()

/**
 * Takes the place out of an MP4 in the file itself (plan 028, "Removing a video's location"): its boxes become empty
 * ones of the same size, so nothing else moves and the video is not encoded again.
 */
internal object Mp4Locations {
    fun remove(file: File) = RandomAccessFile(file, "rw").use { Walk(it).inside(0, it.length(), parent = null) }

    private class Box(val type: Int, val start: Long, val content: Long, val end: Long)

    private class Walk(private val file: RandomAccessFile) {
        /** Goes through the boxes from [from] to [to]; [parent] is null for the file itself. */
        fun inside(from: Long, to: Long, parent: Int?) {
            for (box in boxes(from, to, topLevel = parent == null)) {
                when {
                    parent == Udta && box.type in Places -> empty(box)
                    parent == null && box.type == Uuid && isXmp(box) -> empty(box)
                    box.type == Meta -> meta(box)
                    box.type == Moov || box.type == Trak || box.type == Udta -> inside(box.content, box.end, box.type)
                }
            }
        }

        private fun boxes(from: Long, to: Long, topLevel: Boolean): List<Box> {
            val found = mutableListOf<Box>()
            var box = boxAt(from, to, topLevel)
            while (box != null) {
                found += box
                box = boxAt(box.end, to, topLevel)
            }
            return found
        }

        /** The box at [at]; null at the end, and where there is no box. */
        private fun boxAt(at: Long, to: Long, topLevel: Boolean): Box? {
            if (to - at < HEADER) return null
            file.seek(at)
            val size = file.readInt().toLong() and UINT
            val type = file.readInt()
            val long = size == LONG_SIZE && to - at >= LONG_HEADER
            val header = if (long) LONG_HEADER else HEADER
            val length = when {
                long -> file.readLong()

                // Inside another box it is a list's end, not a box.
                size == TO_THE_END && topLevel -> to - at

                else -> size
            }
            // A file cut short: what is left of its last box.
            val end = if (length > to - at) to else at + length
            return if (length < header) null else Box(type, at, at + header, end)
        }

        /** Names and values apart: a value says by its number which name it has. */
        private fun meta(meta: Box) {
            // ISO's has a version before its boxes, QuickTime's has not.
            val versioned = meta.end - meta.content >= Int.SIZE_BYTES && intAt(meta.content) == 0
            val first = if (versioned) meta.content + Int.SIZE_BYTES else meta.content
            val boxes = boxes(first, meta.end, topLevel = false)
            val places = boxes.firstOrNull { it.type == Keys }?.let(::placeKeys).orEmpty()
            for (list in boxes.filter { it.type == Ilst }) {
                boxes(list.content, list.end, topLevel = false)
                    .filter { it.type in places || it.type in Places }
                    .forEach(::empty)
            }
        }

        /** The numbers, from 1, of the names that stand for a place. */
        private fun placeKeys(keys: Box): Set<Int> {
            val first = keys.content + 2 * Int.SIZE_BYTES
            val count = if (first > keys.end) 0 else intAt(keys.content + Int.SIZE_BYTES).coerceIn(0, MOST_KEYS)
            val places = mutableSetOf<Int>()
            var at = first
            var number = 1
            var size = keySize(at, keys.end)
            while (number <= count && size != null) {
                val name = ByteArray((size - HEADER).coerceAtMost(LONGEST_KEY).toInt())
                file.seek(at + HEADER)
                file.readFully(name)
                if (String(name, Charsets.UTF_8).startsWith(APPLE_LOCATION)) places += number
                at += size
                number++
                size = keySize(at, keys.end)
            }
            return places
        }

        private fun keySize(at: Long, end: Long): Long? =
            if (end - at < HEADER) null else (intAt(at).toLong() and UINT).takeIf { it in HEADER..end - at }

        private fun isXmp(box: Box): Boolean {
            if (box.end - box.content < UUID_BYTES) return false
            val id = ByteArray(UUID_BYTES)
            file.seek(box.content)
            file.readFully(id)
            return id.contentEquals(XmpUuid)
        }

        private fun empty(box: Box) {
            file.seek(box.start + Int.SIZE_BYTES)
            file.writeInt(Free)
            file.seek(box.content)
            val zeros = ByteArray(BLOCK)
            var left = box.end - box.content
            while (left > 0) {
                val count = left.coerceAtMost(BLOCK.toLong()).toInt()
                file.write(zeros, 0, count)
                left -= count
            }
        }

        private fun intAt(at: Long): Int {
            file.seek(at)
            return file.readInt()
        }
    }
}

private fun type(name: String): Int = name.fold(0) { all, char -> (all shl Byte.SIZE_BITS) or char.code }

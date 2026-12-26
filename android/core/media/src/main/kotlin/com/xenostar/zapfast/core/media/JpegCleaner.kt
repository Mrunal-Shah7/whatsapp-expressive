package com.xenostar.zapfast.core.media

import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream

private const val PREFIX = 0xFF
private const val SOI = 0xD8
private const val EOI = 0xD9
private const val SOS = 0xDA
private const val APP0 = 0xE0
private const val APP2 = 0xE2
private const val APP14 = 0xEE
private const val APP15 = 0xEF
private const val COM = 0xFE
private const val TEM = 0x01
private const val LENGTH_BYTES = 2

/** JFIF's name, version, density, and the width and height of its small picture. */
private const val JFIF_BYTES = 14
private const val BYTE_BITS = 8
private val Restarts = 0xD0..0xD7
private val Jfif = "JFIF\u0000".toByteArray(Charsets.US_ASCII)
private val ColourProfile = "ICC_PROFILE\u0000".toByteArray(Charsets.US_ASCII)

/**
 * Copies a JPEG without what it says about itself (plan 028, "Removing a photo's details"): Exif with the place and
 * the camera, XMP, IPTC, comments, and whatever a maker adds, after the picture too. The picture's own bytes are
 * copied as they are.
 */
internal object JpegCleaner {
    /** False when [input] is not a whole JPEG; what [output] got is then of no use. */
    fun clean(input: InputStream, output: OutputStream): Boolean = try {
        Copy(input.buffered(), output.buffered()).run()
    } catch (_: EOFException) {
        false
    }

    // One function for each part of the format.
    @Suppress("TooManyFunctions")
    private class Copy(private val input: InputStream, private val output: OutputStream) {
        private var scans = 0

        fun run(): Boolean {
            if (required() != PREFIX || required() != SOI) broken()
            marker(SOI)
            var code = nextMarker()
            while (code != EOI) {
                if (code == TEM || code in Restarts) marker(code) else segment(code)
                code = if (code == SOS) scan() else nextMarker()
            }
            marker(EOI)
            output.flush()
            return scans > 0
        }

        /** The code after the next prefix; prefixes may be repeated. */
        private fun nextMarker(): Int {
            if (required() != PREFIX) broken()
            var code = required()
            while (code == PREFIX) code = required()
            return code
        }

        /** Copies a segment, or passes over it. */
        private fun segment(code: Int) {
            val length = (required() shl BYTE_BITS) or required()
            if (code == SOI || length < LENGTH_BYTES) broken()
            val content = ByteArray(length - LENGTH_BYTES)
            var read = 0
            while (read < content.size) {
                val count = input.read(content, read, content.size - read)
                if (count < 0) broken()
                read += count
            }
            if (keeps(code, content)) write(code, if (code == APP0) withoutThumbnail(content) else content)
        }

        private fun write(code: Int, content: ByteArray) {
            val length = content.size + LENGTH_BYTES
            marker(code)
            output.write(length shr BYTE_BITS)
            output.write(length)
            output.write(content)
        }

        /** JFIF may carry a small picture of its own, of what the photo was once. */
        private fun withoutThumbnail(jfif: ByteArray): ByteArray =
            if (jfif.size <= JFIF_BYTES) jfif else jfif.copyOf(JFIF_BYTES).also { it.fill(0, JFIF_BYTES - 2) }

        private fun keeps(code: Int, content: ByteArray): Boolean = when (code) {
            APP0 -> content.startsWith(Jfif)
            APP2 -> content.startsWith(ColourProfile)
            APP14 -> true
            in APP0..APP15, COM -> false
            else -> true
        }

        /** Copies a scan's data, up to the marker after it, which it returns. A file that ends in it is ended here. */
        private fun scan(): Int {
            scans++
            var next: Int? = null
            while (next == null) {
                val byte = input.read()
                if (byte == PREFIX) {
                    next = afterPrefix()
                } else if (byte < 0) {
                    next = EOI
                } else {
                    output.write(byte)
                }
            }
            return next
        }

        /** Within a scan: null where the prefix is part of its data, which is copied; else the marker that ends it. */
        private fun afterPrefix(): Int? {
            var code = input.read()
            while (code == PREFIX) code = input.read()
            val data = code == 0 || code in Restarts
            if (data) marker(code)
            return if (data) null else code.takeIf { it > 0 } ?: EOI
        }

        private fun required(): Int = input.read().also { if (it < 0) broken() }

        private fun broken(): Nothing = throw EOFException()

        private fun marker(code: Int) {
            output.write(PREFIX)
            output.write(code)
        }
    }
}

private fun ByteArray.startsWith(other: ByteArray): Boolean =
    size >= other.size && other.indices.all { this[it] == other[it] }

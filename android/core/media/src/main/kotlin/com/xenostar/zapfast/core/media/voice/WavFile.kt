package com.xenostar.zapfast.core.media.voice

import java.io.Closeable
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

private const val HEADER = 44

/** `RIFF` and the size after it, which that size leaves out. */
private const val RIFF_HEAD = 8
private const val FORMAT_BYTES = 16
private const val IEEE_FLOAT: Short = 3
private const val BITS: Short = 32
private const val RIFF_SIZE_AT = 4
private const val DATA_SIZE_AT = 40

/** ZapFast's recordings: WAV files of mono 32-bit float samples at 48 kHz, as the core's bridge reads them. */
object Wav {
    const val RATE = 48_000
    const val SAMPLE_BYTES = 4

    /** 50 ms. */
    const val BLOCK_SAMPLES = 2_400
}

private fun little(size: Int): ByteBuffer = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN)

/** A recording's first bytes, with nothing in it yet. */
private fun header(): ByteArray = little(HEADER)
    .put("RIFF".toByteArray()).putInt(HEADER - RIFF_HEAD)
    .put("WAVEfmt ".toByteArray()).putInt(FORMAT_BYTES)
    .putShort(IEEE_FLOAT).putShort(1)
    .putInt(Wav.RATE).putInt(Wav.RATE * Wav.SAMPLE_BYTES)
    .putShort(Wav.SAMPLE_BYTES.toShort()).putShort(BITS)
    .put("data".toByteArray()).putInt(0)
    .array()

/** Writes a recording to [file], over what is there. Its sizes are right after [fixSizes] and [close] only. */
class WavWriter(file: File) : Closeable {
    private val out = RandomAccessFile(file, "rw")
    private var block = little(Wav.BLOCK_SAMPLES * Wav.SAMPLE_BYTES)

    var samples = 0L
        private set

    init {
        out.setLength(0)
        out.write(header())
    }

    /** The first [count] of [values]. */
    fun append(values: FloatArray, count: Int = values.size) {
        val bytes = count * Wav.SAMPLE_BYTES
        if (block.capacity() < bytes) block = little(bytes)
        block.clear()
        block.asFloatBuffer().put(values, 0, count)
        out.write(block.array(), 0, bytes)
        samples += count
    }

    /** What is written so far is on the phone's storage, also when it is switched off. */
    fun flush() = out.fd.sync()

    fun fixSizes() = out.writeSizes(samples)

    override fun close() = out.use { fixSizes() }
}

/** Says in the header how much sound there is, then stands at the end of the file. */
private fun RandomAccessFile.writeSizes(samples: Long) {
    val data = (samples * Wav.SAMPLE_BYTES).toInt()
    for ((at, bytes) in listOf(RIFF_SIZE_AT to HEADER - RIFF_HEAD + data, DATA_SIZE_AT to data)) {
        seek(at.toLong())
        write(little(Int.SIZE_BYTES).putInt(bytes).array())
    }
    seek(length())
}

object WavReader {
    /** Makes a recording that was cut short one that players play: they go by the sizes in its header. */
    fun repair(file: File) = RandomAccessFile(file, "rw").use { it.writeSizes(samples(file)) }

    /**
     * The loudness (RMS) of each [blockSamples] of a recording, to the end of the file: one cut short has an old size
     * in its header. Null for a file that is no recording of ZapFast's.
     */
    fun readLevels(file: File, blockSamples: Int = Wav.BLOCK_SAMPLES): FloatArray? = try {
        file.inputStream().buffered().use { input ->
            val head = ByteArray(HEADER)
            if (input.fill(head) == HEADER && isRecording(head)) levels(input, blockSamples) else null
        }
    } catch (_: IOException) {
        null
    }

    private fun levels(input: InputStream, blockSamples: Int): FloatArray {
        val levels = ArrayList<Float>()
        val bytes = ByteArray(blockSamples * Wav.SAMPLE_BYTES)
        do {
            val samples = input.fill(bytes) / Wav.SAMPLE_BYTES
            if (samples > 0) levels += loudness(bytes, samples)
        } while (samples == blockSamples)
        return levels.toFloatArray()
    }

    /** How many whole samples [file] holds. */
    fun samples(file: File): Long = ((file.length() - HEADER).coerceAtLeast(0)) / Wav.SAMPLE_BYTES

    /** As much of [bytes] as there is; `readNBytes` came with Android 13. */
    private fun InputStream.fill(bytes: ByteArray): Int {
        var filled = 0
        while (filled < bytes.size) {
            val count = read(bytes, filled, bytes.size - filled)
            if (count < 0) break
            filled += count
        }
        return filled
    }

    /** Whether [head] is one of ZapFast's own, but for the sizes. */
    private fun isRecording(head: ByteArray): Boolean {
        val own = header()
        val sizes = listOf(RIFF_SIZE_AT, DATA_SIZE_AT).flatMap { it until it + Int.SIZE_BYTES }
        return own.indices.all { it in sizes || own[it] == head[it] }
    }

    private fun loudness(bytes: ByteArray, samples: Int): Float {
        val values = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
        return rms(FloatArray(samples).also(values::get), samples)
    }
}

/** The loudness of the first [count] of [values]: 0 for silence, 1 for the loudest there is. */
fun rms(values: FloatArray, count: Int = values.size): Float {
    if (count == 0) return 0f
    var sum = 0.0
    for (index in 0 until count) sum += values[index].toDouble() * values[index]
    return sqrt(sum / count).toFloat().coerceIn(0f, 1f)
}

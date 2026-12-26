package com.xenostar.zapfast.core.media.voice

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** AC-20 (spec 029): a recording as the bridge reads it (`voice_file.rs`), also one that was cut short. */
class WavFileTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val file by lazy { File(folder.root, "recording.wav") }

    private fun int(at: Int) = ByteBuffer.wrap(file.readBytes()).order(ByteOrder.LITTLE_ENDIAN).getInt(at)

    @Test
    fun theHeaderIsThatOfAFloatRecording() {
        WavWriter(file).use {
            it.append(floatArrayOf(0.5f, -0.5f))
            it.append(floatArrayOf(1f, 9f, 9f), count = 1)
            assertEquals(3L, it.samples)
        }
        val bytes = file.readBytes()
        assertEquals(44 + 12, bytes.size)
        assertEquals("RIFF WAVE fmt  data", listOf(0, 8, 12, 36).joinToString(" ") { String(bytes, it, 4) })
        val header = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(listOf(3, 1, 4, 32), listOf(20, 22, 32, 34).map { header.getShort(it).toInt() })
        assertEquals(listOf(16, 48_000, 192_000), listOf(16, 24, 28).map(header::getInt))
        assertEquals(48 to 12, int(4) to int(40))
        assertEquals(1f, header.getFloat(52))
        assertEquals(3L, WavReader.samples(file))
    }

    /** Paused, then resumed: what comes after the sizes were written goes to the end. */
    @Test
    fun itGoesOnAfterTheSizesAreFixed() {
        WavWriter(file).use {
            it.append(FloatArray(10))
            it.fixSizes()
            assertEquals(40, int(40))
            it.append(FloatArray(5))
        }
        assertEquals(60, int(40))
        assertEquals(44L + 60, file.length())
    }

    @Test
    fun theLoudnessOfEachBlock() {
        WavWriter(file).use {
            it.append(FloatArray(4) { index -> if (index % 2 == 0) 0.5f else -0.5f })
            it.append(FloatArray(4))
            it.append(floatArrayOf(1f, 1f))
        }
        assertArrayEquals(floatArrayOf(0.5f, 0f, 1f), WavReader.readLevels(file, 4), 0.0001f)
    }

    /** ZapFast was stopped while it recorded: the sizes are old, and the last sample is half there. */
    @Test
    fun aRecordingCutShortIsReadToItsEnd() {
        val writer = WavWriter(file)
        writer.append(FloatArray(8) { 0.25f })
        writer.flush()
        file.appendBytes(byteArrayOf(1, 2))
        assertEquals(0, int(40))
        assertArrayEquals(floatArrayOf(0.25f, 0.25f), WavReader.readLevels(file, 4), 0.0001f)
        assertEquals(8L, WavReader.samples(file))
        writer.close()
    }

    @Test
    fun anythingElseIsNoRecording() {
        assertNull(WavReader.readLevels(file))
        file.writeText("not a recording")
        assertNull(WavReader.readLevels(file))
        WavWriter(file).close()
        assertEquals("nothing in it yet", 0, WavReader.readLevels(file)!!.size)
        file.writeBytes(file.readBytes().also { it[20] = 1 })
        assertNull("whole numbers", WavReader.readLevels(file))
    }
}

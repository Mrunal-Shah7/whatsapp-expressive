package com.xenostar.zapfast.core.model

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The voice types of change 029 (plan, "Model types"). */
class VoiceTest {
    @Test
    fun barsOfALongRecording() {
        val levels = FloatArray(128) { if (it < 64) 0.5f else 0.25f }
        val bars = Waveform.fromLevels(levels)
        assertEquals(64, bars.size)
        assertTrue(bars.take(32).all { it.toInt() == 100 } && bars.drop(32).all { it.toInt() == 50 })
        assertArrayEquals("samples by the same rule", bars, Waveform.fromSamples(levels, levels.size))
    }

    @Test
    fun barsOfAShortSilentOrEmptyOne() {
        val short = Waveform.fromLevels(floatArrayOf(0.1f, 0.2f))
        assertTrue(short.take(32).all { it.toInt() == 50 } && short.drop(32).all { it.toInt() == 100 })
        assertArrayEquals(ByteArray(64), Waveform.fromLevels(FloatArray(200)))
        assertEquals(0, Waveform.fromLevels(FloatArray(0)).size)
        assertEquals(0, Waveform.fromSamples(FloatArray(10), 0).size)
    }

    /** Only what was recorded counts, not the rest of the buffer; and its length times 64 is more than an Int holds. */
    @Test
    fun barsOfAFullBuffer() {
        val samples = FloatArray(48_000 * 60 * 15 + 10)
        samples.fill(0.5f, 0, samples.size - 10)
        samples.fill(1f, samples.size - 10, samples.size)
        assertTrue(Waveform.fromSamples(samples, samples.size - 10).all { it.toInt() == 100 })
    }

    @Test
    fun theSpeedGoesRound() {
        assertEquals(VoiceSpeed.OneAndHalf, VoiceSpeed.Normal.next())
        assertEquals(VoiceSpeed.Twice, VoiceSpeed.OneAndHalf.next())
        assertEquals(VoiceSpeed.Normal, VoiceSpeed.Twice.next())
    }

    @Test
    fun factsAreComparedByContentAndHideTheirBars() {
        val facts = VoiceFacts(byteArrayOf(0, 50, 100, 127, -1), played = true)
        assertEquals(facts, VoiceFacts(byteArrayOf(0, 50, 100, 127, -1), played = true))
        assertEquals(facts.hashCode(), VoiceFacts(byteArrayOf(0, 50, 100, 127, -1), played = true).hashCode())
        assertNotEquals(facts, facts.copy(played = false))
        assertEquals(listOf(0f, 0.5f, 1f, 1f, 0f), facts.levels())
        assertEquals("VoiceFacts(played=true)", facts.toString())
        assertTrue(MediaKind.Voice.isSound && MediaKind.Audio.isSound)
        assertFalse(MediaKind.Video.isSound)
    }
}

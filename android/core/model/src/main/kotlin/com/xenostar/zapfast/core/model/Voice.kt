package com.xenostar.zapfast.core.model

import kotlin.math.roundToInt
import kotlin.math.sqrt

/** A recording that was not sent yet, kept in a folder of its own (change 029). */
@JvmInline
value class VoiceDraftId(val value: String)

/** What a notification's intent carries to open a chat, at a message if there is one (change 029). */
object OpenChat {
    const val EXTRA_CHAT = "com.xenostar.zapfast.OPEN_CHAT"
    const val EXTRA_MESSAGE = "com.xenostar.zapfast.OPEN_MESSAGE"
}

/** The 64 bars a voice note is sent with, from 0 to 100, as the core makes them (`voice::waveform`; change 029). */
object Waveform {
    const val BARS = 64
    private const val MOST = 100

    /** From a recording's [levels], each the RMS of one of its blocks; none gives no bars. */
    fun fromLevels(levels: FloatArray): ByteArray = when {
        levels.isEmpty() -> ByteArray(0)
        levels.size < BARS -> scaled(FloatArray(BARS) { levels[it * levels.size / BARS] })
        else -> bars(levels, levels.size)
    }

    /** From the first [count] of [samples]. */
    fun fromSamples(samples: FloatArray, count: Int): ByteArray =
        if (count < BARS) fromLevels(samples.copyOf(count)) else bars(samples, count)

    private fun bars(values: FloatArray, count: Int): ByteArray = scaled(
        FloatArray(BARS) { bar ->
            val from = slice(bar, count)
            val to = maxOf(slice(bar + 1, count), from + 1)
            var sum = 0.0
            for (index in from until to) sum += values[index].toDouble() * values[index]
            sqrt(sum / (to - from)).toFloat()
        }
    )

    /** Long: fifteen minutes of samples times 64 is more than an Int holds. */
    private fun slice(bar: Int, count: Int): Int = (bar.toLong() * count / BARS).toInt()

    private fun scaled(bars: FloatArray): ByteArray {
        val loudest = bars.max()
        return ByteArray(BARS) { if (loudest > 0f) (bars[it] / loudest * MOST).roundToInt().toByte() else 0 }
    }
}

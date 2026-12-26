package com.xenostar.zapfast.core.media.voice

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioRecordingConfiguration
import android.media.MediaRecorder
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.Closeable
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Where a recording's sound comes from (change 029): the microphone, or a test's samples. */
fun interface PcmSource {
    /** Starts it; null without the permission, or when it cannot start. */
    fun open(): PcmStream?
}

/** Mono samples at 48 kHz, from -1 to 1. */
interface PcmStream : Closeable {
    /** Fills [block], waiting for it; how many it read, and 0 or less once there is no more. Off the main thread. */
    suspend fun read(block: FloatArray): Int

    /** Android gives the microphone to another app, and silence here. */
    val silenced: StateFlow<Boolean>
}

@Singleton
class MicPcmSource
@Inject
constructor(@param:ApplicationContext private val context: Context) : PcmSource {
    // Checked just before; a refusal in between is a SecurityException, caught below. Each return is a reason not to
    // record.
    @SuppressLint("MissingPermission")
    @Suppress("ReturnCount")
    override fun open(): PcmStream? {
        val allowed = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val least = AudioRecord.getMinBufferSize(Wav.RATE, CHANNEL, ENCODING)
        if (!allowed || least <= 0) return null
        val record = try {
            AudioRecord(MediaRecorder.AudioSource.MIC, Wav.RATE, CHANNEL, ENCODING, maxOf(least * 2, SECOND))
        } catch (_: SecurityException) {
            return null
        } catch (_: IllegalArgumentException) {
            return null
        }
        return if (starts(record)) MicStream(record, context.getSystemService(AudioManager::class.java)) else null
    }

    private fun starts(record: AudioRecord): Boolean {
        val started = record.state == AudioRecord.STATE_INITIALIZED && runCatching { record.startRecording() }.isSuccess
        // It says nothing when another app, or a call, has the microphone for itself.
        val recording = started && record.recordingState == AudioRecord.RECORDSTATE_RECORDING
        if (!recording) record.release()
        return recording
    }

    private companion object {
        const val CHANNEL = AudioFormat.CHANNEL_IN_MONO
        const val ENCODING = AudioFormat.ENCODING_PCM_FLOAT

        /** What it keeps while the phone's storage is slow. */
        const val SECOND = Wav.RATE * Wav.SAMPLE_BYTES
    }
}

private class MicStream(private val record: AudioRecord, private val manager: AudioManager) : PcmStream {
    private val mutableSilenced = MutableStateFlow(false)
    override val silenced: StateFlow<Boolean> = mutableSilenced.asStateFlow()

    private val watch = object : AudioManager.AudioRecordingCallback() {
        override fun onRecordingConfigChanged(configs: List<AudioRecordingConfiguration>) {
            val own = configs.firstOrNull { it.clientAudioSessionId == record.audioSessionId } ?: return
            mutableSilenced.value = own.isClientSilenced
        }
    }

    init {
        manager.registerAudioRecordingCallback(watch, null)
    }

    override suspend fun read(block: FloatArray): Int = record.read(block, 0, block.size, AudioRecord.READ_BLOCKING)

    override fun close() {
        manager.unregisterAudioRecordingCallback(watch)
        runCatching { record.stop() }
        record.release()
    }
}

package com.xenostar.zapfast.core.data.voice

import android.content.Context
import com.xenostar.zapfast.core.media.voice.Wav
import com.xenostar.zapfast.core.media.voice.WavReader
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.VoiceDraftId
import com.xenostar.zapfast.core.model.Waveform
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.time.Clock
import java.util.UUID
import javax.inject.Inject
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private const val VERSION = 1
private const val UNFINISHED = -1

/** A voice note that was not sent before ZapFast stopped (spec 029, "Sending a voice note"). */
class RestoredDraft(
    val id: VoiceDraftId,
    val chat: ChatId,
    val quoteId: String?,
    val seconds: Int,
    val waveform: ByteArray,
    val createdAtMs: Long
) {
    override fun toString(): String = "RestoredDraft(id=$id, seconds=$seconds)"
}

/**
 * Recordings from the first moment until they are sent or deleted, in a folder of ZapFast's own (plan 029, "Unsent
 * voice notes"). They outlive ZapFast being stopped.
 */
interface VoiceDrafts {
    /** Throws `IOException` when the phone is full. */
    suspend fun create(chat: ChatId, quoteId: String?): VoiceDraftId

    fun recording(id: VoiceDraftId): File

    /** Its recording is over: how long it is, and its bars. */
    suspend fun finish(id: VoiceDraftId, seconds: Int, waveform: ByteArray)

    /** The core made it the message [messageId]: from here on it is never offered again. */
    suspend fun stored(id: VoiceDraftId, messageId: String)

    suspend fun delete(id: VoiceDraftId)

    suspend fun wipe()

    /** What an earlier run left unsent, oldest first; anything else of it is deleted. */
    suspend fun restore(): List<RestoredDraft>
}

/** Where files are read and written, a test dispatcher in tests. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class VoiceDispatcher

// The interface's functions, and how a note is kept.
@Suppress("TooManyFunctions")
@Singleton
class DefaultVoiceDrafts internal constructor(
    private val root: File,
    private val clock: Clock,
    private val dispatcher: CoroutineDispatcher
) : VoiceDrafts {
    @Inject
    constructor(
        @ApplicationContext context: Context,
        clock: Clock,
        @VoiceDispatcher dispatcher: CoroutineDispatcher
    ) : this(File(context.filesDir, "voice/outgoing"), clock, dispatcher)

    private class Note(
        val chat: String,
        val quoteId: String?,
        val seconds: Int,
        val waveform: ByteArray,
        val createdAtMs: Long,
        val messageId: String?
    ) {
        fun with(
            seconds: Int = this.seconds,
            waveform: ByteArray = this.waveform,
            messageId: String? = this.messageId
        ) = Note(chat, quoteId, seconds, waveform, createdAtMs, messageId)
    }

    private val mutex = Mutex()

    /** Made since ZapFast started: [restore] is about the runs before. */
    private val own = mutableSetOf<String>()

    private fun folder(id: VoiceDraftId) = File(root, id.value)

    override fun recording(id: VoiceDraftId): File = File(folder(id), "recording.wav")

    private suspend fun <T> files(block: () -> T): T = withContext(dispatcher) { mutex.withLock { block() } }

    override suspend fun create(chat: ChatId, quoteId: String?): VoiceDraftId = files {
        val id = VoiceDraftId(UUID.randomUUID().toString())
        own += id.value
        val folder = folder(id)
        if (!folder.mkdirs()) throw IOException("no folder for a recording")
        try {
            write(folder, Note(chat.value, quoteId, UNFINISHED, ByteArray(0), clock.millis(), null))
        } catch (error: IOException) {
            folder.deleteRecursively()
            throw error
        }
        id
    }

    override suspend fun finish(id: VoiceDraftId, seconds: Int, waveform: ByteArray) =
        change(id) { it.with(seconds = seconds, waveform = waveform) }

    override suspend fun stored(id: VoiceDraftId, messageId: String) = change(id) { it.with(messageId = messageId) }

    private suspend fun change(id: VoiceDraftId, how: (Note) -> Note) = files {
        val folder = folder(id)
        read(folder)?.let { write(folder, how(it)) }
        Unit
    }

    override suspend fun delete(id: VoiceDraftId) = files {
        folder(id).deleteRecursively()
        Unit
    }

    override suspend fun wipe() = files {
        root.deleteRecursively()
        Unit
    }

    override suspend fun restore(): List<RestoredDraft> = files {
        root.listFiles().orEmpty().filter { it.name !in own }.mapNotNull { folder ->
            restored(folder).also { if (it == null) folder.deleteRecursively() }
        }.sortedBy { it.createdAtMs }
    }

    /** Null for what the core already took, what is shorter than a second, and what is no recording. */
    private fun restored(folder: File): RestoredDraft? {
        val note = read(folder)?.takeIf { it.messageId == null } ?: return null
        val id = VoiceDraftId(folder.name)
        val recording = recording(id)
        // Stopped while it recorded: what is there of it counts.
        val seconds = if (note.seconds >= 0) note.seconds else (WavReader.samples(recording) / Wav.RATE).toInt()
        return WavReader.readLevels(recording)?.takeIf { seconds > 0 }?.let { levels ->
            val waveform = if (note.seconds >= 0) note.waveform else Waveform.fromLevels(levels)
            RestoredDraft(id, ChatId(note.chat), note.quoteId, seconds, waveform, note.createdAtMs)
        }
    }

    /** Whole, or not at all: written beside the old one, and put in its place. */
    private fun write(folder: File, note: Note) {
        val next = File(folder, "note.tmp")
        next.outputStream().use { file ->
            val out = DataOutputStream(file)
            out.writeByte(VERSION)
            out.writeUTF(note.chat)
            out.writeOptional(note.quoteId)
            out.writeInt(note.seconds)
            out.writeShort(note.waveform.size)
            out.write(note.waveform)
            out.writeLong(note.createdAtMs)
            out.writeOptional(note.messageId)
            out.flush()
            file.fd.sync()
        }
        Files.move(next.toPath(), File(folder, "note.bin").toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
    }

    private fun read(folder: File): Note? = try {
        DataInputStream(File(folder, "note.bin").inputStream().buffered()).use { from ->
            if (from.readByte().toInt() != VERSION) return null
            Note(
                chat = from.readUTF(),
                quoteId = from.readOptional(),
                seconds = from.readInt(),
                waveform = ByteArray(from.readUnsignedShort()).also(from::readFully),
                createdAtMs = from.readLong(),
                messageId = from.readOptional()
            )
        }
    } catch (_: IOException) {
        null
    }

    private fun DataOutputStream.writeOptional(value: String?) {
        writeBoolean(value != null)
        if (value != null) writeUTF(value)
    }

    private fun DataInputStream.readOptional(): String? = if (readBoolean()) readUTF() else null
}

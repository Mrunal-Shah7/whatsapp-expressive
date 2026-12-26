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
private const val NOTE = "note.bin"

/** The note's name while the core has it. A new name needs no room, unlike a new note. */
private const val STORED = "note.stored"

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

    /** The core made it a message: should ZapFast stop now, it does not come back. Needs no room on the phone. */
    suspend fun stored(id: VoiceDraftId)

    /** Its message did not go out after all, and is gone from the core: it may come back. */
    suspend fun unsent(id: VoiceDraftId)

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
        val createdAtMs: Long
    )

    private val mutex = Mutex()

    /** Made since ZapFast started: [restore] is about the runs before. */
    private val own = mutableSetOf<String>()

    private fun folder(id: VoiceDraftId) = File(root, id.value)

    override fun recording(id: VoiceDraftId): File = File(folder(id), "recording.wav")

    /** In the order they were asked for: the lock comes before the other thread. */
    private suspend fun <T> files(block: () -> T): T = mutex.withLock { withContext(dispatcher) { block() } }

    override suspend fun create(chat: ChatId, quoteId: String?): VoiceDraftId = files {
        val id = VoiceDraftId(UUID.randomUUID().toString())
        own += id.value
        val folder = folder(id)
        if (!folder.mkdirs()) throw IOException("no folder for a recording")
        try {
            write(folder, Note(chat.value, quoteId, UNFINISHED, ByteArray(0), clock.millis()))
        } catch (error: IOException) {
            folder.deleteRecursively()
            throw error
        }
        id
    }

    override suspend fun finish(id: VoiceDraftId, seconds: Int, waveform: ByteArray) = files {
        val folder = folder(id)
        read(folder)?.let { write(folder, Note(it.chat, it.quoteId, seconds, waveform, it.createdAtMs)) }
        Unit
    }

    override suspend fun stored(id: VoiceDraftId) = rename(id, NOTE, STORED)

    override suspend fun unsent(id: VoiceDraftId) = rename(id, STORED, NOTE)

    private suspend fun rename(id: VoiceDraftId, from: String, to: String) = files {
        val note = File(folder(id), from)
        if (note.exists()) Files.move(note.toPath(), File(folder(id), to).toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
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
        val note = read(folder) ?: return null
        val id = VoiceDraftId(folder.name)
        val recording = recording(id)
        val whole = note.seconds > 0 && recording.exists()
        // Stopped while it recorded: what is there of it counts. Only then all of it is read.
        val seconds = if (whole) note.seconds else (WavReader.samples(recording) / Wav.RATE).toInt()
        val waveform = when {
            whole -> note.waveform
            seconds > 0 -> WavReader.readLevels(recording)?.let(Waveform::fromLevels)?.also { repair(recording) }
            else -> null
        }
        return waveform?.let { RestoredDraft(id, ChatId(note.chat), note.quoteId, seconds, it, note.createdAtMs) }
    }

    /** Without it the note is still sent whole: the core's bridge reads to the end of the file. */
    private fun repair(recording: File) {
        runCatching { WavReader.repair(recording) }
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
            out.flush()
            file.fd.sync()
        }
        Files.move(next.toPath(), File(folder, NOTE).toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
    }

    private fun read(folder: File): Note? = try {
        DataInputStream(File(folder, NOTE).inputStream().buffered()).use { from ->
            if (from.readByte().toInt() != VERSION) return null
            Note(
                chat = from.readUTF(),
                quoteId = from.readOptional(),
                seconds = from.readInt(),
                waveform = ByteArray(from.readUnsignedShort()).also(from::readFully),
                createdAtMs = from.readLong()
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

package com.xenostar.zapfast.core.testing

import com.xenostar.zapfast.core.data.upload.SendQualityStore
import com.xenostar.zapfast.core.data.upload.UploadRepository
import com.xenostar.zapfast.core.data.upload.UploadSources
import com.xenostar.zapfast.core.media.MediaPreparer
import com.xenostar.zapfast.core.media.PrepareResult
import com.xenostar.zapfast.core.media.PreviewMaker
import com.xenostar.zapfast.core.model.PendingUpload
import com.xenostar.zapfast.core.model.PhotoEdit
import com.xenostar.zapfast.core.model.PixelSize
import com.xenostar.zapfast.core.model.SendBatch
import com.xenostar.zapfast.core.model.SendItem
import com.xenostar.zapfast.core.model.UploadFailure
import com.xenostar.zapfast.core.model.UploadId
import com.xenostar.zapfast.core.model.UploadKind
import com.xenostar.zapfast.core.model.UploadNotice
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext

/** Uploads as a test puts them, and what a screen asked for. */
class FakeUploadRepository : UploadRepository {
    override val uploads = MutableStateFlow<List<PendingUpload>>(emptyList())
    override val notices = MutableSharedFlow<UploadNotice>(extraBufferCapacity = 16)
    val batches = mutableListOf<SendBatch>()
    val cancelled = mutableListOf<UploadId>()
    val retried = mutableListOf<UploadId>()
    val deleted = mutableListOf<UploadId>()
    private var made = 0

    override fun send(batch: SendBatch): List<UploadId> {
        batches += batch
        return batch.items.map { UploadId("upload-${++made}") }
    }

    override fun cancel(id: UploadId) {
        cancelled += id
    }

    override fun retry(id: UploadId) {
        retried += id
    }

    override fun delete(id: UploadId) {
        deleted += id
    }
}

/** The HD switch in memory. */
class FakeSendQualityStore(initial: Boolean = false) : SendQualityStore {
    override val hd = MutableStateFlow(initial)

    override suspend fun setHd(on: Boolean) {
        hd.value = on
    }
}

/** The sizes the two fakes below report. */
private val Prepared = PixelSize(width = 4, height = 3)
private val Shown = PixelSize(width = 3, height = 2)

/** Writes a small file for each item, or fails as told. */
class FakeMediaPreparer : MediaPreparer {
    data class Call(val source: String, val hd: Boolean)

    val calls = mutableListOf<Call>()

    /** What an item becomes, by its source; ready unless told otherwise. */
    val failures = mutableMapOf<String, PrepareResult.Failed>()

    /** Throws for these sources, as a broken decoder would. */
    val broken = mutableSetOf<String>()

    /** While set, preparing waits for it. */
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun prepare(input: File, item: SendItem, hd: Boolean, outputDir: File): PrepareResult {
        calls += Call(item.source, hd)
        gate?.await()
        check(item.source !in broken) { "broken" }
        failures[item.source]?.let { return it }
        val file = File(outputDir, "ready.jpg").apply { writeText(input.readText()) }
        return PrepareResult.Ready(file, item.mime, false, Prepared.width, Prepared.height, null, file.length())
    }
}

/** Writes an empty preview, unless there is none to show. */
class FakePreviewMaker : PreviewMaker {
    val sources = mutableListOf<String>()
    var works = true

    override suspend fun make(source: String, kind: UploadKind, edit: PhotoEdit?, output: File, side: Int): PixelSize? {
        sources += source
        if (!works) return null
        output.writeText("preview")
        return Shown
    }
}

/** Sources that are their own content. */
class FakeUploadSources : UploadSources {
    /** Those whose app lends them only for now. */
    val lent = mutableSetOf<String>()
    private val holds = mutableListOf<String>()
    val held: Set<String> get() = holds.toSet()
    val copies = mutableListOf<String>()
    val failures = mutableMapOf<String, UploadFailure>()

    override fun hold(source: String): Boolean = (source !in lent).also { if (it) holds += source }

    override fun release(source: String) {
        check(holds.remove(source)) { "released more often than held" }
    }

    var releasedAll = 0

    /** Reads that no cancel ends, by source. */
    val stubborn = mutableMapOf<String, CompletableDeferred<Unit>>()

    override fun releaseAll() {
        releasedAll++
    }

    override suspend fun copy(source: String, to: File): UploadFailure? {
        copies += source
        stubborn[source]?.let { withContext(NonCancellable) { it.await() } }
        failures[source]?.let { return it }
        to.writeText(source)
        return null
    }
}

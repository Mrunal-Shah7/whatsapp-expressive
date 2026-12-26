package com.xenostar.zapfast.feature.conversation

import com.xenostar.zapfast.core.data.upload.UploadRepository
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.PendingUpload
import com.xenostar.zapfast.core.model.UploadFailure
import com.xenostar.zapfast.core.model.UploadId
import com.xenostar.zapfast.core.model.UploadKind
import com.xenostar.zapfast.core.model.UploadNotice
import com.xenostar.zapfast.core.model.UploadState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

/** One chat's photos, videos and documents on their way (spec 028, "Uploads in the conversation"). */
internal class UploadsController(private val chat: ChatId, private val repository: UploadRepository) {
    val all: Flow<List<PendingUpload>> = repository.uploads.map(::mine).distinctUntilChanged()

    /** The string for each file that stopped an item of this chat before it could go out. */
    val notices: Flow<Int> = repository.notices.filter { it.chat == chat }.map { it.words() }

    /** Each time one fails that was on its way; one a notice tells of is felt with that. */
    val losses: Flow<Unit> = flow {
        var before: Set<UploadId>? = null
        all.collect { uploads ->
            val lost = uploads.filter { (it.state as? UploadState.Failed)?.failure in OnTheWay }.map { it.id }.toSet()
            if (before?.containsAll(lost) == false) emit(Unit)
            before = lost
        }
    }

    /** What stands for the failed ones in a selection. */
    val failedKeys: Set<String>
        get() = mine(repository.uploads.value).filter { it.state is UploadState.Failed }
            .mapTo(HashSet()) { UPLOAD_KEY + it.id.value }

    /** Once [id], which is sent, is with the messages or gone. */
    fun away(id: UploadId): Flow<Unit> = repository.uploads
        .map { all -> all.firstOrNull { it.id == id } }
        .dropWhile { it == null }
        .filter { it == null || it.state is UploadState.Sending }
        .map { }

    fun cancel(id: UploadId) = repository.cancel(id)

    fun retry(id: UploadId) = repository.retry(id)

    fun delete(keys: Set<String>) = (keys intersect failedKeys)
        .forEach { repository.delete(UploadId(it.removePrefix(UPLOAD_KEY))) }

    private fun mine(uploads: List<PendingUpload>) = uploads.filter { it.chat == chat }

    private fun UploadNotice.words(): Int = when (failure) {
        UploadFailure.StorageFull -> R.string.media_storage_full

        UploadFailure.TooLarge ->
            if (kind == UploadKind.Video) R.string.upload_too_large else R.string.attach_over_size

        else -> R.string.upload_unreadable
    }

    private companion object {
        val OnTheWay = setOf(UploadFailure.Network, UploadFailure.NotWritable, UploadFailure.Other)
    }
}

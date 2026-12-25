package com.xenostar.zapfast.core.data.upload

import com.xenostar.zapfast.core.model.PendingUpload
import com.xenostar.zapfast.core.model.SendBatch
import com.xenostar.zapfast.core.model.UploadFailure
import com.xenostar.zapfast.core.model.UploadId
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Photos, videos and documents on their way (spec 028, "While it uploads"), one at a time for the whole app. Nothing
 * is kept across a restart.
 */
interface UploadRepository {
    /** Every chat's items that are not sent yet, in the order they were sent. */
    val uploads: StateFlow<List<PendingUpload>>

    /** What stopped an item before it could go out: its file, or the phone's storage. */
    val notices: SharedFlow<UploadFailure>

    /** Queues a batch and gives its items' ids, in their order. */
    fun send(batch: SendBatch): List<UploadId>

    /** Too late for an item WhatsApp already has: it is sent. */
    fun cancel(id: UploadId)

    /** A failed item goes again, as a new one at the end. */
    fun retry(id: UploadId)

    /** A failed item is given up. */
    fun delete(id: UploadId)
}

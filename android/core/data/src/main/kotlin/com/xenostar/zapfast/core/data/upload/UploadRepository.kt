package com.xenostar.zapfast.core.data.upload

import com.xenostar.zapfast.core.data.voice.StopResult
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.PendingUpload
import com.xenostar.zapfast.core.model.SendBatch
import com.xenostar.zapfast.core.model.UploadId
import com.xenostar.zapfast.core.model.UploadNotice
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Photos, videos and documents on their way (spec 028, "While it uploads"), one at a time for the whole app. Nothing
 * is kept across a restart.
 */
interface UploadRepository {
    /** Every chat's items that are not sent yet, in the order they were sent. */
    val uploads: StateFlow<List<PendingUpload>>

    /** Items whose file could not be made ready; the core's own failures are only in [uploads]. Not replayed. */
    val notices: SharedFlow<UploadNotice>

    /** Queues a batch and gives its items' ids, in their order. */
    fun send(batch: SendBatch): List<UploadId>

    /** Queues a recording, after what is queued already (change 029). */
    fun sendVoice(chat: ChatId, note: StopResult.Kept, quoteId: String?): UploadId

    /** A recording nobody sent: "Not sent", with Retry and Delete, and never sent by itself. */
    fun keepVoice(chat: ChatId, note: StopResult.Kept, quoteId: String?)

    /** Too late for an item WhatsApp already has: it is sent. */
    fun cancel(id: UploadId)

    /** A failed item goes again, as a new one at the end. */
    fun retry(id: UploadId)

    /** A failed item is given up. */
    fun delete(id: UploadId)
}

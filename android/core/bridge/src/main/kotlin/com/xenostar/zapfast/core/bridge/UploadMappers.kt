package com.xenostar.zapfast.core.bridge

import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.CoreUploadFailure
import com.xenostar.zapfast.core.model.UploadEvent
import com.xenostar.zapfast.core.model.UploadId
import uniffi.zapfast_ffi.FfiEvent
import uniffi.zapfast_ffi.FfiUploadFailure

/** An upload's progress or end as the app's own type (change 028); null for any other event. */
internal fun FfiEvent.toUploadEvent(): UploadEvent? = when (this) {
    is FfiEvent.UploadProgress -> UploadEvent.Progress(UploadId(caller), percent.toInt())
    is FfiEvent.UploadStored -> UploadEvent.Stored(UploadId(caller), ChatId(chat), id)
    is FfiEvent.UploadSent -> UploadEvent.Sent(UploadId(caller), id)
    is FfiEvent.UploadCancelled -> UploadEvent.Cancelled(UploadId(caller))
    is FfiEvent.UploadFailed -> UploadEvent.Failed(UploadId(caller), failure.toModel())
    else -> null
}

private fun FfiUploadFailure.toModel(): CoreUploadFailure = when (this) {
    FfiUploadFailure.OFFLINE -> CoreUploadFailure.Offline
    FfiUploadFailure.BLOCKED -> CoreUploadFailure.Blocked
    FfiUploadFailure.QUOTE_UNAVAILABLE -> CoreUploadFailure.QuoteUnavailable
    FfiUploadFailure.READ_ONLY -> CoreUploadFailure.ReadOnly
    FfiUploadFailure.VIEW_ONCE_NOT_ALLOWED -> CoreUploadFailure.ViewOnceNotAllowed
    FfiUploadFailure.UNREADABLE -> CoreUploadFailure.Unreadable
    FfiUploadFailure.NETWORK -> CoreUploadFailure.Network
    FfiUploadFailure.OTHER -> CoreUploadFailure.Other
}

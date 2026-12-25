package com.xenostar.zapfast.feature.conversation.attach

import com.xenostar.zapfast.core.data.upload.CameraFiles
import com.xenostar.zapfast.core.data.upload.HdSwitch
import com.xenostar.zapfast.core.data.upload.MediaSent
import com.xenostar.zapfast.core.data.upload.SendDrafts
import com.xenostar.zapfast.core.model.PickResult
import com.xenostar.zapfast.core.model.UploadFailure
import com.xenostar.zapfast.feature.conversation.R
import javax.inject.Inject

/** What a chat needs to attach files (change 028). */
class Attaching
@Inject
constructor(
    val drafts: SendDrafts,
    val hd: HdSwitch,
    val camera: CameraFiles,
    val sent: MediaSent
)

/** The sentences for what a pick left out, in order; none when nothing was. */
internal fun PickResult.words(): List<Int> = listOfNotNull(
    R.string.attach_over_size.takeIf { leftOutTooLarge },
    R.string.attach_over_count.takeIf { leftOutOverCount },
    when (failure) {
        null -> null
        UploadFailure.StorageFull -> R.string.media_storage_full
        else -> R.string.upload_unreadable
    }
)

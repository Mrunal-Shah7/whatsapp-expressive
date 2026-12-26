package com.xenostar.zapfast.feature.conversation

import com.xenostar.zapfast.core.data.media.FileSharer
import com.xenostar.zapfast.core.data.media.Handover
import com.xenostar.zapfast.core.data.media.MediaSaver
import com.xenostar.zapfast.core.data.media.SaveResult
import com.xenostar.zapfast.core.data.media.isAppPackage
import com.xenostar.zapfast.core.model.Attachment
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.isSound
import javax.inject.Inject

/** Save to phone and Share for one selected message (spec 028, "Save and share"), as the viewer has them. */
class FileKeeper
@Inject
constructor(private val saver: MediaSaver, private val sharer: FileSharer) {
    /** Does [action] with the file; what to say of it, if anything. */
    suspend fun act(action: SelectionAction, message: ChatMessage): SelectionEffect.Notice? {
        val media = message.content as? MessageContent.Media
        val path = media?.attachment?.path
        return when {
            path == null -> null
            action == SelectionAction.Share -> share(path, media.attachment)
            else -> save(path, media, message.timeMs)
        }
    }

    private suspend fun save(path: String, media: MessageContent.Media, timeMs: Long): SelectionEffect.Notice {
        val file = media.attachment
        return when (val result = saver.save(path, media.kind, file.fileName, file.mime, timeMs)) {
            is SaveResult.Saved -> SelectionEffect.Saved(result.folder)
            SaveResult.StorageFull -> SelectionEffect.Failed(R.string.media_storage_full)
            SaveResult.Refused, SaveResult.Failed -> SelectionEffect.Failed(R.string.media_save_failed)
        }
    }

    /** The phone's sheet says enough when it opens. */
    private fun share(path: String, file: Attachment): SelectionEffect.Notice? =
        if (sharer.share(path, file.mime, file.fileName) == Handover.Chooser) {
            null
        } else {
            SelectionEffect.Failed(R.string.media_share_failed)
        }
}

/** Downloaded, and neither a sound nor an app package. View-once media are no [MessageContent.Media] here. */
internal val ChatMessage.keepable: Boolean
    get() = (content as? MessageContent.Media)?.takeIf { !it.kind.isSound }?.attachment
        ?.let { it.path != null && !isAppPackage(it.fileName, it.mime) } == true

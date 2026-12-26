package com.xenostar.zapfast.feature.conversation

import android.text.format.Formatter
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.xenostar.zapfast.core.designsystem.component.BlurredPreview
import com.xenostar.zapfast.core.designsystem.component.BubbleMeta
import com.xenostar.zapfast.core.designsystem.component.DocumentRow
import com.xenostar.zapfast.core.designsystem.component.MediaBadge
import com.xenostar.zapfast.core.designsystem.component.MediaStateBadge
import com.xenostar.zapfast.core.designsystem.component.MessageBubble
import com.xenostar.zapfast.core.designsystem.component.MessageTicks
import com.xenostar.zapfast.core.designsystem.component.contentIcon
import com.xenostar.zapfast.core.designsystem.shape.BubblePosition
import com.xenostar.zapfast.core.model.ContentKind
import com.xenostar.zapfast.core.model.PendingUpload
import com.xenostar.zapfast.core.model.UploadKind
import com.xenostar.zapfast.core.model.UploadState
import com.xenostar.zapfast.core.model.markup.plainMarkup
import com.xenostar.zapfast.feature.conversation.voice.LocalVoice
import com.xenostar.zapfast.feature.conversation.voice.UploadSound
import java.io.File

private const val PERCENT = 100f

/** Round the ring and the words under it, without cutting into either. */
private val TapShape = RoundedCornerShape(16.dp)

/** What a tap on an upload's badge does. */
private enum class UploadTap { Cancel, Retry, None }

private fun tapOf(state: UploadState): UploadTap = when (state) {
    is UploadState.Failed -> UploadTap.Retry

    // Too late: WhatsApp is being given the message.
    is UploadState.Sending -> UploadTap.None

    else -> UploadTap.Cancel
}

/**
 * A photo, video or document that is not a message yet (spec 028, "Uploads in the conversation"): its picture or its
 * row, the caption, and how it stands. The badge alone takes the tap, so that a touch beside it cancels nothing.
 */
@Composable
internal fun UploadBubble(
    item: ConvItem.Upload,
    time: String,
    actions: BubbleActions,
    picking: Picking,
    modifier: Modifier = Modifier
) {
    val upload = item.upload
    val latest by rememberUpdatedState(actions)
    val tap = tapOf(upload.state)
    val act = {
        when (tap) {
            UploadTap.Cancel -> latest.onCancelUpload(upload.id)
            UploadTap.Retry -> latest.onRetryUpload(upload.id)
            UploadTap.None -> Unit
        }
    }
    val taps = if (tap == UploadTap.None) Modifier else Modifier.clip(TapShape).clickable(onClick = act)
    val document = upload.kind == UploadKind.Document
    val voice = upload.kind == UploadKind.Voice
    val picture = !document && !voice
    val ticks = if (item.failed) MessageTicks.Failed else MessageTicks.Pending
    val sounds by rememberUpdatedState(LocalVoice.current)
    MessageBubble(
        outgoing = true,
        position = BubblePosition.Single,
        modifier = modifier.uploadSemantics(
            item,
            spokenUpload(item, time),
            tap,
            picking,
            latest,
            act,
            if (voice) ({ sounds.onUpload(upload, 0f) }) else null
        ),
        onLongPress = { latest.onSelectUpload(item) },
        selectable = item.failed,
        selected = picking.picked,
        replyable = false,
        media = picture,
        mediaContent = if (picture) ({ UploadPicture(upload, taps) }) else null,
        metaOnMedia = picture && item.spans.isEmpty(),
        metaInContent = voice,
        meta = { if (!voice) BubbleMeta(time, ticks = ticks) }
    ) {
        Column {
            if (document) UploadDocument(upload, taps)
            if (voice) UploadSound(upload, act, enabled = !picking.selecting) { BubbleMeta(time, ticks = ticks) }
            if (item.spans.isNotEmpty()) MarkupBody(item.spans)
        }
    }
}

/** One item for TalkBack: what it is and how it stands, with its Cancel or Retry; while selecting, a tick instead. */
@Suppress("LongParameterList")
@Composable
private fun Modifier.uploadSemantics(
    item: ConvItem.Upload,
    spoken: String,
    tap: UploadTap,
    picking: Picking,
    actions: BubbleActions,
    act: () -> Unit,
    play: (() -> Unit)?
): Modifier {
    val latestToggle by rememberUpdatedState(picking.onToggle)
    val latestAct by rememberUpdatedState(act)
    val selectLabel = stringResource(R.string.conv_select)
    val latestPlay by rememberUpdatedState(play)
    val playLabel = stringResource(R.string.voice_play)
    val tapLabel = when (tap) {
        UploadTap.Cancel -> stringResource(R.string.media_action_cancel)
        UploadTap.Retry -> stringResource(R.string.media_action_retry)
        UploadTap.None -> null
    }
    return clearAndSetSemantics {
        contentDescription = spoken
        if (picking.selecting) {
            selected = picking.picked
            if (item.failed) {
                onClick {
                    latestToggle()
                    true
                }
            }
            return@clearAndSetSemantics
        }
        if (tapLabel != null) {
            onClick(tapLabel) {
                latestAct()
                true
            }
        }
        // Its click is Cancel or Retry.
        if (play != null) {
            customActions = listOf(
                CustomAccessibilityAction(playLabel) {
                    latestPlay?.invoke()
                    true
                }
            )
        }
        if (item.failed) {
            onLongClick(selectLabel) {
                actions.onSelectUpload(item)
                true
            }
        }
    }
}

@Composable
private fun UploadPicture(upload: PendingUpload, taps: Modifier) {
    BoxWithConstraints {
        val media = upload.media
        Box(Modifier.size(mediaSize(media.width, media.height, maxWidth))) {
            BlurredPreview(null, null, Modifier.fillMaxSize())
            media.previewPath?.let {
                AsyncImage(
                    model = File(it),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            MediaStateBadge(badgeOf(upload.state), Modifier.align(Alignment.Center).then(taps))
        }
    }
}

/** The words that stand under a picture's ring take the place of the document's details. */
@Composable
private fun UploadDocument(upload: PendingUpload, taps: Modifier) {
    val name = upload.media.fileName ?: stringResource(R.string.doc_default)
    val badge = badgeOf(upload.state)
    val queued = badge as? MediaBadge.Queued
    DocumentRow(
        name = name,
        detail = queued?.label ?: details(upload),
        icon = docIcon(extensionOf(upload.media.fileName)),
        badge = queued?.copy(label = "") ?: badge,
        badgeModifier = taps
    )
}

@Composable
private fun details(upload: PendingUpload): String {
    val size = upload.media.sizeBytes.takeIf { it > 0 }?.let { Formatter.formatShortFileSize(LocalContext.current, it) }
    return docDetail(extensionOf(upload.media.fileName), pagesText = null, sizeText = size)
}

@Composable
private fun badgeOf(state: UploadState): MediaBadge = when (state) {
    UploadState.Waiting -> MediaBadge.Queued(stringResource(R.string.upload_waiting))

    UploadState.WaitingForConnection -> MediaBadge.Queued(stringResource(R.string.conv_waiting))

    UploadState.Preparing -> MediaBadge.Queued(stringResource(R.string.upload_preparing), turning = true)

    is UploadState.Uploading -> {
        val percent = state.percent ?: 0
        MediaBadge.Queued(stringResource(R.string.upload_percent, percent), fraction = percent / PERCENT)
    }

    is UploadState.Sending -> MediaBadge.Progress(1f, cancel = false)

    is UploadState.Failed -> MediaBadge.Retry(stringResource(R.string.media_retry))
}

/** "Photo, Look at this, sending, 40 percent, 12:41". */
@Composable
private fun spokenUpload(item: ConvItem.Upload, time: String): String {
    val upload = item.upload
    val what = when (upload.kind) {
        UploadKind.Photo -> stringResource(R.string.media_photo)
        UploadKind.Video -> stringResource(R.string.media_video)
        UploadKind.Document -> stringResource(R.string.doc_default)
        UploadKind.Voice -> stringResource(R.string.media_voice)
    }
    val state = when (val now = upload.state) {
        UploadState.Waiting -> stringResource(R.string.upload_waiting)
        UploadState.WaitingForConnection -> stringResource(R.string.conv_waiting)
        UploadState.Preparing -> stringResource(R.string.upload_preparing)
        is UploadState.Uploading -> stringResource(R.string.media_percent, now.percent ?: 0)
        is UploadState.Sending -> stringResource(R.string.conv_state_pending)
        is UploadState.Failed -> stringResource(R.string.conv_state_failed)
    }
    val name = upload.media.fileName.takeIf { upload.kind == UploadKind.Document }
    return listOfNotNull(what, name, upload.caption?.let { plainMarkup(it) }, state, time).joinToString(", ")
}

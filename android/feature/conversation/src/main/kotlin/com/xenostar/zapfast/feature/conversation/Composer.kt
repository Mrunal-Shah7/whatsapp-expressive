// The composer and the callbacks it takes belong together; the file is named for the composer.
@file:Suppress("MatchingDeclarationName")

package com.xenostar.zapfast.feature.conversation

import android.graphics.BitmapFactory
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.component.AttachPage
import com.xenostar.zapfast.core.designsystem.component.ComposerCard
import com.xenostar.zapfast.core.designsystem.component.ComposerPill
import com.xenostar.zapfast.core.designsystem.component.LinkPreviewCard
import com.xenostar.zapfast.core.designsystem.component.MorphingActionButton
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.model.LinkCard
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.Writable
import com.xenostar.zapfast.feature.conversation.ComposerUi.Mode
import com.xenostar.zapfast.feature.conversation.ComposerUi.PreviewUi
import com.xenostar.zapfast.feature.conversation.voice.HoldEvent
import com.xenostar.zapfast.feature.conversation.voice.LockAbove
import com.xenostar.zapfast.feature.conversation.voice.RecordingArea
import com.xenostar.zapfast.feature.conversation.voice.RecordingCallbacks
import com.xenostar.zapfast.feature.conversation.voice.RecordingUi
import com.xenostar.zapfast.feature.conversation.voice.holdCover
import com.xenostar.zapfast.feature.conversation.voice.holdToRecord
import com.xenostar.zapfast.feature.conversation.voice.micScale
import com.xenostar.zapfast.feature.conversation.voice.rememberHoldPosition
import java.net.URI

/** The composer's actions, from the screen to the view model. */
class ComposerCallbacks
@Suppress("LongParameterList")
constructor(
    val onValueChange: (TextFieldValue) -> Unit = {},
    /** What became of the tap: true sent or saved, false refused at once, null nothing to do (change 025). */
    val onSend: () -> Boolean? = { true },
    val onSave: () -> Boolean? = { true },
    val onCancel: () -> Unit = {},
    val onClosePreview: () -> Unit = {},
    /** The field took the focus it was to have (change 022). */
    val onFocusTaken: () -> Unit = {},
    /** Opens the attach sheet, turns its page, or closes it with null (change 028). */
    val onAttach: (AttachPage?) -> Unit = {},
    /** A picture pasted, or inserted by the keyboard (change 028). */
    val onPicture: OnPicture = { _, done -> done() }
)

/**
 * The conversation's composer (change 018): the pill without emoji (item 19), the reply or edit card, the link preview
 * and the mic↔send button; or, where the owner cannot write, one line saying why.
 */
@Composable
fun ConversationComposer(
    state: ComposerUi,
    callbacks: ComposerCallbacks,
    modifier: Modifier = Modifier,
    fieldModifier: Modifier = Modifier,
    recording: RecordingUi = RecordingUi.None,
    recordingCallbacks: RecordingCallbacks = RecordingCallbacks()
) {
    if (state.writable != Writable.Yes) {
        NotWritableLine(state.writable, modifier)
        return
    }
    if (recording is RecordingUi.Panel) {
        RecordingArea(recording, recordingCallbacks.onPanel, modeCard(state.mode, callbacks.onCancel), modifier)
        return
    }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val latestTaken by rememberUpdatedState(callbacks.onFocusTaken)
    // Here, where the field is: a wish made while it was away, during a selection, waits for it.
    LaunchedEffect(state.wantsFocus) {
        if (!state.wantsFocus) return@LaunchedEffect
        runCatching { focus.requestFocus() }
        keyboard?.show()
        latestTaken()
    }
    val editing = state.mode is Mode.Edit
    // What is edited is a text: it takes no picture.
    val field = if (editing) fieldModifier else fieldModifier.pastingPictures(callbacks.onPicture)
    // One pill for both: a second one would lose the keyboard, and the card's way in and out.
    KeyboardPictures(callbacks.onPicture, enabled = !editing) {
        Pill(state, callbacks, editing, modifier, field.focusRequester(focus), recording, recordingCallbacks.onHold)
    }
}

@Suppress("LongParameterList")
@Composable
private fun Pill(
    state: ComposerUi,
    callbacks: ComposerCallbacks,
    editing: Boolean,
    modifier: Modifier,
    fieldModifier: Modifier,
    recording: RecordingUi,
    onHold: ((HoldEvent) -> Unit)?
) {
    val position = rememberHoldPosition()
    ComposerPill(
        value = state.value,
        onValueChange = callbacks.onValueChange,
        onEmoji = null,
        onAttach = { callbacks.onAttach(AttachPage.Share) }.takeIf { !editing },
        onCamera = { callbacks.onAttach(AttachPage.Camera) }.takeIf { !editing },
        modifier = modifier.testTag(COMPOSER_TAG),
        replyCard = modeCard(state.mode, callbacks.onCancel),
        previewCard = state.preview?.let { preview -> { PreviewCard(preview, callbacks.onClosePreview) } },
        attachSelected = state.attach != null,
        fieldModifier = fieldModifier,
        // While editing the button stays Save, blank or not, so nothing turns and nothing ticks.
        ticks = !editing,
        cover = holdCover(recording, position)
    ) {
        Box(contentAlignment = Alignment.TopCenter) {
            MorphingActionButton(
                hasText = state.hasText,
                onSend = if (editing) callbacks.onSave else callbacks.onSend,
                // The rule for sending is the send button's, not the mic's.
                enabled = !state.hasText || state.canSend,
                editing = editing,
                micAvailable = onHold != null,
                micModifier = Modifier.holdToRecord {
                    position.on(it)
                    onHold?.invoke(it)
                },
                micScale = micScale(recording)
            )
            if (recording is RecordingUi.Held) LockAbove(position)
        }
    }
}

private fun modeCard(mode: Mode, onCancel: () -> Unit): (@Composable () -> Unit)? = when (mode) {
    Mode.Normal -> null

    is Mode.Reply -> {
        { ReplyCard(mode.name, mode.summary, mode.media, mode.seconds, onCancel) }
    }

    is Mode.Edit -> {
        {
            ComposerCard(
                icon = ZapIcons.Edit,
                title = stringResource(R.string.conv_editing),
                body = mode.original.lineSequence().firstOrNull().orEmpty(),
                closeLabel = stringResource(R.string.conv_cancel_edit),
                onClose = onCancel
            )
        }
    }
}

/** Who and what is replied to; [name] null for the owner's own message, [seconds] the length of a sound. */
@Composable
internal fun ReplyCard(name: String?, summary: String, media: MediaKind?, seconds: Int?, onCancel: (() -> Unit)?) =
    ComposerCard(
        icon = ZapIcons.Reply,
        title =
            name?.let { stringResource(R.string.conv_replying_to, it) }
                ?: stringResource(R.string.conv_replying_to_yourself),
        body = summary.ifEmpty { media?.let { mediaName(it, seconds) }.orEmpty() },
        closeLabel = stringResource(R.string.conv_cancel_reply),
        onClose = onCancel
    )

@Composable
private fun PreviewCard(preview: PreviewUi, onClose: () -> Unit) {
    when (preview) {
        is PreviewUi.Loading -> LinkPreviewCard(true, null, null, domainOf(preview.url), null, onClose)

        is PreviewUi.Shown ->
            LinkPreviewCard(
                loading = false,
                title = preview.card.title,
                description = preview.card.description,
                domain = domainOf(preview.card.url),
                picture = rememberCardPicture(preview.card),
                onClose = onClose
            )
    }
}

/** The card's JPEG as a painter, or null when there is none or it does not decode. */
@Composable
internal fun rememberCardPicture(card: LinkCard): Painter? = remember(card) {
    card.thumbnail
        ?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
        ?.let { BitmapPainter(it.asImageBitmap()) }
}

/** A link's host without "www.", for the card's domain line. */
internal fun domainOf(url: String): String = runCatching { URI(url).host }.getOrNull()?.removePrefix("www.") ?: url

/** Where the owner cannot write: why, in place of the composer (spec 018, "Who can write"). */
@Composable
private fun NotWritableLine(writable: Writable, modifier: Modifier) {
    val words = when (writable) {
        Writable.AdminsOnly -> R.string.conv_admins_only
        Writable.Left -> R.string.conv_left
        Writable.Broadcast -> R.string.conv_broadcast
        Writable.Blocked -> R.string.conv_blocked_line
        Writable.Yes -> return
    }
    Box(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
            .padding(start = 8.dp, end = 8.dp, bottom = 14.dp)
            .heightIn(min = 56.dp)
            .testTag(NOT_WRITABLE_TAG),
        contentAlignment = Alignment.Center
    ) {
        Text(
            stringResource(words),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

internal const val NOT_WRITABLE_TAG = "conversation-not-writable"

package com.xenostar.zapfast.feature.conversation.send

import android.text.format.Formatter
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.PlayerSurface
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import coil3.compose.AsyncImage
import com.xenostar.zapfast.core.designsystem.component.ComposerPill
import com.xenostar.zapfast.core.designsystem.component.DocumentRow
import com.xenostar.zapfast.core.designsystem.component.MediaBadge
import com.xenostar.zapfast.core.designsystem.component.MediaScrim
import com.xenostar.zapfast.core.designsystem.component.MorphingActionButton
import com.xenostar.zapfast.core.designsystem.component.ShapeAvatar
import com.xenostar.zapfast.core.designsystem.expressive.ZapIconButton
import com.xenostar.zapfast.core.designsystem.expressive.ZapWavyCircularProgress
import com.xenostar.zapfast.core.designsystem.generated.ZapIcon
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.haptics.ZapHaptic
import com.xenostar.zapfast.core.designsystem.haptics.rememberZapHaptics
import com.xenostar.zapfast.core.model.UploadKind
import com.xenostar.zapfast.feature.conversation.R
import com.xenostar.zapfast.feature.conversation.ReplyCard
import com.xenostar.zapfast.feature.conversation.docDetail
import com.xenostar.zapfast.feature.conversation.docIcon
import com.xenostar.zapfast.feature.conversation.extensionOf
import kotlinx.coroutines.flow.first

private val PageShape = RoundedCornerShape(28.dp)

/**
 * The pager and the current item follow each other by id, so that one taken out or added before it does not turn the
 * page (the viewer's rule, change 019).
 */
@Composable
internal fun FollowCurrent(pager: PagerState, state: SendUiState, onShow: (String) -> Unit) {
    val items by rememberUpdatedState(state.items)
    val current by rememberUpdatedState(state.current)
    val latestShow by rememberUpdatedState(onShow)
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.collect { page ->
            items.getOrNull(page)?.let { if (it.id != current) latestShow(it.id) }
        }
    }
    LaunchedEffect(state.items.map { it.id }, state.current) {
        // A page that is let go settles first: it may come back to where it was, and nothing would tell of that.
        snapshotFlow { pager.isScrollInProgress }.first { !it }
        val index = items.indexOfFirst { it.id == current }
        if (index >= 0 && index != pager.currentPage) pager.scrollToPage(index)
    }
}

@Composable
internal fun SendTopBar(state: SendUiState, callbacks: SendCallbacks) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ZapIconButton(ZapIcons.Close, stringResource(R.string.send_close), callbacks.onClose, tint = colors.onSurface)
        Box(Modifier.weight(1f).padding(horizontal = 4.dp)) {
            Surface(shape = CircleShape, color = colors.surfaceContainerHigh) {
                Row(
                    Modifier.heightIn(min = 36.dp).padding(start = 8.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ShapeAvatar(state.avatarId, state.title, 24.dp, Modifier.clearAndSetSemantics {})
                    Text(
                        state.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (state.showsHd) Toggle(ZapIcons.Hd, stringResource(R.string.send_hd), state.hd, callbacks.onHd)
        if (state.showsCrop) {
            ZapIconButton(
                ZapIcons.CropRotate,
                stringResource(R.string.send_crop),
                callbacks.onCrop,
                tint = colors.onSurface
            )
        }
    }
}

/** A round button that is on or off: tonal while on, and said. */
@Composable
private fun Toggle(icon: ZapIcon, label: String, on: Boolean, onToggle: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val haptics = rememberZapHaptics()
    val said = stringResource(if (on) R.string.send_on else R.string.send_off)
    ZapIconButton(
        icon,
        label,
        {
            haptics(if (on) ZapHaptic.ToggleOff else ZapHaptic.ToggleOn)
            onToggle()
        },
        Modifier.padding(vertical = 4.dp).semantics { stateDescription = said },
        tint = if (on) colors.onSecondaryContainer else colors.onSurface,
        container = if (on) colors.secondaryContainer else Color.Transparent
    )
}

@Composable
internal fun SendPager(state: SendUiState, pager: PagerState, player: PreviewPlayer) {
    Box(Modifier.fillMaxSize()) {
        HorizontalPager(
            pager,
            Modifier.fillMaxSize(),
            key = { state.items.getOrNull(it)?.id ?: it },
            contentPadding = PaddingValues(horizontal = 16.dp),
            pageSpacing = 8.dp
        ) { index ->
            val page = state.items.getOrNull(index) ?: return@HorizontalPager
            Page(page, index, state.items.size, player)
        }
        if (state.items.size > 1) {
            Surface(
                Modifier.align(Alignment.TopEnd).padding(top = 12.dp, end = 28.dp).clearAndSetSemantics {},
                shape = CircleShape,
                color = MediaScrim,
                contentColor = Color.White
            ) {
                Text(
                    stringResource(R.string.send_page, pager.currentPage + 1, state.items.size),
                    Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun Page(page: SendPage, index: Int, count: Int, player: PreviewPlayer) {
    val words = stringResource(
        when (page.kind) {
            UploadKind.Photo -> R.string.send_photo_of

            UploadKind.Video -> R.string.send_video_of

            // No recording comes here: it is sent as it is (change 029).
            UploadKind.Document, UploadKind.Voice -> R.string.send_document_of
        },
        index + 1,
        count
    )
    Box(
        Modifier
            .fillMaxSize()
            .clip(PageShape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .semantics { contentDescription = words },
        contentAlignment = Alignment.Center
    ) {
        when (page.kind) {
            // Whole, not cut to the frame: this is what will be sent.
            UploadKind.Photo -> {
                AsyncImage(page.edited ?: page.source, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                if (page.editing) ZapWavyCircularProgress(null)
            }

            UploadKind.Video -> VideoPage(page, player)

            UploadKind.Document, UploadKind.Voice -> DocumentPage(page)
        }
        if (page.tooLarge) {
            Surface(
                Modifier.align(Alignment.BottomCenter).padding(16.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.errorContainer
            ) {
                Text(
                    stringResource(R.string.attach_over_size),
                    Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun VideoPage(page: SendPage, player: PreviewPlayer) {
    val here = player.item == page.id
    if (here) {
        // The surface stretches what it is given: it takes the video's own shape.
        val size = player.shape
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            // Drawn with the page: a surface of its own stays hidden behind the page's rounded, scrolling layers.
            PlayerSurface(
                player.shown,
                if (size == null) Modifier.fillMaxSize() else Modifier.aspectRatio(size),
                surfaceType = SURFACE_TYPE_TEXTURE_VIEW
            )
        }
    } else {
        AsyncImage(page.picture, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
    }
    if (page.id in player.broken) return
    val playing = here && player.playing
    ZapIconButton(
        if (playing) ZapIcons.Pause else ZapIcons.PlayArrow,
        stringResource(if (playing) R.string.send_pause else R.string.send_play),
        { player.toggle(page.id, page.source) },
        tint = Color.White,
        container = MediaScrim,
        filledIcon = true
    )
}

@Composable
private fun DocumentPage(page: SendPage) {
    val extension = extensionOf(page.name)
    val size = page.sizeBytes.takeIf { it > 0 }?.let { Formatter.formatShortFileSize(LocalContext.current, it) }
    Box(Modifier.padding(24.dp)) {
        DocumentRow(
            page.name ?: stringResource(R.string.doc_default),
            docDetail(extension, pagesText = null, sizeText = size),
            docIcon(extension),
            MediaBadge.None
        )
    }
}

@Composable
internal fun SendBottom(state: SendUiState, callbacks: SendCallbacks) {
    val reply = state.reply
    ComposerPill(
        value = state.caption,
        onValueChange = { callbacks.onCaption(state.current, it) },
        onEmoji = null,
        onAttach = null,
        onCamera = null,
        replyCard = reply?.let { { ReplyCard(it.name, it.summary, it.media, it.seconds, onCancel = null) } },
        hint = stringResource(R.string.send_caption),
        trailing = if (state.showsViewOnce) {
            {
                Toggle(
                    ZapIcons.Counter1,
                    stringResource(R.string.send_view_once),
                    state.viewOnce,
                    callbacks.onViewOnce
                )
            }
        } else {
            null
        },
        // The button beside it is always Send.
        ticks = false
    ) { MorphingActionButton(hasText = true, onSend = callbacks.onSend, enabled = state.canSend) }
}

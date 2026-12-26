package com.xenostar.zapfast.feature.conversation.send

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.xenostar.zapfast.core.designsystem.component.MediaScrim
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.model.UploadKind
import com.xenostar.zapfast.feature.conversation.R
import com.xenostar.zapfast.feature.conversation.docIcon
import com.xenostar.zapfast.feature.conversation.extensionOf

private val ThumbShape = RoundedCornerShape(16.dp)
private val RingShape = RoundedCornerShape(19.dp)
private val ThumbSize = 56.dp
private val RingWidth = 3.dp
private const val DOUBLE_TAP_MS = 400L

@Composable
internal fun SendStrip(state: SendUiState, callbacks: SendCallbacks) {
    val list = rememberLazyListState()
    LaunchedEffect(state.current) {
        val index = state.items.indexOfFirst { it.id == state.current }
        if (index >= 0) list.animateScrollToItem((index - 1).coerceAtLeast(0))
    }
    // A second tap in a row is meant for the one that was tapped, not for the bin that has come under the finger.
    val taps = remember { LongArray(1) { -DOUBLE_TAP_MS } }
    val patient = SendCallbacks(
        onShow = {
            taps[0] = SystemClock.uptimeMillis()
            callbacks.onShow(it)
        },
        onRemove = {
            val now = SystemClock.uptimeMillis()
            if (now - taps[0] >= DOUBLE_TAP_MS) {
                taps[0] = now
                callbacks.onRemove(it)
            }
        }
    )
    LazyRow(
        Modifier.fillMaxWidth(),
        list,
        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        itemsIndexed(state.items, key = { _, item -> item.id }) { index, item ->
            Thumb(item, index, state, patient, Modifier.animateItem())
        }
        if (state.room > 0) item(key = "add") { AddTile(callbacks.onAdd) }
    }
}

/** A tap shows it; the one shown has the ring, and its tap takes it out, as its icon says. */
@Composable
private fun Thumb(item: SendPage, index: Int, state: SendUiState, callbacks: SendCallbacks, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val shown = item.id == state.current
    val words = stringResource(thumbWords(item.kind, shown), index + 1, state.items.size)
    val ring = if (shown) Modifier.border(RingWidth, colors.primary, RingShape) else Modifier
    Box(
        modifier
            .then(ring)
            .padding(RingWidth)
            .size(ThumbSize)
            .clip(ThumbShape)
            .background(if (item.tooLarge) colors.errorContainer else colors.secondaryContainer)
            .clickable(role = Role.Button) { if (shown) callbacks.onRemove(item.id) else callbacks.onShow(item.id) }
            .semantics { contentDescription = words },
        contentAlignment = Alignment.Center
    ) {
        // Not under the bin: two icons on each other read as neither.
        if (!shown) Icon(kindIcon(item), null, tint = colors.onSecondaryContainer)
        item.picture?.let { AsyncImage(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        // A video's picture alone would pass for a photo.
        val mark = if (shown) ZapIcons.Delete else ZapIcons.Videocam.takeIf { item.isPicturedVideo }
        if (mark != null) {
            Box(Modifier.size(28.dp).background(MediaScrim, CircleShape), contentAlignment = Alignment.Center) {
                Icon(mark.painter(), null, Modifier.size(18.dp), tint = Color.White)
            }
        }
    }
}

private val SendPage.isPicturedVideo: Boolean get() = kind == UploadKind.Video && picture != null

@Composable
private fun kindIcon(item: SendPage) = when (item.kind) {
    UploadKind.Photo -> ZapIcons.Image
    UploadKind.Video -> ZapIcons.Videocam
    UploadKind.Document, UploadKind.Voice -> docIcon(extensionOf(item.name))
}.painter()

private fun thumbWords(kind: UploadKind, shown: Boolean): Int = when (kind) {
    UploadKind.Photo -> if (shown) R.string.send_remove_photo else R.string.send_photo_of
    UploadKind.Video -> if (shown) R.string.send_remove_video else R.string.send_video_of
    UploadKind.Document, UploadKind.Voice -> if (shown) R.string.send_remove_document else R.string.send_document_of
}

@Composable
private fun AddTile(onAdd: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .padding(RingWidth)
            .size(ThumbSize)
            .clip(ThumbShape)
            .border(1.dp, colors.outline, ThumbShape)
            .clickable(role = Role.Button, onClick = onAdd),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            ZapIcons.AddPhotoAlternate.painter(),
            stringResource(R.string.send_add),
            tint = colors.onSurfaceVariant
        )
    }
}

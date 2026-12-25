package com.xenostar.zapfast.feature.mediaviewer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.xenostar.zapfast.core.designsystem.component.MenuItem
import com.xenostar.zapfast.core.designsystem.component.MessageMenu
import com.xenostar.zapfast.core.designsystem.component.ZapSheet
import com.xenostar.zapfast.core.designsystem.component.markupText
import com.xenostar.zapfast.core.designsystem.expressive.ToolbarItem
import com.xenostar.zapfast.core.designsystem.expressive.ZapIconButton
import com.xenostar.zapfast.core.designsystem.expressive.ZapSelectionToolbar
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.motion.zapSpatial
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.markup.parseMarkup
import java.io.File

internal const val CAPTION_LINES = 3
private const val EMPTY_ALPHA = 0.12f
private const val STRIP_LEAD = 2
private val StripSize = 44.dp
private val StripCurrent = 56.dp
private val StripGap = 6.dp

/** Under the picture: the caption (not a video's, which the player shows), an album's strip and the [toolbar]. */
@Composable
internal fun BottomBars(
    item: ViewerItem,
    items: List<ViewerItem>,
    current: Int,
    modifier: Modifier = Modifier,
    onCaption: () -> Unit = {},
    toolbar: @Composable () -> Unit = {},
    onPick: (Int) -> Unit
) {
    Column(
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = SCRIM_ALPHA))))
            .navigationBarsPadding()
    ) {
        item.caption?.takeIf { item.kind != MediaKind.Video }?.let { Caption(it, onCaption) }
        if (items.size > 1) Strip(items, current, onPick)
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { toolbar() }
    }
}

/** What the owner does with the shown item (change 022). */
// One callback for each button.
@Suppress("LongParameterList")
class ViewerActions(
    val onReply: (ViewerItem) -> Unit = {},
    val onStar: (ViewerItem) -> Unit = {},
    val onForward: (ViewerItem) -> Unit = {},
    val onShare: (ViewerItem) -> Unit = {},
    val onSave: (ViewerItem) -> Unit = {},
    val onDelete: (ViewerItem) -> Unit = {},
    val onDeleteForMe: () -> Unit = {},
    val onDeleteForEveryone: () -> Unit = {},
    val onKeep: () -> Unit = {}
)

/**
 * What a video can be used for: a menu in the top bar (DESIGN VideoPlayer), because its controls are at the bottom
 * (owner, 2026-12-24). Share and Save come once it is downloaded.
 */
@Composable
internal fun VideoMenu(item: ViewerItem, state: ViewerUiState, actions: ViewerActions) {
    var open by remember { mutableStateOf(false) }
    val reply = stringResource(R.string.viewer_reply)
    val star = stringResource(if (item.starred) R.string.viewer_unstar else R.string.viewer_star)
    val forward = stringResource(R.string.viewer_forward)
    val share = stringResource(R.string.viewer_share)
    val save = stringResource(R.string.viewer_save)
    val delete = stringResource(R.string.viewer_delete)
    Box {
        ZapIconButton(ZapIcons.MoreVert, stringResource(R.string.viewer_more), { open = true }, tint = Color.White)
        MessageMenu(
            open,
            { open = false },
            buildList {
                if (state.canReply) add(MenuItem(reply, ZapIcons.Reply) { actions.onReply(item) })
                add(MenuItem(forward, ZapIcons.Forward, dimmed = !state.online) { actions.onForward(item) })
                if (item.path != null) {
                    add(MenuItem(share, ZapIcons.Share) { actions.onShare(item) })
                    add(MenuItem(save, ZapIcons.Download) { actions.onSave(item) })
                }
                add(MenuItem(star, ZapIcons.Star, dimmed = !state.online) { actions.onStar(item) })
                add(MenuItem(delete, ZapIcons.Delete, dimmed = !state.online) { actions.onDelete(item) })
            }
        )
    }
}

/**
 * Reply, Forward, Share, Save and Delete for the shown photo or GIF (DESIGN Viewer); Share and Save once it is
 * downloaded. A video has [VideoMenu] instead.
 */
@Composable
internal fun ViewerToolbar(item: ViewerItem, state: ViewerUiState, actions: ViewerActions) {
    val reply = stringResource(R.string.viewer_reply)
    val delete = stringResource(R.string.viewer_delete)
    val forward = stringResource(R.string.viewer_forward)
    val share = stringResource(R.string.viewer_share)
    val save = stringResource(R.string.viewer_save)
    if (item.kind == MediaKind.Video) return
    val items = buildList {
        if (state.canReply && item.settled) {
            add(ToolbarItem(ZapIcons.Reply, reply, filled = true) { actions.onReply(item) })
        }
        if (item.settled) {
            add(ToolbarItem(ZapIcons.Forward, forward, dimmed = !state.online) { actions.onForward(item) })
        }
        if (item.path != null) {
            add(ToolbarItem(ZapIcons.Share, share) { actions.onShare(item) })
            add(ToolbarItem(ZapIcons.Download, save) { actions.onSave(item) })
        }
        if (item.settled) {
            add(ToolbarItem(ZapIcons.Delete, delete, dimmed = !state.online) { actions.onDelete(item) })
        }
    }
    if (items.isNotEmpty()) ZapSelectionToolbar(items, Modifier.padding(top = 4.dp, bottom = 24.dp))
}

@Composable
private fun Caption(text: String, onClick: () -> Unit) {
    Text(
        text,
        color = Color.White,
        style = MaterialTheme.typography.bodyLarge,
        maxLines = CAPTION_LINES,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp)
    )
}

/** The whole caption, formatted as in its bubble (spec 019, "The viewer"). */
@Composable
internal fun CaptionSheet(caption: String, onDismiss: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    val quoteBar = MaterialTheme.colorScheme.onSurfaceVariant
    val text = remember(caption, accent, quoteBar) { markupText(parseMarkup(caption), accent, quoteBar) }
    ZapSheet(onDismiss) {
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content),
            modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 24.dp)
        )
    }
}

/**
 * How far to scroll for item [target] to come first. Every item is [StripSize] wide but the shown one, which counts for
 * more when the way back crosses it.
 */
private fun LazyListState.distanceTo(target: Int, current: Int, density: Density): Float =
    stripDistance(target, current, firstVisibleItemIndex, firstVisibleItemScrollOffset, density)

internal fun stripDistance(target: Int, current: Int, first: Int, offset: Int, density: Density): Float =
    with(density) {
        val larger = if (current in target until first) (StripCurrent - StripSize).toPx() else 0f
        (target - first) * (StripSize + StripGap).toPx() - larger - offset
    }

/** Small pictures of the album, the shown one larger with a white ring (DESIGN §11 "Viewer"); a tap goes to one. */
@Composable
internal fun Strip(items: List<ViewerItem>, current: Int, onPick: (Int) -> Unit) {
    val list = rememberLazyListState()
    val reduce = ZapTheme.state.reduceMotion
    val spec = zapSpatial<Float>()
    val density = LocalDensity.current
    LaunchedEffect(current) {
        val target = (current - STRIP_LEAD).coerceAtLeast(0)
        if (reduce) list.scrollToItem(target) else list.animateScrollBy(list.distanceTo(target, current, density), spec)
    }
    val shape = MaterialTheme.shapes.medium
    LazyRow(
        state = list,
        horizontalArrangement = Arrangement.spacedBy(StripGap),
        verticalAlignment = Alignment.CenterVertically,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        modifier = Modifier.fillMaxWidth().height(StripCurrent + 24.dp)
    ) {
        itemsIndexed(items, key = { _, listed -> listed.id }) { index, item ->
            val selected = index == current
            val label = stringResource(
                if (item.kind == MediaKind.Video) R.string.viewer_video_of else R.string.viewer_photo_of,
                index + 1,
                items.size
            )
            Box(
                Modifier
                    .size(if (selected) StripCurrent else StripSize)
                    .clip(shape)
                    .then(if (selected) Modifier.border(2.dp, Color.White, shape) else Modifier)
                    .background(Color.White.copy(alpha = EMPTY_ALPHA))
                    .clickable { onPick(index) }
                    .semantics { contentDescription = label }
            ) {
                val path = item.path?.takeIf { item.kind == MediaKind.Photo }
                val model: Any? = path?.let(::File) ?: item.preview?.bytes
                if (model != null) {
                    AsyncImage(
                        model = model,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

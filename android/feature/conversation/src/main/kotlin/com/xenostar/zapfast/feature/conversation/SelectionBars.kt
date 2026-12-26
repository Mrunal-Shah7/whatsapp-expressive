package com.xenostar.zapfast.feature.conversation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.component.MenuItem
import com.xenostar.zapfast.core.designsystem.component.MessageMenu
import com.xenostar.zapfast.core.designsystem.component.QuickReactionBar
import com.xenostar.zapfast.core.designsystem.expressive.DIMMED_ALPHA
import com.xenostar.zapfast.core.designsystem.expressive.ToolbarItem
import com.xenostar.zapfast.core.designsystem.expressive.ZapIconButton
import com.xenostar.zapfast.core.designsystem.expressive.ZapSelectionToolbar
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.theme.contrastOutline
import com.xenostar.zapfast.core.model.PinFor

private val BarRadius = 28.dp

/** The least height of the bar's row: the avatar and the two lines of the bar it takes the place of. */
private val BarHeight = 48.dp
private val QuickBarGap = 8.dp

internal const val SELECTION_BAR_TAG = "conversation-selection-bar"
internal const val QUICK_BAR_TAG = "conversation-quick-bar"

/** What the owner does with a selection. */
@Suppress("LongParameterList")
class SelectionCallbacks(
    /** Selects a message or takes it out; false when nothing changed. */
    val onToggle: (String) -> Boolean = { true },
    val onClose: () -> Unit = {},
    val onAction: (SelectionAction) -> Unit = {},
    /** A quick reaction, or the owner's own, which takes it back. */
    val onReact: (String) -> Unit = {},
    val onClosePanel: () -> Unit = {},
    val onRemoveReaction: () -> Unit = {},
    val onDeleteForMe: () -> Unit = {},
    val onDeleteForEveryone: () -> Unit = {},
    /** A tap on the banner: to the pinned message it shows. */
    val onBanner: () -> Unit = {},
    val onPins: () -> Unit = {},
    val onPickPin: (String) -> Unit = {},
    val onPin: (PinFor) -> Unit = {}
)

/** The top bar while selecting (DESIGN ConvSelect): the way out, the count, Edit, Delete and the overflow. */
@Composable
internal fun SelectionBar(selection: SelectionUi, callbacks: SelectionCallbacks) {
    val colors = MaterialTheme.colorScheme
    val tint = colors.onSecondaryContainer
    val shape = RoundedCornerShape(bottomStart = BarRadius, bottomEnd = BarRadius)
    Row(
        Modifier
            .fillMaxWidth()
            .contrastOutline(shape)
            .clip(shape)
            .background(colors.secondaryContainer)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 4.dp, vertical = 8.dp)
            .heightIn(min = BarHeight)
            .testTag(SELECTION_BAR_TAG),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ZapIconButton(ZapIcons.Close, stringResource(R.string.conv_select_close), callbacks.onClose, tint = tint)
        val count = selection.ids.size
        val spoken =
            if (count == 1) {
                stringResource(R.string.conv_selected_one)
            } else {
                pluralStringResource(R.plurals.conv_selected, count, count)
            }
        Text(
            count.toString(),
            Modifier.weight(1f).padding(start = 8.dp).clearAndSetSemantics {
                contentDescription = spoken
                liveRegion = LiveRegionMode.Polite
            },
            style = MaterialTheme.typography.headlineSmall,
            color = tint
        )
        if (SelectionAction.Edit in selection.actions) {
            ZapIconButton(
                ZapIcons.Edit,
                stringResource(R.string.conv_edit),
                { callbacks.onAction(SelectionAction.Edit) },
                tint = tint
            )
        }
        if (SelectionAction.Delete in selection.actions) {
            ZapIconButton(
                ZapIcons.Delete,
                stringResource(R.string.conv_delete),
                { callbacks.onAction(SelectionAction.Delete) },
                tint = if (selection.deletes) tint else tint.copy(alpha = DIMMED_ALPHA)
            )
        }
        val more = overflow(selection.actions, callbacks.onAction)
        if (more.isNotEmpty()) {
            Box {
                var open by remember { mutableStateOf(false) }
                ZapIconButton(ZapIcons.MoreVert, stringResource(R.string.conv_more), { open = true }, tint = tint)
                MessageMenu(open, { open = false }, more)
            }
        }
    }
}

@Composable
private fun overflow(actions: Set<SelectionAction>, onAction: (SelectionAction) -> Unit): List<MenuItem> = listOf(
    Triple(SelectionAction.Save, R.string.media_save, ZapIcons.Download),
    Triple(SelectionAction.Share, R.string.media_share, ZapIcons.Share),
    Triple(SelectionAction.SelectText, R.string.conv_select_text, ZapIcons.SelectAll)
).filter { (action) -> action in actions }.map { (action, words, icon) ->
    MenuItem(stringResource(words), icon) { onAction(action) }
}

/** The floating toolbar's buttons, in DESIGN ConvSelect's order; a button that does not fit is left out. */
@Composable
internal fun SelectionToolbar(selection: SelectionUi, callbacks: SelectionCallbacks, modifier: Modifier = Modifier) {
    val reply = stringResource(R.string.conv_reply)
    val copy = stringResource(R.string.conv_copy)
    val star = stringResource(R.string.conv_star)
    val unstar = stringResource(R.string.conv_unstar)
    val forward = stringResource(R.string.conv_forward)
    val pin = stringResource(R.string.conv_pin)
    val unpin = stringResource(R.string.conv_unpin)
    val info = stringResource(R.string.conv_info)
    val away = !selection.connected
    fun act(action: SelectionAction): () -> Unit = { callbacks.onAction(action) }
    val items = SelectionAction.entries.filter { it in selection.actions }.mapNotNull { action ->
        when (action) {
            SelectionAction.Reply -> ToolbarItem(ZapIcons.Reply, reply, filled = true, onClick = act(action))

            SelectionAction.Forward ->
                ToolbarItem(ZapIcons.Forward, forward, dimmed = away, onClick = act(action))

            SelectionAction.Pin -> ToolbarItem(ZapIcons.Keep, pin, dimmed = away, onClick = act(action))

            SelectionAction.Unpin ->
                ToolbarItem(ZapIcons.Keep, unpin, dimmed = away, iconFilled = true, onClick = act(action))

            SelectionAction.Info -> ToolbarItem(ZapIcons.Info, info, onClick = act(action))

            SelectionAction.Copy -> ToolbarItem(ZapIcons.ContentCopy, copy, onClick = act(action))

            SelectionAction.Star -> ToolbarItem(ZapIcons.Star, star, dimmed = away, onClick = act(action))

            SelectionAction.Unstar ->
                ToolbarItem(ZapIcons.Star, unstar, dimmed = away, iconFilled = true, onClick = act(action))

            SelectionAction.Edit, SelectionAction.Delete, SelectionAction.Save, SelectionAction.Share,
            SelectionAction.SelectText -> null
        }
    }
    if (items.isNotEmpty()) ZapSelectionToolbar(items, modifier)
}

/**
 * The quick reactions beside the selected bubble (plan 022, "The quick bar's place"): over it, under it when there is
 * no room, or at the list's top; it moves with the list and hides while the bubble is off screen. [below] is the room
 * the toolbar takes at the bottom, in px.
 */
@Composable
internal fun BoxScope.QuickBarOverlay(
    bar: QuickBar,
    connected: Boolean,
    listState: LazyListState,
    below: Int,
    onReact: (String) -> Unit
) {
    var height by remember { mutableIntStateOf(0) }
    val gap = with(LocalDensity.current) { QuickBarGap.roundToPx() }
    val y by remember(bar.id, gap, below) {
        derivedStateOf {
            val info = listState.layoutInfo
            // The list is reversed: an item's top is measured down from the end.
            info.visibleItemsInfo.firstOrNull { it.key == MESSAGE_KEY + bar.id }?.let { item ->
                val top = info.viewportEndOffset - item.offset - item.size
                quickBarTop(top, top + item.size, height, gap, info.viewportSize.height - below)
            }
        }
    }
    val react = stringResource(R.string.conv_react_with)
    val remove = stringResource(R.string.conv_react_remove)
    if (y == null) return
    QuickReactionBar(
        emoji = quickReactions(bar.current),
        current = quickReactions(bar.current).firstOrNull { bar.current != null && sameEmoji(it, bar.current) },
        label = { emoji, current -> (if (current) remove else react).format(emoji) },
        onPick = onReact,
        modifier =
            Modifier
                .align(if (bar.outgoing) Alignment.TopEnd else Alignment.TopStart)
                .padding(horizontal = 8.dp)
                .offset { IntOffset(0, y ?: 0) }
                .onSizeChanged { height = it.height }
                .testTag(QUICK_BAR_TAG),
        dimmed = !connected
    )
}

/** Where the bar's top goes for a bubble from [top] to [bottom], in a list that is free down to [free], all in px. */
internal fun quickBarTop(top: Int, bottom: Int, height: Int, gap: Int, free: Int): Int = when {
    top - gap - height >= gap -> top - gap - height
    bottom + gap + height <= free -> bottom + gap
    else -> gap
}

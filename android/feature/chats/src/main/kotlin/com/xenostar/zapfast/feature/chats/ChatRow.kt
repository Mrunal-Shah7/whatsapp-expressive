package com.xenostar.zapfast.feature.chats

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.component.ShapeAvatar
import com.xenostar.zapfast.core.designsystem.component.contentIcon
import com.xenostar.zapfast.core.designsystem.component.sharedAvatar
import com.xenostar.zapfast.core.designsystem.generated.ZapIcon
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.model.ContentKind
import com.xenostar.zapfast.core.model.Receipt

private const val BADGE_MAX = 99
private val AvatarSize = 52.dp
private val ReceiptSize = 15.dp
private val SmallIcon = 18.dp
private val BadgeHeight = 22.dp
private val DotSize = 10.dp

/**
 * One chat in the list (DESIGN §6 "Chat row", spec 015): the avatar, the name and time, the preview, then the timer,
 * mute and pin icons and the unread badge. Read as one item; a tap opens the chat (change 016).
 */
@Composable
fun ChatRow(row: ChatRowUi, formats: TimeFormats, modifier: Modifier = Modifier, onClick: () -> Unit = {}) {
    val colors = MaterialTheme.colorScheme
    val res = LocalResources.current
    val timeText = remember(row.time, formats) { row.time?.let(formats::format) }
    val description = remember(row, timeText, res) { rowDescription(row, timeText, res) }
    Row(
        modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 72.dp)
            .tapOnly(onClick)
            .semantics(mergeDescendants = true) { contentDescription = description }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ShapeAvatar(row.id.value, row.name, AvatarSize, Modifier.sharedAvatar("avatar-${row.id.value}"))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    row.name,
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (timeText != null) {
                    Text(
                        timeText,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (row.unread != null) colors.primary else colors.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { PreviewLine(row.preview) }
                if (row.disappearing) TrailingIcon(ZapIcons.Timer)
                if (row.muted) TrailingIcon(ZapIcons.NotificationsOff)
                if (row.pinned) TrailingIcon(ZapIcons.Keep)
                row.unread?.let { UnreadBadge(it, row.muted) }
            }
        }
    }
}

@Composable
private fun PreviewLine(preview: Preview) {
    val colors = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.bodyMedium
    when (preview) {
        Preview.Typing -> Text(
            stringResource(R.string.chats_typing),
            style = style,
            color = colors.primary,
            maxLines = 1
        )

        Preview.Recording ->
            Text(stringResource(R.string.chats_recording), style = style, color = colors.primary, maxLines = 1)

        Preview.Empty -> Text("", style = style)

        is Preview.Draft ->
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = colors.error)) { append(stringResource(R.string.chats_draft)) }
                    append(preview.text)
                },
                style = style,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

        is Preview.Text -> {
            val res = LocalResources.current
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                preview.receipt?.let { ReceiptIcon(it) }
                preview.content?.let { kind ->
                    val missed = kind == ContentKind.MissedVoiceCall || kind == ContentKind.MissedVideoCall
                    Icon(
                        contentIcon(kind).painter(),
                        contentDescription = null,
                        Modifier.size(SmallIcon),
                        tint = if (missed) colors.error else colors.onSurfaceVariant
                    )
                }
                Text(
                    prefixText(preview.prefix, res) + preview.text,
                    style = style,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ReceiptIcon(receipt: Receipt) {
    val colors = MaterialTheme.colorScheme
    val (icon, tint) =
        when (receipt) {
            Receipt.None -> return
            Receipt.Pending -> ZapIcons.Schedule to colors.onSurfaceVariant
            Receipt.Sent -> ZapIcons.Check to colors.onSurfaceVariant
            Receipt.Delivered -> ZapIcons.DoneAll to colors.onSurfaceVariant
            Receipt.Read -> ZapIcons.DoneAll to colors.primary
            Receipt.Failed -> ZapIcons.Error to colors.error
        }
    Icon(icon.painter(), contentDescription = null, Modifier.size(ReceiptSize), tint = tint)
}

@Composable
private fun TrailingIcon(icon: ZapIcon) {
    Icon(
        icon.painter(),
        contentDescription = null,
        Modifier.size(SmallIcon),
        tint = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun UnreadBadge(badge: Badge, muted: Boolean) {
    val colors = MaterialTheme.colorScheme
    val (container: Color, content: Color) =
        if (muted) colors.surfaceContainerHighest to colors.onSurfaceVariant else colors.primary to colors.onPrimary
    when (badge) {
        Badge.Dot -> Box(Modifier.padding(start = 2.dp).size(DotSize).background(container, CircleShape))

        is Badge.Count -> {
            val text = if (badge.n > BADGE_MAX) stringResource(R.string.chats_badge_many) else badge.n.toString()
            Box(
                Modifier
                    .padding(start = 2.dp)
                    // Grows with large fonts rather than clipping the figure (AC-18).
                    .heightIn(min = BadgeHeight)
                    .widthIn(min = BadgeHeight)
                    .background(container, RoundedCornerShape(percent = 50))
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(text, style = MaterialTheme.typography.labelMedium, color = content, maxLines = 1)
            }
        }
    }
}

/**
 * A tap calls [onClick], with the ripple and TalkBack's click; a long press does nothing (spec 016: message and chat
 * actions are item 11's). `clickable` would call [onClick] when a long press is released.
 */
@Composable
private fun Modifier.tapOnly(onClick: () -> Unit): Modifier {
    val latest by rememberUpdatedState(onClick)
    val interactions = remember { MutableInteractionSource() }
    return indication(interactions, ripple())
        .pointerInput(Unit) {
            detectTapGestures(
                onPress = { offset ->
                    val press = PressInteraction.Press(offset)
                    interactions.emit(press)
                    val released = tryAwaitRelease()
                    interactions.emit(if (released) PressInteraction.Release(press) else PressInteraction.Cancel(press))
                },
                onLongPress = {},
                onTap = { latest() }
            )
        }.semantics {
            role = Role.Button
            onClick {
                latest()
                true
            }
        }
}

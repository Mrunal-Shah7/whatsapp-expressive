package com.xenostar.zapfast.feature.conversation

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.component.BubbleMeta
import com.xenostar.zapfast.core.designsystem.component.MessageBubble
import com.xenostar.zapfast.core.designsystem.component.MessageTicks
import com.xenostar.zapfast.core.designsystem.component.QuoteBlock
import com.xenostar.zapfast.core.designsystem.component.ReactionPill
import com.xenostar.zapfast.core.designsystem.component.contentIcon
import com.xenostar.zapfast.core.designsystem.generated.ZapIcon
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.model.ContentKind
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.Reaction
import com.xenostar.zapfast.core.model.Receipt
import com.xenostar.zapfast.feature.conversation.markup.Span
import com.xenostar.zapfast.feature.conversation.markup.markupText

/** The three most-used emoji, most used first, and the total when above one (spec 016, "Reactions"). */
fun reactionSummary(reactions: List<Reaction>): Pair<List<String>, String> {
    val counts = reactions.groupingBy { it.emoji }.eachCount()
    val top = counts.entries.sortedByDescending { it.value }.take(MAX_REACTIONS).map { it.key }
    return top to if (reactions.size > 1) reactions.size.toString() else ""
}

private const val MAX_REACTIONS = 3

fun ticksFor(receipt: Receipt, fromMe: Boolean): MessageTicks = if (!fromMe) {
    MessageTicks.None
} else {
    when (receipt) {
        Receipt.None -> MessageTicks.None
        Receipt.Pending -> MessageTicks.Pending
        Receipt.Sent -> MessageTicks.Sent
        Receipt.Delivered -> MessageTicks.Delivered
        Receipt.Read -> MessageTicks.Read
        Receipt.Failed -> MessageTicks.Failed
    }
}

@Composable
internal fun nameColorValue(color: NameColor): Color = when (color) {
    NameColor.Primary -> MaterialTheme.colorScheme.primary
    NameColor.Secondary -> MaterialTheme.colorScheme.secondary
    NameColor.Tertiary -> MaterialTheme.colorScheme.tertiary
}

/** One message's bubble (plan 016, "Bubble content"): never interactive in this change. */
// One branch per slot and per kind of content; split, the slots would be read across files.
@Suppress("CyclomaticComplexMethod")
@Composable
internal fun ConvBubble(item: ConvItem.Bubble, time: String, description: String, modifier: Modifier = Modifier) {
    val message = item.message
    val content = message.content
    val deleted = content is MessageContent.Deleted
    val reduce = ZapTheme.state.reduceMotion
    val accent = MaterialTheme.colorScheme.primary
    val quoteBar = MaterialTheme.colorScheme.onSurfaceVariant
    MessageBubble(
        outgoing = message.fromMe,
        position = item.position,
        modifier = modifier.clearAndSetSemantics { contentDescription = description },
        interactive = false,
        sender = item.senderName?.let { name ->
            {
                Text(
                    name,
                    style = MaterialTheme.typography.labelLarge,
                    color = nameColorValue(item.nameColor),
                    maxLines = 1
                )
            }
        },
        quote = message.quote?.takeIf { !deleted }?.let { quote ->
            { QuoteBlock(item.quoteName.orEmpty(), quote.summary, icon = quote.kind?.let(::contentIcon)) }
        },
        meta = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (message.edited && !deleted) {
                    Text(stringResource(R.string.conv_edited), style = MaterialTheme.typography.labelSmall)
                }
                BubbleMeta(time, ticks = ticksFor(message.receipt, message.fromMe))
            }
        },
        reactions = message.reactions.takeIf { it.isNotEmpty() && !deleted }?.let { reactions ->
            {
                val (emoji, count) = remember(reactions) { reactionSummary(reactions) }
                ReactionPill(emoji, count, pop = item.pop && !reduce)
            }
        }
    ) {
        val body = if (reduce) Modifier else Modifier.animateContentSize()
        androidx.compose.foundation.layout.Column(body) {
            if (message.forwarded && !deleted) {
                IconLine(ZapIcons.Forward, stringResource(R.string.conv_forwarded), italic = true)
            }
            when (content) {
                is MessageContent.Text -> MarkupBody(item.spans, message.emojiOnly, accent, quoteBar)

                is MessageContent.Interactive -> {
                    MarkupBody(item.spans, false, accent, quoteBar)
                    OnPhoneLine()
                }

                is MessageContent.Labelled -> {
                    IconLine(content.kind?.let(::contentIcon), content.label)
                    if (item.captionSpans.isNotEmpty()) MarkupBody(item.captionSpans, false, accent, quoteBar)
                    if (content.phoneOnly) OnPhoneLine()
                }

                // Drawn as a labelled line until the media bubbles (plan 019, step 4).
                is MessageContent.Media -> {
                    IconLine(
                        contentIcon(content.kind.toContentKind()),
                        content.attachment.fileName ?: mediaName(content.kind)
                    )
                    if (item.captionSpans.isNotEmpty()) MarkupBody(item.captionSpans, false, accent, quoteBar)
                }

                MessageContent.Deleted ->
                    IconLine(
                        ZapIcons.Block,
                        stringResource(if (message.fromMe) R.string.conv_deleted_out else R.string.conv_deleted_in),
                        italic = true
                    )

                // Timers and calls are system rows, never bubbles.
                is MessageContent.Timer, is MessageContent.Call -> Unit
            }
        }
    }
}

@Composable
private fun MarkupBody(spans: List<Span>, emojiOnly: Boolean, accent: Color, quoteBar: Color) {
    val text = remember(spans, accent, quoteBar) { markupText(spans, accent, quoteBar) }
    val style = if (emojiOnly) MaterialTheme.typography.displaySmall else MaterialTheme.typography.bodyLarge
    Text(text, style = style.copy(textDirection = TextDirection.Content))
}

@Composable
private fun IconLine(icon: ZapIcon?, text: String, italic: Boolean = false) {
    Row(
        Modifier.padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val color = MaterialTheme.colorScheme.onSurfaceVariant
        if (icon != null) Icon(icon.painter(), null, Modifier.size(18.dp), tint = color)
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = color,
            fontStyle = if (italic) FontStyle.Italic else null
        )
    }
}

@Composable
private fun OnPhoneLine() {
    Text(
        stringResource(R.string.conv_open_on_phone),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

internal fun MediaKind.toContentKind(): ContentKind = when (this) {
    MediaKind.Photo -> ContentKind.Photo
    MediaKind.Video -> ContentKind.Video
    MediaKind.Gif -> ContentKind.Gif
    MediaKind.Document -> ContentKind.Document
}

@Composable
internal fun mediaName(kind: MediaKind): String = stringResource(
    when (kind) {
        MediaKind.Photo -> R.string.media_photo
        MediaKind.Video -> R.string.media_video
        MediaKind.Gif -> R.string.media_gif
        MediaKind.Document -> R.string.doc_default
    }
)

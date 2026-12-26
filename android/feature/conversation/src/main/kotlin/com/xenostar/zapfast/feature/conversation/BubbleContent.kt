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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.component.BubbleMeta
import com.xenostar.zapfast.core.designsystem.component.LinkCardBlock
import com.xenostar.zapfast.core.designsystem.component.MessageBubble
import com.xenostar.zapfast.core.designsystem.component.MessageTicks
import com.xenostar.zapfast.core.designsystem.component.QuoteBlock
import com.xenostar.zapfast.core.designsystem.component.ReactionPill
import com.xenostar.zapfast.core.designsystem.component.contentIcon
import com.xenostar.zapfast.core.designsystem.component.markupText
import com.xenostar.zapfast.core.designsystem.generated.ZapIcon
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.ContentKind
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.Reaction
import com.xenostar.zapfast.core.model.Receipt
import com.xenostar.zapfast.core.model.UploadId
import com.xenostar.zapfast.core.model.isSound
import com.xenostar.zapfast.core.model.markup.Span

/** The three most-used emoji, most used first, and the total when above one (spec 016, "Reactions"). */
fun reactionSummary(reactions: List<Reaction>): Pair<List<String>, String> {
    val counts = reactions.inOneForm().groupingBy { it.emoji }.eachCount()
    val top = counts.entries.sortedByDescending { it.value }.take(MAX_REACTIONS).map { it.key }
    return top to if (reactions.size > 1) reactions.size.toString() else ""
}

private const val MAX_REACTIONS = 3

/**
 * How often a bubble's reactions changed while it was on screen (change 025): each time, the pill pops. A new session
 * takes over what it finds, and so does a bubble that scrolls into view.
 */
internal class Pops {
    private var session: Session? = null
    private var seen: List<Reaction> = emptyList()
    private var count = 0

    fun next(reactions: List<Reaction>, session: Session?): Int {
        when {
            session == null || session != this.session -> count = 0
            reactions != seen && reactions.isNotEmpty() -> count++
        }
        this.session = session
        seen = reactions
        return count
    }
}

@Composable
internal fun rememberPops(reactions: List<Reaction>, session: Session?): Int {
    val pops = remember { Pops() }
    return remember(reactions, session) { pops.next(reactions, session) }
}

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

/** What a bubble's gestures do (changes 018 and 019). */
// One callback per gesture; grouping them further would only add names.
@Suppress("LongParameterList")
class BubbleActions(
    val onReply: (ChatMessage) -> Unit = {},
    /** A long press (change 022). */
    val onSelect: (ChatMessage) -> Unit = {},
    /** TalkBack's Forward: opens the picker for this message (change 022). */
    val onForward: (ChatMessage) -> Unit = {},
    /** TalkBack's Delete: selects the message and asks. */
    val onDelete: (ChatMessage) -> Unit = {},
    /** A tap on the quote: to the message it quotes. */
    val onQuoteTap: (ChatMessage) -> Unit = {},
    /** A tap on the reactions: who reacted. */
    val onReactionsTap: (ChatMessage) -> Unit = {},
    val onRetry: (ChatMessage) -> Unit = {},
    val onOpenLink: (String) -> Unit = {},
    /** A tap on a photo, video, GIF or document (change 019). */
    val onMediaTap: (ChatMessage) -> Unit = {},
    /** The inline video's full-screen button, with where it had got to. */
    val onFullScreen: (String, Long) -> Unit = { _, _ -> },
    /** A downloaded photo that could not be drawn. */
    val onUndecodable: (String) -> Unit = {},
    /** An upload's close icon, its Retry, and a long press on a failed one (change 028). */
    val onCancelUpload: (UploadId) -> Unit = {},
    val onRetryUpload: (UploadId) -> Unit = {},
    val onSelectUpload: (ConvItem.Upload) -> Unit = {}
)

/**
 * One message's bubble (plans 016, 018 and 022): swipe to reply, a long press to select, a tap on a failed text to try
 * it again, on the quote to go to its message and on the reactions to see who reacted. TalkBack reads it as one item
 * with the same actions; while [selecting], a double tap selects it or takes it out.
 */
// One branch per slot and per kind of content; split, the slots would be read across files.
@Suppress("CyclomaticComplexMethod", "LongMethod")
@Composable
internal fun ConvBubble(
    item: ConvItem.Bubble,
    time: String,
    description: String,
    modifier: Modifier = Modifier,
    actions: BubbleActions = BubbleActions(),
    mediaAction: String? = null,
    session: Session? = null,
    selecting: Boolean = false,
    selected: Boolean = false,
    highlighted: Boolean = false,
    onToggle: () -> Unit = {},
    /** Only shown, as in message info: it takes no tap and offers nothing (change 022). */
    inert: Boolean = false
) {
    val message = item.message
    val content = message.content
    val deleted = content is MessageContent.Deleted
    val reduce = ZapTheme.state.reduceMotion
    val pops = rememberPops(message.reactions, session)
    val replyLabel = stringResource(R.string.conv_reply)
    val retryLabel = stringResource(R.string.conv_retry_action)
    val openLinkLabel = stringResource(R.string.conv_open_link)
    val reactLabel = stringResource(R.string.conv_react)
    val deleteLabel = stringResource(R.string.conv_delete)
    val forwardLabel = stringResource(R.string.conv_forward)
    val quoteLabel = stringResource(R.string.conv_go_to_quote)
    val reactionsLabel = stringResource(R.string.conv_see_reactions)
    val selectLabel = stringResource(R.string.conv_select)
    val latestToggle by rememberUpdatedState(onToggle)
    val latest by rememberUpdatedState(actions)
    val mediaContent = content as? MessageContent.Media
    val sound = mediaContent?.kind?.isSound == true
    val picture = mediaContent?.takeIf { it.kind != MediaKind.Document && !sound }
    // Voice notes play once item 14's screens are there; until then they are the labelled bubble of before.
    val tapsMedia = mediaContent != null && !sound && !deleted && !inert
    val hasReactions = message.reactions.isNotEmpty() && !deleted
    val hasQuote = message.quote != null && !deleted
    val deletable = item.selectable && (message.settled || item.shownFailed)
    val forwards = item.selectable && message.settled && content.forwardable
    MessageBubble(
        outgoing = message.fromMe,
        position = item.position,
        modifier =
            modifier.clearAndSetSemantics {
                contentDescription = description
                if (inert) return@clearAndSetSemantics
                if (selecting) {
                    this.selected = selected
                    if (item.selectable) {
                        onClick {
                            latestToggle()
                            true
                        }
                    }
                    return@clearAndSetSemantics
                }
                fun action(label: String, act: () -> Unit) = CustomAccessibilityAction(label) {
                    act()
                    true
                }
                val bubbleActions = buildList {
                    if (item.replyable) {
                        add(action(replyLabel) { latest.onReply(message) })
                        // Selected, it shows the quick reactions.
                        add(action(reactLabel) { latest.onSelect(message) })
                    }
                    if (forwards) add(action(forwardLabel) { latest.onForward(message) })
                    if (deletable) add(action(deleteLabel) { latest.onDelete(message) })
                    if (hasQuote) add(action(quoteLabel) { latest.onQuoteTap(message) })
                    if (hasReactions) add(action(reactionsLabel) { latest.onReactionsTap(message) })
                    item.card?.let { card -> add(action(openLinkLabel) { latest.onOpenLink(card.url) }) }
                }
                if (bubbleActions.isNotEmpty()) customActions = bubbleActions
                if (item.selectable) {
                    onLongClick(selectLabel) {
                        latest.onSelect(message)
                        true
                    }
                }
                if (item.retryable) {
                    onClick(retryLabel) {
                        latest.onRetry(message)
                        true
                    }
                } else if (tapsMedia) {
                    onClick(mediaAction) {
                        latest.onMediaTap(message)
                        true
                    }
                }
            },
        onLongPress = { latest.onSelect(message) },
        selectable = item.selectable && !inert,
        selected = selected,
        dimmed = item.removing,
        highlighted = highlighted,
        onReply = { latest.onReply(message) },
        replyable = item.replyable,
        onClick = when {
            item.retryable && !inert -> ({ latest.onRetry(message) })
            tapsMedia -> ({ latest.onMediaTap(message) })
            else -> null
        },
        onClickLabel = if (item.retryable) retryLabel else mediaAction,
        media = picture != null,
        mediaContent = picture?.let { media ->
            {
                MediaPicture(
                    message.id,
                    media,
                    onUndecodable = { latest.onUndecodable(message.id) },
                    onFullScreen = { latest.onFullScreen(message.id, it) }
                )
            }
        },
        metaOnMedia = picture != null && item.captionSpans.isEmpty() && !message.forwarded,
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
            {
                QuoteBlock(
                    item.quoteName.orEmpty(),
                    quote.summary,
                    icon = quote.kind?.let(::contentIcon),
                    onClick = { latest.onQuoteTap(message) }
                )
            }
        },
        meta = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (message.edited && !deleted) {
                    Text(stringResource(R.string.conv_edited), style = MaterialTheme.typography.labelSmall)
                }
                BubbleMeta(
                    time,
                    ticks = if (item.shownFailed) MessageTicks.Failed else ticksFor(message.receipt, message.fromMe),
                    starred = item.starred
                )
            }
        },
        reactions = message.reactions.takeIf { it.isNotEmpty() && !deleted }?.let { reactions ->
            {
                val (emoji, count) = remember(reactions) { reactionSummary(reactions) }
                ReactionPill(emoji, count, pops = pops, onClick = { latest.onReactionsTap(message) })
            }
        }
    ) {
        val body = if (reduce) Modifier else Modifier.animateContentSize()
        androidx.compose.foundation.layout.Column(body) {
            if (message.forwarded && !deleted) {
                IconLine(ZapIcons.Forward, stringResource(R.string.conv_forwarded), italic = true)
            }
            when (content) {
                is MessageContent.Text -> {
                    item.card?.let { card ->
                        LinkCardBlock(
                            title = card.title,
                            description = card.description,
                            domain = domainOf(card.url),
                            picture = rememberCardPicture(card),
                            onClick = { latest.onOpenLink(card.url) }
                        )
                    }
                    MarkupBody(item.spans, message.emojiOnly)
                }

                is MessageContent.Interactive -> {
                    MarkupBody(item.spans)
                    OnPhoneLine()
                }

                is MessageContent.Labelled -> {
                    IconLine(content.kind?.let(::contentIcon), content.label)
                    if (item.captionSpans.isNotEmpty()) MarkupBody(item.captionSpans)
                    if (content.phoneOnly) OnPhoneLine()
                }

                // The picture is the bubble's media slot; here are a document's row and the caption (change 019).
                is MessageContent.Media -> {
                    if (content.kind == MediaKind.Document) DocumentContent(message.id, content)
                    if (content.kind.isSound) IconLine(contentIcon(content.kind.toContentKind()), soundName(content))
                    if (item.captionSpans.isNotEmpty()) MarkupBody(item.captionSpans)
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
internal fun MarkupBody(spans: List<Span>, emojiOnly: Boolean = false) {
    // Read here, inside the bubble, whose colours can differ from the screen's (DESIGN §3.5).
    val accent = MaterialTheme.colorScheme.primary
    val quoteBar = MaterialTheme.colorScheme.onSurfaceVariant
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
    MediaKind.Voice -> ContentKind.VoiceMessage
    MediaKind.Audio -> ContentKind.Audio
}

/** "Voice message (0:42)", as the chat list has it. */
@Composable
private fun soundName(content: MessageContent.Media): String {
    val name = mediaName(content.kind)
    return content.attachment.seconds?.let { "$name (${lengthText(it)})" } ?: name
}

@Composable
internal fun mediaName(kind: MediaKind): String = stringResource(
    when (kind) {
        MediaKind.Photo -> R.string.media_photo
        MediaKind.Video -> R.string.media_video
        MediaKind.Gif -> R.string.media_gif
        MediaKind.Document -> R.string.doc_default
        MediaKind.Voice -> R.string.media_voice
        MediaKind.Audio -> R.string.media_audio
    }
)

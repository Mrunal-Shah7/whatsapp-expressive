package com.xenostar.zapfast.feature.chats

import com.xenostar.zapfast.core.model.ChatActivity
import com.xenostar.zapfast.core.model.ChatKind
import com.xenostar.zapfast.core.model.ChatSummary
import com.xenostar.zapfast.core.model.Receipt
import java.time.ZoneId

/** A chat as its row at [nowMs] in [zone], with who is typing in it (spec 015, "A chat row"). */
fun toRow(summary: ChatSummary, activity: ChatActivity?, nowMs: Long, zone: ZoneId): ChatRowUi {
    val last = summary.last
    val preview =
        when {
            activity == ChatActivity.Recording -> Preview.Recording

            activity == ChatActivity.Typing -> Preview.Typing

            last == null -> Preview.Empty

            else -> {
                val prefix =
                    when {
                        summary.kind != ChatKind.Group -> null
                        last.fromMe -> Prefix.You
                        else -> last.senderName?.let(Prefix::Sender)
                    }
                Preview.Text(
                    receipt = last.receipt.takeIf { last.fromMe && it != Receipt.None },
                    content = last.content,
                    prefix = prefix,
                    text = last.summary
                )
            }
        }
    val mutedUntil = summary.mutedUntilMs
    return ChatRowUi(
        id = summary.id,
        name = summary.name,
        time = timeLabel(summary.lastActivityMs, nowMs, zone),
        unread =
            when {
                summary.unread > 0 -> Badge.Count(summary.unread)
                summary.markedUnread -> Badge.Dot
                else -> null
            },
        muted = mutedUntil == 0L || (mutedUntil != null && mutedUntil > nowMs),
        pinned = summary.pinnedAtMs != null,
        disappearing = summary.disappearing,
        preview = preview
    )
}

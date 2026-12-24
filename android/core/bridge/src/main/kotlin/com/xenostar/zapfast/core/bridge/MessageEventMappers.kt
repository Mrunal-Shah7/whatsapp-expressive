package com.xenostar.zapfast.core.bridge

import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.MentionRef
import com.xenostar.zapfast.core.model.MessageReceipts
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.Pin
import com.xenostar.zapfast.core.model.PinEvent
import com.xenostar.zapfast.core.model.PinFor
import com.xenostar.zapfast.core.model.Recipient
import uniffi.zapfast_ffi.FfiCommand
import uniffi.zapfast_ffi.FfiEvent
import uniffi.zapfast_ffi.FfiPinFor

/** A pin event as the app's own type (change 022); null for any other event. */
internal fun FfiEvent.toPinEvent(): PinEvent? = when (this) {
    is FfiEvent.Pins -> PinEvent.All(
        ChatId(chat),
        pins.map { pin ->
            Pin(
                id = pin.id,
                pinnedAtMs = pin.pinnedAtMs,
                expiresAtMs = pin.expiresAtMs,
                text = pin.text,
                mentions = pin.mentions.map { MentionRef(it.user, it.id) },
                byMe = pin.byMe,
                by = pin.`by`
            )
        }
    )

    is FfiEvent.PinChanged -> PinEvent.Changed(ChatId(chat), message, pinned)

    else -> null
}

internal fun FfiEvent.Receipts.toModel(): MessageReceipts = MessageReceipts(
    MessageRef(ChatId(chat), message),
    recipients.map { Recipient(it.id, it.expected, it.deliveredMs, it.readMs, it.playedMs) }
)

/** How long a pin lasts, for `FfiCommand.PinMessage` (change 022). */
fun PinFor.toFfi(): FfiPinFor = when (this) {
    PinFor.Day -> FfiPinFor.DAY
    PinFor.Week -> FfiPinFor.WEEK
    PinFor.Month -> FfiPinFor.MONTH
}

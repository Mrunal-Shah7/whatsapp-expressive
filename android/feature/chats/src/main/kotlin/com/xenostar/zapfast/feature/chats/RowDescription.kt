package com.xenostar.zapfast.feature.chats

import android.content.res.Resources
import android.text.format.DateFormat
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

/** [label] in the phone's language and 12/24-hour setting (spec 015, "Time"). */
fun formatTime(label: TimeLabel, is24Hour: Boolean, locale: Locale, res: Resources): String = when (label) {
    is TimeLabel.TimeOfDay ->
        DateTimeFormatter
            .ofPattern(DateFormat.getBestDateTimePattern(locale, if (is24Hour) "Hm" else "hm"), locale)
            .format(label.time)

    TimeLabel.Yesterday -> res.getString(R.string.chats_yesterday)

    is TimeLabel.Weekday -> label.day.getDisplayName(TextStyle.SHORT, locale)

    is TimeLabel.Date -> DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(locale).format(label.date)
}

/** The preview's sender prefix as the row shows it. */
fun prefixText(prefix: Prefix?, res: Resources): String = when (prefix) {
    null -> ""
    Prefix.You -> res.getString(R.string.chats_you)
    is Prefix.Sender -> res.getString(R.string.chats_sender, prefix.name)
}

/**
 * What a screen reader says for a row, as one item (spec 015, "Accessibility"): the name, the unread count, pinned,
 * muted, disappearing messages, the preview and the time. Receipts are not read: the row is about the chat.
 */
fun rowDescription(row: ChatRowUi, timeText: String?, res: Resources): String {
    val parts = mutableListOf(row.name)
    when (val badge = row.unread) {
        is Badge.Count -> parts += res.getQuantityString(R.plurals.chats_unread, badge.n, badge.n)
        Badge.Dot -> parts += res.getString(R.string.chats_a11y_unread)
        null -> Unit
    }
    if (row.pinned) parts += res.getString(R.string.chats_a11y_pinned)
    if (row.muted) parts += res.getString(R.string.chats_a11y_muted)
    if (row.disappearing) parts += res.getString(R.string.chats_a11y_disappearing)
    when (val preview = row.preview) {
        Preview.Typing -> parts += res.getString(R.string.chats_a11y_typing)
        Preview.Recording -> parts += res.getString(R.string.chats_a11y_recording)
        is Preview.Text -> parts += prefixText(preview.prefix, res) + preview.text
        Preview.Empty -> Unit
    }
    if (timeText != null) parts += timeText
    return parts.joinToString(", ")
}

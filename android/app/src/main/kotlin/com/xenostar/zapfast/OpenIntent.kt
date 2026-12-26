package com.xenostar.zapfast

import android.content.Intent
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.OpenChat

/**
 * The message [intent] asks to open, as a notification's does (change 029). Not one that was dealt with before: in a
 * screen that is [restored], or opened again from the recent apps.
 */
internal fun openRequestOf(intent: Intent?, restored: Boolean): MessageRef? {
    val old = restored || intent == null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
    val chat = if (old) null else intent.getStringExtra(OpenChat.EXTRA_CHAT)
    val message = if (old) null else intent.getStringExtra(OpenChat.EXTRA_MESSAGE)
    return if (chat != null && message != null) MessageRef(ChatId(chat), message) else null
}

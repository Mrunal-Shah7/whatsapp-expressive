package com.xenostar.zapfast.core.data

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** The phone's clipboard, for message text (change 022). */
fun interface TextClipboard {
    /** Copies [text]; true when Android shows its own notice, so ZapFast shows none. */
    fun copy(text: String): Boolean
}

/** An ordinary clip, not marked sensitive: a message is meant to be pasted (spec 022, "The clipboard"). */
class AndroidTextClipboard
@Inject
constructor(@param:ApplicationContext private val context: Context) : TextClipboard {
    override fun copy(text: String): Boolean {
        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(LABEL, text))
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    }

    private companion object {
        const val LABEL = "Message"
    }
}

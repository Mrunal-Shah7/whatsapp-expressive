package com.xenostar.zapfast.core.data

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.TransactionTooLargeException
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** What became of a copy. */
enum class CopyResult {
    /** Copied, and Android shows its own notice (13 and later). */
    Noticed,

    /** Copied; ZapFast says so. */
    Copied,

    /** More text than Android's clipboard takes; nothing was copied. */
    TooLong
}

/** The phone's clipboard, for message text (change 022). */
fun interface TextClipboard {
    fun copy(text: String): CopyResult
}

/** An ordinary clip, not marked sensitive: a message is meant to be pasted (spec 022, "The clipboard"). */
class AndroidTextClipboard
@Inject
constructor(@param:ApplicationContext private val context: Context) : TextClipboard {
    /** Hands the clip to Android; replaced in tests. */
    internal var set: (ClipData) -> Unit = { context.getSystemService(ClipboardManager::class.java).setPrimaryClip(it) }

    override fun copy(text: String): CopyResult = try {
        set(ClipData.newPlainText(LABEL, text))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) CopyResult.Noticed else CopyResult.Copied
    } catch (@Suppress("TooGenericExceptionCaught") error: RuntimeException) {
        // A clip crosses to the system in one piece of about a megabyte at most: a few of the longest messages.
        if (error.cause !is TransactionTooLargeException) throw error
        CopyResult.TooLong
    }

    private companion object {
        const val LABEL = "Message"
    }
}

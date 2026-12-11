package com.xenostar.zapfast.feature.onboarding.link

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle

private const val SENSITIVE_CLIP_SDK = 33

/**
 * Puts the 8 characters of [code] on the clipboard (spec 007). On Android 13 and later the clip is marked sensitive,
 * so the clipboard preview hides it. Returns true when the caller should show "Code copied" (below 13, where Android
 * shows no preview of its own).
 */
fun copyCode(context: Context, code: String): Boolean {
    val clip = ClipData.newPlainText("pairing code", code)
    if (Build.VERSION.SDK_INT >= SENSITIVE_CLIP_SDK) {
        clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
    }
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
    return Build.VERSION.SDK_INT < SENSITIVE_CLIP_SDK
}

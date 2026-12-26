package com.xenostar.zapfast.feature.conversation

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.ContentResolver
import android.net.Uri
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.compose.foundation.text.contextmenu.builder.item
import androidx.compose.foundation.text.contextmenu.modifier.appendTextContextMenuComponents
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.PlatformTextInputInterceptor
import androidx.compose.ui.platform.PlatformTextInputMethodRequest
import androidx.compose.ui.res.stringResource
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat

/** What is taken from the clipboard and the keyboard (spec 028); GIFs and stickers come with item 19. */
private val Types = arrayOf("image/jpeg", "image/png", "image/webp")

private data object PastePicture

/** Takes a picture by its content URI; `done` once it is copied, and its app may take it back. */
typealias OnPicture = (uri: String, done: () -> Unit) -> Unit

/** Only another app's content: a file path would be ZapFast's own to read. */
internal fun Uri.lent(): String? = toString().takeIf { scheme == ContentResolver.SCHEME_CONTENT }

private fun ClipDescription.isPicture(): Boolean = Types.any(::hasMimeType)

/**
 * "Paste picture" in the field's menu while the clipboard holds one. Only the tap reads the clip, so Android's notice
 * of that shows then, and not when the menu opens.
 */
@Composable
internal fun Modifier.pastingPictures(onPicture: OnPicture): Modifier {
    val context = LocalContext.current
    val clipboard = remember(context) { context.getSystemService(ClipboardManager::class.java) }
    val words = stringResource(R.string.conv_paste_picture)
    val latest by rememberUpdatedState(onPicture)
    return appendTextContextMenuComponents {
        if (clipboard?.primaryClipDescription?.isPicture() != true) return@appendTextContextMenuComponents
        item(PastePicture, words) {
            val clip = clipboard.primaryClip
            val uri = clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri?.lent()
            if (uri != null) latest(uri) {}
            close()
        }
    }
}

/** Lets the keyboard insert a picture into a field in [content]. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun KeyboardPictures(onPicture: OnPicture, content: @Composable () -> Unit) {
    val latest by rememberUpdatedState(onPicture)
    val interceptor = remember {
        PlatformTextInputInterceptor { request, next ->
            next.startInputMethod(
                PlatformTextInputMethodRequest { info ->
                    takingPictures(request.createInputConnection(info), info) { uri, done -> latest(uri, done) }
                }
            )
        }
    }
    InterceptPlatformTextInput(interceptor, content)
}

private fun takingPictures(connection: InputConnection, info: EditorInfo, onPicture: OnPicture): InputConnection {
    EditorInfoCompat.setContentMimeTypes(info, Types)
    return InputConnectionCompat.createWrapper(connection, info) { picture, flags, _ ->
        takePicture(picture, flags, onPicture)
    }
}

/** False refuses it, which the keyboard then says. */
internal fun takePicture(picture: InputContentInfoCompat, flags: Int, onPicture: OnPicture): Boolean {
    val uri = picture.contentUri.lent()
    if (uri == null || !picture.description.isPicture()) return false
    val lent = flags and InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION != 0
    val allowed = !lent || runCatching { picture.requestPermission() }.isSuccess
    if (allowed) onPicture(uri) { if (lent) picture.releasePermission() }
    return allowed
}

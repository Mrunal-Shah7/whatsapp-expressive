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

/** Only another app's content: ZapFast may read all of its [own], by path or through its provider. */
internal fun Uri.lent(own: String): String? =
    toString().takeIf { scheme == ContentResolver.SCHEME_CONTENT && authority?.startsWith(own) == false }

internal fun ClipDescription.isPicture(): Boolean = Types.any(::hasMimeType)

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
            val uri = clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri?.lent(context.packageName)
            if (uri != null) latest(uri) {}
            close()
        }
    }
}

/** Lets the keyboard insert a picture into a field in [content]; refused while not [enabled]. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun KeyboardPictures(onPicture: OnPicture, enabled: Boolean, content: @Composable () -> Unit) {
    val own = LocalContext.current.packageName
    val takes by rememberUpdatedState(enabled)
    val latest by rememberUpdatedState(onPicture)
    val interceptor = remember {
        PlatformTextInputInterceptor { request, next ->
            next.startInputMethod(
                PlatformTextInputMethodRequest { info ->
                    takingPictures(request.createInputConnection(info), info) { picture, flags ->
                        val uri = picture.contentUri.lent(own)?.takeIf { takes && picture.description.isPicture() }
                        val lent = flags and InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION != 0
                        uri != null && borrow(lent, picture::requestPermission, picture::releasePermission) { done ->
                            latest(uri, done)
                        }
                    }
                }
            )
        }
    }
    InterceptPlatformTextInput(interceptor, content)
}

private fun takingPictures(
    connection: InputConnection,
    info: EditorInfo,
    take: (InputContentInfoCompat, Int) -> Boolean
): InputConnection {
    EditorInfoCompat.setContentMimeTypes(info, Types)
    // False refuses it, which the keyboard then says.
    return InputConnectionCompat.createWrapper(connection, info) { picture, flags, _ -> take(picture, flags) }
}

/** Asks for what is [lent] before [take], and gives it back once that is done; false when it is not given. */
internal fun borrow(lent: Boolean, ask: () -> Unit, giveBack: () -> Unit, take: (done: () -> Unit) -> Unit): Boolean {
    val given = !lent || runCatching(ask).isSuccess
    if (given) take { if (lent) giveBack() }
    return given
}

package com.xenostar.zapfast.core.designsystem.component

import android.content.ClipData
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

const val SELECT_TEXT_TAG = "zap-select-text"

/** The sheet has stopped moving when its text has kept its place this long. */
private const val REST_MS = 100L

/**
 * A message's text, all of it selected, for copying a part (change 022). It is a field that cannot be written in,
 * because only a field can start with a selection; links in it do not open. The system's Copy shows at once, for the
 * whole text; a press on the text brings the handles for a part of it.
 */
@Composable
fun SelectTextSheet(title: String, text: AnnotatedString, onDismiss: () -> Unit) {
    var value by remember(text) { mutableStateOf(TextFieldValue(text, TextRange(0, text.length))) }
    val focus = remember { FocusRequester() }
    ZapSheet(onDismiss) {
        val toolbar = LocalTextToolbar.current
        val clipboard = LocalClipboard.current
        val scope = rememberCoroutineScope()
        var place by remember { mutableStateOf(Rect.Zero) }
        Text(
            title,
            Modifier.padding(horizontal = 24.dp).semantics { heading() },
            style = MaterialTheme.typography.titleMedium
        )
        BasicTextField(
            value = value,
            onValueChange = {
                // From here on the field shows its own.
                toolbar.hide()
                value = it
            },
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp)
                    .focusRequester(focus)
                    .onGloballyPositioned { place = it.boundsInRoot() }
                    .testTag(SELECT_TEXT_TAG),
            readOnly = true,
            textStyle =
                MaterialTheme.typography.bodyLarge.copy(
                    color = LocalContentColor.current,
                    textDirection = TextDirection.Content
                )
        )
        // The selection shows only in a field that has the focus.
        LaunchedEffect(Unit) {
            focus.requestFocus()
            // Where the sheet comes to rest.
            snapshotFlow { place }.collectLatest {
                delay(REST_MS)
                toolbar.showMenu(it, onCopyRequested = {
                    toolbar.hide()
                    scope.launch { clipboard.setClipEntry(ClipData.newPlainText(null, value.text).toClipEntry()) }
                })
            }
        }
        DisposableEffect(toolbar) { onDispose { toolbar.hide() } }
    }
}

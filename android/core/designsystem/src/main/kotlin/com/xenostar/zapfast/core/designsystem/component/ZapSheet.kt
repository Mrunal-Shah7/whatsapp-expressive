package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import com.xenostar.zapfast.core.designsystem.theme.contrastSheetEdge

/**
 * A bottom sheet with the handle, the line at raised contrast and room for the system bars (change 022, from the
 * viewer's caption sheet). Its [content] scrolls as one unless [scrolls] is off, for content with a list of its own.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZapSheet(onDismiss: () -> Unit, scrolls: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        // The insets are the content's, below: as padding of the sheet's own they would part the line from its edge.
        contentWindowInsets = { WindowInsets(0) },
        dragHandle = {
            Box(Modifier.fillMaxWidth().contrastSheetEdge(top = true), contentAlignment = Alignment.Center) {
                BottomSheetDefaults.DragHandle()
            }
        }
    ) {
        val insets = WindowInsets.safeDrawing
        Column(
            Modifier
                .fillMaxWidth()
                .belowStatusBar(insets)
                .contrastSheetEdge(top = false)
                .then(if (scrolls) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .windowInsetsPadding(insets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)),
            content = content
        )
    }
}

/** Keeps a sheet with long content from growing up behind the status bar. */
private fun Modifier.belowStatusBar(insets: WindowInsets): Modifier = layout { measurable, constraints ->
    val room = (constraints.maxHeight - insets.getTop(this)).coerceAtLeast(0)
    val content = measurable.measure(constraints.copy(minHeight = 0, maxHeight = room))
    layout(content.width, content.height) { content.place(0, 0) }
}

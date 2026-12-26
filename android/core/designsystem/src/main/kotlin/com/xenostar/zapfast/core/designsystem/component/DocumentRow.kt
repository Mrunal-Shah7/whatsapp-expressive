package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.generated.ZapIcon
import com.xenostar.zapfast.core.designsystem.icons.painter
import java.text.BreakIterator

private const val NAME_LINES = 2
private const val KEPT_BEFORE_EXTENSION = 8
private const val ELLIPSIS = "…"

/**
 * A document inside its bubble (spec 019, "Documents"): a tonal icon square, the name on up to two lines with its
 * middle cut so the extension stays, the [detail] line (type, pages, size) and the trailing [badge].
 */
@Composable
fun DocumentRow(
    name: String,
    detail: String,
    icon: ZapIcon,
    badge: MediaBadge,
    modifier: Modifier = Modifier,
    /** For a badge that takes a tap of its own (change 028). */
    badgeModifier: Modifier = Modifier
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon.painter(), contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
        }
        Column(Modifier.weight(1f)) {
            FittedName(name)
            Text(detail, style = MaterialTheme.typography.labelMedium)
        }
        MediaStateBadge(badge, badgeModifier)
    }
}

/** The name, cut in the middle until it fits on [NAME_LINES] lines of the width it gets. */
@Composable
private fun FittedName(name: String) {
    val style = MaterialTheme.typography.bodyLarge
    val measurer = rememberTextMeasurer()
    SubcomposeLayout { constraints ->
        val width = constraints.maxWidth
        val shown = middleCut(name) { candidate ->
            val layout: TextLayoutResult =
                measurer.measure(candidate, style, constraints = Constraints(maxWidth = width))
            layout.lineCount <= NAME_LINES
        }
        val placeable =
            subcompose(Unit) {
                Text(shown, style = style, maxLines = NAME_LINES, overflow = TextOverflow.Ellipsis)
            }.single().measure(constraints)
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
}

/**
 * Shortens [name] by taking graphemes out of its middle until [fits] holds, joined with "…". The extension and the
 * [KEPT_BEFORE_EXTENSION] graphemes before it stay at the end. A name that fits is returned as it is; one with nothing
 * left to cut, as short as it gets.
 */
fun middleCut(name: String, fits: (String) -> Boolean): String {
    if (fits(name)) return name
    val graphemes = graphemesOf(name)
    val dot = name.lastIndexOf('.')
    val extensionLength = if (dot > 0) graphemesOf(name.substring(dot)).size else 0
    val kept = minOf(graphemes.size, extensionLength + KEPT_BEFORE_EXTENSION)
    val tail = graphemes.takeLast(kept).joinToString("")
    var head = graphemes.dropLast(kept)
    var shown = name
    do {
        head = head.dropLast(1)
        shown = head.joinToString("") + ELLIPSIS + tail
    } while (head.isNotEmpty() && !fits(shown))
    return shown
}

private fun graphemesOf(text: String): List<String> {
    val iterator = BreakIterator.getCharacterInstance()
    iterator.setText(text)
    val parts = mutableListOf<String>()
    var start = iterator.first()
    var end = iterator.next()
    while (end != BreakIterator.DONE) {
        parts += text.substring(start, end)
        start = end
        end = iterator.next()
    }
    return parts
}

package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.expressive.ZapIconButton
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.designsystem.motion.zapEffects
import com.xenostar.zapfast.core.designsystem.theme.contrastOutline

private val BannerShape = RoundedCornerShape(18.dp)
private val BannerHeight = 50.dp

/** What the banner says: its [label] ("PINNED · 1 OF 2"), the message's [text] on one line, and both as [spoken]. */
data class BannerWords(val label: String, val text: String, val spoken: String) {
    override fun toString(): String = "BannerWords"
}

/**
 * The pinned message over a chat (DESIGN ConvGroup, change 022). A tap goes to it ([goTo] says so to TalkBack);
 * [onExpand] opens the list of them all and is null with only one.
 */
@Composable
fun PinnedBanner(
    words: BannerWords,
    goTo: String,
    onClick: () -> Unit,
    expand: String,
    onExpand: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .contrastOutline(BannerShape)
            .clip(BannerShape)
            .background(colors.surfaceContainerHigh)
            .clickable(onClickLabel = goTo, onClick = onClick)
            .semantics { contentDescription = words.spoken }
            .heightIn(min = BannerHeight)
            .padding(start = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(ZapIcons.Keep.painter(), null, Modifier.size(20.dp), tint = colors.primary)
        Crossfade(words, Modifier.weight(1f).clearAndSetSemantics {}, zapEffects(), label = "pin") { shown ->
            Column(Modifier.padding(vertical = 6.dp)) {
                Text(shown.label, style = MaterialTheme.typography.labelSmall, color = colors.primary, maxLines = 1)
                Text(
                    shown.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (onExpand == null) {
            // The text keeps the same distance from the edge as the icon.
            Row(Modifier.size(2.dp)) {}
        } else {
            ZapIconButton(ZapIcons.ExpandMore, expand, onExpand, tint = colors.onSurfaceVariant)
        }
    }
}

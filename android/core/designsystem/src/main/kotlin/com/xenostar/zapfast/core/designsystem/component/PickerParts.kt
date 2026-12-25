package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.expressive.DIMMED_ALPHA
import com.xenostar.zapfast.core.designsystem.expressive.ZapIconButton
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.designsystem.theme.contrastOutline

private val ChosenAvatar = 56.dp
private val RowAvatar = 48.dp
private val Badge = 22.dp
private val BarShape = RoundedCornerShape(28.dp)
private val SendRadius = 16.dp

/** A chat picked to send to (DESIGN Forward): its avatar with a badge that takes it out again, [remove] in words. */
@Composable
fun ChosenChat(id: String, name: String, remove: String, onRemove: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier
            .width(72.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onRemove)
            .clearAndSetSemantics {
                contentDescription = remove
                role = Role.Button
                onClick {
                    onRemove()
                    true
                }
            }.padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box {
            ShapeAvatar(id, name, ChosenAvatar)
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .size(Badge)
                    .clip(CircleShape)
                    .background(colors.background)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceContainerHighest),
                contentAlignment = Alignment.Center
            ) { Icon(ZapIcons.Close.painter(), null, Modifier.size(12.dp), tint = colors.onSurface) }
        }
        Text(
            name,
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** A chat to pick (DESIGN Forward): one switch for TalkBack. Not [enabled], nothing can be picked yet. */
@Composable
fun PickRow(
    id: String,
    name: String,
    detail: String?,
    checked: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier
            .fillMaxWidth()
            .toggleable(checked, enabled = enabled, role = Role.Checkbox) { onToggle() }
            .heightIn(min = 68.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ShapeAvatar(id, name, RowAvatar)
        Column(Modifier.weight(1f)) {
            Text(
                name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            detail?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Checkbox(checked, onCheckedChange = null, enabled = enabled)
    }
}

/**
 * The floating bar over a picker (DESIGN Forward): who it goes to, what, and [send]. [dimmed], the button still takes
 * the tap, so the caller can say why nothing is sent.
 */
@Suppress("LongParameterList")
@Composable
fun SendBar(
    names: String,
    detail: String,
    send: String,
    dimmed: Boolean,
    onSend: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .shadow(6.dp, BarShape)
            .contrastOutline(BarShape)
            .clip(BarShape)
            .background(colors.surfaceContainerHigh)
            .padding(start = 20.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                names,
                style = MaterialTheme.typography.titleSmall,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(detail, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        ZapIconButton(
            ZapIcons.Send,
            send,
            onSend,
            Modifier.size(ChosenAvatar),
            tint = if (dimmed) colors.onPrimary.copy(alpha = DIMMED_ALPHA) else colors.onPrimary,
            container = if (dimmed) colors.primary.copy(alpha = DIMMED_ALPHA) else colors.primary,
            rest = SendRadius,
            filledIcon = true
        )
    }
}

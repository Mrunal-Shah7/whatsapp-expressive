package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.expressive.ZapButton
import com.xenostar.zapfast.core.designsystem.expressive.ZapButtonStyle
import com.xenostar.zapfast.core.designsystem.expressive.ZapContainedLoadingIndicator
import com.xenostar.zapfast.core.designsystem.generated.ZapIcon
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.designsystem.shape.BubblePosition
import com.xenostar.zapfast.core.designsystem.shape.bubbleShape
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.designsystem.theme.contrastOutline

private val ChipRadius = 12.dp
private const val SYSTEM_MAX_WIDTH = 0.85f
private val DotSize = 8.dp
private const val DOT_PERIOD_MILLIS = 1_200
private val DotAlphas = listOf(0.9f, 0.6f, 0.3f)

/** The date pill (DESIGN §6): `surfaceContainerHigh`, radius 12, padding 4×12, `labelMedium`. */
@Composable
fun DatePill(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier
            .contrastOutline(RoundedCornerShape(ChipRadius))
            .clip(RoundedCornerShape(ChipRadius))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** The system chip (DESIGN §6): `surfaceContainer`, radius 12, padding 6×14, `bodySmall`, at most 85 % wide. */
@Composable
fun SystemChip(text: String, modifier: Modifier = Modifier, icon: ZapIcon? = null, iconTint: Color? = null) {
    val window = LocalWindowInfo.current.containerSize.width
    val maxWidth = with(LocalDensity.current) { (window * SYSTEM_MAX_WIDTH).toDp() }
    Row(
        modifier
            .widthIn(max = maxWidth)
            .contrastOutline(RoundedCornerShape(ChipRadius))
            .clip(RoundedCornerShape(ChipRadius))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                icon.painter(),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = iconTint ?: MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

/** The unread divider: a full-width band with the count of unread messages under it. */
@Composable
fun UnreadDivider(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            text,
            Modifier
                .contrastOutline(RoundedCornerShape(ChipRadius))
                .clip(RoundedCornerShape(ChipRadius))
                .background(MaterialTheme.colorScheme.secondaryContainer)
                .padding(horizontal = 12.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer
        )
    }
}

/**
 * The typing bubble (DESIGN §5.2 ConvGroup): three 8 dp dots at stepped opacity in an incoming bubble's colour, the
 * steps moving along while motion is on; still under reduced motion. [avatar] goes before it in a group.
 */
@Composable
fun TypingBubble(modifier: Modifier = Modifier, avatar: (@Composable () -> Unit)? = null) {
    val reduced = ZapTheme.state.reduceMotion
    val phase = remember { Animatable(0f) }
    LaunchedEffect(reduced) {
        if (reduced) {
            phase.snapTo(0f)
            return@LaunchedEffect
        }
        while (true) {
            phase.snapTo(0f)
            phase.animateTo(DotAlphas.size.toFloat(), tween(DOT_PERIOD_MILLIS, easing = LinearEasing))
        }
    }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
        avatar?.invoke()
        Row(
            Modifier
                .contrastOutline(bubbleShape(BubblePosition.Single, outgoing = false))
                .clip(bubbleShape(BubblePosition.Single, outgoing = false))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val step = phase.value.toInt()
            DotAlphas.indices.forEach { index ->
                Box(
                    Modifier
                        .size(DotSize)
                        .alpha(DotAlphas[(index + DotAlphas.size - step % DotAlphas.size) % DotAlphas.size])
                        .background(MaterialTheme.colorScheme.onSurfaceVariant, CircleShape)
                )
            }
        }
    }
}

/**
 * The row at the top of a conversation's history (spec 016, "History paging"): a loading indicator and its words,
 * or words with an optional action ("Try again").
 */
@Composable
fun HistoryRow(
    text: String,
    modifier: Modifier = Modifier,
    loading: Boolean = false,
    action: String? = null,
    onAction: () -> Unit = {}
) {
    Row(
        modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (loading) ZapContainedLoadingIndicator(Modifier.size(24.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (action != null) ZapButton(onAction, style = ZapButtonStyle.Text) { Text(action) }
    }
}

private val QuoteRadius = 12.dp
internal const val QUOTE_DARK_ALPHA = 0.14f
internal const val QUOTE_LIGHT_ALPHA = 0.55f
private const val QUOTE_LINES = 2

/** The quote block's overlay, which the link card shares (change 018). */
@Composable
internal fun quoteOverlay(): Color =
    if (ZapTheme.state.dark) Color.Black.copy(alpha = QUOTE_DARK_ALPHA) else Color.White.copy(alpha = QUOTE_LIGHT_ALPHA)

/**
 * The quote block inside a bubble (DESIGN §8): inner radius 12, a black 14 % overlay in dark themes and a white 55 %
 * one in light themes, the quoted sender's [name] in [nameColor] (`primary` by default), then one or two lines of
 * [text] after the kind's [icon].
 */
@Composable
fun QuoteBlock(
    name: String,
    text: String,
    modifier: Modifier = Modifier,
    icon: ZapIcon? = null,
    nameColor: Color? = null,
    onClick: (() -> Unit)? = null
) {
    val overlay = quoteOverlay()
    androidx.compose.foundation.layout.Column(
        modifier
            .clip(RoundedCornerShape(QuoteRadius))
            .background(overlay)
            .then(onClick?.let { Modifier.clickable(onClick = it) } ?: Modifier)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            name,
            style = MaterialTheme.typography.labelLarge,
            color = nameColor ?: MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon.painter(), null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = QUOTE_LINES,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
        }
    }
}

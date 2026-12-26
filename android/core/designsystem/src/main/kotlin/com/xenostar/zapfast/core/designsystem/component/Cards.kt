package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.expressive.ZapButton
import com.xenostar.zapfast.core.designsystem.expressive.ZapButtonStyle
import com.xenostar.zapfast.core.designsystem.expressive.ZapContainedLoadingIndicator
import com.xenostar.zapfast.core.designsystem.generated.ZapIcon
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.designsystem.motion.ZapSpeed
import com.xenostar.zapfast.core.designsystem.motion.zapSpatial
import com.xenostar.zapfast.core.designsystem.shape.HeroShape
import com.xenostar.zapfast.core.designsystem.shape.toShape
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.designsystem.theme.contrastBorder
import kotlinx.coroutines.launch

private val BannerRadius = 16.dp
private val BannerIcon = 24.dp
private val CardHeight = 72.dp
private val CardRadius = 24.dp
private val PillRadius = 12.dp
private val PillRing = 2.dp
private const val POP_FROM = 0.6f
private const val FULLY_ROUND = 50

/**
 * The connection banner (DESIGN §8, ChatsEmpty): `tertiaryContainer`, the caller's icon or a loading indicator and the
 * caller's text. Slides in from under the app bar and out again; appears at once under reduced motion.
 */
@Composable
fun ConnectionBanner(
    visible: Boolean,
    text: String,
    modifier: Modifier = Modifier,
    icon: ZapIcon? = null,
    loading: Boolean = false
) {
    val instant = ZapTheme.state.reduceMotion
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = if (instant) EnterTransition.None else slideInVertically(zapSpatial()) + expandVertically(zapSpatial()),
        exit = if (instant) ExitTransition.None else slideOutVertically(zapSpatial()) + shrinkVertically(zapSpatial())
    ) {
        Surface(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(BannerRadius),
            color = MaterialTheme.colorScheme.tertiaryContainer,
            border = contrastBorder()
        ) {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when {
                    loading -> ZapContainedLoadingIndicator(Modifier.size(BannerIcon))
                    icon != null -> Icon(icon.painter(), contentDescription = null, Modifier.size(BannerIcon))
                }
                Text(text, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/**
 * The floating ongoing card (DESIGN §8): the active call or the voice-note mini player, placed by the caller above the
 * nav bar. Fixed height; title and subtitle stay on one line.
 */
@Composable
fun FloatingOngoingCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    leading: @Composable () -> Unit = {},
    trailing: @Composable RowScope.() -> Unit = {}
) {
    Surface(
        modifier.fillMaxWidth().height(CardHeight),
        shape = RoundedCornerShape(CardRadius),
        color = MaterialTheme.colorScheme.primaryContainer,
        border = contrastBorder()
    ) {
        Row(
            Modifier.padding(start = 12.dp, end = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            leading()
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            trailing()
        }
    }
}

/**
 * The reaction pill (DESIGN §6): the emoji and count text the caller gives, on `surfaceContainerHighest` with a ring in
 * the colour behind it. It pops from 60 % (DESIGN §7) each time [pops] rises, and as it appears with [pops] above 0; a
 * change during a pop neither restarts nor stops it (change 025).
 */
@Composable
fun ReactionPill(
    emoji: List<String>,
    countText: String,
    modifier: Modifier = Modifier,
    ringColor: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
    pops: Int = 0,
    onClick: (() -> Unit)? = null
) {
    val reduce = ZapTheme.state.reduceMotion
    val scale = remember { Animatable(if (pops > 0 && !reduce) POP_FROM else 1f) }
    val spec = zapSpatial<Float>(ZapSpeed.Fast)
    // The pop's own scope: the next change ends the effect, not the pop.
    val scope = rememberCoroutineScope()
    var popped by remember { mutableIntStateOf(0) }
    LaunchedEffect(pops, reduce) {
        val rose = pops > popped
        popped = pops
        if (reduce) {
            scale.snapTo(1f)
        } else if (rose && !scale.isRunning) {
            scope.launch {
                scale.snapTo(POP_FROM)
                scale.animateTo(1f, spec)
            }
        }
    }
    val shape = RoundedCornerShape(PillRadius)
    Row(
        modifier
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
            .border(PillRing, ringColor, shape)
            .padding(PillRing)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest, shape)
            .then(onClick?.let { Modifier.clip(shape).clickable(onClick = it) } ?: Modifier)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(emoji.joinToString(""), style = MaterialTheme.typography.labelMedium)
        Text(countText, style = MaterialTheme.typography.labelMedium)
    }
}

/**
 * The empty state (DESIGN §8, ChatsEmpty): a cluster of hero shapes around the icon, a title, a line, and an optional
 * tonal button. The texts are the caller's.
 */
@Composable
fun EmptyState(
    icon: ZapIcon,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: () -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier.fillMaxWidth().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(Modifier.size(200.dp, 170.dp)) {
            Box(
                Modifier
                    .size(56.dp, 28.dp)
                    .align(Alignment.TopEnd)
                    .background(colors.primaryContainer, RoundedCornerShape(FULLY_ROUND))
            )
            Box(
                Modifier
                    .size(128.dp)
                    .align(Alignment.Center)
                    .background(colors.primaryContainer, HeroShape.SoftBurst.toShape()),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon.painter(), contentDescription = null, Modifier.size(48.dp), tint = colors.onPrimaryContainer)
            }
            Box(
                Modifier
                    .size(44.dp)
                    .align(Alignment.BottomStart)
                    .background(colors.tertiaryContainer, HeroShape.Cookie9.toShape())
            )
        }
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null) {
            ZapButton(onAction, Modifier.padding(top = 8.dp), style = ZapButtonStyle.Tonal) { Text(actionLabel) }
        }
    }
}

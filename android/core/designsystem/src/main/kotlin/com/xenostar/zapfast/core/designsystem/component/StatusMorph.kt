package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import com.xenostar.zapfast.core.designsystem.expressive.ZapContainedLoadingIndicator
import com.xenostar.zapfast.core.designsystem.generated.ZapIcon
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.designsystem.motion.ZapSpeed
import com.xenostar.zapfast.core.designsystem.motion.zapEffects
import com.xenostar.zapfast.core.designsystem.shape.CirclePolygon
import com.xenostar.zapfast.core.designsystem.shape.HeroShape
import com.xenostar.zapfast.core.designsystem.shape.MorphShape
import com.xenostar.zapfast.core.designsystem.shape.polygon
import com.xenostar.zapfast.core.designsystem.shape.rememberMorphProgress

private const val ICON_RATIO = 0.55f

/** What a status indicator shows (change 007: the link screen's status card). */
sealed interface ZapStatus {
    /** Work under way: the contained loading indicator. */
    data object Loading : ZapStatus

    /** A steady state: [icon] in a circle, tinted [tint]. */
    data class Icon(val icon: ZapIcon, val tint: Color) : ZapStatus

    /** Finished: the circle morphs into a Cookie9 in `primary`, and a check scales in. */
    data object Done : ZapStatus
}

/**
 * A status at [size]: loading, an icon, or done (DESIGN §8). Turning [ZapStatus.Done] morphs the container from a
 * circle to the Cookie9 hero shape on the spatial spring; under reduced motion it appears at once.
 */
@Composable
fun ZapStatusIndicator(status: ZapStatus, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    when (status) {
        ZapStatus.Loading -> ZapContainedLoadingIndicator(modifier.size(size))

        is ZapStatus.Icon ->
            Box(
                modifier
                    .size(size)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(status.icon.painter(), null, Modifier.size(size * ICON_RATIO), tint = status.tint)
            }

        ZapStatus.Done -> {
            // Composed first as a circle, then turned, so the morph plays when Done replaces another status.
            var arrived by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { arrived = true }
            MorphBadge(
                done = arrived,
                from = null,
                icon = null,
                restColor = MaterialTheme.colorScheme.primary,
                size = size,
                modifier = modifier
            )
        }
    }
}

/**
 * A permission card's badge (DESIGN, Permissions screen): [icon] on `tertiaryContainer` in [shape]; once [granted]
 * it morphs to a Cookie9 in `primary` with a check, on the spatial spring (at once under reduced motion).
 */
@Composable
fun ZapGrantBadge(granted: Boolean, shape: HeroShape, icon: ZapIcon, modifier: Modifier = Modifier, size: Dp = 48.dp) {
    MorphBadge(
        done = granted,
        from = shape,
        icon = icon,
        restColor = MaterialTheme.colorScheme.tertiaryContainer,
        size = size,
        modifier = modifier
    )
}

/** A badge morphing from [from] (a circle when null) to a Cookie9 with a check as [done] turns true. */
@Composable
private fun MorphBadge(
    done: Boolean,
    from: HeroShape?,
    icon: ZapIcon?,
    restColor: Color,
    size: Dp,
    modifier: Modifier
) {
    val progress by rememberMorphProgress(done, ZapSpeed.Slow)
    val morph = remember(from) { Morph(from?.polygon() ?: CirclePolygon, HeroShape.Cookie9.polygon()) }
    val scheme = MaterialTheme.colorScheme
    val target = if (done) scheme.primary else restColor
    val container by animateColorAsState(target, zapEffects(ZapSpeed.Slow), label = "badge")
    val content = if (done) scheme.onPrimary else scheme.onTertiaryContainer
    Box(
        modifier
            .size(size)
            .semantics { this[ZapMorphProgressKey] = progress }
            .graphicsLayer {
                this.shape = MorphShape(morph, progress)
                clip = true
            }.background(container),
        contentAlignment = Alignment.Center
    ) {
        when {
            done ->
                Icon(
                    ZapIcons.Check.painter(),
                    null,
                    Modifier
                        .size(size * ICON_RATIO)
                        .graphicsLayer {
                            scaleX = progress
                            scaleY = progress
                        },
                    tint = content
                )

            icon != null -> Icon(icon.painter(), null, Modifier.size(size * ICON_RATIO), tint = content)
        }
    }
}

package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.designsystem.motion.ZapSpeed
import com.xenostar.zapfast.core.designsystem.motion.rememberZapBreathing
import com.xenostar.zapfast.core.designsystem.motion.rememberZapRotation
import com.xenostar.zapfast.core.designsystem.shape.heroShapeFor
import com.xenostar.zapfast.core.designsystem.shape.rememberHeroPress
import com.xenostar.zapfast.core.designsystem.shape.rememberMorphProgress
import com.xenostar.zapfast.core.designsystem.type.withAxes

/** For tests: the hero's morph progress (0 = its shape, 1 = a circle) and its rotation in degrees. */
internal val ZapMorphProgressKey = SemanticsPropertyKey<Float>("ZapMorphProgress")
internal val ZapRotationKey = SemanticsPropertyKey<Float>("ZapRotation")

private const val ROTATION_MILLIS = 40_000
private const val INITIALS_RATIO = 0.38f

/** Smaller in hero shapes, whose waists (Cookie4, Clover) are narrower than a circle (plan 005). */
private const val HERO_INITIALS_RATIO = 0.3f
private const val ICON_RATIO = 0.5f
private const val INITIALS_WEIGHT = 600

/**
 * A chat's avatar (DESIGN §3.1, §5.3, §6): a circle in lists, or the chat's hero shape in headers, at [size]. Shows
 * [image], else the initials of [name] on the chat's tone, else the `person` icon. A hero morphs to a circle while
 * pressed and can rotate or breathe.
 */
@Composable
fun ShapeAvatar(
    chatId: String,
    name: String,
    size: Dp,
    modifier: Modifier = Modifier,
    image: Painter? = null,
    hero: Boolean = false,
    motion: AvatarMotion = AvatarMotion.None
) {
    val (container, onContainer) = toneFor(chatId)
    // Only a hero morphs: a list avatar skips building the morph, which is costly for each row scrolled into view.
    val press = rememberHeroPress(if (hero) heroShapeFor(chatId) else null)
    val progress by rememberMorphProgress(press.pressed, ZapSpeed.Slow)
    val shape = press.at(progress)
    val rotation = if (hero && motion == AvatarMotion.Rotate) rememberZapRotation(ROTATION_MILLIS).value else 0f
    val breath = if (hero && motion == AvatarMotion.Breathe) rememberZapBreathing().value else 1f
    val initials = remember(name) { initialsOf(name) }
    val fontScale = LocalDensity.current.fontScale
    val base = MaterialTheme.typography.titleMedium
    // Built once per size, not on every composition of every row.
    val initialsStyle =
        remember(base, hero, size, fontScale) {
            base
                .withAxes(INITIALS_WEIGHT)
                .copy(
                    fontSize = ((if (hero) HERO_INITIALS_RATIO else INITIALS_RATIO) * size.value / fontScale).sp,
                    // A line that grew with the font scale would push them out of a small avatar.
                    lineHeight = (base.lineHeight.value / fontScale).sp
                )
        }

    Box(
        modifier
            .size(size)
            .semantics {
                this[ZapMorphProgressKey] = progress
                this[ZapRotationKey] = rotation
            }.graphicsLayer {
                rotationZ = rotation
                scaleX = breath
                scaleY = breath
                this.shape = shape
                clip = true
            }.background(container)
            .then(press.modifier),
        contentAlignment = Alignment.Center
    ) {
        // The content stays upright while the shape turns.
        Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = -rotation }, contentAlignment = Alignment.Center) {
            when {
                image != null -> Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)

                initials != null ->
                    Text(
                        initials,
                        color = onContainer,
                        // Fixed against font scale: the avatar does not grow with it.
                        style = initialsStyle
                    )

                else -> Icon(ZapIcons.Person.painter(), null, Modifier.size(size * ICON_RATIO), tint = onContainer)
            }
        }
    }
}

/** DESIGN §3.1's six avatar tones (tn1–tn6), chosen by the chat ID. */
@Composable
private fun toneFor(chatId: String): Pair<Color, Color> {
    val c = MaterialTheme.colorScheme
    val tones =
        listOf(
            c.primaryContainer to c.onPrimaryContainer,
            c.secondaryContainer to c.onSecondaryContainer,
            c.tertiaryContainer to c.onTertiaryContainer,
            c.surfaceContainerHighest to c.onSurface,
            c.primary to c.onPrimary,
            c.tertiary to c.surface
        )
    return tones[Math.floorMod(chatId.hashCode(), tones.size)]
}

/**
 * Initials (spec 005, question 4): the first letter of the first and the last word that start with a letter,
 * upper-cased; one letter for one such word; null when there is none.
 */
internal fun initialsOf(name: String): String? {
    val words = name.trim().split(Regex("""\s+""")).filter { it.isNotEmpty() && Character.isLetter(it.codePointAt(0)) }
    if (words.isEmpty()) return null
    fun first(word: String) = String(Character.toChars(word.codePointAt(0))).uppercase()
    return if (words.size == 1) first(words.single()) else first(words.first()) + first(words.last())
}

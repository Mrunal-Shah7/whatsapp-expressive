package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import com.xenostar.zapfast.core.designsystem.motion.ZapSpeed
import com.xenostar.zapfast.core.designsystem.shape.HeroShape
import com.xenostar.zapfast.core.designsystem.shape.rememberHeroPress
import com.xenostar.zapfast.core.designsystem.shape.rememberMorphProgress
import com.xenostar.zapfast.core.designsystem.shape.toShape
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme

/**
 * The large shape of a screen (DESIGN §7, change 027), which turns into a circle while a finger is on it. It has no
 * action, no haptic and no words. Under reduced motion it stays as it is.
 */
@Composable
fun ZapHero(shape: HeroShape, color: Color, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val press = rememberHeroPress(shape)
    val still = ZapTheme.state.reduceMotion
    val morphed by rememberMorphProgress(press.pressed && !still, ZapSpeed.Slow)
    val progress = if (still) 0f else morphed
    Box(
        modifier
            .semantics { this[ZapMorphProgressKey] = progress }
            .then(press.modifier)
            .background(color, if (progress == 0f) shape.toShape() else press.at(progress)),
        contentAlignment = Alignment.Center,
        content = content
    )
}

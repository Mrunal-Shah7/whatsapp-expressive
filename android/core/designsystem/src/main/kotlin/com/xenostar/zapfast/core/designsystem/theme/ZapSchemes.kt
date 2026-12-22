package com.xenostar.zapfast.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf

/** The two schemes beside the current one (change 024). */
internal class ZapSchemes(val standard: ColorScheme, val onBlack: ColorScheme)

internal val LocalZapSchemes = staticCompositionLocalOf<ZapSchemes?> { null }

/**
 * An own bubble's colours (DESIGN §3.5): the scheme at standard contrast, whatever the phone's setting. Material's
 * raised `primaryContainer` moves towards the accents drawn on it, until links and ticks vanish.
 */
@Composable
internal fun OwnBubbleColors(content: @Composable () -> Unit) =
    WithScheme(LocalZapSchemes.current?.standard ?: MaterialTheme.colorScheme, content)

/** Colours for what is drawn on black or on the dark patch over a picture (DESIGN §3.4): the dark theme's, always. */
@Composable
fun OnBlackColors(content: @Composable () -> Unit) =
    WithScheme(LocalZapSchemes.current?.onBlack ?: MaterialTheme.colorScheme, content)

/**
 * Changes the colours and nothing else: `MaterialTheme` would also reset the text style. Nothing is nested when the
 * colours are already right, which is every bubble at standard contrast: a theme per bubble cost frames while scrolling
 * (change 024). What the content remembers is lost when that turns, but Android rebuilds the screen then anyway.
 */
@Composable
private fun WithScheme(scheme: ColorScheme, content: @Composable () -> Unit) {
    if (scheme === MaterialTheme.colorScheme) return content()
    val text = LocalTextStyle.current
    MaterialTheme(
        colorScheme = scheme,
        motionScheme = MaterialTheme.motionScheme,
        shapes = MaterialTheme.shapes,
        typography = MaterialTheme.typography
    ) {
        CompositionLocalProvider(LocalTextStyle provides text, content = content)
    }
}

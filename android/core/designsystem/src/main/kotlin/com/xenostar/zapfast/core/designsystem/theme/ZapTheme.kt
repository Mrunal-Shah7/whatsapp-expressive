package com.xenostar.zapfast.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import com.xenostar.zapfast.core.designsystem.motion.rememberReduceMotion
import com.xenostar.zapfast.core.designsystem.shape.ZapShapes
import com.xenostar.zapfast.core.designsystem.type.ZapTypography

/** What the theme tells its content (spec 005): components never ask the phone for these themselves. */
data class ZapThemeState(
    val dark: Boolean,
    val amoled: Boolean,
    val reduceMotion: Boolean,
    /** The phone's contrast setting is above standard: floating surfaces get a line (DESIGN §3.5). */
    val raisedContrast: Boolean = false
)

val LocalZapThemeState = staticCompositionLocalOf { ZapThemeState(dark = false, amoled = false, reduceMotion = false) }

/**
 * ZapFast's theme (TRD §8.1): its own vivid colours from the phone's accent at the phone's contrast, AMOLED black,
 * Roboto Flex, the shape scale, expressive motion.
 */
@Composable
fun ZapTheme(
    prefs: ThemePrefs = ThemePrefs(),
    source: SchemeSource = SchemeSource.Wallpaper,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    // Read each time, not remembered: a new accent is picked up whenever the theme recomposes.
    val accent = phoneAccent(context)
    val contrast = rememberPhoneContrast()
    val resolved =
        remember(prefs, systemDark, source, accent, contrast) {
            zapScheme(prefs, systemDark, source, accent, contrast)
        }
    val reduceMotion = rememberReduceMotion()
    ZapSystemBars(resolved.dark)
    CompositionLocalProvider(
        LocalZapThemeState provides ZapThemeState(resolved.dark, resolved.amoled, reduceMotion, resolved.raised),
        LocalZapSchemes provides ZapSchemes(resolved.standard, resolved.onBlack)
    ) {
        MaterialExpressiveTheme(
            colorScheme = resolved.scheme,
            motionScheme = if (reduceMotion) MotionScheme.standard() else MotionScheme.expressive(),
            shapes = ZapShapes,
            typography = ZapTypography
        ) {
            // Text and icons without a colour of their own take `onSurface`, on screens with no `Surface` too;
            // Compose's default is black, which drew the conversation's chat name near-black on dark (TR-046).
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface, content = content)
        }
    }
}

/** Reads what [ZapTheme] provides. */
object ZapTheme {
    val state: ZapThemeState
        @Composable get() = LocalZapThemeState.current
}

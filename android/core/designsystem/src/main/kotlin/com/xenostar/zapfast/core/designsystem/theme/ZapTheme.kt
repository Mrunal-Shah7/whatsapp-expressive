package com.xenostar.zapfast.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import com.xenostar.zapfast.core.designsystem.motion.rememberReduceMotion
import com.xenostar.zapfast.core.designsystem.shape.ZapShapes
import com.xenostar.zapfast.core.designsystem.type.ZapTypography

/** What the theme tells its content (spec 005): components never ask the phone for these themselves. */
data class ZapThemeState(val dark: Boolean, val amoled: Boolean, val reduceMotion: Boolean)

val LocalZapThemeState = staticCompositionLocalOf { ZapThemeState(dark = false, amoled = false, reduceMotion = false) }

/** ZapFast's theme (TRD §8.1): wallpaper colours, AMOLED black, Roboto Flex, the shape scale, expressive motion. */
@Composable
fun ZapTheme(
    prefs: ThemePrefs = ThemePrefs(),
    source: SchemeSource = SchemeSource.Wallpaper,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val resolved =
        remember(prefs, systemDark, source, context) {
            zapScheme(prefs, systemDark, source) { dark ->
                if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }
        }
    val reduceMotion = rememberReduceMotion()
    ZapSystemBars(resolved.dark)
    CompositionLocalProvider(
        LocalZapThemeState provides ZapThemeState(resolved.dark, resolved.amoled, reduceMotion)
    ) {
        MaterialExpressiveTheme(
            colorScheme = resolved.scheme,
            motionScheme = if (reduceMotion) MotionScheme.standard() else MotionScheme.expressive(),
            shapes = ZapShapes,
            typography = ZapTypography,
            content = content
        )
    }
}

/** Reads what [ZapTheme] provides. */
object ZapTheme {
    val state: ZapThemeState
        @Composable get() = LocalZapThemeState.current
}

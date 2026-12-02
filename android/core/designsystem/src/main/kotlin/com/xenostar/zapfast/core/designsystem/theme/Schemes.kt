package com.xenostar.zapfast.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import com.xenostar.zapfast.core.designsystem.generated.FallbackDark
import com.xenostar.zapfast.core.designsystem.generated.FallbackLight

/** DESIGN §3.2's AMOLED surfaces. */
internal object AmoledSurfaces {
    val Black = Color(0xFF000000)
    val ContainerLow = Color(0xFF0A0A0A)
    val Container = Color(0xFF121212)
    val ContainerHigh = Color(0xFF1A1A1A)
    val ContainerHighest = Color(0xFF232323)
}

/** Light or dark (spec 005, "Light or dark"): System follows the phone; Light and Dark ignore it. */
internal fun resolveDark(mode: ThemeMode, systemDark: Boolean): Boolean = when (mode) {
    ThemeMode.System -> systemDark
    ThemeMode.Light -> false
    ThemeMode.Dark -> true
}

/**
 * The scheme before AMOLED: the preview scheme, or the wallpaper's from [dynamic]. If [dynamic] throws (a ROM without
 * dynamic colour), the fallback scheme from seed #00A884 (PRD D-16, DESIGN §3.2).
 */
// Any failure of the system call means "no wallpaper colours here"; the fallback is the whole answer to it.
@Suppress("TooGenericExceptionCaught", "SwallowedException")
internal fun baseScheme(dark: Boolean, source: SchemeSource, dynamic: (Boolean) -> ColorScheme): ColorScheme =
    when (source) {
        SchemeSource.Preview -> if (dark) ZapPreviewSchemeDark else ZapPreviewSchemeLight

        SchemeSource.Wallpaper ->
            try {
                dynamic(dark)
            } catch (e: Exception) {
                if (dark) FallbackDark else FallbackLight
            }
    }

/**
 * AMOLED black (PRD D-19, DESIGN §3.2): the seven surface roles of §3.2, and `surfaceDim` with `surface` (owner,
 * 2026-12-02). Every other role keeps the base scheme's value.
 */
internal fun ColorScheme.toAmoled(): ColorScheme = copy(
    background = AmoledSurfaces.Black,
    surface = AmoledSurfaces.Black,
    surfaceContainerLowest = AmoledSurfaces.Black,
    surfaceDim = AmoledSurfaces.Black,
    surfaceContainerLow = AmoledSurfaces.ContainerLow,
    surfaceContainer = AmoledSurfaces.Container,
    surfaceContainerHigh = AmoledSurfaces.ContainerHigh,
    surfaceContainerHighest = AmoledSurfaces.ContainerHighest
)

/** The scheme the theme draws with, and whether it is dark. */
internal data class ResolvedScheme(val scheme: ColorScheme, val dark: Boolean, val amoled: Boolean)

internal fun zapScheme(
    prefs: ThemePrefs,
    systemDark: Boolean,
    source: SchemeSource,
    dynamic: (Boolean) -> ColorScheme
): ResolvedScheme {
    val dark = resolveDark(prefs.mode, systemDark)
    val base = baseScheme(dark, source, dynamic)
    val amoled = dark && prefs.amoled
    return ResolvedScheme(if (amoled) base.toAmoled() else base, dark, amoled)
}

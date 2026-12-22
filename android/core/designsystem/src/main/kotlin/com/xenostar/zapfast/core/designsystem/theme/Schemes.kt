package com.xenostar.zapfast.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color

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

/**
 * What the theme draws with: the [scheme], the same at [standard] contrast (own bubbles, DESIGN §3.5), the dark one for
 * accents [onBlack] (DESIGN §3.4), and whether contrast is [raised].
 */
internal data class ResolvedScheme(
    val scheme: ColorScheme,
    val standard: ColorScheme,
    val onBlack: ColorScheme,
    val dark: Boolean,
    val amoled: Boolean,
    val raised: Boolean
)

/** Works out every scheme for [source]; only [SchemeSource.Wallpaper] looks at the phone's accent and contrast. */
internal fun zapScheme(
    prefs: ThemePrefs,
    systemDark: Boolean,
    source: SchemeSource,
    phoneAccent: Int?,
    phoneContrast: Double
): ResolvedScheme {
    val dark = resolveDark(prefs.mode, systemDark)
    val contrast =
        when (source) {
            SchemeSource.Wallpaper -> phoneContrast
            SchemeSource.Preview -> 0.0
            is SchemeSource.Fixed -> source.contrast
        }

    fun build(dark: Boolean, contrast: Double): ColorScheme {
        val plain =
            when (source) {
                SchemeSource.Wallpaper -> vividScheme(phoneAccent, dark, contrast)
                SchemeSource.Preview -> if (dark) ZapPreviewSchemeDark else ZapPreviewSchemeLight
                is SchemeSource.Fixed -> vividScheme(source.accent, dark, contrast)
            }
        return if (dark && prefs.amoled) plain.toAmoled() else plain
    }

    val scheme = build(dark, contrast)
    return ResolvedScheme(
        scheme = scheme,
        standard = if (contrast == 0.0) scheme else build(dark, 0.0),
        onBlack = if (dark) scheme else build(true, contrast),
        dark = dark,
        amoled = dark && prefs.amoled,
        raised = contrast > 0
    )
}

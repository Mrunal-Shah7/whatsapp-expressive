package com.xenostar.zapfast.core.designsystem.theme

import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.dynamiccolor.DynamicScheme
import com.materialkolor.dynamiccolor.Variant
import com.materialkolor.hct.Hct
import com.materialkolor.palettes.TonalPalette
import com.materialkolor.scheme.SchemeVibrant

/** ZapFast's green, the accent where the phone publishes none (PRD D-16). */
internal const val ZAPFAST_GREEN = 0xFF00A884.toInt()

/**
 * An accent with less colour than this counts as grey: a phone set to greyscale publishes about 2, an almost grey beige
 * 3.5, a pale pink 5.2 (plan 024).
 */
private const val GREY_BELOW = 5.0

/**
 * The accent of the phone's "Wallpaper & style" at its middle tone, as Android publishes it to apps, or null where it
 * publishes none.
 */
internal fun phoneAccent(context: Context): Int? =
    runCatching { context.getColor(android.R.color.system_accent1_500) }.getOrNull()

/**
 * DESIGN §3.2's scheme: Material's Vibrant style in its 2021 form from [accent] (an ARGB colour; null is ZapFast's
 * green), at [contrast] 0 (standard) to 1 (high). An accent with practically no colour gives the same scheme with the
 * colour taken out; Material's own grey style would hide links and ticks in own bubbles (spec 024).
 */
internal fun vividScheme(accent: Int?, dark: Boolean, contrast: Double): ColorScheme {
    val source = Hct.fromInt(accent ?: ZAPFAST_GREEN)
    val spec = ColorSpec.SpecVersion.SPEC_2021
    val phone = DynamicScheme.Platform.PHONE
    if (source.chroma >= GREY_BELOW) return SchemeVibrant(source, dark, contrast, spec, phone).toColorScheme()
    val grey = TonalPalette.fromHueAndChroma(source.hue, 0.0)
    // The error palette keeps its default: errors stay red.
    return DynamicScheme(source, Variant.VIBRANT, dark, contrast, phone, spec, grey, grey, grey, grey, grey)
        .toColorScheme()
}

/** Every role by name through the full constructor, so a forgotten one does not compile. */
private fun DynamicScheme.toColorScheme() = ColorScheme(
    primary = Color(primary),
    onPrimary = Color(onPrimary),
    primaryContainer = Color(primaryContainer),
    onPrimaryContainer = Color(onPrimaryContainer),
    inversePrimary = Color(inversePrimary),
    secondary = Color(secondary),
    onSecondary = Color(onSecondary),
    secondaryContainer = Color(secondaryContainer),
    onSecondaryContainer = Color(onSecondaryContainer),
    tertiary = Color(tertiary),
    onTertiary = Color(onTertiary),
    tertiaryContainer = Color(tertiaryContainer),
    onTertiaryContainer = Color(onTertiaryContainer),
    background = Color(background),
    onBackground = Color(onBackground),
    surface = Color(surface),
    onSurface = Color(onSurface),
    surfaceVariant = Color(surfaceVariant),
    onSurfaceVariant = Color(onSurfaceVariant),
    surfaceTint = Color(surfaceTint),
    inverseSurface = Color(inverseSurface),
    inverseOnSurface = Color(inverseOnSurface),
    error = Color(error),
    onError = Color(onError),
    errorContainer = Color(errorContainer),
    onErrorContainer = Color(onErrorContainer),
    outline = Color(outline),
    outlineVariant = Color(outlineVariant),
    scrim = Color(scrim),
    surfaceBright = Color(surfaceBright),
    surfaceDim = Color(surfaceDim),
    surfaceContainer = Color(surfaceContainer),
    surfaceContainerHigh = Color(surfaceContainerHigh),
    surfaceContainerHighest = Color(surfaceContainerHighest),
    surfaceContainerLow = Color(surfaceContainerLow),
    surfaceContainerLowest = Color(surfaceContainerLowest),
    primaryFixed = Color(primaryFixed),
    primaryFixedDim = Color(primaryFixedDim),
    onPrimaryFixed = Color(onPrimaryFixed),
    onPrimaryFixedVariant = Color(onPrimaryFixedVariant),
    secondaryFixed = Color(secondaryFixed),
    secondaryFixedDim = Color(secondaryFixedDim),
    onSecondaryFixed = Color(onSecondaryFixed),
    onSecondaryFixedVariant = Color(onSecondaryFixedVariant),
    tertiaryFixed = Color(tertiaryFixed),
    tertiaryFixedDim = Color(tertiaryFixedDim),
    onTertiaryFixed = Color(onTertiaryFixed),
    onTertiaryFixedVariant = Color(onTertiaryFixedVariant)
)

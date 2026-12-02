package com.xenostar.zapfast.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import com.xenostar.zapfast.core.designsystem.generated.PreviewGeneratedDark
import com.xenostar.zapfast.core.designsystem.generated.PreviewGeneratedLight

/**
 * DESIGN §3.3's sample scheme, dark: the colours the reference PNGs were drawn with. For previews and screenshot
 * tests only (through [SchemeSource.Preview]); roles §3.3 does not list come from [PreviewGeneratedDark].
 */
val ZapPreviewSchemeDark: ColorScheme =
    PreviewGeneratedDark.copy(
        primary = Color(0xFFFFB0CD),
        onPrimary = Color(0xFF541D35),
        primaryContainer = Color(0xFF6F334C),
        onPrimaryContainer = Color(0xFFFFD9E4),
        secondary = Color(0xFFE2BDC8),
        onSecondary = Color(0xFF422932),
        secondaryContainer = Color(0xFF5A3F48),
        onSecondaryContainer = Color(0xFFFFD9E3),
        tertiary = Color(0xFFF0BC95),
        tertiaryContainer = Color(0xFF5F3F22),
        onTertiaryContainer = Color(0xFFFFDCC3),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
        background = Color(0xFF191113),
        onBackground = Color(0xFFEFDFE2),
        surface = Color(0xFF191113),
        onSurface = Color(0xFFEFDFE2),
        onSurfaceVariant = Color(0xFFD5C2C6),
        outline = Color(0xFF9E8C91),
        outlineVariant = Color(0xFF514347),
        surfaceContainerLowest = Color(0xFF130C0E),
        surfaceContainerLow = Color(0xFF22191B),
        surfaceContainer = Color(0xFF261D1F),
        surfaceContainerHigh = Color(0xFF31282A),
        surfaceContainerHighest = Color(0xFF3C3235),
        inverseSurface = Color(0xFFEFDFE2),
        inverseOnSurface = Color(0xFF382E30)
    )

/** DESIGN §3.3's sample scheme, light. See [ZapPreviewSchemeDark]. */
val ZapPreviewSchemeLight: ColorScheme =
    PreviewGeneratedLight.copy(
        primary = Color(0xFF8B4A62),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFFFD9E3),
        onPrimaryContainer = Color(0xFF6F334B),
        secondary = Color(0xFF74565E),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFFFD9E2),
        onSecondaryContainer = Color(0xFF5A3F47),
        tertiary = Color(0xFF7C5635),
        tertiaryContainer = Color(0xFFFFDCC2),
        onTertiaryContainer = Color(0xFF613F20),
        error = Color(0xFFBA1A1A),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF93000A),
        background = Color(0xFFFFF8F8),
        onBackground = Color(0xFF22191B),
        surface = Color(0xFFFFF8F8),
        onSurface = Color(0xFF22191B),
        onSurfaceVariant = Color(0xFF514347),
        outline = Color(0xFF837377),
        outlineVariant = Color(0xFFD5C2C6),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFFFF0F2),
        surfaceContainer = Color(0xFFFAEAEC),
        surfaceContainerHigh = Color(0xFFF4E4E7),
        surfaceContainerHighest = Color(0xFFEEDFE1),
        inverseSurface = Color(0xFF382E30),
        inverseOnSurface = Color(0xFFFDEDEF)
    )

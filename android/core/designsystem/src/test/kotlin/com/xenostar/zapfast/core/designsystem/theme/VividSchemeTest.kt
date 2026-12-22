package com.xenostar.zapfast.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every role, in the order of `ColorScheme`'s constructor. */
internal val ColorScheme.roles: List<Color>
    get() =
        listOf(
            primary, onPrimary, primaryContainer, onPrimaryContainer, inversePrimary,
            secondary, onSecondary, secondaryContainer, onSecondaryContainer,
            tertiary, onTertiary, tertiaryContainer, onTertiaryContainer,
            background, onBackground, surface, onSurface, surfaceVariant, onSurfaceVariant, surfaceTint,
            inverseSurface, inverseOnSurface, error, onError, errorContainer, onErrorContainer,
            outline, outlineVariant, scrim, surfaceBright, surfaceDim,
            surfaceContainer, surfaceContainerHigh, surfaceContainerHighest, surfaceContainerLow,
            surfaceContainerLowest, primaryFixed, primaryFixedDim, onPrimaryFixed, onPrimaryFixedVariant,
            secondaryFixed, secondaryFixedDim, onSecondaryFixed, onSecondaryFixedVariant,
            tertiaryFixed, tertiaryFixedDim, onTertiaryFixed, onTertiaryFixedVariant
        )

private val Color.isGrey get() = red == green && green == blue

/** AC-1, AC-3 and AC-4 (spec 024): the app's own scheme. */
class VividSchemeTest {
    /** The violet of the owner's phone and ZapFast's green, against a separate copy of Google's engine. */
    @Test
    fun everyRoleIsGooglesOwn() {
        for (expected in ExpectedVivid) {
            val actual = vividScheme(expected.accent, expected.dark, expected.contrast).roles
            val hex = actual.map { "%08X".format(it.toArgb()) }
            val where = "%08X dark ${expected.dark} contrast ${expected.contrast}".format(expected.accent)
            assertEquals(where, expected.roles.split(" "), hex)
        }
    }

    @Test
    fun noAccentGivesTheGreen() =
        assertEquals(vividScheme(ZAPFAST_GREEN, true, 0.0).roles, vividScheme(null, true, 0.0).roles)

    /** A phone set to greyscale, and an almost grey beige: no colour but the errors'. */
    @Test
    fun anAccentWithoutColourGivesGrey() {
        for (accent in listOf(0xFF9E9E9E.toInt(), 0xFFD7CCC8.toInt())) {
            for (dark in listOf(true, false)) {
                val scheme = vividScheme(accent, dark, 0.0)
                val errors = with(scheme) { setOf(error, onError, errorContainer, onErrorContainer) }
                assertTrue(scheme.roles.filter { it !in errors }.all { it.isGrey })
                assertFalse(scheme.error.isGrey)
            }
        }
    }

    @Test
    fun aPaleAccentKeepsItsHue() = assertFalse(vividScheme(0xFFF3E5E8.toInt(), true, 0.0).primary.isGrey)
}

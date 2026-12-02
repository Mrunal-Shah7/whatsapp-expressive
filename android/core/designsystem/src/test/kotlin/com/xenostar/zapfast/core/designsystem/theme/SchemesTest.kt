package com.xenostar.zapfast.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import com.xenostar.zapfast.core.designsystem.generated.FallbackDark
import com.xenostar.zapfast.core.designsystem.generated.FallbackLight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** AC-2, AC-3, AC-4 (spec 005). `ColorScheme` has no value equality, so schemes are compared by their roles. */
class SchemesTest {
    private fun assertSameRoles(expected: ColorScheme, actual: ColorScheme) =
        assertEquals(expected.toString(), actual.toString())

    private val wallpaper: (
        Boolean
    ) -> ColorScheme = { dark -> if (dark) ZapPreviewSchemeDark else ZapPreviewSchemeLight }

    @Test
    fun systemFollowsThePhoneAndLightAndDarkIgnoreIt() {
        assertTrue(resolveDark(ThemeMode.System, systemDark = true))
        assertFalse(resolveDark(ThemeMode.System, systemDark = false))
        assertFalse(resolveDark(ThemeMode.Light, systemDark = true))
        assertTrue(resolveDark(ThemeMode.Dark, systemDark = false))
    }

    @Test
    fun amoledBlackensTheSurfacesOnlyWhenDark() {
        for (mode in ThemeMode.entries) {
            for (systemDark in listOf(false, true)) {
                val plain = zapScheme(ThemePrefs(mode, amoled = false), systemDark, SchemeSource.Wallpaper, wallpaper)
                val amoled = zapScheme(ThemePrefs(mode, amoled = true), systemDark, SchemeSource.Wallpaper, wallpaper)
                assertEquals(plain.dark, amoled.dark)
                if (amoled.dark) {
                    assertTrue(amoled.amoled)
                    assertSameRoles(plain.scheme.toAmoled(), amoled.scheme)
                } else {
                    assertFalse(amoled.amoled)
                    assertSameRoles(plain.scheme, amoled.scheme)
                }
            }
        }
    }

    @Test
    fun amoledChangesTheEightSurfaceRolesAndNothingElse() {
        val base = ZapPreviewSchemeDark
        val black = Color(0xFF000000)
        val expected =
            base.copy(
                background = black,
                surface = black,
                surfaceContainerLowest = black,
                surfaceDim = black,
                surfaceContainerLow = Color(0xFF0A0A0A),
                surfaceContainer = Color(0xFF121212),
                surfaceContainerHigh = Color(0xFF1A1A1A),
                surfaceContainerHighest = Color(0xFF232323)
            )
        assertSameRoles(expected, base.toAmoled())
        assertEquals(base.surfaceBright, base.toAmoled().surfaceBright)
        assertEquals(base.primaryContainer, base.toAmoled().primaryContainer)
    }

    @Test
    fun aFailingWallpaperCallFallsBackToTheSeedScheme() {
        val failing: (Boolean) -> ColorScheme = { error("no dynamic colour on this ROM") }
        assertSame(FallbackDark, baseScheme(dark = true, SchemeSource.Wallpaper, failing))
        assertSame(FallbackLight, baseScheme(dark = false, SchemeSource.Wallpaper, failing))
    }

    @Test
    fun thePreviewSchemesHoldDesignsValues() {
        assertEquals(Color(0xFFFFB0CD), ZapPreviewSchemeDark.primary)
        assertEquals(Color(0xFF6F334C), ZapPreviewSchemeDark.primaryContainer)
        assertEquals(Color(0xFF191113), ZapPreviewSchemeDark.surface)
        assertEquals(Color(0xFF130C0E), ZapPreviewSchemeDark.surfaceContainerLowest)
        assertEquals(Color(0xFF3C3235), ZapPreviewSchemeDark.surfaceContainerHighest)
        assertEquals(Color(0xFF8B4A62), ZapPreviewSchemeLight.primary)
        assertEquals(Color(0xFFFFF8F8), ZapPreviewSchemeLight.surface)
        assertEquals(Color(0xFFFFFFFF), ZapPreviewSchemeLight.surfaceContainerLowest)
        assertEquals(Color(0xFFEEDFE1), ZapPreviewSchemeLight.surfaceContainerHighest)
        assertSame(ZapPreviewSchemeDark, baseScheme(dark = true, SchemeSource.Preview, wallpaper))
    }
}

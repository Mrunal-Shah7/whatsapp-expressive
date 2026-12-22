package com.xenostar.zapfast.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** AC-2, AC-3, AC-4 (spec 005). `ColorScheme` has no value equality, so schemes are compared by their roles. */
class SchemesTest {
    private fun assertSameRoles(expected: ColorScheme, actual: ColorScheme) =
        assertEquals(expected.toString(), actual.toString())

    private val violet = 0xFF7A6BC1.toInt()

    private fun schemes(prefs: ThemePrefs, systemDark: Boolean = false, source: SchemeSource = SchemeSource.Wallpaper) =
        zapScheme(prefs, systemDark, source, phoneAccent = violet, phoneContrast = 1.0)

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
                val plain = schemes(ThemePrefs(mode, amoled = false), systemDark)
                val amoled = schemes(ThemePrefs(mode, amoled = true), systemDark)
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

    /** AC-8 (spec 024), and plan 024's table: which accent, contrast and brightness each scheme has. */
    @Test
    fun theThreeSchemes() {
        val light = schemes(ThemePrefs(ThemeMode.Light))
        assertSameRoles(vividScheme(violet, dark = false, contrast = 1.0), light.scheme)
        assertSameRoles(vividScheme(violet, dark = false, contrast = 0.0), light.standard)
        assertSameRoles(vividScheme(violet, dark = true, contrast = 1.0), light.onBlack)
        assertTrue(light.raised)
        // In light mode AMOLED still blackens the scheme for what lies on black.
        val lightAmoled = schemes(ThemePrefs(ThemeMode.Light, amoled = true))
        assertSameRoles(vividScheme(violet, dark = true, contrast = 1.0).toAmoled(), lightAmoled.onBlack)
        assertSameRoles(light.scheme, lightAmoled.scheme)
        val dark = schemes(ThemePrefs(ThemeMode.Dark, amoled = true))
        assertSameRoles(vividScheme(violet, dark = true, contrast = 0.0).toAmoled(), dark.standard)
        assertSame(dark.scheme, dark.onBlack)
    }

    /** A test's own accent and contrast replace the phone's; the preview scheme ignores both. */
    @Test
    fun fixedAndPreviewIgnoreThePhone() {
        val fixed = schemes(ThemePrefs(ThemeMode.Dark), source = SchemeSource.Fixed(null, 0.0))
        assertSameRoles(vividScheme(ZAPFAST_GREEN, dark = true, contrast = 0.0), fixed.scheme)
        assertSame(fixed.scheme, fixed.standard)
        assertFalse(fixed.raised)
        val preview = schemes(ThemePrefs(ThemeMode.Light), source = SchemeSource.Preview)
        assertSame(ZapPreviewSchemeLight, preview.scheme)
        assertSame(ZapPreviewSchemeLight, preview.standard)
        assertSame(ZapPreviewSchemeDark, preview.onBlack)
        assertFalse(preview.raised)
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
    }
}

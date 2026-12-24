package com.xenostar.zapfast.core.designsystem.type

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontListFontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.ResourceFont
import androidx.compose.ui.unit.sp
import com.xenostar.zapfast.core.designsystem.R
import org.junit.Assert.assertEquals
import org.junit.Test

/** AC-5 (spec 005): DESIGN §4's values, Roboto Flex everywhere, the library's metrics elsewhere, tabular figures. */
class TypographyTest {
    private val library = Typography()

    /** The Roboto Flex font behind a style, and its axes as weight, width and optical size. */
    private fun axes(style: TextStyle): Triple<Float, Float, Float> {
        val font = (style.fontFamily as FontListFontFamily).fonts.single() as ResourceFont
        assertEquals(R.font.roboto_flex, font.resId)
        val settings = font.variationSettings.settings.associate { it.axisName to it.toVariationValue(null) }
        return Triple(settings.getValue("wght"), settings.getValue("wdth"), settings.getValue("opsz"))
    }

    @Suppress("LongParameterList")
    private fun assertStyle(
        style: TextStyle,
        size: Float,
        line: Float,
        weight: Int,
        width: Float,
        opsz: Float,
        tracking: Float = 0f
    ) {
        assertEquals(size.sp, style.fontSize)
        assertEquals(line.sp, style.lineHeight)
        assertEquals(FontWeight(weight), style.fontWeight)
        assertEquals(tracking.sp, style.letterSpacing)
        assertEquals(Triple(weight.toFloat(), width, opsz), axes(style))
    }

    @Test
    fun theStylesDesignNamesTakeItsValues() {
        val t = ZapTypography
        assertStyle(t.headlineMediumEmphasized, 28f, 34f, 650, 115f, 32f)
        assertStyle(t.headlineSmall, 24f, 30f, 620, 110f, 28f)
        assertStyle(t.titleLarge, 22f, 28f, 560, 105f, 24f)
        assertStyle(t.titleMedium, 16f, 22f, 560, 100f, 16f)
        assertStyle(t.titleSmall, 14f, 20f, 560, 100f, 14f)
        assertStyle(t.bodyLarge, 16f, 23f, 400, 100f, 16f)
        assertStyle(t.bodyMedium, 14f, 20f, 400, 100f, 14f)
        assertStyle(t.bodySmall, 12f, 16f, 400, 100f, 12f)
        assertStyle(t.labelLarge, 14f, 20f, 600, 100f, 14f, 0.1f)
        assertStyle(t.labelMedium, 12f, 16f, 600, 100f, 12f, 0.3f)
        assertStyle(t.labelSmall, 11f, 14f, 600, 100f, 11f, 0.4f)
        // Unread names and times: the plain styles, heavier (spec 026).
        assertStyle(t.titleMediumEmphasized, 16f, 22f, 700, 100f, 16f)
        assertStyle(t.labelMediumEmphasized, 12f, 16f, 700, 100f, 12f, 0.3f)
    }

    @Test
    fun zapFastsOwnStyles() {
        assertStyle(ZapType.displayHero, 57f, 60f, 780, 130f, 96f, -1f)
        assertStyle(ZapType.screenTitle, 44f, 48f, 760, 128f, 72f, -0.5f)
        assertStyle(ZapType.onboardingTitle, 40f, 44f, 760, 128f, 72f, -0.5f)
        assertStyle(ZapType.subScreenTitle, 32f, 38f, 650, 115f, 32f)
        assertStyle(ZapType.message, 15.5f, 21f, 400, 100f, 15.5f)
        assertStyle(ZapType.sectionLabel, 14f, 20f, 650, 100f, 14f)
        assertStyle(ZapType.pairingCode, 36f, 40f, 760, 128f, 72f, 3f)
        assertEquals("tnum", ZapType.pairingCode.fontFeatureSettings)
        assertEquals("tnum", ZapTypography.labelMedium.tabular().fontFeatureSettings)
    }

    @Test
    fun theOtherStylesKeepTheLibrarysMetricsInRobotoFlex() {
        val pairs =
            listOf(
                library.displayLarge to ZapTypography.displayLarge,
                library.headlineMedium to ZapTypography.headlineMedium,
                library.titleLargeEmphasized to ZapTypography.titleLargeEmphasized,
                library.labelSmallEmphasized to ZapTypography.labelSmallEmphasized
            )
        for ((lib, zap) in pairs) {
            assertEquals(lib.fontSize, zap.fontSize)
            assertEquals(lib.lineHeight, zap.lineHeight)
            assertEquals(lib.fontWeight, zap.fontWeight)
            assertEquals(Triple(lib.fontWeight!!.weight.toFloat(), 100f, lib.fontSize.value), axes(zap))
        }
    }

    @Test
    fun withAxesKeepsTheAxesOnTheFont() {
        val bolder = ZapTypography.titleMedium.withAxes(600, 110f)
        assertEquals(FontWeight(600), bolder.fontWeight)
        assertEquals(Triple(600f, 110f, 16f), axes(bolder))
    }
}

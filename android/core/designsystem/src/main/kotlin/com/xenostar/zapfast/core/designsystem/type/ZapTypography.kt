package com.xenostar.zapfast.core.designsystem.type

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private const val NORMAL_WIDTH = 100f
private const val FALLBACK_SIZE = 14f

private val base = Typography()

/** This style in Roboto Flex at its own weight, normal width, and an optical size that follows its size. */
internal fun TextStyle.inRobotoFlex(width: Float = NORMAL_WIDTH): TextStyle {
    val weight = (fontWeight ?: FontWeight.Normal).weight
    return copy(fontFamily = robotoFlex(weight, width, if (fontSize.isSp) fontSize.value else FALLBACK_SIZE))
}

/**
 * A style with DESIGN §4's values: size and line height (sp), weight, width and optical size axes, letter-spacing
 * (sp, from `docs/design/html/zf.css` where §4 gives none; DESIGN §1.2).
 */
@Suppress("LongParameterList")
internal fun TextStyle.flex(
    size: Float,
    line: Float,
    weight: Int,
    width: Float,
    opsz: Float,
    tracking: Float = 0f
): TextStyle = copy(
    fontFamily = robotoFlex(weight, width, opsz),
    fontWeight = FontWeight(weight),
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = tracking.sp
)

/**
 * The type scale (PRD D-17, TRD §8.2, DESIGN §4): every Material 3 style and its emphasized variant in Roboto Flex. The
 * styles DESIGN §4 names take its values ("headlineMedium (emphasized)" sets the emphasized variant); the others keep
 * the library's size, line height and weight (spec 005, question 2).
 */
val ZapTypography: Typography =
    Typography(
        displayLarge = base.displayLarge.inRobotoFlex(),
        displayMedium = base.displayMedium.inRobotoFlex(),
        displaySmall = base.displaySmall.inRobotoFlex(),
        headlineLarge = base.headlineLarge.inRobotoFlex(),
        headlineMedium = base.headlineMedium.inRobotoFlex(),
        headlineSmall = base.headlineSmall.flex(24f, 30f, 620, 110f, 28f),
        titleLarge = base.titleLarge.flex(22f, 28f, 560, 105f, 24f),
        titleMedium = base.titleMedium.flex(16f, 22f, 560, NORMAL_WIDTH, 16f),
        titleSmall = base.titleSmall.flex(14f, 20f, 560, NORMAL_WIDTH, 14f),
        bodyLarge = base.bodyLarge.flex(16f, 23f, 400, NORMAL_WIDTH, 16f),
        bodyMedium = base.bodyMedium.flex(14f, 20f, 400, NORMAL_WIDTH, 14f),
        bodySmall = base.bodySmall.flex(12f, 16f, 400, NORMAL_WIDTH, 12f),
        labelLarge = base.labelLarge.flex(14f, 20f, 600, NORMAL_WIDTH, 14f, 0.1f),
        labelMedium = base.labelMedium.flex(12f, 16f, 600, NORMAL_WIDTH, 12f, 0.3f),
        labelSmall = base.labelSmall.flex(11f, 14f, 600, NORMAL_WIDTH, 11f, 0.4f),
        displayLargeEmphasized = base.displayLargeEmphasized.inRobotoFlex(),
        displayMediumEmphasized = base.displayMediumEmphasized.inRobotoFlex(),
        displaySmallEmphasized = base.displaySmallEmphasized.inRobotoFlex(),
        headlineLargeEmphasized = base.headlineLargeEmphasized.inRobotoFlex(),
        headlineMediumEmphasized = base.headlineMediumEmphasized.flex(28f, 34f, 650, 115f, 32f),
        headlineSmallEmphasized = base.headlineSmallEmphasized.inRobotoFlex(),
        titleLargeEmphasized = base.titleLargeEmphasized.inRobotoFlex(),
        titleMediumEmphasized = base.titleMediumEmphasized.flex(16f, 22f, 700, NORMAL_WIDTH, 16f),
        titleSmallEmphasized = base.titleSmallEmphasized.inRobotoFlex(),
        bodyLargeEmphasized = base.bodyLargeEmphasized.inRobotoFlex(),
        bodyMediumEmphasized = base.bodyMediumEmphasized.inRobotoFlex(),
        bodySmallEmphasized = base.bodySmallEmphasized.inRobotoFlex(),
        labelLargeEmphasized = base.labelLargeEmphasized.inRobotoFlex(),
        labelMediumEmphasized = base.labelMediumEmphasized.flex(12f, 16f, 700, NORMAL_WIDTH, 12f, 0.3f),
        labelSmallEmphasized = base.labelSmallEmphasized.inRobotoFlex()
    )

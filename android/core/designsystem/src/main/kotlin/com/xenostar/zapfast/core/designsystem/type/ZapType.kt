package com.xenostar.zapfast.core.designsystem.type

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight

private const val TABULAR = "tnum"
private const val FALLBACK_SIZE = 14f
private val base = Typography()

/** ZapFast's own styles (DESIGN §4, TRD §8.2). Values: size/line (sp), weight, width, opsz, letter-spacing (sp). */
object ZapType {
    /** 57/60, 780, 130, 96, −1: the welcome's "ZapFast", the incoming caller's name. */
    val displayHero: TextStyle = base.displayLarge.flex(57f, 60f, 780, 130f, 96f, -1f)

    /** 44/48, 760, 128, 72, −0.5: top-level titles (Chats, Updates, Calls, Settings); collapses into `titleLarge`. */
    val screenTitle: TextStyle = base.displayMedium.flex(44f, 48f, 760, 128f, 72f, -0.5f)

    /** The 40 sp `screenTitle` of onboarding headings; line height 44 sp (plan 005). */
    val onboardingTitle: TextStyle = base.displayMedium.flex(40f, 44f, 760, 128f, 72f, -0.5f)

    /** 32/38, 650, 115, 32: sub-screen titles (Archived, Privacy…). */
    val subScreenTitle: TextStyle = base.headlineMedium.flex(32f, 38f, 650, 115f, 32f)

    /** 15.5/21, 400: message bodies. */
    val message: TextStyle = base.bodyLarge.flex(15.5f, 21f, 400, 100f, 15.5f)

    /** 14/20, 650: section labels ("Messages", "Members can"…); callers colour it `primary`. */
    val sectionLabel: TextStyle = base.titleSmall.flex(14f, 20f, 650, 100f, 14f)

    /** 36/40, 760, 128, 72, +3, tabular figures: the pairing code (line height 40 sp, plan 005). */
    val pairingCode: TextStyle = base.displaySmall.flex(36f, 40f, 760, 128f, 72f, 3f).tabular()
}

/** This style with tabular figures, for timers, counters, codes and file sizes (DESIGN §4). */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = TABULAR)

/**
 * This style at another weight and width of Roboto Flex. Screens use this rather than `copy(fontWeight = …)`, which
 * would lose the width and optical-size axes (spec 005, "Type").
 */
fun TextStyle.withAxes(weight: Int, width: Float = 100f): TextStyle = copy(
    fontWeight = FontWeight(weight),
    fontFamily = robotoFlex(weight, width, if (fontSize.isSp) fontSize.value else FALLBACK_SIZE)
)

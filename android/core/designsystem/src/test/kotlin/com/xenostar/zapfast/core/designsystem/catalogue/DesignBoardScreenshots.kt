package com.xenostar.zapfast.core.designsystem.catalogue

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.testing.Variant
import com.xenostar.zapfast.core.testing.captureZap
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * AC-16 and AC-17 (spec 005): the design board as drawn and with AMOLED, at the PNG's size. The comparison with
 * `00-Design-language.png` is the owner's side-by-side look; this test only catches later changes.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w1760dp-h1000dp-xhdpi")
class DesignBoardScreenshots {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun board() = rule.captureZap("DesignBoard", setOf(Variant.Dark), widthDp = 1760, heightDp = 1000) { DesignBoard() }

    @Test
    fun boardAmoled() = rule.captureZap("DesignBoardAmoled", setOf(Variant.Dark), widthDp = 1760, heightDp = 1000) {
        DesignBoard(amoled = true)
    }
}

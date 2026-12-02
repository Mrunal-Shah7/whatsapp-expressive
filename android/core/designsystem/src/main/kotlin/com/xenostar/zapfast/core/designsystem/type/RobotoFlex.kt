package com.xenostar.zapfast.core.designsystem.type

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.xenostar.zapfast.core.designsystem.R

private val families = mutableMapOf<Triple<Int, Float, Float>, FontFamily>()

/**
 * Roboto Flex at one weight, width and optical size (TRD §8.2). Each axis setting needs its own `Font`, so each text
 * style gets its own family; families are cached by their three values.
 */
internal fun robotoFlex(weight: Int, width: Float, opsz: Float): FontFamily = synchronized(families) {
    families.getOrPut(Triple(weight, width, opsz)) {
        FontFamily(
            Font(
                R.font.roboto_flex,
                FontWeight(weight),
                variationSettings =
                    FontVariation.Settings(
                        FontVariation.weight(weight),
                        FontVariation.width(width),
                        FontVariation.Setting("opsz", opsz)
                    )
            )
        )
    }
}

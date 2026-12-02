// Sizes measured from docs/design/screens/00-Design-language.png (see DesignBoard.kt).
@file:Suppress("MagicNumber")

package com.xenostar.zapfast.core.designsystem.catalogue

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The board's twelve swatches of one scheme, with their role names (DESIGN §3.3). */
@Composable
internal fun Swatches(s: ColorScheme, modifier: Modifier) {
    val rows =
        listOf(
            listOf(
                Triple("Primary", s.primary, s.onPrimary),
                Triple("Primary container", s.primaryContainer, s.onPrimaryContainer),
                Triple("Secondary container", s.secondaryContainer, s.onSecondaryContainer),
                Triple("Tertiary container", s.tertiaryContainer, s.onTertiaryContainer)
            ),
            listOf(
                Triple("Surface", s.surface, s.onSurface),
                Triple("Container low", s.surfaceContainerLow, s.onSurface),
                Triple("Container high", s.surfaceContainerHigh, s.onSurface),
                Triple("Container highest", s.surfaceContainerHighest, s.onSurface)
            ),
            listOf(
                Triple("Tertiary", s.tertiary, s.surface),
                Triple("Secondary", s.secondary, s.onSecondary),
                Triple("Error", s.error, s.onError),
                Triple("Outline", s.outline, s.surface)
            )
        )
    Column(modifier, verticalArrangement = Arrangement.spacedBy(9.dp)) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                row.forEach { (name, colour, on) ->
                    Box(
                        Modifier
                            .size(121.dp, 79.dp)
                            .background(colour, RoundedCornerShape(16.dp))
                            .padding(10.dp),
                        contentAlignment = Alignment.BottomStart
                    ) {
                        Text(name, style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp), color = on)
                    }
                }
            }
        }
    }
}

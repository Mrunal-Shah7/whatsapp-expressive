package com.xenostar.zapfast.core.designsystem.shape

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/** DESIGN §5.1's corner scale; `extraExtraLarge` is 48 (DESIGN gives 40–48, TRD §8.3 picks 48). */
val ZapShapes =
    Shapes(
        extraSmall = RoundedCornerShape(4.dp),
        small = RoundedCornerShape(8.dp),
        medium = RoundedCornerShape(12.dp),
        large = RoundedCornerShape(16.dp),
        extraLarge = RoundedCornerShape(28.dp),
        largeIncreased = RoundedCornerShape(20.dp),
        extraLargeIncreased = RoundedCornerShape(32.dp),
        extraExtraLarge = RoundedCornerShape(48.dp)
    )

/** DESIGN §5.1's "full": avatars, chips, pills. */
val ZapFull: Shape = CircleShape

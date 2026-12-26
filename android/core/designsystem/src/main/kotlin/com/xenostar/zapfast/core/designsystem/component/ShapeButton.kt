package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.xenostar.zapfast.core.designsystem.generated.ZapIcon
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.designsystem.motion.ZapSpeed
import com.xenostar.zapfast.core.designsystem.shape.HeroShape
import com.xenostar.zapfast.core.designsystem.shape.rememberHeroPress
import com.xenostar.zapfast.core.designsystem.shape.rememberMorphProgress
import com.xenostar.zapfast.core.designsystem.shape.toShape
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme

private val ButtonSize = 68.dp
private val RestCorner = 24.dp
private val RoundCorner = 34.dp

/**
 * A button of the attach grid (DESIGN §11, AttachSheet): its [shape], or rounded corners without one, turns into a
 * circle under a finger, with the [label] under it.
 */
@Composable
fun ShapeButton(
    icon: ZapIcon,
    label: String,
    shape: HeroShape?,
    container: Color,
    content: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val morphed by rememberMorphProgress(pressed && !ZapTheme.state.reduceMotion, ZapSpeed.Fast)
    val hero = rememberHeroPress(shape)
    val outline = when {
        shape == null -> RoundedCornerShape(lerp(RestCorner, RoundCorner, morphed).coerceIn(RestCorner, RoundCorner))
        morphed == 0f -> shape.toShape()
        else -> hero.at(morphed)
    }
    Column(
        modifier.clickable(source, indication = null, role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(Modifier.size(ButtonSize).background(container, outline), contentAlignment = Alignment.Center) {
            Icon(icon.painter(), contentDescription = null, Modifier.size(28.dp), tint = content)
        }
        Text(label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
    }
}

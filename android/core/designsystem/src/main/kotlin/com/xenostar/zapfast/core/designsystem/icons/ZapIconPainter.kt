package com.xenostar.zapfast.core.designsystem.icons

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import com.xenostar.zapfast.core.designsystem.generated.ZapIcon

/** The icon outlined (at rest) or filled (selected, active or primary; DESIGN §9). */
@Composable
fun ZapIcon.painter(filled: Boolean = false): Painter = painterResource(if (filled) this.filled else outlined)

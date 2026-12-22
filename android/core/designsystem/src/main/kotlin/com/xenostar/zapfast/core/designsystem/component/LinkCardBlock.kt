package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private val CardRadius = 12.dp
private val MaxPictureHeight = 160.dp

/**
 * A link's card inside a text bubble (change 018; DESIGN Conv): the page's picture across the width when there is one
 * (at most 160 dp tall, cropped), its title, description and domain, on the quote block's colours, in the bubble's own
 * scheme. A tap calls [onClick].
 */
@Composable
fun LinkCardBlock(
    title: String?,
    description: String?,
    domain: String,
    picture: Painter?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    Column(
        modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
            .clip(RoundedCornerShape(CardRadius))
            .background(quoteOverlay())
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        if (picture != null) {
            Image(
                picture,
                contentDescription = null,
                Modifier.fillMaxWidth().heightIn(max = MaxPictureHeight),
                contentScale = ContentScale.Crop
            )
        }
        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            if (title != null) {
                Text(
                    title,
                    style = type.titleSmall,
                    color = colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (description != null) {
                Text(
                    description,
                    style = type.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                domain,
                style = type.labelMedium,
                color = colors.primary,
                maxLines = 1,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

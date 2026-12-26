package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.R
import com.xenostar.zapfast.core.designsystem.generated.ZapIcon
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.haptics.ZapHaptic
import com.xenostar.zapfast.core.designsystem.haptics.rememberZapHaptics
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.designsystem.shape.HeroShape

private const val COLUMNS = 4
private const val WIDE_COLUMNS = 2

/** From here on a label needs more than a quarter of the sheet. */
private const val LARGE_TEXT = 1.3f
private val RowShape = RoundedCornerShape(28.dp)

/** What the attach sheet shows: all there is to attach, or what the camera can take. */
enum class AttachPage { Share, Camera }

/** What the attach sheet's buttons do (change 028). [hd] is the switch's state. */
class AttachActions(
    val hd: Boolean = false,
    val onHd: (Boolean) -> Unit = {},
    val onGallery: () -> Unit = {},
    val onDocument: () -> Unit = {},
    val onPhoto: () -> Unit = {},
    val onVideo: () -> Unit = {}
)

private class Attachable(
    val icon: ZapIcon,
    val label: Int,
    val shape: HeroShape?,
    val container: Color,
    val content: Color,
    val onClick: () -> Unit
)

/** The content of the attach sheet (DESIGN §11, AttachSheet), to stand in a [ZapSheet]. [onPage] turns to a page. */
@Composable
fun AttachSheetContent(page: AttachPage, actions: AttachActions, onPage: (AttachPage) -> Unit) {
    Text(
        stringResource(if (page == AttachPage.Share) R.string.zap_share else R.string.zap_camera),
        Modifier.padding(start = 24.dp, end = 24.dp, bottom = 16.dp).semantics { heading() },
        style = MaterialTheme.typography.headlineSmall
    )
    when (page) {
        AttachPage.Share -> {
            Grid(actions) { onPage(AttachPage.Camera) }
            HdRow(actions.hd, actions.onHd)
        }

        AttachPage.Camera -> Column(Modifier.padding(bottom = 16.dp)) {
            CameraRow(ZapIcons.PhotoCamera, stringResource(R.string.zap_take_photo), actions.onPhoto)
            CameraRow(ZapIcons.Videocam, stringResource(R.string.zap_record_video), actions.onVideo)
        }
    }
}

@Composable
private fun Grid(actions: AttachActions, onCamera: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val all = listOf(
        Attachable(
            ZapIcons.PhotoLibrary,
            R.string.zap_gallery,
            HeroShape.Cookie9,
            colors.primaryContainer,
            colors.onPrimaryContainer,
            actions.onGallery
        ),
        Attachable(
            ZapIcons.PhotoCamera,
            R.string.zap_camera,
            HeroShape.Clover4,
            colors.tertiaryContainer,
            colors.onTertiaryContainer,
            onCamera
        ),
        Attachable(
            ZapIcons.Description,
            R.string.zap_document,
            null,
            colors.secondaryContainer,
            colors.onSecondaryContainer,
            actions.onDocument
        )
    )
    val columns = if (LocalDensity.current.fontScale > LARGE_TEXT) WIDE_COLUMNS else COLUMNS
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        for (row in all.chunked(columns)) {
            Row {
                for (one in row) {
                    ShapeButton(
                        one.icon,
                        stringResource(one.label),
                        one.shape,
                        one.container,
                        one.content,
                        one.onClick,
                        Modifier.weight(1f)
                    )
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun HdRow(on: Boolean, onChange: (Boolean) -> Unit) {
    val haptics = rememberZapHaptics()
    Surface(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 16.dp),
        shape = RowShape,
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Row(
            Modifier
                .toggleable(on, role = Role.Switch) {
                    haptics(if (it) ZapHaptic.ToggleOn else ZapHaptic.ToggleOff)
                    onChange(it)
                }
                .heightIn(min = 56.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(ZapIcons.Hd.painter(), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                stringResource(R.string.zap_send_hd),
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge
            )
            Switch(on, onCheckedChange = null)
        }
    }
}

@Composable
private fun CameraRow(icon: ZapIcon, label: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .clip(RowShape)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon.painter(), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

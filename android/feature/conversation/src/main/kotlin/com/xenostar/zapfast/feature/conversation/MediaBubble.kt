package com.xenostar.zapfast.feature.conversation

import android.text.format.Formatter
import androidx.annotation.OptIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.PlayerSurface
import coil3.compose.AsyncImage
import com.xenostar.zapfast.core.designsystem.component.BlurredPreview
import com.xenostar.zapfast.core.designsystem.component.DocumentRow
import com.xenostar.zapfast.core.designsystem.component.MediaBadge
import com.xenostar.zapfast.core.designsystem.component.MediaChip
import com.xenostar.zapfast.core.designsystem.component.MediaScrim
import com.xenostar.zapfast.core.designsystem.component.MediaStateBadge
import com.xenostar.zapfast.core.designsystem.component.contentIcon
import com.xenostar.zapfast.core.designsystem.component.sharedMedia
import com.xenostar.zapfast.core.designsystem.expressive.ZapIconButton
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.model.DownloadFailure
import com.xenostar.zapfast.core.model.DownloadState
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.MessageContent
import java.io.File

private const val PERCENT = 100f
private const val SECONDS_PER_MINUTE = 60

/** "0:42", "2:15", "1:02:03": a video's length on its chip (spec 019). */
fun lengthText(seconds: Int): String {
    val hours = seconds / (SECONDS_PER_MINUTE * SECONDS_PER_MINUTE)
    val minutes = seconds / SECONDS_PER_MINUTE % SECONDS_PER_MINUTE
    val rest = seconds % SECONDS_PER_MINUTE
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, rest) else "%d:%02d".format(minutes, rest)
}

/** The badge over a photo, video or GIF, or beside a document (spec 019, "Bubbles"). */
@Composable
internal fun badgeFor(
    content: MessageContent.Media,
    download: DownloadState?,
    playing: Boolean,
    undecodable: Boolean = false
): MediaBadge {
    val context = LocalContext.current
    val downloaded = content.attachment.path != null
    return when {
        download is DownloadState.Running -> MediaBadge.Progress(download.percent?.let { it / PERCENT }, cancel = true)

        download is DownloadState.Failed && download.failure == DownloadFailure.Unavailable ->
            MediaBadge.Unavailable(stringResource(R.string.media_unavailable))

        download is DownloadState.Failed && !downloaded -> MediaBadge.Retry(stringResource(R.string.media_retry))

        !downloaded ->
            MediaBadge.Download(
                content.attachment.sizeBytes.takeIf { it > 0 && content.kind != MediaKind.Document }
                    ?.let { Formatter.formatShortFileSize(context, it) }
            )

        undecodable -> MediaBadge.Note(stringResource(R.string.media_cant_show))

        content.kind == MediaKind.Video && !playing -> MediaBadge.Play

        else -> MediaBadge.None
    }
}

/**
 * A photo, video or GIF at its drawn size, with its state over it (plan 019, `MediaContent`): as wide as the bubble
 * lets it be.
 */
@Composable
internal fun MediaPicture(
    id: String,
    content: MessageContent.Media,
    onUndecodable: () -> Unit,
    onFullScreen: (Long) -> Unit
) {
    BoxWithConstraints { MediaPicture(id, content, maxWidth, onUndecodable, onFullScreen) }
}

@OptIn(UnstableApi::class)
@Composable
private fun MediaPicture(
    id: String,
    content: MessageContent.Media,
    width: Dp,
    onUndecodable: () -> Unit,
    onFullScreen: (Long) -> Unit
) {
    val media = LocalConvMedia.current
    val attachment = content.attachment
    val size = mediaSize(attachment.width, attachment.height, width)
    val playing = media.ui.playing == id
    val player = media.players?.assigned?.get(id)
    val undecodable = id in media.ui.undecodable
    val path = attachment.path.takeIf { !undecodable }
    val badge = badgeFor(content, media.ui.downloads[id], playing, undecodable)
    val icon = contentIcon(content.kind.toContentKind()).takeIf { badge == MediaBadge.None }
    Box(Modifier.size(size).sharedMedia("media-$id")) {
        BlurredPreview(attachment.preview?.bytes, icon, Modifier.fillMaxSize())
        when {
            path == null -> Unit

            content.kind == MediaKind.Photo ->
                AsyncImage(
                    model = File(path),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    onError = { onUndecodable() }
                )

            player != null -> PlayerSurface(player = player, modifier = Modifier.fillMaxSize())

            else -> FirstFrame(id, path, size.width, media.players)
        }
        MediaStateBadge(badge, Modifier.align(Alignment.Center))
        val chip = when {
            content.kind == MediaKind.Gif -> stringResource(R.string.media_gif)
            content.kind == MediaKind.Video && !playing -> attachment.seconds?.let(::lengthText)
            else -> null
        }
        chip?.let { MediaChip(it, Modifier.align(Alignment.BottomStart).padding(8.dp)) }
        if (playing && player != null) {
            FullScreenButton(player, onFullScreen, Modifier.align(Alignment.TopEnd))
        }
    }
}

@Composable
private fun FirstFrame(id: String, path: String, width: Dp, players: InlinePlayers?) {
    val pixels = with(LocalDensity.current) { width.roundToPx() }
    val frame by produceState<ImageBitmap?>(null, id, path, players) {
        value = players?.firstFrame(id, path, pixels)?.asImageBitmap()
    }
    frame?.let {
        Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    }
}

@Composable
private fun FullScreenButton(player: Player, onFullScreen: (Long) -> Unit, modifier: Modifier) {
    ZapIconButton(
        ZapIcons.OpenInFull,
        stringResource(R.string.media_full_screen),
        { onFullScreen(player.currentPosition) },
        modifier.padding(4.dp),
        tint = Color.White,
        container = MediaScrim
    )
}

/** A document's row inside its bubble (spec 019, "Documents"). */
@Composable
internal fun DocumentContent(id: String, content: MessageContent.Media, modifier: Modifier = Modifier) {
    val media = LocalConvMedia.current
    val context = LocalContext.current
    val attachment = content.attachment
    val name = attachment.fileName ?: stringResource(R.string.doc_default)
    val ext = extensionOf(attachment.fileName)
    val pages = attachment.pages?.let { pluralStringResource(R.plurals.doc_pages, it, it) }
    val size = attachment.sizeBytes.takeIf { it > 0 }?.let { Formatter.formatShortFileSize(context, it) }
    DocumentRow(
        name = name,
        detail = docDetail(ext, pages, size),
        icon = docIcon(ext),
        badge = badgeFor(content, media.ui.downloads[id], playing = false),
        modifier = modifier
    )
}

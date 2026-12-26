package com.xenostar.zapfast.core.media.voice

import android.app.PendingIntent
import android.content.Context
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.xenostar.zapfast.core.media.R
import com.xenostar.zapfast.core.model.OpenChat

/**
 * What the notification, the lock screen and a headset see of [player] (spec 029, "Playing in the background"): play,
 * pause and a close button that calls [onClose]. A tap opens ZapFast at the message that plays.
 */
@OptIn(UnstableApi::class)
internal class VoiceSession(private val context: Context, private val player: Player, private val onClose: () -> Unit) {
    val session: MediaSession = MediaSession.Builder(context, player)
        .setCallback(Close())
        .setMediaButtonPreferences(
            listOf(
                CommandButton.Builder(CommandButton.ICON_UNDEFINED)
                    .setCustomIconResId(R.drawable.ic_voice_close)
                    .setDisplayName(context.getString(R.string.voice_close))
                    .setSessionCommand(CLOSE)
                    .build()
            )
        )
        .apply { opens(player.currentMediaItem)?.let(::setSessionActivity) }
        .build()

    /** Also when the run has moved on. */
    private val follow = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            opens(mediaItem)?.let(session::setSessionActivity)
        }
    }

    init {
        player.addListener(follow)
    }

    private fun opens(item: MediaItem?): PendingIntent? {
        val now = item?.localConfiguration?.tag as? NowPlaying
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
        if (now == null || launch == null) return null
        launch.putExtra(OpenChat.EXTRA_CHAT, now.chat).putExtra(OpenChat.EXTRA_MESSAGE, now.messageId)
        return PendingIntent.getActivity(
            context,
            now.messageId.hashCode(),
            launch,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    fun release() {
        player.removeListener(follow)
        session.release()
    }

    internal inner class Close : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult = MediaSession.ConnectionResult.AcceptedResultBuilder(session)
            // One note, not a playlist: play, pause and close (spec 029).
            .setAvailablePlayerCommands(
                MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS.buildUpon()
                    .removeAll(
                        Player.COMMAND_SEEK_TO_PREVIOUS,
                        Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                        Player.COMMAND_SEEK_TO_NEXT,
                        Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM
                    )
                    .build()
            )
            .setAvailableSessionCommands(
                MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon().add(CLOSE).build()
            )
            .build()

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            if (customCommand.customAction != CLOSE.customAction) {
                return super.onCustomCommand(session, controller, customCommand, args)
            }
            onClose()
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }
    }

    companion object {
        val CLOSE = SessionCommand("zapfast.close", Bundle.EMPTY)
    }
}

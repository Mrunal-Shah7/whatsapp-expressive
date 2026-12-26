package com.xenostar.zapfast.core.media.voice

import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * The notification of what plays, and the right to go on playing with ZapFast out of sight (spec 029, "Playing in the
 * background"). Media3 shows it, and keeps the service in the foreground while the player plays. [VoiceSession] has
 * its buttons and its tap.
 */
@OptIn(UnstableApi::class)
@AndroidEntryPoint
class VoicePlaybackService : MediaSessionService() {
    @Inject lateinit var out: ExoAudioOut

    private var voice: VoiceSession? = null

    /** It asked to be stopped: what plays by the time it is destroyed is another service's. */
    private var leaving = false

    /** Whatever ended it, the service is not needed any more: a new note starts it again. */
    private val over = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_IDLE) leave()
        }
    }

    override fun onCreate() {
        super.onCreate()
        setListener(object : Listener {
            /** Android refuses the notification: it does not play on without one. */
            override fun onForegroundServiceStartNotAllowedException() = close()
        })
        out.player.addListener(over)
        voice = VoiceSession(this, out.player, ::close).also { addSession(it.session) }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = voice?.session

    /** Swiped away from the recent apps. */
    override fun onTaskRemoved(rootIntent: Intent?) = close()

    private fun close() {
        out.stop()
        leave()
    }

    private fun leave() {
        leaving = true
        stopSelf()
    }

    override fun onDestroy() {
        out.player.removeListener(over)
        // Taken away by Android: nothing plays on without a notification.
        if (!leaving) out.stop()
        voice?.release()
        voice = null
        super.onDestroy()
    }
}

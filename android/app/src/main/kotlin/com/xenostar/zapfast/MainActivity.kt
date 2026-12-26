package com.xenostar.zapfast

import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.drawable.Icon
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import com.xenostar.zapfast.core.data.AcknowledgmentStore
import com.xenostar.zapfast.core.data.LinkedStore
import com.xenostar.zapfast.core.data.PictureInPicture
import com.xenostar.zapfast.core.data.PipParams
import com.xenostar.zapfast.core.data.voice.OpenRequests
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.model.OpenChat
import com.xenostar.zapfast.feature.onboarding.OnboardingHost
import com.xenostar.zapfast.service.ConnectionServiceStarter
import com.xenostar.zapfast.shell.MainShell
import com.xenostar.zapfast.shell.ShowOnline
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch

/**
 * The single activity (PRD D-25): onboarding (change 007), then the main shell with the chat list (change 015), on
 * ZapTheme (change 005), with the defaults (System, AMOLED off) until Settings › Appearance exists (item 28).
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var acknowledgment: AcknowledgmentStore

    @Inject lateinit var linked: LinkedStore

    @Inject lateinit var pictureInPicture: PictureInPicture

    @Inject lateinit var requests: OpenRequests

    /** The picture-in-picture window's play/pause button (change 019). */
    private val playPause =
        object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = pictureInPicture.onPlayPause()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        takeRequest(restored = savedInstanceState != null)
        enableEdgeToEdge()
        ContextCompat.registerReceiver(
            this,
            playPause,
            IntentFilter(ACTION_PIP_PLAY_PAUSE),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        lifecycleScope.launch { pictureInPicture.params.collect { setPictureInPictureParams(pipParams(it)) } }
        lifecycleScope.launch {
            pictureInPicture.enterRequests.collect {
                enterPictureInPictureMode(pipParams(pictureInPicture.params.value))
            }
        }
        setContent {
            ZapTheme {
                OnboardingHost(onExit = ::finish, main = {
                    ShowOnline()
                    MainShell()
                })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        takeRequest(restored = false)
    }

    /** Once: the intent stays with the activity. It only ever opens one of the owner's own chats. */
    private fun takeRequest(restored: Boolean) {
        openRequestOf(intent, restored)?.let(requests::ask)
        intent?.removeExtra(OpenChat.EXTRA_CHAT)
        intent?.removeExtra(OpenChat.EXTRA_MESSAGE)
    }

    override fun onDestroy() {
        unregisterReceiver(playPause)
        super.onDestroy()
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        pictureInPicture.setActive(isInPictureInPictureMode)
        // Closed with its own button: the activity is stopped as the window goes.
        if (!isInPictureInPictureMode && !lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            pictureInPicture.onClosed()
        }
    }

    /** The window's shape and action for the playing video; enters by itself on Home only while it plays. */
    private fun pipParams(params: PipParams?): PictureInPictureParams {
        val builder = PictureInPictureParams.Builder().setAutoEnterEnabled(params?.playing == true)
        if (params != null) {
            val ratio = (params.width.toFloat() / params.height).coerceIn(MIN_RATIO, MAX_RATIO)
            builder.setAspectRatio(Rational((ratio * RATIO_SCALE).toInt(), RATIO_SCALE))
            val intent = Intent(ACTION_PIP_PLAY_PAUSE).setPackage(packageName)
            val pending = PendingIntent.getBroadcast(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)
            val icon = Icon.createWithResource(
                this,
                (if (params.playing) ZapIcons.Pause else ZapIcons.PlayArrow).outlined
            )
            val label = getString(if (params.playing) R.string.pip_pause else R.string.pip_play)
            builder.setActions(listOf(RemoteAction(icon, label, label, pending)))
        }
        return builder.build()
    }

    override fun onStart() {
        super.onStart()
        // The connection service owns the core (change 006); nothing reaches WhatsApp before the risk is acknowledged
        // (change 007), except on an install that is already linked.
        lifecycleScope.launch {
            if (shouldStartService(acknowledgment.isAcknowledged(), linked.isLinked())) {
                ConnectionServiceStarter.start(this@MainActivity, ConnectionServiceStarter.ACTION_SCREEN)
            }
        }
    }

    private companion object {
        const val ACTION_PIP_PLAY_PAUSE = "com.xenostar.zapfast.PIP_PLAY_PAUSE"
        const val MIN_RATIO = 1 / 2.39f
        const val MAX_RATIO = 2.39f
        const val RATIO_SCALE = 1000
    }
}

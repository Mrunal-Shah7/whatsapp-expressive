package com.xenostar.zapfast.core.media.voice

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** The phone's one place for sound (change 029): other apps pause while a voice note plays or is recorded. */
interface SoundFocus {
    /** Takes it for [holder], from another of ZapFast's too. False when the phone does not give it: during a call. */
    fun request(holder: Any): Boolean

    /** Other apps may go on, unless another than [holder] has it by now. */
    fun abandon(holder: Any)

    /** Another app or a call takes the sound, or the headphones are unplugged: whoever plays pauses, for good. */
    val losses: SharedFlow<Unit>
}

/** From any thread. */
@Singleton
class AndroidSoundFocus
@Inject
constructor(@param:ApplicationContext private val context: Context) : SoundFocus {
    private val manager = context.getSystemService(AudioManager::class.java)
    private val mutableLosses = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    override val losses: SharedFlow<Unit> = mutableLosses.asSharedFlow()
    private var holder: Any? = null

    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        // A voice note under another app's sound is not understood: it pauses for that too.
        .setWillPauseWhenDucked(true)
        .setOnAudioFocusChangeListener { change -> if (change < 0) lost() }
        .build()

    private val unplugged = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) lost()
        }
    }

    @Synchronized
    private fun lost() {
        if (holder != null) mutableLosses.tryEmit(Unit)
    }

    @Synchronized
    override fun request(holder: Any): Boolean {
        val given = manager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        if (given && this.holder == null) {
            val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
            ContextCompat.registerReceiver(context, unplugged, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        }
        if (given) this.holder = holder
        return given
    }

    @Synchronized
    override fun abandon(holder: Any) {
        if (this.holder !== holder) return
        this.holder = null
        context.unregisterReceiver(unplugged)
        manager.abandonAudioFocusRequest(request)
    }
}

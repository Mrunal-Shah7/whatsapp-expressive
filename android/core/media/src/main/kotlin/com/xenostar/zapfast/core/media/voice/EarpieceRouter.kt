package com.xenostar.zapfast.core.media.voice

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.PowerManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Moves a playing voice note to the earpiece while the phone is at the ear (F-VOI-5). On the main thread. */
interface EarRouter {
    val atEar: StateFlow<Boolean>

    fun start()

    fun stop()
}

@Singleton
class EarpieceRouter
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val out: AudioOut
) : EarRouter {
    private val sensors = context.getSystemService(SensorManager::class.java)
    private val manager = context.getSystemService(AudioManager::class.java)
    private val sensor: Sensor? = sensors.getDefaultSensor(Sensor.TYPE_PROXIMITY, true)
        ?: sensors.getDefaultSensor(Sensor.TYPE_PROXIMITY)

    private val screenOff: PowerManager.WakeLock? = context.getSystemService(PowerManager::class.java)
        .takeIf { it.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK) }
        ?.newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "zapfast:voice")
        ?.apply { setReferenceCounted(false) }

    private val mutableAtEar = MutableStateFlow(false)
    override val atEar: StateFlow<Boolean> = mutableAtEar.asStateFlow()
    private var listening = false

    private val listener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val near = event.values.first() < event.sensor.maximumRange
            // Headphones may have come since it started.
            move(near && onSpeaker())
        }

        override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
    }

    override fun start() {
        if (listening || sensor == null || !onSpeaker()) return
        listening = sensors.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
    }

    override fun stop() {
        if (!listening) return
        listening = false
        sensors.unregisterListener(listener)
        move(false)
    }

    private fun move(toEar: Boolean) {
        if (mutableAtEar.value == toEar) return
        mutableAtEar.value = toEar
        if (toEar) {
            screenOff?.acquire(MOST_MS)
        } else if (screenOff?.isHeld == true) {
            // Dark until the phone has left the ear: a cheek taps too.
            screenOff.release(PowerManager.RELEASE_FLAG_WAIT_FOR_NO_PROXIMITY)
        }
        out.setEarpiece(toEar)
    }

    private fun onSpeaker(): Boolean = manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).none { it.type in headsets }

    private companion object {
        /** Longer than a voice note at the ear lasts; Android wants an end. */
        const val MOST_MS = 60 * 60 * 1_000L

        val headsets = setOf(
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            // Headphones on an adapter without a microphone.
            AudioDeviceInfo.TYPE_USB_DEVICE,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
            AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_BLE_SPEAKER,
            AudioDeviceInfo.TYPE_HEARING_AID
        )
    }
}

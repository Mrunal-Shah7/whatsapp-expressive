package com.xenostar.zapfast.core.media.voice

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.AudioDeviceInfoBuilder
import org.robolectric.shadows.SensorEventBuilder
import org.robolectric.shadows.ShadowSensor

/** AC-7 (spec 029): at the ear the earpiece, away from it the speaker; with headphones neither. */
@RunWith(AndroidJUnit4::class)
class EarpieceRouterTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val sensors = shadowOf(context.getSystemService(SensorManager::class.java))
    private val audio = shadowOf(context.getSystemService(AudioManager::class.java))
    private val proximity = ShadowSensor.newInstance(Sensor.TYPE_PROXIMITY).also {
        shadowOf(it).setMaximumRange(5f)
    }

    private class Out : AudioOut {
        val moves = mutableListOf<Boolean>()
        override val state = MutableStateFlow<OutState?>(null)
        override val errors = MutableSharedFlow<NowPlaying>()

        override fun load(path: String, nowPlaying: NowPlaying, next: Boolean) = Unit

        override fun play() = Unit

        override fun pause() = Unit

        override fun seekTo(ms: Long) = Unit

        override fun stop() = Unit

        override fun setSpeed(factor: Float) = Unit

        override fun setEarpiece(on: Boolean) {
            moves += on
        }

        override fun clearNext() = Unit

        override fun holdAtEnd(hold: Boolean) = Unit
    }

    private val out = Out()

    @Before
    fun addTheSensor() = sensors.addSensor(proximity)

    private fun distance(cm: Float) = sensors.sendSensorEventToListeners(
        SensorEventBuilder.newBuilder().setSensor(proximity).setValues(floatArrayOf(cm)).build()
    )

    private fun plug(vararg types: Int) =
        audio.setOutputDevices(types.map { AudioDeviceInfoBuilder.newBuilder().setType(it).build() })

    @Test
    fun nearAndFar() {
        plug(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER)
        val router = EarpieceRouter(context, out)
        router.start()
        distance(5f)
        assertEquals(emptyList<Boolean>(), out.moves)
        distance(0f)
        distance(1f)
        assertTrue(router.atEar.value)
        distance(5f)
        assertEquals(listOf(true, false), out.moves)
    }

    @Test
    fun stoppingAtTheEarGoesBackToTheSpeaker() {
        plug(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER)
        val router = EarpieceRouter(context, out)
        router.start()
        distance(0f)
        router.stop()
        assertEquals(listOf(true, false), out.moves)
        distance(0f)
        assertFalse("not listening any more", router.atEar.value)
    }

    @Test
    fun withHeadphonesNothingChanges() {
        val headsets = listOf(
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_USB_DEVICE,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
            AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_BLE_SPEAKER,
            AudioDeviceInfo.TYPE_HEARING_AID
        )
        for (headset in headsets) {
            plug(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, headset)
            val router = EarpieceRouter(context, out)
            router.start()
            distance(0f)
            assertFalse("type $headset", router.atEar.value)
            router.stop()
        }
        assertEquals(emptyList<Boolean>(), out.moves)
    }
}

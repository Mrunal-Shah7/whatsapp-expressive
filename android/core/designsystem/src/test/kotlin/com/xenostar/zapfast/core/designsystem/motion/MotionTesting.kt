@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.xenostar.zapfast.core.designsystem.motion

import android.content.Context
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.test.core.app.ApplicationProvider
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import org.robolectric.Shadows.shadowOf

/** Switches the phone's "Remove animations" on (0) or off (1) while a test runs. */
fun setAnimatorScale(scale: Float) {
    val resolver = ApplicationProvider.getApplicationContext<Context>().contentResolver
    Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, scale)
    resolver.notifyChange(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), null)
    shadowOf(Looper.getMainLooper()).idle()
}

/** The expressive scheme, writing down which speeds the content asks for. */
class RecordingMotion : MotionScheme {
    private val real = MotionScheme.expressive()
    val asked = mutableSetOf<String>()

    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = real.defaultSpatialSpec<T>().also {
        asked +=
            "default"
    }

    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = real.fastSpatialSpec<T>().also { asked += "fast" }

    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = real.slowSpatialSpec<T>().also { asked += "slow" }

    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> =
        real.defaultEffectsSpec<T>().also { asked += "default effects" }

    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = real.fastEffectsSpec<T>().also {
        asked +=
            "fast effects"
    }

    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> = real.slowEffectsSpec<T>().also {
        asked +=
            "slow effects"
    }
}

/** ZapTheme with [motion] in place of its own scheme. */
@Composable
fun RecordingTheme(motion: RecordingMotion, content: @Composable () -> Unit) = ZapTheme(source = SchemeSource.Preview) {
    MaterialExpressiveTheme(motionScheme = motion, content = content)
}

package com.xenostar.zapfast.core.designsystem.motion

import android.content.ContentResolver
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme

/**
 * Whether the phone's "Remove animations" is on (animator duration scale 0), followed while the app runs (spec 005,
 * "Motion").
 */
@Composable
internal fun rememberReduceMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    var reduced by remember(resolver) { mutableStateOf(readReduceMotion(resolver)) }
    DisposableEffect(resolver) {
        val observer =
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    reduced = readReduceMotion(resolver)
                }
            }
        resolver.registerContentObserver(
            Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
            false,
            observer
        )
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    return reduced
}

internal fun readReduceMotion(resolver: ContentResolver): Boolean =
    Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

/** DESIGN §7's three speeds: small controls, most movement, and hero shapes and screen changes. */
enum class ZapSpeed { Fast, Default, Slow }

/** The motion scheme's spatial spring (position, size, shape), or an instant change under reduced motion. */
@Composable
fun <T> zapSpatial(speed: ZapSpeed = ZapSpeed.Default): FiniteAnimationSpec<T> {
    if (ZapTheme.state.reduceMotion) return snap()
    val scheme = MaterialTheme.motionScheme
    return when (speed) {
        ZapSpeed.Fast -> scheme.fastSpatialSpec()
        ZapSpeed.Default -> scheme.defaultSpatialSpec()
        ZapSpeed.Slow -> scheme.slowSpatialSpec()
    }
}

/** The motion scheme's effects spring (colour, opacity), or an instant change under reduced motion. */
@Composable
fun <T> zapEffects(speed: ZapSpeed = ZapSpeed.Default): FiniteAnimationSpec<T> {
    if (ZapTheme.state.reduceMotion) return snap()
    val scheme = MaterialTheme.motionScheme
    return when (speed) {
        ZapSpeed.Fast -> scheme.fastEffectsSpec()
        ZapSpeed.Default -> scheme.defaultEffectsSpec()
        ZapSpeed.Slow -> scheme.slowEffectsSpec()
    }
}

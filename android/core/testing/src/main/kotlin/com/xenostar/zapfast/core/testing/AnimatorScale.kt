package com.xenostar.zapfast.core.testing

import android.content.Context
import android.os.Looper
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import org.robolectric.Shadows.shadowOf

/** Switches the phone's "Remove animations" on (0) or off (1) while a test runs. */
fun setAnimatorScale(scale: Float) {
    val resolver = ApplicationProvider.getApplicationContext<Context>().contentResolver
    Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, scale)
    resolver.notifyChange(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), null)
    shadowOf(Looper.getMainLooper()).idle()
}

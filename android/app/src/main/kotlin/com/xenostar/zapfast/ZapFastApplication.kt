package com.xenostar.zapfast

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/**
 * Hilt's root. It starts nothing: the connection service starts the core when ZapFast's screen opens, at boot and
 * after an update (TRD §6.3, change 006).
 */
@HiltAndroidApp
class ZapFastApplication : Application()

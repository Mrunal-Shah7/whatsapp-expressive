package com.xenostar.zapfast

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/** Hilt's root. Nothing heavy runs here: the core starts in the connection service (TRD §6.3, §13). */
@HiltAndroidApp
class ZapFastApplication : Application()

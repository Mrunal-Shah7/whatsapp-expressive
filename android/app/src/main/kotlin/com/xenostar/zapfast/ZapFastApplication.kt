package com.xenostar.zapfast

import android.app.Application
import com.xenostar.zapfast.core.data.LinkRepository
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

/**
 * Hilt's root. It starts the core (change 004); `start()` returns at once and the work runs off the main thread.
 * Build-order item 5 moves the start into the connection service (TRD §6.3).
 */
@HiltAndroidApp
class ZapFastApplication : Application() {
    @Inject lateinit var links: LinkRepository

    override fun onCreate() {
        super.onCreate()
        links.start()
    }
}

package com.xenostar.zapfast

import android.app.Application
import android.content.ComponentCallbacks2
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.memory.MemoryCache
import com.xenostar.zapfast.core.data.ProcessAppForeground
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

/**
 * Hilt's root. It starts nothing: the connection service starts the core when ZapFast's screen opens, at boot and
 * after an update (TRD §6.3, change 006). It gives Coil its loader (change 019): a memory cache of a quarter of the
 * heap and no disk cache, since received files are already on disk, cleared when Android asks for memory (TRD §7.4).
 */
@HiltAndroidApp
class ZapFastApplication :
    Application(),
    SingletonImageLoader.Factory {
    @Inject lateinit var foreground: ProcessAppForeground

    override fun onCreate() {
        super.onCreate()
        foreground.observe()
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader = ImageLoader.Builder(context)
        .memoryCache { MemoryCache.Builder().maxSizePercent(context, MEMORY_SHARE).build() }
        .diskCache(null)
        .build()

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) SingletonImageLoader.get(this).memoryCache?.clear()
    }

    private companion object {
        const val MEMORY_SHARE = 0.25
    }
}

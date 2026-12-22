package com.xenostar.zapfast.core.designsystem.theme

import androidx.annotation.VisibleForTesting

/** The theme choice of PRD F-SET-3. Until Settings › Appearance exists (item 28), the app passes the defaults. */
enum class ThemeMode { System, Light, Dark }

/** The theme's two inputs: light or dark, and the AMOLED switch (PRD D-19). */
data class ThemePrefs(val mode: ThemeMode = ThemeMode.System, val amoled: Boolean = false)

/** Where the colours come from (change 024). */
sealed interface SchemeSource {
    /** The phone's accent colour and contrast setting: the app. */
    data object Wallpaper : SchemeSource

    /** DESIGN §3.3's sample scheme, always at standard contrast: previews and most screenshot tests. */
    data object Preview : SchemeSource

    /**
     * The app's own scheme from a fixed [accent] (null: ZapFast's green) and [contrast] 0..1, in place of the phone's.
     */
    @VisibleForTesting
    data class Fixed(val accent: Int?, val contrast: Double) : SchemeSource
}

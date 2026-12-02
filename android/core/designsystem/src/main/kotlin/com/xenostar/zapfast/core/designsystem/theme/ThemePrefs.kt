package com.xenostar.zapfast.core.designsystem.theme

/** The theme choice of PRD F-SET-3. Until Settings › Appearance exists (item 28), the app passes the defaults. */
enum class ThemeMode { System, Light, Dark }

/** The theme's two inputs: light or dark, and the AMOLED switch (PRD D-19). */
data class ThemePrefs(val mode: ThemeMode = ThemeMode.System, val amoled: Boolean = false)

/** Where the colours come from: the wallpaper in the app; DESIGN §3.3's preview scheme in previews and tests. */
enum class SchemeSource { Wallpaper, Preview }

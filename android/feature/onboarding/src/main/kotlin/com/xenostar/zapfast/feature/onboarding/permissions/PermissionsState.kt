package com.xenostar.zapfast.feature.onboarding.permissions

/** A permission card's form (spec 007, Permissions). */
enum class CardState { Ask, Allowed, Declined, OpenSettings }

/** The API level that brought the notification permission (Android 13). */
const val NOTIFICATION_PERMISSION_SDK = 33

/**
 * The notifications card. From Android 13: allowed when granted; "Open settings" once Android no longer shows the
 * dialog; else "Allow". On Android 12: allowed when ZapFast's notifications are on, else "Allow" (which opens the
 * settings).
 */
fun notificationsCard(sdk: Int, granted: Boolean, enabled: Boolean, deniedForGood: Boolean): CardState = when {
    sdk < NOTIFICATION_PERMISSION_SDK -> if (enabled) CardState.Allowed else CardState.Ask
    granted -> CardState.Allowed
    deniedForGood -> CardState.OpenSettings
    else -> CardState.Ask
}

/** The battery card: allowed when exempt; "Not allowed…" after "Not now" or a refusal; else the full card. */
fun batteryCard(exempt: Boolean, declined: Boolean): CardState = when {
    exempt -> CardState.Allowed
    declined -> CardState.Declined
    else -> CardState.Ask
}

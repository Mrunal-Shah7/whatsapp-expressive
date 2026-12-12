package com.xenostar.zapfast.feature.onboarding

/**
 * The onboarding screens' back-stack keys (change 007). Plain objects, rebuilt from the two stored flags at each start
 * (plain keys, not serializable ones: plan 015's departure from TRD §6.5).
 */
sealed interface OnboardingKey

data object WelcomeKey : OnboardingKey

data object PermissionsKey : OnboardingKey

data object LinkKey : OnboardingKey

data object SyncKey : OnboardingKey

/** The app's main shell once linked: the chat list and the other destinations (change 015). */
data object MainKey : OnboardingKey

/** Where the app opens (spec 007, "Where the app opens"): linked always wins, then the acknowledgment. */
fun startKey(acknowledged: Boolean, linked: Boolean): OnboardingKey = when {
    linked -> MainKey
    acknowledged -> LinkKey
    else -> WelcomeKey
}

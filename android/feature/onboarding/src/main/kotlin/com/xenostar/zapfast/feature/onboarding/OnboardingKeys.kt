package com.xenostar.zapfast.feature.onboarding

/**
 * The onboarding screens' back-stack keys (change 007). Plain objects, rebuilt from the two stored flags at each start
 * (item 7 brings serializable keys, TRD §6.5).
 */
sealed interface OnboardingKey

data object WelcomeKey : OnboardingKey

data object PermissionsKey : OnboardingKey

data object LinkKey : OnboardingKey

data object SyncKey : OnboardingKey

data object HomeKey : OnboardingKey

/** Where the app opens (spec 007, "Where the app opens"): linked always wins, then the acknowledgment. */
fun startKey(acknowledged: Boolean, linked: Boolean): OnboardingKey = when {
    linked -> HomeKey
    acknowledged -> LinkKey
    else -> WelcomeKey
}

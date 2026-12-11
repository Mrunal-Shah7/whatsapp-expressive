package com.xenostar.zapfast.feature.onboarding.link

import javax.inject.Inject
import javax.inject.Singleton

/**
 * The calling code of the owner's last code request, so Syncing can set it apart in the number (spec 007). Memory
 * only; null when no code was asked for (a QR link).
 */
@Singleton
class EnteredCountry @Inject constructor() {
    @Volatile
    var code: String? = null
}

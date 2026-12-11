package com.xenostar.zapfast.feature.onboarding.sync

/**
 * The account's number as Syncing shows it (spec 007): "+<code> <rest>" when it starts with the calling code the owner
 * entered, else "+<digits>"; null until the core reports it. Shown on screen only.
 */
fun displayNumber(digits: String?, enteredCode: String?): String? = when {
    digits == null -> null

    !enteredCode.isNullOrEmpty() && digits.length > enteredCode.length && digits.startsWith(enteredCode) ->
        "+$enteredCode ${digits.substring(enteredCode.length)}"

    else -> "+$digits"
}

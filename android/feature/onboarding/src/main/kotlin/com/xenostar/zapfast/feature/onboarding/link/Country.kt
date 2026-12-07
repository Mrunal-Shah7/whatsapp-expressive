package com.xenostar.zapfast.feature.onboarding.link

import androidx.annotation.StringRes
import com.xenostar.zapfast.feature.onboarding.R

/** A country of the pairing-code tab's short list (intent question 5): its calling code and its name. */
data class Country(val code: String, @param:StringRes val name: Int)

/** "Other code…": the owner types the calling code. */
val OTHER_COUNTRY = Country(code = "", name = R.string.country_other)

/** The list in the spec's order, India first and the default, then "Other code…". */
val COUNTRIES: List<Country> =
    listOf(
        Country("91", R.string.country_india),
        Country("1", R.string.country_us_canada),
        Country("44", R.string.country_uk),
        Country("971", R.string.country_uae),
        Country("61", R.string.country_australia),
        Country("65", R.string.country_singapore),
        Country("49", R.string.country_germany),
        OTHER_COUNTRY
    )

/** The number field keeps digits only, at most 15 (change 004). */
fun phoneDigits(input: String): String = input.filter(Char::isDigit).take(MAX_DIGITS)

/** "Other code…" keeps digits only, at most 3. */
fun otherCode(input: String): String = input.filter(Char::isDigit).take(MAX_CODE_DIGITS)

/** The digits sent to the core: the calling code, then the number without one leading 0. */
fun fullNumber(countryCode: String, national: String): String = countryCode + national.removePrefix("0")

/** A request needs 8 to 15 digits in total and no request pending (change 004). */
fun canRequest(digits: String, pending: Boolean): Boolean = digits.length in MIN_DIGITS..MAX_DIGITS && !pending

const val MIN_DIGITS = 8
const val MAX_DIGITS = 15
private const val MAX_CODE_DIGITS = 3

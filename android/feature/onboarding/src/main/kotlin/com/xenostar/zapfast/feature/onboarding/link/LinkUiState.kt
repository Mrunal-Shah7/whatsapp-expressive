package com.xenostar.zapfast.feature.onboarding.link

/** The Link screen's tabs; both show the same pairing session. */
enum class LinkTab { Code, Qr }

/** The pairing code on screen and the seconds left before it is renewed. [toString] never prints the code. */
data class ShownCode(val text: String, val secondsLeft: Int) {
    override fun toString(): String = "ShownCode(<redacted>, secondsLeft=$secondsLeft)"
}

/** The QR on screen and the seconds left before it rotates (null when WhatsApp gave no lifetime). */
data class ShownQr(val payload: String, val secondsLeft: Int?) {
    override fun toString(): String = "ShownQr(<redacted>, secondsLeft=$secondsLeft)"
}

/**
 * What Link shows (spec 007). [failure] is the reason for "Can't connect"; [error] the reason a code request failed.
 * The number, the code and the QR are never written to saved state, and [toString] prints none of them.
 */
data class LinkUiState(
    val tab: LinkTab = LinkTab.Code,
    val country: Country = COUNTRIES.first(),
    val otherCode: String = "",
    val number: String = "",
    val pending: Boolean = false,
    val code: ShownCode? = null,
    val codeExpired: Boolean = false,
    val qr: ShownQr? = null,
    val status: LinkStatusLine = LinkStatusLine.Starting,
    val failure: String? = null,
    val error: String? = null,
    val ready: Boolean = false
) {
    /** The calling code in use: the country's, or the one typed under "Other code…". */
    val countryCode: String get() = if (country == OTHER_COUNTRY) otherCode else country.code

    /** "Get code" is enabled: the length fits, the core takes a request, and none is pending. */
    val canGetCode: Boolean
        get() = ready && countryCode.isNotEmpty() && canRequest(fullNumber(countryCode, number), pending)

    /** The QR tile shows the QR only while waiting for the phone (row 3); else the status. */
    val qrShown: Boolean get() = qr != null && (status == LinkStatusLine.Waiting || status == LinkStatusLine.Asking)

    override fun toString(): String =
        "LinkUiState(tab=$tab, pending=$pending, code=$code, codeExpired=$codeExpired, qr=$qr, status=$status, " +
            "ready=$ready, error=${error != null})"
}

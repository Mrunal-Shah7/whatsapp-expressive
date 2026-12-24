package com.xenostar.zapfast.core.model

import java.text.Normalizer
import java.util.Locale

/** Finding a chat by its name (plan 030, built by change 022): case and accents do not matter. */
object ChatSearch {
    private val marks = Regex("\\p{Mn}+")

    fun matches(name: String, query: String): Boolean = plain(query.trim()) in plain(name)

    private fun plain(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD).replace(marks, "").lowercase(Locale.ROOT)
}

package com.xenostar.zapfast.core.data.media

private const val LONGEST = 120
private const val LONGEST_EXTENSION = 16

/** Marks that turn the reading direction: "photo\u202Egpj.exe" would read as a picture's name. */
private val DirectionMarks = setOf('\u200E', '\u200F', '\u061C') + ('\u202A'..'\u202E') + ('\u2066'..'\u2069')

/** Names for files that others chose (plan 028, "Safe names"). */
internal object SafeNames {
    /** [name] without what a file's name must not hold, at most 120 characters; null when nothing is left. */
    fun clean(name: String?): String? {
        val kept = name.orEmpty()
            .filterNot { it == '/' || it == '\\' || it.isISOControl() || it in DirectionMarks }
            .trim { it.isWhitespace() || it == '.' }
        if (kept.length <= LONGEST) return kept.ifEmpty { null }
        val extension = kept.substringAfterLast('.', "").takeIf { it.length in 1..LONGEST_EXTENSION }
        val end = extension?.let { ".$it" }.orEmpty()
        var stem = kept.take(LONGEST - end.length)
        // Not half of an emoji.
        if (stem.last().isHighSurrogate()) stem = stem.dropLast(1)
        return stem.trimEnd(' ', '.') + end
    }
}

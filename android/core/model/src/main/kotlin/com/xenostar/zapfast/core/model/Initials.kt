package com.xenostar.zapfast.core.model

/**
 * Initials (spec 005, question 4): the first letter of the first and the last word that start with a letter,
 * upper-cased; one letter for one such word; null when there is none.
 */
fun initialsOf(name: String): String? {
    val words = name.trim().split(Regex("""\s+""")).filter { it.isNotEmpty() && Character.isLetter(it.codePointAt(0)) }
    if (words.isEmpty()) return null
    fun first(word: String) = String(Character.toChars(word.codePointAt(0))).uppercase()
    return if (words.size == 1) first(words.single()) else first(words.first()) + first(words.last())
}

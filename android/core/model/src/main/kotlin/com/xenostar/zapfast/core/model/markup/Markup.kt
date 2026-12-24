// A line-by-line port of the core's parser: its loops, early returns, byte values and branches are kept as the
// Rust has them, so it can be read against it at each upstream sync (plan 016, "Markup port").
@file:Suppress(
    "MagicNumber",
    "LoopWithTooManyJumpStatements",
    "ReturnCount",
    "CyclomaticComplexMethod",
    "NestedBlockDepth",
    "LongMethod",
    "ComplexCondition",
    "TooManyFunctions"
)

package com.xenostar.zapfast.core.model.markup

/*
 * WhatsApp message markup, ported from the core's `src/markup.rs` and the `@all` token rules of `src/mentions.rs`
 * at core commit 28b0c8e (change 016; the owner chose a port over exposing the core's parser, 2026-12-13).
 * Check it against the core's at each upstream sync: `MarkupTest` holds the core's own cases.
 *
 * The scans work on the text's UTF-8 bytes, as the Rust does, so every index and every look-ahead is the same; only
 * the spans' text is turned back into strings. Character classes follow Rust's (`char::is_alphanumeric`,
 * `char::is_whitespace`), which differ from Java's.
 */

/** A mention the text names: [user] is the token after `@`, [name] what is shown for it. */
data class MarkupMention(val user: String, val name: String)

/** A run of text with one look. [quote] marks a quoted line's text, and its bar "▎ ". */
data class Span(
    val text: String,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val strike: Boolean = false,
    val mono: Boolean = false,
    val link: String? = null,
    val mention: Boolean = false,
    val quote: Boolean = false
)

/** The core's `ALL_USER`: the visible token of a mention of everyone, without the `@`. */
internal const val ALL_USER = "all"

/** The spans of [text], with [mentions] shown by name. */
fun parseMarkup(text: String, mentions: List<MarkupMention> = emptyList()): List<Span> = Markup.parse(text, mentions)

/** Plain text with mentions by name (`plain` in the core). */
fun plainMarkup(text: String, mentions: List<MarkupMention> = emptyList()): String =
    parseMarkup(text, mentions).joinToString("") { it.text }

/**
 * [text] as it was written, marks and all, with each mention spelled out by name (change 022, copying one message).
 * What is code stays as it is, as the parser leaves it.
 */
fun nameMentions(text: String, mentions: List<MarkupMention>): String =
    if (mentions.isEmpty()) text else Markup.nameMentions(text, mentions)

internal object Markup {
    /** Bytes the scans have read; the tests count them (the core's `READS`, #1177). */
    @JvmStatic internal var reads: Long = 0

    private fun tally(read: Int) {
        reads += read
    }

    fun parse(text: String, mentions: List<MarkupMention>): List<Span> {
        val spans = mutableListOf<Span>()
        var inBlock = false
        var first = true
        for (line in text.split('\n')) {
            if (!first) spans += Span("\n")
            first = false
            val trimmed = rustTrimEnd(line)
            if (rustTrim(trimmed) == "```") {
                inBlock = !inBlock
                continue
            }
            if (inBlock) {
                spans += Span(line, mono = true)
                continue
            }
            var quote = false
            var content = line
            if (content.startsWith("> ")) {
                quote = true
                content = content.substring(2)
                spans += Span("▎ ", quote = true)
            }
            val body = rustTrimStart(content)
            val indent = content.substring(0, content.length - body.length)
            val bullet = listOf("* ", "- ", "• ", "◦ ").firstOrNull { body.startsWith(it) }
            if (bullet != null) {
                spans += Span("$indent•  ", quote = quote)
                content = body.substring(bullet.length)
            }
            for (span in inline(content)) {
                val quoted = span.copy(quote = quote)
                if (quoted.mono) spans += quoted else spans += linkAndMention(quoted, mentions)
            }
        }
        return spans
    }

    fun nameMentions(text: String, mentions: List<MarkupMention>): String {
        var inBlock = false
        return text.split('\n').joinToString("\n") { line ->
            when {
                rustTrim(rustTrimEnd(line)) == "```" -> line.also { inBlock = !inBlock }
                inBlock -> line
                else -> nameInLine(line, mentions)
            }
        }
    }

    private fun nameInLine(line: String, mentions: List<MarkupMention>): String {
        val out = StringBuilder()
        var plainStart = 0
        fun plainUntil(end: Int) {
            if (end > plainStart) {
                linkAndMention(Span(line.substring(plainStart, end)), mentions).forEach { out.append(it.text) }
            }
        }
        var i = 0
        while (i < line.length) {
            val fence = listOf("```", "`").firstOrNull { line.startsWith(it, i) }
            val close = fence?.let { line.indexOf(it, i + it.length) } ?: -1
            if (fence != null && close > i + fence.length) {
                plainUntil(i)
                out.append(line, i, close + fence.length)
                i = close + fence.length
                plainStart = i
            } else {
                i++
            }
        }
        plainUntil(line.length)
        return out.toString()
    }

    /** Inline markers within one line. */
    private fun inline(line: String): List<Span> {
        val chars = line.codePoints().toArray()
        val spans = mutableListOf<Span>()
        val run = StringBuilder()
        val flags = BooleanArray(3)
        fun flush() {
            if (run.isNotEmpty()) {
                spans += Span(run.toString(), bold = flags[0], italic = flags[1], strike = flags[2])
                run.setLength(0)
            }
        }
        fun string(from: Int, to: Int) = String(chars, from, to - from)
        val literal = inLinks(line)
        val lastCloser = lastClosers(chars, literal)
        fun triple(at: Int) = at + 2 < chars.size && chars[at] == '`'.code && chars[at + 1] == '`'.code &&
            chars[at + 2] == '`'.code
        var i = 0
        while (i < chars.size) {
            val c = chars[i]
            if (triple(i)) {
                val close = (i + 3 until chars.size).firstOrNull { triple(it) }
                if (close != null && close > i + 3) {
                    flush()
                    spans += Span(string(i + 3, close), mono = true)
                    i = close + 3
                    continue
                }
            }
            if (c == '`'.code) {
                val found = (i + 1 until chars.size).firstOrNull { chars[it] == '`'.code }
                if (found != null && found > i + 1) {
                    flush()
                    spans += Span(string(i + 1, found), mono = true)
                    i = found + 1
                    continue
                }
            }
            val index = MARKERS.indexOf(c)
            if (index >= 0 && !literal[i]) {
                if (flags[index]) {
                    if (isCloser(chars, i)) {
                        flush()
                        flags[index] = false
                        i++
                        continue
                    }
                } else if (isOpener(chars, i) && (lastCloser[index] ?: -1) > i) {
                    flush()
                    flags[index] = true
                    i++
                    continue
                }
            }
            run.appendCodePoint(c)
            i++
        }
        flush()
        return spans
    }

    private val MARKERS = intArrayOf('*'.code, '_'.code, '~'.code)

    /** Where `*`, `_` and `~` last close in the line; markers inside a web address close nothing. */
    internal fun lastClosers(chars: IntArray, literal: BooleanArray): Array<Int?> = Array(3) { index ->
        (chars.indices.reversed()).firstOrNull { j ->
            chars[j] == MARKERS[index] && !literal[j] && isCloser(chars, j)
        }
    }

    /** Which characters (code points) of [line] belong to a web address. */
    private fun inLinks(line: String): BooleanArray {
        val text = Utf8(line)
        val literal = ArrayList<Boolean>(line.length)
        var wordStart: Int? = null
        fun mark(start: Int, end: Int) {
            val word = Utf8(text.str(start, end))
            val wordChars = word.charCount(0, word.size)
            repeat(wordChars) { literal += false }
            if (word.bytes.none { it == '*'.code.toByte() || it == '_'.code.toByte() || it == '~'.code.toByte() }) {
                return
            }
            val first = (0 until word.size).firstOrNull { isAsciiAlphanumeric(word.bytes[it]) }
            val http = word.asciiLowercase().indexOf("http").takeIf { it >= 0 }
            val base = literal.size - wordChars
            val scan = LinkScan()
            var covered = 0
            for (offset in listOfNotNull(first, http)) {
                if (offset < covered) continue
                val before = word.prevCodePoint(offset)
                if (before != null && isAlphanumeric(before)) continue
                val found = scan.linkAt(word, offset) ?: continue
                val from = base + word.charCount(0, offset)
                val to = base + word.charCount(0, found.first)
                for (k in from until to) literal[k] = true
                covered = found.first
            }
        }
        var at = 0
        while (at < text.size) {
            val c = text.codePointAt(at)
            if (isWhitespace(c)) {
                wordStart?.let { mark(it, at) }
                wordStart = null
                literal += false
            } else if (wordStart == null) {
                wordStart = at
            }
            at += text.codePointLength(at)
        }
        wordStart?.let { mark(it, text.size) }
        return literal.toBooleanArray()
    }

    internal fun isOpener(chars: IntArray, i: Int): Boolean {
        val beforeOk = i == 0 || !isAlphanumeric(chars[i - 1])
        val afterOk = i + 1 < chars.size && !isWhitespace(chars[i + 1]) && chars[i + 1] != chars[i]
        return beforeOk && afterOk
    }

    internal fun isCloser(chars: IntArray, i: Int): Boolean {
        val beforeOk = i > 0 && !isWhitespace(chars[i - 1]) && chars[i - 1] != chars[i]
        val afterOk = i + 1 >= chars.size || !isAlphanumeric(chars[i + 1])
        return beforeOk && afterOk
    }

    /** Splits a plain span around web addresses, phone numbers and mentions. */
    // A port of one Rust function, kept whole so it can be read against it.
    @Suppress("CyclomaticComplexMethod", "LongMethod", "NestedBlockDepth", "LoopWithTooManyJumpStatements")
    private fun linkAndMention(span: Span, mentions: List<MarkupMention>): List<Span> {
        val out = mutableListOf<Span>()
        val text = Utf8(span.text)
        val bytes = text.bytes
        var plainStart = 0
        var i = 0
        val scan = LinkScan()
        var numberReadUntil = 0
        while (i < text.size) {
            if (!text.isCharBoundary(i)) {
                i++
                continue
            }
            val before = text.prevCodePoint(i)
            val atBoundary = before == null || !isAlphanumeric(before)
            if (atBoundary) {
                val b = bytes[i]
                if (isAsciiDigit(b) || b == '+'.code.toByte() || b == '('.code.toByte()) {
                    val date = dateEnd(text, i)
                    if (date != null) {
                        i = date
                        continue
                    }
                    if (i >= numberReadUntil) {
                        val (end, digits, valid) = phoneAt(text, i)
                        if (valid) {
                            pushPlain(out, span, text.str(plainStart, i))
                            out += Span(
                                text.str(i, end),
                                link = "tel:$digits",
                                bold = span.bold,
                                italic = span.italic,
                                strike = span.strike,
                                quote = span.quote
                            )
                            plainStart = end
                            i = end
                            continue
                        }
                        if (digits.isEmpty()) {
                            i = maxOf(end, i + 1)
                            continue
                        }
                        if (digits.length > 15 && !text.startsWith(end, "@")) {
                            i = end
                            continue
                        }
                        numberReadUntil = end
                        if (b == '('.code.toByte() && end > i) {
                            val digitsAt = (i + 1 until end).firstOrNull { isAsciiDigit(bytes[it]) }
                            if (digitsAt != null) {
                                i = digitsAt
                                continue
                            }
                        }
                    }
                }
                if (b == '@'.code.toByte()) {
                    val found = mentionAt(text, i, mentions)
                    if (found != null) {
                        pushPlain(out, span, text.str(plainStart, i))
                        out += Span("@${found.second.name}", mention = true, quote = span.quote)
                        plainStart = found.first
                        i = found.first
                        continue
                    }
                }
                if (isAsciiAlphanumeric(b)) {
                    val found = scan.linkAt(text, i)
                    if (found != null) {
                        pushPlain(out, span, text.str(plainStart, i))
                        out += Span(
                            text.str(i, found.first),
                            link = found.second,
                            bold = span.bold,
                            italic = span.italic,
                            strike = span.strike,
                            quote = span.quote
                        )
                        plainStart = found.first
                        i = found.first
                        continue
                    }
                }
            }
            i++
        }
        pushPlain(out, span, text.str(plainStart, text.size))
        return out
    }

    /** Where an ISO date that starts at [at] ends, as `2026-10-01` or `(2026-10-01)`. */
    internal fun dateEnd(text: Utf8, at: Int): Int? {
        val dateAt = at + if (text.startsWith(at, "(")) 1 else 0
        if (dateAt + 10 > text.size) return null
        val d = text.bytes
        fun digits(from: Int, to: Int) = (from until to).all { isAsciiDigit(d[dateAt + it]) }
        val ok = d[dateAt + 4] == '-'.code.toByte() && d[dateAt + 7] == '-'.code.toByte() &&
            digits(0, 4) && digits(5, 7) && digits(8, 10)
        return if (ok) dateAt + 10 else null
    }

    /** A phone candidate: its end, its digits (with "+" when it starts with one) and whether it is a number. */
    internal fun phoneAt(text: Utf8, at: Int): Triple<Int, String, Boolean> {
        dateEnd(text, at)?.let { return Triple(it, "", false) }
        var end = at
        val digits = StringBuilder()
        var offset = at
        while (offset < text.size) {
            val c = text.codePointAt(offset)
            if (c in '0'.code..'9'.code) {
                digits.appendCodePoint(c)
            } else if (c == '+'.code || c == ' '.code || c == '-'.code || c == '('.code || c == ')'.code) {
                if (c == '+'.code && offset != at) break
            } else {
                break
            }
            offset += text.codePointLength(offset)
            end = offset
        }
        val runEnd = end
        tally(end - at)
        while (end > at &&
            text.bytes[end - 1].let { it == ' '.code.toByte() || it == '-'.code.toByte() || it == '('.code.toByte() }
        ) {
            end -= 1
        }
        val following = if (end < text.size) text.codePointAt(end) else null
        val valid = digits.length in 7..15 &&
            (following == null || (!isAsciiAlphanumericCp(following) && following != '@'.code))
        val number = if (text.startsWith(at, "+")) "+$digits" else digits.toString()
        return Triple(if (digits.isEmpty()) runEnd else end, number, valid)
    }

    private fun pushPlain(out: MutableList<Span>, template: Span, text: String) {
        if (text.isNotEmpty()) out += template.copy(text = text, link = null, mention = false)
    }

    private fun mentionAt(text: Utf8, at: Int, mentions: List<MarkupMention>): Pair<Int, MarkupMention>? {
        val everyone = everyoneTokenEnd(text, at)
        if (everyone != null) {
            val mention = mentions.firstOrNull { it.user == ALL_USER }
            if (mention != null) return everyone to mention
        }
        var end = at + 1
        while (end < text.size && isAsciiDigit(text.bytes[end])) end++
        val digits = text.str(at + 1, end)
        tally(digits.length)
        if (digits.length < 5) return null
        val mention = mentions.firstOrNull { it.user == digits } ?: return null
        return end to mention
    }

    /** End byte of an `@all` token whose `@` is at [at] (`mentions.rs`, `everyone_token_end`). */
    internal fun everyoneTokenEnd(text: Utf8, at: Int): Int? {
        if (!text.startsWith(at, "@") || !boundaryBefore(text, at)) return null
        if (!text.startsWith(at + 1, ALL_USER)) return null
        val end = at + 1 + ALL_USER.length
        val next = if (end < text.size) text.codePointAt(end) else null
        return if (next == null || (next != '_'.code && !isAlphanumeric(next))) end else null
    }

    /** ASCII letters and digits, and `_ @ . + -`, keep an `@` from starting a mention. */
    private fun boundaryBefore(text: Utf8, at: Int): Boolean {
        val prev = text.prevCodePoint(at) ?: return true
        return !isAsciiAlphanumericCp(prev) && prev !in BOUNDARY_BLOCKERS
    }

    private val BOUNDARY_BLOCKERS = setOf('_'.code, '@'.code, '.'.code, '+'.code, '-'.code)

    /** What [linkAndMention] has read of the text so far (`LinkScan` in the core). */
    private class LinkScan {
        val tokens = Tokens()
        val atSign = SearchMemo()
        val slash = SearchMemo()
        var host: Triple<Int, Int, Boolean>? = null
        var hostStop: Pair<Int, Int>? = null
        var hostName: Triple<Int, Int, Boolean>? = null
        var notAHostBefore = 0

        /** A mail address or a site at [at], a letter or digit: its end and its target. */
        fun linkAt(text: Utf8, at: Int): Pair<Int, String>? {
            val end = tokens.strippedEnd(text, at)
            val tokenLength = end - at
            if (tokenLength < 4) return null
            val token by lazy(LazyThreadSafetyMode.NONE) { text.str(at, end) }
            fun starts(scheme: String) = tokenLength >= scheme.length &&
                (0 until scheme.length).all { asciiLower(text.bytes[at + it]) == scheme[it].code.toByte() }
            if (starts("http://") || starts("https://")) return if (tokenLength > 8) end to token else null
            if (starts("www.")) return end to "https://$token"
            if (starts("mailto:")) return end to token
            val at1 = nextByte(text, at, '@'.code.toByte(), atSign)?.takeIf { it < end }
            val slash1 = nextByte(text, at, '/'.code.toByte(), slash)
            if (at1 != null && (slash1 == null || slash1 > at1) && hostIs(text, at1 + 1, end)) {
                return end to "mailto:$token"
            }
            if (at >= notAHostBefore) {
                val hostEnd = slash1?.takeIf { it < end } ?: end
                val until = hostFrom(text, at, hostEnd)
                if (until == null) return end to "https://$token"
                notAHostBefore = maxOf(notAHostBefore, until)
            }
            return null
        }

        fun hostIs(text: Utf8, from: Int, end: Int): Boolean {
            host?.let { (askedFrom, askedEnd, isHost) -> if (askedFrom == from && askedEnd == end) return isHost }
            val stop = hostStop?.takeIf { it.first == from }?.second
                ?: hostStopsAt(text, from).also { hostStop = from to it }
            val isHost = if (stop < end) {
                text.bytes[stop] == ':'.code.toByte() && hostNameIs(text, from, stop)
            } else {
                hostFrom(text, from, end) == null
            }
            host = Triple(from, end, isHost)
            return isHost
        }

        fun hostNameIs(text: Utf8, from: Int, colon: Int): Boolean {
            hostName?.let { (askedFrom, askedColon, isHost) ->
                if (askedFrom == from && askedColon == colon) return isHost
            }
            val isHost = hostFrom(text, from, colon) == null
            hostName = Triple(from, colon, isHost)
            return isHost
        }
    }

    /** Where a search for a byte last started and what it found. */
    private class SearchMemo {
        var from = -1
        var found: Int? = null
        var asked = false
    }

    /** The next [byte] at or after [at]; the last search still holds from where it started on. */
    private fun nextByte(text: Utf8, at: Int, byte: Byte, last: SearchMemo): Int? {
        val stale = !last.asked || at < last.from || (last.found?.let { it < at } ?: false)
        if (stale) {
            var found: Int? = null
            for (k in at until text.size) {
                if (text.bytes[k] == byte) {
                    found = k
                    break
                }
            }
            tally((found ?: text.size) - at)
            last.from = at
            last.found = found
            last.asked = true
        }
        return last.found
    }

    /**
     * Whether `text[start, end)` is a host: null when it is, otherwise a position up to which nothing that starts
     * earlier is a host either (the core's `Err(until)`).
     */
    // A port of one Rust function, kept whole.
    @Suppress("ReturnCount", "CyclomaticComplexMethod")
    private fun hostFrom(text: Utf8, start: Int, end: Int): Int? {
        val bytes = text.bytes
        if (start == end) return start + 1
        var at = start
        while (at < end) {
            val b = bytes[at]
            when {
                b == ':'.code.toByte() -> break

                b == '.'.code.toByte() -> {
                    if (at + 1 < end && (bytes[at + 1] == '.'.code.toByte() || bytes[at + 1] == '-'.code.toByte())) {
                        tally(at + 2 - start)
                        return at + 2
                    }
                    if (at > start && bytes[at - 1] == '-'.code.toByte()) {
                        tally(at + 1 - start)
                        return at + 1
                    }
                }

                b == '-'.code.toByte() && at == start -> {
                    tally(1)
                    return start + 1
                }

                isAsciiAlphanumeric(b) || b == '-'.code.toByte() -> Unit

                else -> {
                    tally(at + 1 - start)
                    return at + 1
                }
            }
            at++
        }
        val name = at
        tally(2 * (name - start))
        return when {
            isDomain(text.str(start, name)) -> null
            isAsciiAlphanumeric(bytes[start]) -> name
            else -> start + 1
        }
    }

    /** The first byte at or after [from] that is not a host's, or the end of the text. */
    private fun hostStopsAt(text: Utf8, from: Int): Int {
        var stop = from
        while (stop < text.size) {
            val b = text.bytes[stop]
            if (!(isAsciiAlphanumeric(b) || b == '-'.code.toByte() || b == '.'.code.toByte())) break
            stop++
        }
        tally(stop - from)
        return stop
    }

    /** The token of the last candidate, and where the tokens starting inside it end (`Tokens` in the core). */
    private class Tokens {
        var from = 0
        var end = 0
        var read = false
        var ends: IntArray? = null
        val stripped = mutableListOf<Pair<Int, Int>>()
        val closers = mutableListOf<Int>()

        fun strippedEnd(text: Utf8, at: Int): Int {
            if (!read || at < from || at >= end) readToken(text, at)
            val tokenEnd = ends?.let { it[at - from] } ?: end
            val found = stripped.binarySearch { it.first.compareTo(tokenEnd) }
            check(found >= 0) { "each end of the range is listed" }
            return stripped[found].second
        }

        // A port of one Rust function, kept whole.
        @Suppress("CyclomaticComplexMethod", "NestedBlockDepth", "LongMethod")
        fun readToken(text: Utf8, at: Int) {
            var parens = 0
            var squares = 0
            closers.clear()
            var tokenEnd = text.size
            var offset = at
            loop@ while (offset < text.size) {
                val c = text.codePointAt(offset)
                val bracket = c == '('.code || c == ')'.code || c == '['.code || c == ']'.code
                if (!bracket) {
                    if (isWhitespace(c) || c in TOKEN_STOPS) {
                        tokenEnd = offset
                        break@loop
                    }
                    offset += text.codePointLength(offset)
                    continue
                }
                val round = c == '('.code || c == ')'.code
                if (c == '('.code || c == '['.code) {
                    if (round) parens++ else squares++
                } else if ((if (round) parens else squares) > 0) {
                    if (round) parens-- else squares--
                    closers += offset
                } else {
                    tokenEnd = offset
                    break@loop
                }
                offset += 1
            }
            tally(tokenEnd - at)
            from = at
            end = tokenEnd
            read = true
            if (closers.isEmpty()) {
                ends = null
            } else {
                val list = IntArray(tokenEnd - at) { tokenEnd }
                for ((open, close) in listOf('(' to ')', '[' to ']')) {
                    var enclosing = tokenEnd
                    val outer = ArrayDeque<Int>()
                    for (position in (at until tokenEnd).reversed()) {
                        when (text.bytes[position]) {
                            close.code.toByte() -> {
                                outer.addLast(enclosing)
                                enclosing = position
                            }

                            open.code.toByte() -> enclosing = outer.removeLastOrNull() ?: enclosing
                        }
                        list[position - at] = minOf(list[position - at], enclosing)
                    }
                    tally(tokenEnd - at)
                }
                ends = list
            }
            stripped.clear()
            for (raw in closers + tokenEnd) {
                var cut = raw
                while (cut > at && text.bytes[cut - 1].toInt().toChar() in STRIPPED) cut--
                stripped += raw to cut
                tally(raw - cut)
            }
        }
    }

    private val TOKEN_STOPS = setOf('<'.code, '>'.code, '"'.code, '\''.code, '{'.code, '}'.code)
    private const val STRIPPED = ".,;:!?*_~"

    /** Whether a token is a hostname without a scheme. */
    internal fun isDomain(token: String): Boolean {
        val host = token.substringBefore(':')
        val labels = host.split('.')
        if (labels.size < 2 || labels.any { it.isEmpty() }) return false
        val wellFormed = labels.all { label ->
            label.all { it.isAsciiLetterOrDigit() || it == '-' } && !label.startsWith('-') && !label.endsWith('-')
        }
        if (!wellFormed) return false
        val tld = labels.last().lowercase()
        if (!tld.all { it in 'a'..'z' }) return false
        return when (tld.length) {
            0, 1 -> false
            2 -> tld !in CODE_EXTENSIONS
            else -> tld in KNOWN_TLDS
        }
    }

    private fun Char.isAsciiLetterOrDigit() = this in 'a'..'z' || this in 'A'..'Z' || this in '0'..'9'

    private val CODE_EXTENSIONS = setOf("js", "rs", "py", "ts", "md", "sh", "go", "rb", "cs", "cc", "hs", "ml", "so")

    private val KNOWN_TLDS = setOf(
        "com", "net", "org", "edu", "gov", "mil", "int", "info", "biz", "name", "pro", "app", "dev", "io", "ai",
        "xyz", "site", "online", "tech", "cloud", "page", "shop", "store", "blog", "news", "berlin", "rocks", "world",
        "live", "life", "media", "email", "digital", "design", "studio", "agency", "club", "social", "space", "wiki",
        "zone", "today", "art", "fun", "one", "top", "link", "lol", "eu", "asia", "travel", "museum", "coop", "jobs",
        "mobi", "tel", "aero", "photos", "pics", "video", "music", "games", "team", "run", "ninja", "guru", "expert",
        "chat", "codes", "cool", "events", "health", "house", "land", "law", "money", "network", "party", "pub",
        "rest", "school", "science", "software", "solutions", "systems", "tools", "toys", "works", "academy", "bar",
        "beer", "bio", "cafe", "camp", "care", "center", "city", "coffee", "company", "fit", "fitness", "gallery",
        "group", "help", "host", "kitchen", "love", "market", "pizza", "press", "recipes", "review", "sale", "style",
        "tips", "vision", "watch", "wine", "yoga"
    )
}

/** A string's UTF-8 bytes, with the few string operations the scans need at byte positions. */
internal class Utf8(text: String) {
    val bytes: ByteArray = text.encodeToByteArray()
    val size: Int get() = bytes.size

    fun str(from: Int, to: Int): String = bytes.decodeToString(from, to)

    fun isCharBoundary(i: Int): Boolean = i >= size || (bytes[i].toInt() and 0xC0) != 0x80

    fun startsWith(at: Int, prefix: String): Boolean {
        val p = prefix.encodeToByteArray()
        if (at < 0 || at + p.size > size) return false
        return p.indices.all { bytes[at + it] == p[it] }
    }

    fun codePointLength(at: Int): Int {
        val b = bytes[at].toInt() and 0xFF
        return when {
            b < 0x80 -> 1
            b < 0xE0 -> 2
            b < 0xF0 -> 3
            else -> 4
        }
    }

    fun codePointAt(at: Int): Int {
        val b0 = bytes[at].toInt() and 0xFF
        fun cont(k: Int) = bytes[at + k].toInt() and 0x3F
        return when (codePointLength(at)) {
            1 -> b0
            2 -> ((b0 and 0x1F) shl 6) or cont(1)
            3 -> ((b0 and 0x0F) shl 12) or (cont(1) shl 6) or cont(2)
            else -> ((b0 and 0x07) shl 18) or (cont(1) shl 12) or (cont(2) shl 6) or cont(3)
        }
    }

    /** The character that ends at byte [at], or null at the start. */
    fun prevCodePoint(at: Int): Int? {
        if (at <= 0) return null
        var start = at - 1
        while (start > 0 && !isCharBoundary(start)) start--
        return codePointAt(start)
    }

    /** How many characters `[from, to)` holds. */
    fun charCount(from: Int, to: Int): Int = (from until to).count { isCharBoundary(it) }

    fun asciiLowercase(): String = String(CharArray(size) { asciiLower(bytes[it]).toInt().toChar() })
}

private fun asciiLower(b: Byte): Byte = if (b in 'A'.code.toByte()..'Z'.code.toByte()) (b + 32).toByte() else b

internal fun isAsciiDigit(b: Byte): Boolean = b in '0'.code.toByte()..'9'.code.toByte()

internal fun isAsciiAlphanumeric(b: Byte): Boolean =
    isAsciiDigit(b) || b in 'a'.code.toByte()..'z'.code.toByte() || b in 'A'.code.toByte()..'Z'.code.toByte()

private fun isAsciiAlphanumericCp(c: Int): Boolean = c < 0x80 && isAsciiAlphanumeric(c.toByte())

/** Rust's `char::is_alphanumeric`: the Alphabetic property or a numeric category. */
internal fun isAlphanumeric(c: Int): Boolean = Character.isAlphabetic(c) ||
    when (Character.getType(c).toByte()) {
        Character.DECIMAL_DIGIT_NUMBER, Character.LETTER_NUMBER, Character.OTHER_NUMBER -> true
        else -> false
    }

/** Rust's `char::is_whitespace`: Unicode's White_Space property. */
internal fun isWhitespace(c: Int): Boolean = c in 0x09..0x0D || c == 0x20 || c == 0x85 || c == 0xA0 ||
    c == 0x1680 || c in 0x2000..0x200A || c == 0x2028 || c == 0x2029 || c == 0x202F || c == 0x205F || c == 0x3000

internal fun rustTrimEnd(s: String): String {
    var end = s.length
    while (end > 0) {
        val c = s.codePointBefore(end)
        if (!isWhitespace(c)) break
        end -= Character.charCount(c)
    }
    return s.substring(0, end)
}

internal fun rustTrimStart(s: String): String {
    var start = 0
    while (start < s.length) {
        val c = s.codePointAt(start)
        if (!isWhitespace(c)) break
        start += Character.charCount(c)
    }
    return s.substring(start)
}

internal fun rustTrim(s: String): String = rustTrimStart(rustTrimEnd(s))

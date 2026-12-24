// The core's test helpers, ported as they are (see Markup.kt).
@file:Suppress("CyclomaticComplexMethod", "NestedBlockDepth", "ReturnCount", "LoopWithTooManyJumpStatements")

package com.xenostar.zapfast.core.model.markup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The core's markup tests (`core/zapfast/src/markup.rs` at 28b0c8e, `tests` and `monospace_tests`), case by case
 * (AC-5). A failure here means the port reads a message differently from the core.
 */
class MarkupTest {
    private fun kinds(text: String) = parseMarkup(text).map { listOf(it.text, it.bold, it.italic, it.strike, it.mono) }

    private fun row(text: String, bold: Boolean, italic: Boolean, strike: Boolean, mono: Boolean) =
        listOf(text, bold, italic, strike, mono)

    private fun plain(text: String, mentions: List<MarkupMention> = emptyList()) = plainMarkup(text, mentions)

    private fun links(text: String) = parseMarkup(text).mapNotNull { it.link }

    /** The core's `links`: web addresses once each, in order, without mail addresses. */
    private fun webLinks(text: String): List<String> =
        parseMarkup(text).mapNotNull { it.link }.filter { !it.startsWith("mailto:") }.distinct()

    @Test
    fun inlineMarkersPairUp() {
        assertEquals(
            listOf(
                row("a ", false, false, false, false),
                row("bold", true, false, false, false),
                row(" and ", false, false, false, false),
                row("it", false, true, false, false),
                row(" and ", false, false, false, false),
                row("no", false, false, true, false),
                row(" and ", false, false, false, false),
                row("code", false, false, false, true)
            ),
            kinds("a *bold* and _it_ and ~no~ and `code`")
        )
    }

    @Test
    fun theLastCloserAnswersWhatASearchAheadDid() {
        fun closerAfter(chars: IntArray, from: Int, marker: Int) =
            (from until chars.size).any { chars[it] == marker && Markup.isCloser(chars, it) }
        val alphabet = "*_~a 1.".map { it.code }
        var seed = 12_345
        fun next(): Int {
            seed = seed * 1_103_515_245 + 12_345
            return seed ushr 16
        }
        repeat(3000) {
            val len = next() % 14
            val line = IntArray(len) { alphabet[next() % alphabet.size] }
            val last = Markup.lastClosers(line, BooleanArray(line.size))
            listOf('*', '_', '~').forEachIndexed { index, marker ->
                for (i in line.indices) {
                    assertEquals(
                        String(line, 0, line.size) + " at $i",
                        closerAfter(line, i + 1, marker.code),
                        (last[index] ?: -1) > i
                    )
                }
            }
        }
    }

    @Test
    fun aLongLineOfOpenersThatNeverCloseParsesQuickly() {
        val line = "*a _a ~a ".repeat(30_000)
        val started = System.nanoTime()
        assertEquals(line, plain(line))
        assertTrue(System.nanoTime() - started < FIVE_SECONDS)
    }

    @Test
    fun strayMarkersStayLiteral() {
        assertEquals("2 * 3 = 6", plain("2 * 3 = 6"))
        assertEquals("snake_case_name", plain("snake_case_name"))
        assertEquals("*unclosed", plain("*unclosed"))
        assertEquals("•  Guestlist", plain("* Guestlist"))
    }

    @Test
    fun markersInsideAddressesStayInThem() {
        val url = "https://example.com/test~~/token~/example"
        assertEquals(listOf(url), webLinks("see $url now"))
        assertEquals(url, plain(url))
        assertEquals(
            listOf("https://example.com/_a/b", "https://www.x.org/*c*/d"),
            webLinks("example.com/_a/b_ and www.x.org/*c*/d")
        )
        assertEquals(
            listOf(row("https://a.com/x~y", false, false, true, false), row(" gone~", false, false, false, false)),
            kinds("~https://a.com/x~y~ gone~")
        )
        assertEquals(
            listOf(row("~x ", false, false, false, false), row("https://a.com/a~/b", false, false, false, false)),
            kinds("~x https://a.com/a~/b")
        )
    }

    @Test
    fun blocksAndLists() {
        val spans = parseMarkup("> quoted\n- one\n```\nlet x = 1;\n```")
        assertEquals("▎ ", spans[0].text)
        assertTrue(spans[0].quote)
        assertEquals("quoted", spans[1].text)
        assertTrue(spans.any { it.text == "•  " })
        assertTrue(spans.any { it.mono && it.text == "let x = 1;" })
    }

    @Test
    fun greaterThanWithoutASpaceStaysLiteral() {
        for (text in listOf(">.<", ">", ">quoted", ">= 3", ">\ttext", "hello\n>.<")) {
            assertEquals(text, plain(text))
            assertTrue(parseMarkup(text).none { it.quote })
        }
    }

    @Test
    fun aQuoteRequiresAGreaterThanAndSpaceAtLineStart() {
        val spans = parseMarkup("> *quoted*\n> >.<\n> ")
        assertEquals("▎ quoted\n▎ >.<\n▎ ", plain("> *quoted*\n> >.<\n> "))
        assertTrue(spans.any { it.quote && it.bold && it.text == "quoted" })
        assertTrue(spans.any { it.quote && it.text == ">.<" })
        for (text in listOf("text > quoted", " > quoted")) {
            assertEquals(text, plain(text))
            assertTrue(parseMarkup(text).none { it.quote })
        }
    }

    @Test
    fun addressesAreFoundWithAndWithoutAScheme() {
        assertEquals(listOf("https://a.b/c?d=1"), links("see https://a.b/c?d=1."))
        assertEquals(listOf("https://spotifast.rocks"), links("go to spotifast.rocks!"))
        assertEquals(listOf("mailto:hello@section8berlin.com"), links("mail hello@section8berlin.com or dm"))
        assertEquals(listOf("https://www.rust-lang.org"), links("(www.rust-lang.org)"))
        assertTrue(links("version 0.3.0 of main.rs and e.g. this").isEmpty())
        assertTrue(links("abchttp://x").isEmpty())
    }

    @Test
    fun addressesKeepTheBracketsTheyOpen() {
        assertEquals(listOf("https://example.com/testing(testing)"), links("https://example.com/testing(testing)"))
        assertEquals(
            listOf("https://en.wikipedia.org/wiki/Foo_(bar)"),
            links("read https://en.wikipedia.org/wiki/Foo_(bar).")
        )
        assertEquals(
            listOf("https://en.wikipedia.org/wiki/Foo_(bar)"),
            links("(see https://en.wikipedia.org/wiki/Foo_(bar))")
        )
        assertEquals(listOf("https://example.com"), links("(see https://example.com)"))
        assertEquals(listOf("https://example.com/a[1]"), links("[https://example.com/a[1]]"))
        assertEquals(listOf("https://example.com/a(b)c"), links("example.com/a(b)c, then"))
        assertEquals(")", parseMarkup("(see https://example.com)").last().text)
    }

    @Test
    fun phoneNumbersBecomeLinksWithoutLinkingTaxIds() {
        assertEquals(
            listOf("tel:00000000000", "tel:+0000000000000"),
            links("CPF 000.000.000-00; call 000 0000-0000 or +00 (00) 00000-0000.")
        )
        assertEquals(listOf("tel:2125551212"), links("Call (212) 555-1212"))
        assertEquals("(212) 555-1212", parseMarkup("Call (212) 555-1212").first { it.link != null }.text)
        assertEquals(listOf("tel:+12125551212"), links("Call +1 (212) 555-1212"))
        assertEquals("+1 (212) 555-1212", parseMarkup("Call +1 (212) 555-1212").first { it.link != null }.text)
        assertTrue(links("Date 2026-10-01").isEmpty())
        assertTrue(links("Date (2026-10-01)").isEmpty())
        assertTrue(links("Date 2026-10-01 12:30").isEmpty())
        assertEquals(listOf("tel:1234567"), links("Date 2026-10-01 1234567"))
        assertTrue(links("Reference 12345678-90123456").isEmpty())
        assertEquals(listOf("mailto:1234567@example.com"), links("1234567@example.com"))
        assertEquals(listOf("mailto:1234567890123456@example.com"), links("1234567890123456@example.com"))
        assertTrue(links("id 000000; long id 0000000000000000").isEmpty())
        assertTrue(links("abc00000000000").isEmpty())
    }

    @Test
    fun mentionsBecomeNames() {
        val mentions = listOf(MarkupMention("174057861464188", "+49 176 31141665"))
        val spans = parseMarkup("20:00 @174057861464188 (no pronouns)", mentions)
        assertEquals("@+49 176 31141665", spans.first { it.mention }.text)
        assertEquals("hi @+49 176 31141665", plain("hi @174057861464188", mentions))
        assertEquals("hi @123", plain("hi @123", mentions))
    }

    @Test
    fun everyoneIsHighlightedOnlyWithItsMention() {
        val everyone = listOf(MarkupMention("all", "all"))
        assertEquals("@all", parseMarkup("heading over @all tonight", everyone).first { it.mention }.text)
        assertTrue(parseMarkup("heading over @all tonight").none { it.mention })
        assertTrue(parseMarkup("mail@all.com and @alligator", everyone).none { it.mention })
        assertEquals("ping @all", plain("ping @all", everyone))
    }

    /** The links in [text]: where each starts and ends, in bytes, and where it goes. */
    private fun linksIn(text: String): List<Triple<Int, Int, String>> {
        var at = 0
        return parseMarkup(text).mapNotNull { span ->
            val length = span.text.encodeToByteArray().size
            val found = span.link?.let { Triple(at, at + length, it) }
            at += length
            found
        }
    }

    /** A mail address or a site at [at], read from [at] alone. */
    private fun addressAt(utf8: Utf8, at: Int): Pair<Int, String>? {
        var parens = 0
        var squares = 0
        var tokenEnd = utf8.size
        var k = at
        while (k < utf8.size) {
            val c = utf8.codePointAt(k)
            val stop = when (c) {
                '('.code, '['.code -> {
                    if (c == '('.code) parens++ else squares++
                    false
                }

                ')'.code, ']'.code -> {
                    val depth = if (c == ')'.code) parens else squares
                    if (depth > 0) {
                        if (c == ')'.code) parens-- else squares--
                        false
                    } else {
                        true
                    }
                }

                else -> isWhitespace(c) || c in listOf('<', '>', '"', '\'', '{', '}').map { it.code }
            }
            if (stop) {
                tokenEnd = k
                break
            }
            k += utf8.codePointLength(k)
        }
        var end = tokenEnd
        while (end > at && utf8.bytes[end - 1].toInt().toChar() in ".,;:!?*_~") end--
        if (end - at < 4) return null
        val token = utf8.str(at, end)
        val lower = token.lowercase()
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            return if (end - at > 8) end to token else null
        }
        if (lower.startsWith("www.")) return end to "https://$token"
        if (lower.startsWith("mailto:")) return end to token
        val atSign = token.indexOf('@')
        if (atSign > 0) {
            val user = token.substring(0, atSign)
            val host = token.substring(atSign + 1)
            if (!user.contains('/') && Markup.isDomain(host)) return end to "mailto:$token"
        }
        return if (Markup.isDomain(token.substringBefore('/'))) end to "https://$token" else null
    }

    /** The links of a scan that reads the whole token from every candidate it stops at (the core before #1177). */
    private fun linksReadFromEveryCandidate(text: String): List<Triple<Int, Int, String>> {
        val utf8 = Utf8(text)
        val bytes = utf8.bytes
        val found = mutableListOf<Triple<Int, Int, String>>()
        var i = 0
        while (i < utf8.size) {
            if (!utf8.isCharBoundary(i)) {
                i++
                continue
            }
            val before = utf8.prevCodePoint(i)
            if (before == null || !isAlphanumeric(before)) {
                if (isAsciiDigit(bytes[i]) || bytes[i] == '+'.code.toByte() || bytes[i] == '('.code.toByte()) {
                    val date = Markup.dateEnd(utf8, i)
                    if (date != null) {
                        i = date
                        continue
                    }
                    val (end, digits, valid) = Markup.phoneAt(utf8, i)
                    if (digits.isNotEmpty()) {
                        if (valid) {
                            found += Triple(i, end, "tel:$digits")
                            i = end
                            continue
                        }
                        if (digits.length > 15 && !utf8.startsWith(end, "@")) {
                            i = end
                            continue
                        }
                    }
                }
                if (isAsciiAlphanumeric(bytes[i])) {
                    val address = addressAt(utf8, i)
                    if (address != null) {
                        found += Triple(i, address.first, address.second)
                        i = address.first
                        continue
                    }
                }
            }
            i++
        }
        return found
    }

    /** Text made of the characters the scanner decides by, from a seed (the core's xorshift). */
    private fun decidedText(seed: Long, length: Int): String {
        val marks = "ab1é.-@/:()[]<>\"{} ,;!?htpswmoc".codePoints().toArray()
        var state = seed
        val out = StringBuilder()
        repeat(length) {
            state = state xor (state shl 13)
            state = state xor (state ushr 7)
            state = state xor (state shl 17)
            out.appendCodePoint(marks[java.lang.Long.remainderUnsigned(state, marks.size.toLong()).toInt()])
        }
        return out.toString()
    }

    @Test
    fun linksAreWhatAScanFromEveryCandidateFinds() {
        val texts = mutableListOf(
            "see https://a.b/c?d=1.", "go to spotifast.rocks!", "mail hello@section8berlin.com or dm",
            "(www.rust-lang.org)", "version 0.3.0 of main.rs and e.g. this", "abchttp://x",
            "https://example.com/testing(testing)", "read https://en.wikipedia.org/wiki/Foo_(bar).",
            "(see https://en.wikipedia.org/wiki/Foo_(bar))", "(see https://example.com)",
            "[https://example.com/a[1]]", "example.com/a(b)c, then",
            "CPF 000.000.000-00; call 000 0000-0000 or +00 (00) 00000-0000.", "Call (212) 555-1212",
            "Call +1 (212) 555-1212", "Date 2026-10-01", "Date (2026-10-01)", "Date 2026-10-01 12:30",
            "Date 2026-10-01 1234567", "Reference 12345678-90123456", "1234567@example.com",
            "1234567890123456@example.com", "id 000000; long id 0000000000000000", "abc00000000000",
            "HTTP://EXAMPLE.COM", "Https://x.y", "http://x", "www.x", "mailto:a@b.co", "a.b:8080/x", "a-.b.com",
            "a.-b.com", "a..b.com", "-a.b.com", "a_b.com", "a(b.c)d", "a[b.c]d", "a(b.c", "a((b.c))", "a([b.c)]",
            "see(https://x.com/a)", "12345678901234567890@b.com", "( ( 5551234x", "((", "a)b.com", "x.com)",
            "x.com.", "x.com/.", "a@b.com.", "a@b.com/x", "a/b.com", "ab.cd)e.fg", "ab.cd-.e)f",
            "a(a(a(x)y)y)y)y)", "a([a)]a)", "aa.bb:cc.dd)e.fg", "x_y@a.b", "x.y@z@w.com", "a@-b.com", "a@.b.com",
            "a@b.c:80", "see.https://x.com", "cp1-c.pb", "a-b.com", "x-y.z-w.com/p-q", "a@b-c.com", "a.b-c",
            "ab-.cd.com"
        )
        for (unit in listOf(
            "a.a", "a_a.", "a@b.", "( ", "- ", "a(a", "a(a)", "a.a)", "a-", "https://", "a(.....", "(a.b.c)",
            "x@aa.bb(", "12 34 ", "( 5551234x ", "a)b", "a[", "]{", "a,.", "mail:", "wa.me/", "a@b.c:80",
            "ab.cd-.e)f", "a([a)]", "a.a.aaaa", "12:34.56.78", "((", "))", "+ + ", "@1.", "a@1.2.3.4"
        )) {
            texts += unit.repeat(40)
        }
        texts += "a_".repeat(40) + "b.com"
        texts += "a(".repeat(30) + "a@" + "b".repeat(30) + "b.com" + ")".repeat(30)
        texts += "1 ".repeat(30) + "1234567890123456@example.com"
        texts += "( ".repeat(30) + "1234567890123456@example.com"
        texts += "1234567890123456 2026-10-01@example.com"
        texts += "a(".repeat(30) + "a@" + "b".repeat(30) + "b.invalid:80" + ")".repeat(30)
        texts += "1-".repeat(8) + " ".repeat(40) + "@example.com"
        for (seed in 1L..20_000L) {
            val text = decidedText(seed, (seed * 7 % 61).toInt())
            if (!text.startsWith("- ") && !text.startsWith("> ")) texts += text
        }
        for (text in texts) assertEquals(text, linksReadFromEveryCandidate(text), linksIn(text))
        assertEquals(
            listOf("https://example.com"),
            linksIn("1234567890123456 2026-10-01@example.com").map { it.third }
        )
        for (before in listOf("1 ".repeat(30), "( ".repeat(30), "")) {
            val text = before + "1234567890123456@example.com"
            assertEquals(text, "mailto:1234567890123456@example.com", linksIn(text).last().third)
        }
    }

    @Test
    fun aLongLineIsReadAFixedNumberOfTimes() {
        val lines = listOf(
            "*a ", "_a ~b ", "a.", "a_a.", "a@b.", "( ", "- ", "a(a", "a(a)", "a.a)", "a-", "https://", "a`.",
            "a(.....", "a@b.c@d.e", "(a.b.c)", "x@aa.bb(", "12 34 ", "( 5551234x ", "a)b", "a[", "]{", "mail:",
            "wa.me/", "a@b.c:80", "ab.cd-.e)f", "a([a)]", "a.a.aaaa", "12:34.56.78", "((", "))", "+ + ", "```a",
            "a`b`c`d`e`f`g`h`i`j`k`l`m`n`o`p`", "2 * 3 = 6 * 7 = 42 * 11 = 121 * "
        ).map { it.repeat(2_000) }.toMutableList()
        lines += "a.".repeat(4_000) + "x_y.zzz.com"
        lines += "(" + "a.".repeat(6_000) + ".com)"
        lines += "@b.".repeat(6_000) + "zz.com"
        lines += "(" + "@b.".repeat(6_000) + ".com)"
        lines += "a.a".repeat(6_000) + "a-.com"
        lines += "a@b.".repeat(6_000)
        lines += "a_".repeat(24_000) + "b.com"
        lines += "a(".repeat(2_000) + "a@" + "b".repeat(6_000) + "b.com" + ")".repeat(2_000)
        lines += "1 ".repeat(12_000) + "1234567890123456@example.com"
        lines += "1-".repeat(15) + " ".repeat(10_000) + "@example.com"
        lines += "a(".repeat(2_000) + "a@" + "b".repeat(6_000) + "b.invalid:80" + ")".repeat(2_000)
        lines += "1234567890123456 ".repeat(2_000) + "2026-10-01@example.com"
        for (seed in 1L..12L) lines += decidedText(seed, 3_000)
        for (seed in 1L..4L) lines += decidedText(seed, 9_000)
        for (line in lines) {
            Markup.reads = 0
            parseMarkup(line)
            val characters = line.codePointCount(0, line.length).toLong()
            assertTrue(
                "${Markup.reads} read in a line of $characters: ${line.take(24)}",
                Markup.reads <= 16 * characters
            )
        }
    }

    @Test
    fun aLongLineOfCandidatesParsesQuickly() {
        fun brackets(host: String) = "a(".repeat(20_000) + "a@" + host + ")".repeat(20_000)
        for (line in listOf(
            "a@b.".repeat(200_000),
            "a_".repeat(400_000) + "b.com",
            brackets("b".repeat(40_000)),
            brackets("b".repeat(40_000) + "b.invalid:80")
        )) {
            val started = System.nanoTime()
            parseMarkup(line)
            assertTrue("${line.length} characters", System.nanoTime() - started < FIVE_SECONDS)
        }
    }

    private fun mono(text: String) = parseMarkup(text).map { it.text to it.mono }

    @Test
    fun tripleBackticksMarkMonospaceOnALine() {
        assertEquals(listOf("say " to false, "hello" to true, " now" to false), mono("say ```hello``` now"))
        assertEquals(listOf("hello" to true), mono("```hello```"))
        assertEquals(listOf("a" to true, "\n" to false, "b" to false), mono("```a```\nb"))
    }

    @Test
    fun aFenceLineStillOpensABlock() {
        val spans = mono("```\ncode\n```\nafter")
        assertTrue(spans.any { it.first == "code" && it.second })
        assertTrue(spans.any { it.first == "after" && !it.second })
    }

    @Test
    fun webLinksAreListedOnceWithoutMailAddresses() {
        assertEquals(
            listOf("https://a.b/c", "https://spotifast.rocks"),
            webLinks("see https://a.b/c, then spotifast.rocks and https://a.b/c again")
        )
        assertTrue(webLinks("mail hello@section8berlin.com or nothing").isEmpty())
        assertTrue(webLinks("version 0.3.0 of main.rs").isEmpty())
    }

    private companion object {
        const val FIVE_SECONDS = 5_000_000_000L
    }

    private val nina = listOf(MarkupMention("15550002222", "Nina"))

    /** Change 022: copying one message keeps its marks and spells its mentions out. */
    @Test
    fun nameMentionsKeepsTheMarks() {
        assertEquals("*Hi* @Nina, see _this_", nameMentions("*Hi* @15550002222, see _this_", nina))
        assertEquals("_@Nina_ and\n> @Nina", nameMentions("_@15550002222_ and\n> @15550002222", nina))
        assertEquals("@15550003333 is not one", nameMentions("@15550003333 is not one", nina))
    }

    @Test
    fun nameMentionsLeavesCodeAndLinksAlone() {
        for (text in listOf(
            "`@15550002222`",
            "```@15550002222``` x",
            "```\n@15550002222\n```",
            "https://x.example/@15550002222",
            "a@15550002222"
        )) {
            assertEquals(text, nameMentions(text, nina))
        }
        assertEquals("` @Nina", nameMentions("` @15550002222", nina))
    }
}

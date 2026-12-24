package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import com.xenostar.zapfast.core.model.markup.Span

/** The schemes a tap may open (spec 016): the browser, the dialer and the mail app; nothing else. */
private val OPENED = listOf("http://", "https://", "tel:", "mailto:")

/** Whether a link target may be opened by a tap. */
fun opensOnTap(target: String): Boolean = OPENED.any { target.startsWith(it, ignoreCase = true) }

/**
 * The spans as styled text (spec 016, "Formatted text"): bold, italic, strike, monospace, mentions in [accent]
 * semibold, links underlined in [accent] and tappable when [opensOnTap] (never with [tappable] off, change 022), quote
 * bars in [quoteBar].
 */
// One branch per look a span can have.
@Suppress("CyclomaticComplexMethod")
fun markupText(spans: List<Span>, accent: Color, quoteBar: Color, tappable: Boolean = true): AnnotatedString =
    buildAnnotatedString {
        val linkStyles = TextLinkStyles(SpanStyle(color = accent, textDecoration = TextDecoration.Underline))
        for (span in spans) {
            if (span.quote && span.text == "▎ ") {
                withStyle(SpanStyle(color = quoteBar)) { append(span.text) }
                continue
            }
            val style = SpanStyle(
                fontWeight = when {
                    span.mention -> FontWeight.SemiBold
                    span.bold -> FontWeight.Bold
                    else -> null
                },
                fontStyle = if (span.italic) FontStyle.Italic else null,
                textDecoration = if (span.strike) TextDecoration.LineThrough else null,
                fontFamily = if (span.mono) FontFamily.Monospace else null,
                color = if (span.mention) accent else Color.Unspecified
            )
            val link = span.link
            if (link != null && tappable && opensOnTap(link)) {
                withLink(LinkAnnotation.Url(link, linkStyles)) { withStyle(style) { append(span.text) } }
            } else if (link != null) {
                withStyle(style.merge(linkStyles.style ?: SpanStyle())) { append(span.text) }
            } else {
                withStyle(style) { append(span.text) }
            }
        }
    }

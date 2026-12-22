package com.xenostar.zapfast.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.materialkolor.hct.Hct
import org.junit.Assert.assertTrue
import org.junit.Test

private const val TEXT = 4.5f
private const val ICON = 3f

/** Ticks over a nearly white photo: the dark patch lets it through. The spec's 2.8, before rounding, is 2.77. */
private const val TICK_ON_WHITE_PHOTO = 2.77f
private const val TIME_LINE = 0.85f
private const val QUOTE_DARK = 0.14f
private const val QUOTE_LIGHT = 0.55f
private const val COPY_PATCH = 0.14f
private const val MEDIA_PATCH = 0.55f

/** AC-5 (spec 024): plan 024's "Colour pairs", for accents all round the colour wheel and grey. */
class ReadableColoursTest {
    private class Case(val name: String, val schemes: ResolvedScheme)

    private val accents = (0 until 360 step 5).map { Hct.from(it.toDouble(), 48.0, 50.0).toInt() } + 0xFF9E9E9E.toInt()

    private val cases =
        accents.flatMap { accent ->
            listOf(0.0, 0.5, 1.0).flatMap { contrast ->
                listOf(
                    ThemePrefs(ThemeMode.Light),
                    ThemePrefs(ThemeMode.Light, amoled = true),
                    ThemePrefs(ThemeMode.Dark),
                    ThemePrefs(ThemeMode.Dark, amoled = true)
                ).map { prefs ->
                    Case(
                        "%08X %s contrast %s".format(accent, prefs, contrast),
                        zapScheme(prefs, false, SchemeSource.Fixed(accent, contrast), null, 0.0)
                    )
                }
            }
        }

    private fun contrast(front: Color, back: Color): Float {
        val a = front.compositeOver(back).luminance()
        val b = back.luminance()
        return (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)
    }

    /** Fails with every pair under [limit], not only the first. */
    private fun check(limit: Float, pairs: (ResolvedScheme) -> List<Triple<String, Color, Color>>) {
        val low =
            cases.flatMap { case ->
                pairs(case.schemes).mapNotNull { (name, front, back) ->
                    val value = contrast(front, back)
                    if (value < limit) "$name $value (${case.name}; ${"%08X".format(back.toArgb())})" else null
                }
            }
        assertTrue("${low.size} under $limit: ${low.take(8)}", low.isEmpty())
    }

    private fun ColorScheme.backgrounds() = listOf(
        surface,
        surfaceContainerLowest,
        surfaceContainerLow,
        surfaceContainer,
        surfaceContainerHigh,
        surfaceContainerHighest
    )

    @Test
    fun textOnEveryBackground() = check(TEXT) { schemes ->
        with(schemes.scheme) {
            backgrounds().flatMap { back ->
                listOf(
                    Triple("onSurface", onSurface, back),
                    Triple("onSurfaceVariant", onSurfaceVariant, back),
                    Triple("primary", primary, back),
                    Triple("secondary", secondary, back),
                    Triple("tertiary", tertiary, back),
                    Triple("error", error, back)
                )
            } + Triple("received time line", onSurface.copy(alpha = TIME_LINE), surfaceContainerHigh)
        }
    }

    @Test
    fun textOnColours() = check(TEXT) { schemes ->
        with(schemes.scheme) {
            listOf(
                Triple("onPrimary", onPrimary, primary),
                Triple("onError", onError, error),
                Triple("snackbar", inverseOnSurface, inverseSurface),
                Triple("snackbar action", inversePrimary, inverseSurface),
                Triple("onPrimaryContainer", onPrimaryContainer, primaryContainer),
                Triple("onSecondaryContainer", onSecondaryContainer, secondaryContainer),
                Triple("onTertiaryContainer", onTertiaryContainer, tertiaryContainer),
                Triple("onErrorContainer", onErrorContainer, errorContainer),
                Triple("avatar", surface, tertiary)
            )
        }
    }

    /** Links, names, quotes, "Not sent", the time line and the ticks in own bubbles. */
    @Test
    fun ownBubbles() = check(TEXT) { schemes ->
        with(schemes.standard) {
            val bubble = primaryContainer
            val overlay =
                if (schemes.dark) Color.Black.copy(alpha = QUOTE_DARK) else Color.White.copy(alpha = QUOTE_LIGHT)
            val quote = overlay.compositeOver(bubble)
            listOf(
                Triple("text", onPrimaryContainer, bubble),
                Triple("time line", onPrimaryContainer.copy(alpha = TIME_LINE), bubble),
                Triple("link", primary, bubble),
                Triple("not sent", error, bubble),
                Triple("forwarded", onSurfaceVariant, bubble),
                Triple("quoted name", primary, quote),
                Triple("card title", onSurface, quote),
                Triple("quoted text", onSurfaceVariant, quote)
            )
        }
    }

    @Test
    fun onBlack() {
        check(TEXT) { listOf(Triple("accent on black", it.onBlack.primary, Color.Black)) }
        check(ICON) { schemes ->
            with(schemes.onBlack) {
                val patch = Color.Black.copy(alpha = MEDIA_PATCH)
                listOf(
                    Triple("play", onPrimaryContainer, primaryContainer),
                    Triple("tick on a black photo", primary, patch.compositeOver(Color.Black))
                )
            }
        }
        check(TICK_ON_WHITE_PHOTO) { schemes ->
            val patch = Color.Black.copy(alpha = MEDIA_PATCH).compositeOver(Color.White)
            listOf(Triple("tick on a white photo", schemes.onBlack.primary, patch))
        }
    }

    @Test
    fun theCopyButton() = check(ICON) { schemes ->
        with(schemes.scheme) {
            val patch = Color.White.copy(alpha = COPY_PATCH).compositeOver(primaryContainer)
            listOf(Triple("copy", onPrimaryContainer, patch))
        }
    }

    @Test
    fun theOutline() = check(ICON) { schemes ->
        with(schemes.scheme) {
            if (!schemes.raised) return@with emptyList()
            listOf(surface, surfaceContainerLowest, surfaceContainer).map { Triple("outline", outline, it) }
        }
    }
}

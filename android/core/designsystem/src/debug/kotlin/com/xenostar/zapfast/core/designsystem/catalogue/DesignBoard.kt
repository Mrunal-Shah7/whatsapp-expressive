// The board's positions and sizes are measured from docs/design/screens/00-Design-language.png; naming each one would
// not make it clearer.
@file:Suppress("MagicNumber")

package com.xenostar.zapfast.core.designsystem.catalogue

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenostar.zapfast.core.designsystem.component.BubbleMeta
import com.xenostar.zapfast.core.designsystem.component.MessageBubble
import com.xenostar.zapfast.core.designsystem.component.MessageTicks
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.designsystem.shape.BubblePosition
import com.xenostar.zapfast.core.designsystem.shape.HeroShape
import com.xenostar.zapfast.core.designsystem.shape.toShape
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ThemeMode
import com.xenostar.zapfast.core.designsystem.theme.ThemePrefs
import com.xenostar.zapfast.core.designsystem.theme.ZapPreviewSchemeLight
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.designsystem.type.ZapType

/**
 * The design-language board, `docs/design/screens/00-Design-language.png`, drawn with the design system itself at the
 * image's size (1760 × 1000 dp): swatches, type specimens, shapes and components (spec 005, "The design board").
 * Debug builds only: previews and screenshot tests. [amoled] applies AMOLED black to the board's dark scheme.
 */
@Composable
internal fun DesignBoard(amoled: Boolean = false) {
    ZapTheme(ThemePrefs(ThemeMode.Dark, amoled = amoled), SchemeSource.Preview) {
        Surface(Modifier.size(1760.dp, 1000.dp), color = MaterialTheme.colorScheme.background) {
            Row(
                Modifier.padding(start = 63.dp, top = 56.dp, end = 40.dp),
                horizontalArrangement = Arrangement.spacedBy(48.dp)
            ) {
                LanguageColumn(Modifier.width(512.dp))
                TypeColumn(Modifier.width(540.dp))
                ShapesColumn(Modifier.width(520.dp))
            }
        }
    }
}

@Composable
private fun Caption(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun Heading(text: String) = Text(text, style = MaterialTheme.typography.titleMedium)

@Composable
private fun LanguageColumn(modifier: Modifier) {
    val dark = MaterialTheme.colorScheme
    Column(modifier) {
        Text(
            "ZAPFAST FOR ANDROID · MATERIAL 3 EXPRESSIVE",
            style = MaterialTheme.typography.labelMedium,
            color = dark.primary
        )
        Text(
            "Design\nlanguage",
            Modifier.padding(top = 12.dp),
            style = ZapType.displayHero.copy(fontSize = 64.sp, lineHeight = 62.sp)
        )
        Text(
            "Dynamic color shown with a mauve wallpaper sample. Every screen on the canvas is drawn in dark " +
                "(left) and light (right). Type: Roboto Flex. Icons: Material Symbols Rounded.",
            Modifier.padding(top = 20.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = dark.onSurfaceVariant
        )
        Spacer(Modifier.height(28.dp))
        Heading("Dark scheme")
        Swatches(dark, Modifier.padding(top = 20.dp))
        Spacer(Modifier.height(22.dp))
        Heading("Light scheme")
        Swatches(ZapPreviewSchemeLight, Modifier.padding(top = 20.dp))
        Spacer(Modifier.height(10.dp))
        Caption("AMOLED option: surface and lowest container become #000, other containers step #0A0A0A")
    }
}

@Composable
private fun Swatches(s: ColorScheme, modifier: Modifier) {
    val rows =
        listOf(
            listOf(
                Triple("Primary", s.primary, s.onPrimary),
                Triple("Primary container", s.primaryContainer, s.onPrimaryContainer),
                Triple("Secondary container", s.secondaryContainer, s.onSecondaryContainer),
                Triple("Tertiary container", s.tertiaryContainer, s.onTertiaryContainer)
            ),
            listOf(
                Triple("Surface", s.surface, s.onSurface),
                Triple("Container low", s.surfaceContainerLow, s.onSurface),
                Triple("Container high", s.surfaceContainerHigh, s.onSurface),
                Triple("Container highest", s.surfaceContainerHighest, s.onSurface)
            ),
            listOf(
                Triple("Tertiary", s.tertiary, s.surface),
                Triple("Secondary", s.secondary, s.onSecondary),
                Triple("Error", s.error, s.onError),
                Triple("Outline", s.outline, s.surface)
            )
        )
    Column(modifier, verticalArrangement = Arrangement.spacedBy(9.dp)) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                row.forEach { (name, colour, on) ->
                    Box(
                        Modifier
                            .size(121.dp, 79.dp)
                            .background(colour, RoundedCornerShape(16.dp))
                            .padding(10.dp),
                        contentAlignment = Alignment.BottomStart
                    ) {
                        Text(name, style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp), color = on)
                    }
                }
            }
        }
    }
}

@Composable
private fun Specimen(text: String, style: TextStyle, caption: String, top: Int = 22) {
    Column(Modifier.padding(top = top.dp)) {
        Text(text, style = style)
        Caption(caption)
    }
}

@Composable
private fun TypeColumn(modifier: Modifier) {
    val t = MaterialTheme.typography
    Column(modifier) {
        Heading("Type — Roboto Flex (wdth / wght / opsz axes)")
        Specimen("Chats", ZapType.screenTitle, "Screen title · 44/48 · 760 · wdth 128", top = 28)
        Specimen("Maya Rodriguez", t.headlineMediumEmphasized, "Headline · 28/34 · 650 · wdth 115")
        Specimen("Linked devices", t.titleLarge, "Title L · 22/28 · 560")
        Specimen("Weekend hiking crew", t.titleMedium, "Title M · 16/22 · 560 — chat names")
        Specimen(
            "Sounds great, see you at 7 at the trailhead.",
            t.bodyLarge,
            "Body L · 16/23 — message text (15.5 in bubbles)"
        )
        Specimen("Jonas: Photo · Can you bring the map?", t.bodyMedium, "Body M · 14/20 — previews")
        Specimen("12:48 · DELIVERED", t.labelMedium, "Label · 12/16 · 600 — metadata")
        Specimen(
            "K7QX-29MD",
            ZapType.pairingCode.copy(fontSize = 52.sp, lineHeight = 56.sp),
            "Pairing code · tabular figures, tracked"
        )
        Spacer(Modifier.height(40.dp))
        Heading("Motion")
        Text(
            "MotionScheme.expressive(): spatial springs (bouncy) for position and size, effect springs for color and " +
                "opacity. Shape morphs on press and selection. Haptics on send, thresholds and long-press.",
            Modifier.padding(top = 16.dp),
            style = t.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun Blob(shape: Shape, colour: Color, modifier: Modifier = Modifier.size(67.dp)) =
    Box(modifier.background(colour, shape))

@Composable
private fun ShapesColumn(modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    Column(modifier) {
        Heading("Shapes — MaterialShapes for hero moments")
        Row(Modifier.padding(top = 28.dp), horizontalArrangement = Arrangement.spacedBy(19.dp)) {
            Blob(HeroShape.Cookie9.toShape(), c.primaryContainer)
            Blob(HeroShape.Cookie6.toShape(), c.secondaryContainer)
            Blob(HeroShape.Clover4.toShape(), c.tertiaryContainer)
            Blob(HeroShape.Sunny.toShape(), c.primary)
            Blob(HeroShape.SoftBurst.toShape(), c.tertiary)
            Blob(HeroShape.Cookie4.toShape(), c.surfaceContainerHighest)
        }
        Blob(CircleShape, c.primaryContainer, Modifier.padding(top = 16.dp).size(120.dp, 55.dp))
        Caption(
            "Cookie 9 · Cookie 6 · Clover · Sunny · Soft burst · Cookie 4 (mic) · Pill. Each chat gets one hero " +
                "shape, chosen from its ID; it morphs to a circle on press.",
            Modifier.padding(top = 20.dp)
        )
        Spacer(Modifier.height(36.dp))
        Heading("Components")
        Row(
            Modifier.padding(top = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button({}, Modifier.height(56.dp)) { Text("Get started", style = MaterialTheme.typography.titleMedium) }
            FilledTonalButton({}, Modifier.height(56.dp)) {
                Text("Relink", style = MaterialTheme.typography.titleMedium)
            }
            OutlinedButton({}, Modifier.height(56.dp)) { Text("Cancel", style = MaterialTheme.typography.titleMedium) }
            FilledIconButton({}, Modifier.size(56.dp)) { Icon(ZapIcons.Send.painter(filled = true), "Send") }
            FilledTonalIconButton({}, Modifier.size(48.dp)) { Icon(ZapIcons.Settings.painter(), "Settings") }
        }
        Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            listOf("All", "Unread", "Favorites", "Groups").forEachIndexed { i, label ->
                val selected = i == 0
                Box(
                    Modifier
                        .height(44.dp)
                        .background(
                            if (selected) c.primary else c.surfaceContainerHighest,
                            if (selected) CircleShape else RoundedCornerShape(8.dp, 22.dp, 22.dp, 8.dp)
                        ).padding(horizontal = 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) c.onPrimary else c.onSurface
                    )
                }
            }
        }
        Row(
            Modifier.padding(top = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Switch(checked = true, onCheckedChange = {})
            Switch(checked = false, onCheckedChange = {})
            RadioButton(selected = true, onClick = {})
            Checkbox(checked = true, onCheckedChange = {})
            Box(Modifier.background(c.primary, CircleShape).padding(horizontal = 10.dp, vertical = 2.dp)) {
                Text("3", style = MaterialTheme.typography.labelSmall, color = c.onPrimary)
            }
            Box(Modifier.size(48.dp).background(c.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
                Blob(HeroShape.Cookie9.toShape(), c.onPrimaryContainer, Modifier.size(28.dp))
            }
        }
        Surface(
            Modifier.padding(top = 20.dp).width(510.dp),
            shape = RoundedCornerShape(24.dp),
            color = c.surfaceContainerLowest
        ) {
            Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                MessageBubble(false, BubblePosition.First, meta = { BubbleMeta("9:12") }) {
                    Text("Are we still on for Saturday?")
                }
                MessageBubble(false, BubblePosition.Last, meta = { BubbleMeta("9:12") }) {
                    Text("The forecast looks clear")
                }
                MessageBubble(true, BubblePosition.First, Modifier.padding(top = 8.dp), meta = {
                    BubbleMeta("9:14", ticks = MessageTicks.Read)
                }) { Text("Yes! Leaving at 7") }
                MessageBubble(true, BubblePosition.Last, meta = { BubbleMeta("9:14", ticks = MessageTicks.Read) }) {
                    Text("I'll bring snacks")
                }
            }
        }
        LinearWavyProgressIndicator(progress = { 0.55f }, modifier = Modifier.padding(top = 24.dp).width(300.dp))
        Caption("Wavy progress · uploads, downloads, export, voice-note scrubbing", Modifier.padding(top = 16.dp))
    }
}

@Preview(widthDp = 1760, heightDp = 1000)
@Composable
private fun DesignBoardPreview() = DesignBoard()

@Preview(widthDp = 1760, heightDp = 1000)
@Composable
private fun DesignBoardAmoledPreview() = DesignBoard(amoled = true)

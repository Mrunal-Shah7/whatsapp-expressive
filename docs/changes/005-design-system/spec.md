# Spec: the design-system foundation

**Status:** Accepted (owner, 2026-12-02)
**Triage:** [TR-027](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-02
**Modules:** [10 Platform](../../system-review/10-platform.md)
**Product documents:** [PRD](../../../PRD.md) §6, §10 · [TRD](../../../TRD.md) §1, §8, §10 ·
[DESIGN.md](../../design/DESIGN.md) §1–§9, §12, §13 · items: [README, "Build order"](../../README.md#build-order)
**EGM review:** spec 2026-12-02: 0 blocker, 26 major, 24 nit; 45 fixed, 0 contested, 4 escalated, 4 declined

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

Today the app has one plain Material 3 screen and no design system, so no later screen can be built to the design
or checked against it (intent, "Problem"). This change gives ZapFast its theme (wallpaper colours, AMOLED black),
Roboto Flex type, Material 3 Expressive shapes, morphs and motion, haptics, the Material Symbols Rounded icons, the
custom components of TRD §8.6 plus DESIGN §8's empty state, and screenshot tests that any later screen module can
use. The link screen moves onto the theme. Most of this spec's "callers" are later screens: what they can ask the
design system for, and what they get.

**Values.** DESIGN.md owns every visual value (TR-009). This spec points to its sections instead of repeating them;
a value DESIGN does not give is marked "(this spec)". "Item N" is a row of the build order linked above.

**Who decided.** "(owner, 2026-12-01)" marks an answer the owner gave on that day, written in
[intent.md](intent.md) under "Proposed outcome".

## What will change

### The theme

- **One theme for the whole app,** with two inputs: the theme choice (System, Light or Dark) and the AMOLED switch.
  Until Settings › Appearance exists (item 28) the app passes System and AMOLED off; nothing is stored (owner,
  2026-12-01).
- **Light or dark.** System follows the phone's dark-theme setting and changes when it changes; Light and Dark
  ignore it.
- **Colours.** The phone's wallpaper colour scheme on every phone (minSdk 31, Android 12, always has it). Only if
  the system call that gives it throws does the theme use the fallback scheme, a tonal-spot scheme from seed
  `#00A884` (DESIGN §3.2; values: question 1). This is a defensive path: neither reference phone takes it. After a
  wallpaper change Android recreates the screen and the new colours show. No chat, screen or component re-tints
  the scheme (PRD D-16).
- **AMOLED.** With the switch on and the result dark: `background`, `surface`, `surfaceContainerLowest` and the
  four other surface containers take DESIGN §3.2's values (seven roles), and `surfaceDim` follows `surface` (black)
  (owner, 2026-12-02; see Concerns). `surfaceBright`, `surfaceVariant`, `inverseSurface` and every non-surface role
  keep the base scheme's values (wallpaper or fallback). With the result light, the switch changes nothing.
- **What the theme tells its content:** whether the result is dark, whether AMOLED is on, and whether reduced motion
  is on, so components never ask the phone themselves (a component asking the phone for dark mode would be wrong
  whenever the choice is Light or Dark).
- **Sample schemes.** Previews and screenshot tests can give the theme DESIGN §3.3's sample scheme in place of the
  wallpaper's; AMOLED, type, shapes and motion then go through the same path as in the app. No setting in the app
  selects them.
- **Edge to edge.** The app draws behind the status and navigation bars with no contrast scrim (TRD §8.1); the bar
  icons are dark or light by the theme's result, not the phone's setting.

### Type

- **Roboto Flex is bundled;** no font is fetched at run time (PRD D-17).
- **Every M3 style and its emphasized variant** is set in Roboto Flex. Styles DESIGN §4 names take all its values
  (size, line height, weight, width, optical size, letter-spacing in sp); "headlineMedium (emphasized)" sets the
  emphasized variant. Styles it does not name keep the library's size, line height and weight (question 2), with
  optical size following the text size.
- **ZapFast's styles** (DESIGN §4): `displayHero`, `screenTitle` and its 40 sp onboarding size, the 32/38
  sub-screen title, `message`, `sectionLabel`, and `pairingCode` (36 sp, tabular, +3 sp letter-spacing; its weight,
  width and optical size are `screenTitle`'s and its line height 40 sp (this spec)). A tabular-figures form of any
  style is available for timers, counters, codes and file sizes.
- **Screens use these styles as given.** A screen that needs another weight or width asks the design system for it
  rather than copying a style with a new weight (which would lose the width and optical-size axes).
- **Font scale** follows the phone's; checked up to 200 %.

### Shape

- **Corner scale** of DESIGN §5.1, with `extraExtraLarge` 48 (DESIGN gives 40–48; 48 is TRD §8.3's).
- **Bubble shape** of DESIGN §5.2 for the four positions, both directions, mirrored in right-to-left layouts.
- **Hero shapes** of DESIGN §5.3 (Cookie9Sided, Clover4Leaf, Sunny, SoftBurst, Cookie6Sided, Cookie4Sided, plus Pill
  and Circle). A chat's hero shape follows DESIGN §5.3's rule, so the same chat always gets the same shape on every
  start and every phone.
- **Two morphs:** a hero shape to a circle while pressed and back on release, and the mic button's Cookie4Sided to
  the send button's rounded square (DESIGN §7).

### Motion

- **The expressive motion scheme** everywhere (PRD D-23); transitions use its springs (TRD §8.7). The only fixed
  durations are DESIGN §7's decorative loops: slow rotation (one turn per 14–40 s, the caller's choice) and
  breathing (1.00 ↔ 1.06 over 2.2 s). Both stop while their component is off screen.
- **Reduced motion follows the phone's "Remove animations" setting while the app runs:** changes are instant; no
  morphs (the end shape appears at once), no rotation, no breathing (owner, 2026-12-02; see Concerns).

### Haptics

- **Five named haptics** for screens (PRD §10.5): Confirm (send), Long press (selection), Threshold (swipe
  thresholds), Segment tick (scrubbing), Reject (a failed action). Android supplies the nearest older feedback on
  API 31–33, where Threshold and Segment tick do not exist, and plays nothing when the phone's touch feedback is
  off.
- **One haptic per gesture:** a component never plays the library's own haptic as well as its named one.

### Icons

- **139 Material Symbols Rounded icons,** outlined and filled, bundled (TRD T-20; owner, 2026-12-01): the 136 names
  in DESIGN §9 plus `call_received`, `call_made` and `call_missed`, which DESIGN §11 uses for the call log. Outlined
  at rest, filled for selected, active or primary affordances. The caller gives every icon button its spoken label.

### Experimental APIs

- `MaterialShapes` (with `toShape`), `LoadingIndicator` and `ContainedLoadingIndicator` are still experimental in
  Material 3 1.5.0; screens reach them only through design-system wrappers that mirror them (PRD R-7, DESIGN §1.3
  rule 7). **A build check fails** when any module other than the design system opts in to the experimental
  Expressive API. The stable Expressive components (Concerns lists the evidence) are used directly.

### Components

Each is drawn from its inputs only: no component reads the core, the network or stored data, and the caller
decides what text, numbers and emoji to show. Looks: DESIGN §6 and §8 (and §3 for colours). Only behaviour is
written here. Each serves the later item named.

- **Floating nav bar** (item 7). The caller's items (four in the app: Chats, Updates, Calls, Settings), each with
  an icon, a label and an optional badge text. The selected item's indicator stretches with a bouncy spring and its
  icon fills (DESIGN §7). The bar slides out when the content under it scrolls down and back when it scrolls up or
  reaches the top. Its height is fixed (DESIGN §6); at 200 % its labels stay on one line and end in an ellipsis.
- **Message bubble** (items 9–11). Slots for sender, quote, content, meta and reactions; colour and side by
  direction; shape by position. **Long press** plays Long press once and calls the caller's action. **Swipe to
  reply:** a mostly horizontal drag towards the end side, never one that starts in the system back-gesture edge,
  moves the bubble with resistance and a `reply` icon scales in; crossing 64 dp plays Threshold once; releasing past
  it calls the caller's reply action once; either way the bubble springs back. Its semantics carry a "Reply" custom
  action, so the swipe is never the only way (PRD §10.8); the caller adds the others and builds the spoken summary
  (sender, content, time, status).
- **Composer pill** (item 10). Emoji button, text field (hint "Message"), attach and camera buttons, a reply-card
  slot that squares the pill's top corners (DESIGN §6). Attach and camera hide while there is text. The field grows
  with the text up to six lines (this spec; question 6), then scrolls. Sitting on the keyboard is checked in item 10.
- **Mic↔send button** (items 10, 14). Mic while the caller says there is no text, send when there is, morphing
  between them with the icons cross-fading. Spoken labels "Record voice message" and "Send" (this spec). Tapping
  Send plays Confirm and calls the caller; the mic's own gestures are item 14's and come from the caller.
- **Waveform seek bar** (item 14). DESIGN §8's 28 bars from any number of level samples (none gives flat bars);
  played part and rest coloured per DESIGN §8. Tapping or dragging seeks, and each bar crossed while dragging plays
  Segment tick. It is a slider to accessibility services, with the position text the caller gives.
- **Reaction pill** (item 11). Shows the emoji and the count text the caller gives; pops in (DESIGN §7).
- **Doodle background** (item 9). An original tile of Material Symbols outlines, not WhatsApp's pattern (PRD
  §10.7); tint and base per DESIGN §3.4 (black under AMOLED). It moves at half the vertical offset the caller gives;
  how a list supplies that offset is item 9's. The caller can turn it off (F-SET-3), leaving the plain background.
  Artwork: question 5.
- **Shape avatar** (items 7, 21, 25). A circle in lists or the chat's hero shape in headers, at the caller's size;
  the caller's image, else initials (question 4) on the tone DESIGN §3.1 gives the chat, else the `person` icon. Hero
  avatars morph on press and can rotate or breathe.
- **Connection banner** (items 7, 29). The caller's icon or a small loading indicator, and the caller's text
  (DESIGN §11's ChatsEmpty, `docs/design/screens/ChatsEmpty-{dark,light}.png`, shows an example). Slides in from
  under the app bar and out again.
- **Floating ongoing card** (items 14, 25). Slots for a leading element, title, subtitle and trailing actions; fixed
  height (DESIGN §8), text on one line with an ellipsis at 200 %.
- **Empty state** (item 29). A cluster of hero shapes with an icon, a title, a line and an optional tonal button
  (ChatsEmpty PNG); texts are the caller's.

Icon buttons inside components keep a 48 dp touch target (PRD §10.6).

### The design board

- A catalogue, used only by previews and screenshot tests, reproduces
  `docs/design/screens/00-Design-language.png` at that image's size (1760 × 1000 dp at density 2) with its sample
  texts: title block, swatches, type specimens, the seven shapes it shows (Cookie9, Cookie6, Clover, Sunny, Soft
  burst, Cookie4, Pill), components, sample bubbles, wavy progress and the AMOLED note.
- Two images: as drawn, and with AMOLED applied to its dark half. No 200 % image (a fixed board cannot reflow).
- The comparison with the PNG is the owner's side-by-side look; DESIGN §13's "differences under 4 dp" is its guide.
  The screenshot test only catches later changes to the board.

### Screenshot tests

- One command records the images and one verifies them (`recordRoborazziDebug`, `verifyRoborazziDebug`). They run
  on the JVM, without a device, the core or the network, and CI's `android` job verifies them on every pull request
  and push to `main`, failing when an image differs from the committed one.
- **Any module built with the project's Compose convention** can write screenshot tests with no further set-up, and
  render a screen at 390 × 844 dp, density 2, in DESIGN §13's variants in one call. The link screen proves it with a
  dark and a light image using the sample schemes (item 6 replaces them).
- **Images** (owner, 2026-12-02): every state below in dark and light; each component once in its default state in
  AMOLED and in dark at 200 %; right-to-left once for the bubble and the composer; the board as above. Components are
  drawn 390 dp wide at density 2. Every preview and image uses DESIGN §12's sample data only.

| Component | States recorded |
|---|---|
| Nav bar | each item selected; with badges; hidden |
| Bubble | Single, First, Middle, Last, each incoming and outgoing; mid-swipe past 64 dp |
| Composer | empty; with text (attach and camera hidden); six lines; with a reply card |
| Mic↔send | mic; send |
| Waveform | no samples; half played; fully played |
| Reaction pill | one emoji and count; three emoji and count |
| Doodle | on; off |
| Shape avatar | image; initials; icon; each of the six hero shapes; pressed (circle) |
| Banner | with icon; with loading indicator |
| Ongoing card | with all slots |
| Empty state | with button; without |

### The link screen

- The link screen from change 004 is drawn inside the theme: its colours become the wallpaper's and its text Roboto
  Flex in the M3 styles it already uses. Its words, layout, fields and behaviour do not change.

### The build and the commands

- The version catalogue gains the screenshot-test libraries (Roborazzi, Robolectric) and the shapes library the
  morphs need.
- `CLAUDE.md`'s Commands change in three rows: Lint (`MissingApplicationIcon` now expected until item 8, question 3), Unit tests
  (the new count and test classes), Screenshot tests (`.\gradlew verifyRoborazziDebug`, healthy output
  `BUILD SUCCESSFUL` with the number of images compared, recorded in `build.md`).

## What will not change

- **The link screen's behaviour and words;** its redesign to `docs/design/screens/LinkCode-*.png` is item 6.
- **No stored settings:** no theme or AMOLED preference; item 28 adds both with the Appearance screen.
- **No navigation:** no navigation shell or new screens in the app; the nav bar exists as a component only (item 7).
  The catalogue is not reachable in the app.
- **DESIGN §8's other custom pieces** (chat row, quote block, link preview, media bubble, voice-note player, poll,
  typing bubble, date and system chips, quick reaction bar, mention popup, expression panel, pairing-code card, QR
  tile), the sender-name palette (PRD §10.2), shared-element transitions, the waveform's wavy style and audio-driven
  breathing come with the items that show them (intent, assumption accepted 2026-12-01).
- **The bridge, the core, the connection service, `core:data`:** untouched (item 5 runs in parallel).
- **No network** from anything here.
- **The application ID, SDK levels, ABIs and permissions.**
- **The PRD, TRD and DESIGN.md** are not edited by this change; edits this spec suggests are listed under Concerns
  for the owner (SDLC-GUIDE.md, 7.18).

## Rules and edge cases

- **Colours come only from the theme.** No component or screen names a colour except the literal values DESIGN.md
  itself gives (AMOLED values, sample schemes, black for media and video calls, the QR tile, the seven label colours
  for user-made chat labels, scrim and overlay alphas). This change uses only the AMOLED values and sample schemes.
- **A ROM that returns a bad scheme without throwing** is used as is (Risks).
- **Wallpaper or dark-theme change while the app is open:** the screen is recreated and keeps its state (as across
  rotation since change 004).
- **200 % font:** components grow; the fixed-height nav bar and ongoing card keep one line and an ellipsis; nothing
  else clips or overlaps.
- **Right-to-left:** start and end swap: bubble sides and corners, the swipe direction, nav order.
- **Long text:** banner and empty state wrap; a bubble wraps at its maximum width; unbroken text (a URL) breaks
  anywhere rather than overflowing; glyphs Roboto Flex lacks come from the system's fallback font.
- **Hero shape and tone** both derive from the chat ID (DESIGN §3.1, §5.3); chats whose IDs map to the same index
  share a look.
- **Haptics still play under reduced motion;** none play from a screenshot test.
- **Existing data:** none is read or written.

## Intent's open questions

1. Material 3 1.5.0 has every API TRD §8.5 assumes (Concerns, evidence); the nav bar's items are ZapFast's own.
2. Behaviour needing a screen around it: swipe and long press are tested on the bubble alone; the nav bar's hiding
   on a test list; parallax and the composer on the keyboard are checked in items 9 and 10.
3. The board is compared by the owner's eye, with DESIGN §13's tolerance as a guide.
4. The doodle artwork: question 5.

## Alternatives considered

- **Store the theme choice now:** a store with no screen to change it; the owner chose fixed defaults (owner,
  2026-12-01).
- **A debug-only catalogue screen in the app:** would show real wallpaper colours on the phone, but adds a screen and
  a way to reach it before item 7's navigation; the link screen already shows the theme on the phone.
- **Downloadable Google Fonts:** smaller APK, but a network fetch through Google Play services, which PRD §5 and
  D-17 ("bundled") rule out.
- **The `material-icons-extended` library:** Material Icons, not Material Symbols Rounded (TRD T-20), and no longer
  updated.
- **Only the components the first screens need:** less to review now and no risk of building a component before
  its screen shapes it; but screenshot set-up, review and image churn would recur in every item. The owner chose all
  of TRD §8.6 (owner, 2026-12-01).
- **The library's own nav bar items:** their indicator size is fixed by the library, so DESIGN §6's 64 → 72 dp
  indicator cannot be drawn with them (Concerns).
- **A fallback scheme computed at run time from the seed:** the same colours as a fixed table, plus a colour library
  for a path no reference phone takes (depends on question 1).

## Risks and limits

- **Privacy:** previews and committed images use DESIGN §12's sample names and texts only, never real chats, numbers
  or codes; screenshot tests never start the core.
- **Third-party files:** Roboto Flex (SIL Open Font License) and Material Symbols (Apache 2.0) come from Google's
  published releases at a pinned version, with their licence notices kept in the repository.
- **Experimental APIs change** (PRD R-7): a rename breaks the build only in the design system; a visual change shows
  in the images.
- **Components built before their screens** may need adjusting in those items, with their images.
- **JVM images are not the phone's:** fonts and shadows render a little differently, and images recorded on Windows
  may differ from Linux ones, so the images are verified where CI records them (the plan decides how they are
  recorded locally). Robolectric may ignore Roboto Flex's width and optical-size axes; the plan's first step checks
  it, and if so the type values rest on their unit test and the phone (AC-1, AC-5). Wallpaper colours cannot be
  shown on the JVM, so images use the sample schemes.
- **A ROM that gives a bad scheme without throwing** is not detected. Expected: crDroid on the OnePlus uses Android's
  own wallpaper colours; AC-1 checks it.
- **APK size:** Roboto Flex adds about 1.7 MB and the 278 icon files a little; resource shrinking in release builds
  (item 8) keeps only icons the code references. `build.md` records the debug APK size and first-draw time before
  and after (PRD NFR-1).
- **Image churn:** a Compose or Material update can change many images at once; that update's change re-records them.
- **Size of the change:** the plan may land the foundation and the screenshot set-up before the components, so item 6
  is unblocked sooner.

## Acceptance criteria

Every look and state in "Screenshot tests" is checked by AC-16's images; the rows below add what images cannot show.
"Compose UI test" means a JVM test (Robolectric), like the unit tests.

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | The debug app runs on the OnePlus with two different wallpapers, in light and then dark theme, the wallpaper changed once while the app is open | The link screen's colours follow the wallpaper and the theme, its text is Roboto Flex, its state survives the change; texts and behaviour are those of change 004 | Hands-on run; screenshots with no number entered |
| AC-2 | The theme is given each choice (System in light and in dark, Light, Dark) with AMOLED off and on | Light or dark as in "Light or dark"; when dark with AMOLED, the seven roles of DESIGN §3.2 and `surfaceDim` take the AMOLED values and every other role is unchanged; when light, nothing changes | Unit test |
| AC-3 | The wallpaper scheme's system call throws | The fallback scheme from seed `#00A884` is used, light or dark | Unit test |
| AC-4 | The sample schemes are built | Every role equals DESIGN §3.3; no app setting selects them | Unit test; review of the diff |
| AC-5 | The type scale is built | Each style DESIGN §4 names has all its values; the others keep the library's size, line height and weight; all use Roboto Flex; `pairingCode` and the tabular forms use tabular figures | Unit test |
| AC-6 | The shapes are built | Corner scale, bubble shapes (four positions, both directions, RTL) and hero shapes match DESIGN §5.1–§5.3; a chat's hero shape is the same on every run for any chat ID, including one whose hash is the smallest integer | Unit test |
| AC-7 | A hero avatar is pressed and released, with animations on and with "Remove animations" switched on while it is shown | It morphs to a circle and back; with the setting on, it changes at once and rotation and breathing stop, without restarting the app | Compose UI test |
| AC-8 | Each named haptic is played | The matching feedback type is requested | Unit test |
| AC-9 | The icon set is built | All 139 names exist, outlined and filled | Unit test |
| AC-10 | A module other than the design system opts in to the experimental Expressive API | The build check fails; the wrappers cover every experimental API the components use, and only the design system opts in | Build check; review of the diff |
| AC-11 | The nav bar is shown with an item selected and badge texts, and a list under it is scrolled down then up | The selected item's indicator is DESIGN §6's selected size with a filled icon; badges show the caller's text; the bar hides and returns | Compose UI test |
| AC-12 | A bubble is dragged towards its end side to 40 dp and released, then to 80 dp and released | First: no reply, no haptic, springs back. Second: Threshold once at 64 dp, the reply action once, springs back. Its semantics include a "Reply" custom action | Compose UI test |
| AC-13 | A bubble is long-pressed | Exactly one haptic (Long press) plays and the caller's action runs once | Compose UI test |
| AC-14 | The mic↔send button is told there is text, then none; Send is tapped | It morphs mic → send and back; its label is "Record voice message" or "Send"; Send plays Confirm and calls the caller once | Compose UI test |
| AC-15 | The waveform is given 0, 7, 28 and 500 samples and dragged across | Always 28 bars (flat for 0); dragging seeks and plays Segment tick per bar crossed | Unit test; Compose UI test |
| AC-16 | The images listed under "Screenshot tests" are recorded | They exist for every state and variant listed; at 200 % nothing clips or overlaps except the one-line ellipsis of the nav bar and ongoing card | Screenshot tests; the owner looks at them in the pull request |
| AC-17 | The board image is set beside `00-Design-language.png` | Same layout, colours, type sizes and shapes; differences only in anti-aliasing or under about 4 dp | The owner's side-by-side look |
| AC-18 | The doodle is drawn in dark, light and AMOLED, and turned off | Tint and base per DESIGN §3.4 (black under AMOLED); off shows the plain background; the artwork is original | Screenshot tests; the owner approves the artwork |
| AC-19 | A shape avatar gets an image, a name, and a name with no letters | Image; initials (question 4) on the chat's tone; `person` icon | Unit test; images |
| AC-20 | The composer gets text, then text of ten lines | Attach and camera hide; the field stops growing at six lines and scrolls | Compose UI test |
| AC-21 | A screenshot test is written in a module built with the Compose convention, and for the link screen | It needs no set-up beyond the test; the link screen's dark and light images are recorded | Screenshot tests |
| AC-22 | An image is changed and `verifyRoborazziDebug` runs in CI | It fails and names the image; with the committed images it passes | CI on the pull request |
| AC-23 | The project's checks run | `spotlessCheck detekt lint`, `test`, `verifyRoborazziDebug`, `:app:assembleDebug` and `:core:bridge:connectedDebugAndroidTest` (change 004's tests, on the emulator `zapfast_api35`) pass, with output shown; lint's only warning is `MissingApplicationIcon` (question 3) | Local runs and CI |

## Concerns

- **DESIGN §3.2 does not name `surfaceDim`.** This spec blackens it under AMOLED (owner, 2026-12-02); adding it to
  DESIGN §3.2 is the owner's edit.
- **DESIGN §7 says reduced motion uses "fades only";** with "Remove animations" on, Android makes every animation
  instant, fades included, and the owner chose to follow it (2026-12-02). DESIGN §7 and PRD §10.5 ("fades or
  instant") could say "instant" (owner's edit).
- **TRD §8.6 says the waveform has 48 bars; DESIGN §8 says 28.** This spec follows DESIGN (TR-009); amending the TRD
  is the owner's edit.
- **The nav bar:** DESIGN §8 says `ZapNavBar` wraps `ShortNavigationBar`. In Material 3 1.5.0 the library's
  `ShortNavigationBarItem` has no setting for its indicator's size, so the 64 → 72 dp indicator needs ZapFast's own
  items inside the library's bar.
- **Hero shape and initials tone are paired:** both come from the chat ID (DESIGN §3.1, §5.3), so a chat's shape
  predicts its tone. Making them independent would be a DESIGN edit.
- **`CLAUDE.md` says lint's `MissingApplicationIcon` warning stays "until item 4";** the owner moved the icon to
  item 8 (question 3), so that note changes.
- **The TRD's `[VERIFY@M1]` points** (TRD §8.4, §8.5), read from `material3-android-1.5.0` on 2026-12-02: the six
  hero shapes, `Pill` and `Circle` exist under DESIGN's names. `MaterialExpressiveTheme`, `MotionScheme`,
  `Typography` with its emphasized styles, the flexible top app bars, `ButtonGroup`, `ToggleButton`,
  `HorizontalFloatingToolbar`, the wavy progress indicators, `ShortNavigationBar` and `FloatingActionButtonMenu`
  carry no experimental annotation; `MaterialShapes`, `toShape` and the loading indicators do. `build.md` repeats
  this for the owner's TRD edit.

## Questions for the owner

1. **The fallback scheme's values.** DESIGN §3.2 gives the seed `#00A884` and "tonal spot" but no values. I propose
   generating them once with Material Color Utilities' tonal-spot scheme (the algorithm Android uses for wallpaper
   colours) and fixing them in the code with how they were made. Do you also want the table added to DESIGN §3.2
   (your edit), or is the code enough?

   **Answer (owner, 2026-12-02):** Code only: the values live in the design system with how they were generated; DESIGN.md unchanged.

2. **The type scale's unnamed styles.** I read DESIGN §4 as: the styles it names take its values ("headlineMedium
   (emphasized)" sets the emphasized variant, so plain `headlineMedium` keeps the library's 28/36 at 400); every
   style it does not name keeps the library's size and weight in Roboto Flex. Is that right?

   **Answer (owner, 2026-12-02):** Yes, that reading.

3. **The launcher icon.** `CLAUDE.md` expects the `MissingApplicationIcon` warning to end with item 4, but nothing
   designs the icon. Leave it for later (item 8, release), or add one now, for example the welcome screen's
   Cookie9 mark as an adaptive and themed icon?

   **Answer (owner, 2026-12-02):** Later: no launcher icon in this change; it comes with item 8 (release), and `CLAUDE.md`'s note moves to item 8.

4. **Initials.** I propose: the first letter of the first word and of the last word of the name, upper-cased (one
   letter for a one-word name); words that start with something other than a letter are skipped; no letter at all
   shows the `person` icon. "Maya Rodriguez" → "MR", "Élodie" → "É", "+44 7700 900123" → icon. Agreed?

   **Answer (owner, 2026-12-02):** Agreed, as proposed.

5. **The doodle artwork.** I would draw an original tile from the bundled Material Symbols outlines and show it to
   you in the pull request's images; you approve or ask for changes there. Agreed, or do you want to supply or
   sketch the tile?

   **Answer (owner, 2026-12-02):** Claude draws the tile from the bundled outlines; the owner approves it in the pull request's images.

6. **The composer's height.** Nothing gives a maximum. I propose the field grows up to six lines, then scrolls.
   Agreed?

   **Answer (owner, 2026-12-02):** Six lines, then the field scrolls.

## Revisions

None.

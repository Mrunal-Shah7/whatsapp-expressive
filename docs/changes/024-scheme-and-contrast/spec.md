# Spec: vivid colours and the contrast outline (overhaul step 2b)

**Status:** Accepted (owner, 2026-12-22)
**Triage:** [TR-051](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-22
**From:** [DESIGN.md](../../design/DESIGN.md) v1.1 §3.1 (roles), §3.2 (scheme sources), §3.4 (fixed colours), §3.5
(contrast), §6 (bubble meta), §8 (quote block), §13, §15 rows 8 and 11; [PRD](../../../PRD.md) §10.2 and §10.8; [spec
020](../020-expressive-overhaul/spec.md), "The later changes"
**Modules:** [10 Platform](../../system-review/10-platform.md); through the theme and shared components [01
Onboarding](../../system-review/01-onboarding-and-linking.md), [02 Chat
list](../../system-review/02-chat-list-and-organization.md), [03
Conversation](../../system-review/03-conversation-and-messaging.md) and [04
Media](../../system-review/04-media-voice-and-expressions.md)
**EGM review:** spec 2026-12-22: 1 blocker, 8 major, 7 nit (16 consolidated from 76 raw); 16 fixed, 0 contested, 4
escalated and answered by the owner (their fixes counted), 0 declined (the raw suggestions the last stage rejected are
in its report)

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

ZapFast is the owner's own WhatsApp client. Today it shows the colours Android hands to every app. This change makes
ZapFast build its own, more vivid colours from the accent colour chosen on the phone, and draws a thin outline around
floating surfaces when the phone's contrast setting is raised. The small time line in every bubble gets slightly
stronger, and accents on black or over photos become light enough to see in light mode. No setting is added, and
nothing moves.

## Words used here

- **Scheme:** the full set of named colours the screens use (DESIGN §3.1), such as `primary` for accents and `surface`
  for backgrounds.
- **The phone's accent:** the colour of the phone's "Wallpaper & style", as Android publishes it to apps. **An accent**
  in ZapFast is the scheme's `primary`, made from it.
- **Vivid:** Material's Vibrant style in its 2021 form: the strongest accents, and backgrounds with only a hint of them.
- **Raised contrast:** Android 14's contrast setting at anything above standard, which includes medium and high.
- **The time line** of a bubble: the time, "Edited" and the ticks.
- **Own bubbles:** the owner's messages, on `primaryContainer`. **Received bubbles:** everyone else's.
- **AMOLED:** the pure black version of the dark theme. No screen can switch it on until Settings › Appearance exists
  (build-order item 28), so here it is only tested.
- **WCAG AA:** text stands out from what it sits on by at least 4.5 to 1; icons and outlines by at least 3 to 1.
- **The sample host:** the debug-only screens on made-up chats (change 023). Every comparison picture comes from it.

## What will change

### The colours

- **Vivid, from the phone's accent,** in light and dark, on every screen but the fixed black and white parts below. The
  owner chose it on 2026-12-22 from pictures in the phone's own violet: [dark](colours-dark.jpg),
  [light](colours-light.jpg), column A.
- **The hue follows the phone; the strength is ZapFast's.** A phone style that turns the hue still shows in ZapFast,
  because apps see the accent after it.
- **At the phone's contrast setting:** the colours follow it as Material defines, except inside own bubbles (below).
- **No accent to read:** the same style from ZapFast's green, `#00A884`. It replaces the two fixed fallback schemes.
- **A phone set to greyscale:** when its accent has practically no colour, ZapFast uses the vivid scheme with the
  colour taken out. A pale accent that still has a hue gets the vivid scheme. Material's own grey style is not used: it
  leaves links and ticks at 1.5 to 1 in own bubbles.
- **They follow the phone while ZapFast is open:** a change of the accent, of light or dark, or of the contrast setting
  shows without starting the app again.
- **AMOLED** replaces only the backgrounds, at every contrast.

### The outline at raised contrast

At raised contrast these get a 1 dp line in `outline`, drawn inside their edge, so nothing moves or changes size:

- the nav bar and the conversation's top bar;
- the message box, with one line round it and any reply, edit or link card on it;
- message bubbles, both ways, and the typing bubble;
- the date pill, the unread pill, system chips and the jump button;
- the connection banner and the ongoing card (no screen shows them yet);
- the message menu, the country list and the caption sheet;
- onboarding's cards (Welcome, Permissions, the pairing code, the status, Syncing).

**No line** for a surface inside another outlined one (a quote or link card in a bubble), for one that already has a
ring or line (the reaction pill), or for a small accent-coloured control (the send button, badges). Later toolbars and
sheets get it from the same place. Otherwise there is no outline.

### Own bubbles

Material moves the background of own bubbles towards its accents as contrast rises, until links, ticks, quoted text and
"Not sent" stand out by only 1.5 to 1. So **own bubbles, and everything in them, keep their standard colours at every
contrast setting.** At raised contrast they get the outline, and the time line is drawn at full strength.

Everything in them then stands out by at least 5.0 to 1, worked out for 72 hues and for grey, in light and dark, inside
quotes and link cards too, apart from ticks that are faint on purpose:

**Read ticks take the bubble's full text colour; the other ticks take 65 % of it,** at every contrast. They then differ by
at least 1.7 to 1 for every accent, and the faint ones stand out by at least 3 to 1. In the accent colour, as before, read
ticks would be all but the same as delivered ones in dark mode (1.0 to 1). Over a photo they keep the accent.

The price: text in own bubbles
does not get stronger at raised contrast, apart from the time line.

### The time line

Its strength goes from 75 % to 85 % of the bubble's text colour, in own and received bubbles, at every contrast. In own
bubbles in light mode that takes it from 4.0 to 5.0 to 1, so it meets WCAG AA. Today it does not.

### Accents on black and over photos

The player's play button and seek bar, and the ticks on a photo or video without a caption, sit on black or on a dark
patch. In light mode they use the light theme's dark accent there, at 1.3 to 3.2 to 1. They now use the dark theme's
accents in light mode too.

## What will not change

- **Layout, sizes, words, icons, motion and haptics,** and which named colour each part uses, except as above.
- **The black of the media viewer and player, their white text, and the QR code** (DESIGN §3.4), at every scheme and
  contrast.
- **Notifications and the launcher icon:** Android colours those.
- **The existing screenshot tests' sample colours** (DESIGN §3.3).
- **Settings, stored data, permissions, the core and the bridge.**

## Rules and edge cases

- **When the colours change while ZapFast is open,** the open screen, typed text and the scroll position stay. Android
  may rebuild the screen for such a change, as it does today for light and dark, so a playing video may stop and an
  open menu may close.
- **Android 12 and 13** have no contrast setting: always standard, no outline.
- **Lowered contrast** counts as standard.
- **Any accent,** also yellow or very pale: text on every pair of colours the app uses meets WCAG AA at standard,
  medium and high.
- **Ticks over a nearly white photo** reach 2.8 to 1, just short of 3, because the dark patch lets the photo through.
  The time beside them stays white and readable.
- **The pairing code card and avatars** take their colours from the scheme, so they get more vivid too.
- **Existing data:** none is touched.

## Alternatives considered

- **B, Material's newest vivid style (2025):** backgrounds turn purple, and quotes and read ticks fade into own bubbles
  in dark mode (column B). The owner chose A.
- **C, calm (tonal spot):** close to today, so it does not bring the more vivid colours the intent asks for. It stays
  the way back: one value in the same code.
- **The phone's own scheme:** what the app does now. How strong it is depends on the phone's style, which leaves the
  owner's backgrounds grey ([spec 020](../020-expressive-overhaul/spec.md), question 1).
- **A stronger colour for each part of an own bubble at raised contrast,** with the read ticks on a small pill: this
  spec's first version. It missed several parts, failed inside quotes and could rewrap a message.
- **Copying Google's colour source into the repository** instead of a library: the same code, but ours to update.
- **Google's Material Components library,** which holds the same code, marked as private to that library.
- **Outlines at every setting:** busier, against DESIGN §2.
- **A style or contrast switch in the sample host:** a second way to set what the phone already sets.

## Risks and limits

- **Vivid may be too much every day,** above all own bubbles in dark mode. The owner uses it on the phone before the
  merge, and C is one value away.
- **A new library in the app.** `com.materialkolor:material-color-utilities` 6.1.0 (26 November 2026): Google's colour
  code, republished; licences Apache 2.0 and MIT; 261 KB before shrinking; its published dependencies are Kotlin's
  standard library and a small annotations file. It is pinned and used in one place, so it can be replaced.
- **APK size:** the release is already over PRD NFR-8's 45 MB, at 45.2 MB. The owner decided on 2026-12-06 that this is
  reported, not failed, and item 30 owns it. The build note gives the size before and after.
- **The raised-contrast half shows only when the owner uses that setting.** The OnePlus has Android's contrast screen
  (checked 2026-12-22); whether it is easy to find in the menus was not looked at. For the checks the setting is raised
  over USB and put back.
- **The ratios here were worked out** with Google's own tool, not measured on a screen. AC-5 repeats them on the code
  that ships.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | ZapFast opens on the OnePlus | Light and dark show vivid colours in the phone's hue, as in column A | Unit test on the violet's values; phone run |
| AC-2 | The phone's accent, light or dark, or the contrast setting changes while a chat is open with text typed | The colours change; the open chat, the text and the scroll position stay | Test with the screen rebuilt; phone run |
| AC-3 | No accent can be read | The vivid scheme from `#00A884` | Unit test |
| AC-4 | The accent has practically no colour; a pale accent with a hue | The vivid scheme without colour; the vivid scheme | Unit test on both sides of the limit |
| AC-5 | Accents all round the colour wheel, and grey, in light, dark and AMOLED, at standard, medium and high | Every text pair in use, reduced strengths and the quote overlay included, is at least 4.5 to 1; ticks at least 3 to 1 on what they sit on (a nearly white photo: 2.8); at raised contrast the outline at least 3 to 1 on what is behind the surface | Unit test over all of them |
| AC-6 | Contrast is raised | Each surface listed has the outline, none of the exceptions has, and size and place are the same as without | Unit test on sizes; test images in the real scheme from a fixed violet |
| AC-7 | Contrast is standard or lowered, or the phone runs Android 12 or 13 | No outline; the standard scheme | Unit test; existing screenshots |
| AC-8 | An own bubble has a quote, a link card, a mention, a forwarded line, "Not sent" and read ticks, at raised contrast | All keep their standard colours; the time line is at full strength; there is an outline | Test images as in AC-6 |
| AC-9 | The player and a photo without a caption show in light mode | Accents are the dark theme's; black and white stay black and white, at raised contrast too | Screenshot tests; unit test |
| AC-10 | The existing screenshots are compared | Only the time line with its ticks, the accents of AC-9 and Link's step numbers differ; every changed image is shown to the owner | Screenshot tests |
| AC-11 | The release is built | The APK's size before and after is in the build note, and the library's licences are recorded | CI; build note |
| AC-12 | The owner uses the build on the phone, at standard and raised contrast | The owner accepts the colours and the outline | The owner's word, in the build note |

## Concerns

- **DESIGN §3.2 says "vibrant" without the form.** Material has two; the owner chose the 2021 one.
- **DESIGN §6 sets the time line at 75 %,** against PRD §10.8's WCAG AA.
- **DESIGN §3.5 lists fewer surfaces** ("nav bar, composer pill, toolbars, cards, bubbles, sheets"). The others listed
  above float in the same way, so they are included.
- **DESIGN §3.4 calls the player black and white,** but its controls are drawn in accents.
- **PRD D-16 says "Wallpaper dynamic color only"** with a fixed fallback scheme, against PRD §10.2.
- **TRD §6.1 and §8.1** lack the library and show the old way of getting colours.

This change corrects all of these documents, as the owner agreed (questions 2 and 5): DESIGN and the PRD in their own
`DESIGN: …` pull request, the TRD with the code.

## Questions for the owner

1. **The library.** Add `material-color-utilities` 6.1.0 as described under "Risks and limits"?
   **Answer (owner, 2026-12-22):** Yes.
2. **The documents.** May DESIGN §3.2, §3.5 and §6 and TRD §6.1 and §8.1 follow this spec?
   **Answer (owner, 2026-12-22):** Yes.
3. **The time in the owner's own bubbles** at 85 % instead of 75 %?
   **Answer (owner, 2026-12-22):** Yes.
4. **Read ticks at raised contrast** on a small pill?
   **Answer (owner, 2026-12-22):** Yes; then replaced the same day by question 5's first point.
5. **From the review.** Own bubbles keep their standard colours at raised contrast, without the pill; accents on black
   and over photos use the dark theme's colours; the stronger time line in received bubbles too; DESIGN §8 and PRD D-16
   corrected as well? **Answer (owner, 2026-12-22):** Yes to all four ("Apply all").

6. **From the check of the build.** Read ticks in own bubbles in the full text colour and the others fainter; the play button
   in light mode in the dark theme's accent, though fainter on black than before; Link's step numbers in their badge's text
   colour, at standard contrast too? **Answer (owner, 2026-12-22):** Yes ("Yes, change them").

## Revisions

- 2026-12-22, while building: question 6's three points ("Own bubbles", AC-10).
- 2026-12-22: the EGM review's 16 fixes (owner-approved): one rule for own bubbles instead of a table and a pill;
  accents on black; the time line both ways; grey; what survives a colour change; the outline's exceptions; test images
  in the real scheme; AC-5; documents and terms.

# Spec: vivid colours and the contrast outline (overhaul step 2b)

**Status:** Draft
**Triage:** [TR-051](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-22
**From:** [DESIGN.md](../../design/DESIGN.md) v1.1 §3.1 (roles), §3.2 (scheme sources), §3.4 (fixed colours), §3.5
(contrast), §6 (bubble meta), §13, §15 rows 8 and 11; [PRD](../../../PRD.md) §10.2 and §10.9; [spec
020](../020-expressive-overhaul/spec.md), "The later changes"
**Modules:** [10 Platform](../../system-review/10-platform.md); through the theme and shared components [01
Onboarding](../../system-review/01-onboarding-and-linking.md), [02 Chat
list](../../system-review/02-chat-list-and-organization.md), [03
Conversation](../../system-review/03-conversation-and-messaging.md) and [04
Media](../../system-review/04-media-voice-and-expressions.md)
**EGM review:** not run

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

ZapFast is the owner's own WhatsApp client. Today it shows the colours Android hands to every app. This change makes
ZapFast build its own, more vivid colours from the accent colour chosen on the phone, and draws a thin outline around
floating surfaces when the phone's contrast setting is raised. It also repairs text that would become hard to read at
raised contrast. No setting is added, and nothing moves.

## Words used here

- **Scheme:** the full set of named colours the screens use (DESIGN §3.1), such as `primary` for accents and `surface`
  for backgrounds.
- **Accent colour:** the colour picked in the phone's "Wallpaper & style", as Android shows it to apps.
- **Vivid:** Material's Vibrant style in its 2021 form: the strongest accents, and backgrounds with only a hint of the
  accent.
- **Contrast setting:** Android 14's choice of standard, medium or high contrast. **Raised** means medium or high, or
  anything above standard.
- **AMOLED:** the pure black version of the dark theme. No screen can switch it on until Settings › Appearance exists
  (build-order item 28).
- **WCAG AA:** text stands out from its background by at least 4.5 to 1; icons and outlines by at least 3 to 1.
- **The time** in a bubble: the small line with the time and the ticks.
- **The sample host:** the debug-only screens on made-up chats (change 023).

## What will change

### The colours

- **Vivid, from the phone's accent colour,** in light and dark, on every screen. The owner chose it from pictures in
  the phone's own violet: [dark](colours-dark.jpg), [light](colours-light.jpg), column A.
- **The hue is the phone's; how strong it is, is ZapFast's.** The phone's own colour style (such as the one that keeps
  backgrounds grey) no longer matters.
- **At the phone's contrast setting,** so text colours get stronger as it is raised.
- **No accent colour to read:** the same style from ZapFast's green, `#00A884`. It replaces the two fixed fallback
  schemes.
- **A phone set to greyscale stays greyscale:** when the accent has practically no colour, ZapFast uses a grey scheme,
  rather than inventing a hue.
- **They follow the phone while ZapFast is open:** a change of wallpaper colours, of light or dark, or of the contrast
  setting shows without restarting the app, and nothing typed or scrolled is lost.
- **AMOLED** replaces only the backgrounds, as today.

### The outline at raised contrast

When contrast is raised, these get a 1 dp line in `outline`, drawn inside their edge, so nothing moves or changes size:

- the nav bar, the conversation's top bar, the message box with its reply, edit and link cards;
- message bubbles, both ways, and the typing bubble;
- the date pill, system chips and the jump button;
- the connection banner and the ongoing card;
- the message menu, the country list and the caption sheet;
- onboarding's cards (Welcome, Permissions, the pairing code, the status card, Syncing).

At standard or lowered contrast there is none. Later toolbars and sheets get it from the same place.

### Text that stays readable

The accent colour on the owner's own bubbles is readable at the standard setting. When contrast is raised, both move
towards each other, down to 1.5 to 1. It comes from how
Material builds its colours, so today's scheme very likely has it too (worked out, not seen on the phone). So:

| In the owner's own bubbles | Standard | Raised |
|---|---|---|
| Links, a quoted name, a link card's site | accent colour, as today | the bubble's text colour |
| Read ticks | accent colour, as today | the bubble's text colour, on a small pill of it, colours swapped, so read still differs from delivered |
| The time | the text colour at 85 % instead of 75 % (question 3) | the text colour in full |

At 75 % the time falls to 4.0 to 1 in light, below WCAG AA, today as well as in vivid.

## What will not change

- **Layout, sizes, words, icons, motion and haptics;** which colour name each part uses, except the table above.
- **The media viewer, player and QR code:** fixed black and white (DESIGN §3.4).
- **Notifications and the launcher icon:** Android colours those.
- **The screenshot tests' sample colours** (DESIGN §3.3).
- **Settings, stored data, permissions, the core and the bridge.**

## Rules and edge cases

- **Android 12 and 13** have no contrast setting: always standard, no outline.
- **Lowered contrast** counts as standard: text never gets weaker than the standard scheme.
- **Any accent colour,** also yellow or a very pale one: text on every pair of colours the app uses meets WCAG AA at
  standard, medium and high.
- **AMOLED at raised contrast:** black backgrounds and the outline together.
- **The colours change while a video plays, a menu is open or text is half typed:** all of it carries on.
- **The Link code card and avatars** take their colours from the scheme, so they get more vivid too.
- **Existing data:** none is touched.

## Alternatives considered

- **B, Material's newest vivid style (2025):** backgrounds turn purple, and in dark mode quotes and read ticks vanish
  in the owner's own bubbles. The owner chose A.
- **C, calm (tonal spot):** close to today. It stays the way back if vivid tires the eye; it is one value in the same
  code.
- **The phone's own scheme:** what the app does now; the owner chose against it (change 020, question 1).
- **Copying Google's colour source into the repository** instead of a library: the same code, but ours to update.
- **Google's Material Components library,** which holds the same code: it is marked as private to that library, and is
  far larger.
- **Outlines at every setting:** busier, against DESIGN §2.

## Risks and limits

- **Vivid may be too much every day,** above all the owner's own bubbles in dark mode. The owner uses it on the phone
  before the merge, and C is one value away.
- **A new library in the app.** `com.materialkolor:material-color-utilities` 6.1.0 (26 November 2026): Google's colour
  code, republished; licences Apache 2.0 and MIT; 261 KB before shrinking; it needs only Kotlin's own library and one
  small annotations file. It has no network or storage code. It is pinned and used in one place, so it can be replaced.
- **APK size:** the release was already 45.2 MB against PRD NFR-8's 45 MB. The build note gives the size before and
  after; item 30 owns the limit.
- **Screenshot tests cannot show the phone's colours.** Tests check the colours' numbers instead, and the owner looks
  at the phone.
- **The OnePlus may not offer the contrast setting** in its own menus. For the checks it is raised over USB and put
  back.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | ZapFast opens on the OnePlus | Light and dark show vivid colours in the phone's hue, as in the pictures, column A | Unit test on the violet's values; phone run |
| AC-2 | The accent colour, light or dark, or the contrast setting changes while a chat is open with text typed | The colours change; the text, the scroll position and a playing video stay | Test; phone run |
| AC-3 | No accent colour can be read | The vivid scheme from `#00A884` | Unit test |
| AC-4 | The accent has no colour | A grey scheme | Unit test |
| AC-5 | Accents all round the colour wheel, light and dark, at standard, medium and high | Every text pair in use is at least 4.5 to 1; read ticks and outlines against what is behind the surface at least 3 to 1 | Unit test over all of them |
| AC-6 | Contrast is raised | Each surface listed has the outline; its size and place are the same as without | Screenshot tests, dark and light; unit test on sizes |
| AC-7 | Contrast is standard or lowered, or the phone runs Android 12 or 13 | No outline; text no weaker than at standard | Screenshot tests; unit test |
| AC-8 | AMOLED with vivid | The backgrounds are DESIGN §3.2's blacks; accents are vivid | Unit test |
| AC-9 | An own bubble has a quote, a link, the time and read ticks, at each contrast | It follows the table; read differs from delivered without colour | Screenshot tests |
| AC-10 | The existing screenshots are compared | Only the time's strength in the owner's own bubbles differs; every changed image is shown to the owner | Screenshot tests |
| AC-11 | The release is built | The APK's size before and after is in the build note, and the library's licences are recorded | CI; build note |
| AC-12 | The owner uses the build on the phone, at standard and raised contrast | The owner accepts the colours and the outline | The owner's word, in the build note |

## Concerns

- **DESIGN §3.2 says "vibrant" without the form.** Material has two; the owner chose the 2021 one. Question 2 asks to
  write that in.
- **DESIGN §6 fixes the time at 75 %,** against PRD §10.9's WCAG AA. Question 3.
- **DESIGN §3.5 lists fewer surfaces** ("nav bar, composer pill, toolbars, cards, bubbles, sheets"). The top bar, date
  pill, chips, menus and jump button float in the same way, so they are included.
- **TRD §8.1 shows the old way** of getting colours, and the TRD's library table lacks the new library. Question 2.

## Questions for the owner

1. **The library.** Add `material-color-utilities` 6.1.0 as described under "Risks and limits"? Recommendation: yes.
   **Answer (owner, 2026-12-22):** Yes.
2. **The documents.** May DESIGN §3.2 name the 2021 form and the greyscale rule, §6 and §3.5 follow this spec, and TRD
   §6.1 and §8.1 name the library and the new way? Recommendation: yes.
   **Answer (owner, 2026-12-22):** Yes.
3. **The time in the owner's own bubbles.** 85 % instead of 75 %, so it meets WCAG AA? It gets slightly stronger on
   every phone. Recommendation: yes.
   **Answer (owner, 2026-12-22):** Yes.
4. **Read ticks at raised contrast.** On a small pill in swapped colours, so they still differ from delivered ones?
   Recommendation: yes. It never shows at the standard setting.
   **Answer (owner, 2026-12-22):** Yes.

## Revisions

None.

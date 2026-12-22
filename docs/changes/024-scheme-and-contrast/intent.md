# Intent: vibrant colours and the contrast outline (overhaul step 2b)

**Status:** Accepted (owner, 2026-12-22)
**Triage:** [TR-051](../../triage.md) · **Raised by:** Owner · **Written:** 2026-12-22 by Claude, from the owner's
decisions in change 020
**From:** [DESIGN.md](../../design/DESIGN.md) v1.1 §2 (principles), §3.2 (scheme sources), §3.5 (contrast), §13 (the
owner checks colour on the phone), §15 (rows 8 and 11); [PRD](../../../PRD.md) §10.2;
[spec 020](../020-expressive-overhaul/spec.md), "The later changes" (step 2b) and question 1
**Build order:** none (step 2b of change 020)

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Rejected (owner, date): reason | Superseded by change NNN.
     Why and for whom. No solution design, no file names. -->

## Problem

DESIGN.md v1.1 says how ZapFast is coloured, and the app does not do it yet:

- **The colours are the phone's, not ours.** ZapFast shows the scheme Android hands to every app. How strong it is
  depends on the style chosen in the phone's theme settings. The owner's OnePlus is set to a violet accent in a style
  that keeps every surface plain grey, so ZapFast is mostly grey there with violet accents. §3.2 asks for a vibrant
  scheme that ZapFast builds itself from the phone's accent colour.
- **Without phone colours, a different path.** When a phone has no dynamic colour, ZapFast falls back to two fixed,
  quieter schemes. §3.2 asks for the same vibrant style from its own green.
- **High contrast stops at the text.** Android 14 and later let the owner raise the contrast. Android then changes the
  colours it hands out, but floating surfaces (nav bar, message box, cards, bubbles, sheets) still differ from what is
  behind them only by a slight shade. §3.5 asks for a thin outline around them at medium and high contrast.

## Proposed outcome

- ZapFast's colours are clearly more vivid, in light and dark, and still follow the accent colour chosen on the phone.
  Surfaces carry a hint of it instead of plain grey.
- They change by themselves when the wallpaper colours or the contrast setting change, also while the app is open.
- A phone without dynamic colour gets the same style from ZapFast's green.
- At medium or high contrast, every floating surface has a thin outline. At the standard setting there is none, and the
  layout never moves.
- AMOLED black stays black: only the accents get more vivid.
- Text stays readable on every colour it sits on (WCAG AA), at every contrast setting.

The owner would notice the new colours on every screen at once, the first time ZapFast opens.

## Affected users and systems

- **Users:** the owner, on every screen; more so with the contrast setting raised.
- **Modules:** [10 Platform](../../system-review/10-platform.md) (the theme); through it every built screen: [01
  Onboarding](../../system-review/01-onboarding-and-linking.md), [02 Chat
  list](../../system-review/02-chat-list-and-organization.md), [03
  Conversation](../../system-review/03-conversation-and-messaging.md), [04
  Media](../../system-review/04-media-voice-and-expressions.md).
- **Outside systems:** none. Probably one new library that works out the colours on the phone; the spec names it and
  checks its licence and size.

## Constraints

- No colour per chat (PRD D-16), and no colour written into a screen: screens keep asking the theme.
- The media viewer, player and QR code keep their fixed black and white (DESIGN §3.4).
- The screenshot tests keep DESIGN's fixed sample colours, so they cannot show the new scheme. The owner judges it on
  the phone (DESIGN §13).
- Android 12 and 13 have no contrast setting: the outline never shows there.
- No setting is added: the choice of theme and AMOLED comes with Settings › Appearance (build-order item 28).
- material3 stays at 1.5.0 (owner, 2026-12-22).
- Real chats never go into comparison pictures; those come from the sample host (change 023).

## Open questions

1. **Seeing the colours before they ship.** Should the spec come with before-and-after pictures in the phone's own
   accent colour, light and dark, on the sample chats? Recommendation: yes, so the style is judged before anything is
   built.
   **Answer (owner, 2026-12-22):** Yes.
2. **If vibrant looks too strong.** The owner chose vibrant over the phone's own scheme (change 020, question 1) before
   seeing it on this phone. If the pictures disappoint, is a calmer style of the same accent an option, or is it
   vibrant or nothing? Recommendation: keep a calmer one open, and choose from the pictures.
   **Answer (owner, 2026-12-22):** Yes: a calmer version is shown too, and the owner chooses from the pictures.
3. **The contrast setting during checks.** May the phone's contrast be raised to medium and high for the checks, and
   put back afterwards? Recommendation: yes; the outline cannot be seen otherwise.
   **Answer (owner, 2026-12-22):** Yes.

## Revisions

None.

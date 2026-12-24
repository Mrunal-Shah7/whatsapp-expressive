# Intent: empty, loading, error and offline states; accessibility; motion polish

**Status:** Accepted (owner, 2026-12-24)
**Triage:** [TR-073](../../triage.md) · **Raised by:** Owner · **Written:** 2026-12-24 by Claude, with the owner
**From:** [PRD §10.5](../../../PRD.md#105-motion-and-haptics), [§10.8](../../../PRD.md#108-accessibility),
[§10.9](../../../PRD.md#109-empty-loading-error-and-offline-states), F-CHL-9 (the offline banner), NFR-10, §14 item 4;
[TRD §8.7](../../../TRD.md#87-motion-and-haptics-implementation), [§8.8](../../../TRD.md#88-screenshot-baselines),
[§14](../../../TRD.md#14-logging-diagnostics-and-error-handling) (the error taxonomy, the crash-loop counter and the
fatal screen); DESIGN §3 (`tertiaryContainer` banner), §6 and §7 (motion, haptics, reduced motion), §8 (Banner,
Empty state), §11 "ChatsEmpty", §13 (2.0× font and AMOLED renders), `screens/ChatsEmpty-*.png`
**Build order:** 29

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Rejected (owner, date): reason | Superseded by change NNN.
     Why and for whom. No solution design, no file names. -->

## Problem

Items 6 to 28 each build their own screens, and each decides its own empty, loading and failure looks as it goes.
What is built today shows the gaps the PRD's design chapter asks to close at the end:

- **Offline is easy to miss.** The chat list's subtitle says "Waiting for network…", but the offline banner of the
  ChatsEmpty mock ("You're offline. Messages you send will go out when you reconnect.") was left to this item by
  change 015, and no other screen says it is offline. The conversation, Updates and Calls give no sign that a send
  will wait.
- **Loading is a spinner, not a skeleton.** The chat list shows a centred loading indicator until the first rows
  arrive; PRD §10.9 asks for a skeleton that keeps the screen's shape. Other lists do the same or show nothing.
- **Errors have no common shape.** TRD §14 sorts failures into four kinds (a passing network or timeout failure, a
  failure the owner can fix such as a refused permission, a core that will not start, a logged-out account), but
  only send failures (item 10) and the connection service's notifications (change 006) handle theirs today. Change
  006 left the crash-loop guard and the full-screen "the core will not start" page to this item: a core that
  crashes at start is restarted by Android again and again, with nothing on screen.
- **Accessibility is checked screen by screen, not as a whole.** Bubbles announce themselves and have Reply in
  TalkBack's actions menu, and the top-level screens and the conversation are rendered at 2.0× font and in AMOLED.
  Nobody has walked the P0 journeys with TalkBack, checked every screen at 200 % font, measured every touch target
  or checked that every swipe has a menu way to do the same (PRD §10.8, NFR-10, §14 item 4).
- **Motion was set up once, then copied.** The overhaul (change 020, steps 2 and 3a to 3c) gave the built screens
  the expressive motion scheme, shape morphs, haptics and the reduced-motion fallbacks. Items 11 to 28 add many
  more screens and moments. Nothing yet checks that every one uses the scheme's springs, honours "Remove animations",
  or that the moments PRD §10.5 lists all exist once everything is built.

The PRD's words:

> **§10.9** Each list screen has designed states: an empty-state illustration (a MaterialShape composition and one
> line of text), a loading skeleton shimmer (respecting reduced motion), inline error with retry, and an offline
> banner that slides in under the top app bar.
>
> **§10.8** TalkBack: every bubble announces sender, content summary, time and status. Custom actions (Reply, React,
> Forward, Delete) are available in the TalkBack actions menu. Contrast: WCAG AA for text; the doodle never reduces
> bubble-text contrast. Touch targets ≥ 48 dp; no gesture-only actions (every swipe action has a menu
> alternative). Font scaling up to 200%; reduced motion is honored.
>
> **NFR-10** TalkBack full coverage of P0 flows; 200% font scale with no clipping. Measured by a manual audit and
> screenshot tests at 2× font.

## Proposed outcome

- **One set of states, everywhere.** Every list screen has the same four states, built once in the design system
  and used by every screen: an empty state (the shape cluster, an icon, a title, a line and, where there is
  something to do, one button), a loading skeleton in the screen's own shape, an inline error with a Retry button,
  and the offline banner under the top app bar.
- **Offline is plain.** When the phone has no network, the banner slides in on the screens where it matters and says
  what happens to what the owner sends; it slides out when the connection is back.
- **A core that will not start says so.** After two crashes in a minute, ZapFast shows a full-screen page with what
  happened, "Restart" and "Export logs", in place of a blank screen or a crash loop. Crashes leave a redacted crash
  file for the diagnostics export.
- **Accessibility, audited.** Every P0 journey is walked with TalkBack and works; every screen renders at 200 % font
  without clipping; every touch target is at least 48 dp; every swipe has a menu or TalkBack action; text meets WCAG
  AA. Automatic checks in the screen tests keep it that way, and what the walk found and fixed is written down.
- **Motion, checked as a whole.** Every moment PRD §10.5 and DESIGN §6 list exists and uses the expressive scheme;
  every screen honours "Remove animations"; the owner watches phone recordings of the main journeys and names what
  still feels off, and those are fixed.

The owner would notice it the first time the phone loses signal and ZapFast says so on every screen, and when the
app feels finished rather than built in pieces.

## Affected users and systems

- **Users:** the owner, on the OnePlus Nord CE 4 and the Moto, including with TalkBack, a large font and "Remove
  animations" on.
- **Modules:** all ten, as the build order says. Most of the work is in [10 Platform](../../system-review/10-platform.md)
  (the design system's state components, the crash handler and loop guard, the fatal page, the test checks) and
  then a pass over every screen in [01](../../system-review/01-onboarding-and-linking.md) to
  [09](../../system-review/09-settings-privacy-and-security.md).
- **Outside systems:** none new. The core's connection state (already carried for the chat list's subtitle) decides
  the banner. Android's accessibility services and animation setting.

## Constraints

- **Documents now, build later** (owner, 2026-12-22): only the intent, spec and plan are written now. Building waits
  until the UI overhaul (steps 3a, 3b and 3c, changes 025 to 027) is done, and happens in the owner's own Claude Code
  session. This item also needs items 17 to 28 built (build order "Needs 17–28"), because it audits their screens.
- **Plan in two parts** (question 1): part 1 is what does not depend on the screens of items 11 to 28 (the shared
  state components, the crash handler, loop guard and fatal page, the automatic accessibility checks, the rule
  against stray animation timings); part 2, the pass over every screen, the TalkBack walk and the motion review,
  after those items are built.
- **No new product behaviour.** This item adds states, checks and fixes to screens other items build; it does not
  add features. A gap it finds that needs a new feature goes to the triage log, not into this change.
- **Work it meets** (checked 2026-12-24 on `main` and the open pull requests):
  - **Change 015** (item 7, merged) left the chat list's offline banner to this item; **change 006** (item 5,
    merged) left the crash-loop guard and the fatal page.
  - **Change 005** (item 4) built `EmptyState` and `ConnectionBanner` in the design system; the chat list already
    uses `EmptyState` for "No chats yet". This item builds on them rather than replacing them.
  - **The overhaul** (change 020; steps 3a and 3b merged or building, step 3c's plan next, change 027): sets the
    motion scheme, haptics, reduced motion and the screenshot variants (Dark, Light, AMOLED, Dark at 2.0× font) that
    this item extends to every screen.
  - **Item 17** (change 032) owns the chat list's filter empty states ("All caught up" with "Show all chats");
    **item 24** (change 039) the Updates empty state (F-UPD-4); **item 21** (change 036) and **item 25** (change 040)
    name their own empty lists. This item keeps their words and checks them against the one rule.
  - **Item 11** (change 022, intent and spec open) adds React, Forward and Delete to the bubble's TalkBack actions;
    **item 17** the chat row's swipe actions and their selection toolbar. This item checks each swipe has its menu
    or TalkBack action, and adds the ones still missing.
  - **Item 28** (written in parallel) owns Settings › Diagnostics and its log export (F-SET-10), which the fatal
    page's "Export logs" reuses, and the relink flow for a logged-out account (F-ONB-8, TRD §14's fourth kind).
  - **Item 30** (written in parallel) owns speed: frame timing (NFR-2), the Baseline Profile and the soak. Motion
    that stutters because the app is slow, or not yet compiled (TR-064), is item 30's; this item fixes motion that
    is wrong, missing or ignores reduced motion.
  - **Items 26 and 27** (written in parallel): their screens get the same pass in part 2.
- **No fork change** is expected: the core already reports connection and offline state. The spec confirms it.
- **Hands-on checks** use the debug app's sample host with made-up chats where possible (TalkBack walk, motion
  recordings), and the real account only to read; the offline checks use `scripts/phone-tests.ps1`'s airplane-mode
  switch. Nothing is sent to anyone (CLAUDE.md "Safety").
- Crash files and logs stay redacted: no message text, numbers, JIDs, keys or pairing payloads (PRD F-SEC-8).
- **What must not change:** what each screen does; each item's own state words where it set them; the connection
  service's notifications (change 006); the layering rules (TRD §6.2).

## Open questions

For the owner, in one message. Each has a recommendation.

1. **One change, plan in two parts.** Write item 29 as one change (045) with one intent and one spec, and a plan
   in two parts: part 1 (shared state components, crash handling and the fatal page, automatic accessibility checks,
   the animation-timing rule) can be built right after the overhaul; part 2 (the pass over every screen, the
   TalkBack walk, the motion review) after items 17 to 28. Recommendation: yes, as items 13 to 25 did.
   **Answer (owner, 2026-12-24):** yes.

2. **Which screens get the four states.** Every screen whose main content is a list: the chat list, Archived, the
   Updates tab and a channel's feed, the Calls tab, Starred, search results, New chat and its contact list, group
   members, Blocked contacts, a chat's Media, links and docs, and the sticker and GIF panels. Screens that are not
   lists (the conversation, settings pages, onboarding) get only the states that fit them (the conversation gets the
   offline banner and a loading skeleton). Recommendation: yes; the spec lists every screen and which states it has.
   **Answer (owner, 2026-12-24):** yes.

3. **Where the offline banner shows.** On the four top-level tabs and in the conversation, under the top app bar, in
   the mock's words ("You're offline. Messages you send will go out when you reconnect."; on Updates and Calls a
   shorter line without the sending part). It appears only after the phone has been offline for 2 seconds, so a
   quick network switch does not flash it, and the chat list's "Waiting for network…" subtitle stays alongside it,
   as the mock shows. Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.

4. **"Connecting" is not "offline".** When the phone has network but WhatsApp is not reachable yet (connecting,
   reconnecting, syncing), show no banner, only the existing subtitle ("Connecting…", "Waiting for network…"), so
   the banner always means "your phone has no network". Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.

5. **Loading skeleton.** Placeholder rows in the list's own shape (avatar circle, two text bars) in a tonal surface
   colour, with a slow shimmer; shown only if loading takes longer than about 300 ms, so a fast load never flashes
   them; with "Remove animations" on, the same placeholders without the shimmer. The pull-to-refresh loading
   indicator for syncing stays as it is. Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.

6. **Which failures get an inline error with Retry.** Lists that load from the network (GIF search, sticker packs,
   a channel's older posts, a contact's About, link previews and media downloads already have their own retry) show
   "Couldn't load. Try again." with a Retry button in place of the list or at its end. Lists read from the phone's
   own archive have no error state: if the archive cannot be read, the core has failed and the fatal page shows.
   Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.

7. **Crash handling and the fatal page (TRD §14).** A crash writes a redacted crash file; two crashes within 60
   seconds stop the automatic restarts and show a full-screen page: "ZapFast stopped working", a short line, and
   "Restart" and "Export logs" (item 28's export, or a plain share of the redacted logs if item 28 is not built
   yet). The connection notification says "ZapFast stopped. Open to restart." meanwhile. Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.

8. **Empty-state pictures.** One shape cluster, as in the ChatsEmpty mock, with a different icon and words per
   screen, and no new mocks; the ChatsEmpty PNGs are the reference for all of them. Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.

9. **How the accessibility audit is done.** Two parts: automatic checks in every screen's tests (Android's
   accessibility test framework: touch target size, contrast, missing labels), so a later change cannot break them;
   and a manual TalkBack walk on the OnePlus of the P0 journeys (link, read and send, reply, react, media, voice
   note, notifications, calls, settings), on the sample host, recorded in `build.md` with each problem and its fix.
   Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.

10. **200 % font and AMOLED renders on every screen.** TRD §8.8 asks for every screen in light, dark and AMOLED at
    1.0× and 2.0×; the PRD's release check asks only for the top-level screens and the conversation. Render every
    screen, sheet and dialog in Dark at 2.0×, and AMOLED only for the top-level screens and the conversation, to
    keep the image count down (about 150 more images). Recommendation: yes.
    **Answer (owner, 2026-12-24):** yes.

11. **Swipes need a menu or TalkBack action.** Every swipe (swipe to reply, the chat list's swipe actions, swipe to
    dismiss the mini player and the viewer) also works from a long-press menu or button, and appears in TalkBack's
    actions menu. Chat rows get TalkBack actions for their swipe actions (Archive, Mark read, Pin, Mute).
    Recommendation: yes.
    **Answer (owner, 2026-12-24):** yes.

12. **Motion review.** A check (a lint rule) that no screen uses its own animation timing outside the design
    system's reduced-motion and decorative helpers; a list of every motion moment in PRD §10.5 and DESIGN §6,
    each checked on the phone; and phone recordings of the main journeys (`scripts/motion-phone.ps1`) for the owner
    to watch, with "Remove animations" on and off. The owner names what feels off, and only that is changed. No new
    motion moments beyond the PRD and DESIGN. Recommendation: yes.
    **Answer (owner, 2026-12-24):** yes.

## Revisions

- 2026-12-24 (spec PR): DESIGN §6 above means DESIGN §7 (motion and haptics); §6 is layout. No decision changes.

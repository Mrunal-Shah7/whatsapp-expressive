# Spec: the Material 3 Expressive foundation (overhaul step 2a)

**Status:** Draft
**Triage:** [TR-050](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-22
**From:** [DESIGN.md](../../design/DESIGN.md) v1.1 §4 (collapsing titles), §6 (button sizes), §7 (motion and haptics),
§8, §13 step 6, §14 (library), §15; [spec 020](../020-expressive-overhaul/spec.md), "The later changes" and "Motion
recordings"
**Modules:** [10 Platform](../../system-review/10-platform.md); through shared components
[01 Onboarding](../../system-review/01-onboarding-and-linking.md),
[02 Chat list](../../system-review/02-chat-list-and-organization.md),
[03 Conversation](../../system-review/03-conversation-and-messaging.md) and
[04 Media](../../system-review/04-media-voice-and-expressions.md)
**EGM review:** not run

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

The design system gains what DESIGN.md v1.1 asks for: three motion speeds, haptics played by the components, buttons
that change shape when pressed, a button group whose neighbours make room, a title that changes smoothly as it
collapses, and the screen transitions. Built screens change where they already use a shared component; the media
viewer from item 12 is brought up fully. A debug-only screen shows it all on sample data, so the owner can watch
recordings of each motion.

## Words used here

- **Step 2b, 3a, 3b, 3c:** the later overhaul changes (colour; conversation; chat list and shell; onboarding), named
  in spec 020, "The later changes".
- **Shared component:** one that lives in the design system and is used by screens, such as the nav bar.
- **Press shape:** the shape a button springs to while a finger is on it (round at rest, squarer when pressed).
- **State change / outcome:** DESIGN §7's two kinds of haptic. A component plays its own state change; a screen plays
  an outcome (linked, copied, sent, failed) once.
- **Reduced motion:** the phone's "Remove animations" is on.
- **The sample host:** the debug-only screen that shows real screens on sample data.

## What will change

### Two pull requests (owner, 2026-12-22)

1. **The library alone.** material3 moves from 1.5.0 to **1.6.0-alpha03** (16 December 2026, the newest alpha),
   pinned, on the stable Compose BOM. Nothing else changes. Images that move are re-recorded and shown before and
   after. The pull request lists the resolved versions, since the alpha also pulls in an alpha of Compose
   `foundation`.
2. **The foundation.** Everything below.

### Motion speeds

Every animation in the app uses fast, default or slow (DESIGN §7). What the owner may notice:

| Animation | Today | Now |
|---|---|---|
| Button and icon-button press shapes | none | fast |
| Nav bar indicator widening; mic ↔ send icon crossfade | default | fast |
| Nav bar hiding, banner, swipe-to-reply return, mic ↔ send shape, play ↔ pause shape, list items | default | default |
| Hero shape on press, the Syncing status morph | default | slow |

Reduced motion keeps today's rule: changes are instant or a fade. The endless decorative loops keep their own timing.

### Haptics

- **Seven kinds** instead of five: toggle on and toggle off join confirm, long press, threshold, segment tick and
  reject. No built screen has a standalone toggle yet, so those two are not felt until one does.
- **Played by the component,** as its motion starts, new in this change:

  | Component | When | Haptic |
  |---|---|---|
  | Nav bar | the selected tab changes | segment tick |
  | Button group (the Link tabs) | the selected option changes | segment tick |
  | Pull to refresh | the pull crosses the point where letting go refreshes | threshold |
  | Video seek bar | dragging passes each twentieth of the video | segment tick |

  Tapping the tab already selected plays nothing. Swipe to reply, long press and the waveform keep theirs.
- **Played once by the screen:** linking succeeded and pairing code copied. Today, turning the phone while Link shows
  "linked" plays it again; now an outcome plays once, never again on rotation or when the app is restored.
- **One gesture, one haptic.** Tapping send today plays confirm, then a tick as the button turns back into the mic. Now
  it plays only confirm. Typing the first letter, or deleting the last, still ticks.
- Play and pause, and every press that only changes a button's shape, play nothing.

### Buttons, icon buttons and the button group

- The design system offers buttons (40, 56 and the 64 dp primary), icon buttons (48 dp in bars, 56 dp tonal) with
  DESIGN §6's rest and pressed corners. Call buttons (72, 88) come with calls (item 25).
- **Used now by** the shared components (composer, connection banner, empty state, system chips) and by the media
  viewer and player (back, picture-in-picture, sound, speed, "Open with").
- **Left for later:** buttons that belong to a screen. Onboarding's go to 3c; the conversation's back arrow and jump
  button to 3a.
- **The Link tabs become a button group.** Pressing one widens it a little and its neighbour gives way; the labels,
  order and selected look stay. All options always show; none moves into an overflow menu.
- **Play and pause** (88 dp) and mic ↔ send keep their own morph and get no second press shape.

### Collapsing title

As Chats scrolls, the title's width, weight and optical size change together with its size, with no jump halfway. It
follows the finger both ways. With reduced motion it switches at the end of the collapse.

It is measured on the OnePlus before it ships (see "Measuring the title"). If it fails, the switch at the end ships
for everyone, and the build note says so.

### Item 12's media parts (owner, 2026-12-22)

The player controls, seek bar, round progress, media badge, document row and the viewer's bars use the speeds,
haptics and buttons above. Their layout, words, colours and what a tap does stay.

### Screen transitions

The design system offers fade-through (tabs) and the shared X axis (sub-screens), with predictive back following the
gesture and a plain fade under reduced motion. **No screen uses them yet:** tabs change in 3b, the conversation in 3a,
onboarding in 3c. The sample host shows both.

### The sample host

- A screen in the debug build only, opened from the computer over USB. It has no icon in the app drawer and other apps
  cannot open it. (Assumption: the owner's fourth answer allows using the phone but does not choose the entry; this is
  the recommendation put to them.)
- It shows Chats, a conversation with its composer, the Link tabs, the media viewer and the player, the nav bar and
  both transitions, on the sample names and texts the screenshot tests use.
- It never starts the connection, opens the archive or reads the owner's chats. Typing, sending and tapping change
  only what is on screen, and are forgotten when it closes.
- It can be opened with reduced motion on, without changing the phone's settings.
- It hides the status bar, so the owner's real notifications are not in view.

### Recordings for the owner

Made on the OnePlus from the sample host, at normal speed and with reduced motion: button and icon-button press, the
Link tabs, nav bar selection, title collapse, play ↔ pause and the seek bar, hero press, the status morph, fade
through, shared axis, and a predictive back that is let go and one that is completed.

Claude watches each recording in full before sending it. One that shows a real notification, name or number is
deleted, not sent, and made again.

### Measuring the title

On the OnePlus at 120 Hz, in the sample host, the same scripted scroll collapses and expands the title 20 times with
the switch and 20 times with the smooth title, in the same build. The smooth title passes if its share of janky frames
is at most 1 percentage point above the switch's. A debug build janks more than a release, so the comparison counts,
not PRD NFR-2's absolute 1 %, which item 30 measures.

The owner is told before the phone is used.

## What will not change

- **What any screen does,** its text, data and navigation; TalkBack labels, roles and states; 48 dp targets.
- **Colour, contrast and AMOLED:** step 2b.
- **Screens' own buttons, type and transitions:** steps 3a to 3c, including emphasized type on unread rows and the
  primary buttons.
- **`ZapNavBar`** stays ZapFast's own bar (DESIGN §8).
- **The core, the bridge, the service and permissions.** No Rust change, so CI does not rebuild the core.
- **The release build's contents:** the sample host and sample data are not in it.

## Rules and edge cases

- **Reduced motion:** no press shapes, neighbours stay put, the title switches, transitions fade. Haptics still play.
  Turning the setting on or off while the app runs takes effect at once.
- **Touch feedback off** on the phone: no haptics.
- **Android 12 and 13:** kinds Android 14 added fall back as today.
- **200 % font:** the title stays on one line, shortened with "…" if it must be, and never clips. A pressed Link tab
  never cuts its neighbour's label.
- **Disabled buttons** keep the rest shape and play nothing.
- **A finger that slides off a button** returns it to the rest shape, and nothing happens.
- **Fast taps** across the nav bar or Link tabs: one tick per change of selection.
- **Pulling past the refresh point, back and past again** in one gesture: one threshold haptic.
- **A selection changed by the app,** not by a tap (Back returning to Chats): no haptic.
- **Right-to-left:** group corners and the shared axis mirror.
- **Existing data:** none is touched.

## Alternatives considered

- **Stay on material3 1.5.0** and write the two transitions by hand. Everything else here exists in 1.5.0; per its
  release notes the alpha adds ready-made transitions with predictive back, and fixes. The owner chose the alpha
  (change 020, question 4), and it stays the plan. This is the way back if pull request 1 shows a problem.
- **Change every screen's buttons now:** the screens would be re-recorded here and again in 3a to 3c.
- **A haptic on every button press:** ruled out in DESIGN §7.
- **A separate demo app:** a second app ID, against PRD D-02.
- **An icon for the sample host:** an extra icon in the owner's app drawer.
- **Recording the real app with names blurred:** one missed frame would show a real chat.
- **Ship the smooth title unmeasured:** a new font shape every frame is the likeliest cause of dropped frames here.

## Risks and limits

- **The alpha may crash or change.** The app is the owner's daily client. One pinned version; the full screenshot suite
  and a walk of the built screens on the phone before pull request 1 merges; the way back is above.
- **A real chat in a recording.** The host has no path to one; a notification could still pop up over it. The hidden
  status bar and watching each recording first limit that.
- **Many images change.** Pull request 1 is separate so each change has one cause; every changed image is shown to the
  owner before and after.
- **More haptics may feel busy.** The owner feels each on the phone and can drop any of them before merge.
- **Screenshots cannot show motion or haptics.** Tests check shapes at rest and pressed and which haptic plays; feel is
  the owner's check.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | Pull request 1 is built | material3 resolves to 1.6.0-alpha03; the resolved Compose versions are listed; all checks pass; only the version, its records and re-recorded images differ | Dependency report; CI; the diff |
| AC-2 | The code is searched | No animation outside the design system's speeds, except the decorative loops, the typing dots and reduced motion | Search in the build note |
| AC-3 | Each animation in the speeds table runs | It uses the speed named; under reduced motion it is instant or a fade | Unit tests |
| AC-4 | A nav tab or Link tab is tapped; tapped again; changed by Back | One segment tick; nothing; nothing | `NavBarTest`, button group test |
| AC-5 | The first screen shows, the phone is turned, or the app is restored | No haptic plays | Haptics tests with state restoration |
| AC-6 | Linking succeeds and the phone is then turned | Confirm plays once | Onboarding route test |
| AC-7 | Send is tapped | Only confirm plays | `ComposerTest` |
| AC-8 | A pull crosses the refresh point twice in one gesture; a seek drag crosses three twentieths | One threshold haptic; three segment ticks | `ZapPullToRefreshTest`, seek bar test |
| AC-9 | Each button and icon button is pressed, at rest and disabled | Its corners are DESIGN §6's; disabled keeps the rest shape | Screenshot tests, dark and light |
| AC-10 | A Link tab is pressed, at 100 % and 200 % font and right to left | It widens, its neighbour narrows, no label is cut | Screenshot tests |
| AC-11 | The title is at 0, 25, 50, 75 and 100 % of its collapse | Width, weight and size lie between the two ends in step, with no jump; with reduced motion it switches at 100 % | Unit test on the values; screenshot tests |
| AC-12 | The title is measured on the OnePlus | The numbers are in the build note, and the smooth title or the switch ships by the rule above | Run record |
| AC-13 | The viewer and player are used | Every action works as before, with press shapes and the seek ticks | Existing viewer tests; phone run |
| AC-14 | The sample host is open and used | No connection starts, and the account's files are unchanged | Test; log and file times on the phone |
| AC-15 | The release build is inspected | It holds no sample host or sample data | Manifest and class check on the release APK |
| AC-16 | The recordings are ready | The owner has seen each listed motion, both ways, and accepted them and the changed images | The owner's word, in the build note |
| AC-17 | The owner uses the build on the phone | The owner has felt each new haptic and accepted or dropped it | Run record |

## Concerns

- **Platform's haptics rule** ("one haptic per gesture, from the five of PRD §10.5") and `HapticsTest` describe the old
  model. PRD §10.5 already points at DESIGN §7. This change rewrites both, as spec 020 says.
- **Spec 020 lists the nav haptic (CL3) and the title (CL2) under step 3b,** and the Link tabs (O2) and linking haptic
  (O3) under 3c. They live in shared components, or are the first use of the outcome haptic, so they arrive here;
  3b and 3c check them on their screens.
- **The media viewer belongs to no step 3 change,** so its own buttons are done here too, by the owner's first answer.
- **The intent says the transitions exist only in the alpha.** The ready-made ones do; Navigation 3 also accepts
  hand-written ones, which is the way back above.
- **TRD §8 still says Material 3 1.5.0** and "the constants in PRD §10.5" (question 1).

## Questions for the owner

1. **The TRD.** May pull request 1 change the TRD's version row to "Material 3 1.6.0-alpha03" (and the heading "Status in
   1.5.0" of its component table with it), and pull request 2 point its haptics line at DESIGN §7? Recommendation: yes;
   otherwise the TRD contradicts the build.
   **Answer (owner, 2026-12-22):** Yes.
2. **Ticks while scrubbing a video.** DESIGN §7 gives scrubbing a tick but no spacing. Is one tick per twentieth of the
   video right to try first? Recommendation: yes; you can change it once you feel it.
   **Answer (owner, 2026-12-22):** Yes, one per twentieth.

## Revisions

None.

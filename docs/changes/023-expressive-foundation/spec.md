# Spec: the Material 3 Expressive foundation (overhaul step 2a)

**Status:** Accepted (owner, 2026-12-22)
**Triage:** [TR-050](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-22
**From:** [DESIGN.md](../../design/DESIGN.md) v1.1 §4 (collapsing titles), §6 (button sizes), §7 (motion and haptics),
§8, §13 step 6, §14 (library), §15; [spec 020](../020-expressive-overhaul/spec.md), "The later changes" and "Motion
recordings"
**Modules:** [10 Platform](../../system-review/10-platform.md); through shared components
[01 Onboarding](../../system-review/01-onboarding-and-linking.md),
[02 Chat list](../../system-review/02-chat-list-and-organization.md),
[03 Conversation](../../system-review/03-conversation-and-messaging.md) and
[04 Media](../../system-review/04-media-voice-and-expressions.md)
**EGM review:** spec 2026-12-22: 0 blocker, 8 major, 4 nit (12 consolidated from 94 raw); 12 fixed, 0 contested, 2
escalated and answered by the owner (their fixes counted), 0 declined (the raw suggestions the last stage rejected are
in its report)

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

ZapFast is the owner's own WhatsApp client. Its design system cannot yet do what DESIGN.md v1.1 asks, so no screen can
follow it. This change adds the missing parts: three motion speeds, haptics played by the components, buttons that
change shape when pressed, a button group whose neighbours make room, a title that changes smoothly as it collapses,
and the screen transitions. Built screens change where they already use a shared component; the media viewer and player
get all of it. A debug-only screen shows it all on sample data, so the owner can watch recordings of each motion.

## Words used here

- **Step 2b, 3a, 3b, 3c:** the later overhaul changes (colour; conversation; chat list and shell; onboarding), named
  in spec 020, "The later changes".
- **Item n:** entry n of the build order in [docs/README.md](../../README.md#build-order). Item 12 is media receive and
  the viewer, 25 is calls, 30 is performance measurement.
- **Link:** the onboarding screen that links the phone to WhatsApp by pairing code or QR code. **The Link tabs** choose
  which.
- **Status morph:** the shape on Link's status card that turns into a check. The Permissions screen's badge shares it.
- **Hero shape:** the large decorative shape around a big avatar, which turns into a circle when pressed.
- **Shared component:** one that lives in the design system and is used by screens, such as the nav bar.
- **Press shape:** the shape a button springs to while a finger is on it (round at rest, squarer when pressed).
- **State change / outcome:** DESIGN §7's two kinds of haptic. A component plays its own state change; a screen plays
  an outcome (linked, copied, sent, failed) once.
- **Reduced motion:** the phone's "Remove animations" is on.
- **Fade-through:** one screen fades out as the next fades in. **Shared X axis:** a sub-screen slides in sideways as the
  old one slides out. **Predictive back:** the screen follows the finger during the back gesture, before it is let go.
- **The switch:** the simpler title. Its size follows the finger, but its letter shape changes in one step at the end of
  the collapse, and back as soon as it starts to expand.
- **The sample host:** the debug-only screen that shows real screens on sample data.

## What will change

### One pull request, on material3 1.5.0

The library stays at material3 **1.5.0** with the stable Compose BOM (owner, 2026-12-22, question 6). The owner had
chosen two pull requests, the library alone first (intent, question 2); with no library change, one is left. It also
points the TRD's haptics line in §8.7 at DESIGN §7. The TRD's mentions of 1.5.0 stay.

### Motion speeds

Every animation in a shared component, the media viewer and the player uses fast, default or slow (DESIGN §7). What
changes:

| Animation | Today | Now |
|---|---|---|
| Button and icon-button press shapes; a pressed Link tab's neighbour making room | none | fast |
| Nav bar indicator widening; mic ↔ send icon crossfade | default | fast |
| Hero shape on press; the status morph | default | slow |

Everything else stays at default. The endless decorative loops, typing dots included, keep their own timing. The title
follows the finger, so it has no speed. "Rules and edge cases" says what reduced motion does.

### Haptics

- **Seven kinds** instead of five: toggle on and toggle off join confirm, long press, threshold, segment tick and
  reject.
- **Played by the component,** as its motion starts, new in this change:

  | Component | When | Haptic |
  |---|---|---|
  | Nav bar | a tap on it changes the tab | segment tick |
  | Button group (the Link tabs) | a tap on it changes the option | segment tick |
  | Pull to refresh | the pull crosses the point where letting go refreshes | threshold |
  | Video seek bar | dragging passes each twentieth of the video | segment tick |
  | The player's sound button | sound turned on / off | toggle on / toggle off |

  Tapping the tab already selected plays nothing, and so does "Use a pairing code instead", which
  changes the Link tab from elsewhere. Swipe to reply, long press and the waveform keep theirs.
- **Played once by the screen:** linking succeeded and pairing code copied. Today, turning the phone while Link shows
  "linked" plays it again; now an outcome plays once, never again on rotation or when the app is restored. Sync
  completed comes in 3c, send failed in 3a.
- **One gesture, one haptic.** Tapping send today plays confirm, then a tick as the button turns back into the mic. Now
  it plays only confirm. The button ticks only when the owner's own typing or deleting turns it; saving or cancelling an
  edit, a refused message coming back and a restored draft do not tick.
- Play and pause, and every press that only changes a button's shape, play nothing.

### Buttons, icon buttons and the button group

- The design system offers buttons (40, 56 and the 64 dp primary), icon buttons (48 dp in bars, 56 dp tonal) with
  DESIGN §6's rest and pressed corners. Call buttons (72, 88) come with calls (item 25).
- **Used now by** the composer, the empty state, system chips, every button in the media viewer and player, and the
  full-screen button on a video playing in a chat.
- **Left for later:** buttons that belong to a screen. Onboarding's go to 3c; the conversation's back arrow and jump
  button to 3a.
- **The Link tabs become a button group.** Pressing one widens it a little and its neighbour gives way; the labels,
  order and selected look stay. All options always show; none moves into an overflow menu.
- **Play and pause** (88 dp) and mic ↔ send keep their own morph and get no second press shape.

### Collapsing title

Today the Chats title changes size smoothly as the list scrolls, but its letter shape jumps halfway. Now its width,
weight and optical size (small changes to the letters that suit the text size) change together with its size, with no
jump. It follows the finger both ways. With reduced motion it uses the switch.

It is measured on the OnePlus, the owner's phone, before it ships (see "Measuring the title"). If it fails, the switch
ships for everyone, and the build note says so.

### Item 12's media parts

The owner put them in this change (intent, question 1). The player controls, seek bar, round progress, media badge,
document row and the viewer's bars use the speeds, haptics and buttons above. Their layout, words, colours and what a
tap does stay.

### Screen transitions

The design system offers fade-through (tabs) and the shared X axis (sub-screens), with predictive back following the
gesture. Both run at the slow speed. Under reduced motion nothing slides. **No screen uses them yet:** tabs change in
3b, the conversation in 3a, onboarding in 3c. The sample host shows both.

### The sample host

- A screen in the debug build only, opened from the computer over USB. It has no icon in the app drawer and other apps
  cannot open it (question 3).
- It shows Chats with the nav bar, a conversation with its composer, Link, the media viewer, and the player with a short
  made-up clip, on DESIGN §12's sample names and texts. One more page holds what no built screen shows yet: a hero shape
  and both transitions.
- It never starts, stops or uses the connection, and never opens the archive or reads the owner's chats. The app's own
  connection may carry on in the background. Typing, sending and tapping change only what is on screen, and are
  forgotten when it closes.
- It hides the status bar, so notification icons are not in view.

### Recordings for the owner

Made on the OnePlus from the sample host, at normal speed and with reduced motion: button and icon-button press, the
Link tabs, nav bar selection, mic ↔ send, title collapse, play ↔ pause and the seek bar, hero press, the status morph,
fade through, shared axis, and a predictive back that is let go and one that is completed. Motions that belong to a
later step are recorded there.

**The phone during recordings and the title test** (question 5). It is in airplane mode with Wi-Fi off, so no message
can arrive and appear over the host. "Remove animations" is switched on for the reduced-motion recordings only. The
owner is told first, has no calls or data meanwhile, and both settings are put back afterwards, also when a run fails.

Claude still watches each recording in full before sending it. One that shows a real notification, name or number is
deleted from the phone and the computer, not sent, and made again.

### Measuring the title

On the OnePlus at 120 Hz, in the sample host, the same scripted scroll collapses and expands the title 20 times with
the switch and 20 times with the smooth title, taking turns, in the same build. What is compared is the share of janky
frames: those Android's own frame statistics report as drawn late, which the eye sees as stutter. The smooth title
passes if its share is at most 1 percentage point above the switch's. A debug build janks more than a release, so the
comparison counts, not PRD NFR-2's absolute 1 %, which item 30 measures.

## What will not change

- **What any screen does,** its text, data and navigation; TalkBack labels, roles and states; 48 dp targets.
- **Colour, contrast and AMOLED:** step 2b.
- **Screens' own buttons (except the media viewer's and player's), type and transitions:** steps 3a to 3c, including
  emphasized type on unread rows and the primary buttons.
- **`ZapNavBar`** stays ZapFast's own bar (DESIGN §8).
- **The core, the bridge, the service and permissions.** No Rust change, so CI does not rebuild the core.
- **The release build's contents:** the sample host and sample data are not in it.

## Rules and edge cases

- **Reduced motion:** buttons keep their rest shape, neighbours stay put, the title uses the switch, transitions do not
  slide, and every other change is instant or a fade. Haptics still play.
  Turning the setting on or off while the app runs takes effect at once.
- **Touch feedback off** on the phone: no haptics.
- **Android 12 and 13:** kinds Android 14 added fall back as today.
- **200 % font:** the title stays on one line, shortened with "…" if it must be, and never clips. A pressed Link tab
  widens only as far as its neighbour's label allows, possibly not at all, so no label is cut.
- **Disabled buttons** keep the rest shape and play nothing.
- **A finger that slides off a button** returns it to the rest shape, and nothing happens.
- **Fast taps** across the nav bar or Link tabs: one tick per change of selection.
- **Pulling past the refresh point, back and past again** in one gesture: one threshold haptic.
- **A selection changed by the app,** not by a tap (Back returning to Chats): no haptic.
- **Right-to-left:** group corners and the shared axis mirror.
- **Existing data:** none is touched.

## Alternatives considered

- **material3 1.6.0-alpha03,** the owner's first choice (change 020, question 4). Its published dependencies move
  nearly all of Compose (`ui`, `foundation`, `animation`, `runtime`) to 1.14.0-alpha03, in the app the owner uses every
  day. Its ready-made transitions take no speed, so they could not run at the slow speed. Everything here exists in
  1.5.0. To revisit when 1.6.0 is stable.
- **Change every screen's buttons now:** the screens would be re-recorded here and again in 3a to 3c.
- **A haptic on every button press:** ruled out in DESIGN §7.
- **A separate demo app:** a second app ID, against PRD D-02.
- **An icon for the sample host:** an extra icon in the owner's app drawer.
- **Recording the real app with names blurred:** one missed frame would show a real chat.
- **Ship the smooth title unmeasured:** it draws a new font shape every frame, which may drop frames.

## Risks and limits

- **A real chat in a recording.** The host has no path to one. A message already on the phone could still show;
  airplane mode, the hidden status bar and watching each recording first limit that.
- **Images change.** Every changed image is shown to the owner before and after.
- **More haptics may feel busy.** The owner feels each on the phone and can drop any of them before merge.
- **Screenshots cannot show motion or haptics.** Tests check shapes at rest and pressed and which haptic plays; feel is
  the owner's check.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | The change is built | material3 is still 1.5.0, no library version differs, and all checks pass | The diff; CI |
| AC-2 | The shared components, media viewer and player are searched | No animation outside the three speeds, except the endless loops | Search in the build note |
| AC-3 | Each animation in the speeds table runs | It uses the speed named; under reduced motion it follows "Rules and edge cases" | Unit tests |
| AC-4 | A nav tab or Link tab is tapped; tapped again; changed by Back | One segment tick; nothing; nothing | `NavBarTest`, button group test |
| AC-5 | The first screen shows, the phone is turned, or the app is restored | No haptic plays | Haptics tests with state restoration |
| AC-6 | Linking succeeds, or a code is copied, and the phone is then turned | Confirm plays once | Onboarding route test |
| AC-7 | Send is tapped; the first letter is typed or the last deleted; an edit is saved | Only confirm; one tick; only confirm | `ComposerTest` |
| AC-8 | A pull crosses the refresh point twice in one gesture; a seek drag crosses three twentieths | One threshold haptic; three segment ticks | `ZapPullToRefreshTest`, seek bar test |
| AC-9 | Each button and icon button is pressed, at rest and disabled | Its corners are DESIGN §6's; disabled keeps the rest shape | Screenshot tests, dark and light |
| AC-10 | A Link tab is pressed, at 100 % and 200 % font and right to left | At 100 % it widens and its neighbour narrows; at 200 % only as far as the neighbour's label allows; no label is ever cut | Screenshot tests |
| AC-11 | The title is at 0, 25, 50, 75 and 100 % of its collapse | If the smooth title ships, width, weight and size lie between the two ends in step, with no jump; the switch changes at 100 %. At 200 % font neither clips | Unit test on the values; screenshot tests |
| AC-12 | The title is measured on the OnePlus | The numbers are in the build note, and the smooth title or the switch ships by the rule above | Run record |
| AC-13 | The viewer and player are used | Every action works as before, with press shapes and the seek ticks | Existing viewer tests; phone run |
| AC-14 | The sample host is opened and every sample screen used | It starts, stops and sends nothing and reads no chat; another app cannot open it; it has no launcher icon | Test; manifest check |
| AC-15 | The release build is inspected | It holds no sample host, sample data or sample clip | Manifest and class check on the release APK |
| AC-16 | The recordings are ready | The owner has seen each listed motion, at normal speed and with reduced motion, and accepted them and the changed images | The owner's word, in the build note |
| AC-17 | The owner uses the build on the phone | The owner has felt each new haptic and accepted or dropped it | Run record |
| AC-18 | Fade-through and shared axis run in the host | Predictive back follows the gesture, both when let go and when completed; nothing slides under reduced motion | Test; recordings |

## Concerns

- **Platform's haptics rule** ("one haptic per gesture, from the five of PRD §10.5") and `HapticsTest` describe the old
  model. PRD §10.5 already points at DESIGN §7. This change rewrites both, as spec 020 says.
- **Spec 020 lists the nav haptic (CL3) and the title (CL2) under step 3b,** and the Link tabs (O2) and linking haptic
  (O3) under 3c. They live in shared components, or are the first use of the outcome haptic, so they arrive here;
  3b and 3c check them on their screens.
- **The media viewer belongs to no step 3 change,** so its own buttons are done here too. The owner put item 12's parts
  in this step.
- **The intent and DESIGN §14 name the alpha.** The intent stays as written then; DESIGN §14 is corrected in its own
  `DESIGN: …` pull request.
- **TRD §8.7 says "the constants in PRD §10.5".** Corrected here (question 1).

## Questions for the owner

1. **The TRD.** May pull request 1 change the TRD's version row to "Material 3 1.6.0-alpha03" (and the heading "Status
   in 1.5.0" of its component table with it), and pull request 2 point its haptics line at DESIGN §7? Recommendation:
   yes; otherwise the TRD contradicts the build. **Answer (owner, 2026-12-22):** Yes.
2. **Ticks while scrubbing a video.** DESIGN §7 gives scrubbing a tick but no spacing. Is one tick per twentieth of the
   video right to try first? Recommendation: yes; you can change it once you feel it.
   **Answer (owner, 2026-12-22):** Yes, one per twentieth.
3. **Opening the sample host.** Only from the computer over USB, with no app icon?
   **Answer (owner, 2026-12-22):** Yes.
4. **The TRD's other two mentions of 1.5.0** (decision T-06 and §8.4). Change them too?
   **Answer (owner, 2026-12-22):** Yes. No longer needed after question 6.
5. **The phone during recordings and the title test.** Airplane mode, and "Remove animations" for some recordings, both
   put back afterwards?
   **Answer (owner, 2026-12-22):** Yes.
6. **The library.** Planning found that the alpha moves nearly all of Compose to alphas and that its transitions take no
   speed. Stay on 1.5.0? Recommendation: yes.
   **Answer (owner, 2026-12-22):** "Stay on 1.5.0". The TRD's version lines (questions 1 and 4) therefore stay.
7. **Link tabs at 200 % font.** The labels fill their tabs, so a tab cannot widen without cutting its neighbour's label.
   Widen only as far as the label allows, possibly not at all? Recommendation: yes.
   **Answer (owner, 2026-12-22):** Yes ("Apply all").

## Revisions

- 2026-12-22: the EGM review's 12 fixes (owner-approved): the sample host's contents and access; the phone offline and
  its own reduced-motion setting for recordings; the four rules on speeds, ticks, outcomes and the switch; the list of
  buttons; the sound button's haptics; the TRD's four lines; terms; AC-18.
- 2026-12-22, after acceptance: the owner kept material3 1.5.0 (question 6): one pull request, hand-written
  transitions, the TRD's version lines unchanged; AC-1, Alternatives, Risks and Concerns follow.
- 2026-12-22, from the plan's EGM review: the Link tabs at 200 % font (question 7; the 200 % rule and AC-10).

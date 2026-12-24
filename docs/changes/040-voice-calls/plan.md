# Plan: voice calls

**Status:** Draft
**Triage:** [TR-068](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/calls-bridge`, then
`feature/calls-data`, from `main`; part 2 on `feature/calls-screens` (see "Two parts")
**EGM review:** not run

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

### Two parts

Like items 13 to 21, this plan holds only what the UI overhaul does not touch (CLAUDE.md, the cycle, rule 10).

- **Part 1, this plan:** the two fork pull requests, the bridge's call commands, events and audio frame functions, the
  log scrubber, the model types, the call rules (placing, ending, hold, notes, quick replies, phone-only calls, routes,
  echo flags, loudness), the Calls list's data with its deletions and the badge, the missed-call rules, the audio
  engine, the Telecom adapter, the call service class, the notification builders and channels' definitions, and the
  strings they use. Nothing in part 1 registers a service, creates a channel, posts a notification, registers with
  Telecom or changes a manifest, so nothing new shows and nothing rings.
- **Part 2:** the call screen, the ringing screen and its activity, the route sheet, the return bar, the Calls tab,
  New call, the full-screen card, the which-app sheet and its store, the call buttons in the conversation and contact
  info, starting the rules and the service, the channels, the manifest, the `DESIGN:` pull request for DESIGN §11, the
  screenshots and the hands-on runs. "Part 2" lists what it will hold; it goes back to the owner before it is built.
- **When:** part 2 is written once the overhaul is done and items 14, 16 and 21's part 2 have merged. Building either
  part starts after that, in the owner's own Claude Code session; nothing is built in this environment (owner,
  2026-12-22).

### What part 1 needs from earlier items

- **Item 14's part 1** (plan PR 59, agreed): `AppSound` and `SoundOwner` (a call claims the sound), `VoicePlayer` and
  `VoiceRecorder` (they stop on another owner) and `EarpieceRouter` (its proximity half moves to a shared class,
  "Shared with item 14").
- **Item 15's part 1** (plan PR 60, agreed): `KnownChat` (`kind`, `locked`) and `CoreBridge.known`, for 1:1 checks
  and locked chats.
- **Item 16's part 1** (plan PR 76, agreed): `:core:notifications` with its Hilt setup, `NotificationPoster` (pacing
  and the count limit), `AppForeground`, `VisibleChat`, the live-only rule and `FailedSends` (a failed quick reply posts
  "Message not sent" with no new code).
- **Item 21's part 1** (plan PR 89, agreed): `AvatarRepository.photos`, the F-CON-1 name rule and first names
  (`data/Names.kt`), and `ContactRepository` for part 2's New call. Blocked people come from `CoreBridge.blocked`.
- **Spec 018's sending:** `ComposerRepository.send(chat, text, quoteId = null, card = null)`, as item 16's Reply
  uses it.
- **Item 23** (change 038, spec not yet merged): app lock and Locked chats. Part 1 defines the `UnlockGate` interface
  the quick replies need; item 23's part 2 or this plan's part 2 implements it, whichever is built later.

### What the fork already does (the fork's `android-core` at f3e6f0b)

Checked for the spec's "Core behaviour checked" and for this plan:

- **Placing:** `Command::StartCall { chat, video, generation, cancel }` (`src/backend.rs` 559) runs `start_call`
  (`src/backend/worker/calls.rs` 227). It refuses a blocked contact, a call already up, a chat that is not a person
  and no connection, each with `CallUpdate::not_placed()` (phase `Failed`, outcome `Failed`, `src/calls.rs` 255);
  three of them also send `Event::Error` with English text ("Unblock this contact to call them.", "Calls are one to
  one only", "ZapFast is not connected to WhatsApp"), the busy one sends none. Then `emit_call_devices` lists the
  devices (266) and `Call::place` opens them (`src/calls.rs` 1971, 2003-2005). A `cancel` set while placing ends the
  call without ringing the peer.
- **Audio:** `AudioInput::spawn` and `AudioOutput::spawn` (`src/call_audio.rs` 573, 891) hand the engine a
  `Receiver<Vec<i16>>` and a `Sender<Vec<i16>>` of 960-sample frames at 16 kHz (`RATE`, `FRAME_SAMPLES`, 34-36); the
  pumps behind them open cpal devices through fastframe-audio. The microphone pump runs `Chain::capture(chunk, hint_ms)`
  (`src/call_audio/chain.rs` 302) per 10 ms chunk with the far end's samples from `FarEnd`'s `Tap` (`echo.rs` 48-123),
  which the speaker pump fills as it plays. `ChainSettings { aec3, noise_suppression, gain_control }` (chain.rs 33)
  holds what runs; the high-pass filter is always on. They are spawned at `place` (2003), `join_link` (2139),
  `place_group` (2236) and `answer` (2663).
- **Devices:** `emit_call_devices` (calls.rs worker 124) and `reconcile_call` (935) list and re-check devices;
  `unavailable` (`call_audio.rs` 299) refuses a call with no microphone or speaker.
- **Ringing:** `call_signaling` (worker calls.rs 747): a group offer with group calls off goes to
  `ring_on_phone_only` (845), which keeps the call in `phone_only_calls`, sends nothing and emits
  `Event::PhoneOnlyCall`; a second offer while busy gets a real `<reject>` (780-799); a 1:1 offer rings
  (`Call::ringing`, `Event::Call`). A video offer rings as video; answering it without a camera is refused
  (`require_video`).
- **The call update** (`CallUpdate`, calls.rs 161): `generation`, `chat`, `direction`, `video`, `phase`, `started`
  (an `Instant`), `muted`, `video_requested`, `outcome`, `peer_audio` (`Silent(reason)`: audio arrives and does not
  become sound; `Stalled`: none arrives, 152-157), `group`. The spec's AC-4 labels these two the other way round in
  its brackets; this plan goes by the spec's words: `Stalled` shows "No sound is arriving from {first name}",
  `Silent` shows "{first name}'s audio isn't getting through".
- **The call log:** `LoadCallLog` answers `Event::CallLog(Vec<Message>)`, newest first, at most 500; each message's
  `Content::Call { video, status, duration, group, participants }` (`src/model.rs` 927) and `from_me` say the rest.
  New entries arrive as `Messages`; `retire_local_call_twins` (worker calls.rs 1112) removes ZapFast's own entry when
  the primary phone's copy arrives within `CALL_ENTRY_WINDOW` (120 s), which reaches the app as a removal.
- **Silenced callers:** the core keeps no Calls privacy setting between reads (`fetch_privacy_settings` is called on
  demand, `src/backend/worker.rs` 757-821) and offers carry no silenced mark, so the core cannot tell a silenced
  caller's offer from another (plan question 2).
- **Logs:** `[CALL]` lines carry `call_id=` at info level; `logging.rs`'s `scrubbed` (`rust/zapfast-ffi/src/logging.rs`
  50) masks JIDs and runs of seven or more digits only.
- **The bridge today** maps none of the call commands or events (`map.rs` 162-173, 515-519) and keeps
  `FfiContent::Call { video, missed, length }` for the conversation's call rows (`api.rs` 419), which this plan leaves
  as it is.

### Fork requirement

Two fork pull requests on `Mrunal-Shah7/zapfast`, branch `android-core`, made by the owner from their computer
(CLAUDE.md). This repository moves its submodule pointer once, in the bridge pull request, after both have merged.
Paths are in `core/zapfast/src/`. Desktop behaviour stays unchanged: every change is behind
`#[cfg(not(feature = "desktop"))]` or a switch the desktop never sets.

**Fork pull request 1, the audio seam (engine part; any time).** Touches `call_audio.rs`, `call_audio/seam.rs` (new),
`call_audio/echo.rs`, `call_audio/chain.rs`, `calls.rs` and `backend/worker/calls.rs`'s device functions only.

1. **`call_audio/seam.rs`:** `pub struct CallAudioSeam`, installed once with `pub fn install(seam: Arc<CallAudioSeam>)`
   (a `OnceLock`, as `keyring_core::set_default_store` is used), read with `installed() -> Option<Arc<CallAudioSeam>>`.
   Its methods, called from the app's audio threads, never wait or allocate on the hot path beyond the frame:
   - `push_mic(frame: &[i16])`: a frame of `FRAME_SAMPLES`; runs the call's `Chain::capture` per 10 ms chunk with the
     far end and the last `delay_ms` as `hint_ms`, then `try_send`s it into the current call's microphone channel
     (dropped when full or when no call is up; a short frame is padded with zeros, a long one cut).
   - `pull_speaker() -> Vec<i16>`: the next frame from the current call's speaker channel, or 960 zeros.
   - `played(frame: &[i16], delay_ms: u32)`: writes the frame into the current `FarEnd` tap (as `Tap::rendered` does,
     at `RATE`, one channel) and keeps `delay_ms`.
   - `set_effects(echo: bool, noise: bool, gain: bool)`: the phone's own echo cancelling, noise suppression and gain
     control are on; the call's chain is rebuilt with AEC3 off when `echo`, noise suppression off when `noise`, gain
     control off when `gain` (high-pass kept), taking effect on the next chunk. Before the first call it is all off,
     so the chain runs in full.
2. **`call_audio.rs`:** `AudioInput::spawn` and `AudioOutput::spawn` gain a seam branch: when `seam::installed()` is
   some, they hand the engine the same channel types, register them with the seam as the current call's, and open no
   device; `opens` stays 0. `microphones()`, `speakers()` and `unavailable()` answer empty, empty and `None`.
3. **`backend/worker/calls.rs`:** `emit_call_devices` and the device part of `reconcile_call` do nothing when a seam
   is installed (no listing, no `CallDevices` event, no lost-device check).
4. **Tests in the fork** (`--no-default-features --features core`):
   - `seam_frames_reach_the_engine_and_back`, `seam_pads_and_cuts_frames`, `seam_drops_frames_with_no_call`;
   - `seam_opens_no_device_when_placing_ringing_or_reconciling` (a fake device layer that fails on open);
   - `muted_frames_reach_the_peer_as_silence_through_the_seam`;
   - `seam_far_end_feeds_the_canceller` (a played tone is cancelled from a microphone frame carrying its echo);
   - `seam_effects_turn_stages_off` (each flag, and the high-pass kept);
   - the existing call audio tests under `--features desktop`, unchanged.
5. **Checks:** `cargo clippy` and `cargo test` for both feature sets, as the fork's CI does.

**Fork pull request 2, calls that ring on the phone only (command part; after items 13 to 21's fork changes, and
after items 22 to 24's if they have merged first).** Touches `backend.rs`, `backend/worker.rs`'s command dispatch,
`backend/worker/calls.rs`, `calls.rs` and `app.rs`.

1. **`backend.rs`:** `Command::SetCallRinging(bool)`, documented as "whether incoming calls ring on this device; off,
   every offer takes the phone-only path", default on; and, if the owner says yes to plan question 1,
   `Event::CallRefused { generation: u64, refusal: CallRefusal }` with `CallRefusal { Blocked, Busy, NotOneToOne,
   NotConnected, Failed }`.
2. **`calls.rs`:** `GROUP_CALLS_ENABLED` becomes `cfg!(feature = "desktop")`; new
   `VIDEO_CALLS_RING_HERE: bool = cfg!(feature = "desktop")`; and `BUSY_RINGS_ON_PHONE_ONLY: bool =
   cfg!(not(feature = "desktop"))`.
3. **`backend/worker/calls.rs`:** `call_signaling` sends an offer to `ring_on_phone_only` when the device does not ring
   (`SetCallRinging(false)`), when it is a group offer with group calls off (as now), when it is a 1:1 video offer and
   `VIDEO_CALLS_RING_HERE` is off, and when a call is up and `BUSY_RINGS_ON_PHONE_ONLY` is on (in place of the
   `<reject>`; the desktop keeps the reject). `ring_on_phone_only` takes the offer's `group` flag, checks
   `rings_in(&chat, group)`, and logs "rings on the phone only" with a reason word (`ringing_off`, `group`, `video`,
   `busy`) and no id. With plan question 1's yes, `start_call` sends `Event::CallRefused` in place of its three
   `Event::Error`s and on busy, and on the `Err` arm with `Failed`, each with the generation.
4. **`app.rs`:** the desktop's event match gains `Event::CallRefused { .. }`, which shows the same English texts as
   today's errors (and nothing on `Busy`, as now). The desktop never sends `SetCallRinging`.
5. **Tests in the fork:** `ringing_off_sends_offers_to_the_phone`, `a_video_offer_rings_on_the_phone_only_in_core`,
   `a_second_offer_rings_on_the_phone_only_in_core_and_is_refused_on_desktop`,
   `group_offers_ring_on_the_phone_only_in_core`, `a_phone_only_offer_takes_no_call_slot_and_sends_nothing`,
   `a_phone_only_call_is_filed_as_it_ends`; with question 1's yes, `each_refusal_is_typed_with_its_generation`.
6. **Checks:** as pull request 1.

### Bridge contract (`rust/zapfast-ffi/src/`)

- **`api.rs`:**
  - `FfiCommand::StartCall { chat: String, generation: u64 }`, `CancelCall { generation: u64 }`, `AnswerCall`,
    `DeclineCall`, `HangupCall`, `SetCallMuted { muted: bool }`, `LoadCallLog`, `SetCallRinging { rings: bool }`;
  - `FfiEvent::Call { call: FfiCall }`, `FfiEvent::PhoneOnlyCall { call: FfiCall }`, `FfiEvent::CallLog { entries:
    Vec<FfiCallEntry> }`, and with question 1's yes `FfiEvent::CallRefused { generation: u64, refusal:
    FfiCallRefusal }`;
  - `FfiCall { generation: u64, chat: String, incoming: bool, video: bool, group: bool, phase: FfiCallPhase,
    active_since_ms: Option<i64>, muted: bool, video_requested: bool, outcome: Option<FfiCallOutcome>, peer_audio:
    Option<FfiPeerAudio> }`; `FfiCallPhase` mirrors `CallPhase`'s nine values; `FfiCallOutcome` mirrors `CallStatus`'s
    nine; `FfiPeerAudio { Silent, Stalled }` (the silence reason is not passed);
  - `FfiCallEntry { chat: String, id: String, incoming: bool, video: bool, group: bool, outcome: FfiCallOutcome,
    time_ms: i64, duration_secs: u64 }`;
  - the `Debug` arms print the variant, the phase and the outcome only; `FfiCall` and `FfiCallEntry` have hand-written
    `Debug`s that print neither the chat nor the id.
- **`map.rs`:**
  - `command()`: `StartCall` makes a cancel flag, keeps it in a `Mutex<HashMap<u64, Arc<AtomicBool>>>` on the
    bridge (at most 4, the oldest dropped) and sends `Command::StartCall { video: false, .. }`; `CancelCall` sets the
    flag for that generation and forgets it (an unknown generation does nothing); the rest map one to one; all are
    listed in `exposed()`. `JoinCallLink`, `SetCallCamera`, `SetCallMicrophone`, `SetCallSpeaker`,
    `SetCallCameraDevice` and `RefreshCallDevices` stay unmapped.
  - `event()`: `Call` and `PhoneOnlyCall` map through one `call()` function; `active_since_ms` is the wall clock now
    minus `started.elapsed()`; `group` is `update.group.is_some()`. `CallLog` maps each message with
    `Content::Call` to `FfiCallEntry` (`incoming` is `!from_me`, `time_ms` the message's timestamp in milliseconds)
    and skips any other content. `CallDevices` and `CallVideo` stay dropped.
- **`audio.rs`** (TRD §3's file, new): `ZapCore` exports `call_push_mic(frame: Vec<i16>)`, `call_pull_speaker() ->
  Vec<i16>`, `call_speaker_played(frame: Vec<i16>, delay_ms: u32)` and `call_set_effects(echo: bool, noise: bool,
  gain: bool)`, each passing to the installed seam; `ZapCore::new` installs the seam before the core starts.
- **`logging.rs`:** `scrubbed` also masks the value after `call_id=` and any run of 20 or more hexadecimal characters
  as `<id>`.
- **Tests (`tests.rs`):** `call_commands_map`, `cancel_call_sets_the_flag_for_its_generation_only`,
  `call_update_maps_every_phase_and_outcome`, `call_active_since_is_wall_clock`, `phone_only_call_maps_with_group`,
  `call_log_maps_entries_and_skips_other_content`, `call_refusal_maps` (with question 1's yes),
  `audio_frames_pass_both_ways_with_delay`, `muted_frames_reach_the_core_as_silence`, `debug_hides_call_ids_and_chats`,
  `scrubber_masks_call_ids`, and `the_core_answers_load_call_log` (item 15's core-running harness: a fresh archive
  answers an empty log).

### Modules

- **`:core:model`:** the call types.
- **`:core:bridge`:** the flows, the commands and `CallAudioPort`.
- **`:core:data`:** the rules with no Android call or audio classes, under `data/calls/`.
- **`:core:media`:** the audio engine and the shared proximity lock, under `media/call/` and `media/voice/`.
- **`:core:notifications`:** the call notifications and channel definitions, under `notify/calls/`.
- **`:service`:** `CallService` and `TelecomCalls` (TRD §3 puts `CallService` here). `service/build.gradle.kts` gains
  `core:media`, `core:notifications` and `androidx.core:core-telecom`.
- **`:feature:calls`:** nothing in part 1.

### Files that change

Part 1 only. Roots, under `android/`:

- `model/`, `bridge/`, `data/`, `testing/`, `media/`: `core/<name>/src/main/kotlin/com/xenostar/zapfast/core/<name>/`;
- `notify/`: `core/notifications/src/main/kotlin/com/xenostar/zapfast/core/notifications/`;
- `service/`: `service/src/main/kotlin/com/xenostar/zapfast/service/`.

Other paths are from the repository root. Tests sit under each module's `src/test/kotlin/`, in the same package.

| File | Change |
|---|---|
| `core/zapfast` | submodule pointer moved once, to the fork's merge of both pull requests |
| `rust/zapfast-ffi/src/api.rs`, `map.rs`, `audio.rs` (new), `logging.rs`, `lib.rs`, `tests.rs` | "Bridge contract" |
| `model/Calls.kt` | new: "Model" |
| `bridge/CoreBridge.kt` | edited: `val call: StateFlow<LiveCall?>`, `val phoneOnly: SharedFlow<LiveCall>`, `val callLog: SharedFlow<List<CallEntry>>`, `val callRefusals: SharedFlow<CallRefusal>`, `val callAudio: CallAudioPort` |
| `bridge/CallAudioPort.kt` | new: `interface CallAudioPort { fun pushMic(frame: ShortArray); fun pullSpeaker(): ShortArray; fun played(frame: ShortArray, delayMs: Int); fun setEffects(echo: Boolean, noise: Boolean, gain: Boolean) }` |
| `bridge/RealCoreBridge.kt`, `bridge/CallMappers.kt` (new) | edited and new: the `onEvent` arms; `call` a `MutableStateFlow` set on each `Call` and cleared when the core stops or the link ends; the other three `MutableSharedFlow`s with `extraBufferCapacity = CONVERSATION_BUFFER` and `SUSPEND`; the port over the four exports |
| `testing/FakeCoreBridge.kt`, `testing/FakeCallAudioPort.kt` (new) | edited and new: `emitCall(…)`, `emitPhoneOnly(…)`, `emitCallLog(…)`, `emitRefusal(…)`; `callLogAnswer: List<CallEntry>` answered on `LoadCallLog`; the port records pushed and played frames and serves queued ones |
| `data/calls/CallRepository.kt` | new: "The live call" |
| `data/calls/CallNotes.kt`, `CallEnds.kt`, `CallHold.kt` | new: "Notes", "Ends", "Hold" |
| `data/calls/QuickReplies.kt`, `UnlockGate.kt` | new: "Quick replies" |
| `data/calls/PhoneOnlyCalls.kt` | new: "Calls that ring on the phone only" |
| `data/calls/CallLogRepository.kt`, `CallDeletions.kt`, `CallTimes.kt` | new: "The Calls list" |
| `data/calls/MissedCalls.kt`, `CallsSeen.kt` | new: "Missed calls and the badge" |
| `data/calls/CallRoutes.kt`, `EchoRule.kt` | new: "Routes" and "Echo flags" |
| `data/calls/CallsModule.kt`, `data/DataModule.kt` | new and edited: Hilt bindings |
| `data/voice/AppSound.kt` (item 14) | edited: `SoundOwner.Call`; "Shared with item 14" |
| `data/voice/VoicePlayer.kt`, `VoiceRecorder.kt` (item 14) | edited: `play` and `start` refuse while the owner is `Call` |
| `media/voice/ProximityLock.kt` (new), `media/voice/EarpieceRouter.kt` (item 14) | new and edited: "Shared with item 14" |
| `media/call/CallAudioEngine.kt`, `media/call/Loudness.kt` | new: "The audio engine" |
| `media/MediaModule.kt` | edited: binds `CallAudioEngine` and `ProximityLock` |
| `notify/calls/CallChannels.kt`, `CallNotifications.kt`, `CallIntents.kt` | new: "Notifications" |
| `android/core/notifications/src/main/res/values/strings.xml` | edited: every string in "Words" |
| `service/calls/TelecomCalls.kt`, `CallService.kt`, `CallRinging.kt` | new: "Telecom and the service" (not registered or started) |
| `android/gradle/libs.versions.toml`, `android/service/build.gradle.kts` | edited: `androidx-core-telecom`, the latest stable release at build time, recorded in `build.md`; "Modules" |
| `docs/system-review/04-media-voice-and-expressions.md`, `06-calls.md`, `08-notifications-and-system.md`, `10-platform.md` | edited: the new files, the fork change, the planned-changes rows |
| `PRD.md`, `TRD.md` | edited with plan question 4's yes: "Document edits" |
| `CLAUDE.md` | edited: the test counts |
| `docs/changes/040-voice-calls/build.md`, `docs/handover.md`, `docs/triage.md` | new and edited, as every build does |

### Model (`model/Calls.kt`)

- `enum class CallPhase { Placing, Dialing, Ringing, Incoming, Connecting, Accepted, Active, Ended, Failed }` (the
  core's nine values; `Placing` is set by the app at the tap, as the desktop's window does), with `isLive` and
  `isAnswered` as the core's.
- `enum class CallOutcome { Answered, AnsweredElsewhere, Missed, Declined, DeclinedElsewhere, Busy, Failed, NoAnswer,
  ConnectionLost }`.
- `enum class PeerAudio { Silent, Stalled }`; `enum class CallRefusal { Blocked, Busy, NotOneToOne, NotConnected,
  Failed }`.
- `data class LiveCall(generation: Long, chat: ChatId, incoming: Boolean, video: Boolean, group: Boolean, phase:
  CallPhase, activeSinceMs: Long?, muted: Boolean, videoRequested: Boolean, outcome: CallOutcome?, peerAudio:
  PeerAudio?)`.
- `data class CallEntry(chat: ChatId, id: String, incoming: Boolean, video: Boolean, group: Boolean, outcome:
  CallOutcome, timeMs: Long, durationSecs: Long)`.
- Every `toString` hides the chat and the id (F-SEC-8, AC-28).

### The live call (`CallRepository`)

`interface CallRepository`, `DefaultCallRepository(bridge, names, avatars, sound, @ApplicationScope scope,
clock)`, `@Singleton`, on the main dispatcher.

- **`val session: StateFlow<CallSession?>`:** `CallSession(call: LiveCall, who: CallWho, held: Boolean, note:
  CallNote?, end: CallEnd?)`; `CallWho(name: String, firstName: String, photo: AvatarPhoto?, locked: Boolean)`, from
  item 21's names and photos, or `locked = true` with no name or photo for a locked chat (`KnownChat.locked`, spec
  "Calls from locked chats"). `null` when no call is up and the 2-second end hold is over.
- **`fun place(chat: ChatId): PlaceResult`:** checks in order and sends nothing unless placed:
  `NoButton` (a group, the "You" chat, a broadcast, a channel, from `KnownChat.kind` and `bridge.ownIds`), `CallUp`
  (a session is live), `NotConnected` (`connectionStatus(…)` is not `Connected`), `Blocked(firstName)` (in
  `bridge.blocked`), else `Placed`: a new generation (a counter from 1, kept for the process), a session at
  once with phase `Placing`, `AppSound.claim(SoundOwner.Call)`, and `StartCall`. A second `place` within the same
  session answers `CallUp`, so two taps place one call (AC-3). The microphone check is part 2's, before `place`.
- **`fun end()`:** before `Dialing` arrives, `CancelCall(generation)`; after, `HangupCall`. The session shows
  `CallEnd` at once.
- **`fun answer()`, `fun decline()`:** each sends once per ringing session; the first of the two wins and the other
  does nothing (AC-11). `answer` claims the sound.
- **`fun setMuted(muted: Boolean)`:** `SetCallMuted`; the session follows the core's `muted`.
- **Core updates:** an update for another generation than the session's, other than a new incoming call, is
  ignored; a new incoming call while the last call's end shows replaces it (spec "Rules and edge cases"). With plan
  question 1's yes, a `CallRefused` for the session's generation ends it at once with no end words, and `place`'s
  result is sent again on `refusals` (`Blocked`, `NotConnected`, `Busy` as `CallUp`) for part 2's snackbar; the
  core's `errors` never carry these.
- **Unlink:** `bridge.state` reaching `Running(Unlinked)` or `Running(LoggedOut)` hangs up a live call and clears the
  session at once, with no end words (AC-2).
- **`val events: SharedFlow<CallEvent>`** for the service: `Started(session)`, `Answered`, `Ended(outcome)`.

### Ends (`CallEnds.kt`)

`enum class CallEnd { Ended, NoAnswer, Busy, Declined, AnsweredElsewhere, DeclinedElsewhere, CouldNotConnect,
ConnectionLost }` from the outcome: `Answered` → `Ended`; `NoAnswer` and `Missed` → `NoAnswer`; `Failed` →
`CouldNotConnect`; the rest by name. A session in `Ended` or `Failed` keeps showing for `END_HOLD_MS = 2_000`, then
becomes `null`. An incoming call that ends unanswered here (`Missed`) goes at once, with no end words, since the
ringing screen only closes; `AnsweredElsewhere` and `DeclinedElsewhere` show their words only if the call screen was
open (part 2 tells the repository with `callScreenShown(on)`).

### Notes (`CallNotes.kt`)

`sealed interface CallNote`: `Muted`, `NoSound(firstName)` (`Stalled`), `NotGettingThrough(firstName)` (`Silent`),
`WantsVideo(firstName)`. Several can stand at once; the newest to start shows, and when it goes the newest still
standing shows (plan question 3). Only while the phase is `Active`.

### Hold (`CallHold.kt`)

- `fun hold()` (Telecom's `onSetInactive`): keeps the owner's mute, sends `SetCallMuted(true)` if not muted, sets
  `held`, and tells the engine to play silence.
- `fun resume()` (`onSetActive`): sends `SetCallMuted(kept)` if it differs, clears `held`, playback resumes.
- A hold that outlives the call clears with it. AC-9's mute restore is `CallHoldTest`.

### Quick replies (`QuickReplies.kt`, `UnlockGate.kt`)

- `interface UnlockGate { val locked: StateFlow<Boolean>; suspend fun unlock(): Boolean }`: locked while the keyguard
  is locked or item 23's app lock is on; `unlock` asks for both and answers false when cancelled. Part 2 implements it
  with `KeyguardManager.requestDismissKeyguard` and item 23's app lock.
- `val presets = listOf(R1, R2, R3, R4)` as string ids (in "Words").
- `suspend fun reply(text: String)`: blank does nothing; if `locked`, `unlock()` first and false sends nothing; then,
  while the session is still ringing, `decline()` and wait for the core's end: the text is sent with
  `ComposerRepository.send(chat, text, null, null)` only on outcome `Declined`; any other end (still ringing, missed,
  answered elsewhere) sends nothing (spec "A decline that fails"). If the call had already stopped ringing (the owner
  was typing in "Write your own"), it only sends the text.
- A failed send is spec 018's and item 16's `FailedSends`' (AC-12).

### Calls that ring on the phone only (`PhoneOnlyCalls.kt`)

- Collects `bridge.phoneOnly`; keeps the live ones by generation; `val notices: StateFlow<List<PhoneOnlyNotice>>`
  with `PhoneOnlyNotice(generation, chat, who: CallWho, group: Boolean, video: Boolean)`; a notice goes when its call
  leaves the live phases. A call that ends `Missed` while the core was connected is handed to `MissedCalls` as live.
- **`CallRinging.kt`** (in `:service`, part 2 starts it): sends `SetCallRinging(rings)` when the core starts and
  whenever ZapFast comes to the front, with `rings` true when notifications are on for ZapFast and the
  `incoming_calls` channel's importance is not `IMPORTANCE_NONE`.

### The Calls list (`CallLogRepository.kt`, `CallDeletions.kt`, `CallTimes.kt`)

- **`val rows: StateFlow<List<CallRow>?>`:** `null` until the first answer. Sends `LoadCallLog` on the first
  collection and again, at most once every 500 ms, after any `ConversationEvent` that adds a message with call
  content or removes a message, while the core runs, also with no collector (the badge needs it). The core's answer
  is filtered: no entry of a locked chat (`KnownChat.locked`), none matched by a deletion.
- **`CallRow(entry: CallEntry, who: CallWho, icon: CallIcon, missed: Boolean)`**, with `CallIcon { Received, Made,
  Missed }` by the spec's rules (declined and elsewhere outcomes are `Received`).
- **Deletions:** `CallDeletions` in a DataStore file `call_deletions` (as `AcknowledgmentStore`), each `(chat,
  incoming, timeMs)`; an entry is deleted when one deletion has its chat and direction and a time within 120 s of its
  own. `delete(entry)` adds one; the store keeps the newest 1,000; `clear()` on unlink. Ids are never stored.
- **`CallTimes.kt`:** `callTime(timeMs, nowMs, zone): CallTime` (`Today(h, m)`, `Yesterday(h, m)`, `ThisWeek(day,
  h, m)` for the last six days, `ThisYear(date, h, m)`, `Earlier(date, h, m)`) and `callLength(seconds): CallLength`
  (`Seconds(n)` under 60, `Minutes(n)` rounded down under 3,600, `Hours(h, m)`); part 2 words them in the phone's 12-
  or 24-hour setting.

### Missed calls and the badge (`MissedCalls.kt`, `CallsSeen.kt`)

- **Live missed calls:** a session that ends `Missed` after ringing here, or a phone-only call that ends `Missed` while
  connected, adds to its chat's `MissedNotice(chat, who, count, lastMs, video)`; a locked chat's has `locked` and no
  actions. Removed when the Calls tab opens (`callsOpened()`), when `VisibleChat` is that chat, on Call back, when a
  call with that chat is answered or placed, and on unlink. Nothing posts for an entry learnt from the call log.
- **The badge:** `CallsSeen` (DataStore `calls_seen`) keeps `openedMs` and `linkedMs` (set when the link becomes
  linked). `val badge: StateFlow<Int>` counts the rows with `missed` and `timeMs` after both; `callsOpened()` sets
  `openedMs` to now. Part 2 shows "99+" over 99.

### Routes (`CallRoutes.kt`) and echo flags (`EchoRule.kt`)

- `enum class RouteKind { Earpiece, Speaker, Bluetooth, Wired }`; `CallRoute(kind, name: String?)` from Telecom's
  `CallEndpointCompat` (`TYPE_EARPIECE`, `TYPE_SPEAKER`, `TYPE_BLUETOOTH`, `TYPE_WIRED_HEADSET`; a blank Bluetooth
  name becomes `null`, which part 2 words "Bluetooth").
- `fun routeControl(available: List<CallRoute>): RouteControl` is `Toggle` when only an earpiece and a speaker are
  offered, else `Sheet`.
- `fun effects(route: RouteKind, platform: PlatformEffects): Effects`: `echo` is the phone's echo cancelling being
  attached and enabled, unless `EchoOverrides` names the route for this phone (`Build.MANUFACTURER`, `Build.MODEL`);
  `noise` and `gain` likewise, with no overrides. `EchoOverrides` is empty until AC-21's check adds a row.

### Shared with item 14

- **`ProximityLock`** (`media/voice/`): `acquire()` takes a `PROXIMITY_SCREEN_OFF_WAKE_LOCK` once; `release()` lets it
  go with `RELEASE_FLAG_WAIT_FOR_NO_PROXIMITY`. `EarpieceRouter` uses it for its near and far handling, unchanged in
  behaviour. Whichever of items 14 and 25 is built first writes it; the other uses it.
- **`AppSound`:** `SoundOwner.Call`; the player pauses and the recorder pauses as `Interrupted` (item 14's AC-14),
  and neither starts while the owner is `Call`. The call gives the owner up when it ends.

### The audio engine (`CallAudioEngine.kt`, `Loudness.kt`)

`class CallAudioEngine(port: CallAudioPort, rule: EchoRule)` with `start(route: StateFlow<CallRoute?>)`, `stop()`,
`setHeld(held)` and `val level: StateFlow<Float>`.

- **Capture thread** (`THREAD_PRIORITY_URGENT_AUDIO`): `AudioRecord(VOICE_COMMUNICATION, 16_000, CHANNEL_IN_MONO,
  ENCODING_PCM_16BIT)` with a buffer of four frames; reads 960 samples at a time into `port.pushMic`. On its session
  it attaches `AcousticEchoCanceler`, `NoiseSuppressor` and `AutomaticGainControl` where `isAvailable()`, enabled.
- **Playback thread** (`THREAD_PRIORITY_URGENT_AUDIO`): `AudioTrack` with `USAGE_VOICE_COMMUNICATION`,
  `CONTENT_TYPE_SPEECH`, 16 kHz mono PCM 16-bit, `PERFORMANCE_MODE_LOW_LATENCY`, buffer of three frames; each loop
  writes `port.pullSpeaker()` (blocking write), then, while the core's echo cancelling is on, `port.played(frame,
  delayMs)`, where `delayMs` is the frames written minus `AudioTrack.getTimestamp`'s position, over 16. Held, it
  still pulls and writes zeros.
- **Effects:** on start and on each route change, `port.setEffects(rule.effects(route, attached))`.
- **Loudness:** each played frame's RMS (0 to 1) through a follower (attack 60 ms, release 300 ms) into `level`;
  part 2 scales the hero by `1 + 0.06 × level`.
- Nothing is recorded or kept: frames live only in the two loops' buffers.
- The audio mode is Telecom's (it sets communication mode for a self-managed call); the engine does not set it.

### Telecom and the service (`TelecomCalls.kt`, `CallService.kt`)

- **`TelecomCalls(context, calls: CallRepository, hold: CallHold)`:** `CallsManager.registerAppWithTelecom(
  CAPABILITY_BASELINE)` once (part 2 calls it). For each session it calls `addCall(CallAttributesCompat(displayName =
  name or "Locked chat", address = Uri.fromParts("zapfast", "call", null), direction, CALL_TYPE_AUDIO_CALL,
  SUPPORTS_SET_INACTIVE))`; the number never goes to Telecom. Callbacks: `onAnswer` → `calls.answer()`,
  `onDisconnect` → `decline()` while ringing else `end()`, `onSetInactive` → `hold.hold()`, `onSetActive` →
  `hold.resume()`. Inside the scope it calls `setActive()` once the phase is `Active` for a placed call or answered
  for an incoming one, and `disconnect(DisconnectCause)` when the session ends (`LOCAL`, `REMOTE`, `MISSED`,
  `REJECTED`, `BUSY`, `ERROR`, `ANSWERED_ELSEWHERE` by outcome). It exposes `currentEndpoint` and
  `availableEndpoints` as `CallRoute`s and `requestRoute(route)`.
- **`CallService`** (a `LifecycleService`): started for a session; `startForeground` with the ringing notification
  and type `phoneCall`, then on answer with `phoneCall or microphone`; runs `TelecomCalls` and `CallAudioEngine` for
  the session, holds `ProximityLock` while the route is the earpiece and the call is answered, and stops itself when
  the session is `null`. A refused `startForeground` (`ForegroundServiceStartNotAllowedException`) leaves the ringing
  notification posted and retries at answer, which comes from a notification or screen tap ("Risks").

### Notifications (`CallChannels.kt`, `CallNotifications.kt`, `CallIntents.kt`)

- **Channels** (`CallChannels.create()`, called in part 2): `incoming_calls` ("Incoming calls", `IMPORTANCE_HIGH`,
  the default ringtone with `USAGE_NOTIFICATION_RINGTONE`, vibration, public on the lock screen); `ongoing_calls`
  ("Ongoing calls", `IMPORTANCE_LOW`, no sound, no badge); `missed_calls` ("Missed calls", `IMPORTANCE_DEFAULT`,
  badge on).
- **`CallIntents`** (interface, part 2 implements it with its activity and service): `ringing(generation)`,
  `answer`, `decline`, `hangUp`, `openCall`, `callBack(chat)`, `message(chat)`, `openCalls()`, `openLockedChats()`.
- **Builds** (`CallNotifications`): `ringing(session)`: `CallStyle.forIncomingCall(person, decline, answer)`,
  `setFullScreenIntent(ringing, true)`, category `CALL`, ongoing, on `incoming_calls`. `ongoing(session)`:
  `CallStyle.forOngoingCall(person, hangUp)`, on `ongoing_calls`, the chronometer from `activeSinceMs`, the text
  "Ongoing voice call", "Calling…" or "On hold". `phoneOnly(notice)`: on `ongoing_calls`, silent, no actions, one of
  the four texts. `missed(notice)`: on `missed_calls`, tag `missed` with the chat, "Missed voice call", "Missed video
  call" or the count, `setWhen(lastMs)`, actions Call back and Message, tap `openCalls()`; locked: "Missed call",
  "Locked chat", no actions, tap `openLockedChats()`. The `Person` is the name and photo, or "Locked chat" with the
  `lock` icon. Missed and phone-only posts go through item 16's `NotificationPoster`.

### Words

In `:core:notifications`' `strings.xml`: the channel names, "Incoming voice call", "Ongoing voice call",
"Calling…", "On hold", "Hang up", "Answer", "Decline", the four phone-only texts, "Missed voice call", "Missed video
call", "%d missed calls" (a plural), "Missed call", "Locked chat", "Call back", "Message", and the four quick replies.
The screens' words come with part 2, in `:feature:calls`.

### Logging

Each call action logs one line with the kind, the phase or outcome and nothing else ("call: placed", "call: phase
Ringing", "call: ended NoAnswer", "call: phone only", "call: refused Blocked", "call: hold", "call: quick reply
sent"); no generation, id, chat, name, number, text or audio (F-SEC-8, AC-28).

### Order of work

For the owner's Claude Code session, at the time "When" gives.

1. **Fork pull request 1** (the audio seam), from the owner's computer; it can go in at any time.
2. **Fork pull request 2** (phone-only calls), rebased on the fork changes merged before it ("Fork requirement").
3. **`feature/calls-bridge`:** the submodule move, "Bridge contract" with its tests, `model/Calls.kt`, `CoreBridge`,
   `CallAudioPort`, `RealCoreBridge`, the fakes and their tests. Checks: the core build and the Rust checks; then
   `:core:model`, `:core:bridge` and `:core:testing`; then everything.
4. **`feature/calls-data`:** `data/calls/` with its tests; the item 14 edits ("Shared with item 14"); the engine; the
   notifications and strings; `TelecomCalls`, `CallService` and `CallRinging`; the system reviews; with plan question
   4's yes, the PRD and TRD edits. Still nothing registered, started or posted.
5. **Part 2:** written at the time "When" gives, agreed, then built.

### Risks

- **The seam is new code in the fork's call engine:** its tests pin frames both ways, mute, the canceller's
  reference, the effect flags and that no device opens; the desktop's own tests run unchanged. Riskiest step: 1.
- **Starting the call service from the background:** Android may refuse a foreground service started while ringing
  with ZapFast in the background. The ringing notification still posts and rings (it needs no service), and the
  service starts at Answer, which is a tap on a notification or a screen; part 2's hands-on run checks both on both
  phones.
- **The microphone in the background on Android 14:** the answer tap is the user's own act, which Android counts
  for the microphone type; part 2's hands-on run answers from the notification with ZapFast in the background (spec
  "Permissions").
- **Bluetooth names:** Telecom gives endpoint names without the nearby-devices permission in the docs read; where a
  phone gives none, the sheet says "Bluetooth" (`CallRoute.name` null).
- **Answering over a mobile call** may end the mobile call on one of the phones; part 2's AC-9 run on both phones
  fills `MobileCallWarning` (part 2) for that phone.
- **Echo:** the rule turns the core's canceller off where the phone's is attached; AC-21's run adds an
  `EchoOverrides` row where that proves poor.
- **Fork pull request 2's order:** it touches the files items 13 to 24's fork changes touch; it is rebased on theirs,
  and its tests run after the rebase.

### Proof

These are the criteria part 1 can show. AC-1, AC-4, AC-7, AC-8, AC-10, AC-17, AC-20, AC-21, AC-22, AC-27 and AC-29,
and the hands-on part of the rest, come with part 2. Tests that wait use `TestScope`'s virtual time and a fixed
`Clock`.

| Criterion | Shown by |
|---|---|
| AC-2 (data) | `CallRepositoryTest`: each phase to its session; each outcome to its end and the 2-second hold; cancel before `Dialing` sends `CancelCall`, after sends `HangupCall`; unlink hangs up and clears at once |
| AC-3 (data) | `CallRepositoryTest.placeChecks` (no button, call up, not connected, blocked, placed); `twoTapsPlaceOne`; `refusalEndsTheSession` (question 1) |
| AC-5 | `CallRepositoryTest.muteFollowsTheCore` |
| AC-6 (data) | `CallRoutesTest` (toggle and sheet, blank names); `AppSoundTest.callPausesPlaybackAndRecording`; `VoicePlayerTest.noPlayDuringACall` |
| AC-9 (data) | `CallHoldTest` (mute kept and restored, held plays silence, hold cleared with the call) |
| AC-11 (data) | `CallRepositoryTest.answerOnce`, `firstOfAnswerAndDeclineWins`, `callBackReplacesTheEnd` |
| AC-12 (data) | `QuickRepliesTest`: unlocked, locked, unlock cancelled, blank, sent only on `Declined`, nothing on a failed decline, sent alone after the call stopped |
| AC-13 (data) | `CallRepositoryTest.missedGoesAtOnce`, `elsewhereWordsOnlyWithTheScreen` |
| AC-14, AC-15 (data) | `PhoneOnlyCallsTest` (notice per call, gone at its end, missed handed on, the live call unchanged); `CallRingingTest`; the fork tests of pull request 2 |
| AC-16 (data) | `CallRepositoryTest.lockedChatHasNoName`; `CallLogRepositoryTest.lockedLeftOut`; `MissedCallsTest.lockedHasNoActions`, `lockedNotCounted` |
| AC-18 (data) | `CallLogRepositoryTest` (first load, reload on call messages and removals, at most every 500 ms, with no collector, icons); `CallTimesTest` (each span, lengths 45 s, 12 min 40 s, 65 min) |
| AC-19 (data) | `CallDeletionsTest` (match by chat, direction and 120 s; the phone's copy stays deleted; kept across restart; cleared on unlink) |
| AC-23 (data) | `MissedCallsTest` (live only, one per chat with the count, each removal); `CallNotificationsTest` (Robolectric: channels, styles, actions, tags, the locked build) |
| AC-24 | `MissedCallsTest.badge` (after opening and linking, cleared by opening, deleted not counted) |
| AC-25 | the bridge tests |
| AC-26 | the fork tests of both pull requests |
| AC-28 | `CallsLoggingTest` in `:core:model` (`toString`s); `debug_hides_call_ids_and_chats`; `scrubber_masks_call_ids` |

Commands: the core build and the Rust checks; then, module by module, compile, detekt and unit tests for
`:core:model`, `:core:bridge`, `:core:testing`, `:core:data`, `:core:media`, `:core:notifications` and `:service`;
then `spotlessCheck detekt lint test verifyRoborazziDebug`. No phone test in part 1.

### Part 2

Written at the time "When" gives. It will hold:
- **the screens:** the call screen, the ringing screen in `IncomingCallActivity` (show when locked, turn the screen
  on), the "Audio" sheet, the return bar in step 3b's slot, the Calls tab, New call, the full-screen card, and the call
  buttons in the conversation's top bar and contact info, after a `DESIGN:` pull request for DESIGN §11's lines;
- **the microphone request** (item 14's), the which-app sheet with item 16's store and once-rule, and `UnlockGate`'s
  implementation;
- **starting** `TelecomCalls`' registration, `CallRinging`, `PhoneOnlyCalls`, `MissedCalls`' poster and
  `CallChannels.create()` from `ZapFastApplication`;
- **the manifest:** `MANAGE_OWN_CALLS`, `FOREGROUND_SERVICE_PHONE_CALL`, `FOREGROUND_SERVICE_MICROPHONE`,
  `USE_FULL_SCREEN_INTENT`, `WAKE_LOCK`, and `CallService` with `foregroundServiceType="phoneCall|microphone"`;
- **`MobileCallWarning`** filled from AC-9's run;
- **the screenshots** and the hands-on runs (AC-27's rules), with the checks under "Risks".

### Document edits

With plan question 4's yes, in `feature/calls-data`:
- **PRD F-CAL-8:** "answered elsewhere" comes from the core's call outcomes on `Call`, not `PhoneOnlyCall`, which is
  the phone-only path.
- **TRD §7.10:** the full-screen check is the Calls tab's card, not onboarding; the seam's functions are
  `call_push_mic`, `call_pull_speaker`, `call_speaker_played` and `call_set_effects`; the audio mode is Telecom's;
  `CallService` starts at answer when Android refuses it while ringing.

### Rejected alternatives

- **Matching the core's English error texts in the bridge:** no fork change for refusals, but a change of words in
  the core would quietly show the core's text again (plan question 1).
- **A Kotlin call state machine apart from the core's phases** (TRD §7.10's `CallStateMachine`): the core's phases
  already are one; `CallRepository` follows them.
- **Passing the core a play-out clock** in place of a delay: the canceller takes a delay hint (`Chain::capture`), and
  `AudioTrack`'s timestamp gives one directly.
- **Setting the audio mode in the engine:** Telecom does it for a self-managed call; two owners would fight.
- **The engine in `:service`:** TRD §3 puts audio in `:core:media`; the service only starts it.
- **Keeping deletions by message id:** see spec question 10.

## Questions for the owner

1. **The core's refusals.** When the core won't place a call (blocked, already on a call, not one to one, not
   connected), it sends English error text today. Add a typed "call refused" event to the second fork pull request,
   so ZapFast shows its own snackbar and never the core's text? Recommendation: yes; matching the core's words in
   the bridge would break quietly if they change.
2. **Silenced unknown callers.** The spec assumed their calls ring on the phone only. The core keeps no copy of your
   Calls privacy setting and WhatsApp's offer doesn't say a caller is silenced, and the hands-on rule allows only the
   test contact, who is saved, so this can't be checked. Recommendation: build nothing special and record it as a
   limit: if WhatsApp ever sends a silenced caller's call to this device, it rings here.
3. **Two notes at once on the call screen** (say you're muted and their audio drops). Recommendation: the newest note
   shows, and when it goes the one still standing shows again.
4. **The PRD and TRD corrections the spec left to this plan** (F-CAL-8's "answered elsewhere", TRD §7.10's
   full-screen check, audio functions and service start). Recommendation: I make them in the build's data pull
   request, as listed under "Document edits"; DESIGN §11's lines go in part 2's `DESIGN:` pull request.
5. **EGM review of this plan:** run it here before you agree the plan (stage 9, installed for this session only)?
   Recommendation: yes.

## Decided while building

None.

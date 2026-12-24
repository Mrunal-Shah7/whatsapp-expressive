# Plan: voice calls

**Status:** Agreed (owner, 2026-12-24)
**Triage:** [TR-068](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/calls-bridge`, then
`feature/calls-data`, from `main`; part 2 on `feature/calls-screens` (see "Two parts")
**EGM review:** plan 2026-12-24: 4 blocker, 53 major, 35 nit; 90 fixed, 0 contested, 2 escalated, 0 declined

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

### Two parts

Like items 13 to 21, this plan holds only what the UI overhaul does not touch (CLAUDE.md, the cycle, rule 10).

- **Part 1, this plan:** the two fork pull requests, the bridge's call commands, events and audio functions, the
  log scrubber, the model types, the call rules (placing, ending, hold, notes, quick replies, phone-only calls, routes,
  echo flags, loudness), the Calls list's data with its deletions and the badge, the missed-call rules, the audio
  engine, the Telecom adapter, the call service class, the notification builders, the poster and the channels'
  definitions, and the strings they use. Nothing in part 1 registers a service, creates a channel, posts a
  notification, registers with Telecom, starts a collector or changes a manifest, so nothing new shows and nothing
  rings.
- **Part 2:** the call screen, the ringing screen and its activity, the Audio sheet, the return bar, the Calls tab,
  New call, the full-screen card, the which-app sheet, the call buttons in the conversation and contact info,
  starting the rules and the service, the channels, the manifest, the `DESIGN:` pull request for DESIGN §11, the
  screenshots and the hands-on runs. "Part 2" lists what it will hold; it goes back to the owner before it is built.
- **When:** part 2 is written once the overhaul is done and items 14, 16 and 21's part 2 have merged. Building either
  part starts after that, in the owner's own Claude Code session; nothing is built in this environment (owner,
  2026-12-22).

**Words used here.** A **frame** is 960 samples of 16 kHz mono 16-bit sound, 60 ms (the core's `FRAME_SAMPLES`);
Android's "frame" (one sample per channel) is written "sample". **This phone** is the phone ZapFast runs on; **the
primary phone** is the owner's main phone with WhatsApp. `calls.rs` is `core/zapfast/src/calls.rs`; `worker/calls.rs`
is `core/zapfast/src/backend/worker/calls.rs`; other fork paths are from `core/zapfast/src/`.

### What part 1 needs from earlier items

- **Item 13's part 1** (plan PR 58, agreed): `:core:data` depends on `:core:media` (028 plan, "Modules"). So nothing
  in `:core:media` may use a `:core:data` type; shared call types live in `:core:model`.
- **Item 14's part 1** (plan PR 59, agreed): `AppSound` and `SoundOwner` (a call claims the sound), `VoicePlayer` and
  `VoiceRecorder`, and `EarpieceRouter` (its proximity half moves to a shared class, "Shared with item 14").
- **Item 15's part 1** (plan PR 60, agreed): `KnownChat` (`locked`) and `CoreBridge.known`, for locked chats.
- **Item 16's part 1** (plan PR 76, agreed): `:core:notifications` with its Hilt setup (it depends on `:core:data`),
  the live-only rule and `FailedSends` (a failed quick reply posts "Message not sent" with no new code), and its
  open-a-chat intent extras on `MainActivity`. `AppForeground` and `VisibleChat` already exist in `:core:data`.
- **Item 21's part 1** (plan PR 89, agreed): `AvatarRepository.photos`, the F-CON-1 name rule and first names
  (`data/Names.kt`), and `ContactRepository` for part 2's New call. Blocked people come from `CoreBridge.blocked`.
- **Spec 018's sending:** `ComposerRepository.send(chat, text, quoteId = null, card = null)`, as item 16's Reply
  uses it.
- **Item 23** (change 038, spec not yet merged): app lock and Locked chats. This plan's part 2 implements the full
  `UnlockGate`, using item 23's app lock when that has been built.

### What the fork already does (the fork's `android-core` at f3e6f0b)

Checked for the spec's "Core behaviour checked" and for this plan:

- **Placing:** `Command::StartCall { chat, video, generation, cancel }` (`backend.rs` 559) runs `start_call`
  (`worker/calls.rs` 227). A group chat goes to `start_group_call` (with group calls off, `not_placed()` with no
  error, 234-244). For a person it refuses a blocked contact, a call already up and no connection, each with
  `CallUpdate::not_placed()` (phase `Failed`, outcome `Failed`, `calls.rs` 255); the blocked and not-connected
  refusals also send `Event::Error` with English text ("Unblock this contact to call them.", "ZapFast is not
  connected to WhatsApp"), and the busy one sends none. An `Err` from placing sends "The call could not be started:
  {error}" (305-311). Then `emit_call_devices` lists the devices (272, its `DeviceList` also used for the camera) and
  `Call::place` opens them (`calls.rs` 1971, 2004). The `cancel` flag is read once, right after `Call::place`
  returns (`worker/calls.rs` 283-292).
- **Generations:** one counter, `calls::next_generation()` (`calls.rs` 1705-1711), numbers every call: the desktop
  window takes one before `StartCall` (`app/calls.rs` 389), and `Call::ringing` takes one for an incoming call
  (`calls.rs` 2080). So placed and incoming calls never share a number if the app also takes them from it.
- **Audio:** `AudioInput::spawn` and `AudioOutput::spawn` (`call_audio.rs` 575, 894) hand the engine a
  `Receiver<Vec<i16>>` and a `Sender<Vec<i16>>` of frames (`RATE`, `FRAME_SAMPLES`, 34-36). Behind them, cpal devices
  open through fastframe-audio, and `echo::Canceller` (`call_audio/echo.rs` 251-357) drains the far end that the
  speaker's `Tap` (an f32 `Monitor`, 68-123) records, calls `Chain::render`, and runs `Chain::capture(chunk,
  hint_ms)` (`call_audio/chain.rs` 302) per 10 ms chunk with a hint from the device clocks' latency.
  `ChainSettings { aec3, noise_suppression, gain_control }` (chain.rs 33) sets the stages; `aec3` is a config, and
  `Chain::new` always builds the echo canceller (237-276); the high-pass filter is always on. They are spawned at
  `place` (`calls.rs` 2004), `join_link` (2140), `place_group` (2237) and `answer` (2664).
- **Devices:** `emit_call_devices` (`worker/calls.rs` 124) and `reconcile_call` (935) list and re-check devices;
  `unavailable` (`call_audio.rs` 299) refuses a call with no microphone or speaker.
- **Ringing:** `call_signaling` (`worker/calls.rs` 747): a group offer with group calls off goes to
  `ring_on_phone_only` (845), which keeps the call in `phone_only_calls` (at most `MAX_PHONE_ONLY_CALLS`, 4; the
  oldest is dropped with no event, 862-865, 1009-1011), sends nothing and emits `Event::PhoneOnlyCall`; its end comes
  as another `PhoneOnlyCall`, not live, from `phone_only_changed` (875-883). Phone-only calls never lapse on their own.
  A second offer while busy gets a real `<reject>` (780-799); a 1:1 offer rings (`Call::ringing`, `Event::Call`).
  `GROUP_CALLS_ENABLED` is `true` today (`calls.rs` 1622), so group offers ring here in today's core build.
  `rings_in(chat, group)` is the core's mute-and-block check for whether a chat's call may ring.
- **The call update** (`CallUpdate`, `calls.rs` 161): `generation`, `chat`, `direction`, `video`, `phase`, `started`
  (an `Instant`), `muted`, `video_requested`, `outcome`, `peer_audio` (`Silent(reason)`: audio arrives and does not
  become sound; `Stalled`: none arrives, 152-157), `group`. The spec's AC-4 labels these two the other way round in
  its brackets; this plan goes by the spec's words ("Document edits"): `Stalled` shows "No sound is arriving from
  {first name}", `Silent` shows "{first name}'s audio isn't getting through".
- **Answering:** an `Err` while answering abandons the call (an update with outcome `Failed`) and also sends "The call
  could not be answered: {error}" (`worker/calls.rs` 504-510).
- **Held back during privacy recovery:** `Worker::emit` drops `Event::Call`, `Event::PhoneOnlyCall` and
  `Event::CallDevices` until the archive's locks are known (`backend/worker.rs` 2142-2177), and replays only the
  current call afterwards. A refused call's `not_placed()` in that window is lost.
- **The call log:** `LoadCallLog` answers `Event::CallLog(Vec<Message>)`, newest first, at most 500; each message's
  `Content::Call { video, status, duration, group, participants }` (`model.rs` 927) and `from_me` say the rest.
  New entries arrive as `Messages`; `retire_local_call_twins` (`worker/calls.rs` 1112) removes ZapFast's own entry
  when the primary phone's copy arrives within `CALL_ENTRY_WINDOW` (120 s), which reaches the app as a removal.
- **Silenced callers:** the core keeps no Calls privacy setting between reads (fetched on demand,
  `backend/worker.rs` 757-821) and offers carry no silenced mark, so it cannot tell a silenced caller's offer from
  another (plan question 2).
- **Logs:** `[CALL]` lines carry `call_id=` at info level; `logging.rs`'s `scrubbed`
  (`rust/zapfast-ffi/src/logging.rs` 50) masks JIDs and runs of seven or more digits only.
- **The bridge today** maps none of the call commands or events (`map.rs` 162-173, 515-519). `map::command` is a free
  function, and `ZapCore::send` (`core.rs` 85-91) forwards every result after `debug_assert!(map::exposed(…))`.
  The constructor is `ZapCore::start`, whose `spawn` sets the keyring store and starts the backend (`core.rs` 130-175);
  a `ZapCore` can start again in the same process after `shutdown`. `FfiContent::Call { video, missed, length }`
  (`api.rs` 419) keeps the conversation's call rows, and this plan leaves it as it is.

### Fork requirement

Two fork pull requests on `Mrunal-Shah7/zapfast`, branch `android-core`, made by the owner from their computer
(CLAUDE.md). This repository moves its submodule pointer once, in the bridge pull request, after both have merged.
Desktop behaviour stays unchanged: every change is behind `#[cfg(not(feature = "desktop"))]` or a switch the desktop
never sets.

**Fork pull request 1, the audio seam (any time).** Touches `call_audio.rs`, `call_audio/seam.rs` (new),
`call_audio/echo.rs`, `call_audio/chain.rs` and `worker/calls.rs`'s device functions only.

1. **`call_audio/seam.rs`:** `pub struct CallAudioSeam`, made with `pub fn install() -> Arc<CallAudioSeam>`, which
   returns the one already installed if there is one (`OnceLock::get_or_init`), and read with
   `installed() -> Option<Arc<CallAudioSeam>>`. It owns one processing thread (`zapfast-call-audio`) and three bounded
   queues of four frames. The app-facing methods only copy a frame in or out and never wait (a full queue drops the
   oldest frame; the TRD §5 1 ms rule holds):
   - `push_mic(frame: &[i16])`: queues the frame (padded with zeros if short, cut if long).
   - `pull_speaker() -> Vec<i16>`: the next ready frame, or 960 zeros. One `Vec` per call is the only allocation.
   - `played(frame: &[i16], delay_ms: u32)`: queues what the app just played and keeps `delay_ms` in an atomic.
   - `set_effects(phone_echo: bool, phone_noise: bool, phone_gain: bool)`: true means the phone's own stage is on, so
     the core's same stage is off. Stored in an atomic; the processing thread rebuilds its chain between chunks.
     Before the first call all three are false, so the core's chain runs in full.
   The processing thread, while a call is registered: writes each played frame into a seam-made `FarEnd` tap
   (configured at `RATE`, one channel, samples scaled by 1/32768 to f32); runs `echo::Canceller` on each microphone
   frame per 10 ms chunk with `delay_ms` as the hint in place of the device-clock latency; sends the result into the
   call's microphone channel (`try_send`, dropped when full); and moves the call's speaker frames to the ready queue.
   With no call registered it drops microphone and played frames.
2. **`call_audio/echo.rs`:** `Canceller` takes its hint from a source the caller gives (the device clocks, as now, or
   the seam's `delay_ms`); the desktop passes the device clocks.
3. **`call_audio/chain.rs`:** `ChainSettings` gains `echo_canceller: bool` (default true); `capture` skips the echo
   canceller's block processor when it is false. Noise suppression and gain control already switch on their settings.
4. **`call_audio.rs`:** `AudioInput::spawn` and `AudioOutput::spawn` gain a seam branch: when `seam::installed()` is
   some, they hand the engine the same channel types, register them with the seam as the current call's, and open no
   device. Dropping the `AudioInput` and `AudioOutput` (as the call ends) unregisters them. `microphones()` and
   `speakers()` answer empty and `unavailable()` answers `None`.
5. **`worker/calls.rs`:** with a seam installed, `emit_call_devices` returns an empty `DeviceList` without listing or
   emitting, and `reconcile_call` skips its device part (no lost-device check).
6. **Tests in the fork** (`--no-default-features --features core`): `seam_frames_reach_the_engine_and_back`,
   `seam_pads_and_cuts_frames`, `seam_drops_frames_with_no_call`, `seam_methods_never_wait_on_a_full_queue`,
   `seam_install_twice_keeps_the_first`, `seam_opens_no_device_when_placing_ringing_or_reconciling` (a fake device
   layer that fails on open), `muted_frames_reach_the_peer_as_silence_through_the_seam`,
   `seam_far_end_feeds_the_canceller` (a played tone is cancelled from a microphone frame carrying its echo),
   `seam_effects_turn_stages_off` (each flag, the high-pass kept), `seam_unregisters_when_the_call_ends`; the
   existing call audio tests under `--features desktop`, unchanged.
7. **Checks:** `cargo clippy` and `cargo test` for both feature sets, as the fork's CI does.

**Fork pull request 2, calls that ring on the phone only (rebased on any fork change from items 13 to 24 that merges
before it).** Touches `backend.rs`, `backend/worker.rs`'s command dispatch, `worker/calls.rs` and `calls.rs`.

1. **`backend.rs`:** `Command::SetCallRinging(bool)`, documented as "whether incoming calls ring on this device;
   off, every offer takes the phone-only path", default on; and, in the core build only,
   `Event::CallRefused { generation: u64, refusal: CallRefusal }` with `CallRefusal { Blocked, Busy, NotOneToOne,
   NotConnected, Failed }`.
2. **`calls.rs`:** `GROUP_CALLS_ENABLED` becomes `cfg!(feature = "desktop")`; new
   `VIDEO_CALLS_RING_HERE: bool = cfg!(feature = "desktop")` and
   `BUSY_RINGS_ON_PHONE_ONLY: bool = cfg!(not(feature = "desktop"))`.
3. **`worker/calls.rs`, ringing:** `call_signaling` sends an offer to `ring_on_phone_only` when the device does not
   ring (`SetCallRinging(false)`), when it is a group offer with group calls off (as now), when it is a 1:1 video offer
   and `VIDEO_CALLS_RING_HERE` is off, and when a call is up and `BUSY_RINGS_ON_PHONE_ONLY` is on (in place of the
   `<reject>`; the desktop keeps the reject). `ring_on_phone_only` takes the offer's `group` flag, checks
   `rings_in(&chat, group)`, and logs "rings on the phone only" with a reason word (`ringing_off`, `group`, `video`,
   `busy`) and no id.
4. **`worker/calls.rs`, refusals (core build only):** `start_call` sends `Event::CallRefused` with the generation
   before its `not_placed()`: `Blocked`, `Busy`, `NotConnected`, `NotOneToOne` (a group chat with group calls off),
   and `Failed` on the `Err` arm; it sends none of its `Event::Error`s. `answer_call`'s `Err` arm sends no
   `Event::Error`; its `Failed` update already ends the call. `CallRefused` is not on the list `emit` holds back
   during privacy recovery. The desktop build keeps today's errors and has no `CallRefused`.
5. **Tests in the fork:** `ringing_off_sends_offers_to_the_phone`, `a_video_offer_rings_on_the_phone_only_in_core`,
   `a_second_offer_rings_on_the_phone_only_in_core_and_is_refused_on_desktop`,
   `group_offers_ring_on_the_phone_only_in_core`, `a_phone_only_offer_takes_no_call_slot_and_sends_nothing`,
   `a_phone_only_call_is_logged_as_it_ends_with_a_phone_only_event`, `each_refusal_is_typed_with_its_generation`,
   `refusals_are_sent_during_privacy_recovery`, `the_desktop_keeps_its_error_texts`.
6. **Checks:** as pull request 1.

### Bridge contract (`rust/zapfast-ffi/src/`)

- **`api.rs`:**
  - `FfiCommand::StartCall { chat: String, generation: u64 }`, `CancelCall { generation: u64 }`, `AnswerCall`,
    `DeclineCall`, `HangupCall`, `SetCallMuted { muted: bool }`, `LoadCallLog`, `SetCallRinging { rings: bool }`;
  - `FfiEvent::Call { call: FfiCall }`, `FfiEvent::PhoneOnlyCall { call: FfiCall }`, `FfiEvent::CallLog { entries:
    Vec<FfiCallEntry> }`, `FfiEvent::CallRefused { generation: u64, refusal: FfiCallRefusal }`;
  - `FfiCall { generation: u64, chat: String, incoming: bool, video: bool, group: bool, phase: FfiCallPhase,
    active_since_ms: Option<i64>, muted: bool, video_requested: bool, outcome: Option<FfiCallOutcome>, peer_audio:
    Option<FfiPeerAudio> }`; `active_since_ms` is `None` until `started` is set (before the call is active);
    `FfiCallPhase` mirrors `CallPhase`'s nine values; `FfiCallOutcome` mirrors `CallStatus`'s nine;
    `FfiPeerAudio { Silent, Stalled }` (the silence reason is not passed); `FfiCallRefusal` mirrors `CallRefusal`;
  - `FfiCallEntry { chat: String, id: String, incoming: bool, video: bool, group: bool, outcome: FfiCallOutcome,
    time_ms: i64, duration_secs: u64 }`;
  - the `Debug` arms print the variant, the phase and the outcome only; `FfiCall` and `FfiCallEntry` have hand-written
    `Debug`s that print neither the chat nor the id.
- **`core.rs`:** `ZapCore` gains `call_cancels: Mutex<HashMap<u64, Arc<AtomicBool>>>` (at most 4, the oldest
  dropped). `send` handles two commands before `map::command`: `StartCall` makes a flag, keeps it and sends
  `Command::StartCall { video: false, cancel, .. }`; `CancelCall` sets the flag for that generation and forgets it (an
  unknown generation does nothing) and sends nothing. `spawn` calls `seam::install()` before `Backend::spawn`.
- **`map.rs`:**
  - `command()`: the other call commands map one to one and are listed in `exposed()`. `JoinCallLink`,
    `SetCallCamera`, `SetCallMicrophone`, `SetCallSpeaker`, `SetCallCameraDevice` and `RefreshCallDevices` stay
    unmapped.
  - `event()`: `Call` and `PhoneOnlyCall` map through one `call()` function; `active_since_ms` is the wall clock now
    minus `started.elapsed()`; `group` is `update.group.is_some()`. `CallLog` maps each message with
    `Content::Call` to `FfiCallEntry` (`incoming` is `!from_me`, `time_ms` the message's timestamp in milliseconds)
    and skips any other content. `CallRefused` maps one to one. `CallDevices` and `CallVideo` stay dropped.
- **`audio.rs`** (new; TRD §3 names it for the call audio functions): `ZapCore` exports
  `call_next_generation() -> u64` (the core's `calls::next_generation()`), `call_push_mic(frame: Vec<u8>)`,
  `call_pull_speaker() -> Vec<u8>`, `call_speaker_played(frame: Vec<u8>, delay_ms: u32)` and
  `call_set_effects(phone_echo: bool, phone_noise: bool, phone_gain: bool)`, each passing to the installed seam.
  Frames cross as little-endian bytes (`Vec<u8>` is a Kotlin `ByteArray`; `Vec<i16>` would be a boxed `List<Short>`).
  `lib.rs` gains `mod audio;`.
- **`logging.rs`:** `scrubbed` also masks the value after `call_id=` and any run of 20 or more hexadecimal characters
  as `<id>`.
- **Tests (`tests.rs`):** `call_commands_map`, `cancel_call_sets_the_flag_for_its_generation_only`,
  `cancel_call_sends_nothing`, `call_update_maps_every_phase_and_outcome`, `call_active_since_is_wall_clock_or_none`,
  `phone_only_call_maps_with_group`, `call_log_maps_entries_and_skips_other_content`, `call_refusal_maps`,
  `next_generation_comes_from_the_core`, `audio_frames_pass_both_ways_as_little_endian_with_delay`,
  `muted_frames_reach_the_core_as_silence`, `debug_hides_call_ids_and_chats`, `scrubber_masks_call_ids`,
  `restart_keeps_one_seam`, and `the_core_answers_load_call_log` (item 15's core-running harness: a fresh archive
  answers an empty log).

### Modules

- **`:core:model`:** the call types, and the route and effect types the engine and the rules share.
- **`:core:bridge`:** the flows, the commands and `CallAudioPort`.
- **`:core:data`:** the rules with no Android call or audio classes, under `data/calls/`, and the quick replies'
  strings.
- **`:core:media`:** the audio engine, `EchoRule` and the shared proximity lock, under `media/call/` and
  `media/voice/`.
- **`:core:notifications`:** the call notifications, the poster and the channel definitions, under `notify/calls/`.
- **`:service`:** `CallService`, `TelecomCalls`, `CallRinging` and `ServiceCallIntents` (TRD §3 puts `CallService`
  here). `service/build.gradle.kts` gains `core:media` and `androidx.core:core-telecom` (item 16 already adds
  `core:notifications`).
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
| `rust/zapfast-ffi/src/api.rs`, `core.rs`, `map.rs`, `audio.rs` (new), `logging.rs`, `lib.rs`, `tests.rs` | "Bridge contract" |
| `model/Calls.kt`, `model/CallAudio.kt` | new: "Model" |
| `bridge/CoreBridge.kt` | edited: `val callUpdates: SharedFlow<LiveCall>`, `val phoneOnly: SharedFlow<LiveCall>`, `val callLog: SharedFlow<List<CallEntry>>`, `val callRefusals: SharedFlow<CallRefusalEvent>`, `val callAudio: CallAudioPort`, `fun nextCallGeneration(): Long` |
| `bridge/CallAudioPort.kt` | new: `interface CallAudioPort { fun pushMic(frame: ShortArray); fun pullSpeaker(): ShortArray; fun played(frame: ShortArray, delayMs: Int); fun setEffects(effects: Effects) }` |
| `bridge/RealCoreBridge.kt`, `bridge/CallMappers.kt` (new) | edited and new: the `onEvent` arms into four `MutableSharedFlow`s with `extraBufferCapacity = CONVERSATION_BUFFER` and `SUSPEND`; the port over the audio exports, packing `ShortArray` to little-endian bytes and back; `u64` generations as `Long` (they stay far below 2⁶³) |
| `testing/FakeCoreBridge.kt`, `testing/FakeCallAudioPort.kt` (new) | edited and new: `emitCall(…)`, `emitPhoneOnly(…)`, `emitCallLog(…)`, `emitRefusal(…)`; `callLogAnswer: List<CallEntry>` answered on `LoadCallLog`; a generation counter; the port records pushed and played frames and serves queued ones |
| `data/calls/CallRepository.kt` | new: "The live call" |
| `data/calls/CallNotes.kt`, `CallEnds.kt`, `CallHold.kt` | new: "Notes", "Ends", "Hold" |
| `data/calls/QuickReplies.kt`, `UnlockGate.kt`, `KeyguardUnlockGate.kt` | new: "Quick replies" |
| `data/calls/PhoneOnlyCalls.kt` | new: "Calls that ring on the phone only" |
| `data/calls/CallLogRepository.kt`, `CallDeletions.kt`, `CallTimes.kt` | new: "The Calls list" |
| `data/calls/MissedCalls.kt`, `CallsSeen.kt`, `CallsLifecycle.kt` | new: "Missed calls and the badge", "Unlink and link" |
| `data/calls/CallRoutes.kt` | new: "Routes" |
| `data/calls/CallsModule.kt` | new: Hilt bindings: `CallRepository` → `DefaultCallRepository`, `CallLogRepository` → `DefaultCallLogRepository`, `UnlockGate` → `KeyguardUnlockGate`; the two DataStores |
| `android/core/data/src/main/res/values/strings.xml` | edited: the quick replies ("Words") |
| `data/voice/AppSound.kt` (item 14) | edited: `SoundOwner.Call`, `release(owner)`; "Shared with item 14" |
| `data/voice/VoicePlayer.kt`, `VoiceRecorder.kt` (item 14) | edited: pause on a `Call` claim; `play` and `start` refuse while the owner is `Call` |
| `media/voice/ProximityLock.kt` (new), `media/voice/EarpieceRouter.kt` (item 14) | new and edited: "Shared with item 14" |
| `media/call/CallAudioEngine.kt`, `media/call/AudioIo.kt`, `media/call/Loudness.kt`, `media/call/EchoRule.kt` | new: "The audio engine", "Echo flags" |
| `media/MediaModule.kt` | edited: binds `CallAudioEngine`, `AudioIo` and `ProximityLock`; `EchoRule` with an empty `EchoOverrides` |
| `notify/calls/CallChannels.kt`, `CallNotifications.kt`, `CallIntents.kt`, `CallPoster.kt` | new: "Notifications" |
| `android/core/notifications/src/main/res/values/strings.xml` | edited: every notification string in "Words" |
| `service/calls/TelecomCalls.kt`, `CallService.kt`, `CallRinging.kt`, `ServiceCallIntents.kt`, `CallsServiceModule.kt` | new: "Telecom and the service" (not registered or started) |
| `android/gradle/libs.versions.toml`, `android/service/build.gradle.kts` | edited: `androidx-core-telecom`, the latest stable release at build time, recorded in `build.md`; "Modules" |
| `docs/system-review/04-media-voice-and-expressions.md`, `06-calls.md`, `08-notifications-and-system.md`, `09-settings-privacy-and-security.md`, `10-platform.md` | edited: the new files, the fork change, the planned-changes rows |
| `PRD.md`, `TRD.md`, `docs/changes/040-voice-calls/spec.md` | edited: "Document edits" |
| `CLAUDE.md` | edited: the test counts |
| `docs/changes/040-voice-calls/build.md`, `docs/handover.md`, `docs/triage.md` | new and edited, as every build does |

Migrations: none. Two new DataStore files (`call_deletions.pb`, `calls_seen.pb`) start empty.

### Model (`model/Calls.kt`, `model/CallAudio.kt`)

- `enum class CallPhase { Placing, Dialing, Ringing, Incoming, Connecting, Accepted, Active, Ended, Failed }`, the
  core's nine values. `isLive` is every phase but `Ended` and `Failed`; `isAnswered` is `Accepted` and `Active`.
- `enum class CallOutcome { Answered, AnsweredElsewhere, Missed, Declined, DeclinedElsewhere, Busy, Failed, NoAnswer,
  ConnectionLost }`.
- `enum class PeerAudio { Silent, Stalled }`; `enum class CallRefusal { Blocked, Busy, NotOneToOne, NotConnected,
  Failed }`; `data class CallRefusalEvent(generation: Long, refusal: CallRefusal)`.
- `data class LiveCall(generation: Long, chat: ChatId, incoming: Boolean, video: Boolean, group: Boolean, phase:
  CallPhase, activeSinceMs: Long?, muted: Boolean, videoRequested: Boolean, outcome: CallOutcome?, peerAudio:
  PeerAudio?)`.
- `data class CallEntry(chat: ChatId, id: String, incoming: Boolean, video: Boolean, group: Boolean, outcome:
  CallOutcome, timeMs: Long, durationSecs: Long)`.
- `CallAudio.kt`: `enum class RouteKind { Earpiece, Speaker, Bluetooth, Wired }`; `data class CallRoute(kind:
  RouteKind, name: String?)`; `data class PlatformEffects(echo: Boolean, noise: Boolean, gain: Boolean)` (each true
  when the phone's stage is attached and enabled on the capture session); `data class Effects(phoneEcho: Boolean,
  phoneNoise: Boolean, phoneGain: Boolean)` (true: the phone's stage runs, the core's is off).
- Every `toString` hides the chat and the id (F-SEC-8, AC-28).

### The live call (`CallRepository`)

`interface CallRepository`, `DefaultCallRepository(bridge, names, avatars, sound, @ApplicationScope scope, clock)`,
`@Singleton`, on the main dispatcher. It collects `bridge.callUpdates` and `bridge.callRefusals` from construction
(part 2 constructs it at start-up).

- **`val session: StateFlow<CallSession?>`:** `CallSession(call: LiveCall, who: CallWho, held: Boolean, note:
  CallNote?, end: CallEnd?)`; `CallWho(name: String, firstName: String, photo: AvatarPhoto?, locked: Boolean)`, from
  item 21's names and photos, or `locked = true` with no name or photo when `bridge.known` has the chat with
  `locked` (spec "Calls from locked chats"); a chat not in `known`, or `known` still `null`, is not locked. `null`
  when no call is up and the end display is over.
- **`fun place(chat: ChatId): PlaceResult`** (`sealed interface PlaceResult { NoButton; CallUp; NotConnected;
  Blocked(firstName); Placed }`): checks in order and sends nothing unless placed: `NoButton` (the id is not a person:
  it does not end `@s.whatsapp.net` or `@lid`, as the core's `ChatKind::from_id`; or it is one of `bridge.ownIds`),
  `CallUp` (a session is live), `NotConnected` (`connectionStatus(…)` is not `Connected`), `Blocked(firstName)` (in
  `bridge.blocked`), else `Placed`: a generation from `bridge.nextCallGeneration()`, a session at once with phase
  `Placing`, `AppSound.claim(SoundOwner.Call)`, and `StartCall`. A second `place` within the same session answers
  `CallUp`, so two taps place one call (AC-3). The microphone check is part 2's, before `place`.
- **`val placeErrors: SharedFlow<PlaceResult>`:** a refusal for the session's generation is sent here for part 2's
  snackbar: `Blocked` → `Blocked(firstName)`, `Busy` → `CallUp`, `NotConnected` → `NotConnected`, `NotOneToOne` →
  `NoButton`; the session is cleared at once with no end words, and the `Failed` update that follows for the same
  generation is ignored. `Failed` is not sent here: the session shows `CouldNotConnect`.
- **`fun end()`:** before the session is answered or `Dialing`, sends `CancelCall(generation)` and then `HangupCall`
  (the core reads the cancel flag only once, and `HangupCall` does nothing with no call), and clears the session at
  once with no end words (spec "End before it connects"); every later update for that generation is ignored. After,
  `HangupCall`; the session shows its end.
- **`fun answer()`, `fun decline()`:** each sends once per ringing session; the first of the two wins and the other
  does nothing (AC-11). `answer` claims the sound.
- **`fun setMuted(muted: Boolean)`:** while held, it changes only the kept value (see "Hold"); otherwise sends
  `SetCallMuted`; the session follows the core's `muted`.
- **`fun hold()`, `fun resume()`:** "Hold".
- **`fun callScreenShown(shown: Boolean)`:** part 2 says whether the call screen is open ("Ends").
- **Updates:** an update whose generation is not the session's is ignored, except a new `Incoming` call, which
  replaces an end on display (spec "Rules and edge cases"); a new `Incoming` while a call is live does not arrive (the
  core sends it to the phone only). Generations are the core's single counter, so placed and incoming never collide.
- **A call that never starts:** a session still `Placing` 15 seconds after `place` (the core sent nothing, as during
  privacy recovery) ends with `CouldNotConnect` and sends `CancelCall` and `HangupCall` (plan question 7).
- **Unlink and stop:** `bridge.state` reaching `Running(Unlinked)` or `Running(LoggedOut)` hangs up and clears the
  session at once, with no end words (AC-2). The core stopping while the session is live ends it with
  `ConnectionLost` if it was active, else clears it at once.
- **`val events: SharedFlow<CallEvent>`** for the service: `Started(session)`, `Answered`, `Ended(outcome)`, sent
  from every update, so no end is lost.

### Ends (`CallEnds.kt`)

`enum class CallEnd { CallEnded, NoAnswer, Busy, Declined, AnsweredElsewhere, DeclinedElsewhere, CouldNotConnect,
ConnectionLost }` from the outcome: `Answered` → `CallEnded`; `NoAnswer` and `Missed` → `NoAnswer`; `Failed` →
`CouldNotConnect`; `ConnectionLost` → `ConnectionLost` if the call was active, else `CouldNotConnect`; the rest by
name. A session in `Ended` or `Failed` shows its end for `END_SHOW_MS = 2_000`, then becomes `null`. These clear at
once with no end words, since the ringing screen only closes: an incoming call that ends before it is answered here
(`Missed`, `NoAnswer`, `Declined`), and `AnsweredElsewhere` and `DeclinedElsewhere` unless `callScreenShown(true)`.

### Notes (`CallNotes.kt`)

`sealed interface CallNote`: `Muted`, `NoSound(firstName)` (`Stalled`), `NotGettingThrough(firstName)` (`Silent`),
`WantsVideo(firstName)`. Only while the phase is `Active`. Several can stand at once; the newest to start shows, and
when it goes the newest still standing shows (plan question 3). While the call is held, `Muted` does not stand.

### Hold (`CallHold.kt`)

`HoldState(held: Boolean, keptMuted: Boolean)` with pure transitions, used by `CallRepository`:

- `hold()` (Telecom's `onSetInactive`): keeps the current mute, sends `SetCallMuted(true)` if not muted, sets
  `held`.
- `resume()` (`onSetActive`): sends `SetCallMuted(kept)` if it differs from the core's, clears `held`.
- `setMuted(m)` while held changes `kept` only; the core stays muted.
- A hold that outlives the call clears with it. The service watches `session.held` and tells the engine.

### Quick replies (`QuickReplies.kt`, `UnlockGate.kt`, `KeyguardUnlockGate.kt`)

- `interface UnlockGate { val locked: StateFlow<Boolean>; suspend fun unlock(): Boolean }`. Part 1's
  `KeyguardUnlockGate`: `locked` follows `KeyguardManager.isKeyguardLocked`; `unlock()` answers true only when not
  locked. Part 2 replaces the binding with one that asks with `requestDismissKeyguard` and item 23's app lock.
- `val presets: List<Int>` = `R.string.call_reply_1` to `call_reply_4` (in `:core:data`, "Words").
- `fun reply(chat: ChatId, generation: Long, text: String): Job`, launched in `@ApplicationScope` so the ringing
  screen closing does not cancel it. Blank does nothing. If `locked`, `unlock()` first, and false sends nothing.
  Then, while that generation is still ringing, `decline()` and wait (at most 10 seconds) for its end: the text is
  sent with `ComposerRepository.send(chat, text, null, null)` only on outcome `Declined`; any other end, or no end in
  time, sends nothing (spec "A decline that fails"). If that generation has already stopped ringing (the owner was
  typing in "Write your own"), it only sends the text.
- A failed send is spec 018's and item 16's `FailedSends`' (AC-12).

### Calls that ring on the phone only (`PhoneOnlyCalls.kt`)

- Collects `bridge.phoneOnly` (never `callUpdates`, so a phone-only call never rings here); keeps the live ones by
  generation; `val notices: StateFlow<List<PhoneOnlyNotice>>` with `PhoneOnlyNotice(generation, chat, who: CallWho,
  group: Boolean, video: Boolean)`. A notice goes when its call's update is no longer live, 120 seconds after it
  arrived (the core's `RING_LIMIT`; the core drops calls past four with no event), on unlink and when the core stops.
  A call that ends `Missed` while the core was connected is handed to `MissedCalls` as live.
- **`CallRinging.kt`** (in `:service`, part 2 starts it): sends `SetCallRinging(rings)` when the core starts, when
  ZapFast comes to the front, and on `NotificationManager.ACTION_NOTIFICATION_CHANNEL_BLOCK_STATE_CHANGED` and
  `ACTION_APP_BLOCK_STATE_CHANGED`. `rings` is true when notifications are on for ZapFast and the `incoming_calls`
  channel is missing or its importance is not `IMPORTANCE_NONE` (part 2 creates the channels before starting it).

### The Calls list (`CallLogRepository.kt`, `CallDeletions.kt`, `CallTimes.kt`)

- **`val rows: StateFlow<List<CallRow>?>`:** `null` until the first answer. Sends `LoadCallLog` when the core
  reaches `Running` and no answer has come, and again after any `ConversationEvent` that adds a message with call
  content, removes a message, clears a chat or removes a chat, throttled to one request per 500 ms with the trailing
  request kept. It runs from construction, with or without a collector (the badge needs it). The core's answer is
  filtered: no entry of a locked chat (`KnownChat.locked`), none matched by a deletion.
- **`CallRow(entry: CallEntry, who: CallWho, icon: CallIcon, missed: Boolean)`**, with `CallIcon { Received, Made,
  Missed }`:

  | Direction | Outcome | Icon | `missed` |
  |---|---|---|---|
  | incoming | `Missed`, `NoAnswer` | `Missed` | yes |
  | incoming | `Answered`, `Declined`, `AnsweredElsewhere`, `DeclinedElsewhere`, `Busy`, `Failed`, `ConnectionLost` | `Received` | no |
  | placed | any | `Made` | no |

- **Deletions:** `CallDeletions` keeps `(chat, incoming, timeMs)` triples in `call_deletions.pb` (a DataStore with a
  hand-written serializer: a count, then each triple; a corrupt file reads as empty). An entry is deleted when one
  triple has its chat and direction and a time within 120 s of its own. `delete(entry)` adds one; the newest 1,000
  are kept; `clear()` on unlink. Ids are never stored.
- **`CallTimes.kt`:** `callTime(timeMs, nowMs, zone): CallTime` (`Today(h, m)`, `Yesterday(h, m)`, `ThisWeek(day:
  DayOfWeek, h, m)` for two to six days ago, `ThisYear(date: LocalDate, h, m)`, `Earlier(date: LocalDate, h, m)`) and
  `callLength(seconds): CallLength` (`Seconds(n)` under 60, `Minutes(n)` rounded down under 3,600, `Hours(h, m)`);
  part 2 words them in the phone's 12- or 24-hour setting.

### Missed calls and the badge (`MissedCalls.kt`, `CallsSeen.kt`)

- **Live missed calls:** a session that ends `Missed` after ringing here, or a phone-only call that ends `Missed` while
  connected, adds to its chat's `MissedNotice(chat, who: CallWho, count, lastMs, video, group)`. A locked chat's
  (`who.locked`) has no actions; a group's has Message only (plan question 6). `fun callsOpened()` removes all;
  `VisibleChat` being that chat, `fun calledBack(chat)`, a call with that chat answered or placed, and unlink remove
  one.
- **The badge:** `CallsSeen` keeps `openedMs` and `linkedMs` in `calls_seen.pb` (two longs; corrupt reads as zero).
  `val badge: StateFlow<Int>` counts the rows with `missed` and `timeMs` after both; `callsOpened()` sets `openedMs`
  to now. Part 2 shows "99+" over 99.

### Unlink and link (`CallsLifecycle.kt`)

`CallsLifecycle(bridge, deletions, seen, missed, phoneOnly)` watches `bridge.state`'s link status: on a change to
`Unlinked` or `LoggedOut` it clears the deletions, the missed notices and the phone-only notices; on a change to
`Linked` it sets `CallsSeen.linkedMs` to now. Part 2 starts it with the others.

### Routes (`CallRoutes.kt`) and echo flags (`media/call/EchoRule.kt`)

- `fun routeControl(available: List<CallRoute>): RouteControl` is `Toggle` when the routes are exactly an earpiece
  and a speaker, `None` when there is one route or none, else `Sheet`. A blank Bluetooth name is `null`, which part 2
  words "Bluetooth".
- `class EchoRule(overrides: EchoOverrides)` with `fun effects(route: CallRoute?, platform: PlatformEffects):
  Effects`: `phoneEcho` is `platform.echo`, unless `overrides` holds this phone (`Build.MANUFACTURER`, `Build.MODEL`)
  with the route's kind, which forces it false; `phoneNoise` and `phoneGain` are `platform.noise` and
  `platform.gain`. A `null` route counts as `Earpiece`. `EchoOverrides` is a list of `(manufacturer, model,
  RouteKind)`, empty until AC-21's run finds the other side hears echo on a phone and route.

### Shared with item 14

- **`ProximityLock`** (`media/voice/`): `acquire()` takes a `PROXIMITY_SCREEN_OFF_WAKE_LOCK` once; `release()` lets it
  go with `RELEASE_FLAG_WAIT_FOR_NO_PROXIMITY`. `EarpieceRouter` uses it, unchanged in behaviour. Whichever of items
  14 and 25 is built first writes it; the other uses it.
- **`AppSound`:** `SoundOwner.Call` and `fun release(owner)` (does nothing unless `owner` holds the sound). On a
  `Call` claim the player pauses and the recorder pauses as `Interrupted` (item 14's AC-14), in place of item 14's
  stop for other owners; while the owner is `Call`, `play` returns false and `start` returns `null`. The call
  releases the sound when its session ends.

### The audio engine (`CallAudioEngine.kt`, `AudioIo.kt`, `Loudness.kt`)

`class CallAudioEngine(port: CallAudioPort, rule: EchoRule, io: AudioIo)` with `fun start(route:
StateFlow<CallRoute?>): Boolean`, `fun stop()`, `fun setHeld(held: Boolean)` and `val level: StateFlow<Float>`.
`AudioIo` wraps `AudioRecord`, `AudioTrack` and the effects so tests use a fake.

- **Capture thread** (`THREAD_PRIORITY_URGENT_AUDIO`): `AudioRecord(VOICE_COMMUNICATION, 16_000, CHANNEL_IN_MONO,
  ENCODING_PCM_16BIT)` with a buffer of the larger of four frames and `getMinBufferSize`; reads one frame at a time
  into `port.pushMic`. On the `AudioRecord`'s audio session id it attaches `AcousticEchoCanceler`, `NoiseSuppressor`
  and `AutomaticGainControl` where `isAvailable()`, enabled, and reports them as `PlatformEffects`.
- **Playback thread** (`THREAD_PRIORITY_URGENT_AUDIO`): `AudioTrack` with `USAGE_VOICE_COMMUNICATION`,
  `CONTENT_TYPE_SPEECH`, 16 kHz mono PCM 16-bit, `PERFORMANCE_MODE_LOW_LATENCY`, a buffer of three frames; each loop
  writes `port.pullSpeaker()` (blocking write), then, while `Effects.phoneEcho` is false, `port.played(frame,
  delayMs)`, where `delayMs` is the samples written minus `AudioTimestamp.framePosition`, divided by 16 (samples per
  ms at 16 kHz); 0 when `getTimestamp` returns false. Held, it still pulls and writes zeros.
- **Start and failure:** `start` answers false, and starts nothing, if either `AudioRecord` or `AudioTrack` does not
  reach its initialised state; the service then ends the call (plan question 7).
- **Effects:** on start and on each route change, `port.setEffects(rule.effects(route.value, platform))`.
- **Loudness:** each played frame's RMS (samples over 32768, 0 to 1) through a follower (each frame moves the level
  `1 − e^(−60/60)` of the way up when louder, `1 − e^(−60/300)` down when quieter) into `level`; part 2 scales the
  hero by `1 + 0.06 × level`.
- Nothing is recorded or kept: frames live only in the two loops' buffers.
- The audio mode is Telecom's (it sets communication mode for a self-managed call); the engine does not set it.

### Telecom and the service (`TelecomCalls.kt`, `CallService.kt`, `ServiceCallIntents.kt`)

- **`TelecomCalls(context, calls: CallRepository)`:** `CallsManager.registerAppWithTelecom(CAPABILITY_BASELINE)` once
  (part 2 calls it). For each session it calls `addCall(CallAttributesCompat(displayName = name or "Locked chat",
  address = Uri.fromParts("zapfast", "call", null), direction, CALL_TYPE_AUDIO_CALL, SUPPORTS_SET_INACTIVE))`; the
  number never goes to Telecom. Callbacks: `onAnswer` → `calls.answer()` (marking the call answered by Telecom),
  `onDisconnect` → `decline()` while ringing else `end()`, `onSetInactive` → `calls.hold()`, `onSetActive` →
  `calls.resume()`. Inside the scope: an incoming call answered in ZapFast (not by Telecom) calls
  `answer(CALL_TYPE_AUDIO_CALL)` when the phase reaches `Accepted`; a placed call calls `setActive()` when the phase
  reaches `Active`. The session's end calls `disconnect`:

  | End | `DisconnectCause` |
  |---|---|
  | the owner ended or cancelled it, or declined it here | `LOCAL` (`REJECTED` for a decline) |
  | `Answered` ended by the other side, `Declined` by the other side | `REMOTE` |
  | incoming `Missed`, `NoAnswer` | `MISSED` |
  | `Busy` | `BUSY` |
  | `AnsweredElsewhere` | `ANSWERED_ELSEWHERE` |
  | `DeclinedElsewhere` | `REJECTED` |
  | placed `NoAnswer` | `REMOTE` |
  | `Failed`, `ConnectionLost` | `ERROR` |

  "The owner ended it" is known from `end()` and `decline()`; otherwise the other side ended it. It maps
  `CallEndpointCompat` to `CallRoute` (`TYPE_EARPIECE`, `TYPE_SPEAKER`, `TYPE_BLUETOOTH`, `TYPE_WIRED_HEADSET`;
  `TYPE_STREAMING` as `Speaker`, `TYPE_UNKNOWN` as `Earpiece`) and exposes `currentRoute`, `availableRoutes` and
  `requestRoute(route)`.
- **`CallService`** (a plain `Service` with its own `CoroutineScope`, as `ConnectionService`, `@AndroidEntryPoint`):
  one notification id, `CALL_NOTIFICATION_ID = 7001`. An incoming session: `startForeground(ringing,
  FOREGROUND_SERVICE_TYPE_PHONE_CALL)`; at answer, `startForeground(ongoing, FOREGROUND_SERVICE_TYPE_PHONE_CALL or
  FOREGROUND_SERVICE_TYPE_MICROPHONE)` (a bitwise or) and `engine.start`. A placed session: `startForeground(ongoing,
  PHONE_CALL or MICROPHONE)` and `engine.start` at `Placing`. It re-posts the ongoing notification on each session
  change (timer, "Calling…", "On hold"), calls `engine.setHeld(session.held)`, holds `ProximityLock` while the route
  is the earpiece and the call is answered, ends the call when `engine.start` answers false, and stops itself and the
  engine when the session is `null`.
- **Starting it** (`CallService.start(context, session)`): `startForegroundService`; when that throws
  `ForegroundServiceStartNotAllowedException` for an incoming call, `CallPoster` posts the ringing notification
  itself with the same id, and the service starts at Answer, which comes from that notification's action.
- **`ServiceCallIntents`** implements `CallIntents` in part 1: answer, decline and hang up as `CallService` actions;
  `callBack(chat)` as a `CallService` action that places the call; `message(chat)` with item 16's open-a-chat extras;
  `openCalls()` and `openLockedChats()` as `MainActivity` launches with a `destination` extra (`calls`,
  `locked_chats`) that part 2 reads; `ringing(generation)` and `openCall()` open `MainActivity` until part 2 points
  them at `IncomingCallActivity` and the call screen.

### Notifications (`CallChannels.kt`, `CallNotifications.kt`, `CallIntents.kt`, `CallPoster.kt`)

- **Channels** (`CallChannels.create()`, called in part 2): `incoming_calls` ("Incoming calls", `IMPORTANCE_HIGH`,
  the default ringtone with `USAGE_NOTIFICATION_RINGTONE`, vibration, public on the lock screen); `ongoing_calls`
  ("Ongoing calls", `IMPORTANCE_LOW`, no sound, no badge); `missed_calls` ("Missed calls", `IMPORTANCE_DEFAULT`,
  badge on).
- **`CallIntents`** (interface): `fun ringing(generation: Long): PendingIntent`, `answer(): PendingIntent`,
  `decline(): PendingIntent`, `hangUp(): PendingIntent`, `openCall(): PendingIntent`, `callBack(chat: ChatId):
  PendingIntent`, `message(chat: ChatId): PendingIntent`, `openCalls(): PendingIntent`, `openLockedChats():
  PendingIntent`.
- **Builds** (`CallNotifications`): `ringing(session)`: `CallStyle.forIncomingCall(person, decline, answer)`,
  `setFullScreenIntent(ringing, true)`, category `CALL`, ongoing, on `incoming_calls`. `ongoing(session)`:
  `CallStyle.forOngoingCall(person, hangUp)`, on `ongoing_calls`; its text is "Calling…" before the call is answered,
  "On hold" while held, else "Ongoing voice call" with the chronometer from `activeSinceMs`. `phoneOnly(notice)`: on
  `ongoing_calls`, silent, no actions, the phone-only text for its kind (`call_phone_only_voice`,
  `call_phone_only_video`, `call_phone_only_group_voice`, `call_phone_only_group_video`). `missed(notice)`: on
  `missed_calls`, "Missed voice call", "Missed video call" or the count, `setWhen(lastMs)`, actions Call back and
  Message (Message only for a group), tap `openCalls()`; locked: "Missed call", "Locked chat", no actions, tap
  `openLockedChats()`. The `Person` is the name and photo, or "Locked chat" with the `lock` icon.
- **`CallPoster`** (`@Singleton`; part 2 starts it): posts and cancels with `NotificationManagerCompat`, after
  checking that notifications are on, outside item 16's poster, its 40-chat cap and its summary. Phone-only notices:
  tag `call_phone_only`, id = the generation's low 31 bits; posted when a notice appears, cancelled when it goes.
  Missed notices: tag `call_missed:` plus the chat id, id 7003; posted on each change, cancelled when one goes. The
  ringing fallback above: id 7001, no tag.

### Words

In `:core:notifications`' `strings.xml`: `call_channel_incoming`, `call_channel_ongoing`, `call_channel_missed`,
`call_incoming_voice` ("Incoming voice call"), `call_ongoing_voice` ("Ongoing voice call"), `call_calling`
("Calling…"), `call_on_hold` ("On hold"), `call_hang_up`, `call_answer`, `call_decline`, the four `call_phone_only_*`
texts (the spec's words), `call_missed_voice`, `call_missed_video`, `call_missed_count` (a plural, "%d missed calls"),
`call_missed_locked` ("Missed call"), `call_locked_chat` ("Locked chat"), `call_back` ("Call back"), `call_message`
("Message"). In `:core:data`'s: `call_reply_1` to `call_reply_4` (the spec's four quick replies). The screens' words
come with part 2, in `:feature:calls`.

### Logging

`CallRepository`, `PhoneOnlyCalls`, `QuickReplies` and `CallService` each log one line per action through the app's
logger (`ZapLog`, as item 16 does) with the kind, the phase or outcome and nothing else ("call: placed", "call: phase
Ringing", "call: ended NoAnswer", "call: phone only", "call: refused Blocked", "call: hold", "call: quick reply
sent"); no generation, id, chat, name, number, text or audio (F-SEC-8, AC-28).

### Order of work

For the owner's Claude Code session, at the time "When" gives.

1. **Fork pull request 1** (the audio seam), from the owner's computer; it can go in at any time.
2. **Fork pull request 2** (phone-only calls and refusals), rebased on the fork changes merged before it.
3. **`feature/calls-bridge`:** the submodule move, "Bridge contract" with its tests, `model/`, `CoreBridge`,
   `CallAudioPort`, `RealCoreBridge`, the fakes and their tests. Checks: the core build and the Rust checks; then
   `:core:model`, `:core:bridge` and `:core:testing`; then everything.
4. **`feature/calls-data`:** `data/calls/` with its tests; the item 14 edits ("Shared with item 14"); the engine and
   `EchoRule`; the notifications, the poster and the strings; `TelecomCalls`, `CallService`, `CallRinging` and
   `ServiceCallIntents`; the system reviews; the "Document edits". Still nothing registered, started or posted.
5. **Part 2:** written at the time "When" gives, agreed, then built.

### Risks

- **The seam is new code in the fork's call engine:** its tests pin frames both ways, the queues never waiting, mute,
  the canceller's reference, the effect flags and that no device opens; the desktop's own tests run unchanged.
  Riskiest step: 1.
- **Starting the call service from the background:** Android may refuse a foreground service started while ringing
  with ZapFast in the background. `CallPoster` then posts the ringing notification, and the service starts at Answer,
  which is a tap on a notification or a screen; part 2's hands-on run checks both on both phones.
- **A call notification with no service:** Android 14 and later may refuse a `CallStyle` notification from an app
  with no foreground service and no full-screen permission. `CallPoster` then posts the same notification without
  `CallStyle`, with Answer and Decline actions; part 2's hands-on run with full-screen off checks it.
- **The microphone in the background on Android 14:** the answer tap is the user's own act, which Android counts for
  the microphone type; part 2's hands-on run answers from the notification with ZapFast in the background (spec
  "Permissions").
- **Bluetooth names:** unverified whether Telecom gives endpoint names without the nearby-devices permission; where a
  phone gives none, the sheet says "Bluetooth" (`CallRoute.name` null).
- **Answering over a mobile call** may end the mobile call on one of the phones; part 2's AC-9 run on both phones
  fills `MobileCallWarning` (part 2's per-phone table of when to show "Answering ends your mobile call").
- **Echo:** the rule turns the core's canceller off where the phone's is attached; AC-21's run adds an
  `EchoOverrides` row where the other side hears echo.
- **Fork pull request 2's order:** it touches the files items 13 to 24's fork changes touch; it is rebased on theirs,
  and its tests run after the rebase.

### Proof

These are the criteria part 1 can show. AC-1, AC-7, AC-8, AC-10, AC-17, AC-20, AC-22, AC-27 and AC-29, and the
hands-on part of the rest, come with part 2. Tests that wait use `TestScope`'s virtual time and a fixed `Clock`.

| Criterion | Shown by |
|---|---|
| AC-2 (data) | `CallRepositoryTest`: each phase to its session; each outcome to its end and the 2-second end display; end before `Dialing` sends `CancelCall` then `HangupCall` and clears at once, later updates ignored; unlink hangs up and clears at once; the core stopping mid-call; the 15-second stuck-`Placing` end |
| AC-3 (data) | `CallRepositoryTest.placeChecks` (not a person by id, own id, call up, not connected, blocked, placed); `twoTapsPlaceOne`; `refusalsClearAndReport` (each of the five) |
| AC-4 (data) | `CallNotesTest` (each note, newest wins, the one still standing returns, only while active, no `Muted` while held) |
| AC-5 | `CallRepositoryTest.muteFollowsTheCore` |
| AC-6 (data) | `CallRoutesTest` (toggle, none, sheet, blank names); `TelecomCallsTest.endpointsMap`; `AppSoundTest.callPausesPlaybackAndRecording`, `releaseOnlyByTheOwner`; `VoicePlayerTest.noPlayDuringACall`; `VoiceRecorderTest.noStartDuringACall`; `ProximityLockTest`; item 14's `EarpieceRouterTest`, unchanged |
| AC-9 (data) | `CallHoldTest` (mute kept and restored, mute changed while held, hold cleared with the call); `CallServiceTest.heldPlaysSilence` |
| AC-11 (data) | `CallRepositoryTest.answerOnce`, `firstOfAnswerAndDeclineWins`, `callBackReplacesTheEnd`; `TelecomCallsTest` (callbacks, `answer` once, no loop, every disconnect cause) |
| AC-12 (data) | `QuickRepliesTest`: unlocked, locked, unlock refused, blank, sent only on `Declined`, nothing on a failed decline or none in 10 seconds, sent alone after the call stopped, not cancelled with the caller |
| AC-13 (data) | `CallRepositoryTest.unansweredIncomingGoesAtOnce`, `elsewhereWordsOnlyWithTheScreen` |
| AC-14, AC-15 (data) | `PhoneOnlyCallsTest` (notice per call, gone at its end, after 120 seconds, on unlink and stop; missed handed on; the live call unchanged); `CallRingingTest` (each trigger, missing channel); the fork tests of pull request 2 |
| AC-16 (data) | `CallRepositoryTest.lockedChatHasNoName`; `CallLogRepositoryTest.lockedLeftOut`; `MissedCallsTest.lockedHasNoActions`, `lockedNotCounted` |
| AC-18 (data) | `CallLogRepositoryTest` (first load at `Running`, reload on each trigger, throttled with the trailing request kept, with no collector, the icon table); `CallTimesTest` (each span, lengths 45 s, 12 min 40 s, 65 min) |
| AC-19 (data) | `CallDeletionsTest` (match by chat, direction and 120 s; the primary phone's copy stays deleted; kept across restart; corrupt file; cleared on unlink); `CallsLifecycleTest` |
| AC-21 (data) | `EchoRuleTest` (each flag, an override, a null route); `CallAudioEngineTest` with a fake `AudioIo` (frames both ways, held writes zeros, `played` only while `phoneEcho` is false, the delay with and without a timestamp, effects on a route change, `start` false on a failed init); `LoudnessTest` |
| AC-23 (data) | `MissedCallsTest` (live only, one per chat with the count, each removal, a group's Message only); `CallNotificationsTest` (Robolectric: channels, styles, texts, actions, the locked build); `CallPosterTest` (tags, ids, post and cancel, the ringing fallback, the plain fallback) |
| AC-24 | `MissedCallsTest.badge` (after opening and linking, cleared by opening, deleted not counted) |
| AC-25 | the bridge tests |
| AC-26 | the fork tests of both pull requests |
| AC-28 | `CallsLoggingTest` in `:core:model` (`toString`s); `debug_hides_call_ids_and_chats`; `scrubber_masks_call_ids` |
| (service) | `CallServiceTest` (Robolectric `ServiceController`: foreground types for each direction, the ongoing text, the engine started at answer or at `Placing`, a failed engine ends the call, stopped when the session is `null`) |

Commands: the core build and the Rust checks; then, module by module, compile, detekt and unit tests for
`:core:model`, `:core:bridge`, `:core:testing`, `:core:data`, `:core:media`, `:core:notifications` and `:service`;
then `spotlessCheck detekt lint test verifyRoborazziDebug`.

Hands-on: none in part 1; part 2 holds AC-27's runs.

### Part 2

Written at the time "When" gives. It will hold:
- **the screens:** the call screen, the ringing screen in `IncomingCallActivity` (show when locked, turn the screen
  on), the Audio sheet, the return bar in step 3b's slot, the Calls tab, New call, the full-screen card, and the call
  buttons in the conversation's top bar and contact info, after a `DESIGN:` pull request for DESIGN §11's lines;
- **the microphone request** (item 14's), the which-app sheet with item 16's store and once-rule, the full
  `UnlockGate`, and `ServiceCallIntents` pointed at the new screens;
- **starting** `CallRepository`, `CallLogRepository`, `PhoneOnlyCalls`, `MissedCalls`, `CallsLifecycle`,
  `CallPoster`, `CallRinging`, `TelecomCalls`' registration and `CallChannels.create()` from `ZapFastApplication`;
- **the manifest:** `MANAGE_OWN_CALLS`, `FOREGROUND_SERVICE_PHONE_CALL`, `FOREGROUND_SERVICE_MICROPHONE`,
  `USE_FULL_SCREEN_INTENT`, `WAKE_LOCK`, and `CallService` with `foregroundServiceType="phoneCall|microphone"`;
- **`MobileCallWarning`** filled from AC-9's run;
- **the screenshots** and the hands-on runs (AC-27's rules), with the checks under "Risks".

### Document edits

In `feature/calls-data` (plan question 4):
- **PRD F-CAL-8:** "answered elsewhere" comes from the core's call outcomes on `Call`, not `PhoneOnlyCall`, which is
  the phone-only path.
- **TRD §5:** the call audio functions are `call_push_mic`, `call_pull_speaker`, `call_speaker_played` and
  `call_set_effects`, with frames as little-endian bytes, plus `call_next_generation`; the 1 ms rule holds because the
  core processes on its own thread.
- **TRD §7.10:** the full-screen check is the Calls tab's card, not onboarding; no `CallStateMachine` (the core's
  phases are the state machine); the audio mode is Telecom's; `CallService` starts at answer when Android refuses it
  while ringing.
- **Spec AC-4:** swap the two bracketed labels, so `Stalled` is "No sound is arriving" and `Silent` is "audio isn't
  getting through", as the spec's own words and the core say.

### Rejected alternatives

- **Matching the core's English error texts in the bridge:** no fork change for refusals, but a change of words in the
  core would quietly show the core's text again (plan question 1).
- **A Kotlin call state machine apart from the core's phases** (TRD §7.10's `CallStateMachine`): the core's phases
  already are one; `CallRepository` follows them.
- **Processing the microphone on the app's thread inside `call_push_mic`:** breaks TRD §5's 1 ms rule; the seam's
  own thread does it.
- **`Vec<i16>` frames across the bridge:** UniFFI boxes every sample as a `Short` on the audio threads.
- **App-numbered generations:** they could collide with the core's for incoming calls; the core's counter numbers
  both.
- **A `StateFlow` for call updates:** a quick end then a new call would overwrite the end before it is seen.
- **Passing the core a play-out clock** in place of a delay: the canceller takes a delay hint, and `AudioTrack`'s
  timestamp gives one directly.
- **Setting the audio mode in the engine:** Telecom does it for a self-managed call; two owners would fight.
- **Route and effect types in `:core:data`:** `:core:media` cannot depend on `:core:data` (item 13).
- **Call notifications through item 16's poster:** its cap, summary and per-chat merge are for messages.
- **Keeping deletions by message id:** see spec question 10.

## Questions for the owner

1. **The core's refusals.** When the core won't place a call (blocked, already on a call, not one to one, not
   connected), it sends English error text today. Add a typed "call refused" event to the second fork pull request,
   so ZapFast shows its own short message at the bottom of the screen and never the core's text? Recommendation:
   yes; matching the core's words would break quietly if they change.
   **Answer (owner, 2026-12-24):** yes, as recommended.
2. **Silenced unknown callers.** The spec assumed their calls ring only on your primary phone. The core keeps no copy
   of your Calls privacy setting and WhatsApp's offer doesn't say a caller is silenced, and the hands-on rule allows
   only the test contact, who is saved, so this can't be checked. Recommendation: build nothing special and record it
   as a limit: if WhatsApp ever sends a silenced caller's call to this phone, it rings here.
   **Answer (owner, 2026-12-24):** yes, as recommended.
3. **Two notes at once on the call screen** (say you're muted and their audio drops): which shows? Recommendation:
   the newest note shows, and when it goes the one still standing shows again.
   **Answer (owner, 2026-12-24):** yes, as recommended.
4. **The PRD and TRD corrections the spec left to this plan** (the PRD says "answered elsewhere" comes from the
   phone-only notice, but it comes from the normal call update; the TRD's full-screen check, audio function names and
   service start are out of date). Recommendation: the build session makes them in the build's data pull request, as
   listed under "Document edits"; DESIGN §11's lines go in part 2's `DESIGN:` pull request.
   **Answer (owner, 2026-12-24):** yes, as recommended.
5. **EGM review of this plan** (a second opinion from fresh reviewers who haven't seen our work; the review tool is
   added to this session only): run it before you agree the plan? Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes, as recommended.
6. **Missed group calls.** A group call that rang on your primary phone and was missed gets a missed-call
   notification, but ZapFast can't place group calls until item 31, so "Call back" can't work. Recommendation: the
   notification has only "Message" for a group.
7. **A call that can't start on this phone.** If another app holds the microphone or speaker, or the core never
   answers (it can hold calls back for a moment after linking), the call would sit at "Calling…". Recommendation:
   end it with "Couldn't connect", at once for the microphone or speaker and after 15 seconds for no answer from
   the core.
   **Answer (owner, 2026-12-24):** yes, as recommended.

## Decided while building

None.

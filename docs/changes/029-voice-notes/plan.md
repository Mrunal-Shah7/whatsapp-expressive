# Plan: voice notes

**Status:** Building (part 1 agreed: owner, 2026-12-22; part 2 not written yet)
**Triage:** [TR-056](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/voice-bridge`, then
`feature/voice-engine`, from `main`; part 2 on `feature/voice-screens` (see "Two parts")
**EGM review:** plan 2026-12-22: 3 blocker, 22 major, 33 nit; 55 fixed, 0 contested, 0 escalated, 3 declined

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

### Two parts

As for item 13 ([plan 028](../028-media-send/plan.md), "Two parts"), this plan holds now only what overhaul step 3a
([TR-052](../../triage.md), change 025, the conversation and composer) and step 3b (the chat list and the shell,
with the nav bar) do not touch; the screens are added once those steps merge (CLAUDE.md, the cycle, rule 10).

- **Part 1, this plan:** the voice addendum to item 13's fork change, the bridge, the model types, the download
  rules, the voice engine in `core:media` (player, focus, earpiece, media session service, microphone and WAV
  files), the voice rules in `core:data` (one sound at a time, the run, played, speed, the recorder, unsent voice
  notes), voice notes in item 13's upload queue, the small feature edits that keep today's bubbles drawing, and the
  logging rules.
- **Part 2, added to this plan after steps 3a and 3b merge:** the bubbles, the mic and the recording panel, the
  upload bubbles of voice notes, the player card, the wiring of the inline video into "one sound at a time", and
  their screenshots. The section "Part 2" below lists what it will hold; the plan goes back to the owner for
  agreement then.
- **When building starts:** nothing is built in this environment. Building starts in the owner's own Claude Code
  session once the UI overhaul (steps 2b, 3a and 3b) is done and item 13's part 1 has merged (owner, 2026-12-22,
  on item 13's plan question 4: "Nothing to be built in this environment. It waits until the UI overhaul is
  done."). Part 1 builds on item 13's upload queue and its outcome events, so it follows item 13's part 1.

### Fork requirements

Today the app cannot tell which voice note failed. A failed upload reaches it only as `Command::Sent { id: "" }`
turned into a general `Event::Error`, a refusal as `SendRefused` with `Unsent::Voice` (which the bridge does not map,
`map.rs` 450), and the read-only check as a bare `Event::Error`. With the primary phone sending too, a new own voice
message cannot be matched to the app's send. So the fork change is needed (spec question 6).

It is one more commit, with its own tests, in item 13's fork pull request on `Mrunal-Shah7/zapfast`, branch
`android-core` (plan 028, "Fork requirements"), made by the owner from their computer. If that pull request has
already merged, it is a second fork pull request in the same form (owner, 2026-12-22, plan question 2). It builds on
item 13's `UploadOutcome`, `UploadResult`, `UploadFailure { Refused(Refusal), Unreadable, Network, Other }`,
`Command::UploadFailed`, `upload_callers`, `store_upload_row` and `UploadError`. Desktop voice sends keep their
meaning: `SendRefused` with `Unsent::Voice`, `Event::Error` and every existing core test stay as they are. Line
numbers are those of `android-core` at `f3e6f0b`; paths are in `core/zapfast/src/`.

1. **The caller on the command:** `Command::SendVoice { chat, samples, quoting }` (backend.rs 549) gains
   `caller: Option<String>`.
   - Constructions pass `caller: None`: `app.rs` 11412 and 11441, the test at `app.rs` 22847, the test at
     `worker.rs` 25503.
   - Patterns that name every field gain `caller` (or `..`): `worker.rs` 8715 (passes it to `send_voice`),
     `worker/blocking.rs` 185 (the `refuse_blocked` arm), `demo/tour/session.rs` 266. The patterns that already end
     in `..` (`app.rs` 22871, 22945, 23022, 23351, 23369; `demo.rs` 12542, 12557, 12584) need no edit.
   - `app.rs` and the demo build only with the `desktop` feature, so the fork pull request runs `cargo clippy` and
     `cargo test` for both feature sets, as item 13's does.
2. **Refusals for a caller** report `Event::UploadOutcome { caller, chat, result: Failed(Refused(_)) }` instead of
   `SendRefused` or `Event::Error`. `SendVoice` is already in the `destination` match (worker.rs 7573), so both
   checks run for it:
   - the blocked check (`refuse_blocked`, worker/blocking.rs 126, its voice arm at 185), as `Refusal::Blocked`;
   - the read-only check in `handle_command` (worker.rs 7600-7627), as `Refusal::ReadOnly`; while `privacy_ready` is
     false, a voice send with a caller is refused as `Offline`, as item 13's requirement 5 does for uploads;
   - in `send_voice` (worker.rs 12314): the quote failure (12320-12326) as `Refusal::QuoteUnavailable`, and no
     connected client (12327-12330) as `Refusal::Offline`.
3. **The task's errors for a caller:** `prepare_voice` (worker.rs 14165) returns `Result<Prepared, UploadError>`:
   the `client.upload` error (14174-14177) is `UploadError::Network`, the rest `UploadError::Other`. Its one caller
   (12348) turns it back into today's `String` with `to_string()` when there is no caller. For a caller, the spawned
   task sends `Command::UploadFailed { caller, chat, result }`:
   - no samples, or any sample not finite, is `Failed(Unreadable)`, checked before `normalize`;
   - `UploadError::Network` is `Failed(Network)`;
   - every other error (the blocking task, encoding, `file_outbound`) is `Failed(Other)`.
   Without a caller, today's `Command::Sent { id: "" }` with today's text stays.
4. **Stored and sent:** `Command::Outbound { chat, row, raw, turn }` (backend.rs 1135) gains
   `caller: Option<String>`; the voice task (worker.rs 12355) passes its caller, every other construction (worker.rs
   12185, 12294, 12438, 12499; `worker/stickers.rs` 1096) passes `None`, and the arm at worker.rs 8048 passes it to
   `outbound` (12518). `outbound` uses `caller.or(turn's caller)` (item 13's requirement 6), so for a voice note with
   a caller: no client or no JID (12535-12537) reports `Failed(Refused(Offline))`, a decode failure (12539-12541)
   `Failed(Other)`, and otherwise `store_upload_row` reports `Stored { id }` before the row and records
   `upload_callers`. `Command::Sent` then reports `Sent { id }`, or deletes the row and reports `Failed(Network)`, as
   item 13's requirement 7 says.
5. **No progress and no cancel:** a voice upload sends no `UploadProgress` and has no gate; once sent to the core it
   ends in `Sent` or `Failed`.
6. **Nothing private crosses or is logged:** no outcome carries text; the new code adds no `log::` line with samples,
   a JID or a quote.
7. **Core tests** (worker.rs, beside item 13's upload tests), each asserting exactly one final outcome. The test
   worker has no connected client, so only the refusals run end to end; the rest call item 13's seams:
   - `a_voice_send_refused_for_each_reason_reports_one_failure` (end to end): blocked, read-only, privacy not ready
     (as `Offline`), offline, quote gone; no `SendRefused`, no `Event::Error`;
   - `a_stored_voice_note_reports_stored_before_its_row`: `outbound` with a caller and a voice row reaches
     `store_upload_row`; the row is a voice note with `voice_note: true`, its waveform and seconds;
   - `a_voice_task_error_maps_to_its_failure`: the task's mapping for `UploadError::Network`, `UploadError::Other`
     and empty, `NaN` and partly infinite samples;
   - `voice_sends_without_a_caller_are_unchanged`: the desktop's refusal and error paths as today.

### Bridge contract (`rust/zapfast-ffi/src/`)

- **`voice_file.rs`, new:** `pub(crate) fn read(path: &Path) -> Result<Vec<f32>, WavError>` for the app's own
  recordings: a RIFF `WAVE` file whose `fmt ` chunk says format 3 (IEEE float), one channel, 48,000 Hz, 32 bits; it
  skips other chunks up to `data` and reads the samples to the end of the file, whatever size the header gives (a
  recording cut short by a kill has a stale size), dropping a last partial sample. It refuses more than
  `15 × 60 × 48,000 + 48,000` samples. `WavError { NotWav, Unsupported, TooLong, Io }` carries no path. No new crate.
- **`core.rs`:** `ZapCore::send_voice_file(&self, caller: String, chat: String, path: String, quote_id:
  Option<String>) -> Result<(), FfiError>`, exported. It reads the file with `voice_file::read` on the calling
  thread, then sends `Command::SendVoice { caller: Some(caller), chat, samples, quoting }` (`quote_id` becomes
  `ReplyTarget { id, chat: None }`, as `SendText` does). A read error returns `FfiError::Invalid { reason: "The
  recording could not be read" }`, with no path, and sends nothing.
- **`api.rs`, content:**
  - `FfiMediaKind` (368) gains `Voice` and `Audio`;
  - `FfiContent::Media` gains `waveform: Vec<u8>` (empty but for voice notes) and `played: bool` (the message's
    status is `Delivery::Played`; incoming and own alike). Its hand-written `Debug` (487) already ends in `..`, so
    neither field is printed;
  - `FfiReceipt` (612) is unchanged: `Played` still reads as `Read` everywhere else (chats.rs 77).
- **`api.rs`, chat:** `FfiChat` (543) gains `voice_speed: FfiVoiceSpeed`, `enum FfiVoiceSpeed { Normal,
  OneAndHalf, Double }` (an enum, since `FfiChat` derives `Eq`); its hand-written `Debug` (627) prints the speed.
- **`api.rs`, commands:** `FfiCommand::MarkPlayed { chat: String, message: String, sender: String }` and
  `FfiCommand::SetChatVoiceSpeed { chat: String, speed: FfiVoiceSpeed }`. Their `Debug` arms print the variant and
  the speed only.
- **`messages.rs`:** `content()` passes the message's status to `media()` (78-80). `Content::Audio { media, seconds,
  voice_note, waveform }` maps there to `FfiContent::Media` with kind `Voice` when `voice_note`, else `Audio`;
  `seconds`, `waveform` (as sent, 64 bytes or empty), the media's size, MIME type and path; no file name (the core
  keeps none for audio). It no longer maps to `FfiContent::Labelled` (129); `kind_of` (222-225) is unchanged, so chat
  previews still say "Voice message" and "Audio".
- **`chats.rs`:** `voice_speed` from `Chat.voice_speed`: within 0.01 of 1.5 is `OneAndHalf`, of 2.0 is `Double`,
  anything else or none is `Normal`.
- **`map.rs`:** `command()` maps `MarkPlayed` to `Command::MarkPlayed { chat, message, sender, receipts: true }` (the
  core then follows the account's setting, as for read receipts, spec 016) and `SetChatVoiceSpeed` to `speed: None`
  for `Normal`, `Some(1.5)` and `Some(2.0)`. `exposed()` (89-105) lists `SendVoice`, `MarkPlayed` and
  `SetChatVoiceSpeed` as exposed, moved from the unexposed list (161, 174, 187). `SendRefused` with `Unsent::Voice`
  is still not mapped.
- **`lib.rs`:** declares `mod voice_file` and adds `FfiVoiceSpeed` to `pub use api::{…}` (17-22).
- **Tests (`tests.rs`):** `voice_commands_are_exposed_and_map`, `voice_and_audio_content_maps` (kind, waveform,
  seconds, played from `Delivery::Played`), `voice_speed_maps_both_ways`, `debug_hides_voice_fields`; the existing
  assertion that a voice note is `Labelled(VoiceMessage)` (885-893) becomes `Media` with kind `Voice`; the tests that
  list every exposed command gain the three. In `voice_file.rs`: `reads_a_recording`,
  `reads_a_recording_with_a_stale_size`, `refuses_other_formats`, `refuses_a_recording_too_long`.

### Files that change

Part 1 only. Paths under `android/` are abbreviated: `model/` stands for
`core/model/src/main/kotlin/com/xenostar/zapfast/core/model/`, and `bridge/`, `data/`, `media/` and `testing/` for the
same path in their own modules.

| File | Change |
|---|---|
| `core/zapfast` | submodule pointer moved once, to the fork's merge of "Fork requirements" (with item 13's, if together) |
| `rust/zapfast-ffi/src/voice_file.rs` | new: "Bridge contract" |
| `rust/zapfast-ffi/src/api.rs`, `core.rs`, `map.rs`, `messages.rs`, `chats.rs`, `lib.rs`, `tests.rs` | edited: "Bridge contract" |
| `model/Media.kt` | edited: `MediaKind` gains `Voice` and `Audio`; `VoiceFacts(waveform: ByteArray, played: Boolean)` with `equals` and `hashCode` over the bytes, `levels(): List<Float>` (each byte over 100) and a `toString` that prints only `played` |
| `model/Message.kt` | edited: `MessageContent.Media` gains `voice: VoiceFacts? = null` (set for `Voice`) |
| `model/ChatSummary.kt` | edited: `ChatSummary` gains `voiceSpeed: VoiceSpeed = VoiceSpeed.Normal`; `enum class VoiceSpeed(val factor: Float) { Normal(1f), OneAndHalf(1.5f), Twice(2f) }` with `fun next(): VoiceSpeed` going Normal, OneAndHalf, Twice, Normal |
| `model/Upload.kt` | edited (item 13's file): `UploadKind` gains `Voice`; `PendingUpload` gains `voice: VoiceFacts?` and `draft: VoiceDraftId?`; `UploadFailure` gains `Interrupted` ("Not sent" after ZapFast stopped) |
| `model/Voice.kt` | new: "Model types" below |
| `model/Initials.kt` | new: `initialsOf(name)`, moved from `ShapeAvatar.kt` (157) unchanged and made public, so the notification can use it |
| `core/designsystem/…/component/ShapeAvatar.kt`, `InitialsTest.kt` | edited: use and test `initialsOf` from `core:model`; the test moves to `core/model/src/test/…/model/InitialsTest.kt` |
| `bridge/MediaMappers.kt`, `ConversationMappers.kt`, `RealCoreBridge.kt` | edited: "The bridge in Kotlin" below; `FfiChat.toModel` (RealCoreBridge.kt 367) reads `voiceSpeed` |
| `bridge/CoreBridge.kt`, `CoreLauncher.kt` | edited: "The bridge in Kotlin" |
| `core/bridge/src/test/…/RealCoreBridgeTest.kt`, `src/androidTest/…/StopTest.kt` | edited: their `CoreHandle` fakes gain `sendVoiceFile` |
| `data/media/AutoDownload.kt` | edited: on `Metered`, `Voice` is allowed too; `Audio` follows `Unmetered` only (spec "Automatic downloads") |
| `data/media/MediaRepository.kt` | edited: `suspend fun fetch(key: MediaKey, background: Boolean): String?` (see "Downloads for playback") |
| `data/ConversationRepository.kt` | edited: `markPlayed(chat, message, sender)` and `setVoiceSpeed(chat, speed)` send the bridge's commands |
| `data/upload/UploadQueue.kt` | edited (item 13's file): "Voice notes in the queue" |
| `data/voice/AppSound.kt`, `VoicePlayer.kt`, `VoiceRun.kt`, `VoiceRecorder.kt`, `VoiceDrafts.kt`, `VoiceModule.kt` | new: "The voice rules" and "Unsent voice notes" |
| `media/voice/AudioOut.kt`, `ExoAudioOut.kt`, `SoundFocus.kt`, `EarpieceRouter.kt`, `PcmSource.kt`, `MicPcmSource.kt`, `WavFile.kt`, `InitialsBitmap.kt`, `VoicePlaybackService.kt` | new: "The voice engine" |
| `media/MediaModule.kt` | edited (item 13's file): binds `AudioOut`, `SoundFocus`, `PcmSource` |
| `core/media/build.gradle.kts` | edited (item 13's file): `androidx-media3-exoplayer`, `androidx-media3-session` |
| `core/media/src/main/AndroidManifest.xml` | new: `RECORD_AUDIO`, `MODIFY_AUDIO_SETTINGS`, `WAKE_LOCK`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`; `VoicePlaybackService` with `android:foregroundServiceType="mediaPlayback"`, `exported="true"` and the intent filter `androidx.media3.session.MediaSessionService` |
| `core/media/src/androidTest/AndroidManifest.xml` | new: removes `VoicePlaybackService` with `tools:node="remove"` (CLAUDE.md: a Hilt service is not started in a module's device tests) |
| `gradle/libs.versions.toml` | edited: `androidx-media3-session` (version `media3`, 1.11.1) |
| `feature/conversation/…/BubbleContent.kt`, `MediaSpoken.kt`; `feature/mediaviewer/…/ViewerViewModel.kt`; `feature/conversation/src/main/res/values/strings.xml` | edited: "Keeping today's bubbles" |
| `testing/FakeCoreBridge.kt`, `FakeConversationRepository.kt`, `FakeMediaRepository.kt`, `FakeUploadRepository.kt` | edited: record `sendVoice`, `markPlayed`, `setVoiceSpeed`, `fetch` and `sendVoice` on the queue; `voiceResult` and `fetchResult` decide what they return |
| `testing/FakeAudioOut.kt`, `FakePcmSource.kt`, `FakeSoundFocus.kt`, `FakeVoiceDrafts.kt` | new: fakes for the engine's interfaces and the drafts |
| tests | new and edited: see "Proof" |
| `TRD.md` | §7.1's manifest adds `FOREGROUND_SERVICE_MEDIA_PLAYBACK` and the service; §8.6 reads 28 bars; §7.5's waveform of notes sent without one reads "even bars" (spec "Concerns"; the owner agreed, plan question 1); T-10, §5.1 (260) and §7.5 give `send_voice_file(caller, chat, path, quote_id)` and `filesDir/voice/outgoing/` (see "Unsent voice notes") |
| `CLAUDE.md` | edited: the test counts in "Commands" |
| `docs/system-review/04-media-voice-and-expressions.md`, `03-conversation-and-messaging.md`, `10-platform.md` | edited: how voice notes work, the new files, the fork change; the planned-changes rows |

Migrations: none. Unsent voice notes are new files; nothing old is read.

### Model types (`model/Voice.kt`)

`core:model` is plain Kotlin.
- `VoiceDraftId`: a value class over a UUID string.
- `object OpenChat { const val EXTRA_CHAT = "com.xenostar.zapfast.OPEN_CHAT"; const val EXTRA_MESSAGE =
  "com.xenostar.zapfast.OPEN_MESSAGE" }`: the contract the notification's intent carries; part 2 makes the shell open
  the chat at that message.
- `object Waveform`:
  - `fromLevels(levels: FloatArray): ByteArray`: the 64 bars of a recording from its 50 ms levels (each the RMS of
    its block). With 64 levels or more, bar `i` is the RMS of levels `i × n / 64` up to `(i + 1) × n / 64`
    (at least one); with fewer, bar `i` is level `i × n / 64`. Then each bar is divided by the loudest and scaled to
    0 to 100, as the core's `voice::waveform` does from samples; all silent gives 64 zeros; no levels gives an empty
    array.
  - `fromSamples(samples: FloatArray, count: Int): ByteArray`: the same rule over 64 slices of the samples, for a
    restored recording read in blocks.
  - The bubble's 28 bars come from `WaveformSeekBar`'s existing `resampleTo28` over `VoiceFacts.levels()`; part 2
    passes 28 bars at 0.15 for an empty waveform ("even bars").

### The bridge in Kotlin

- **`CoreBridge`:** `suspend fun sendVoice(caller: UploadId, chat: ChatId, path: String, quoteId: String?):
  VoiceSendResult` with `enum VoiceSendResult { Sent, Unreadable, NotRunning }` (`Sent` means handed to the core;
  the outcome comes as item 13's `UploadEvent`); `fun markPlayed(chat: ChatId, message: String, sender: String)`;
  `fun setVoiceSpeed(chat: ChatId, speed: VoiceSpeed)`.
- **`RealCoreBridge`:** `sendVoice` runs on the caller's dispatcher (the queue's `@UploadDispatcher`). With no
  running core it returns `NotRunning`; otherwise it calls `CoreHandle.sendVoiceFile`, and `FfiException.Invalid` is
  `Unreadable`, any other `FfiException` `NotRunning`; no exception text is kept. The other two send the commands.
- **`CoreLauncher.kt`:** `CoreHandle.sendVoiceFile(caller, chat, path, quoteId)`, forwarded by `ZapCoreHandle`.
- **Mappers:** `FfiMediaKind.VOICE` and `AUDIO` to `MediaKind.Voice` and `Audio`; `voice = VoiceFacts(waveform,
  played)` for `Voice`; `FfiVoiceSpeed` both ways (`DOUBLE` is `VoiceSpeed.Twice`).

### Downloads for playback (`MediaRepository.fetch`)

`download(key, manual)` and its feature callers stay as they are. `fetch(key, background)` is for the player:
- On `@MediaDispatcher` (the repository's own), it reads the network kind. With `background` true, `Roaming`,
  `Restricted` (Data Saver) and `None` return `null` at once (spec "Following on"); with `background` false only
  `None` does.
- It subscribes to `saved` and `states` before calling `start(key, manual = true)`, then returns the path of the
  first `saved` pair for that key, or `null` at the first `DownloadState.Failed` for it.
- A note already downloaded never reaches `fetch`: the player uses the message's path.

### The voice engine (`core:media`, package `voice`)

What touches Android's audio, sensors and services; it knows nothing of chats or messages (TRD §3, §6.2: `core:media`
owns the player pool and the voice recorder). `ExoAudioOut`, `AndroidSoundFocus`, `EarpieceRouter` and
`MicPcmSource` are `@Singleton` and run on the main thread unless named.

- **`AudioOut`** (interface; `ExoAudioOut`): one `ExoPlayer` for the app, built with `handleAudioFocus = false`
  (`SoundFocus` decides), `USAGE_MEDIA` and `CONTENT_TYPE_SPEECH`.
  - `load(path: String, nowPlaying: NowPlaying, next: Boolean)` sets the item (or, with `next`, adds it after the
    current one), with `NowPlaying(title: String, subtitle: String, initials: String?, tone: Int, chat: String,
    messageId: String)` as its `MediaMetadata` and extras; `play()`, `pause()`, `seekTo(ms)`, `stop()`,
    `setSpeed(factor)` (`PlaybackParameters(factor)`, pitch kept), `setEarpiece(on)`.
  - `val events: StateFlow<OutState>`: `OutState(playing, positionMs, durationMs, ended, itemIndex)`, the position
    read every 50 ms while playing.
  - **The service (B2):** before its first `play()`, `ExoAudioOut` builds a `MediaController` with
    `SessionToken(context, ComponentName(context, VoicePlaybackService::class.java))` and waits for it to connect.
    Every playback starts from a tap with ZapFast in front, so the bind and the start are allowed; Media3's
    `MediaSessionService` then keeps itself in the foreground while the player plays, and the note goes on when the
    owner leaves ZapFast or the chat (spec question 2). The controller is released when playback stops.
- **`VoicePlaybackService`:** `@AndroidEntryPoint`, a `MediaSessionService` holding one `MediaSession` over
  `ExoAudioOut`'s player, added in `onCreate`.
  - The notification: Media3's default provider, with public visibility (spec question 11: the lock screen shows
    the chat's name and picture), a custom close `CommandButton` (`SessionCommand("zapfast.close")`) beside play and
    pause, and the artwork: `InitialsBitmap.draw(initials, tone)` until the core gives the app avatars (owner,
    2026-12-22, plan question 3).
  - Its session activity: `PendingIntent.getActivity` with the app's launch intent
    (`packageManager.getLaunchIntentForPackage`) and the `OpenChat` extras, `FLAG_IMMUTABLE or FLAG_UPDATE_CURRENT`,
    request code the message id's `hashCode()`.
  - Close, a swipe of the paused notification and `onTaskRemoved` stop the player and call `stopSelf()`; the note or
    the run ending does the same.
  - `MediaSessionService.Listener.onForegroundServiceStartNotAllowedException` stops the player: a note never plays
    on with no notification.
- **`InitialsBitmap.draw(initials: String?, tone: Int): Bitmap`:** 256 px, a circle in the tone's background with the
  initials in its foreground (Roboto medium, 96 px), or the person icon with none. The six tones follow
  `ShapeAvatar`'s order (tn1 to tn6, DESIGN §3.1), taken from the system's dynamic colours since a notification has
  no theme: `system_accent1_100` on `system_accent1_900`, `system_accent2_100` on `system_accent2_900`,
  `system_accent3_100` on `system_accent3_900`, `system_neutral1_100` on `system_neutral1_900`, `system_accent1_600`
  on `system_accent1_0`, `system_accent3_600` on `system_neutral1_10`. The tone index is
  `Math.floorMod(chatId.hashCode(), 6)`, as `ShapeAvatar` picks it.
- **`SoundFocus`** (interface; `AndroidSoundFocus`): `request(): Boolean` asks for `AUDIOFOCUS_GAIN_TRANSIENT` (TRD
  §7.5, for playback and recording alike); `abandon()`; `val losses: SharedFlow<Unit>`, one for any loss and for
  `ACTION_AUDIO_BECOMING_NOISY`. The rules give focus up whenever playback or recording pauses or stops.
- **`EarpieceRouter`:** `start()` and `stop()`; while started and the output is the speaker (no device of type wired
  headset or headphones, `TYPE_USB_HEADSET`, Bluetooth A2DP or SCO, `TYPE_BLE_HEADSET`, `TYPE_BLE_SPEAKER` or
  `TYPE_HEARING_AID` in `AudioManager.getDevices(GET_DEVICES_OUTPUTS)`), it listens to `Sensor.TYPE_PROXIMITY` (the
  wake-up sensor when there is one). Near (distance below the sensor's maximum range): it takes a
  `PROXIMITY_SCREEN_OFF_WAKE_LOCK`, calls `AudioOut.setEarpiece(true)` (attributes `USAGE_VOICE_COMMUNICATION` and
  `setCommunicationDevice` with the built-in earpiece). Far: it releases the wake lock with
  `RELEASE_FLAG_WAIT_FOR_NO_PROXIMITY` and calls `setEarpiece(false)` (`clearCommunicationDevice`, `USAGE_MEDIA`); the
  note keeps playing (spec question 3).
- **`PcmSource`** (interface; `MicPcmSource`): `open(): PcmStream?` (null without the permission or when the
  microphone cannot start); `PcmStream { fun read(block: FloatArray): Int; val silenced: StateFlow<Boolean>; fun
  close() }`. `MicPcmSource` uses `AudioRecord` with `MediaRecorder.AudioSource.MIC`, 48,000 Hz, `CHANNEL_IN_MONO`,
  `ENCODING_PCM_FLOAT` and a buffer of twice `getMinBufferSize`; `silenced` follows `AudioRecordingCallback`'s
  `isClientSilenced`.
- **`WavFile.kt`:** `WavWriter(file)` writes a 44-byte header (`RIFF`, size, `WAVE`, `fmt ` of size 16, format 3,
  one channel, 48,000 Hz, byte rate 192,000, block align 4, 32 bits, `data`, size) and appends float blocks;
  `fixSizes()` rewrites both sizes; `flush()`; `close()`. `WavReader.readLevels(file, blockSamples = 2400):
  FloatArray?` reads the samples to the end of the file in blocks, as `voice_file::read` does, and returns each
  block's RMS (null for a file that is not such a WAV).

### The voice rules (`core:data`, package `voice`)

What features use, as interfaces bound in `VoiceModule`; all `@Singleton`, on the main dispatcher.

- **`AppSound`:** one sound at a time. `val owner: StateFlow<SoundOwner?>` with `sealed interface SoundOwner`
  (`Voice(key: MediaKey)`, `Audio(key)`, `Video(key)`, `Recording`, `Preview`); `claim(owner)` sets it. The player
  and the recorder collect `owner` and stop when another claims; part 2 wires `InlinePlayers` into it.
- **`VoicePlayer`** (interface; `DefaultVoicePlayer` over `AudioOut`, `SoundFocus`, `EarpieceRouter`, `AppSound`,
  `VoiceRun`, `ConversationRepository`, `ChatRepository`, `MediaRepository`):
  - `val state: StateFlow<VoicePlayback?>`: `VoicePlayback(chat, messageId, kind, playing, positionMs, durationMs,
    speed, earpiece)`.
  - `play(item: Playable, fromMs: Long?)`, `pause()`, `seekTo(ms)`, `stop()`, `setSpeed(VoiceSpeed)`;
    `Playable(chat, messageId, sender, kind, path, durationMs, played, fromMe)`.
  - Play claims `AppSound`, asks `SoundFocus` (no focus, no playback), starts `EarpieceRouter` for a voice note only,
    and loads with `NowPlaying`: title the chat's name from `ChatRepository.chats`, else the contact's name from
    `ConversationRepository.contacts`, else "Voice message"; subtitle "Voice message" or "Audio" (the core keeps no
    audio file name, spec "Concerns"); initials from `initialsOf(title)`.
  - Starting an incoming voice note with `played` false calls `ConversationRepository.markPlayed(chat, messageId,
    sender)` once (AC-4); the sender comes from the `Playable`.
  - Speed: a voice note plays at the chat's `voiceSpeed` (`Normal` for a chat not in the list); `setSpeed` calls
    `setVoiceSpeed(chat, speed)` and applies at once. Audio files always play at 1×.
  - A loss from `SoundFocus.losses` pauses and does not resume (spec "Other apps' sound"); pausing stops the
    earpiece and gives focus up.
  - The message deleted while it plays (it leaves the run's window, below) stops it, and the run goes on from it.
  - The link ending (`bridge.state` reaching `Running(Unlinked)` or `Running(LoggedOut)`) stops playback.
- **`VoiceRun`** (B3): while a voice note plays, the run holds the chat open with `ConversationRepository.open(chat)`
  and lets go with `close(chat)` when the run ends; open is counted and sends no read mark, so the chat's window stays
  loaded after the owner leaves the chat and the chat is not marked read.
  - `next(chat, messageId): Playable?` reads that window and returns the next message after it if that is an incoming
    voice note with `played` false, passing own and played voice notes, or `null` at any other message (spec
    "Following on").
  - When a note starts, the run looks up the next one at once; one not downloaded is fetched with
    `MediaRepository.fetch(key, background = the chat is not on screen or ZapFast is in the background)`. Once its
    path is known it is loaded with `next = true`, so the player moves on without ending.
  - If the next note is not ready when the current one ends, the player holds at the current note's end
    (`pauseAtEndOfMediaItems` while a fetch is pending), so the player and the notification stay, and plays the next
    one as soon as its path is known. A `null` from `fetch` ends the run, and so does a refused return of the media
    service to the foreground (see "Risks").
- **`VoiceRecorder`** (interface; `DefaultVoiceRecorder` over `PcmSource`, `SoundFocus`, `AppSound`, `AppForeground`,
  `VoiceDrafts`):
  - `val state: StateFlow<RecorderState>`: `Idle`, `Recording(draft, elapsedMs, levels)`, `Paused(draft,
    elapsedMs, levels, reason: PauseReason?)`; `PauseReason { Cap, Interrupted, StorageFull }`.
  - `start(chat, quoteId): VoiceDraftId?` (null without the permission or a microphone), `pause()`, `resume()`,
    `stop(): StopResult` with `StopResult { Kept(draft, seconds, waveform), TooShort, Nothing }`, `discard()`.
  - It reads blocks of 2,400 samples (50 ms) from the stream on a `Dispatchers.IO` thread of its own, appends each
    to the draft's `recording.wav` through `WavWriter`, and adds its RMS (0 to 1) to `levels`. The header's sizes
    are fixed on pause and stop; the file is flushed every 20 blocks.
  - Time is counted in samples: `elapsedMs` is samples × 1000 / 48,000, so the fake `PcmSource` drives every timed
    rule. At 15 × 60 × 48,000 samples it pauses with `Cap` (AC-13).
  - A loss from `SoundFocus.losses`, `silenced` becoming true (another app took the microphone), or `AppForeground`
    going to the background pauses with `Interrupted` (AC-14). An `IOException` whose message holds `ENOSPC` pauses
    with `StorageFull`.
  - `stop()` under 48,000 samples deletes the draft and returns `TooShort`, for the tip (AC-10); otherwise it writes
    the seconds and `Waveform.fromLevels(levels)` with `VoiceDrafts.finish` and returns `Kept`. `Nothing` is the
    answer in `Idle`.
  - The link ending discards the recording.

### Unsent voice notes (`VoiceDrafts`)

- Each recording lives in `filesDir/voice/outgoing/<draft id>/`: `recording.wav` and `note.bin`. That folder is the
  app's own: `filesDir/zapfast` is the core's (CoreLauncher.kt 35), and item 13's `filesDir/uploads` is wiped at every
  start. TRD T-10, §5.1 and §7.5 are corrected to this path.
- `note.bin`, always rewritten whole to `note.tmp` and renamed over it, through `DataOutputStream`: a version byte
  (1); `writeUTF` the chat id; a boolean and, when true, `writeUTF` the quote id; `writeInt` the seconds (−1 while
  recording); `writeShort` the waveform's length (0 or 64) and its bytes; `writeLong` the creation time; a boolean
  and, when true, `writeUTF` the message id the core gave it (M4).
- **API:** `create(chat, quoteId): VoiceDraftId` (the folder and `note.bin`), `recording(id): File`,
  `finish(id, seconds, waveform)`, `stored(id, messageId)`, `delete(id)`, `wipe()`, `restore(): List<RestoredDraft>`
  with `RestoredDraft(id, chat, quoteId, seconds, waveform, createdAtMs)`.
- **At start** (`restore()`, called by `UploadQueue`'s `init` before its own `wipe()` of `filesDir/uploads`):
  - a folder whose `note.bin` holds a message id is deleted: the core already took that note, and a Retry would send
    it twice;
  - a folder with a readable `note.bin` and a recording becomes a `RestoredDraft`; when `note.bin` has no seconds,
    they and the waveform come from `WavReader.readLevels` (seconds from the sample count, the waveform with
    `Waveform.fromLevels`), and a recording shorter than one second is deleted instead;
  - any other folder or file in `outgoing` is deleted (AC-21).
- **Deleting:** a draft's folder goes when it is sent, discarded, or failed and deleted; all of `outgoing` when the
  link ends.

### Voice notes in the queue (`UploadQueue`, item 13's file)

- **The entry:** item 13's `Entry` gains `draft: VoiceDraftId?` and its `item: SendItem` becomes `SendItem?` (null for
  a voice note); a voice entry has `kind = Voice`, the recording's path, seconds and `VoiceFacts(waveform, played =
  false)`, which `PendingUpload` carries as `voice` and `draft`.
- **`fun sendVoice(chat: ChatId, draft: VoiceDraftId, quoteId: String?): UploadId`** adds one in `Waiting`, at the end
  of the list, as any other item (spec "One at a time, in order").
- **At start:** each `RestoredDraft` becomes an entry in `Failed(Interrupted)` ("Not sent" with Retry and Delete,
  AC-20), in creation order.
- **Its turn** skips preparation and calls `bridge.sendVoice(id, chat, path, quoteId)`. `Unreadable` ends it as
  `Failed(Unreadable)`; `NotRunning` as `Failed(Network)`. After `Sent` it reads `Sending` from item 13's `Stored`,
  and the queue calls `VoiceDrafts.stored(draft, messageId)`. Then item 13's rules: `Sent` removes it and deletes the
  draft; `Offline` puts it back as `WaitingForConnection`; every other failure ends it as `Failed` with the draft
  kept; the core stopping before `Stored` ends it as `Failed(Network)`, after `Stored` removes it and deletes the
  draft.
- **Retry** makes a new entry with the same draft, as item 13's Retry does, dropping the reply if the message replied
  to is gone. **Delete** removes it and deletes the draft.
- **Cancel:** a voice note still `Waiting` or `WaitingForConnection` leaves at once and its draft is deleted; once it
  has gone to the core it cannot be cancelled (fork requirement 5), and `cancel` does nothing for it.
- **The link ends:** item 13's rule, plus `VoiceDrafts.wipe()`.

### Keeping today's bubbles (B1)

Until part 2, voice notes and audio files draw as today's labelled bubble and stay out of the viewer:
- `BubbleContent.kt`: `picture` (126) and `tapsMedia` take only `Photo`, `Video` and `Gif`; the `Media` arm (261-264)
  draws `IconLine(contentIcon(content.kind.toContentKind()), mediaName(content.kind))` for `Voice` and `Audio`;
  `toContentKind` (314-319) maps them to `ContentKind.VoiceMessage` and `ContentKind.Audio`; `mediaName` (322-329)
  to the new strings `media_voice` ("Voice message") and `media_audio` ("Audio").
- `MediaSpoken.kt` (72-84): `Voice` and `Audio` read their length, as `Video` does.
- `ViewerViewModel.kt` (220): `itemOf` takes only `Photo`, `Video` and `Gif`.
- Tests: the existing bubble screenshot tests stay unchanged; `BubbleWordsTest` gains a voice note and an audio file.

### Logging

- No new log line in Kotlin holds audio, a path, a file name, a chat id, a chat name, a message id or a waveform;
  the draft id and the upload id may be logged.
- `toString` of `VoiceFacts`, `Playable`, `VoicePlayback`, `NowPlaying`, `RecorderState`, `RestoredDraft` and
  `StopResult` hides them (tested).
- The bridge's `Debug` arms hide them (tested), and the core's new code logs none of them (fork requirement 6).

### Order of work

1. **The fork change** (the owner, from their computer): "Fork requirements", with its tests, in item 13's fork
   pull request or after it; the fork's checks for both feature sets.
2. **`feature/voice-bridge`:** the submodule pointer; "Bridge contract" with its tests; the model types and
   `initialsOf`'s move; the Kotlin bridge, the mappers, the fakes and their tests; "Keeping today's bubbles". Checks:
   the core build, the Rust checks, `:core:model:test`, `:core:bridge:testDebugUnitTest`, then `./gradlew check`.
3. **`feature/voice-engine`,** in this order, each leaving the build green: `AutoDownload` and `fetch`; the engine in
   `core:media` (`WavFile`, `PcmSource`, `SoundFocus`, `AudioOut`, `EarpieceRouter`, `InitialsBitmap`,
   `VoicePlaybackService`, the manifests); `VoiceDrafts`; `AppSound`, `VoicePlayer`, `VoiceRun` and `VoiceRecorder`;
   the queue's voice entries; the device tests through `scripts/phone-tests.ps1`; the TRD lines, the system reviews
   and `CLAUDE.md`. Nothing on screen records or plays yet.
4. **Part 2** (after steps 3a and 3b merge): written into this plan, agreed, then built on `feature/voice-screens`.

### Risks

- **The fork change touches the send path of every voice note:** the desktop paths keep `caller: None` and their
  tests pass unchanged (fork requirement 7). Riskiest step: 1.
- **Memory on a 15-minute note:** the bridge holds the samples (about 170 MB as `f32`) while the core encodes them
  (spec "Risks and limits"); `voice_file::read` reads straight into one `Vec` sized from the file. Measured on both
  phones in AC-24; if either runs out of memory, the note is capped lower in a revision, with the owner's word.
- **The earpiece switch** rebuilds the audio track, a short gap at each switch; heard by hand on both phones (AC-7).
- **A run in the background that waits for a download:** the run fetches the next note while the current one plays,
  so it is usually ready. When it is not, the player holds paused at the end, and Android 12 and later may refuse the
  media service's return to the foreground when it plays on; the run then ends there, with its notification. Checked
  by hand on both phones with a slow download (AC-9); if the run ends this way on either phone, the owner hears it
  before part 2 is planned.
- **Battery savers on the OnePlus and the Moto** may stop the media service; checked by hand (AC-9). If they do, the
  note stops with its notification, since the service only follows the player.
- **A background run downloads notes** only through `fetch` with `background` true, which refuses roaming and Data
  Saver (`MediaRepositoryTest`, AC-6).
- **A kill while recording:** at most one flush (20 blocks, 1 s) of audio is lost, and the stale header is read to
  the end of the file (tested on both sides).

### Proof

Parts 1 and 2 together; the rows marked part 2 are written out when part 2 is planned.

| Criterion | Shown by |
|---|---|
| AC-1 | part 2: screenshot tests of the bubbles; `WaveformTest` (64 bars from levels and from samples, fewer than 64 levels, silence, none) and `VoiceFactsTest` now |
| AC-2 | `VoicePlayerTest` (play, pause, seek, end; a deleted note stops) on `FakeAudioOut`; part 2: UI tests; hands-on |
| AC-3 | `VoiceSpeedTest` (next); `voice_speed_maps_both_ways`; `ConversationMappersTest` (speed); `VoicePlayerTest` (chat's speed, audio at 1×); part 2: UI test; hands-on |
| AC-4 | `VoicePlayerTest.marksAnUnplayedNoteOnce` (with its sender); `voice_and_audio_content_maps` (played); `MediaMappersTest` (played); hands-on |
| AC-5 | `VoiceRunTest` (order, passes played and own, stops at a text and at an audio file, crosses senders, holds the chat open without a read mark, closes it at the end) |
| AC-6 | `AutoDownloadTest` (voice on metered, audio not); `MediaRepositoryTest` (`fetch` refuses roaming, Data Saver and no network in the background, returns the path, returns null on failure); hands-on |
| AC-7 | `EarpieceRouterTest` (near and far, each headset type) on Robolectric's sensor and audio shadows; hands-on on the OnePlus and the Moto |
| AC-8 | part 2: UI tests and the card's screenshot test |
| AC-9 | `VoicePlaybackServiceTest` (metadata, close button, public visibility, session activity's extras, stop on close, swipe and task removed, a refused promotion stops) on Robolectric; `VoiceRunTest` (next note queued ahead; holds at the end while a fetch is pending; ends on a refused return); `InitialsBitmapTest`; hands-on on both phones |
| AC-10 | `VoiceRecorderTest.tooShortIsNotSent` on `FakePcmSource`; part 2: UI tests; hands-on in "You" |
| AC-11 | part 2: UI tests; haptics by hand |
| AC-12 | `VoiceRecorderTest` (pause, resume adds, discard deletes); part 2: UI tests; hands-on |
| AC-13 | `VoiceRecorderTest.pausesAtFifteenMinutes` on `FakePcmSource` |
| AC-14 | `VoiceRecorderTest` (focus loss, silenced, background, storage full pause it); hands-on |
| AC-15 | part 2: UI test |
| AC-16 | part 2: UI tests with a permission fake; hands-on |
| AC-17 | `UploadQueueTest` (voice waits its turn, waits for the connection, sends, `Unreadable` and `NotRunning`, fails with each kind, retries, cancels while waiting only) on the fake core; `RealCoreBridgeTest` (`sendVoice`'s three results, the two commands); fork tests; part 2: screenshot tests |
| AC-18 | `UploadQueueTest.voiceCarriesTheReply`; part 2: view model test; hands-on in "You" |
| AC-19 | `VoicePlayerTest` (a loss pauses and does not resume, noisy pauses, focus given up on pause); `AppSoundTest`; hands-on |
| AC-20 | `VoiceDraftsTest` (`note.bin` round trip; restored as Not sent; a recording cut short restored with its length; a draft with a message id deleted); `WavFileTest` (header, stale size); `reads_a_recording_with_a_stale_size`; hands-on in "You" |
| AC-21 | `VoiceDraftsTest` (deleted after send, discard, delete, unlink; strays deleted at start) |
| AC-22 | part 2: screenshot tests (RTL, large text), UI tests, TalkBack by hand; `BubbleWordsTest` now |
| AC-23 | `toString` tests; `debug_hides_voice_fields`; logcat on the phone |
| AC-24 | hands-on: a 15-minute note in "You" on the OnePlus and the Moto, received and played on the primary phone |

Commands: the fork's checks for both feature sets; the Rust checks of `rust/zapfast-ffi`; `./gradlew
:core:model:test :core:bridge:testDebugUnitTest :core:media:testDebugUnitTest :core:data:testDebugUnitTest
:feature:conversation:testDebugUnitTest :feature:mediaviewer:testDebugUnitTest`, then `./gradlew check`; the device
tests through `scripts/phone-tests.ps1`. Hands-on runs happen only in "You" and the contact chat the owner named
(intent question 6), on the OnePlus and the Moto, and each test note is then deleted for everyone.

### Part 2 (written after steps 3a and 3b merge)

It will hold, for the screens on step 3a's conversation and composer and step 3b's shell:
- the voice note bubble and the audio row on `WaveformSeekBar`, the speed chip, the unplayed dot, the download states,
  and their spoken labels, replacing "Keeping today's bubbles";
- the mic (`micAvailable = true` in `feature/conversation`'s `Composer.kt` 86), the hold, slide and lock gestures
  (cancel at 30 % of the width, lock at 80 dp up, TRD §7.5), the haptics, the tip, the permission request and its
  snackbars, the double tap under TalkBack;
- the recording panel, the preview on `VoicePlayer`, the "Discard voice message?" dialog on back and on leaving;
- voice notes' upload bubbles from the queue's `uploads`, Retry and Delete in their menu;
- `InlinePlayers` claiming `AppSound` and stopping on another owner;
- the shell opening `OpenChat`'s extras at that message;
- the player card above the nav bar (`FloatingOngoingCard`), its tap opening the chat at that message; if step 3b is
  late, the card, background playback and its notification move to a follow-up together (spec question 10);
- the screenshots against DESIGN Conv, VoiceRec and Updates, with the departures the spec names, for the owner's
  approval (DESIGN §13).

### Rejected alternatives

- **Passing the samples across the bridge** (`FfiCommand::SendVoice` with a list of floats): 15 minutes is 43 million
  numbers through UniFFI; TRD T-10 chose the file.
- **Encoding Opus in the app:** the core already encodes and works out the waveform; a second encoder is more code
  and another library (spec "Alternatives considered").
- **Matching the app's voice note to the new own message by chat and time:** the primary phone can send one at the
  same moment; only the caller is exact.
- **A separate queue for voice notes:** the spec keeps one order for every upload; item 13's queue already has it.
- **A new `:core:voice` module:** TRD §3 and §6.2 give the player and the recorder to `core:media`, and features
  reach app state only through `core:data`.
- **Starting the media service only when ZapFast goes to the background:** Android 12 and later forbid that start.
- **Media3's own audio focus:** it would resume after a short loss, which the spec forbids.
- **Keeping unsent voice notes in the core:** the core keeps text drafts only, and the recording is the app's file.
- **`kotlinx-serialization` for `note.bin`:** the app has no serialization library; eight fields in a
  `DataOutputStream` need none.
- **Telephony state to pause recording on a call:** needs `READ_PHONE_STATE`; the call takes audio focus anyway.

## Questions for the owner

1. **The TRD lines:** may this change's pull request correct the three TRD lines (§7.1 the media service and its
   permission, §8.6 28 bars, §7.5 even bars for notes sent without a waveform)? Recommendation: yes, in the
   engine pull request. **Answer:** yes (owner, 2026-12-22).
2. **The fork change:** add the voice commit to item 13's fork pull request if it is still open, otherwise a second
   fork pull request? Recommendation: yes. **Answer:** yes (owner, 2026-12-22).
3. **The notification's picture before avatars exist:** the chat's initials on a coloured circle until the core
   gives the app avatars. Recommendation: yes. **Answer:** yes (owner, 2026-12-22).
4. **EGM review of this plan:** run it in this cloud session, as for the spec? Recommendation: run it before the plan
   is agreed. **Answer:** yes (owner, 2026-12-22); run 2026-12-22, its fixes applied (owner, 2026-12-22: "Apply the
   review fixes to the plan.").

## Decided while building

- 2026-12-26, the fork (its requirements 1, 4 and 5): a voice note with a caller takes a turn in the chat's line and is watched as item
  13's uploads are, instead of a `caller` on `Command::Outbound`. So one that is ready after a sign-out ends as `Cancelled` (by the
  plan's way it could have gone out from the account linked next), a connection that stands still for two minutes ends it as
  `Network` (a voice upload would have waited without a limit, and the queue with it), and `cancelUpload` works for it. It reports
  progress as a file does, which the app may leave out. The window's own recordings are sent as before.
  - From its review (5 small, all fixed): a cancel counts until the note's turn, and while it is encoded; the task that sends it has
    tests of its own.
  - So "Voice notes in the queue" and AC-17's proof change: a voice note given to the core can be cancelled, as a file can.
- 2026-12-26, the bridge: `UploadKind.Voice` and the queue's fields wait for `feature/voice-engine`, with the queue that uses them. Until
  the screens, a voice note's bubble says its length too ("Voice message (0:42)"), as the core's label did. `AutoDownload` came with the
  bridge, not with the engine; the bubble's tests went into `MediaBubbleTest`.
  - From its review (1 important, 5 small, all fixed): message info counts a voice note as played in its new form; the reply card keeps
    the length; `sendVoice` says so when the core stopped while the recording was read; a waveform that is not 64 bars from 0 to
    100 is left out; the samples have the new form.
- 2026-12-26, the engine:
  - `UploadRepository.sendVoice` takes the recorder's `StopResult.Kept` (draft, seconds, bars) instead of the draft alone, so the bubble
    has its length and bars at once. The queue makes a `SendItem` of the recording, so `Entry.item` stays as it was.
  - `RecorderState.Recording` carries the last 64 levels (`recent`), not all of them: fifteen minutes are 18,000. `Paused` carries the 64
    bars of all of it, for the preview.
  - `PcmStream.read` suspends, so that stopping cancels it. `AudioOut` gains `clearNext` and `holdAtEnd`; its state is null when nothing
    is loaded, and names the message that plays, since the player goes on to the next by itself.
  - The run follows `MediaRepository.gone` for a deleted message, not the window, which may drop old messages too. What comes next is
    looked up again whenever the chat changes.
  - The service's buttons and its tap are in `VoiceSession`, tested without the service. `TYPE_USB_DEVICE` counts as headphones too.
  - `UploadFailure.Interrupted` is new. `note.bin` is put in place by an atomic move (`renameTo` does not replace on Windows, where
    the tests run).
  - From its review (9 important, 5 small, all fixed): while the core has a voice note, `note.bin` is called `note.stored` instead of holding
    the message id: that needs no room on a full phone, and is taken back when the message fails after all. `SoundFocus` knows its
    holder, so that the player and the recorder cannot give away each other's. The recorder's steps run to their end without
    whoever asked. The session tells other apps neither the chat nor the message (they are in the item's tag), and offers no
    previous or next. A player stopped from outside counts as closed.
  - From the second look at those fixes (2 important, 4 small, all fixed): a recording whose asker is gone is dropped; the recorder's steps
    go in the order they were asked for; a service that is on its way out leaves the next note alone. `PlaybackTest` plays silent
    recordings through the real player on a device.
  - `VoicePlaybackService` is not exported (the plan said it is): only ZapFast connects to it, and headset buttons reach the session
    through Android. `MODIFY_AUDIO_SETTINGS` is declared for the earpiece.

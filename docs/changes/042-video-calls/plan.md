# Plan: video calls

**Status:** Draft
**Triage:** [TR-076](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/video-bridge`, then
`feature/video-data`, from `main`; part 2 on `feature/video-screens` (see "Two parts")
**EGM review:** not run

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

### Two parts

Like items 13 to 25, this plan holds only what the UI overhaul does not touch (CLAUDE.md, the cycle, rule 10).

- **Part 1, this plan:** the fork pull request, the bridge's video commands, the camera frame push and the picture
  pull, the model types, the video call rules (the state table, wanted on and sending, asks and switch requests, the
  route rule, the heat cap), the camera controller, the picture renderer class, the item 25 edits (placing and
  answering with video, the call update's new fields, Telecom's call type, the words of the ringing and ongoing
  notifications), the fake core's video, and the frame copy benchmark (AC-22), which runs before part 2 starts.
  Nothing in part 1 opens a camera outside its tests, registers or starts anything, adds a permission or an activity,
  or changes a manifest, so nothing new shows.
- **Part 2:** the video call screen, the call window activity with picture-in-picture, the voice call screen's
  Camera button and switch request card, the ringing screen's video words, the video call buttons, the camera
  permission request, the manifest, the `DESIGN:` pull request for DESIGN §11, the screenshots and the hands-on runs.
  "Part 2" lists what it will hold; it goes back to the owner before it is built.
- **When:** part 2 is written once the overhaul is done and item 25's part 2 has merged (the call window moves item
  25's call screen, spec "Concerns"). Building either part starts after that, in the owner's own Claude Code session;
  nothing is built in this environment (owner, 2026-12-22). Part 1 is built after item 25's part 1 has merged, since
  it edits item 25's files and its fork pull request is rebased on item 25's two.

**Words used here.** The spec's words, and: **a frame** is one camera picture handed to the core; **a picture** is
one decoded picture of the other person's; **a stream** is one sender's pictures (`None` in a 1:1 call). `calls.rs`
is `core/zapfast/src/calls.rs`; `worker/calls.rs` is `core/zapfast/src/backend/worker/calls.rs`; other fork paths
are from `core/zapfast/src/`. **Item 25's plan** is [plan 040](../040-voice-calls/plan.md) (agreed, merged); its
names (`CallRepository`, `LiveCall`, `CallService`, `TelecomCalls`, `CallNotifications`, `CallRoutes`, the fork's
`VIDEO_CALLS_RING_HERE`) are used as it defines them.

### What part 1 needs from earlier items

- **Item 25's part 1** (plan 040, agreed): everything under `data/calls/`, `media/call/`, `notify/calls/` and
  `service/calls/`, the bridge's call commands and `FfiCall`, and its two fork pull requests, which this item's fork
  pull request is rebased on.
- **Item 13's part 1** (plan PR 58, agreed): `:core:data` depends on `:core:media`, so `:core:media` uses no
  `:core:data` type; the shared video types live in `:core:model`.
- **Item 14's part 1** (plan PR 59, agreed): `ProximityLock`, shared through item 25 ("Shared with item 14"); this
  item only releases it on the video call screen.
- **Item 21's part 1** (plan PR 89, agreed): first names (`data/Names.kt`) for the notes' words.
- **Item 23** (change 038): locked chats as item 25 applies them (`CallWho.locked`).

### What the fork already does (the fork's `android-core` at f3e6f0b)

Checked for the spec's "Core behaviour checked" and for this plan:

- **The camera:** `camera.rs` has `Source::open(id, budget, fps)` over a per-platform `backend::Camera`;
  `Source::read` converts each camera frame to I420 (`planar_to_i420` for a planar frame with one stride,
  `to_i420` for the rest), scales it into the step's size (`scale_into`) and answers `Read::Frame`, `Idle` or
  `Ended`. The Android backend (`#[cfg(target_os = "android")] mod backend`) lists nothing, has an empty
  `enum Camera {}`, and `open` fails with "This device has no camera ZapFast can open".
- **Capture:** `CameraCapture::start` runs `capture` on the `zapfast-camera` thread (`CAMERA_STARTUP` 20 s,
  `CAMERA_RELEASE` 2 s). `capture_frames` follows the step from `RateControl`, makes a new `CameraEncoder` on a new
  step, lets surplus frames go (`decimation`, `Cadence`), encodes each frame, builds it with
  `TimedVideoFrame::builder().data(..).timestamp(..).captured_at(..)` (no orientation set) and sends it on the
  `FrameLine` (`Queued`, `Full`, `Stopped`); then it makes a full-colour preview (`video::rgb_image`) as
  `VideoTick::Local` for every frame sent.
- **The line:** `FrameLine` (a bounded channel of 4) with a `Gate` that says which camera may send.
  `VideoPipeline::source()` gives the line's receiver while a camera runs, else a closed channel.
- **Their pictures:** `decode_remote` keeps one openh264 decoder per stream (at most `MAX_REMOTE_STREAMS`, 16), skips
  until a keyframe, reads `frame.orientation & 0x03`, turns and converts with `rgb_image` into `VideoTick::Remote` or
  `RemoteFrom { sender, image }`; a decode error sends `Lost`. `worker/calls.rs`' `call_frame` turns `Lost` into a
  keyframe request, `Local` and the pictures into `Event::CallVideo`, and the first picture into an `Event::Call`
  (`saw_remote_video`, `group_picture`).
- **The steps:** `video_rate.rs`' `TIERS` are 480p (854×480), 540p (960×540) and 720p (1280×720), all 25 frames a
  second, with ceilings of 600 kbps, 1.3 Mbps and 1.8 Mbps; `RateControl::restep` moves between them by the
  network and shares the setting through `RateShare`.
- **Placing and answering:** `Call::place`, `place_group`, `join_link` and `answer` start a `VideoPipeline` when the
  call carries video; a camera that will not start leaves the pipeline with no camera, with a warning, and the call
  goes on. `require_video` fails only when the pipeline itself cannot start.
- **Camera on and off:** `Command::SetCallCamera(bool)` runs `set_call_camera`: in a video call,
  `Call::set_camera` (`resume_camera` and `resume_video`, or `stop_video` and `pause_camera`); in a voice call,
  `upgrade_to_video`, which starts the pipeline, sets `video = true` and calls `accept_video(token, ..)` when a switch
  request waits, else `start_video(..)`; on an error, `abandon_video`.
- **Their camera:** `PeerVideoStateChanged { source, state, upgrade_token }` records a switch request
  (`peer_video_request`) only while `video` is false; an inactive state takes the request and calls
  `remote_video_stopped`. `CallUpdate` carries `video`, `camera_on`, `remote_video` (set by the first picture,
  cleared by their inactive state) and `video_requested`.
- **Commands not used on Android:** `RefreshCallDevices` and `SetCallCameraDevice`; the app chooses the camera.

### Fork requirement

One fork pull request on `Mrunal-Shah7/zapfast`, branch `android-core`, made by the owner from their computer
(CLAUDE.md), rebased on item 25's two and merged after them. This repository moves its submodule pointer once, in
`feature/video-bridge`. Desktop behaviour stays unchanged: every change is behind `#[cfg(not(feature = "desktop"))]`
or a command the desktop never sends. It touches `camera.rs`, `video_seam.rs` (new), `calls.rs`, `video_rate.rs`,
`backend.rs`, `backend/worker.rs`'s command dispatch and `worker/calls.rs`.

**Step 0, before any code (spec fork point 2's first assumption).** Read `whatsapp-rust`'s `TimedVideoFrame` builder
at the revision `Cargo.lock` pins and record in `build.md` whether it sets the orientation field on a sent frame.
If it does, points 1 to 9 stand as written. If it does not, the fallback in point 3 applies (plan question 2), and
nothing outside the fork changes.

1. **`video_seam.rs` (new, core build only):** `pub struct VideoSeam`, made with `pub fn install() ->
   Arc<VideoSeam>` (the one already installed if there is one, `OnceLock::get_or_init`, as item 25's audio seam) and
   read with `installed() -> Option<Arc<VideoSeam>>`. It holds two things:
   - **The camera queue:** `push(frame: CameraFrame)` with `CameraFrame { width: u32, height: u32, rotation: u16,
     y: Vec<u8>, u: Vec<u8>, v: Vec<u8>, y_row: u32, uv_row: u32, uv_pixel: u32 }` (CameraX's `YUV_420_888` planes
     as given, with their row strides and the chroma pixel stride, 1 or 2). It never waits: a queue of 2, a full queue
     drops the oldest frame. `take(timeout) -> Option<CameraFrame>` waits for the next one (used by the camera
     backend). `rotation` is 0, 90, 180 or 270; any other value is taken as 0.
   - **The picture store:** `put(stream: Option<String>, picture: Picture)` with `Picture { width: u32, height: u32,
     rotation: u16, y: Vec<u8>, u: Vec<u8>, v: Vec<u8>, seq: u64 }` (tight I420 planes, `seq` from one counter) and
     `latest(stream: Option<&str>) -> Option<Picture>`, which answers the newest picture only if its `seq` is newer
     than the one this call last answered for that stream; `clear()` at a call's end. At most
     `MAX_REMOTE_STREAMS` streams; a 17th replaces the one updated longest ago.
   - **Loopback** (for AC-22 only): `set_loopback(on)`; while on and no call is registered, each pushed frame is
     repacked and put into the store as stream `None`, so the benchmark measures both copies without a call. During a
     call it does nothing.
2. **`camera.rs`, the Android backend:** `list()` answers one entry, `"app"`, when the seam is installed (else none);
   `Camera::open(_, budget, fps)` succeeds when the seam is installed and answers `Mode { width, height, fps, pixel:
   I420 }` from the first frame taken (waiting up to `CAMERA_STARTUP`), else fails as today. `read` takes the next
   frame (waiting at most 1 s, else answers no frame, which the capture loop reads as `Idle`), repacks its planes into
   one tight I420 buffer (row and pixel strides respected) and calls the converter with `Pixel::I420`. A frame of a
   new size changes the `Mode`, which the capture loop already handles as a new size. Frames that stop arriving leave
   `read` answering `Idle`; nothing is signalled to the other person (spec fork point 1).
3. **Rotation (spec fork point 2):** `read` keeps each frame's `rotation` with it; `capture_frames` sets the sent
   frame's orientation from it (`orientation = (4 - rotation / 90) % 4`, the inverse of `video::orientation_turns`,
   so the core's own decoder turns it back upright; pinned by a round-trip test). **The fallback**, if step 0 finds no
   way to set the field: the camera backend turns each frame upright before converting it (a quarter turn of the I420
   planes), the orientation stays 0, and a rotation change is a new size, which costs a new encoder and a keyframe;
   `build.md` records it.
4. **The cap (spec fork point 3):** `RateShare` gains `cap: AtomicUsize` (the largest tier index, default
   `TIERS.len() - 1`); `RateControl::restep` never steps above it and steps down to it at once when it is lowered.
   `Command::SetVideoCap(usize)` (core build only) stores it. The frame rate is the app's: the capture loop already
   follows the rate frames arrive at.
5. **Pictures for the bridge (spec fork point 4):** in the core build, `decode_remote` puts each decoded picture into
   the seam's store as tight planes (`DecodedYUV`'s planes copied row by row) with `rotation =
   orientation_turns(orientation) * 90` and no turning or colour conversion, and sends `VideoTick::RemoteArrived {
   sender: Option<String> }` (new, core build only) in place of `Remote` and `RemoteFrom`; `call_frame` handles it as
   it handles those two (`saw_remote_video`, `group_picture`, the first picture's `Event::Call`) and emits no
   `Event::CallVideo`. `capture_frames` makes no `VideoTick::Local` in the core build. The store is cleared when the
   pipeline shuts down.
6. **Starting with the camera off (spec fork point 5):** `Command::SetCallStartCamera(bool)` (core build only,
   default on) is kept by the worker and passed to `place`, `place_group`, `join_link` and `answer`. Off: the
   pipeline starts with no `CameraCapture` and `camera_wanted` false; `VideoPipeline::source()` gives the line's
   receiver even with no camera (in the core build), so the call carries video with nothing queued; and right after
   the handle exists the call sends `stop_video()`, so their phone shows the owner's camera off. A later
   `SetCallCamera(true)` runs `set_camera(true)` as today.
7. **Their camera apart from their pictures (spec fork point 6):** `Call` gains `peer_camera: bool`, set true by
   their signalled `Enabled` state or a switch request, false by an inactive state, and never by pictures; `CallUpdate`
   gains `peer_camera`. `remote_video` keeps its meaning.
8. **Asks (spec fork point 7):** `Gate` gains `held: bool`; `FrameLine::send` drops a frame while it is set (counted
   as `Held`, not `Full`). `upgrade_to_video` with no switch request waiting sets `upgrade_pending` and the gate's
   `held` before `start_video`; their `Enabled` state clears both, so frames flow. While `upgrade_pending` is set,
   `set_camera(false)`, their inactive state, or an `UpgradeCancel` sends `stop_video()` and runs `abandon_video`,
   which sets `video` false, so a later switch request is recorded. `CallUpdate` gains `asking: bool`
   (`upgrade_pending`).
9. **Video offers ring here (spec fork point 8):** `VIDEO_CALLS_RING_HERE` becomes `true` in both builds (item 25's
   switch), so a 1:1 video offer rings as a call; a video offer while another call is up, or with ringing turned off,
   still goes to `ring_on_phone_only` as item 25 made it.
10. **Tests in the fork** (`--no-default-features --features core`, unless named):
    `seam_frames_reach_the_capture_loop`, `seam_repacks_each_stride_and_pixel_stride`, `seam_push_never_waits`,
    `seam_install_twice_keeps_the_first`, `a_new_frame_size_is_a_new_mode`, `frames_stopping_sends_nothing`,
    `orientation_round_trips_through_the_core_decoder` (each rotation, encoded and decoded by the core's own path),
    `the_cap_holds_the_tier_down_and_steps_down_at_once`, `remote_pictures_reach_the_store_as_planes_with_rotation`,
    `latest_answers_once_per_picture_and_per_stream`, `the_store_keeps_sixteen_streams`, `no_local_preview_in_core`,
    `a_call_starts_with_the_camera_off_and_sends_nothing` (placed, answered, group, link),
    `peer_camera_follows_signals_not_pictures`, `nothing_is_sent_while_an_ask_waits`,
    `a_withdrawn_or_lapsed_ask_returns_to_voice_and_a_later_request_is_seen`, `a_1to1_video_offer_rings`,
    `busy_and_ringing_off_video_offers_stay_phone_only`, `loopback_only_without_a_call`,
    `no_camera_is_opened_at_any_phase` (item 25's fake device layer); under `--features desktop`, the existing call
    and camera tests, unchanged.
11. **Checks:** `cargo clippy` and `cargo test` for both feature sets, as the fork's CI does.

### Bridge contract (`rust/zapfast-ffi/src/`)

- **`api.rs`:**
  - `FfiCommand::StartCall` gains `video: bool` and `camera: bool`; `AnswerCall` gains `camera: bool`; new
    `SetCallCamera { on: bool }` and `SetVideoCap { cap: FfiVideoStep }` with `FfiVideoStep { P480, P540, P720 }`;
  - `FfiCall` gains `camera_on: bool` (the core's `camera_on`), `peer_camera: bool`, `remote_video: bool` and
    `asking: bool`; `video` and `video_requested` are item 25's;
  - `FfiCameraFrame` and `FfiPicture` as the seam's `CameraFrame` and `Picture` (above), with `stream:
    Option<String>` on neither; `Debug` for both prints the size, rotation and `seq` only.
- **`core.rs`:** `send` handles `StartCall` as item 25 does, first sending `Command::SetCallStartCamera(camera)`;
  `AnswerCall { camera }` sends `SetCallStartCamera(camera)` then `AnswerCall`. The worker takes commands in order, so
  the flag is set before the call starts. `spawn` calls `video_seam::install()` beside item 25's audio seam.
- **`map.rs`:** `SetCallCamera` and `SetVideoCap` map one to one (`P480` → 0, `P540` → 1, `P720` → 2) and are listed
  in `exposed()`; `call()` fills the four new fields. `SetCallCameraDevice` and `RefreshCallDevices` stay unmapped.
- **`video.rs`** (new; `lib.rs` gains `mod video;`): `ZapCore` exports `call_push_camera(frame: FfiCameraFrame)`,
  `call_latest_picture(stream: Option<String>) -> Option<FfiPicture>` and `call_video_loopback(on: bool)`, each
  passing to the installed seam. The planes cross as `Vec<u8>` (a Kotlin `ByteArray`, one copy each way). With no
  seam installed they do nothing and answer `None`.
- **`logging.rs`:** item 25's scrubber already masks call ids; unchanged.
- **Tests (`tests.rs`):** `video_commands_map`, `start_call_sends_the_start_camera_first`,
  `answer_sends_the_start_camera_first`, `cap_maps_each_step`, `call_update_maps_the_video_fields`,
  `frames_of_each_stride_and_rotation_pass_in`, `latest_picture_answers_once_and_per_stream`,
  `no_seam_answers_none`, `debug_hides_picture_contents`, `restart_keeps_one_video_seam`.

### Modules

- **`:core:model`:** the video types (below).
- **`:core:bridge`:** the commands, `VideoPort` and its mapping.
- **`:core:data`:** the rules with no Android camera, GL or power classes, under `data/calls/video/`.
- **`:core:media`:** `CameraController`, `PictureRenderer` and `PowerHeatSource`, under `media/video/`.
  `core/media/build.gradle.kts` gains `androidx.camera:camera-core`, `camera-camera2` and `camera-lifecycle`.
- **`:core:notifications`, `:service`:** item 25's files, edited.
- **`:feature:calls`:** nothing in part 1.

### Files that change

Part 1 only. Roots as in item 25's plan (`model/`, `bridge/`, `data/`, `testing/`, `media/`, `notify/`,
`service/`). Tests sit under each module's `src/test/kotlin/`, in the same package.

| File | Change |
|---|---|
| `core/zapfast` | submodule pointer moved once, to the fork's merge of this item's pull request |
| `rust/zapfast-ffi/src/api.rs`, `core.rs`, `map.rs`, `video.rs` (new), `lib.rs`, `tests.rs` | "Bridge contract" |
| `model/Calls.kt` (item 25) | edited: `LiveCall` gains `cameraOn`, `peerCamera`, `remoteVideo`, `asking` |
| `model/Video.kt` | new: "Model" |
| `bridge/CoreBridge.kt` | edited: `val video: VideoPort` |
| `bridge/VideoPort.kt` | new: `interface VideoPort { fun push(frame: CameraFrame); fun latest(stream: String?): Picture?; fun loopback(on: Boolean) }` |
| `bridge/RealCoreBridge.kt`, `bridge/CallMappers.kt` (item 25) | edited: the new fields and commands; the port over the exports |
| `testing/FakeCoreBridge.kt`, `testing/FakeVideoPort.kt` (new), `testing/TestPictures.kt` (new) | edited and new: "The fake core" |
| `data/calls/CallRepository.kt` (item 25) | edited: "Placing and answering with video" |
| `data/calls/video/VideoView.kt`, `VideoCamera.kt`, `VideoAsks.kt`, `VideoRoutes.kt`, `HeatCap.kt`, `PictureWatch.kt`, `VideoModule.kt` | new: the sections named after them |
| `data/calls/CallRoutes.kt` (item 25) | edited: the starting route takes the call's video ("Video routes") |
| `media/video/CameraController.kt`, `FrameCopier.kt`, `PictureRenderer.kt`, `PictureTransform.kt`, `PowerHeatSource.kt` | new: "The camera", "The renderer", "Heat" |
| `media/MediaModule.kt` | edited: binds `CameraController` and `PowerHeatSource` as `HeatSource` |
| `android/core/media/build.gradle.kts`, `android/gradle/libs.versions.toml` | edited: CameraX, the latest stable release at build time, recorded in `build.md` |
| `service/calls/TelecomCalls.kt`, `CallService.kt` (item 25) | edited: "Telecom and the service" |
| `notify/calls/CallNotifications.kt` (item 25), `android/core/notifications/src/main/res/values/strings.xml` | edited: "Words" |
| `android/core/bridge/src/androidTest/kotlin/com/xenostar/zapfast/core/bridge/FrameCopyBenchmark.kt` | new: "The frame copy benchmark" |
| `scripts/phone-tests.ps1` | edited: `-Benchmark` ("The frame copy benchmark") |
| `docs/system-review/04-media-voice-and-expressions.md`, `06-calls.md`, `08-notifications-and-system.md`, `10-platform.md` | edited: the new files, the fork change, the planned-changes rows |
| `TRD.md` | edited: "Document edits" |
| `CLAUDE.md` | edited: the test counts, the benchmark's command |
| `docs/changes/042-video-calls/build.md`, `docs/handover.md`, `docs/triage.md` | new and edited, as every build does |

Migrations: none.

### Model (`model/Video.kt`)

- `enum class VideoStep(val shortSide: Int) { P480(480), P540(540), P720(720) }`.
- `data class VideoCap(step: VideoStep, fps: Int)`; `null` where a cap is used means the camera is off for heat.
- `enum class HeatLevel { None, Light, Moderate, Severe, Critical, Emergency, Shutdown }`, from
  `PowerManager.THERMAL_STATUS_*`; `interface HeatSource { val level: StateFlow<HeatLevel> }`.
- `enum class Lens { Front, Back }`.
- `class CameraFrame(width: Int, height: Int, rotation: Int, y: ByteArray, u: ByteArray, v: ByteArray, yRow: Int,
  uvRow: Int, uvPixel: Int)` and `class Picture(width: Int, height: Int, rotation: Int, y: ByteArray, u: ByteArray,
  v: ByteArray, seq: Long)`; plain classes (no `equals` over the arrays); `toString` prints the size and rotation
  only. `Picture.isHd` is `min(width, height) >= 720`.
- `LiveCall`'s new fields: `cameraOn` (the core is capturing), `peerCamera` (their camera as their phone signals
  it), `remoteVideo` (a picture of theirs has arrived since their camera last went on), `asking` (an ask waits).

### Placing and answering with video (`CallRepository`, item 25's)

- **`place(chat, video: Boolean)`**: item 25's checks in order; placed, it sends `StartCall { video, camera = video
  }`. Part 2 asks for the camera before `place`; refused, part 2 calls `place(chat, video = false)` (spec "Placing a
  video call").
- **`answer(camera: Boolean)`**: sends `AnswerCall { camera }`; part 2 passes `camera = false` when the camera was
  refused.
- **`setCamera(on: Boolean)`**: sends `SetCallCamera { on }` once per change; only `VideoCamera` calls it.
- **The session** carries the new `LiveCall` fields; `CallSession` gains `video: VideoView?` (below), `null` in a
  call with no camera ever on.
- **Calls list:** `CallEntry.video` is the core's log (spec "Placing a video call"'s assumption); the build checks on
  the phone that a call that turned into video is logged as video and records it in `build.md`; the row shows what
  the core logs either way.

### The state table (`VideoView.kt`)

`fun videoView(call: LiveCall, wanted: Boolean, sending: Boolean, held: Boolean, placedWithVideo: Boolean,
pictureAge: PictureAge, swapped: Boolean): VideoView` is the spec's table, one branch per row, in the table's order
(the first row that matches wins). `VideoView(screen: CallScreen, big: Pane, corner: Pane?, words: VideoWords)`:

- `enum class CallScreen { Voice, Video }`; `sealed interface Pane { Theirs; Mine; TheirPhoto; MyPhotoCameraOff;
  MyCameraOrPhoto }` (`MyCameraOrPhoto` is the owner's camera while `wanted`, else the photo with `videocam_off`);
  part 2 draws the lock icon in place of every photo when `CallWho.locked`.
- `sealed interface VideoWords { State; ConnectingVideo; Asking; TheirCameraOff; Timer(hd: Boolean); VideoPaused;
  OnHold }`; `Timer.hd` is the newest picture's `isHd`.
- `PictureAge` (from `PictureWatch`): `None` (no picture since their camera went on), `Fresh`, `Stale` (none for
  `PAUSED_AFTER_MS = 5_000`). "Connecting video…" is shown for `peerCamera && pictureAge == None` for up to 5 seconds
  from their camera going on; after that it is the "only their camera" row with their photo until a picture comes,
  never "camera is off" (spec AC-2).
- **The screen** is `Video` when `wanted || call.peerCamera || (placedWithVideo && !call.phase.isAnswered)` or a
  held call was on the video screen; else `Voice`. It follows "wanted on" and their camera, never `sending` (spec
  "The camera").
- **The swap:** `swapped` exchanges `big` and `corner` only in the "both cameras on" row; `VideoCamera` resets it
  when either camera goes off.

### Wanted on and sending (`VideoCamera.kt`)

`class VideoCamera(calls: CallRepository, heat: HeatCap, clock, @ApplicationScope scope)`, `@Singleton`, one per
call (reset when the session goes). State:

- `wanted: StateFlow<Boolean>`; `lens: StateFlow<Lens>` (`Front` at each call's start); `onScreen` from part 2's
  `fun callShown(shown: Boolean)` (the video call screen or the PiP window on screen, the screen on).
- **Sending** is `wanted && onScreen && !held && heat.cap.value != null` (spec's four conditions). Each change of
  sending calls `calls.setCamera(sending)`, except while `call.asking`: then a pause (`onScreen` false, held) sends
  nothing, since the core holds frames until they accept; if they accept while paused, it sends
  `setCamera(false)` at once, so the rule "every change in sending reaches the core" holds.
- **Turning wanted on:** `fun turnOn(): TurnOn` (`sealed interface TurnOn { On; TooHot; NoCamera }`): at critical
  heat answers `TooHot` and changes nothing (part 2 shows the note); with no camera on the phone answers `NoCamera`;
  else sets `wanted`.
- **Turning wanted off:** `fun turnOff()`, and by itself: an ask that lapses (`VideoAsks`), heat reaching critical
  (`HeatCap`), `CameraController` reporting `InUse` or `Failed` (part 2 shows the snackbar), the call ending.
- **At answer and place:** `wanted` starts as the `camera` flag sent with `StartCall` or `AnswerCall`.
- **Switching lens:** `fun switchLens()` changes `lens` only; `CameraController` restarts on the other lens while
  `sending` stays as it was, so the core is not told (spec AC-5). A phone with one camera has no badge (part 2 reads
  `CameraController.lenses`).

### Asks and switch requests (`VideoAsks.kt`)

- **An ask** starts when `wanted` turns on in a call where `!call.video || (!call.cameraOn && !call.peerCamera)`
  and the core answers `asking`. `ASK_LAPSE_MS = 60_000` from the first update with `asking`: on lapse, `turnOff()`
  and the note `DidNotSwitch` for `NOTE_MS = 4_000`. Their `peerCamera` turning on first wins: the ask ends with no
  note (spec "answered at 59 s"). `asking` turning false with no `peerCamera` and no `turnOff()` from the owner
  (their app ended it) shows the same note. `setCamera(true)` answered by an `Event::Error` for the generation shows
  `CouldNotSwitch` (part 2's snackbar) and turns `wanted` off.
- **A switch request:** `request: StateFlow<Boolean>` is `call.videoRequested && !wanted && !dismissed`; `fun
  notNow()` sets `dismissed` for this request, cleared when `videoRequested` turns false; `fun switch()` is
  `turnOn()`, which the core turns into `accept_video`. The first of `switch` and `notNow` wins; the other does
  nothing until the next request.

### Video routes (`VideoRoutes.kt`, `CallRoutes.kt`)

`class VideoRoutes` decides the route on three moments, through item 25's `TelecomCalls.requestRoute`:

- **At start** of a call placed or answered with video: a connected Bluetooth or wired route if there is one, else
  the speaker; ZapFast chose it.
- **On the video screen showing** in an active call that was on the voice screen: the earpiece moves to the speaker
  unless the owner picked the earpiece with the route button during this call (`pickedByOwner`, set by part 2's
  route button through `fun ownerPicked(route)`); ZapFast chose it.
- **On the voice screen showing again:** the speaker moves to the earpiece only if ZapFast chose the speaker; a
  route the owner picked stays.
- Item 25's `CallService` holds `ProximityLock` only while the voice screen shows (`CallSession.video?.screen !=
  Video`), the route is the earpiece and the call is answered.
- The assumption that Android's own speaker choice for a video call never overrides these rules is checked in part
  2's hands-on run on both phones (AC-11); if it does, `VideoRoutes` requests its route again once after Android's
  change and `build.md` records it.

### Heat (`HeatCap.kt`, `media/video/PowerHeatSource.kt`)

- **`PowerHeatSource`:** `PowerManager.addThermalStatusListener` on the main executor while a call session is up
  (part 2 starts and stops it with the session), mapped to `HeatLevel`; `currentThermalStatus` at start.
- **`HeatCap(source: HeatSource, clock, scope, base: VideoStep)`**, `val cap: StateFlow<VideoCap?>`:

  | Level | Cap |
  |---|---|
  | `None`, `Light` | `base` (540p; 720p for a phone AC-17 raises), 25 |
  | `Moderate` | 480p, 25 |
  | `Severe` | 480p, 15 |
  | `Critical` and higher | `null` (the camera off) |

  A higher level applies at once; a lower one only after it has held for `RAISE_AFTER_MS = 30_000` with no higher
  level between. Each change sends `SetVideoCap` through the bridge. `cap` turning `null` calls `VideoCamera`'s
  `turnOff()` with the note `TooHot` for `HOT_NOTE_MS = 6_000`.
- **`base`** comes from `VideoBase`: `P540`, or `P720` for a phone listed in `RAISED_PHONES` (pairs of
  `Build.MANUFACTURER` and `Build.MODEL`), empty until AC-17's runs fill it (spec "Raising the cap").

### Pictures (`PictureWatch.kt`)

`class PictureWatch(port: VideoPort, clock)`: part 2 calls `fun poll(): Picture?` from the renderer's frame loop at
most 30 times a second (`MIN_POLL_MS = 33`, a faster call answers `null` without asking the core) while their picture
is on screen; it keeps the newest picture's time and size and answers `age` (`PictureAge`) and `hd`. A call's end
resets it.

### The camera (`media/video/CameraController.kt`, `FrameCopier.kt`)

`class CameraController(context, port: VideoPort)`, `@Singleton`:

- `val lenses: Set<Lens>` from `ProcessCameraProvider.availableCameraInfos`.
- `fun bind(owner: LifecycleOwner, lens: Lens, cap: VideoCap, preview: Preview.SurfaceProvider?): Started`
  (`sealed interface Started { Ok; InUse; Failed }`) binds two use cases to `owner` (part 2's call window):
  `Preview` (to `preview`, part 2's `PreviewView`, which mirrors the front lens on the owner's screen only), and
  `ImageAnalysis` with `OUTPUT_IMAGE_FORMAT_YUV_420_888`, `STRATEGY_KEEP_ONLY_LATEST` and a `ResolutionSelector` of
  16:9 with the cap's size (854×480, 960×540, 1280×720; `FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER`). A different cap
  binds again (plan question 3). `CameraState` errors map `ERROR_CAMERA_IN_USE` and `ERROR_MAX_CAMERAS_IN_USE` to
  `InUse`, the rest to `Failed`, also mid-call (`state: StateFlow<Started>`).
- **The analyzer** runs on one background executor: a gate hands over at most `cap.fps` frames a second (from
  `ImageProxy.imageInfo.timestamp`); each handed frame goes through `FrameCopier`, which copies the three planes'
  `ByteBuffer`s into three reused `ByteArray`s as they are (row and pixel strides kept), with
  `imageInfo.rotationDegrees` as the rotation, and calls `port.push`. The `ImageProxy` is closed in a `finally`.
- **`fun unbind()`** unbinds both use cases. The camera opens only between `bind` and `unbind`, and part 2 binds only
  while the call screen or PiP window is on screen and `sending` (spec "The camera").
- **Back lens:** `rotationDegrees` already accounts for the lens; the front lens's frames are sent as the sensor
  gives them (not mirrored), so the other person sees the owner the right way round (spec "The camera"), checked by
  AC-16.

### The renderer (`media/video/PictureRenderer.kt`, `PictureTransform.kt`)

- **`PictureRenderer`:** a GL ES 3 class for part 2's `AndroidExternalSurface`: three `GL_R8` textures, a
  vertex and a fragment shader converting BT.601 limited range YUV to RGB (openh264's output), `fun draw(picture:
  Picture?, viewWidth, viewHeight, dim: Boolean)`; `null` redraws the last picture; `dim` draws it at 40 %
  (the "Video paused" row). Textures are reallocated only when the size changes.
- **`PictureTransform`:** a pure function from the picture's size and rotation and the view's size to the vertex
  matrix, filling the view and cropping (centre crop), with the rotation applied; unit-tested without GL.

### Telecom and the service (item 25's `TelecomCalls.kt`, `CallService.kt`)

- **`TelecomCalls`:** `registerAppWithTelecom(CAPABILITY_BASELINE or CAPABILITY_SUPPORTS_VIDEO_CALLING)`;
  `addCall` and `answer` use `CALL_TYPE_VIDEO_CALL` for a call placed or offered with video, else
  `CALL_TYPE_AUDIO_CALL`. A call that turns into video or back keeps the type it began with unless `core-telecom`'s
  `CallControlScope` offers a way to change it at build time, in which case the type follows the screen (plan
  question 4); `build.md` records which.
- **`CallService`:** no `camera` foreground-service type, since the camera opens only while the call window is on
  screen (resumed or in PiP), which Android counts as in use; part 2's hands-on run checks that the camera works in
  PiP on both phones (AC-12). If a phone refuses it, the service adds `FOREGROUND_SERVICE_TYPE_CAMERA` with
  `startForeground` while the call window is on screen only, never from the background, and the manifest gains the
  type and `FOREGROUND_SERVICE_CAMERA` (spec "Permissions"'s assumption); `build.md` records it.
- The ongoing notification's text follows `CallSession.video?.screen` (below).

### Words

In `:core:notifications`' `strings.xml`: `call_incoming_video` ("Incoming video call") on the ringing notification of
a video offer, and `call_ongoing_video` ("Ongoing video call") on the ongoing notification while the video screen
would show; item 25's `call_phone_only_video` stays for the cases item 25 keeps. The screens' words come with part
2, in `:feature:calls`.

### The fake core (`testing/`)

- `FakeCoreBridge` records `SetCallCamera`, `SetVideoCap`, `StartCall`'s and `AnswerCall`'s flags; `emitCall(…)`
  takes the four new fields.
- `FakeVideoPort` records pushed frames and serves queued pictures; `TestPictures.moving(step, frame)` draws a moving
  colour bar picture at each step's size (tight I420), so part 2's screenshots use no real picture.
- Helpers for the spec's fake core cases: their camera off and on, a switch request made and withdrawn, an ask
  answered, withdrawn and lapsed, pictures that stop, `CouldNotSwitch` and the camera failing.

### Logging

`VideoCamera`, `VideoAsks`, `HeatCap` and `CameraController` log one line per change through `ZapLog` with the kind,
the step, the heat level and the outcome only ("video: sending on", "video: ask lapsed", "video: cap 480p 15",
"video: camera in use"); no picture, frame contents, generation, id, chat, name or number (F-SEC-8, AC-20).

### The frame copy benchmark (AC-22)

- **`FrameCopyBenchmark`** (androidTest in `:core:bridge`, annotated `@FrameCopyBench`, run on the real core with no
  network): loopback on; for 540p and 720p, 750 frames at 25 frames a second: Kotlin copies drawn `ImageProxy`-shaped
  planes with a row stride of `width + 64` and a chroma pixel stride of 2 (what both phones' cameras give), pushes
  them, and pulls each picture back, on two threads at once (both ways). It records the median and 95th percentile
  time per push and per pull and the heap and native memory before and after, writes them to the test's output, and
  fails if the 95th percentile of push plus pull is over 16 ms (TRD TR-4's threshold; a frame at 25 frames a second
  has 40 ms).
- **`scripts/phone-tests.ps1 -Benchmark`** runs only that class (the runner's `annotation` argument); a plain run
  leaves it out (`notAnnotation`). It takes the phone offline as every run does.
- **When:** at the end of `feature/video-bridge`, on both phones, before part 2 is written. Over budget: part 2 waits
  and the transport changes first (direct `ByteBuffer`s through a JNI function beside UniFFI, plan question 5's
  fallback), with the plan updated in the same commit.

### Order of work

For the owner's Claude Code session, at the time "When" gives.

1. **Step 0** of "Fork requirement" (the orientation field), recorded in `build.md`.
2. **The fork pull request**, from the owner's computer, rebased on item 25's two.
3. **`feature/video-bridge`:** the submodule move, "Bridge contract" with its tests, `model/`, `CoreBridge`,
   `VideoPort`, `RealCoreBridge`, the fakes, and the benchmark with `-Benchmark`. Checks: the core build and the Rust
   checks; then `:core:model`, `:core:bridge` and `:core:testing`; then everything; then the benchmark on both
   phones (the owner told first: the phone is offline about 3 minutes).
4. **`feature/video-data`:** `data/calls/video/` with its tests, the `CallRepository` and `CallRoutes` edits,
   `media/video/`, `TelecomCalls`, `CallService`, the notification words, the system reviews and the "Document
   edits". Still nothing registered, started or opened.
5. **Part 2:** written at the time "When" gives, agreed, then built.

### Risks

- **The orientation field** (step 0): if the library cannot set it, the fallback turns frames on the phone's core
  thread at each rotation, which costs a keyframe; the round-trip test pins the mapping either way, and AC-16 checks
  WhatsApp's phone app. Riskiest step: 1.
- **The frame copy** (two copies each way at up to 1280×720 and 25 frames a second): measured by the benchmark
  before any screen is built.
- **CameraX on two makers' phones** (sizes offered, the camera taken by another app, the front lens): the
  `ResolutionSelector` fallback and the `InUse` mapping cover what is known; AC-16's run checks both phones.
- **The camera in PiP** without a `camera` foreground-service type: see "Telecom and the service".
- **The seam's capture loop waits on the app:** `read` waits at most 1 s and answers `Idle`, so a stopped camera
  never holds the capture thread past `CAMERA_RELEASE`; pinned by `frames_stopping_sends_nothing`.
- **The fork pull request's order:** it touches `calls.rs` and `worker/calls.rs`, which item 25's pull requests also
  touch; it is rebased on both, and its tests run after the rebase.
- **Heat while decoding:** decoding their picture is not capped (spec "Risks and limits"); AC-17 measures it.

### Proof

These are the criteria part 1 can show. AC-1, AC-3, AC-4, AC-5, AC-7, AC-12, AC-16, AC-17, AC-19, AC-21 and AC-23,
and the hands-on part of the rest, come with part 2. Tests that wait use `TestScope`'s virtual time and a fixed
`Clock`.

| Criterion | Shown by |
|---|---|
| AC-2 (data) | `VideoViewTest`: one test per table row, the first matching row wins, a locked chat in each (`CallWho.locked` passed through), "Connecting video…" for 5 s then the photo, never `TheirCameraOff` while `peerCamera` |
| AC-6 (data) | `VideoCameraTest`: sending from the four conditions; each turn-off reason; `InUse` and `Failed`; sending again on screen with the last lens; nothing opened off screen (`FakeCameraController`) |
| AC-8 (data) | `CallNotificationsTest` (item 25's, extended): "Incoming video call" for a video offer; the phone-only video text kept for busy and ringing off |
| AC-9 (data) | `CallRepositoryTest.answerSendsTheCameraFlag`; `CallNotificationsTest.ongoingFollowsTheScreen` |
| AC-10 (data) | `VideoAsksTest`: answered, withdrawn, lapsed at 60 s, answered at 59 s, ended by their app, `CouldNotSwitch`; a later request after each; Switch, Not now, withdrawn, the camera button after Not now, Switch and Not now together; the pause rule while asking |
| AC-11 (data) | `VideoRoutesTest`: each moment, owner picked and ZapFast chose; `CallServiceTest.noProximityOnTheVideoScreen` |
| AC-13 | `HeatCapTest` on a fake `HeatSource`: each level, 10 s and 30 s lower, critical turns the camera off with the note, `turnOn` at critical answers `TooHot`; `VideoBaseTest` |
| AC-14 (data) | `VideoCameraTest.holdStopsAndResumes` (wanted kept, sends again only if wanted and on screen) |
| AC-15 | the bridge tests |
| AC-18 | the fork tests |
| AC-20 | `VideoLoggingTest` in `:core:model` (`toString`s); `debug_hides_picture_contents`; item 25's `scrubber_masks_call_ids` |
| AC-22 | `FrameCopyBenchmark` on both phones, recorded in `build.md` |
| (camera) | `FrameCopierTest` (each stride and pixel stride, the rotation passed, the proxy always closed); `CameraControllerTest` (Robolectric: the selector's sizes per cap, the gate's rate, the error mapping) |
| (renderer) | `PictureTransformTest` (each rotation, portrait and landscape views, the crop) |

Commands: the core build and the Rust checks; then, module by module, compile, detekt and unit tests for
`:core:model`, `:core:bridge`, `:core:testing`, `:core:data`, `:core:media`, `:core:notifications` and `:service`;
then `spotlessCheck detekt lint test verifyRoborazziDebug`; then `.\scripts\phone-tests.ps1 -Benchmark` on both
phones.

Hands-on: none in part 1 beyond the benchmark; part 2 holds AC-16, AC-17 and AC-19.

### Part 2

Written at the time "When" gives. It will hold:
- **the call window:** `CallActivity` in its own task (`taskAffinity`, `launchMode="singleTask"`,
  `supportsPictureInPicture`, `resizeableActivity`), holding both call screens, with item 25's call screen moved into
  it from `MainActivity`; `setAutoEnterEnabled` only while the video screen shows; PiP's `RemoteAction`s for Mute and
  End; `ServiceCallIntents.openCall()` pointed at it; no other ZapFast screen enters PiP while a call is up;
- **the screens:** the video call screen (corner preview with drag, snap and swap, the controls' hiding, rotation),
  the voice call screen's Camera button and switch request card, the ringing screen's video words and Answer icon,
  the video buttons in the conversation's top bar, contact info, New call and the Calls rows, after a `DESIGN:` pull
  request for DESIGN §11's lines;
- **the camera permission request** with the microphone's, and binding `CameraController` and `PictureRenderer` to
  the window;
- **starting** `VideoCamera`, `VideoAsks`, `VideoRoutes`, `HeatCap` and `PowerHeatSource` with the call session;
- **the manifest:** `CAMERA`, `<uses-feature android:name="android.hardware.camera.any" android:required="false">`,
  and `CallActivity`;
- **the screenshots** and the hands-on runs (AC-16, AC-17, AC-19's rules), with the checks under "Risks" and
  `RAISED_PHONES` filled from AC-17.

### Document edits

In `feature/video-data` (plan question 6):
- **TRD §7.10 "Video":** the `ImageAnalysis` target follows the cap (854×480, 960×540, 1280×720) in place of
  640×480; the cap table in place of "480p at 15–24 fps" and "360p/12 fps at moderate"; frames as YUV planes with
  their strides, repacked in the core; `call_latest_picture(stream)` in place of `call_latest_remote_frame()`; PiP on
  the call window (`CallActivity`) in place of `MainActivity`.
- **TRD §4.2:** the seam is `VideoSeam` (`video_seam.rs`), not `CameraSource`.
- DESIGN §11's lines go in part 2's `DESIGN:` pull request.

### Rejected alternatives

- **Repacking the planes in Kotlin before the push:** one tight copy crosses, but the repack runs on the analyzer
  thread in Kotlin, slower than Rust's; the core's capture thread repacks.
- **Passing `ByteBuffer`s straight through JNI** from the start: no array copy, but a second binding beside UniFFI;
  kept as the benchmark's fallback.
- **Full-colour pictures in events** (the desktop path): TRD T-02 rules it out.
- **A seam for encoded frames** (MediaCodec): spec "Alternatives considered".
- **Changing `StartCall` and `AnswerCall` in the core's command list:** the desktop builds those commands in its own
  files; a separate `SetCallStartCamera` keeps the desktop unchanged.
- **The core opening the camera through the NDK** (`ACameraManager`): spec "Alternatives considered".
- **The camera bound to the service's lifecycle:** it would let the camera run with nothing on screen, which the
  spec rules out.
- **Capturing at 720p always and letting the core scale down:** fewer rebinds, but more work per frame at moderate
  and severe heat, where the cap is meant to cool the phone (plan question 3).

## Questions for the owner

1. **EGM review of this plan** (a second opinion from fresh reviewers who haven't seen our work; the review tool is
   added to this session only): run it before you agree the plan? Recommendation: yes.
2. **If WhatsApp's library can't set the picture's rotation** (step 0 checks this first): use the fallback, where
   ZapFast turns each frame upright itself, rather than changing the WhatsApp library outside the fork?
   Recommendation: yes. Turning the phone then costs the other person a short blur while a new keyframe arrives, and
   no second pull request outside the fork is needed.
3. **The camera's size follows the heat steps.** When the picture quality steps down for heat, ZapFast restarts the
   camera at the smaller size, so the other person's picture of you freezes for under a second at that moment.
   Recommendation: yes, since capturing smaller is what cools the phone; heat steps are rare and hold for 30 seconds.
4. **What Android shows for a call that changes to video mid-call.** Android's call library may not let ZapFast
   change a call from voice to video once it has started. Where it can't, cars and watches keep showing the call as
   it began. Recommendation: accept that, use the change where the library allows it, and record which in the build
   notes.
5. **The frame copy benchmark.** It runs on both phones before part 2, through a new `-Benchmark` switch on the
   phone tests script, and takes each phone offline for about 3 minutes. If it's over budget, part 2 waits while the
   transport changes. Recommendation: yes, as the spec's AC-22 asks.
6. **The TRD edits** (the capture size, the cap table, the picture function's name, the seam's name and PiP on the
   call window): the build session makes them in the data pull request, as listed under "Document edits"?
   Recommendation: yes, as for item 25.

## Decided while building

None.

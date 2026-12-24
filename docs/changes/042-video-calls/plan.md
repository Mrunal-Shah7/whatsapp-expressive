# Plan: video calls

**Status:** Agreed (owner, 2026-12-24)
**Triage:** [TR-076](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/video-bridge`, then
`feature/video-data`, from `main`; part 2 on `feature/video-screens` (see "Two parts")
**EGM review:** plan 2026-12-24: 6 blocker, 38 major, 38 nit; 78 fixed, 1 contested, 0 escalated, 3 declined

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
  notifications), the fake core's video, and the frame copy benchmark (AC-22). Nothing in part 1 opens a camera
  outside its tests, registers or starts anything, adds a permission or an activity, or changes a manifest, so the
  owner sees no change in the app.
- **Part 2:** the video call screen, the call window activity with picture-in-picture, the voice call screen's
  Camera button and switch request card, the ringing screen's video words, the video call buttons, the camera
  permission request, the manifest, the `DESIGN:` pull request for DESIGN §11, the screenshots and the hands-on runs.
  "Part 2" lists what it will hold; it goes back to the owner before it is built.
- **When** (the one place these gates are set; the rest of the plan points here):
  - **Part 1 is built** after the overhaul is done and item 25's part 1 and part 2 have merged, in the owner's own
    Claude Code session; nothing is built in this environment (owner, 2026-12-22). It edits item 25's files, and
    its fork pull request is rebased on item 25's two.
  - **Part 2 is written** after part 1's benchmark (AC-22) has passed on both phones, then agreed, then built (the
    call window moves item 25's call screen, spec "Concerns").

**Words used here.** The spec's words, and: **a frame** is one camera picture handed to the core; **a picture** is
one decoded picture of the other person's; **a stream** is one sender's pictures (`None` in a 1:1 call); **a video
step** is one of the core's three sizes (`VideoStep`; "step" alone means nothing else here); **a fork point** is one
numbered point of "Fork requirement"; **an order item** is one numbered item of "Order of work"; **a generation** is
the core's number for one call, which every call event carries. `calls.rs` is `core/zapfast/src/calls.rs`;
`worker/calls.rs` is `core/zapfast/src/backend/worker/calls.rs`; other fork paths are from `core/zapfast/src/`.
**Item 25's plan** is [plan 040](../040-voice-calls/plan.md) (agreed, merged); its names (`CallRepository`,
`LiveCall`, `CallSession`, `CallService`, `TelecomCalls`, `CallNotifications`, `CallNotes`, `CallRoutes`,
`CallsServiceModule`, the fork's `VIDEO_CALLS_RING_HERE`) are used as it defines them.

### What part 1 needs from earlier items

- **Item 25's part 1** (plan 040, agreed): everything under `data/calls/`, `media/call/`, `notify/calls/` and
  `service/calls/`, the bridge's call commands and `FfiCall`, and its two fork pull requests, which this item's fork
  pull request is rebased on.
- **Item 13's part 1** (plan PR 58, agreed): `:core:data` depends on `:core:media`, so `:core:media` uses no
  `:core:data` type; the shared video types live in `:core:model`.
- **Item 14's part 1** (plan PR 59, agreed): `ProximityLock`, shared through item 25 ("Shared with item 14"); this
  item only releases it on the video call screen.
- **Item 16's part 1** (plan PR 76, agreed): `ZapLog`, for "Logging".
- **Item 21's part 1** (plan PR 89, agreed): first names (`data/Names.kt`) for the notes' words.
- **Item 23** (change 038): locked chats as item 25 applies them (`CallWho.locked`).

### What the fork already does (the fork's `android-core` at f3e6f0b)

Checked for the spec's "Core behaviour checked" and for this plan:

- **The camera:** `camera.rs` has `Source::open(id, budget, fps)` over a per-platform `backend::Camera`, chosen by
  target: V4L (`#[cfg(target_os = "linux")]`, through `linuxvideo`, also in the core build), an Android stub
  (`#[cfg(target_os = "android")]`: `list()` answers nothing, `enum Camera {}`, `open` fails with "This device has
  no camera ZapFast can open") and nokhwa elsewhere. `Source::read` converts each frame to I420 (`planar_to_i420`,
  `to_i420`), scales it into the source's size (`scale_into`, which stretches any input to that size) and answers
  `Read::Frame(Instant)`, `Idle` or `Ended`; `Source::skip` answers `Frame` for any `Ok`. The backend's `read<R>`
  takes a converter and answers `Result<R, String>`, so it has no way to say "no frame".
- **The size is fixed at `open`:** `Source` computes its size once from the camera's `Mode`; `capture` builds
  `SendPlan::new(source.size(), ..)` once, and `capture_frames` never reads the size again: a new video step only
  refits that fixed size, and `fit_even` never scales up (`.min(1.0)`).
- **Capture:** `CameraCapture::start` runs `capture` on the `zapfast-camera` thread (`CAMERA_STARTUP` 20 s,
  `CAMERA_RELEASE` 2 s). `capture_frames` follows the video step from `RateControl`, makes a new `CameraEncoder` on
  a new video step, lets surplus frames go (`decimation`, `Cadence`), encodes each frame, builds it with
  `TimedVideoFrame::builder().data(..).timestamp(..).captured_at(..)` (no orientation set) and sends it on the
  `FrameLine` (`Sent::Queued`, `Full`, `Stopped`); then it makes a full-colour preview (`video::rgb_image`) as
  `VideoTick::Local` for every frame sent. `VideoPipeline::force_keyframe()` exists.
- **The line:** `FrameLine` (a bounded channel of 4) with a `Gate { current, latest_us }` that says which camera may
  send. `VideoPipeline::source()` gives the line's receiver while a camera runs, else a closed channel.
- **Placing and answering wait for the camera:** `Call::place`, `place_group`, `join_link` and `answer` await
  `VideoPipeline::start`, which waits for `CameraCapture::start`, before the peer is rung or the offer accepted; the
  worker awaits them inline, so it handles no other command meanwhile. A camera that will not start leaves the
  pipeline with no camera, with a warning, and the call goes on. `require_video` fails only when the pipeline itself
  cannot start.
- **Their pictures:** `decode_remote` keeps one openh264 decoder per stream (at most `MAX_REMOTE_STREAMS`, 16,
  private; a new stream replaces the one that began first; keyed by `Jid::to_non_ad`), skips until a keyframe, reads
  `frame.orientation & 0x03`, turns and converts with `rgb_image` into `VideoTick::Remote` or `RemoteFrom { sender,
  image }`; a decode error sends `Lost`. `worker/calls.rs`' `call_frame` turns `Lost` into a keyframe request, emits
  `Local` and the pictures as `Event::CallVideo` only while `peer_video_visible()`, and turns the first picture into
  an `Event::Call` (`saw_remote_video`, `group_picture`).
- **The video steps:** `video_rate.rs`' `TIERS` are 480p (854×480), 540p (960×540) and 720p (1280×720), all 25
  frames a second, with ceilings of 600 kbps, 1.3 Mbps and 1.8 Mbps. Each `VideoPipeline::start_blocking` makes a
  new `RateShare::default()` and `RateControl` (starting at `Setting::start()`, the middle video step);
  `RateControl::restep` runs only on RTCP and drop events.
- **Camera on and off:** `Command::SetCallCamera(bool)` runs `set_call_camera`: in a video call,
  `Call::set_camera` (`true` always runs `resume_camera`, which drops and restarts the capture, then `resume_video`;
  `false` runs `stop_video` and `pause_camera`); in a voice call, `upgrade_to_video`, which starts the pipeline, sets
  `video = true` and calls `accept_video(token, ..)` when a switch request waits, else `start_video(..)`; on an
  error, `abandon_video`, and the failure goes out as an untyped `Event::Error(String)`.
- **Switching camera:** `Command::SetCallCameraDevice(Option<String>)` runs `set_camera_device`, which restarts a
  running capture through `resume_camera` (a new `Source`, a new encoder and a keyframe; the line is kept).
- **Their camera:** `PeerVideoStateChanged { source, state, upgrade_token, .. }` records a switch request
  (`peer_video_request`) only while `video` is false; a request with no token returns early; the group branch
  returns before the 1:1 rules; an inactive state takes the request and calls `remote_video_stopped`. `CallUpdate`
  carries `video`, `camera_on`, `remote_video` (set by the first picture, cleared by their inactive state) and
  `video_requested`; it is built literally in `placing()` and in tests.
- **Ringing:** item 25's `VIDEO_CALLS_RING_HERE` is `cfg!(feature = "desktop")`: true on the desktop, false in the
  core build; item 25's fork test `a_video_offer_rings_on_the_phone_only_in_core` pins it.
- **Not used on Android until now:** `RefreshCallDevices`, and `SetCallCameraDevice` (used from now on for the lens
  switch, fork point 2).

### Fork requirement

One fork pull request on `Mrunal-Shah7/zapfast`, branch `android-core`, made by the owner from their computer
(CLAUDE.md), rebased on item 25's two and merged after them. This repository moves its submodule pointer once, in
`feature/video-bridge`. Each fork point says whether it is **core build only** (behind `#[cfg(not(feature =
"desktop"))]`) or **both builds**. The both-builds changes leave the desktop's behaviour as it is: fork point 2's
signatures (the desktop backends answer as today), fork point 7's new `CallUpdate` fields (false on the desktop)
and fork point 9 (the constant is already true on the desktop). The desktop's existing call and camera tests, run
unchanged under `--features desktop`, show it. It touches `Cargo.toml`, `camera.rs`, `video_seam.rs` (new),
`calls.rs`, `video_rate.rs`, `backend.rs`, `backend/worker.rs`'s command dispatch and `worker/calls.rs`.

**Fork point 0, the orientation check, before any code** (spec fork point 2's first assumption). Read
`whatsapp-rust`'s `TimedVideoFrame` builder at the revision `Cargo.lock` pins and record in `build.md` whether the
builder can set the orientation field on a sent frame. If it can, fork points 1 to 9 stand as written; if not, fork
point 3's fallback applies (plan question 2), and nothing outside the fork changes. Record too which `VideoState`
values the other phone sends when it accepts and when it refuses or withdraws an ask. Fork point 8 assumes
`Enabled` accepts, and `UpgradeCancel`, `Stopped` and `Disabled` refuse; one fork test per state pins what is
found, and fork point 8 follows it.

1. **`video_seam.rs` (new, core build only):** `pub struct VideoSeam`, made with `pub fn install() ->
   Arc<VideoSeam>` (the one already installed if there is one, `OnceLock::get_or_init`, as item 25's audio seam) and
   read with `installed() -> Option<Arc<VideoSeam>>`.
   - **The camera queue:** `push(frame: CameraFrame)` with `CameraFrame { width: u32, height: u32, rotation: u16,
     y: Vec<u8>, u: Vec<u8>, v: Vec<u8>, y_row: u32, uv_row: u32, uv_pixel: u32 }` (CameraX's `YUV_420_888` planes
     as given, with their row strides and the chroma pixel stride, 1 or 2). It never waits: a queue of 2, a full queue
     drops the oldest frame. `take(timeout) -> Option<CameraFrame>` waits for the next one (used by the camera
     backend). `rotation` is 0, 90, 180 or 270; any other value is taken as 0.
   - **Plane lengths:** with `cw = (width + 1) / 2` and `ch = (height + 1) / 2`, a frame is whole when
     `y.len() >= (height - 1) * y_row + width` and each chroma plane's length is at least `(ch - 1) * uv_row + (cw -
     1) * uv_pixel + 1` (CameraX's last row is often short of a full stride). A shorter plane, a zero size or a
     stride below the width is dropped by `read` and logged once per call ("video: bad frame"); nothing panics.
   - **The picture store:** `put(stream: Option<String>, picture: Picture)` with `Picture { width: u32, height: u32,
     rotation: u16, y: Vec<u8>, u: Vec<u8>, v: Vec<u8>, seq: u64 }` (tight I420 planes, chroma `cw × ch` as above,
     `seq` from one counter). The key is the sender's id as `call_frame` already resolves it (`Jid::to_non_ad()`,
     then `to_string()`), `None` in a 1:1 call. `latest(stream: Option<&str>) -> Option<Picture>` answers the newest
     picture only if its `seq` is newer than the one last answered for that stream, and only while the stream is
     visible: `set_visible(stream, bool)` is called by `call_frame` from `peer_video_visible()`, and
     `remote_video_stopped` clears that stream. `MAX_REMOTE_STREAMS` becomes `pub(crate)`; a new stream beyond it
     replaces the one that began first, as the decoder does. `clear()` empties the store.
   - **Registration:** `VideoPipeline::start` calls `register()` and its shutdown calls `unregister()` and `clear()`;
     "a call is registered" means a pipeline exists.
   - **Loopback** (for AC-22 only): `set_loopback(on)`; while on and nothing is registered, each pushed frame is
     checked and repacked exactly as `read` does and put into the store as stream `None`, so the benchmark measures
     the real push and pull without a call. While a call is registered it does nothing.
2. **`camera.rs` (signatures both builds; the seam backend core build only):**
   - **Backend choice by feature:** the seam backend is `#[cfg(not(feature = "desktop"))] mod backend`, on every
     target; the V4L backend becomes `#[cfg(all(feature = "desktop", target_os = "linux"))]` and nokhwa
     `#[cfg(all(feature = "desktop", not(target_os = "linux")))]`; the Android stub goes (an Android build is always
     the core build). `Cargo.toml` makes `linuxvideo` and `nokhwa` optional, enabled by `desktop`. A core build on
     Linux (WSL, CI) therefore opens no camera and runs the seam backend, so the fork's tests reach it; test
     `the_core_build_uses_the_seam_backend` (with the seam installed `list()` answers only `"app"`, without it
     nothing).
   - **New signatures (all backends):** the backend's `read<R>(convert) -> Result<Option<R>, String>`, `None`
     meaning no frame within the wait; the desktop backends wrap their answer in `Some`. `Source::read` and
     `Source::skip` turn `None` into `Read::Idle`. `Read::Frame` becomes `Frame { at: Instant, rotation: u16 }` (the
     desktop backends answer 0), and `Read` gains `Resized { width: u32, height: u32 }`, answered once when a frame's
     size differs from the source's current size; `Source` then takes the new size, and the frame is kept for the
     next `read`.
   - **The seam backend:** `list()` answers one entry, `"app"`, when the seam is installed, else none.
     `Camera::open(_, budget, fps)` succeeds at once when the seam is installed, with the nominal `Mode { width,
     height }` of the video step at the current cap (fork point 4), `fps` as passed (25) and `pixel: I420`; it never
     waits for a frame, so placing and answering go out at once and the worker stays free. Not installed, it fails
     as today. `read` waits at most `SEAM_WAIT = 1 s` for the next frame (else `None`), checks its lengths, repacks
     its planes into one tight I420 buffer (row and pixel strides respected), and calls the converter with
     `Pixel::I420`, keeping the frame's rotation. Frames that stop arriving leave `read` answering `Idle`; nothing is
     signalled to the other person (spec fork point 1).
   - **A new size in `capture_frames`:** on `Read::Resized` it rebuilds its plan with `SendPlan::new(new_size,
     plan.camera_fps, rate.load())`, makes a new `CameraEncoder` (so the next frame is a keyframe), resizes its
     buffer and resets its countdown. A larger frame after the cap rises is sent larger, a turned frame (fork point
     3's fallback) gets a new encoder instead of being stretched, and a lens with another size is handled the same
     way.
   - **Switching lens** (spec fork point 1): the app sends `SetCallCameraDevice(Some("app"))`, which runs the core's
     existing camera restart (`set_camera_device` → `resume_camera`: a new `Source`, a new encoder and a keyframe, the
     line kept).
   - Tests: `seam_frames_reach_the_capture_loop`, `seam_repacks_each_stride_and_pixel_stride` (with a short last
     row), `a_short_frame_is_dropped_and_logged_once`, `seam_push_never_waits`, `seam_install_twice_keeps_the_first`,
     `placing_with_the_camera_on_does_not_wait_for_frames`, `a_camera_that_never_delivers_leaves_the_worker_free`,
     `a_larger_frame_after_a_cap_raise_is_sent_larger`, `a_turned_frame_gets_a_new_encoder_unstretched`,
     `frames_stopping_sends_nothing`, `a_lens_switch_restarts_with_a_keyframe`.
3. **Rotation (spec fork point 2; core build only):** `capture_frames` hands each frame's rotation (from
   `Read::Frame`) to the `TimedVideoFrame` builder as `orientation = (4 - rotation / 90) % 4`, the inverse of
   `video::orientation_turns`, so the core's own decoder turns it back upright. Test
   `orientation_round_trips_through_the_core_decoder` asserts `orientation_turns(to_orientation(r)) * 90 == r` for
   each rotation and that `capture_frames` hands that value to the builder; it does not go through the library's
   transport. **The fallback**, if fork point 0 finds no way to set the field: the seam backend's `read` turns each
   frame upright (a quarter turn of the I420 planes) before handing it to the encoder, and the orientation stays 0.
   This happens in ZapFast on the phone before the frame is sent, which is the spec's fallback; plan question 2
   chose it. A rotation change is then a new size, so `Read::Resized` brings a new encoder and a keyframe;
   `build.md` records it.
4. **The cap (spec fork point 3; core build only):** the worker keeps `video_cap: usize`, the largest `TIERS` index
   allowed, default 1 (540p, the spec's none and light row), set by `Command::SetVideoCap(usize)` at any time, with
   or without a call. `VideoPipeline::start` takes it and seeds the new `RateShare`, which gains `cap: AtomicUsize`;
   `RateControl::new` clamps `Setting::start()` to it; `RateShare::load` clamps the video step it answers to the
   cap, so the capture loop follows a lowered cap on its next frame without waiting for `restep`; `restep` never
   steps above it. `SetVideoCap` during a call also stores into the running pipeline's `RateShare`. A raised cap
   lets `restep` climb on its next run, and the app's larger frames arrive as `Read::Resized` (fork point 2). The
   frame rate is the app's: the capture loop follows the rate frames arrive at. Tests:
   `the_cap_holds_the_video_step_down_on_the_next_frame`, `the_cap_outlives_the_pipeline`,
   `an_upgrade_keeps_the_cap`, `the_default_cap_is_540p`.
5. **Pictures for the bridge (spec fork point 4; core build only):** `decode_remote` puts each decoded picture into
   the seam's store as tight planes (`DecodedYUV`'s planes copied row by row, chroma `cw × ch`) with `rotation =
   orientation_turns(orientation) * 90` and no turning or colour conversion, and sends `VideoTick::RemoteArrived {
   sender: Option<Jid> }` (new) in place of `Remote` and `RemoteFrom`; `call_frame` handles it as it handles those
   two (`saw_remote_video`, `group_picture`, the first picture's `Event::Call`), sets the stream's visibility from
   `peer_video_visible()`, and emits no `Event::CallVideo`. `capture_frames` makes no `VideoTick::Local`. Tests:
   `remote_pictures_reach_the_store_as_planes_with_rotation`, `latest_answers_once_per_picture_and_per_stream`,
   `the_store_keeps_sixteen_streams`, `a_picture_after_their_camera_stopped_is_not_served`, `no_local_preview_in_core`.
6. **Starting with the camera off (spec fork point 5; core build only):** `Command::SetCallStartCamera(bool)` is kept
   by the worker (default on), passed to `place`, `place_group`, `join_link` and `answer`, and set back to on once
   the call has started, so a stale off never reaches the next call. Off: the pipeline starts with no
   `CameraCapture` and `camera_wanted` false; `VideoPipeline::source()` gives the line's receiver even with no camera,
   so the call carries video with nothing queued; and right after the handle exists the call sends `stop_video()`,
   so their phone shows the owner's camera off. A later `SetCallCamera(true)` runs `set_camera(true)`. Test
   `a_call_starts_with_the_camera_off_and_sends_nothing` for placed and answered calls through the worker, and for
   group and link calls through `Call::place_group` and `Call::join_link` directly (item 25 keeps
   `GROUP_CALLS_ENABLED` off).
7. **Their camera apart from their pictures (spec fork point 6; `peer_camera` core build only, the fields both
   builds):** `Call` gains `peer_camera: bool`. It starts as the call's `video` for an incoming offer, and turns
   true when the other person accepts a call placed with video; after that their signalled `Enabled` state or a
   switch request with a token sets it, an inactive state clears it, and pictures never change it. A request with no
   token sets nothing (it returns early, as today); group members' states do not touch it (item 31's). The
   assumption that no `Enabled` arrives at the start is what the starting value covers. `CallUpdate` gains
   `peer_camera` and `asking` (fork point 8) in both builds, false on the desktop; `placing()` and every test's
   literal `CallUpdate { .. }` gain them. Tests: `peer_camera_starts_on_for_a_video_offer_and_a_video_answer`,
   `peer_camera_follows_signals_not_pictures`.
8. **Asks and camera failures (spec fork point 7; core build only):**
   - `Call` gains `upgrade_pending: bool`, `Gate` gains `held: bool` and `Sent` gains `Held` (all new).
     `VideoPipeline::start` takes `held: bool`, so the gate is held before the camera starts and nothing queues.
     `upgrade_to_video` with no switch request waiting starts the pipeline held and sets `upgrade_pending` before
     `start_video`.
   - While held, `capture_frames` drops each frame before the encoder (`Sent::Held`: no resync and no
     `note_queue_drop`, so the rate control is untouched). Their accepting state (`Enabled`, as fork point 0 found)
     clears `held` and `upgrade_pending` and calls `force_keyframe()`, so the first frame they get is a keyframe.
   - While `upgrade_pending`, `set_camera(false)` or their refusing states (`UpgradeCancel`, `Stopped`,
     `Disabled`, as fork point 0 found) send `stop_video()` and run `abandon_video`, which sets `video` false, so a
     later switch request is recorded. `CallUpdate.asking` is `upgrade_pending`.
   - `set_camera(true)` does nothing when the capture already runs (`camera_running()`), so a repeated "on" never
     restarts the camera.
   - `set_call_camera` sends `Event::CallCameraFailed { generation, asking: bool }` (new) in place of
     `Event::Error` when turning the camera on fails, `asking` true when the failure came from an ask.
   - Tests: `nothing_is_sent_while_an_ask_waits`, `the_first_frame_after_an_ask_is_a_keyframe`, one per state
     (`an_enabled_state_accepts_the_ask`, `an_upgrade_cancel_withdraws_the_ask` and so on),
     `a_withdrawn_or_lapsed_ask_returns_to_voice_and_a_later_request_is_seen`, `a_second_camera_on_does_not_restart`,
     `camera_failure_is_typed_with_its_generation`.
9. **Video offers ring here (spec fork point 8; both builds):** `VIDEO_CALLS_RING_HERE` becomes `true` (it is already
   true on the desktop, so the desktop is unchanged); the constant stays, so it can be turned off again. A 1:1 video
   offer rings as a call; a video offer while another call is up, or with ringing turned off, still goes to
   `ring_on_phone_only` as item 25 made it. Item 25's `a_video_offer_rings_on_the_phone_only_in_core` is removed and
   replaced by `a_1to1_video_offer_rings` and `busy_and_ringing_off_video_offers_stay_phone_only`.
10. **Other tests in the fork** (`--no-default-features --features core`, unless named): `loopback_only_without_a_call`,
    `no_camera_is_opened_at_any_phase` (the seam backend with nothing pushed; no other backend is compiled in the
    core build); under `--features desktop`, the existing call and camera tests, unchanged.
11. **Checks:** `cargo clippy` and `cargo test` for both feature sets, as the fork's CI does.

### Bridge contract (`rust/zapfast-ffi/src/`)

- **`api.rs`:**
  - `FfiCommand::StartCall` gains `video: bool` and `camera: bool`; `AnswerCall` becomes `AnswerCall { camera:
    bool }`; new `SetCallCamera { on: bool }`, `RestartCallCamera` (the lens switch) and `SetVideoCap { cap:
    FfiVideoStep }` with `FfiVideoStep { P480, P540, P720 }`;
  - `FfiCall` gains `camera_on: bool` (the core's `camera_on`), `peer_camera: bool`, `remote_video: bool` and
    `asking: bool`; `video` and `video_requested` are item 25's;
  - `FfiEvent::CallCameraFailed { generation, asking: bool }` (new);
  - `FfiCameraFrame` and `FfiPicture` as the seam's `CameraFrame` and `Picture` (above). Neither carries a stream:
    the stream is `call_latest_picture`'s argument. `Debug` prints the size and rotation for `FfiCameraFrame`, and
    the size, rotation and `seq` for `FfiPicture`; never the planes.
- **`core.rs`:** `send` handles `StartCall` as item 25 does, with item 25's literal `video: false` replaced by the
  command's `video`, first sending `Command::SetCallStartCamera(camera)` straight to the backend; `AnswerCall {
  camera }` sends `SetCallStartCamera(camera)` then `AnswerCall`. The worker takes commands in order, so the flag is
  set before the call starts. `spawn` calls `video_seam::install()` beside item 25's audio seam.
- **`map.rs`:** `SetCallCamera`, `SetVideoCap` (`P480` → 0, `P540` → 1, `P720` → 2) and `RestartCallCamera` (→
  `SetCallCameraDevice(Some("app".into()))`) map one to one; `SetCallStartCamera` is sent by `core.rs` only. All
  three, `SetCallStartCamera` and `SetCallCameraDevice` are listed as exposed in `exposed()`; `RefreshCallDevices`
  stays unexposed. `call()` fills the four new fields; the event maps `CallCameraFailed`.
- **`video.rs`** (new; `lib.rs` gains `mod video;`): `ZapCore` exports `call_push_camera(frame: FfiCameraFrame)`,
  `call_latest_picture(stream: Option<String>) -> Option<FfiPicture>` and `call_video_loopback(on: bool)`, each
  passing to the installed seam. With no seam installed they do nothing and answer `None`. **Copies per frame:** on
  the way in, `ImageProxy` planes to `ByteArray`s (`FrameCopier`), `ByteArray` to `RustBuffer`, `RustBuffer` to
  `Vec`, then the seam's repack; on the way out, the decoder's planes to the store, the store to `RustBuffer`, and
  `RustBuffer` to `ByteArray`. The benchmark measures all of them.
- **`logging.rs`:** item 25's scrubber already masks call ids; unchanged.
- **Tests (`tests.rs`):** `video_commands_map`, `start_call_sends_the_start_camera_first`,
  `answer_sends_the_start_camera_first`, `cap_maps_each_step`, `restart_maps_to_the_app_device`,
  `call_update_maps_the_video_fields`, `call_camera_failed_maps`, `frames_of_each_stride_and_rotation_pass_in`,
  `latest_picture_answers_once_and_per_stream`, `no_seam_answers_none`, `debug_hides_picture_contents`,
  `restart_keeps_one_video_seam`.

### Modules

- **`:core:model`:** the video types (below). `core/model/build.gradle.kts` gains
  `implementation(libs.kotlinx.coroutines.core)` (a new catalog alias for
  `org.jetbrains.kotlinx:kotlinx-coroutines-core`, on the existing `coroutines` version), for `StateFlow` in
  `HeatSource` and `CameraDevice`.
- **`:core:bridge`:** the commands, `VideoPort` and its mapping.
- **`:core:data`:** the rules with no Android camera, GL or power classes, under `data/calls/video/`.
- **`:core:media`:** `CameraController`, `FrameCopier`, `PictureRenderer` and `PowerHeatSource`, under
  `media/video/`. `core/media/build.gradle.kts` gains `androidx.camera:camera-core`, `camera-camera2` and
  `camera-lifecycle`.
- **`:core:notifications`, `:service`:** item 25's files, edited.
- **`:feature:calls`:** nothing in part 1.

### Files that change

Part 1 only. Roots as in item 25's plan (`model/`, `bridge/`, `data/`, `testing/`, `media/`, `notify/`,
`service/`). Tests sit under each module's `src/test/kotlin/`, in the same package.

| File | Change |
|---|---|
| `core/zapfast` | submodule pointer moved once, to the fork's merge of this item's pull request |
| `rust/zapfast-ffi/src/api.rs`, `core.rs`, `map.rs`, `video.rs` (new), `lib.rs`, `tests.rs` | "Bridge contract" |
| `android/core/model/build.gradle.kts`, `android/gradle/libs.versions.toml` | edited: coroutines core for `:core:model` ("Modules") |
| `model/Calls.kt` (item 25) | edited: `LiveCall` gains `cameraOn`, `peerCamera`, `remoteVideo`, `asking`, each `= false` |
| `model/Video.kt` | new: "Model" |
| `bridge/CoreBridge.kt` | edited: `val video: VideoPort`; `cameraFailures: SharedFlow<CameraFailure>` |
| `bridge/VideoPort.kt` | new: `interface VideoPort { fun push(frame: CameraFrame); fun latest(stream: String?): Picture?; fun loopback(on: Boolean) }` |
| `bridge/RealCoreBridge.kt`, `bridge/CallMappers.kt` (item 25) | edited: the new fields, commands and event; the port over the exports |
| `testing/FakeCoreBridge.kt`, `testing/FakeVideoPort.kt` (new), `testing/FakeCameraDevice.kt` (new), `testing/FakeHeatSource.kt` (new), `testing/TestPictures.kt` (new) | edited and new: "The fake core" |
| `data/calls/CallRepository.kt` (item 25) | edited: "Placing and answering with video" |
| `data/calls/CallNotes.kt` (item 25) | edited: `WantsVideo` removed with its source (spec "From video to voice and back"); item 25's `CallNotesTest` updated |
| `data/calls/video/VideoView.kt`, `VideoCalls.kt`, `VideoCamera.kt`, `VideoAsks.kt`, `VideoRoutes.kt`, `HeatCap.kt`, `VideoBase.kt`, `PictureWatch.kt`, `VideoModule.kt` | new: the sections named after them |
| `media/video/CameraController.kt`, `CameraRules.kt`, `FrameGate.kt`, `FrameCopier.kt`, `PictureRenderer.kt`, `PictureTransform.kt`, `PowerHeatSource.kt` | new: "The camera", "The renderer", "Heat" |
| `media/MediaModule.kt` | edited: binds `CameraController` as `CameraDevice` and `PowerHeatSource` as `HeatSource` |
| `android/core/media/build.gradle.kts`, `android/gradle/libs.versions.toml` | edited: CameraX, the latest stable release at build time, recorded in `build.md` |
| `service/calls/TelecomCalls.kt`, `CallService.kt`, `CallsServiceModule.kt` (item 25) | edited: "Telecom and the service", "Video routes" |
| `notify/calls/CallNotifications.kt` (item 25), `android/core/notifications/src/main/res/values/strings.xml` | edited: "Words" |
| `android/core/bridge/src/androidTest/kotlin/com/xenostar/zapfast/core/bridge/FrameCopyBench.kt`, `FrameCopyBenchmark.kt` | new: "The frame copy benchmark" |
| `android/core/bridge/build.gradle.kts` | edited: the benchmark left out of every run but `-Benchmark` |
| `scripts/phone-tests.ps1` | edited: `-Benchmark` ("The frame copy benchmark") |
| `docs/system-review/04-media-voice-and-expressions.md`, `06-calls.md`, `08-notifications-and-system.md`, `10-platform.md` | edited: the new files, the fork change, the planned-changes rows |
| `TRD.md` | edited: "Document edits" |
| `CLAUDE.md` | edited: the test counts, the benchmark's command |
| `docs/changes/042-video-calls/build.md`, `docs/handover.md`, `docs/triage.md` | new and edited, as every build does |

Item 25's `CallRoutes.kt` does not change: it holds only `routeControl(available)`. Migrations: none.

### Model (`model/Video.kt`)

- `enum class VideoStep(val shortSide: Int) { P480(480), P540(540), P720(720) }`.
- `data class VideoCap(step: VideoStep, fps: Int)`. A `VideoCap?` of `null` means the camera is off for heat.
- `enum class HeatLevel { None, Light, Moderate, Severe, Critical, Emergency, Shutdown }`, from
  `PowerManager.THERMAL_STATUS_*`; `interface HeatSource { val level: StateFlow<HeatLevel> }`.
- `enum class Lens { Front, Back }`.
- `sealed interface Started { Idle; Ok; InUse; Failed }` and `interface CameraDevice { val lenses: StateFlow<Set<Lens>>;
  val state: StateFlow<Started> }` (what `VideoCamera` needs of the camera; `CameraController` implements it).
- `class CameraFrame(width: Int, height: Int, rotation: Int, y: ByteArray, u: ByteArray, v: ByteArray, yRow: Int,
  uvRow: Int, uvPixel: Int)` and `class Picture(width: Int, height: Int, rotation: Int, y: ByteArray, u: ByteArray,
  v: ByteArray, seq: Long)`; plain classes (no `equals` over the arrays); `toString` prints the size and rotation
  only. `Picture.isHd` is `min(width, height) >= 720`.
- `data class CameraFailure(generation: Long, asking: Boolean)`.
- `LiveCall`'s new fields: `cameraOn` (the core is capturing), `peerCamera` (their camera as their phone signals
  it), `remoteVideo` (a picture of theirs has arrived since their camera last went on), `asking` (an ask waits).

### Placing and answering with video (`CallRepository`, item 25's)

- **`place(chat, video: Boolean)`**: item 25's checks in order; placed, it sends `StartCall { video, camera = video
  }`. Part 2 asks for the camera before `place`; refused, part 2 calls `place(chat, video = false)` (spec "Placing a
  video call").
- **`answer(camera: Boolean)`**: sends `AnswerCall { camera }`. Every caller passes `camera = call.video &&
  cameraGranted`, where `cameraGranted` is the `CAMERA` permission as `ContextCompat.checkSelfPermission` reads it:
  part 2's ringing screen (after it asks), `TelecomCalls.onAnswer` (a car, a watch or a headset) and the ringing
  notification's Answer action through `CallService`. Before part 2 adds the permission to the manifest it always
  reads false.
- **`setCamera(on: Boolean)`**, **`restartCamera()`** and **`setVideoCap(cap: VideoCap?)`**: send `SetCallCamera {
  on }`, `RestartCallCamera` and `SetVideoCap` (a `null` cap sends nothing; `VideoCamera` turns the camera off).
  Only `VideoCamera` and `HeatCap` call them.
- **`cameraFailures: Flow<CameraFailure>`**: the bridge's `CallCameraFailed` events for the current generation.
- **The session** carries the new `LiveCall` fields. `CallSession` gains `startedWithVideo: Boolean` (placed or
  offered with video), nothing else: the video view is `VideoCalls`' (below), so `CallRepository` depends on no
  video class.
- **Calls list:** `CallEntry.video` is the core's log (spec "Placing a video call"'s assumption); the build checks on
  the phone that a call that turned into video is logged as video and records it in `build.md`; the row shows what
  the core logs either way.
- **Item 25's callers** of `place`, `answer` and `StartCall` are updated in order item 3 with `video = false` and
  `camera = false`, so nothing behaves differently until order item 4 (see "Order of work").

### The state table (`VideoView.kt`)

`fun videoView(call: LiveCall, startedWithVideo: Boolean, wanted: Boolean, sending: Boolean, held: Boolean,
pictureAge: PictureAge, sinceTheirCameraOnMs: Long, hd: Boolean, swapped: Boolean, screenBeforeHold: CallScreen?):
VideoView` is the spec's table, one branch per row, in the table's order (the first row that matches wins).
`VideoView(screen: CallScreen, big: Pane, corner: Pane?, words: VideoWords)`:

- `enum class CallScreen { Voice, Video }`; `sealed interface Pane { Theirs; Mine; TheirPhoto; MyPhotoCameraOff;
  MyCameraOrPhoto }` (`MyCameraOrPhoto` is the owner's camera while `wanted`, else the photo with `videocam_off`).
  Part 2 draws the lock icon in place of every photo when `CallWho.locked`; `videoView` does not see the chat.
- `sealed interface VideoWords { State; ConnectingVideo; Asking; TheirCameraOff; Timer(hd: Boolean); VideoPaused;
  OnHold }`; `Timer.hd` is the `hd` input (`PictureWatch`'s newest picture's `isHd`).
- `PictureAge` (from `PictureWatch`): `None` (no picture since their camera went on), `Fresh` (a picture within
  `PAUSED_AFTER_MS = 5_000`), `Stale` (none for `PAUSED_AFTER_MS`). "Connecting video…" is shown for `peerCamera &&
  pictureAge == None && sinceTheirCameraOnMs < CONNECTING_MS` (`CONNECTING_MS = 5_000`); after that it is the "only
  their camera" row with their photo until a picture comes, never "camera is off" (spec AC-2).
- **The screen** is `Video` when `wanted || call.peerCamera || (startedWithVideo && !call.phase.isActive)`, where
  `isActive` is item 25's `Active` phase only (so placing, ringing and connecting with video all show the video
  screen, spec row 2), or when the call is held and `screenBeforeHold == Video`; else `Voice`. It follows "wanted on"
  and their camera, never `sending` (spec "The camera").
- **The swap:** `swapped` exchanges `big` and `corner` only in the "both cameras on" row; `VideoCamera` resets it
  when either camera goes off.

### The video view (`VideoCalls.kt`)

`class VideoCalls(calls: CallRepository, camera: VideoCamera, asks: VideoAsks, pictures: PictureWatch, clock,
@ApplicationScope scope)`, `@Singleton`, combines `calls.session`, `VideoCamera`'s state, `VideoAsks` and
`PictureWatch` into `val view: StateFlow<VideoView?>`. It keeps `screenBeforeHold` (the screen when the hold began)
and the time their camera went on. It is `null` when there is no session, or when `!session.startedWithVideo &&
!wanted && !call.peerCamera && !call.video`. `CallService` (proximity), `CallNotifications` (the ongoing words) and
part 2 read it.

### Wanted on and sending (`VideoCamera.kt`)

`class VideoCamera(calls: CallRepository, device: CameraDevice, heat: HeatCap, clock, @ApplicationScope scope)`,
`@Singleton`; its state is reset when each call's session goes, so each call starts with `wanted` false, `lens`
`Front` and `swapped` false. State:

- `wanted: StateFlow<Boolean>`; `lens: StateFlow<Lens>`; `onScreen` from part 2's `fun callShown(shown: Boolean)`
  (the video call screen or the PiP window on screen, the screen on).
- **Sending** is `wanted && onScreen && !held && heat.cap.value != null` (spec's four conditions).
- **What reaches the core:** `VideoCamera` keeps `lastSent: Boolean`, set at place and answer to the `camera` flag
  sent with `StartCall` or `AnswerCall`, so the first value of sending sends nothing when it equals that flag (the
  core has already started or not started the camera). After that each change of sending calls
  `calls.setCamera(sending)` and updates `lastSent`.
- **While an ask waits** (`call.asking`), a change of sending sends nothing, since the core holds frames until they
  accept. If they accept while sending is false, `VideoCamera` sends `setCamera(false)` at once.
- **Turning wanted on:** `fun turnOn(): TurnOn` (`sealed interface TurnOn { On; TooHot; NoCamera }`): at critical
  heat answers `TooHot` and changes nothing (part 2 shows the note); with `device.lenses` empty answers `NoCamera`;
  else sets `wanted`.
- **Turning wanted off:** `fun turnOff()`, and by itself: an ask that lapses (`VideoAsks`), heat reaching critical
  (`HeatCap`), `device.state` reporting `InUse` or `Failed` (part 2 shows the snackbar), a `CameraFailure` for this
  generation, the call ending.
- **Switching lens** (spec fork point 1, AC-5): `fun switchLens()` changes `lens`; `CameraController` binds the
  other lens and, while sending, `VideoCamera` calls `calls.restartCamera()`, so the core restarts its capture with a
  keyframe. A phone with one lens has no badge (part 2 reads `device.lenses`).

### Asks and switch requests (`VideoAsks.kt`)

- **An ask** starts when `wanted` turns on in a call where `!call.video || (!call.cameraOn && !call.peerCamera)`
  and the core answers `asking`. `ASK_LAPSE_MS = 60_000` from the first update with `asking`: on lapse, `turnOff()`
  and the note `DidNotSwitch` for `NOTE_MS = 4_000`. Their `peerCamera` turning on first wins: the ask ends with no
  note (spec "answered at 59 s"). `asking` turning false with no `peerCamera` and no `turnOff()` from the owner
  (their app ended it) shows the same note. A `CameraFailure` with `asking` true for this generation shows
  `CouldNotSwitch` (part 2's snackbar), one with `asking` false shows `CameraFailed` ("Couldn't turn on the
  camera"), and either turns `wanted` off.
- **A switch request:** `request: StateFlow<Boolean>` is `call.videoRequested && !wanted && !dismissed`; `fun
  notNow()` sets `dismissed` for this request, cleared when `videoRequested` turns false; `fun switch()` is
  `turnOn()`, which the core turns into `accept_video`. The first of `switch` and `notNow` wins; the other does
  nothing until the next request.

### Video routes (`VideoRoutes.kt`)

`:core:data` cannot call `:service`, so the rule is a pure decision and `TelecomCalls` applies it:

- `fun nextRoute(moment: RouteMoment, available: List<CallRoute>, current: CallRoute?, memory: RouteMemory):
  RouteDecision` with `enum class RouteMoment { Start, VideoShown, VoiceShown }`, `data class RouteMemory(
  pickedByOwner: Boolean, zapfastChoseSpeaker: Boolean)` and `sealed interface RouteDecision { Keep; Request(route:
  CallRoute, zapfastChose: Boolean) }`.
- **`Start`** (a call placed or answered with video): a connected Bluetooth or wired route if there is one, else the
  speaker; ZapFast chose it.
- **`VideoShown`** (an active call that was on the voice screen): the earpiece moves to the speaker unless
  `pickedByOwner`; ZapFast chose it.
- **`VoiceShown`:** the speaker moves to the earpiece only if `zapfastChoseSpeaker`; a route the owner picked stays.
- **Applying it:** `TelecomCalls` keeps the `RouteMemory` for the call (part 2's route button sets `pickedByOwner`
  through item 25's `requestRoute`), watches `VideoCalls.view`'s screen, calls `nextRoute` at each moment and
  requests the route through item 25's `requestRoute`.
- Item 25's `CallService` holds `ProximityLock` only while `VideoCalls.view` is `null` or its screen is `Voice`, the
  route is the earpiece and the call is answered.
- The assumption that Android's own speaker choice for a video call never overrides these rules is checked in part
  2's hands-on run on both phones (AC-11); if it does, `TelecomCalls` requests its route again once after Android's
  change and `build.md` records it.

### Heat (`HeatCap.kt`, `VideoBase.kt`, `media/video/PowerHeatSource.kt`)

- **`PowerHeatSource`:** `PowerManager.addThermalStatusListener` on the main executor while a call session is up
  (part 2 starts and stops it with the session), mapped to `HeatLevel`; `currentThermalStatus` at start.
- **`HeatCap(source: HeatSource, calls: CallRepository, clock, scope, base: VideoStep)`**, `val cap:
  StateFlow<VideoCap?>`:

  | Level | Cap |
  |---|---|
  | `None`, `Light` | `base` (540p; 720p for a phone AC-17 raises), 25 |
  | `Moderate` | 480p, 25 |
  | `Severe` | 480p, 15 |
  | `Critical` and higher | `null` (the camera off) |

  A higher level applies at once; a lower one only after it has held for `RAISE_AFTER_MS = 30_000` with no higher
  level between. `HeatCap` sends its cap through `calls.setVideoCap` when each call session starts and on every
  change, so the core's cap is right whatever order it arrives in. `cap` turning `null` calls `VideoCamera`'s
  `turnOff()` with the note `TooHot` for `HOT_NOTE_MS = 6_000`.
- **`VideoBase`** (`object`, `val base: VideoStep`): `P540`, or `P720` for a phone listed in `RAISED_PHONES` (pairs
  of `Build.MANUFACTURER` and `Build.MODEL`), empty until AC-17's runs fill it (spec "Raising the cap"). The
  lookup takes the two strings, so `VideoBaseTest` runs without a phone.

### Pictures (`PictureWatch.kt`)

`class PictureWatch(port: VideoPort, clock)`: part 2 calls `fun poll(): Picture?` from the renderer's frame loop at
most 30 times a second (`MIN_POLL_MS = 33`, a faster call answers `null` without asking the core) while their picture
is on screen; it keeps the newest picture's time and size and answers `age` (`PictureAge`) and `hd`. A call's end
resets it.

### The camera (`media/video/CameraController.kt`, `CameraRules.kt`, `FrameGate.kt`, `FrameCopier.kt`)

`class CameraController(context, port: VideoPort) : CameraDevice`, `@Singleton`:

- **Start-up:** `suspend fun init()` awaits `ProcessCameraProvider.getInstance` and fills `lenses` from
  `availableCameraInfos`; part 2 calls it before the first `bind`. Before then `lenses` is empty and `state` is
  `Idle`.
- `fun bind(owner: LifecycleOwner, lens: Lens, cap: VideoCap, preview: Preview.SurfaceProvider?)` binds two use
  cases to `owner` (part 2's call window): `Preview` (to `preview`, part 2's `PreviewView`, which mirrors the front
  lens on the owner's screen only), and `ImageAnalysis` with `OUTPUT_IMAGE_FORMAT_YUV_420_888`,
  `STRATEGY_KEEP_ONLY_LATEST` and a `ResolutionSelector` of 16:9 at `cameraSize(cap)`
  (`FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER`). A different cap binds again (plan question 3). It returns nothing:
  `state: StateFlow<Started>` is the only outcome, `Ok` once the camera opens, and `CameraState` errors map through
  `startedFor(errorCode)`, also mid-call.
- **`CameraRules.kt`** (pure, unit-tested): `cameraSize(cap): Size` (854×480, 960×540, 1280×720) and
  `startedFor(errorCode): Started` (`ERROR_CAMERA_IN_USE` and `ERROR_MAX_CAMERAS_IN_USE` → `InUse`, the rest →
  `Failed`).
- **`FrameGate`** (pure, unit-tested): hands a frame over when `floor(t × fps)` increases, `t` in seconds from
  `ImageProxy.imageInfo.timestamp`, so a 30 frames a second camera gives an even 25 at a cap of 25 and 15 at a cap
  of 15. Where `ImageAnalysis.Builder.setTargetFrameRate(Range(fps, fps))` is honoured, the camera already gives
  that rate and the gate passes each frame.
- **The analyzer** runs on one background executor: each frame the gate hands over goes through `FrameCopier`,
  which copies the three planes' `ByteBuffer`s into three reused `ByteArray`s as they are (row and pixel strides
  kept, each buffer's `remaining()` bytes, so a short last row stays short), with `imageInfo.rotationDegrees` as the
  rotation, and calls `port.push`. The `ImageProxy` is closed in a `finally`.
- **`fun unbind()`** unbinds both use cases and sets `state` to `Idle`. The camera opens only between `bind` and
  `unbind`. `VideoCamera` asks part 2 to bind as soon as the call is placed or answered with `camera = true` and the
  call window is on screen, without waiting for the core; part 2 binds only while the call window is on screen and
  `sending` (spec "The camera").
- **Back lens:** `rotationDegrees` already accounts for the lens; the front lens's frames are sent as the sensor
  gives them (not mirrored), so the other person sees the owner the right way round (spec "The camera"), checked by
  AC-16.

### The renderer (`media/video/PictureRenderer.kt`, `PictureTransform.kt`)

- **`PictureRenderer`:** a GL ES 3 class for part 2's `AndroidExternalSurface`: three `GL_R8` textures (luma `w × h`,
  chroma `(w + 1) / 2 × (h + 1) / 2`), uploaded after `glPixelStorei(GL_UNPACK_ALIGNMENT, 1)` (the 480p chroma
  rows are 427 bytes wide), a vertex and a fragment shader converting BT.601 limited range YUV to RGB (openh264's
  output), `fun draw(picture: Picture?, viewWidth, viewHeight, dim: Boolean)`; `null` redraws the last picture;
  `dim` draws it at 40 % (the "Video paused" row). Textures are reallocated only when the size changes.
- **`PictureTransform`:** a pure function from the picture's size and rotation and the view's size to the vertex
  matrix, filling the view and cropping (centre crop), with the rotation applied; unit-tested without GL.

### Telecom and the service (item 25's `TelecomCalls.kt`, `CallService.kt`, `CallsServiceModule.kt`)

- **`TelecomCalls`:** `registerAppWithTelecom(CAPABILITY_BASELINE or CAPABILITY_SUPPORTS_VIDEO_CALLING)`;
  `addCall` uses `CALL_TYPE_VIDEO_CALL` for a call placed or offered with video, else `CALL_TYPE_AUDIO_CALL`; an
  incoming video call answered in ZapFast with the camera calls `answer(CALL_TYPE_VIDEO_CALL)`. `onAnswer` passes
  the camera rule of "Placing and answering". A call that turns into video or back keeps the type it began with
  unless `core-telecom`'s `CallControlScope` offers a way to change it at build time, in which case the type follows
  the screen (plan question 4); `build.md` records which. It applies "Video routes".
- **`CallsServiceModule`:** gains `VideoCalls` for `TelecomCalls` and `CallService`.
- **`CallService`:** no `camera` foreground-service type, since the camera opens only while the call window is on
  screen (resumed or in PiP), which Android is assumed to count as in use (spec "Permissions"' assumption, checked
  by AC-12 in part 2's hands-on run on both phones). If a phone refuses it, the service adds
  `FOREGROUND_SERVICE_TYPE_CAMERA` with `startForeground` while the call window is on screen only, never from the
  background, and the manifest gains the type and `FOREGROUND_SERVICE_CAMERA`; `build.md` records it. The
  notification's Answer action passes the camera rule of "Placing and answering".
- The ongoing notification's text follows `VideoCalls.view`'s screen (below).

### Words

In `:core:notifications`' `strings.xml`: `call_incoming_video` ("Incoming video call") on the ringing notification of
a video offer, and `call_ongoing_video` ("Ongoing video call") on the ongoing notification while `VideoCalls.view`'s
screen is `Video`; item 25's `call_phone_only_video` stays for the cases item 25 keeps. The screens' words come with
part 2, in `:feature:calls`.

### The fake core (`testing/`)

- `FakeCoreBridge` records `SetCallCamera`, `RestartCallCamera`, `SetVideoCap`, `StartCall`'s and `AnswerCall`'s
  flags; `emitCall(…)` takes the four new fields; `emitCameraFailure(asking)`.
- `FakeVideoPort` records pushed frames and serves queued pictures; `TestPictures.moving(step, frame)` draws a moving
  colour bar picture at each video step's size (tight I420), so part 2's screenshots use no real picture.
- `FakeCameraDevice` (settable `lenses` and `state`) and `FakeHeatSource` (settable `level`).
- Helpers for the spec's fake core cases: their camera off and on, a switch request made and withdrawn, an ask
  answered, withdrawn and lapsed, pictures that stop, `CouldNotSwitch` and the camera failing.

### Logging

`VideoCamera`, `VideoAsks`, `HeatCap` and `CameraController` log one line per change through `ZapLog` (item 16) with
the kind, the video step, the heat level and the outcome only ("video: sending on", "video: ask lapsed", "video: cap
480p 15", "video: camera in use"); no picture, frame contents, generation, id, chat, name or number (F-SEC-8, AC-20).

### The frame copy benchmark (AC-22)

- **`FrameCopyBenchmark`** (androidTest in `:core:bridge`, annotated with `FrameCopyBench`, an annotation class in
  the same package; run on the real core with no network): loopback on; for 540p and 720p, 750 frames at 25 frames
  a second. Its own copy loop matches `FrameCopier` (`:core:media` depends on `:core:bridge`, so it cannot use that
  class): it copies drawn `ImageProxy`-shaped planes with a row stride of `width + 64`, a chroma pixel stride of 2
  and a short last row, pushes them, and pulls each picture back, on two threads at once (both ways). The strides
  are assumed from what Qualcomm and MediaTek cameras usually give; the build reads the real strides from
  `ImageProxy` on both phones, records them in `build.md`, and runs the benchmark again with them if they differ. It
  records the median and 95th percentile time per push and per pull and the heap and native memory before and
  after, reports them with `InstrumentationRegistry.getInstrumentation().sendStatus` (the script prints them), and
  fails if the 95th percentile of push plus pull is over 16 ms (TRD TR-4's threshold; a frame at 25 frames a second
  has 40 ms).
- **Left out of other runs:** `core/bridge/build.gradle.kts` sets `testInstrumentationRunnerArguments["notAnnotation"]
  = "com.xenostar.zapfast.core.bridge.FrameCopyBench"`, so CI's emulator job and a plain `phone-tests.ps1` run skip
  it.
- **`scripts/phone-tests.ps1 -Benchmark`** runs only `:core:bridge:connectedDebugAndroidTest` with
  `-Pandroid.testInstrumentationRunnerArguments.annotation=com.xenostar.zapfast.core.bridge.FrameCopyBench` (which
  replaces `notAnnotation`), checks only that module's result file, and prints the reported figures. It takes the
  phone offline and puts the network back as every run does.
- **When:** at the end of `feature/video-bridge`, on both phones (the gate under "When"). Over budget: part 2 is not
  written and the transport changes first (direct `ByteBuffer`s through a JNI function beside UniFFI, plan question
  5's fallback), with the plan updated in the same commit.

### Order of work

For the owner's Claude Code session, at the time "When" gives.

1. **Fork point 0** (the orientation check and the ask states), recorded in `build.md`.
2. **The fork pull request**, from the owner's computer, rebased on item 25's two.
3. **`feature/video-bridge`:** the submodule move, "Bridge contract" with its tests, `model/` (with the coroutines
   dependency), `CoreBridge`, `VideoPort`, `RealCoreBridge`, the fakes, and the benchmark with `-Benchmark`. Item
   25's callers of `StartCall`, `AnswerCall` and `LiveCall` are updated here with `video = false`, `camera = false`
   and the new fields' defaults, so the branch builds and behaves as before. Checks: the core build and the Rust
   checks; then `:core:model`, `:core:bridge` and `:core:testing`; then everything; then the benchmark on both
   phones (the owner told first: each phone is offline about 3 minutes).
4. **`feature/video-data`:** `data/calls/video/` with its tests, the `CallRepository` and `CallNotes` edits,
   `media/video/`, `TelecomCalls`, `CallService`, `CallsServiceModule`, the notification words, the system reviews
   and the "Document edits". Still nothing registered, started or opened.
5. **Part 2:** written at the time "When" gives, agreed, then built.

### Risks

- **The orientation field** (fork point 0): if the library cannot set it, the fallback turns frames on the phone's
  core thread, and each rotation costs a new encoder and a keyframe; the round-trip test pins the mapping either
  way, and AC-16 checks WhatsApp's phone app. Riskiest: order item 1 (fork point 0), since fork point 3 and part of
  fork point 2 depend on its answer.
- **The frame copy** (the copies listed under "Bridge contract", at up to 1280×720 and 25 frames a second): measured
  by the benchmark before part 2 is written.
- **CameraX on two makers' phones** (sizes offered, the camera taken by another app, the front lens): the
  `ResolutionSelector` fallback covers a size the phone does not offer, `startedFor` covers the camera held by
  another app, and AC-16's run checks both phones.
- **The camera in PiP** without a `camera` foreground-service type: see "Telecom and the service".
- **The seam's capture loop waits on the app:** `read` waits at most `SEAM_WAIT` and answers `Idle`, so a stopped
  camera never holds the capture thread past `CAMERA_RELEASE`; pinned by `frames_stopping_sends_nothing`.
- **The fork pull request's order:** it touches `calls.rs` and `worker/calls.rs`, which item 25's pull requests also
  touch; it is rebased on both, and its tests run after the rebase.
- **Heat while decoding:** decoding their picture is not capped (spec "Risks and limits"); AC-17 measures it.

### Proof

These are the criteria part 1 can show. AC-1, AC-3, AC-4, AC-5, AC-7, AC-12, AC-16, AC-17, AC-19, AC-21 and AC-23,
and the hands-on part of the rest, come with part 2. Tests that wait use `TestScope`'s virtual time and a fixed
`Clock`.

| Criterion | Shown by |
|---|---|
| AC-2 (data) | `VideoViewTest`: one test per table row, the first matching row wins, placing, ringing and connecting with video and the camera off, "Connecting video…" for 5 s then the photo, never `TheirCameraOff` while `peerCamera`, a held call keeping its screen; `VideoCallsTest`: `null` and non-`null` views |
| AC-6 (data) | `VideoCameraTest`: sending from the four conditions; nothing sent for the starting flag; each turn-off reason; `InUse` and `Failed` (`FakeCameraDevice`); a `CameraFailure`; sending again on screen with the last lens; the lens switch restarting the core's camera |
| AC-8 (data) | `CallNotificationsTest` (item 25's, extended): "Incoming video call" for a video offer; the phone-only video text kept for busy and ringing off |
| AC-9 (data) | `CallRepositoryTest.answerSendsTheCameraFlag`; `TelecomCallsTest.answerPassesTheCameraRule`; `CallNotificationsTest.ongoingFollowsTheScreen` |
| AC-10 (data) | `VideoAsksTest`: answered, withdrawn, lapsed at 60 s, answered at 59 s, ended by their app, `CouldNotSwitch` and `CameraFailed`; a later request after each; Switch, Not now, withdrawn, the camera button after Not now, Switch and Not now together; the rule while asking; `CallNotesTest`: no `WantsVideo` |
| AC-11 (data) | `VideoRoutesTest`: each moment, owner picked and ZapFast chose; `TelecomCallsTest.appliesTheVideoRoute`; `CallServiceTest.noProximityOnTheVideoScreen` |
| AC-13 | `HeatCapTest` on `FakeHeatSource`: each level; a lower level held for 10 s (no change) and for 30 s (raised); the cap sent at session start and on each change; critical turns the camera off with the note; `turnOn` at critical answers `TooHot`. `VideoBaseTest`; `FrameGateTest` (25 and 15 from 30) |
| AC-14 (data) | `VideoCameraTest.holdStopsAndResumes` (wanted kept, sends again only if wanted and on screen) |
| AC-15 | the tests under "Bridge contract" |
| AC-18 | the tests under "Fork requirement" |
| AC-20 | `VideoLoggingTest` in `:core:data` (each log line holds only the listed words); `toString` tests in `:core:model`; `debug_hides_picture_contents`; item 25's `scrubber_masks_call_ids` |
| AC-22 | `FrameCopyBenchmark` on both phones, recorded in `build.md` |
| (camera) | `FrameCopierTest` (each stride and pixel stride, a short last row, the rotation passed, the proxy always closed); `CameraRulesTest` (the size per cap, the error mapping) |
| (renderer) | `PictureTransformTest` (each rotation, portrait and landscape views, the crop); the chroma size and unpack alignment are checked in part 2's screenshots of a 480p picture |

Commands: the core build and the Rust checks; then, module by module, compile, detekt and unit tests for
`:core:model`, `:core:bridge`, `:core:testing`, `:core:data`, `:core:media`, `:core:notifications` and `:service`;
then `spotlessCheck detekt lint test verifyRoborazziDebug`; then `.\scripts\phone-tests.ps1 -Benchmark` on both
phones.

Hands-on: none in part 1 beyond the benchmark; part 2 holds the hands-on runs of AC-11, AC-12, AC-14, AC-16, AC-17,
AC-19 and AC-23.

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
- **the camera permission request** with the microphone's, `CameraController.init()`, and binding
  `CameraController` and `PictureRenderer` to the window;
- **starting** `VideoCalls`, `VideoCamera`, `VideoAsks`, `HeatCap` and `PowerHeatSource` with the call session;
- **the manifest:** `CAMERA`, `<uses-feature android:name="android.hardware.camera.any" android:required="false">`,
  and `CallActivity`;
- **the screenshots** and the hands-on runs of AC-11, AC-12, AC-14, AC-16, AC-17, AC-19 and AC-23, with the checks
  under "Risks" and `RAISED_PHONES` filled from AC-17.

### Document edits

In `feature/video-data` (plan question 6):
- **TRD §7.10 "Video":** the `ImageAnalysis` target follows the cap (854×480, 960×540, 1280×720) in place of
  640×480; the cap table in place of "480p at 15–24 fps" and "360p/12 fps at moderate"; frames as YUV planes with
  their strides, repacked in the core; `call_latest_picture(stream)` in place of `call_latest_remote_frame()`; PiP on
  the call window (`CallActivity`) in place of `MainActivity`.
- **TRD §7.10 "Incoming":** "(and `camera` for video)" goes; in its place, the decision under "Telecom and the
  service" (no `camera` type, checked by AC-12, with the fallback).
- **TRD §4.2:** the seam is `VideoSeam` (`video_seam.rs`), not `CameraSource`.
- DESIGN §11's lines go in part 2's `DESIGN:` pull request.

### Rejected alternatives

- **Repacking the planes in Kotlin before the push:** one tight copy crosses, but the analyzer thread then does a
  second pass over every plane while it holds the `ImageProxy`, so `KEEP_ONLY_LATEST` drops more frames (not
  measured); the core's capture thread repacks instead.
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
- **Waiting in `Camera::open` for the first frame:** a true `Mode`, but it would hold up ringing and answering, and
  the worker, until the call window shows; the nominal `Mode` and `Read::Resized` give the same result without the
  wait.
- **Keeping the core's capture running across a lens switch:** no restart, but it departs from the spec (fork point
  1) and would stretch a lens of another size.

## Questions for the owner

1. **EGM review of this plan** (a second opinion from fresh reviewers who haven't seen our work; the review tool is
   added to this session only): run it before you agree the plan? Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes, as recommended ("go ahead with all six").

2. **If WhatsApp's library can't set the picture's rotation** (fork point 0, the orientation check, checks this first): use the fallback, where
   ZapFast turns each frame upright itself, rather than changing the WhatsApp library outside the fork?
   Recommendation: yes. Turning the phone then costs the other person a short blur while a new keyframe arrives, and
   no second pull request outside the fork is needed.
   **Answer (owner, 2026-12-24):** yes, as recommended ("go ahead with all six").

3. **The camera's size follows the heat steps.** When the picture quality steps down for heat, ZapFast restarts the
   camera at the smaller size, so the other person's picture of you freezes for under a second at that moment.
   Recommendation: yes, since capturing smaller is what cools the phone; heat steps are rare and hold for 30 seconds.
   **Answer (owner, 2026-12-24):** yes, as recommended ("go ahead with all six").

4. **What Android shows for a call that changes to video mid-call.** Android's call library may not let ZapFast
   change a call from voice to video once it has started. Where it can't, cars and watches keep showing the call as
   it began. Recommendation: accept that, use the change where the library allows it, and record which in the build
   notes.
   **Answer (owner, 2026-12-24):** yes, as recommended ("go ahead with all six").

5. **The frame copy benchmark.** It runs on both phones before part 2, through a new `-Benchmark` switch on the
   phone tests script, and takes each phone offline for about 3 minutes. If it's over budget, part 2 waits while the
   transport changes. Recommendation: yes, as the spec's AC-22 asks.
   **Answer (owner, 2026-12-24):** yes, as recommended ("go ahead with all six").

6. **The TRD edits** (the capture size, the cap table, the picture function's name, the seam's name and PiP on the
   call window): the build session makes them in the data pull request, as listed under "Document edits"?
   Recommendation: yes, as for item 25.
   **Answer (owner, 2026-12-24):** yes, as recommended ("go ahead with all six").

## Decided while building

None.

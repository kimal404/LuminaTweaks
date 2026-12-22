# GameDeck Screen Recorder Redesign (`MediaProjection` + HW `MediaRecorder` + `AudioCaptureHelper`)

**Date:** 2026-12-22  
**Status:** Draft (pending approval)  
**Reference:** `kimal404/RekamKuy` (`ScreenRecordService`, `AudioCaptureHelper`, `CodecCapabilityHelper`)

## 1. Intent & Why

The previous GameDeck screen recorder relied on `/system/bin/screenrecord` via `su`. Sending `SIGSTOP` to pause it freezes SurfaceFlinger's `BufferQueue`, locking the device screen. It also cannot record internal game audio or microphone input.

Users need a lightweight, smooth screen recorder inside GameDeck that:
- Records smoothly at **1080p (30 / 60 / 90 FPS)** without dropping game FPS.
- Supports **Pause / Resume** from the compact floating pill (`FloatingRecordPill`) into a **single continuous MP4** without ever freezing the screen.
- Supports selectable audio: **Tanpa suara**, **Audio Internal (Game)**, **Mikrofon**, or **Internal + Mic**.

## 2. Goals, Non-Goals, Anti-Goals

- **Goals:**
  - Hardware-accelerated H.264 recording (`MediaRecorder` `VideoSource.SURFACE` + `MediaProjection`).
  - Smooth, freeze-free Pause / Resume producing 1 valid MP4 saved to `Movies/LuminaTweaks` via `MediaStore`.
  - User-selectable Resolution (`720p`, `1080p`, `Asli`), FPS (`30`, `60`, `90` gated by display Hz & HW encoder capability), Bitrate (`4`, `8`, `12`, `16` Mbps), and Audio (`Off`, `Internal`, `Mic`, `Internal + Mic`).
  - Minimal game interruption: transparent permission bridge activity (`noHistory`, zero transition animation) + compact `28.dp` M3E `FloatingRecordPill` (`[● mm:ss] [⏸/▶] [■]`).
- **Non-Goals:**
  - Facecam overlay, live streaming, or in-app video trimming/editing.
  - Recording audio from apps that explicitly block `AudioPlaybackCapture` (`allowAudioPlaybackCapture="false"`).
- **Anti-Goals:**
  - Freezing the screen on pause or blocking the UI thread during muxing/saving.
  - Requiring `FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION` on the always-running `GameDeckService` (breaks Android 14/15 FGS rules).

## 3. Constraints

- `minSdk = 26`, `targetSdk = 35` (`Android 15` FGS & `MediaProjection` compliance).
- `AudioPlaybackCapture` requires Android 10+ (API 29+); on API 26–28, only `Off` and `Mic` are enabled.
- Android 14+ requires a fresh `MediaProjection` user-consent result per session and starting the `mediaProjection` FGS *after* receiving that result.

## 4. Approaches Considered

1. **Approach A1 (Selected — `RekamKuy` Hybrid):** `MediaProjection` + HW `MediaRecorder` (`pause()`/`resume()` native API 24+) for video + parallel `AudioCaptureHelper` (`AudioPlaybackCapture` + `AudioRecord` + `MediaCodec` AAC) with pause-aware PTS + zero-reencode `MediaMuxer` on stop.
   - *Why picked:* Reuses battle-tested code from the user's own `RekamKuy` repo, avoids OEM `MediaCodec` video encoder quirks while remaining 100% HW-accelerated, keeps video and audio cleanly in sync across pauses, and supports all 4 audio modes + 30/60/90 FPS.
2. **Approach A2 (Raw `MediaCodec` Video + Single Live `MediaMuxer`):** Full manual `MediaCodec` video surface pipeline.
   - *Trade-off:* Higher maintenance & OEM encoder compatibility risk (MediaTek/Exynos/Snapdragon quirks) for no practical benefit over `MediaRecorder` HW surface encoding.
3. **Approach B (`MediaRecorder` alone):** Cannot capture internal game audio (`AudioPlaybackCapture` requires `AudioRecord`).
4. **Approach C (Segmented `/system/bin/screenrecord`):** Cannot capture internal/mic audio and introduces gaps on every pause/resume.

## 5. Architecture & Design

### 5.1 Components

1. **`GameDeckRecordPermissionActivity`** (`Theme.Translucent.NoTitleBar`, `excludeFromRecents="true"`, `noHistory="true"`):
   - Triggered by `GameDeckService` when user taps **Mulai**.
   - If audio mode needs `RECORD_AUDIO` and permission is missing: tries best-effort silent `pm grant` via `su` first (since LuminaTweaks is a root manager), falling back to standard runtime permission prompt.
   - Launches `MediaProjectionManager.createScreenCaptureIntent()`.
   - On `RESULT_OK`, forwards `resultCode`, `resultData`, and `ScreenRecordConfig` to `GameDeckRecordService` (`ACTION_START`) and immediately `finish()` with zero animation.
   - On cancel/deny, updates status notice and finishes cleanly.

2. **`GameDeckRecordService`** (`foregroundServiceType="mediaProjection|microphone"`):
   - Dedicated foreground service that lives *only* during an active recording & save cycle (Android 14/15 compliant).
   - Actions: `ACTION_START`, `ACTION_TOGGLE_PAUSE`, `ACTION_STOP`.
   - Exposes `StateFlow<GameDeckRecordSessionState>` (`isRecording`, `isPaused`, `isSaving`, `elapsedSec`, `noticeEvent`) observed by `GameDeckService`.
   - **Video pipeline:** `MediaRecorder` (`VideoSource.SURFACE`, `MPEG_4`, `H264`, width/height aligned to multiples of 16, configured bitrate & FPS with safe fallback to 60 FPS if 90 FPS `prepare()` fails) attached to `MediaProjection.createVirtualDisplay(...)`.
   - **Audio pipeline (`GameDeckAudioCapture`):** Adapted from `RekamKuy`'s `AudioCaptureHelper` (48 kHz stereo AAC-LC 192 kbps, 0.72f headroom mix for Internal + Mic):
     - Fixes `API 26–28` gate so `MICROPHONE` works below Android 10 (only `SYSTEM` requires API 29+).
     - Adds `setPaused(Boolean)`: while paused, keeps reading and discarding PCM frames from `AudioRecord` without encoding or advancing `presentationTimeUs` — prevents kernel buffer stalls, prevents stale audio on resume, and keeps audio PTS synchronized with `MediaRecorder.pause()` / `resume()`.
   - **Stop & Save:**
     - If currently paused, resumes briefly or stops cleanly (`MediaRecorder.stop()` supports stopping from paused state on API 24+, wrapped safely).
     - Stops `GameDeckAudioCapture`, releases `VirtualDisplay` & `MediaProjection`.
     - Runs zero-reencode `MediaExtractor` + `MediaMuxer` merge on `Dispatchers.IO` (falls back to video-only if audio track is empty/unavailable).
     - Copies final MP4 to `MediaStore.Video.Media` (`Movies/LuminaTweaks/REC_yyyyMMdd_HHmmss.mp4`), deletes cache temp files, posts completion notice, and calls `stopSelf()`.

3. **`GameDeckCodecHelper`** (adapted from `RekamKuy`'s `CodecCapabilityHelper`):
   - Queries max display refresh rate + HW AVC (`video/avc`) encoder max supported FPS for the selected resolution.
   - Enables/disables `30`, `60`, `90` FPS options cleanly in the UI and auto-clamps config if resolution changes make `90 FPS` unsupported.

4. **Config & UI (`GameDeckScreenRecord.kt` + `GameDeckService.kt`):**
   - `ScreenRecordConfig` adds:
     - `fps: Int = 60` (`30`, `60`, `90`)
     - `audioMode: ScreenRecordAudioMode` (`OFF`, `INTERNAL`, `MIC`, `INTERNAL_AND_MIC`; default `INTERNAL` on API 29+, `OFF` on API 26–28)
     - Default `quality = ScreenRecordQuality.SMOOTH` (`1080p`)
   - `DeckScreenRecordPanel` adds compact M3E segmented selectors for **FPS (30 / 60 / 90)** and **Audio (Mati / Internal / Mic / Semua)** alongside existing Resolution, Bitrate, and Auto-Collapse rows.
   - `FloatingRecordPill` remains the compact `28.dp` M3E capsule (`[● mm:ss] [⏸/▶] [■]`), now wired to `GameDeckRecordService` (`ACTION_TOGGLE_PAUSE`, `ACTION_STOP`).
   - `GameDeckService` replaces the old `GameDeckScreenRecorder` (`su screenrecord`) with observation of `GameDeckRecordService.state`.

### 5.2 Manifest Updates (`manager/app/src/main/AndroidManifest.xml`)

- Add permissions: `RECORD_AUDIO`, `FOREGROUND_SERVICE_MEDIA_PROJECTION`, `FOREGROUND_SERVICE_MICROPHONE`.
- Register `GameDeckRecordPermissionActivity` (translucent, `excludeFromRecents="true"`, `noHistory="true"`).
- Register `GameDeckRecordService` (`android:foregroundServiceType="mediaProjection|microphone"`).

## 6. Verification Plan

- Compile with `:app:compileDebugKotlin` (and `:app:assembleDebug` if needed).
- Push with `[skip ci]` for on-device test by user:
  - Test 1080p 60 FPS (and 90 FPS if supported) with Pause → Resume → Stop → verify single playable MP4 in `Movies/LuminaTweaks` with no screen freeze.
  - Test all 4 audio modes (`Mati`, `Internal`, `Mic`, `Internal + Mic`) and verify A/V sync across multiple pauses.

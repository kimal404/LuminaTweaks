# GameDeck Screen Recorder (`MediaProjection` + M3E Expressive UI) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace the `/system/bin/screenrecord` root recorder in GameDeck with a hardware-accelerated `MediaProjection` + `MediaRecorder` + `GameDeckAudioCapture` pipeline supporting 30/60/90 FPS, selectable Internal/Mic/Both/Off audio, freeze-free Pause/Resume into a single MP4, and an expressive Material 3 Expressive (`m3e`) recording panel.

**Architecture:** A dedicated `GameDeckRecordService` (`foregroundServiceType="mediaProjection|microphone"`) runs only during active recording and saving, launched via a translucent `GameDeckRecordPermissionActivity` so the user stays in-game. Video uses hardware H.264 `MediaRecorder` (`VideoSource.SURFACE`) with native API 24+ `pause()`/`resume()`, paired with a parallel `GameDeckAudioCapture` (`AudioPlaybackCapture` + `AudioRecord` → AAC) that discards PCM while paused so audio and video PTS stay synchronized before zero-reencode `MediaMuxer` merge and `MediaStore` save to `Movies/LuminaTweaks`. `GameDeckService` observes `GameDeckRecordService.sessionState` to drive the expressive `DeckScreenRecordPanel` and compact `28.dp` `FloatingRecordPill`.

**Tech Stack:** Kotlin, Jetpack Compose, Material 3 Expressive (`androidx.compose.material3:1.6.0-alpha01`, `MaterialShapes`, `ToggleButton`, `ButtonGroupDefaults`, `MaterialTheme.motionScheme`), Android `MediaProjection`, `MediaRecorder`, `AudioPlaybackCapture`, `MediaCodec`, `MediaExtractor`, `MediaMuxer`, `MediaStore`.

**Spec:** `docs/superpowers/specs/2026-12-22-gamedeck-screen-recorder-design.md`

## Global Constraints

- `minSdk = 26`, `targetSdk = 35` (`manager/app/build.gradle.kts`); do not add new Gradle dependencies.
- `AudioPlaybackCapture` requires API 29+; API 26–28 must still allow `OFF` and `MIC`.
- Never add `mediaProjection` to `GameDeckService`'s `foregroundServiceType`; only `GameDeckRecordService` declares `mediaProjection|microphone` and starts foreground *after* receiving `MediaProjection` consent.
- Output files save to `Movies/LuminaTweaks/REC_yyyyMMdd_HHmmss.mp4` via `MediaStore` (API 29+) or public `Movies/LuminaTweaks` + `MediaScannerConnection` (API 26–28).
- UI must follow M3E guidelines: `MaterialShapes` morph (`Circle` ↔ `Cookie9Sided`), connected `ToggleButton` groups (`ButtonGroupDefaults.ConnectedSpaceBetween`, `connectedLeading/Middle/TrailingButtonShapes`, `Role.RadioButton`), `MaterialTheme.motionScheme` specs, paired color roles (`errorContainer`/`onErrorContainer`, `primary`/`onPrimary`, `surfaceContainer*`).
- All git commits must include `[skip ci]` unless user asks to trigger GitHub Actions.

## Review Focus

1. **Stopping while paused:** Calling `ACTION_STOP` while `MediaRecorder` is paused must cleanly finalize the MP4 and stop `GameDeckAudioCapture` without throwing or hanging.
2. **90 FPS unsupported on device/resolution:** `GameDeckCodecHelper` gates `90 FPS` against display max Hz and HW AVC encoder caps; if `MediaRecorder.prepare()` still fails at >60 FPS, retry automatically at 60 FPS before failing.
3. **Silent game or blocked `AudioPlaybackCapture`:** If internal audio capture fails to initialize or produces an empty file, video recording still succeeds and `muxVideoAndAudio` falls back cleanly to video-only MP4.
4. **System revokes `MediaProjection` mid-recording:** `MediaProjection.Callback.onStop()` triggers `stopAndSaveRecording()` safely via atomic guard without double-stop crashes.
5. **User cancels permission dialog or denies `RECORD_AUDIO`:** `GameDeckRecordPermissionActivity` finishes cleanly with zero animation and emits a notice without leaving `isRecording` stuck true.

---

### Task 1: Manifest, Models, and Hardware Capability Helper

**Files:**
- Modify: `manager/app/src/main/AndroidManifest.xml`
- Modify: `manager/app/src/main/java/com/luminatweaks/gamedeck/GameDeckModels.kt`
- Create: `manager/app/src/main/java/com/luminatweaks/gamedeck/GameDeckCodecHelper.kt`

**Interfaces:**
- Produces in `GameDeckCodecHelper.kt`:
  - `internal data class ScreenRecordFpsOption(val fps: Int, val supported: Boolean, val reason: String?)`
  - `internal object GameDeckCodecHelper`:
    - `fun resolveTargetSize(context: Context, maxShortSide: Int?): Pair<Int, Int>` (both dimensions aligned to multiples of 16, respecting current orientation)
    - `fun getMaxDisplayRefreshRate(context: Context): Int`
    - `fun getMaxAvcEncoderFps(width: Int, height: Int): Int`
    - `fun getFpsOptions(context: Context, maxShortSide: Int?): List<ScreenRecordFpsOption>` (returns options for `30`, `60`, `90`)
- Produces in `GameDeckModels.kt`:
  - `GameDeckUiState` retains `isScreenRecording`, `isScreenRecordPaused`, `screenRecordElapsedSec`, adds `isScreenRecordSaving: Boolean = false`.

- [ ] **Step 1: Update `AndroidManifest.xml`**
  Add `RECORD_AUDIO`, `FOREGROUND_SERVICE_MEDIA_PROJECTION`, and `FOREGROUND_SERVICE_MICROPHONE` permissions. Register `.gamedeck.GameDeckRecordPermissionActivity` (`Theme.Translucent.NoTitleBar`, `exported="false"`, `excludeFromRecents="true"`, `noHistory="true"`) and `.gamedeck.GameDeckRecordService` (`exported="false"`, `foregroundServiceType="mediaProjection|microphone"`).
- [ ] **Step 2: Add `isScreenRecordSaving` to `GameDeckUiState` in `GameDeckModels.kt`**
  Add `val isScreenRecordSaving: Boolean = false` next to `isScreenRecordPaused`.
- [ ] **Step 3: Create `GameDeckCodecHelper.kt`**
  Adapt `RekamKuy`'s `CodecCapabilityHelper` to compute orientation-aware target `(width, height)` aligned to multiples of 16, query max display Hz + HW AVC encoder FPS, and return `30`/`60`/`90` `ScreenRecordFpsOption` entries.
- [ ] **Step 4: Verify compilation**
  Run: `bash ./gradlew :app:compileDebugKotlin --no-daemon`
  Expected: `BUILD SUCCESSFUL`
- [ ] **Step 5: Commit**
  `git add` the 3 files and commit with `feat(gamedeck): add recorder manifest entries and codec helper [skip ci]`.

---

### Task 2: Pause-Aware Audio Capture Pipeline (`GameDeckAudioCapture`) & Config

**Files:**
- Create: `manager/app/src/main/java/com/luminatweaks/gamedeck/GameDeckAudioCapture.kt`
- Modify: `manager/app/src/main/java/com/luminatweaks/gamedeck/GameDeckScreenRecord.kt` (`ScreenRecordConfig` & `ScreenRecordPrefs` only)

**Interfaces:**
- Produces in `GameDeckAudioCapture.kt`:
  - `enum class ScreenRecordAudioMode(val key: String, val label: String)` with entries `OFF("off", "Mati")`, `INTERNAL("internal", "Internal")`, `MIC("mic", "Mic")`, `INTERNAL_AND_MIC("both", "Semua")` + `companion object { fun defaultMode(): ScreenRecordAudioMode; fun fromKey(raw: String?): ScreenRecordAudioMode }`.
  - `internal class GameDeckAudioCapture(context: Context, mediaProjection: MediaProjection, mode: ScreenRecordAudioMode, outputFile: File)`:
    - `fun start(): Boolean`
    - `fun setPaused(paused: Boolean)`
    - `fun stop()`
- Produces in `GameDeckScreenRecord.kt`:
  - `ScreenRecordConfig(quality = ScreenRecordQuality.SMOOTH, fps = 60, bitrateMbps = 8, audioMode = ScreenRecordAudioMode.defaultMode(), autoCollapse = true)` and `ScreenRecordPrefs` persisting `fps` and `audio_mode`.

- [ ] **Step 1: Implement `ScreenRecordAudioMode` and `GameDeckAudioCapture`**
  Adapt `RekamKuy`'s `AudioCaptureHelper` (48 kHz stereo PCM → AAC-LC 192 kbps → `MediaMuxer` temp `.mp4`, `0.72f` mix headroom for `INTERNAL_AND_MIC`):
  - Gate only `AudioPlaybackCapture` (`INTERNAL` / internal part of `INTERNAL_AND_MIC`) on `Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q`, so `MIC` works on API 26–28.
  - Add `AtomicBoolean paused` controlled by `setPaused(Boolean)`: while `paused.get()` is true, `captureLoop()` continues reading from open `AudioRecord`(s) and discards the PCM samples without calling `encodePcm()` or advancing `presentationTimeUs`.
  - Handle short/empty streams and release `AudioRecord`, `MediaCodec`, and `MediaMuxer` idempotently in `stop()`.
- [ ] **Step 2: Update `ScreenRecordConfig` and `ScreenRecordPrefs` in `GameDeckScreenRecord.kt`**
  Add `fps: Int = 60` (`30`, `60`, `90`) and `audioMode: ScreenRecordAudioMode = ScreenRecordAudioMode.defaultMode()`, default `quality` to `ScreenRecordQuality.SMOOTH` (`1080p`), and persist them in `ScreenRecordPrefs`.
- [ ] **Step 3: Verify compilation**
  Run: `bash ./gradlew :app:compileDebugKotlin --no-daemon`
  Expected: `BUILD SUCCESSFUL`
- [ ] **Step 4: Commit**
  Commit `GameDeckAudioCapture.kt` and `GameDeckScreenRecord.kt` with `feat(gamedeck): add pause-aware GameDeckAudioCapture and recorder config [skip ci]`.

---

### Task 3: `GameDeckRecordService` & `GameDeckRecordPermissionActivity`

**Files:**
- Create: `manager/app/src/main/java/com/luminatweaks/gamedeck/GameDeckRecordService.kt`
- Create: `manager/app/src/main/java/com/luminatweaks/gamedeck/GameDeckRecordPermissionActivity.kt`

**Interfaces:**
- Consumes: `GameDeckCodecHelper`, `GameDeckAudioCapture`, `ScreenRecordAudioMode`, `ScreenRecordConfig` (`quality`, `fps`, `bitrateMbps`, `audioMode`, `autoCollapse`).
- Produces in `GameDeckRecordService.kt`:
  - `internal data class GameDeckRecordNotice(val key: Long, val message: String, val icon: String)`
  - `internal data class GameDeckRecordSessionState(val isRecording: Boolean = false, val isPaused: Boolean = false, val isSaving: Boolean = false, val elapsedSec: Int = 0, val notice: GameDeckRecordNotice? = null)`
  - `class GameDeckRecordService : Service()` with companion:
    - `val sessionState: StateFlow<GameDeckRecordSessionState>`
    - `fun startRecording(context: Context, resultCode: Int, resultData: Intent, config: ScreenRecordConfig)`
    - `fun togglePause(context: Context)`
    - `fun stopRecording(context: Context)`
    - `fun emitNotice(message: String, icon: String)`
- Produces in `GameDeckRecordPermissionActivity.kt`:
  - `class GameDeckRecordPermissionActivity : ComponentActivity()` with `companion object { fun launch(context: Context, config: ScreenRecordConfig) }`.

- [ ] **Step 1: Implement `GameDeckRecordService.kt`**
  - Starts foreground with `FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION` (plus `FOREGROUND_SERVICE_TYPE_MICROPHONE` when `audioMode != OFF` and `RECORD_AUDIO` is granted) on API 29+.
  - Configures `MediaRecorder` (`VideoSource.SURFACE`, `MPEG_4`, `H264`, target size from `GameDeckCodecHelper.resolveTargetSize`, bitrate, FPS; if `fps > 60` fails `prepare()`, automatically resets and retries at `60` FPS).
  - Creates `VirtualDisplay` attached to `mediaRecorder.surface` and registers `MediaProjection.Callback.onStop()` → `stopAndSaveRecording()`.
  - Starts `GameDeckAudioCapture` when `audioMode != OFF`; if audio fails to start, continues video-only gracefully.
  - Implements `togglePause()`: calls `mediaRecorder.pause()`/`resume()`, `audioCapture?.setPaused(...)`, and updates pause-aware timer (`accumulatedMs` + `segmentStartMs`).
  - Implements `stopAndSaveRecording()`: safely stops `MediaRecorder` (including from paused state), stops `GameDeckAudioCapture`, releases `VirtualDisplay` & `MediaProjection`, runs zero-reencode `muxVideoAndAudio()` on `Dispatchers.IO`, saves to `Movies/LuminaTweaks/REC_yyyyMMdd_HHmmss.mp4` via `MediaStore` (API 29+) or public file + `MediaScannerConnection` (API 26–28), cleans temp cache files, emits completion notice, and calls `stopSelf()`.
- [ ] **Step 2: Implement `GameDeckRecordPermissionActivity.kt`**
  - Translucent Activity (`overridePendingTransition(0, 0)` / `overrideActivityTransition`), checks if `audioMode != OFF` needs `RECORD_AUDIO`: tries silent best-effort `su -c pm grant <pkg> android.permission.RECORD_AUDIO` first, falling back to `ActivityResultContracts.RequestPermission()`.
  - Launches `MediaProjectionManager.createScreenCaptureIntent()` via `StartActivityForResult`.
  - On `RESULT_OK` with data, calls `GameDeckRecordService.startRecording(...)` and finishes cleanly. On cancel, emits info notice and finishes.
- [ ] **Step 3: Verify compilation**
  Run: `bash ./gradlew :app:compileDebugKotlin --no-daemon`
  Expected: `BUILD SUCCESSFUL`
- [ ] **Step 4: Commit**
  Commit both files with `feat(gamedeck): add MediaProjection record service and permission bridge [skip ci]`.

---

### Task 4: Expressive M3E `DeckScreenRecordPanel` & `GameDeckService` Wiring

**Files:**
- Modify: `manager/app/src/main/java/com/luminatweaks/gamedeck/GameDeckScreenRecord.kt`
- Modify: `manager/app/src/main/java/com/luminatweaks/gamedeck/GameDeckToolsPanel.kt`
- Modify: `manager/app/src/main/java/com/luminatweaks/gamedeck/GameDeckOverlay.kt`
- Modify: `manager/app/src/main/java/com/luminatweaks/gamedeck/GameDeckService.kt`

**Interfaces:**
- Consumes: `GameDeckRecordService`, `GameDeckRecordPermissionActivity`, `GameDeckCodecHelper`, `ScreenRecordAudioMode`.
- Produces in `GameDeckScreenRecord.kt`:
  - Updated `ScreenRecordConfig(quality = SMOOTH, fps = 60, bitrateMbps = 8, audioMode = ScreenRecordAudioMode.defaultMode(), autoCollapse = true)` and `ScreenRecordPrefs` persisting `fps` and `audio_mode`.
  - Expressive M3E `DeckScreenRecordPanel` with `isPaused: Boolean`, `isSaving: Boolean`, `onTogglePause: () -> Unit` parameters.
  - Compact `28.dp` `FloatingRecordPill` (unchanged visual footprint, wired to `GameDeckRecordService`).

- [ ] **Step 1: Upgrade `ScreenRecordConfig`, `ScreenRecordPrefs`, and `DeckScreenRecordPanel` in `GameDeckScreenRecord.kt`**
  - Remove legacy `GameDeckScreenRecorder` (`su screenrecord`) class completely.
  - Redesign `DeckScreenRecordPanel` using genuine M3E patterns (matching `LuminaSpaceSettings` & `LuminaSpaceMedia`):
    - **Expressive Hero Card:** `MaterialShapes.Circle` ↔ `MaterialShapes.Cookie9Sided` shape-morphing icon badge (slow gentle rotation while actively recording, pauses rotation when paused, `MaterialTheme.motionScheme.defaultSpatialSpec()`), large expressive tabular timer (`22.sp` Bold `tnum`), status badge pill (`MEREKAM` / `JEDA` / `MENYIMPAN` / `SIAP`), and morphing action controls: single pill CTA **Mulai** when idle → split **Jeda/Lanjut** + **Berhenti** expressive buttons when recording.
    - **Connected M3E `ToggleButton` Groups** (`ButtonGroupDefaults.ConnectedSpaceBetween`, `connectedLeadingButtonShapes()`, `connectedMiddleButtonShapes()`, `connectedTrailingButtonShapes()`, `Role.RadioButton`) for:
      1. **Resolusi:** `720p` · `1080p` · `Asli`
      2. **Frame Rate:** `30` · `60` · `90 FPS` (live hardware check via `GameDeckCodecHelper.getFpsOptions`, unsupported options disabled with clear badge/reason)
      3. **Sumber Audio:** `Mati` · `Internal` · `Mic` · `Semua` (disables `Internal`/`Semua` on API < 29)
      4. **Bitrate:** `4M` · `8M` · `12M` · `16M`
    - Grouped surface container rows (`surfaceContainer`, `Auto-Collapse` switch, `Movies/LuminaTweaks` save path footer).
- [ ] **Step 2: Wire `isPaused`, `isSaving`, and `onTogglePauseScreenRecord` through `GameDeckOverlay.kt`, `GameDeckToolsPanel.kt`, and `GameDeckService.kt`**
  - In `GameDeckService`: remove `screenRecorder` field; observe `GameDeckRecordService.sessionState` in `serviceScope` to update `uiState` (`isScreenRecording`, `isScreenRecordPaused`, `isScreenRecordSaving`, `screenRecordElapsedSec`, status notice) and call `syncFloatingRecordOverlay()`.
  - `toggleScreenRecord()`: if recording → `GameDeckRecordService.stopRecording(this)`; else collapse panel if `autoCollapse` and call `GameDeckRecordPermissionActivity.launch(this, clampedConfig)`.
  - `togglePauseScreenRecord()`: calls `GameDeckRecordService.togglePause(this)`.
  - `FloatingRecordPill`: wired to `togglePauseScreenRecord()` and `GameDeckRecordService.stopRecording(this)`.
  - `detachOverlay()`: stops recording cleanly if service is being torn down? Keep recording alive if overlay only re-attaches; call `GameDeckRecordService.stopRecording(this)` in `onDestroy()`.
- [ ] **Step 3: Run full debug build verification**
  Run: `bash ./gradlew :app:assembleDebug --no-daemon`
  Expected: `BUILD SUCCESSFUL` with zero Kotlin/Manifest/Resource errors.
- [ ] **Step 4: Commit and push**
  Commit all changes with `feat(gamedeck): rewrite screen recorder with MediaProjection, audio, 30/60/90 FPS, and M3E UI [skip ci]` and push to `origin main`.

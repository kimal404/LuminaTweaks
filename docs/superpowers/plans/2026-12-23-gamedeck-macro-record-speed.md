# GameDeck Macro Standby Record & Speed Playback Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add standby (`Siap`/`Mulai`) gating before macro recording, remove the outline border from the floating record pill, and support idle-gap trimming plus per-macro playback speed (`1x`/`2x`/`3x`/`5x`).

**Architecture:** Extend `Macro` with backward-compatible `trimIdle` and `speed` fields, compute adjusted delays via a pure helper `effectiveStepDelayMs` in `GameDeckMacroEngine.kt`, split `MappingRecordFloatingPill` into standby vs recording states while deferring `touchCapture.start(...)` until `onStart`, and add two compact pills on each macro card in `GameDeckMappingPanel.kt`.

**Tech Stack:** Kotlin, Jetpack Compose Material 3 Expressive, JUnit 4 (`org.json:json:20231013`), Gradle (`:app:testDebugUnitTest`, `:app:compileDebugKotlin`).

**Spec:** `docs/superpowers/specs/2026-12-23-gamedeck-macro-record-speed-design.md`

## Global Constraints
- Author commits as `kimal404 <281186011+kimal404@users.noreply.github.com>` and include `[skip ci]` in every commit message.
- Keep `MappingJson.decode` backward-compatible with legacy JSON objects missing `trimIdle` or `speed`.
- Use `deckLabel`/`deckText` for Indonesian/English copy and zero emojis.
- Do not modify `GameDeckTouchCapture.kt`, `GameDeckTouchInjector.kt`, or trigger/edit toolbar borders.
- Run Gradle unit tests with `-I /tmp/mirror.init.gradle` if Maven Central throttles.

## Review Focus
- Legacy macro JSON without `trimIdle` or `speed` must decode cleanly to `trimIdle = true`, `speed = 1f`.
- Invalid/zero/negative `speed` values in JSON (e.g. `0`, `-2`, `99`) must clamp safely to `1f..5f` (never divide by zero or `NaN`).
- Pressing `Simpan` or closing while in Standby (`isRecording == false`) must not crash or save an empty macro.
- Rapid double-tapping `Mulai` on the floating pill must not call `touchCapture.start(...)` twice.
- `trimIdle = true` must cap `StepAction.DOWN` delay to `90L` ms without capping `MOVE` or `UP` delays so swipes and holds stay intact.

---

### Task 1: Model fields & JSON serialization (`trimIdle`, `speed`)

**Files:**
- Modify: `manager/app/src/main/java/com/luminatweaks/gamedeck/GameDeckMappingModels.kt`
- Test: `manager/app/src/test/java/com/luminatweaks/gamedeck/MappingJsonTest.kt`

**Interfaces:**
- Produces:
  - `val MACRO_SPEED_OPTIONS: List<Float> = listOf(1f, 2f, 3f, 5f)`
  - `data class Macro(val id: String, val name: String, val steps: List<MacroStep>, val repeat: Boolean, val trimIdle: Boolean = true, val speed: Float = 1f)`
  - `fun nextMacroSpeed(current: Float): Float`
  - `fun formatMacroSpeed(speed: Float): String`

- [ ] **Step 1: Add failing tests to `MappingJsonTest.kt`**
  - `roundTripKeepsTrimIdleAndSpeed`: encodes/decodes a `Macro` with `trimIdle = false, speed = 3f` and asserts equality.
  - `decodeLegacyMacroDefaultsTrimIdleAndSpeed`: decodes raw JSON missing `trimIdle` and `speed` and asserts `trimIdle == true` and `speed == 1f`.
  - `decodeClampsInvalidSpeed`: decodes raw JSON with `speed = 0`, `-2`, and `99` and asserts results are `1f`, `1f`, and `5f`.

- [ ] **Step 2: Run `:app:testDebugUnitTest` to verify failure**
  - Command: `bash ./gradlew -I /tmp/mirror.init.gradle :app:testDebugUnitTest --tests "com.luminatweaks.gamedeck.MappingJsonTest" --no-daemon`
  - Expected: FAIL (missing `trimIdle`/`speed` parameters).

- [ ] **Step 3: Implement `MACRO_SPEED_OPTIONS`, `Macro` fields, `nextMacroSpeed`, `formatMacroSpeed`, and `MappingJson` encode/decode in `GameDeckMappingModels.kt`**
  - Encode `"trimIdle"` (`Boolean`) and `"speed"` (`Double`).
  - Decode `"trimIdle"` with `optBoolean("trimIdle", true)` and `"speed"` with `optDouble("speed", 1.0).toFloat()` (if `!isFinite()` fallback `1f`, then `coerceIn(1f, 5f)`).

- [ ] **Step 4: Run `MappingJsonTest` to verify PASS**
  - Expected: `BUILD SUCCESSFUL`.

---

### Task 2: Delay calculation helper & `MacroPlayer` integration

**Files:**
- Modify: `manager/app/src/main/java/com/luminatweaks/gamedeck/GameDeckMacroEngine.kt`
- Test: `manager/app/src/test/java/com/luminatweaks/gamedeck/MacroRecorderTest.kt`

**Interfaces:**
- Consumes: `Macro.trimIdle`, `Macro.speed`, `MacroStep`
- Produces: `internal fun effectiveStepDelayMs(step: MacroStep, trimIdle: Boolean, speed: Float): Long` (with `IDLE_DOWN_CAP_MS = 90L`)

- [ ] **Step 1: Add failing tests to `MacroRecorderTest.kt`**
  - `effectiveDelayCapsOnlyDownWhenTrimIdleEnabled`: `DOWN` with `delayMs = 1500L` returns `90L`; `MOVE` with `delayMs = 250L` returns `250L`; `UP` with `delayMs = 400L` returns `400L`.
  - `effectiveDelayPreservesDownWhenTrimIdleDisabled`: `DOWN` with `delayMs = 1500L`, `trimIdle = false`, `speed = 1f` returns `1500L`.
  - `effectiveDelayDividesBySpeedSafely`: `speed = 2f` halves delays; `speed = 0f` or `-1f` or `Float.NaN` falls back to `1f` without crashing or returning negative.

- [ ] **Step 2: Run `MacroRecorderTest` to verify failure**
  - Expected: FAIL (unresolved `effectiveStepDelayMs`).

- [ ] **Step 3: Implement `effectiveStepDelayMs` and call it inside `MacroPlayer.play` in `GameDeckMacroEngine.kt`**
  - Replace `if (s.delayMs > 0) delay(s.delayMs)` with `val waitMs = effectiveStepDelayMs(s, macro.trimIdle, macro.speed); if (waitMs > 0L) delay(waitMs)`.

- [ ] **Step 4: Run `MacroRecorderTest` to verify PASS**
  - Expected: `BUILD SUCCESSFUL`.

---

### Task 3: Standby record pill (no outline) & deferred capture

**Files:**
- Modify: `manager/app/src/main/java/com/luminatweaks/gamedeck/GameDeckMappingOverlay.kt`
- Modify: `manager/app/src/main/java/com/luminatweaks/gamedeck/GameDeckService.kt`

**Interfaces:**
- Consumes: `Macro`, `TouchCapture`
- Produces: `showRecordPill(onStart: () -> Unit, onSave: () -> Unit, onCancel: () -> Unit)` and `markRecordingActive()` on `MappingOverlay`

- [ ] **Step 1: Update `GameDeckMappingOverlay.kt`**
  - Add `private val recordActiveState = mutableStateOf(false)`.
  - Update `showRecordPill(onStart: () -> Unit, onSave: () -> Unit, onCancel: () -> Unit)` to start with `recordActiveState.value = false`, `recordElapsedSecState.intValue = 0`, `recordTapCountState.intValue = 0`, and **do not** start `recordTimerTick` until `markRecordingActive()` is called.
  - Add `fun markRecordingActive()` which switches `recordActiveState.value = true` and starts the 1-second timer tick once.
  - Reset `recordActiveState.value = false` in `hide()`.
  - Remove `border = BorderStroke(...)` from `MappingRecordFloatingPill` (keep clean tonal `Surface` + subtle `shadowElevation`).
  - Render Standby state (`[ • Siap | ▶ Mulai | × ]`) when `!isRecording`, and Recording state (`[ ● 00:04 | 3 aksi | ✓ Simpan | × ]`) when `isRecording`.

- [ ] **Step 2: Update `startMacroRecord()` in `GameDeckService.kt`**
  - Guard `started` boolean inside `startMacroRecord()` so tapping `Mulai` twice cannot call `touchCapture.start(...)` twice.
  - Defer `touchCapture.start(...)` into the `onStart` callback; on success call `mappingOverlay.markRecordingActive()`.
  - On `onSave`, if `!started`, behave like cancel (stop nothing, hide pill, reopen panel) instead of showing an error.
  - On `onCancel`, stop capture only if started, hide pill, reopen panel.

---

### Task 4: Per-macro `Turbo`/`Asli` and speed pills in `GameDeckMappingPanel.kt`

**Files:**
- Modify: `manager/app/src/main/java/com/luminatweaks/gamedeck/GameDeckMappingPanel.kt`

**Interfaces:**
- Consumes: `Macro.trimIdle`, `Macro.speed`, `nextMacroSpeed`, `formatMacroSpeed`

- [ ] **Step 1: Add `onToggleTrimIdle` and `onCycleSpeed` callbacks to `MacroCard`**
  - Wire both in `DeckMappingPanel` where `onToggleRepeat` is updated via `actions.onUpdateConfig(...)`.
- [ ] **Step 2: Add compact second row of speed/trim chips inside `MacroCard`**
  - Keep existing Row 1 (`Tes`, `1x`/`Loop`, `Pasang`, `Hapus`) intact so chips never truncate on narrow panels.
  - Add slim Row 2 with `CompactLabeledChip` for **`Turbo` / `Asli`** (`trimIdle`, icon `Icons.Rounded.Bolt`) and **`1x` / `2x` / `3x` / `5x`** (`speed`, icon `Icons.Rounded.Speed`).

---

### Task 5: Full verification, commit, and push

- [ ] **Step 1:** Run `bash ./gradlew -I /tmp/mirror.init.gradle :app:testDebugUnitTest --no-daemon` in `manager/` — expect `BUILD SUCCESSFUL`.
- [ ] **Step 2:** Run `bash ./gradlew :app:compileDebugKotlin --no-daemon` in `manager/` — expect `BUILD SUCCESSFUL`.
- [ ] **Step 3:** Stage modified files + plan doc, commit as `kimal404` with `[skip ci]`, push to `origin main`.

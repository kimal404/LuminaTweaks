# GameDeck Unified M3E System, Blur, MergeGroups, Macro UI & Game Lock Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Unify all GameDeck overlay screens under one original `GameDeckUiKit.kt`, add native Android 12+ `FLAG_BLUR_BEHIND` with opacity coupling, implement Dashboard `mergeGroup` merging (`telemetry` + `profile` + `refresh_rate`), upgrade Macro cards to M3E, and ship Game Lock & Touch (`Anti-Interference`).

**Architecture:** Extract shared M3E tokens/primitives into `GameDeckUiKit.kt` and pure widget-group resolution into `GameDeckWidgetRegistry.kt` (unit-tested). Wire `blurRadiusDp` into `GameDeckModels`/`GameDeckService`/`GameDeckOverlay`/`GameDeckSettingsScreen`, migrate existing subpages (`ScreenRecord`, `Crosshair`, `Tools`, `Mapping`), and plug new `GameDeckGameLock.kt` directly into the same kit and `GameDeckService` lifecycle.

**Tech Stack:** Kotlin, Jetpack Compose Material 3 Expressive (`androidx.compose.material3`), Android `WindowManager` blur API (`API 31+`), JUnit 4, Gradle (`:app:testDebugUnitTest`, `:app:compileDebugKotlin`).

**Spec:** `docs/superpowers/specs/2026-12-23-gamedeck-unified-m3e-system-design.md` and `docs/superpowers/specs/2026-12-22-gamedeck-game-lock-touch-design.md`

## Global Constraints
- Write 100% original LuminaTweaks code (zero third-party/AZenith snippets or license headers).
- Author commits as `kimal404 <281186011+kimal404@users.noreply.github.com>` and include `[skip ci]`.
- Keep all user-visible overlay copy localized via `deckLabel`/`deckText` (ID/EN) with zero emojis.
- Never break existing Mapping & Macro evdev capture/playback or DND Binder IPC.
- Run Gradle unit tests with `-I /tmp/mirror.init.gradle` if Maven Central rate-limits.

## Review Focus
- Pre-Android 12 (`API < 31`) devices must safely skip `FLAG_BLUR_BEHIND`/`setBlurBehindRadius`, disable/clarify the Blur slider, and enforce the `0.65f` opacity floor.
- Opening the Widget Editor must disable `FLAG_BLUR_BEHIND` immediately and restore it when leaving the editor.
- Reordering Dashboard widgets apart in Widget Editor must split `mergeGroup = "core"` cleanly without crashing or dropping widgets.
- `GameLockRoot` must only show OEM toggles confirmed present via `settings list` or writable sysfs nodes, and must restore original values on toggle off, game exit, or service `onDestroy`.
- `estimatedMacroDurationMs` must handle empty/1-step macros and invalid/zero speed values safely without dividing by zero.

---

### Task 1: Create `GameDeckUiKit.kt` (Unified M3E Primitives)

**Files:**
- Create: `manager/app/src/main/java/com/luminatweaks/gamedeck/GameDeckUiKit.kt`

**Interfaces:**
- Produces:
  - `internal object DeckMotion` (`EmphasizedDecelerate`, `EmphasizedAccelerate`, `Standard`)
  - `internal fun deckGroupedShape(index: Int, count: Int, outer: Dp, inner: Dp = 6.dp): Shape`
  - `internal fun deckText(size: TextUnit, weight: FontWeight = FontWeight.SemiBold, tnum: Boolean = false, letterSpacing: TextUnit = TextUnit.Unspecified): TextStyle`
  - `@Composable internal fun DeckSubpageHeader(title: String, onBack: () -> Unit, trailing: @Composable () -> Unit = {})`
  - `@Composable internal fun DeckSectionLabel(title: String, modifier: Modifier = Modifier)`
  - `@Composable internal fun DeckExpressiveSlider(value: Float, valueRange: ClosedFloatingPointRange<Float>, onValueChange: (Float) -> Unit, onValueChangeFinished: () -> Unit = {}, steps: Int = 0, enabled: Boolean = true, hapticDetentStep: Float? = null, modifier: Modifier = Modifier)`
  - `@Composable internal fun DeckConnectedSelector(labels: List<String>, selectedIndex: Int, enabledList: List<Boolean> = List(labels.size) { true }, onSelect: (Int) -> Unit, modifier: Modifier = Modifier)`
  - `@Composable internal fun DeckToggleRowCard(icon: ImageVector, title: String, subtitle: String, checked: Boolean, shape: Shape, onCheckedChange: (Boolean) -> Unit, enabled: Boolean = true, modifier: Modifier = Modifier)`

- [ ] **Step 1:** Implement `GameDeckUiKit.kt` using pure tonal M3 surface roles (`surfaceContainer`, `surfaceContainerHigh`, `surfaceContainerHighest`), `ButtonGroupDefaults` + `ToggleButton`, stock Material 3 `Slider` with tap-to-seek and single-pulse haptic detent, and `Switch` with check/close thumb.

---

### Task 2: Native Window Blur (`FLAG_BLUR_BEHIND`) + Opacity Coupling

**Files:**
- Modify: `manager/app/src/main/java/com/luminatweaks/gamedeck/GameDeckModels.kt`
- Modify: `manager/app/src/main/java/com/luminatweaks/gamedeck/GameDeckService.kt`
- Modify: `manager/app/src/main/java/com/luminatweaks/gamedeck/GameDeckOverlay.kt`
- Modify: `manager/app/src/main/java/com/luminatweaks/gamedeck/GameDeckSettingsScreen.kt`

**Interfaces:**
- Consumes: `DeckExpressiveSlider` from Task 1
- Produces: `GameDeckConfig.blurRadiusDp: Int = 18`, `GameDeckUiState.blurRadiusDp: Int = 18`, `GameDeckPrefs` key `"blur_radius_dp"` (`0..40`).

- [ ] **Step 1:** Add `blurRadiusDp` (`0..40`, default `18`) to `GameDeckConfig`, `GameDeckUiState`, and `GameDeckPrefs`.
- [ ] **Step 2:** In `GameDeckService.kt`, sync `blurRadiusDp` into `uiState` (in `attachOverlay` and poll loop), apply `FLAG_BLUR_BEHIND` + `setBlurBehindRadius((blurDp * density).roundToInt())` inside `configurePanelLayoutParams` when `API >= 31 && expandedWindow && !isWidgetEditorOpen && activeConfig.blurRadiusDp > 0`, and call `updateWindowLayout()` when `setWidgetEditorOpen(...)` changes or `blurRadiusDp` changes.
- [ ] **Step 3:** In `GameDeckOverlay.kt`, drop the thin outer `border(...)` clutter from the rail/main panel shells and compute `minAlpha = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && state.blurRadiusDp > 0) 0.45f else 0.65f`; use `safeAlpha = state.opacity.coerceIn(minAlpha, 1f)`.
- [ ] **Step 4:** In `GameDeckSettingsScreen.kt`, add `DeckConnectedBlurRow` (`0–40 dp`, shows disabled hint on `API < 31`) below `DeckConnectedOpacityRow` and switch both sliders to `DeckExpressiveSlider`.

---

### Task 3: `GameDeckWidgetRegistry.kt` + Dashboard `mergeGroup`

**Files:**
- Create: `manager/app/src/main/java/com/luminatweaks/gamedeck/GameDeckWidgetRegistry.kt`
- Modify: `manager/app/src/main/java/com/luminatweaks/gamedeck/GameDeckModePanel.kt`
- Test: `manager/app/src/test/java/com/luminatweaks/gamedeck/DeckWidgetRegistryTest.kt`

**Interfaces:**
- Produces:
  - `internal data class DeckWidgetSpec(val key: String, val mergeGroup: String?)`
  - `internal sealed interface DeckFeedBlock { data class Single(val key: String) : DeckFeedBlock; data class Merged(val mergeGroup: String, val keys: List<String>) : DeckFeedBlock }`
  - `internal fun buildDeckFeedBlocks(orderedEnabledKeys: List<String>): List<DeckFeedBlock>`

- [ ] **Step 1:** Write failing `DeckWidgetRegistryTest.kt` covering: default order merges `"core"` (`telemetry`, `profile`, `refresh_rate`) and `"quick_pills"` (`charge_hold`, `fps_monitor`), separating widgets splits groups cleanly, and single-item group collapses to `Single`.
- [ ] **Step 2:** Run `bash ./gradlew -I /tmp/mirror.init.gradle :app:testDebugUnitTest --tests "com.luminatweaks.gamedeck.DeckWidgetRegistryTest" --no-daemon` — expect FAIL.
- [ ] **Step 3:** Implement `GameDeckWidgetRegistry.kt` and re-run test — expect PASS.
- [ ] **Step 4:** Update `GameDeckModePanel.kt` to consume `buildDeckFeedBlocks(...)`, render `"core"` inside one clean `surfaceContainer` card with subtle `1.dp` tonal dividers between embedded sections (removing redundant `BorderStroke` on `CoreCard` and inner section shells), and render `"quick_pills"` side by side.

---

### Task 4: Migrate `ScreenRecord`, `Crosshair`, and `ToolsPanel` onto `GameDeckUiKit.kt`

**Files:**
- Modify: `manager/app/src/main/java/com/luminatweaks/gamedeck/GameDeckScreenRecord.kt`
- Modify: `manager/app/src/main/java/com/luminatweaks/gamedeck/GameDeckCrosshair.kt`
- Modify: `manager/app/src/main/java/com/luminatweaks/gamedeck/GameDeckToolsPanel.kt`

**Interfaces:**
- Consumes: `deckGroupedShape`, `deckText`, `DeckSubpageHeader`, `DeckSectionLabel`, `DeckExpressiveSlider`, `DeckConnectedSelector`

- [ ] **Step 1:** Replace local duplicate helpers (`groupedRowShape`/`srTxt`, `chTxt`/raw `Slider`, `toolsText`/extra tile borders) with `GameDeckUiKit.kt` primitives without changing existing feature behavior.

---

### Task 5: Macro UI `/m3e` Upgrade + Estimated Duration Helper

**Files:**
- Modify: `manager/app/src/main/java/com/luminatweaks/gamedeck/GameDeckMacroEngine.kt`
- Modify: `manager/app/src/main/java/com/luminatweaks/gamedeck/GameDeckMappingPanel.kt`
- Test: `manager/app/src/test/java/com/luminatweaks/gamedeck/MacroRecorderTest.kt`

**Interfaces:**
- Consumes: `DeckSubpageHeader`, `deckGroupedShape`, `deckText`, `DeckSectionLabel`, `DeckExpressiveSlider`, `DeckConnectedSelector`, `MACRO_SPEED_OPTIONS`, `effectiveStepDelayMs`
- Produces: `internal fun estimatedMacroDurationMs(macro: Macro): Long`

- [ ] **Step 1:** Add failing tests in `MacroRecorderTest.kt` for `estimatedMacroDurationMs` (sums `effectiveStepDelayMs` with `trimIdle` + `speed`, returns `0L` for empty/1-step macro).
- [ ] **Step 2:** Run `MacroRecorderTest` — expect FAIL.
- [ ] **Step 3:** Implement `estimatedMacroDurationMs(macro)` in `GameDeckMacroEngine.kt` and re-run test — expect PASS.
- [ ] **Step 4:** Refactor `GameDeckMappingPanel.kt` onto `GameDeckUiKit.kt`: replace header/grouped shapes/slider, remove static `Morph(Cookie9, Cookie9)`, display effective duration on each `MacroGroupedCard`, place `DeckConnectedSelector` (`1x | 2x | 3x | 5x`) beside a `Turbo` pill toggle, and keep balanced `Tes` / `Loop` / `Pasang` / `Hapus` actions.

---

### Task 6: Game Lock & Touch (`Anti-Interference`)

**Files:**
- Create: `manager/app/src/main/java/com/luminatweaks/gamedeck/GameDeckGameLock.kt`
- Modify: `manager/app/src/main/java/com/luminatweaks/gamedeck/GameDeckModels.kt` (add `gameLock` & `gameLockCaps` to `GameDeckUiState`)
- Modify: `manager/app/src/main/java/com/luminatweaks/gamedeck/GameDeckToolsPanel.kt` (add `ToolsSubpage.GAME_LOCK` + row in Overlay Features)
- Modify: `manager/app/src/main/java/com/luminatweaks/gamedeck/GameDeckService.kt` (probe once, apply on start/toggle, restore on stop/game exit)
- Test: `manager/app/src/test/java/com/luminatweaks/gamedeck/GameLockConfigTest.kt`

**Interfaces:**
- Consumes: `GameDeckUiKit.kt` (`DeckSubpageHeader`, `DeckSectionLabel`, `DeckToggleRowCard`, `DeckExpressiveSlider`, `deckGroupedShape`)
- Produces:
  - `data class GameLockConfig(val blockNav: Boolean = false, val blockEdgePanel: Boolean = false, val blockThreeFingerShot: Boolean = false, val edgeAntiTouchDp: Int = 0, val touchSensitivity: Int? = null, val swipeStabilize: Boolean = false)`
  - `data class GameLockCaps(val edgePanelKey: String? = null, val threeFingerKey: String? = null, val touchSensitivityNode: String? = null, val swipeStabilizeNode: String? = null)`
  - `object GameLockPrefs` (`load`/`save`)
  - `object GameLockRoot` (`probeCaps`, `apply`, `restoreAll`)
  - `class GameLockOverlay` (`sync(config)`)
  - `@Composable internal fun DeckGameLockPanel(...)`

- [ ] **Step 1:** Write failing `GameLockConfigTest.kt` testing defaults, `edgeAntiTouchDp` clamping (`0..40`), and `GameLockSnapshot` restore entry tracking.
- [ ] **Step 2:** Run `GameLockConfigTest` — expect FAIL.
- [ ] **Step 3:** Implement `GameDeckGameLock.kt` (pure config/prefs/probe/apply/restore + `GameLockOverlay` edge/bottom touch-consuming strips + `DeckGameLockPanel` using `GameDeckUiKit.kt`, hiding any toggle whose OEM key or sysfs node was not detected, and surfacing existing rotation/brightness locks). Re-run `GameLockConfigTest` — expect PASS.
- [ ] **Step 4:** Wire `ToolsSubpage.GAME_LOCK` into `GameDeckToolsPanel.kt`, add `gameLock` / `gameLockCaps` + callbacks into `GameDeckOverlay.kt` / `GameDeckService.kt`, and call `GameLockRoot.restoreAll()` + `gameLockOverlay.hide()` on game exit and `onDestroy`.

---

### Task 7: Final Verification, Commit & Push

- [ ] **Step 1:** Run `bash ./gradlew -I /tmp/mirror.init.gradle :app:testDebugUnitTest :app:compileDebugKotlin --no-daemon` in `manager/` — expect `BUILD SUCCESSFUL`.
- [ ] **Step 2:** Confirm `git status` and `git diff --stat` contain only LuminaTweaks files (zero AZenith references/licenses).
- [ ] **Step 3:** Commit as `kimal404` with `[skip ci]` and push to `origin main`.

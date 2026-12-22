# Touch Mapping and Macro Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add floating virtual buttons and a macro recorder/player to the GameDeck side panel.

**Architecture:** Buttons and macros are plain data (JSON in SharedPreferences). A `TouchInjector` turns pointer down/move/up calls into multi-pointer `MotionEvent`s sent through the existing root helper to display 0. `GameDeckService` owns overlays and the injector; a new Tools subpage edits the config.

**Tech Stack:** Kotlin, Jetpack Compose (panel UI), Android `WindowManager` overlays, `org.json`, kotlinx.coroutines.

**Spec:** `docs/superpowers/specs/2026-12-22-gamedeck-mapping-macro-design.md`

## Global Constraints

- Code under `manager/app/src/main/java/com/luminatweaks/gamedeck/`, package `com.luminatweaks.gamedeck`.
- All user-visible strings via `deckLabel(id, en)` (Compose) or `deckText(context, id, en)`.
- Coordinates stored as fractions 0..1 of the display; targets display id 0.
- Commit as `kimal404`, message ends with `[skip ci]`; never trigger GitHub Actions.
- Verify with `bash ./gradlew :app:compileDebugKotlin --no-daemon` in `manager/` (must print BUILD SUCCESSFUL).

## Review Focus

- Service stops or overlay closes while a button is held: all injected pointers are released (`releaseAll()` called).
- Root helper unavailable or dies mid-macro: playback stops, banner shown, no stuck touches.
- Two buttons held at the same time plus the user's own finger: pointer ids stay distinct, no event drops.
- Macro with zero steps or one step: playback does nothing/does not crash.
- Screen rotation or display size change while buttons are visible: positions recomputed from fractions.

---

### Task 1: Models, JSON codec, store

**Files:**
- Create: `GameDeckMappingModels.kt`
- Modify: `manager/app/build.gradle.kts` (add `testImplementation("junit:junit:4.13.2")` and `testImplementation("org.json:json:20231013")` if no test deps exist)
- Test: `manager/app/src/test/java/com/luminatweaks/gamedeck/MappingJsonTest.kt`

**Interfaces:**
- Produces:
  - `enum class ButtonMode { TAP, TURBO, MACRO }`
  - `data class MapButton(val id: String, val x: Float, val y: Float, val size: Float, val targetX: Float, val targetY: Float, val mode: ButtonMode, val macroId: String?)`
  - `enum class StepAction { DOWN, MOVE, UP }`
  - `data class MacroStep(val action: StepAction, val pointer: Int, val x: Float, val y: Float, val delayMs: Long)`
  - `data class Macro(val id: String, val name: String, val steps: List<MacroStep>, val repeat: Boolean)`
  - `data class MappingConfig(val enabled: Boolean, val buttons: List<MapButton>, val macros: List<Macro>)`
  - `object MappingJson { fun encode(c: MappingConfig): String; fun decode(s: String?): MappingConfig }` (decode returns an empty disabled config on null/invalid input)
  - `object MappingStore { fun load(context: Context): MappingConfig; fun save(context: Context, c: MappingConfig) }` (prefs `gamedeck_mapping`, key `config`)

- [ ] **Step 1: Write failing tests** in `MappingJsonTest`: `roundTripKeepsButtonsAndMacros` (encode then decode equals original), `decodeInvalidReturnsEmptyDisabled` (`decode("{bad")` and `decode(null)` give `MappingConfig(false, emptyList(), emptyList())`), `decodeClampsFractions` (x = 1.7 becomes 1.0, -0.2 becomes 0.0).
- [ ] **Step 2: Run** `bash ./gradlew :app:testDebugUnitTest --tests '*MappingJsonTest*' --no-daemon`; expected FAIL (classes missing).
- [ ] **Step 3: Implement** the types above and `MappingJson` with `org.json`; `decode` clamps fractions to 0..1 and swallows `JSONException`.
- [ ] **Step 4: Run the same command**; expected PASS.
- [ ] **Step 5: Commit** `gamedeck: add mapping models and json store [skip ci]`.

### Task 2: Touch injector

**Files:**
- Create: `GameDeckTouchInjector.kt`

**Interfaces:**
- Consumes: `GameDeckFreeformClient.ensureConnected(): IBinder?` (suspend), `GameDeckFreeformClient.injectMotionEvent(displayId: Int, event: MotionEvent)`.
- Produces: `internal class TouchInjector(private val client: GameDeckFreeformClient, private val screenW: () -> Int, private val screenH: () -> Int)` with:
  - `suspend fun connect(): Boolean`
  - `fun down(pointer: Int, fx: Float, fy: Float)`
  - `fun move(pointer: Int, fx: Float, fy: Float)`
  - `fun up(pointer: Int)`
  - `fun releaseAll()`
  - Pointer ids 0..9 are free to use by callers; the injector maps them to dense MotionEvent pointer slots and sets `source = SOURCE_TOUCHSCREEN`.

- [ ] **Step 1: Implement** with a `synchronized` active-pointer map; each call builds one `MotionEvent.obtain` with all active pointers using `PointerProperties`/`PointerCoords` (action `ACTION_DOWN` for first, `ACTION_POINTER_DOWN | (index shl ACTION_POINTER_INDEX_SHIFT)` for later, `ACTION_MOVE`, `ACTION_POINTER_UP`, `ACTION_UP`), downTime kept from the first active pointer, recycled after sending.
- [ ] **Step 2: Compile** (global verify command); expected BUILD SUCCESSFUL.
- [ ] **Step 3: Commit** `gamedeck: add multi-pointer touch injector [skip ci]`.

### Task 3: Macro recorder and player

**Files:**
- Create: `GameDeckMacroEngine.kt`
- Test: `manager/app/src/test/java/com/luminatweaks/gamedeck/MacroRecorderTest.kt`

**Interfaces:**
- Consumes: `Macro`, `MacroStep`, `StepAction`, `TouchInjector`.
- Produces:
  - `class MacroRecorder(private val now: () -> Long = SystemClock::uptimeMillis)` with `fun onTouch(action: StepAction, pointer: Int, fx: Float, fy: Float)`, `fun finish(): List<MacroStep>`; `delayMs` is the time since the previous step; max 60 s then further events are ignored.
  - `class MacroPlayer(private val scope: CoroutineScope, private val injector: TouchInjector)` with `fun play(macro: Macro)` (loops while `macro.repeat`), `fun stop()` (cancels and calls `injector.releaseAll()`), `val isPlaying: Boolean`.

- [ ] **Step 1: Write failing tests** `recorderComputesDelays` (events at t=0,120,300 give delays 0,120,180), `recorderStopsAfterSixtySeconds`.
- [ ] **Step 2: Run** `... --tests '*MacroRecorderTest*'`; expected FAIL.
- [ ] **Step 3: Implement** both classes; the player delays with `kotlinx.coroutines.delay`, ignores macros with fewer than 2 steps, and calls `releaseAll()` in `finally`.
- [ ] **Step 4: Run tests**; expected PASS.
- [ ] **Step 5: Commit** `gamedeck: add macro recorder and player [skip ci]`.

### Task 4: Overlays

**Files:**
- Create: `GameDeckMappingOverlay.kt`

**Interfaces:**
- Consumes: `MappingConfig`, `MapButton`, `ButtonMode`, `TouchInjector`, `MacroPlayer`, `MacroRecorder`.
- Produces: `internal class MappingOverlayController(private val context: Context, private val windowManager: WindowManager, private val injector: TouchInjector, private val player: MacroPlayer)` with:
  - `fun showPlay(config: MappingConfig)` / `fun hide()`
  - `fun showEdit(config: MappingConfig, onChange: (MappingConfig) -> Unit, onDone: () -> Unit)`
  - `fun showRecord(onResult: (List<MacroStep>?) -> Unit)`

Behavior: play-mode buttons are small `TYPE_APPLICATION_OVERLAY` windows (`FLAG_NOT_FOCUSABLE | FLAG_LAYOUT_NO_LIMITS`); TAP presses call `injector.down/up` at the target using a pointer id unique to the button; TURBO repeats down/up every 83 ms while held; MACRO calls `player.play`/`player.stop`. Edit mode: buttons draggable, a target marker per button draggable, a Done bar at the top. Record mode: full-screen capture window dims the screen, draws the touch trail, forwards every touch to a `MacroRecorder`, has a Stop button; result `null` if cancelled. `hide()` calls `injector.releaseAll()` and `player.stop()`.

- [ ] **Step 1: Implement** the controller with simple Android `View`s drawn with `Canvas` (no Compose in overlays, matching `CrosshairOverlayView`).
- [ ] **Step 2: Compile**; expected BUILD SUCCESSFUL.
- [ ] **Step 3: Commit** `gamedeck: add mapping button and record overlays [skip ci]`.

### Task 5: Panel UI and service wiring

**Files:**
- Create: `GameDeckMappingPanel.kt`
- Modify: `GameDeckToolsPanel.kt` (add `ToolsSubpage.MAPPING` and a uniform tile "Mapping & Makro"), `GameDeckService.kt` (own `GameDeckFreeformClient`, `TouchInjector`, `MacroPlayer`, `MappingOverlayController`; expose callbacks to the panel; call `hide()` and `injector.releaseAll()` on service destroy)

**Interfaces:**
- Consumes: everything above plus `MappingStore`.
- Produces: `@Composable fun MappingPanel(config: MappingConfig, rootReady: Boolean, onConfigChange: (MappingConfig) -> Unit, onEditLayout: () -> Unit, onAddButton: () -> Unit, onRecord: () -> Unit)` showing: master toggle, root-missing banner when `!rootReady`, Edit layout and Add button actions, macro list with rename (dialog), repeat toggle, delete.

- [ ] **Step 1: Implement** the panel and wire it into the Tools subpage navigation and the service; persist every change with `MappingStore.save`; the master toggle calls `showPlay`/`hide`.
- [ ] **Step 2: Compile**; expected BUILD SUCCESSFUL.
- [ ] **Step 3: Commit** `gamedeck: add mapping and macro panel [skip ci]`.

### Task 6: Verify and push

- [ ] **Step 1: Run** `bash ./gradlew :app:testDebugUnitTest :app:compileDebugKotlin --no-daemon`; expected BUILD SUCCESSFUL with tests passing.
- [ ] **Step 2: Walk the Review Focus list** against the code (each line: where it is handled).
- [ ] **Step 3: Push** `git push origin main`, then tell the user: `cd /storage/emulated/0/LuminaTweaks && git pull origin main`.

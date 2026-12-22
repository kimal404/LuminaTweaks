# GameDeck: Touch Mapping and Macro

## Intent
In games, the user wants one floating button to do what normally takes several finger movements (tap a far corner, fire plus jump together, auto-tap, replay a recorded move sequence), like Samsung Game Booster and RedMagic Game Space. The user wants the side panel finished completely, so no half-working controls.

## Goals
- Virtual buttons: floating, draggable buttons shown over the game. Each button has a target point on screen and one behavior:
  - Tap: touch down at the target while the button is pressed, up on release (so hold works).
  - Turbo: repeated taps at the target (12 taps per second) while the button is held.
  - Macro: plays a saved macro (once, or repeating until pressed again).
- Macros: record by performing taps, swipes and holds on a capture overlay; playback injects the same sequence with the same timing. Macros can be renamed and deleted.
- Edit mode: user drags buttons into place, drags a target marker, sets size, changes behavior.
- Multi-touch: button presses and injected touches must work together with the user's own fingers (separate pointer ids).
- Everything lives under the Tools panel as a new "Mapping & Macro" (ID: "Mapping & Makro") subpage; all strings via `deckLabel`/`deckText` (ID/EN); config persists in SharedPreferences as JSON.

## Non-goals
- Gamepad/controller mapping and analog stick (dropped by the user).
- Per-game profiles (one global layout in this version).
- Voice changer / noise cancellation (dropped earlier).
- Recording while the game also receives the touches (the game does not react during recording, see Constraints).

## Anti-goals
- Injected touches stuck down after the service stops, the overlay closes or a macro is cancelled (always release all injected pointers).
- Buttons that do nothing without a visible reason (if the root helper is not available, show a banner and disable playback).

## Constraints
- Injection uses the existing root helper (`GameDeckFreeformClient.ensureConnected()` plus `injectMotionEvent(displayId, event)`), targeting display id 0.
- Overlays use `TYPE_APPLICATION_OVERLAY` (permission already granted via `SYSTEM_ALERT_WINDOW`).
- Recording overlay consumes the touches (injected events would hit the overlay again), so the game does not react while recording. The overlay shows the live trail and a Stop button.
- Coordinates are stored as fractions (0..1) of the display, so they survive density changes. The layout is meant for one orientation (landscape games); rotating the screen mirrors nothing, the user re-edits if needed.
- Compile `:app:compileDebugKotlin`, commit as `kimal404`, `[skip ci]`.

## Approaches
- A. Accessibility service gestures (`dispatchGesture`): no root, but needs a new service, a user opt-in and cannot hold multiple pointers reliably. Rejected.
- B. `su -c input tap/swipe` per action: simple, but slow (a process per call), no multi-touch or hold. Rejected.
- C. Existing root helper with `InputManager.injectInputEvent` (chosen by default): fast, multi-pointer, hold supported, already in the project. Needs the helper running; started on demand.

## Design
- Data (`GameDeckMappingModels.kt`): `MapButton(id, x, y, size, targetX, targetY, mode, macroId)`, `MacroStep` (down/move/up with pointer index, x, y, delay), `Macro(id, name, steps)`, `MappingConfig(enabled, buttons, macros)`; JSON codec and store.
- Injection (`GameDeckTouchInjector.kt`): tracks active pointers (up to 10); builds one `MotionEvent` carrying all active pointers (`ACTION_DOWN`, `ACTION_POINTER_DOWN`, `ACTION_MOVE`, `ACTION_POINTER_UP`, `ACTION_UP`); `releaseAll()`.
- Macro (`GameDeckMacroEngine.kt`): `MacroRecorder` converts raw touch callbacks into steps; `MacroPlayer` replays in a coroutine, once or loop, cancellable.
- Overlay (`GameDeckMappingOverlay.kt`): play-mode buttons, edit mode with drag handles, capture overlay for recording.
- UI (`GameDeckMappingPanel.kt`): subpage with master toggle, "Edit layout", "Add button", macro list (record, rename, delete).
- `GameDeckService.kt` owns the overlay and injector lifecycle; `GameDeckToolsPanel.kt` gets `ToolsSubpage.MAPPING` and a tile.

## Left to the builder
- Exact visuals (button icon, colors) following the Tools M3E style.
- Max recording length (suggest 60 seconds) and minimum step delay.

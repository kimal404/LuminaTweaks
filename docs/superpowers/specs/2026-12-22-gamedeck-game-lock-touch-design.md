# GameDeck: Game Lock and Touch Tuning

## Intent
While gaming, the user wants accidental inputs blocked and touch feel tuned from the GameDeck side panel, like Samsung Game Booster, OPPO/OnePlus Hyper Boost, Xiaomi Game Turbo and RedMagic Game Space. The user wants the side panel finished completely, so every control must either work on the device or be hidden.

## Goals
- A new Tools subpage "Game Lock" (ID: "Kunci Game") with uniform M3E tiles and toggles.
- Locks:
  - Block navigation gestures and buttons (overlay on the bottom strip and side edges).
  - Block system edge panel (root, OEM keys).
  - Block 3-finger screenshot gesture (root, OEM keys).
  - Auto-rotate lock and auto-brightness lock: already exist in `GameDeckUiState`; surfaced as shortcuts in the new subpage, no new logic.
- Touch tuning (Xiaomi/RedMagic style):
  - Edge anti-touch width (overlay, slider 0 to 40 dp, left/right edges).
  - Touch sensitivity and swipe stabilization (root, sysfs or OEM setting, only shown if a node is detected).
- Persist all state in `GameDeckPrefs`; strings go through `deckLabel`/`deckText` (ID/EN).

## Non-goals
- Voice changer / noise cancellation (dropped by the user).
- Touch/gamepad mapping and macros (separate design, built after this).
- Per-game profiles (global settings only in this version).

## Anti-goals
- Controls that appear but do nothing on the device.
- Settings left changed after the game exits or the service stops (every root change must be restored).

## Constraints
- Root via `su` (existing pattern `execQuickSu`) or daemon IPC; no new native code.
- Compile must pass `:app:compileDebugKotlin`; commits as `kimal404` with `[skip ci]`.

## Approaches
- A. Overlay only: works on every device, but cannot disable system features or tune the touch panel.
- B. Root only: real system changes, but keys and paths differ per brand and may be absent.
- C. Hybrid (chosen by the user): overlay for touch/gesture blocking, root for edge panel, screenshot gesture and touch tuning, with feature detection and hiding unsupported controls.

## Design
- New file `GameDeckGameLock.kt`: the subpage Compose UI, the `GameLockConfig` prefs model, `GameLockRoot` (detection, apply, restore), and `GameLockOverlay` (edge strips and bottom strip windows, `TYPE_APPLICATION_OVERLAY`, touch-consuming, not focusable).
- `GameDeckToolsPanel.kt`: add `ToolsSubpage.GAME_LOCK` and one tile on the main grid.
- `GameDeckService.kt`: hold the config, apply on start or toggle, restore on stop. Overlay windows are added and removed here, like the crosshair overlay.
- Root detection (run once, cached, best effort):
  - Samsung: edge panel via `settings put secure edge_enable 0`; 3-finger gesture via `settings put system palm_swipe_screenshot 0` / `settings put system surface_palm_swipe 0`.
  - OPPO/OnePlus/Realme: 3-finger gesture via `settings put system oplus_customize_screenshot_three_finger 0` (key probed with `settings list system`).
  - Xiaomi: 3-finger via `settings put system three_gesture_screenshot_enable 0`.
  - Touch tuning: probe known sysfs nodes (Xiaomi `/sys/class/touch/touch_dev/*`, `/proc/touchpanel/*`, RedMagic/OPPO `game_switch_enable`, edge rejection nodes). Show the slider only if a node is readable and writable.
  - A key counts as supported only if `settings list` shows it; otherwise the toggle is hidden.
- Restore: remember the previous values before changing; restore when the toggle is turned off, the service stops, or the panel closes the game session.
- UI: same tile components as Tools (`ToolsUniformToggleTile`, uniform size), sliders reuse the existing expressive slider style from the crosshair panel.

## Left to the builder
- Exact OEM key/node names beyond the list above (probe at runtime, hide if absent).
- Overlay strip thickness for the nav-block (suggest 24 dp bottom, 16 dp sides) and slider step sizes.
- Whether detection results should be logged for later debugging.

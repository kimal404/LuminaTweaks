# GameDeck Macro Standby Record & Speed Playback Design

**Date:** 2026-12-23
**Status:** Approved

## Intent & Why
Users want to record in-game touch sequences (such as swapping shop items) calmly without accidental touches getting captured the instant the panel closes, without a distracting border outline around the floating record pill, and with fast playback even when the recording was performed slowly.

## Goals
1. **Standby mode before recording (Option 2):** Opening macro recording shows the floating pill in a `Siap`/`Ready` state with `touchCapture` inactive and timer at `00:00`. Recording only starts when the user taps `Mulai`/`Start` on the pill.
2. **Clean pill overlay (no outline):** Remove the `BorderStroke` outline on `MappingRecordFloatingPill` (keep a clean tonal surface with subtle elevation).
3. **Idle-gap trimming + speed multiplier (Option C):** Add optional backward-compatible fields to `Macro`:
   - `trimIdle: Boolean = true` — caps idle delays before `StepAction.DOWN` to `90 ms`, while keeping `MOVE` and `UP` timing intact so swipes and hold durations remain accurate.
   - `speed: Float = 1f` — cycles through `1f`, `2f`, `3f`, `5f`, dividing the effective step delay by `speed`.
   - New macros default to `trimIdle = true` and `speed = 1f`.
4. **Compact UI controls:** Add matching pill chips on each macro card in `GameDeckMappingPanel` next to the existing repeat (`1x`/`Loop`) pill to toggle `trimIdle` (`Turbo`/`Asli`) and cycle `speed` (`1x`/`2x`/`3x`/`5x`).

## Non-Goals & Anti-Goals
- No changes to evdev `/dev/input/event*` capture, `TouchInjector`, or Rust daemon protocols.
- No removal of borders on trigger buttons or the edit toolbar unless explicitly requested later.
- Do not break decoding of existing saved macros in `SharedPreferences` that omit `trimIdle` or `speed`.

## Approaches Considered
1. **Idle-gap cap only:** Cuts long pauses between taps while keeping swipes untouched. Simple, but cannot speed up swipes when desired.
2. **Speed multiplier only:** Divides all step delays uniformly. Simple, but high speeds can make swipes too fast for games to register reliably.
3. **Combined (`trimIdle` + `speed`) — Chosen:** Solves slow item-swap pauses out of the box (`trimIdle = true`) while giving optional per-macro speed control (`1x`/`2x`/`3x`/`5x`).

For recording delay:
1. **Automatic 3s countdown:** Convenient, but can start too early while opening in-game menus.
2. **Manual Standby -> Start on pill — Chosen:** Eliminates accidental setup touches completely at the cost of one explicit tap.

## Implementation Scope
- `GameDeckMappingModels.kt`: add `trimIdle: Boolean = true` and `speed: Float = 1f` to `Macro` and update `MappingJson` encode/decode with safe defaults.
- `GameDeckMacroEngine.kt`: add `effectiveStepDelayMs(step, trimIdle, speed)` helper (unit-testable) and use it inside `MacroPlayer.play`.
- `GameDeckMappingOverlay.kt`: add `isRecording` state to `showRecordPill` / `MappingRecordFloatingPill` (Standby `[Siap | Mulai | x]` vs Recording `[00:00 | N aksi | Simpan | x]`) and remove `BorderStroke` from `MappingRecordFloatingPill`.
- `GameDeckService.kt`: defer `touchCapture.start(...)` until `onStart` is tapped on the floating pill; guard `onSave` when not started or < 2 steps.
- `GameDeckMappingPanel.kt`: add `trimIdle` toggle chip and `speed` cycle chip (`1x`/`2x`/`3x`/`5x`) next to the repeat pill on each macro card.
- Unit tests: verify `effectiveStepDelayMs` (`trimIdle` caps `DOWN`, preserves `MOVE`/`UP`, `speed` divides cleanly) and `MappingJson` round-trip + backward compatibility for legacy JSON without `trimIdle`/`speed`.

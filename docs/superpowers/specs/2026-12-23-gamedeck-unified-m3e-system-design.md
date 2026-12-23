# GameDeck Unified M3E Design System, Blur, MergeGroups, Macro UI & Game Lock

**Date:** 2026-12-23
**Status:** Approved (pending plan review)

## Intent & Why
Unify every GameDeck overlay panel and subpage under one original, consistent Material Design 3 Expressive (M3E) design system written completely from scratch for LuminaTweaks — clean tonal layering without noisy borders, native Android 12+ blur behind, `mergeGroup` card merging for related Dashboard widgets, a polished M3E Macro UI, and the previously specified Game Lock & Touch (`Anti-Interference`) subpage.

## Clean-Room / License Constraint
- Zero code, assets, or licenses copied from AZenith or any third-party game overlay repository. All files, names, tokens, and logic are authored originally for LuminaTweaks.

## Goals
1. **Unified M3E Component Kit (`GameDeckUiKit.kt`):** Single source of truth for tonal surface hierarchy (`surfaceContainerLow` → `surfaceContainer` → `surfaceContainerHigh` → `surfaceContainerHighest`), `deckGroupedShape`, `deckText` (`tnum`), `DeckSubpageHeader`, `DeckSectionLabel`, `DeckExpressiveSlider` (standard M3 `Slider` with tap-to-seek + per-step haptic), `DeckConnectedSelector` (`ButtonGroupDefaults` + `ToggleButton`), `DeckToggleRowCard`, and `DeckMotion` curves.
2. **Native Window Blur + Opacity:** Add `blurRadiusDp` (`0..40`, default `18`) to `GameDeckConfig`/`GameDeckPrefs`, enable `WindowManager.LayoutParams.FLAG_BLUR_BEHIND` + `setBlurBehindRadius` on API 31+ (disabled automatically while Widget Editor is open), unlock minimum opacity to `0.45f` when blur > 0 on API 31+ (else `0.65f` fallback), and add a Blur slider row in `GameDeckSettingsScreen.kt`.
3. **Dashboard `mergeGroup` Registry (`GameDeckWidgetRegistry.kt`):** Merge adjacent enabled Dashboard widgets sharing the same non-null `mergeGroup`:
   - `mergeGroup = "core"` merges `telemetry`, `profile`, and `refresh_rate` into one clean parent card separated by subtle internal dividers (splitting automatically when moved apart in Widget Editor).
   - `mergeGroup = "quick_pills"` merges `charge_hold` and `fps_monitor` side by side.
   - `music` and `sliders` remain standalone cards.
4. **Cross-Panel Consistency:** Migrate `GameDeckScreenRecord.kt`, `GameDeckCrosshair.kt`, `GameDeckToolsPanel.kt`, and `GameDeckMappingPanel.kt` off duplicated local helpers/borders onto `GameDeckUiKit.kt`.
5. **Macro UI `/m3e` Upgrade:** Display estimated playback duration after `trimIdle` + `speed`, remove static `Morph(Cookie9, Cookie9)`, and arrange speed controls via `DeckConnectedSelector` (`1x | 2x | 3x | 5x`) beside a `Turbo` toggle, above a balanced action row.
6. **Game Lock & Touch (`Anti-Interference`):** Implement [2026-12-22-gamedeck-game-lock-touch-design.md](2026-12-22-gamedeck-game-lock-touch-design.md) directly on top of `GameDeckUiKit.kt` (`GameDeckGameLock.kt` + `ToolsSubpage.GAME_LOCK` + `GameDeckService.kt` apply/restore lifecycle).

## Non-Goals & Anti-Goals
- Do not modify daemon protocols, evdev touch capture, macro injector, or DND Binder IPC.
- Do not add decorative textures, dot-matrix canvases, spinning idle halos, or redundant `BorderStroke` outlines on primary cards.
- Do not display unsupported OEM root toggles in Game Lock; hide them when undetected.
- Do not leave root system settings modified after exiting a game or stopping `GameDeckService`.

## Approaches Considered
- **Patch each panel individually:** Faster short-term, but keeps duplicate shape/text/slider helpers and diverges further over time.
- **Shared `GameDeckUiKit` + `GameDeckWidgetRegistry` + phased rollout — Chosen:** Establishes one consistent design language across Mode, Tools, ScreenRecord, Crosshair, Macro, and Game Lock in a single clean architecture.

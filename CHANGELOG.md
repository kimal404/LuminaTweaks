<p align="center">
  <img src="assets/banner.png" alt="LuminaTweaks v2.3 Banner" width="100%">
</p>

# Changelog

## v2.3.0

### Highlights & UI
- Upgraded Manager UI with **Material 3 Expressive** design: cleaner layouts, modular cards, `LargeFlexibleTopAppBar`, smoother spring transitions, and global bouncy overscroll
- Switched default Manager language to **English** (`values/`), with **Indonesian** (`values-in/`) automatically applied based on system locale

### GameDeck Side Panel & Floating Overlay
- Redesigned GameDeck Mode, Tools, Apps, and Settings panels with Material 3 Expressive styling, native blur, and customizable modular dashboard widgets
- Added built-in **MediaProjection Screen Recorder** with pause/resume, audio capture, 30/60/90 FPS options, and a compact floating record pill
- Added **Touch Mapping & Macro** recorder/player with passive `getevent` capture, standby recording, playback speed control, drift-free repeat-tap scheduler, and preset import/export
- Added 4-side **EdgeGuard** protection with handle cutout and automatic pause in portrait orientation
- Added upgraded **FPS Meter & Overlay** studio UI with 3 layout styles, CPU/GPU load metrics, and selectable thermal sensor source (`Off` / `Battery` / `CPU` / `GPU` / `Skin`)
- Added **Crosshair** and **Color Filter** tools in GameDeck
- Fixed GameDeck DND toggle to route through daemon binder IPC first

### Battery & Charging
- Added **ChargeHold & Cut Charging** (bypass charging) with session lock, per-app override, FCC/Transsion node discovery, and single-node calibration UI
- Added conditional **Fast Charging** toggle with battery temperature limit and cooldown hysteresis (works smoothly on Xiaomi devices)

### Daemon, Telemetry & Performance
- Added daemon-published `sys.lumina.telemetry` and `sys.lumina.fps` properties, eliminating `su` polling overhead in GameDeck and Floating FPS Overlay
- Added native **TraceFS (`binder_transaction`)** FPS and raw frametime tracker
- Added **Background Grace 30s** toggle (off by default) while preserving 10s screen-off grace and keeping the active profile while the game task remains alive
- Tuned `schedutil` rate limits, bus DCVS / devfreq clamping, and modern Dimensity/Mali devfreq & thermal nodes
- Dropped dead `LuminaBridge` socket and legacy `sepolicy.rule` to eliminate SELinux log spam

### Benchmark & Manager App
- Added **Game Benchmark & Session History** with fast cached JSON loading, auto-benchmark triggers, and multi-select session deletion
- Migrated Manager & GameDeck UI strings to Android XML string resources
- Fixed `RootUtil` 64KB pipe deadlock when reading large command outputs
- Added Tweaks search, config backup/restore, auto-enabling installed games from `gamelist`, and bidirectional Texture LOD (`-3` to `+3`) with Native/ANGLE toggle
- Completed P0/P1 audit fixes across daemon, module scripts, and Manager UI

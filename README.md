<p align="center">
  <img src="assets/banner.png" alt="LuminaTweaks Banner" width="100%">
</p>

<h1 align="center">LuminaTweaks</h1>

<p align="center">
  A modern Android root runtime tweak suite powered by a lightweight <b>Rust</b> daemon and a <b>Kotlin</b> Material 3 Expressive Manager.
</p>

<p align="center">
  <a href="https://github.com/kimal404/LuminaTweaks/releases"><img src="https://img.shields.io/badge/Version-2.3.0-blue?style=for-the-badge" alt="Version 2.3.0"></a>
  <img src="https://img.shields.io/badge/Android-11%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android 11+">
  <img src="https://img.shields.io/badge/License-Apache%202.0-orange?style=for-the-badge&logo=apache&logoColor=white" alt="Apache 2.0 License">
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Rust-Daemon-000000?style=for-the-badge&logo=rust&logoColor=white" alt="Rust Daemon">
  <img src="https://img.shields.io/badge/Kotlin-Manager-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin Manager">
  <img src="https://img.shields.io/badge/Jetpack%20Compose-M3%20Expressive-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose M3 Expressive">
</p>

<p align="center">
  <a href="CHANGELOG.md"><img src="https://img.shields.io/badge/Changelog-v2.3.0-informational?style=flat-square&logo=readthedocs&logoColor=white" alt="Changelog"></a>
  <a href="https://github.com/kimal404/LuminaTweaks/releases"><img src="https://img.shields.io/github/downloads/kimal404/LuminaTweaks/total?style=flat-square&logo=github&label=Downloads" alt="GitHub Downloads"></a>
  <a href="https://t.me/LuminaArchID"><img src="https://img.shields.io/badge/Telegram-Channel-26A5E4?style=flat-square&logo=telegram&logoColor=white" alt="Telegram Channel"></a>
</p>

---

## What is LuminaTweaks?

**LuminaTweaks** is a modular Android root performance suite built with a native **Rust system daemon** (`luminad`) and a **Material Design 3 Expressive** Jetpack Compose manager app. It dynamically detects active game sessions via Binder/system observers to tune CPU/GPU scheduling, refresh rate, and charging behavior—then cleanly restores stock defaults when you leave the game.

---

## Architecture & Tech Stack

| Component | Stack | Role |
| :--- | :--- | :--- |
| **Daemon (`luminad`)** | **Rust**, Binder IPC, TraceFS, Sysfs | Event-driven process detection, profile enforcement, zero-`su` telemetry (`sys.lumina.telemetry`), TraceFS FPS & benchmark recording |
| **Manager & GameDeck** | **Kotlin**, **Jetpack Compose (M3E)** | Per-app profiles, hardware diagnostics, ChargeHold calibration, floating GameDeck side panel & overlays |
| **Root Module** | **Magisk / KernelSU / APatch** | Boot service scripts, SELinux-clean IPC, and `action.sh` status integration |

---

## Key Features

### Performance & System Tuning
- **Adaptive Profiles** — Automatic switching between *Eco*, *Balanced*, *Performance*, and *Performance Lite* with per-app overrides, optional 30s Background Grace, and automatic restoration on exit.
- **Refresh Rate & Display** — Global and per-app refresh rate mode selection.
- **Memory, ZRAM & Texture** — ZRAM size/compression tuning, bidirectional Texture LOD (`-3` to `+3`), and Native/ANGLE driver toggle.
- **Power & Background Control** — Thermal throttling bypass toggle, GMS Battery Limiter, and Aggressive Doze.

### GameDeck Side Panel & Overlays
- **Modular M3E Side Panel** — Native blur, customizable dashboard cards, quick profile & refresh-rate toggles, wavy media controls, and freeform app shortcuts.
- **Built-in Screen Recorder** — MediaProjection capture with pause/resume, audio support, 30/60/90 FPS presets, and a compact floating record pill.
- **Touch Mapping & Macro** — Passive `getevent` macro capture, standby recording, playback speed control, drift-free repeat-tap scheduler, and preset import/export.
- **Edge Anti-Touch, Crosshair & Color Filter** — 4-side edge protection with handle cutout and portrait auto-pause.

### Battery & Charging
- **ChargeHold & Cut Charging** — Bypass charging with session lock, per-app override, and single-node calibration.
- **Fast Charging & Thermal Limit** — Conditional fast charging with battery temperature limit and cooldown hysteresis (works smoothly on Xiaomi devices).

### Live Monitoring & Diagnostics
- **FPS Meter Overlay** — 3 layout styles with live FPS, CPU/GPU load, and selectable thermal sensor source (`Off` / `Battery` / `CPU` / `GPU` / `Skin`).
- **Game Benchmark & History** — Native TraceFS frame recording with fast cached session history and multi-select cleanup.
- **Hardware Diagnostics** — Battery cycle/health checks, storage integrity, and kernel/daemon logs.

---

## Installation

Compatible with **Android 11+** on:

- **KernelSU / KernelSU Next**
- **APatch**
- **Magisk**

1. Download the latest release ZIP from [Releases](https://github.com/kimal404/LuminaTweaks/releases).
2. Flash the module in your root manager and **reboot** your device.
3. Open **Lumina Manager**, grant root access, and configure your apps or **GameDeck**.

---

## Changelog

See [CHANGELOG.md](CHANGELOG.md) for the full v2.3.0 release notes.

---

## Credits

- Maintained by [@kimal404](https://github.com/kimal404).
- [Encore Tweaks](https://github.com/Rem01Gaming/encore) — performance tuning references and binder process-observer logic.
- [AZenith](https://github.com/Liliya2727/AZenith) — ColorEngine theme system and UI/UX references.

See [NOTICE.md](NOTICE.md) for full third-party licenses and attributions.

---

## Community & Links

- [GitHub Repository](https://github.com/kimal404/LuminaTweaks)
- [Telegram Channel](https://t.me/LuminaArchID)

---

## License

Licensed under the [Apache License 2.0](LICENSE).

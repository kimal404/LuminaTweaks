<p align="center">
  <img src="assets/banner.png" alt="LuminaTweaks Banner" width="100%">
</p>

<h1 align="center">LuminaTweaks</h1>

<p align="center">
  Dynamic Android performance module &amp; GameDeck suite built with a lightweight <b>Rust</b> daemon and a <b>Kotlin</b> Material 3 Expressive Manager.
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
  <a href="https://sociabuzz.com/kimal404"><img src="https://img.shields.io/badge/SociaBuzz-Donate-FF5722?style=flat-square&logo=ko-fi&logoColor=white" alt="Donate on SociaBuzz"></a>
</p>

---

## About

**LuminaTweaks** is an open-source Android root performance suite combining a native **Rust** background daemon with a **Material 3 Expressive** manager app. It automatically detects when you launch a game, applies your preferred performance, display, and charging rules, and restores balanced defaults the moment you exit.

---

## Key Features

### Performance & System
- **Adaptive Profiles** — Automatic switching between *Eco*, *Balanced*, *Performance*, and *Performance Lite* with per-app overrides.
- **Refresh Rate & Display** — Global and per-app refresh rate control.
- **Memory, ZRAM & Texture** — ZRAM tuning, Texture LOD (`-3` to `+3`), and Native/ANGLE driver switching.
- **Power Saving** — Thermal throttling bypass toggle, GMS Battery Limiter, and Aggressive Doze.

### GameDeck Side Panel
- **In-Game Overlay** — Customizable side panel with native blur, quick profile & refresh-rate toggles, media controls, and floating app shortcuts.
- **Built-in Screen Recorder** — Record gameplay with pause/resume, internal audio, and 30/60/90 FPS options.
- **Touch Mapping & Macro** — Record and replay touch macros with adjustable speed, repeat-tap, and preset import/export.
- **Edge Anti-Touch, Crosshair & Color Filter** — 4-side edge touch protection with handle cutout and portrait auto-pause.

### Battery & Charging
- **ChargeHold & Cut Charging** — Bypass charging with per-app control and node calibration.
- **Fast Charging** — Conditional fast charging with battery temperature protection (works smoothly on Xiaomi devices).

### Live Monitoring & Diagnostics
- **FPS Meter Overlay** — 3 layout styles showing live FPS, CPU/GPU load, and selectable temperature sensors (*Battery*, *CPU*, *GPU*, or *Skin*).
- **Game Benchmark** — Record gameplay sessions and review FPS & thermal history.
- **Hardware Diagnostics** — Check battery health/cycles, storage status, and system logs.

---

## Installation

Supports **Android 11+** on **Magisk**, **KernelSU / KernelSU Next**, and **APatch**.

1. Download the latest ZIP from [Releases](https://github.com/kimal404/LuminaTweaks/releases).
2. Flash it in your root manager and **reboot** your device.
3. Open **Lumina Manager**, grant root access, and customize your setup.

See [CHANGELOG.md](CHANGELOG.md) for the full v2.3.0 release notes.

---

## Support & Community

LuminaTweaks is free and open source. If you enjoy using it, consider supporting the project:

- **Star this repo** on [GitHub](https://github.com/kimal404/LuminaTweaks) to help others discover it.
- **Support the developer** on [SociaBuzz](https://sociabuzz.com/kimal404).
- **Join our Telegram** for updates and discussions: [Channel](https://t.me/LuminaArchID) · [Community Group](https://t.me/LuminaChatID)

---

## Credits

<table align="center">
  <tr>
    <td align="center" width="240">
      <a href="https://github.com/kimal404">
        <img src="https://github.com/kimal404.png?size=80" width="64" height="64" alt="kimal404"><br>
        <b>kimal404</b>
      </a><br>
      <sub>Creator &amp; Maintainer</sub>
    </td>
    <td align="center" width="240">
      <a href="https://github.com/Rem01Gaming/encore">
        <img src="https://github.com/Rem01Gaming.png?size=80" width="64" height="64" alt="Encore Tweaks"><br>
        <b>Encore Tweaks</b>
      </a><br>
      <sub>Performance tuning &amp; binder observer</sub>
    </td>
    <td align="center" width="240">
      <a href="https://github.com/Liliya2727/AZenith">
        <img src="https://github.com/Liliya2727.png?size=80" width="64" height="64" alt="AZenith"><br>
        <b>AZenith</b>
      </a><br>
      <sub>ColorEngine &amp; UI/UX references</sub>
    </td>
  </tr>
</table>

<p align="center">
  See <a href="NOTICE.md">NOTICE.md</a> for full third-party licenses and attributions.
</p>

---

## License

Licensed under the [Apache License 2.0](LICENSE).

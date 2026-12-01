/*
 * Copyright (C) 2026 kimal
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

use std::fs;
use std::path::Path;
use std::time::{Duration, Instant};

const ENABLED_FLAG: &str = "/data/adb/.config/lumina/charge_limit_enabled";
const TARGET_FILE: &str = "/data/adb/.config/lumina/charge_limit_target";
const SWITCH_FILE: &str = "/data/adb/.config/lumina/charge_switch";
const PROBE_LOCK_FILE: &str = "/data/adb/.config/lumina/charge_probe_lock";

const CHECK_INTERVAL: Duration = Duration::from_secs(3);
const TOGGLE_COOLDOWN: Duration = Duration::from_secs(10);
const HYSTERESIS_DROP: u32 = 5;
const HARD_SAFETY_FLOOR: u32 = 20;

#[derive(Clone, PartialEq, Eq)]
struct ChargeSwitch {
    path: String,
    stop_val: String,
    resume_val: String,
}

impl ChargeSwitch {
    fn load() -> Option<Self> {
        let raw = fs::read_to_string(SWITCH_FILE).ok()?;
        let parts: Vec<&str> = raw.trim().split('|').collect();
        if parts.len() < 3 || parts[0].trim().is_empty() {
            return None;
        }
        Some(Self {
            path: parts[0].trim().to_string(),
            stop_val: parts[1].trim().to_string(),
            resume_val: parts[2].trim().to_string(),
        })
    }

    fn write_value(&self, val: &str) -> bool {
        fs::write(&self.path, format!("{}\n", val)).is_ok()
    }
}

pub struct BatteryController {
    paused: bool,
    active_switch: Option<ChargeSwitch>,
    last_check: Instant,
    last_flip: Instant,
}

impl BatteryController {
    pub fn new() -> Self {
        let now = Instant::now();
        Self {
            paused: false,
            active_switch: None,
            last_check: now - CHECK_INTERVAL,
            last_flip: now - TOGGLE_COOLDOWN,
        }
    }

    pub fn tick(&mut self) {
        if self.last_check.elapsed() < CHECK_INTERVAL {
            return;
        }
        self.last_check = Instant::now();

        // Jangan mengganggu saat UI sedang menjalankan uji kompatibilitas live
        if Path::new(PROBE_LOCK_FILE).exists() {
            return;
        }

        let enabled = fs::read_to_string(ENABLED_FLAG)
            .map(|s| s.trim() == "1")
            .unwrap_or(false);

        let loaded_switch = ChargeSwitch::load();

        // Jika node berganti, pulihkan node lama terlebih dahulu
        if self.active_switch != loaded_switch {
            if self.paused {
                if let Some(prev) = &self.active_switch {
                    let _ = prev.write_value(&prev.resume_val);
                }
                self.paused = false;
            }
            self.active_switch = loaded_switch;
        }

        let Some(sw) = self.active_switch.clone() else {
            return;
        };

        if !enabled {
            if self.paused {
                if sw.write_value(&sw.resume_val) {
                    self.paused = false;
                    self.last_flip = Instant::now();
                    log!("[BATTERY] Auto charge limit disabled -> Resumed charging ({})", sw.path);
                }
            }
            return;
        }

        let target = fs::read_to_string(TARGET_FILE)
            .ok()
            .and_then(|s| s.trim().parse::<u32>().ok())
            .map(|v| v.clamp(70, 95))
            .unwrap_or(80);
        let resume_at = target.saturating_sub(HYSTERESIS_DROP).max(HARD_SAFETY_FLOOR);

        let Some(capacity) = Self::read_capacity() else {
            return;
        };

        // Pengaman keras: jangan pernah menjeda pengisian jika baterai < 20%
        if capacity < HARD_SAFETY_FLOOR {
            if self.paused {
                if sw.write_value(&sw.resume_val) {
                    self.paused = false;
                    self.last_flip = Instant::now();
                    log!("[BATTERY] Safety floor hit ({}% < {}%) -> Resumed charging", capacity, HARD_SAFETY_FLOOR);
                }
            }
            return;
        }

        // Jika kabel fisik jelas tercabut saat status paused, bersihkan switch ke resume
        if self.paused && Self::is_usb_physically_absent() {
            if sw.write_value(&sw.resume_val) {
                self.paused = false;
                self.last_flip = Instant::now();
                log!("[BATTERY] Charger unplugged -> Cleared pause state");
            }
            return;
        }

        if self.paused {
            if capacity <= resume_at && self.last_flip.elapsed() >= TOGGLE_COOLDOWN {
                if sw.write_value(&sw.resume_val) {
                    self.paused = false;
                    self.last_flip = Instant::now();
                    log!("[BATTERY] Capacity dropped to {}% (<= {}%) -> Resumed charging", capacity, resume_at);
                }
            }
        } else {
            let plugged = Self::is_plugged_or_charging();
            if plugged && capacity >= target && self.last_flip.elapsed() >= TOGGLE_COOLDOWN {
                if sw.write_value(&sw.stop_val) {
                    self.paused = true;
                    self.last_flip = Instant::now();
                    log!("[BATTERY] Reached target {}% (limit {}%) -> Paused charging via {}", capacity, target, sw.path);
                }
            }
        }
    }

    pub fn restore(&mut self) {
        if self.paused {
            if let Some(sw) = &self.active_switch {
                let _ = sw.write_value(&sw.resume_val);
                log!("[BATTERY] Daemon restore -> Resumed charging ({})", sw.path);
            }
            self.paused = false;
        }
    }

    fn read_capacity() -> Option<u32> {
        for path in [
            "/sys/class/power_supply/battery/capacity",
            "/sys/class/power_supply/bms/capacity",
        ] {
            if let Ok(val) = fs::read_to_string(path) {
                if let Ok(cap) = val.trim().parse::<u32>() {
                    return Some(cap.min(100));
                }
            }
        }
        None
    }

    fn is_plugged_or_charging() -> bool {
        if let Ok(status) = fs::read_to_string("/sys/class/power_supply/battery/status") {
            if matches!(status.trim(), "Charging" | "Full") {
                return true;
            }
        }
        let Ok(entries) = fs::read_dir("/sys/class/power_supply") else {
            return false;
        };
        for entry in entries.flatten() {
            let path = entry.path();
            let supply_type = fs::read_to_string(path.join("type")).unwrap_or_default();
            if matches!(supply_type.trim(), "USB" | "Mains" | "Wireless") {
                if fs::read_to_string(path.join("online"))
                    .map(|v| v.trim() == "1")
                    .unwrap_or(false)
                {
                    return true;
                }
            }
        }
        false
    }

    fn is_usb_physically_absent() -> bool {
        if let Ok(present) = fs::read_to_string("/sys/class/power_supply/usb/present") {
            return present.trim() == "0";
        }
        false
    }
}

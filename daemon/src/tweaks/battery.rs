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
const REASSERT_INTERVAL: Duration = Duration::from_secs(15);
const HYSTERESIS_DROP: u32 = 5;
const HARD_SAFETY_FLOOR: u32 = 15;

#[derive(Clone, PartialEq, Eq)]
struct SwitchTarget {
    path: String,
    stop_val: String,
    resume_val: String,
}

#[derive(Clone, PartialEq, Eq)]
struct ChargeSwitch {
    targets: Vec<SwitchTarget>,
}

impl ChargeSwitch {
    fn load() -> Option<Self> {
        let raw = fs::read_to_string(SWITCH_FILE).ok()?;
        let parts: Vec<&str> = raw.trim().split('|').collect();
        if parts.len() < 3 {
            return None;
        }
        let path = parts[0].trim();
        let stop_val = parts[1].trim();
        let resume_val = parts[2].trim();
        if path.is_empty() || stop_val.is_empty() || resume_val.is_empty() {
            return None;
        }
        if !Path::new(path).exists() {
            return None;
        }
        let mut targets = vec![SwitchTarget {
            path: path.to_string(),
            stop_val: stop_val.to_string(),
            resume_val: resume_val.to_string(),
        }];
        if let Some(extra) = parts.get(4) {
            for segment in extra.split(';') {
                let fields: Vec<&str> = segment.split("::").collect();
                if fields.len() < 3 {
                    continue;
                }
                let extra_path = fields[0].trim();
                let extra_stop = fields[1].trim();
                let extra_resume = fields[2].trim();
                if extra_path.is_empty() || extra_stop.is_empty() || extra_resume.is_empty() {
                    continue;
                }
                if !Path::new(extra_path).exists() {
                    continue;
                }
                targets.push(SwitchTarget {
                    path: extra_path.to_string(),
                    stop_val: extra_stop.to_string(),
                    resume_val: extra_resume.to_string(),
                });
            }
        }
        Some(Self { targets })
    }

    fn write_target(path: &str, val: &str) -> bool {
        if !Path::new(path).exists() {
            return false;
        }
        fs::write(path, format!("{}\n", val)).is_ok()
    }

    fn apply_stop(&self) -> bool {
        let mut ok = true;
        for target in &self.targets {
            if !Self::write_target(&target.path, &target.stop_val) {
                ok = false;
            }
        }
        ok
    }

    fn apply_resume(&self) -> bool {
        let mut ok = true;
        for target in &self.targets {
            if !Self::write_target(&target.path, &target.resume_val) {
                ok = false;
            }
        }
        ok
    }

    fn primary_path(&self) -> &str {
        self.targets
            .first()
            .map(|target| target.path.as_str())
            .unwrap_or("")
    }
}

pub struct BatteryController {
    paused: bool,
    active_switch: Option<ChargeSwitch>,
    last_check: Instant,
    last_flip: Instant,
    last_assert: Instant,
}

impl BatteryController {
    pub fn new() -> Self {
        let now = Instant::now();
        Self {
            paused: false,
            active_switch: None,
            last_check: now - CHECK_INTERVAL,
            last_flip: now - TOGGLE_COOLDOWN,
            last_assert: now - REASSERT_INTERVAL,
        }
    }

    pub fn tick(&mut self) {
        if self.last_check.elapsed() < CHECK_INTERVAL {
            return;
        }
        self.last_check = Instant::now();

        if Path::new(PROBE_LOCK_FILE).exists() {
            return;
        }

        let enabled = fs::read_to_string(ENABLED_FLAG)
            .map(|s| s.trim() == "1")
            .unwrap_or(false);

        let target = fs::read_to_string(TARGET_FILE)
            .ok()
            .and_then(|s| s.trim().parse::<u32>().ok())
            .map(|v| v.clamp(20, 100))
            .unwrap_or(100);

        let loaded_switch = ChargeSwitch::load();

        if self.active_switch != loaded_switch {
            if self.paused {
                if let Some(prev) = &self.active_switch {
                    let _ = prev.apply_resume();
                }
                self.paused = false;
            }
            self.active_switch = loaded_switch;
        }

        let Some(sw) = self.active_switch.clone() else {
            return;
        };

        if !enabled || target >= 100 {
            if self.paused {
                if sw.apply_resume() {
                    self.paused = false;
                    self.last_flip = Instant::now();
                    log!("[BATTERY] Charge limit off -> Resumed charging ({})", sw.primary_path());
                }
            }
            return;
        }

        let resume_at = if target <= 20 {
            18
        } else {
            target.saturating_sub(HYSTERESIS_DROP).max(HARD_SAFETY_FLOOR)
        };

        let Some(capacity) = Self::read_capacity() else {
            return;
        };

        if capacity < HARD_SAFETY_FLOOR {
            if self.paused {
                if sw.apply_resume() {
                    self.paused = false;
                    self.last_flip = Instant::now();
                    log!("[BATTERY] Safety floor hit ({}% < {}%) -> Resumed charging", capacity, HARD_SAFETY_FLOOR);
                }
            }
            return;
        }

        if self.paused && Self::is_usb_physically_absent() {
            if sw.apply_resume() {
                self.paused = false;
                self.last_flip = Instant::now();
                log!("[BATTERY] Charger unplugged -> Cleared pause state");
            }
            return;
        }

        if self.paused {
            if capacity <= resume_at && self.last_flip.elapsed() >= TOGGLE_COOLDOWN {
                if sw.apply_resume() {
                    self.paused = false;
                    self.last_flip = Instant::now();
                    log!("[BATTERY] Capacity dropped to {}% (<= {}%) -> Resumed charging", capacity, resume_at);
                }
            } else if capacity >= target && self.last_assert.elapsed() >= REASSERT_INTERVAL {
                self.last_assert = Instant::now();
                if sw.apply_stop() {
                    log!("[BATTERY] Re-asserted charge cut-off at {}% via {}", capacity, sw.primary_path());
                }
            }
        } else {
            let plugged = Self::is_plugged_or_charging();
            if plugged && capacity >= target && self.last_flip.elapsed() >= TOGGLE_COOLDOWN {
                if sw.apply_stop() {
                    self.paused = true;
                    self.last_flip = Instant::now();
                    log!("[BATTERY] Reached target {}% (limit {}%) -> Paused charging via {}", capacity, target, sw.primary_path());
                }
            }
        }
    }

    pub fn restore(&mut self) {
        if self.paused {
            if let Some(sw) = &self.active_switch {
                let _ = sw.apply_resume();
                log!("[BATTERY] Daemon restore -> Resumed charging ({})", sw.primary_path());
            }
            self.paused = false;
        }
    }

    fn read_u32(path: &Path) -> Option<u32> {
        fs::read_to_string(path)
            .ok()
            .and_then(|s| s.trim().parse::<u32>().ok())
    }

    fn read_capacity() -> Option<u32> {
        if let Ok(entries) = fs::read_dir("/sys/class/power_supply") {
            for entry in entries.flatten() {
                let path = entry.path();
                let supply_type = fs::read_to_string(path.join("type")).unwrap_or_default();
                if supply_type.trim().eq_ignore_ascii_case("Battery") {
                    if let Some(cap) = Self::read_u32(&path.join("capacity")) {
                        return Some(cap.min(100));
                    }
                }
            }
        }
        for path in [
            "/sys/class/power_supply/battery/capacity",
            "/sys/class/power_supply/bms/capacity",
        ] {
            if let Some(cap) = Self::read_u32(Path::new(path)) {
                return Some(cap.min(100));
            }
        }
        None
    }

    fn is_plugged_or_charging() -> bool {
        if let Ok(status) = fs::read_to_string("/sys/class/power_supply/battery/status") {
            let status = status.trim();
            if status.eq_ignore_ascii_case("Charging") || status.eq_ignore_ascii_case("Full") {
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

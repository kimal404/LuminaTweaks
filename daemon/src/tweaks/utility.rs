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
use std::process::{Command, Stdio};
use std::sync::Mutex;
use std::time::{Duration, Instant};

use crate::tweaks::battery::BatteryController;

const DOZE_FLAG: &str = "/data/adb/.config/lumina/aggressive_doze";
const GMS_FLAG: &str = "/data/adb/.config/lumina/gms_limit";
const SCREEN_CACHE_TTL: Duration = Duration::from_millis(750);
const SCREEN_OFF_GRACE: Duration = Duration::from_secs(45);

const DOZE_CONSTANTS: &str = "light_after_inactive_to=15000,light_pre_idle_to=15000,light_idle_to=300000,inactive_to=30000,sensing_to=0,locating_to=0,motion_inactive_to=0,idle_after_inactive_to=30000";

const GMS_TELEMETRY_SERVICES: &[&str] = &[
    "com.google.android.gms/.analytics.AnalyticsService",
    "com.google.android.gms/.analytics.AnalyticsTaskService",
    "com.google.android.gms/.measurement.PackageMeasurementService",
    "com.google.android.gms/.measurement.PackageMeasurementTaskService",
    "com.google.android.gms/.ads.AdRequestBrokerService",
    "com.google.android.gms/.ads.social.GcmSchedulerWakeupService",
    "com.google.android.gms/.stats.PlatformStatsCollectorService",
    "com.google.android.gms/.tron.CollectionService",
];

static SCREEN_CACHE: Mutex<Option<(Instant, bool)>> = Mutex::new(None);

pub struct UtilityController {
    initialized: bool,
    dirty: bool,
    was_screen_on: bool,
    screen_off_since: Option<Instant>,
    last_doze_enabled: bool,
    doze_constants_applied: bool,
    doze_stepped: bool,
    last_gms_state: Option<bool>,
    gms_bg_restricted: bool,
    last_doze_check: Instant,
    last_gms_check: Instant,
    battery_ctrl: BatteryController,
}

impl UtilityController {
    pub fn new() -> Self {
        let now = Instant::now();
        Self {
            initialized: false,
            dirty: true,
            was_screen_on: true,
            screen_off_since: None,
            last_doze_enabled: false,
            doze_constants_applied: false,
            doze_stepped: false,
            last_gms_state: None,
            gms_bg_restricted: false,
            last_doze_check: now - Duration::from_secs(10),
            last_gms_check: now - Duration::from_secs(10),
            battery_ctrl: BatteryController::new(),
        }
    }

    pub fn mark_dirty(&mut self) {
        self.dirty = true;
        self.battery_ctrl.mark_dirty();
    }

    pub fn next_wake_in(&self, screen_awake: bool) -> Option<Duration> {
        if !self.initialized || self.dirty {
            return Some(Duration::ZERO);
        }
        let mut soonest = self.battery_ctrl.next_wake_in();
        if !screen_awake {
            let need_idle = (self.last_doze_enabled && !self.doze_stepped)
                || (self.last_gms_state == Some(true) && !self.gms_bg_restricted);
            if need_idle {
                let wait = self
                    .screen_off_since
                    .map(|since| {
                        let elapsed = since.elapsed();
                        if elapsed < SCREEN_OFF_GRACE {
                            SCREEN_OFF_GRACE - elapsed
                        } else {
                            Duration::from_secs(15)
                        }
                    })
                    .unwrap_or(SCREEN_OFF_GRACE);
                soonest = Some(soonest.map_or(wait, |cur| cur.min(wait)));
            }
        }
        soonest
    }

    pub fn tick(&mut self, screen_awake: bool, active_game_pkg: Option<&str>) {
        let screen_changed = self.was_screen_on != screen_awake;
        if screen_changed {
            self.battery_ctrl.mark_dirty();
        }
        self.battery_ctrl.tick(active_game_pkg, screen_awake);

        self.was_screen_on = screen_awake;

        if screen_awake {
            self.screen_off_since = None;
        } else if self.screen_off_since.is_none() {
            self.screen_off_since = Some(Instant::now());
        }

        let init = !self.initialized;
        self.initialized = true;
        let dirty = std::mem::take(&mut self.dirty);

        let doze_pending = !screen_awake && self.last_doze_enabled && !self.doze_stepped;
        let gms_pending =
            !screen_awake && self.last_gms_state == Some(true) && !self.gms_bg_restricted;

        let doze_due = init
            || dirty
            || screen_changed
            || (doze_pending && self.last_doze_check.elapsed() >= Duration::from_millis(3000));
        let gms_due = init
            || dirty
            || screen_changed
            || (gms_pending && self.last_gms_check.elapsed() >= Duration::from_millis(5000));
        if !doze_due && !gms_due {
            return;
        }

        let is_charging = if screen_awake { false } else { Self::is_charging() };
        let ready_for_idle = !screen_awake
            && !is_charging
            && self
                .screen_off_since
                .map(|since| since.elapsed() >= SCREEN_OFF_GRACE)
                .unwrap_or(false);

        if doze_due {
            self.handle_doze(screen_awake, is_charging, ready_for_idle);
            self.last_doze_check = Instant::now();
        }
        if gms_due {
            self.handle_gms(screen_awake, is_charging, ready_for_idle);
            self.last_gms_check = Instant::now();
        }
    }

    pub(crate) fn is_screen_on() -> bool {
        if let Ok(guard) = SCREEN_CACHE.lock() {
            if let Some((at, value)) = guard.as_ref() {
                if at.elapsed() < SCREEN_CACHE_TTL {
                    return *value;
                }
            }
        }

        let value = Self::read_screen_on();
        if let Ok(mut guard) = SCREEN_CACHE.lock() {
            *guard = Some((Instant::now(), value));
        }
        value
    }

    fn read_screen_on() -> bool {
        let state = crate::core::detector::get_system_prop("debug.tracing.screen_state");
        if !state.is_empty() {
            return state == "2";
        }

        if let Ok(entries) = fs::read_dir("/sys/class/backlight") {
            for entry in entries.flatten() {
                let b_path = entry.path().join("brightness");
                if let Ok(val_str) = fs::read_to_string(b_path) {
                    if let Ok(val) = val_str.trim().parse::<u32>() {
                        return val > 0;
                    }
                }
            }
        }

        true
    }

    fn is_charging() -> bool {
        let Ok(entries) = fs::read_dir("/sys/class/power_supply") else {
            return false;
        };

        let mut battery_charging = false;
        for entry in entries.flatten() {
            let path = entry.path();
            let supply_type = fs::read_to_string(path.join("type"))
                .unwrap_or_default()
                .trim()
                .to_string();

            match supply_type.as_str() {
                "USB" | "Mains" | "Wireless" => {
                    if fs::read_to_string(path.join("online"))
                        .map(|v| v.trim() == "1")
                        .unwrap_or(false)
                    {
                        return true;
                    }
                }
                "Battery" => {
                    let status = fs::read_to_string(path.join("status")).unwrap_or_default();
                    if matches!(status.trim(), "Charging" | "Full") {
                        battery_charging = true;
                    }
                }
                _ => {}
            }
        }

        battery_charging
    }

    fn run_cmd(program: &str, args: &[&str]) {
        let _ = Command::new(program)
            .args(args)
            .stdout(Stdio::null())
            .stderr(Stdio::null())
            .status();
    }

    fn step_deep_idle() {
        for _ in 0..5 {
            let Ok(out) = Command::new("dumpsys")
                .args(["deviceidle", "step", "deep"])
                .stderr(Stdio::null())
                .output()
            else {
                break;
            };
            let text = String::from_utf8_lossy(&out.stdout);
            if text.contains("Stepped to deep: IDLE") || text.contains("Unable to go deep") {
                break;
            }
        }
    }

    fn handle_doze(&mut self, screen_awake: bool, is_charging: bool, ready_for_idle: bool) {
        let is_doze_enabled = fs::read_to_string(DOZE_FLAG)
            .map(|s| s.trim() == "1")
            .unwrap_or(false);
        self.last_doze_enabled = is_doze_enabled;

        if !is_doze_enabled {
            if self.doze_constants_applied || self.doze_stepped {
                Self::run_cmd("settings", &["delete", "global", "device_idle_constants"]);
                Self::run_cmd("dumpsys", &["deviceidle", "unforce"]);
                self.doze_constants_applied = false;
                self.doze_stepped = false;
                log!("[DOZE] Aggressive Doze disabled -> Restored default device_idle_constants");
            }
            return;
        }

        if !self.doze_constants_applied {
            Self::run_cmd(
                "settings",
                &["put", "global", "device_idle_constants", DOZE_CONSTANTS],
            );
            Self::run_cmd("dumpsys", &["deviceidle", "unforce"]);
            self.doze_constants_applied = true;
            log!("[DOZE] Applied fast Deep Doze constants (maintenance windows preserved)");
        }

        if ready_for_idle && !self.doze_stepped {
            Self::step_deep_idle();
            self.doze_stepped = true;
            log!("[DOZE] Screen idle >= 45s (unplugged) -> Stepped into Deep Doze");
        } else if (screen_awake || is_charging) && self.doze_stepped {
            self.doze_stepped = false;
            log!("[DOZE] Screen active or charging -> Cleared Deep Doze cycle");
        }
    }

    fn set_gms_telemetry_enabled(enabled: bool) {
        let action = if enabled { "enable" } else { "disable" };
        for component in GMS_TELEMETRY_SERVICES {
            Self::run_cmd("pm", &[action, component]);
        }
    }

    fn handle_gms(&mut self, screen_awake: bool, is_charging: bool, ready_for_idle: bool) {
        let is_gms_enabled = fs::read_to_string(GMS_FLAG)
            .map(|s| s.trim() == "1")
            .unwrap_or(false);

        if self.last_gms_state != Some(is_gms_enabled) {
            if is_gms_enabled {
                Self::run_cmd(
                    "cmd",
                    &["appops", "set", "com.google.android.gms", "WAKE_LOCK", "allow"],
                );
                Self::run_cmd(
                    "cmd",
                    &[
                        "appops",
                        "set",
                        "com.google.android.gms",
                        "RUN_IN_BACKGROUND",
                        "allow",
                    ],
                );
                Self::set_gms_telemetry_enabled(false);
                Self::run_cmd(
                    "am",
                    &["set-standby-bucket", "com.google.android.gms", "rare"],
                );
                log!("[GMS] Disabled GMS telemetry services & set standby bucket to rare (FCM safe)");
            } else if self.last_gms_state.is_some() {
                Self::set_gms_telemetry_enabled(true);
                Self::run_cmd(
                    "cmd",
                    &[
                        "appops",
                        "set",
                        "com.google.android.gms",
                        "RUN_ANY_IN_BACKGROUND",
                        "allow",
                    ],
                );
                Self::run_cmd(
                    "cmd",
                    &[
                        "appops",
                        "set",
                        "com.google.android.gms",
                        "RUN_IN_BACKGROUND",
                        "allow",
                    ],
                );
                Self::run_cmd(
                    "cmd",
                    &["appops", "set", "com.google.android.gms", "WAKE_LOCK", "allow"],
                );
                Self::run_cmd(
                    "am",
                    &["set-standby-bucket", "com.google.android.gms", "active"],
                );
                self.gms_bg_restricted = false;
                log!("[GMS] Restored GMS telemetry services, appops & active bucket");
            }
            self.last_gms_state = Some(is_gms_enabled);
        }

        if !is_gms_enabled {
            return;
        }

        if ready_for_idle && !self.gms_bg_restricted {
            Self::run_cmd(
                "cmd",
                &[
                    "appops",
                    "set",
                    "com.google.android.gms",
                    "RUN_ANY_IN_BACKGROUND",
                    "ignore",
                ],
            );
            self.gms_bg_restricted = true;
            log!("[GMS] Screen idle >= 45s -> Clamped GMS RUN_ANY_IN_BACKGROUND (WAKE_LOCK/FCM active)");
        } else if (screen_awake || is_charging) && self.gms_bg_restricted {
            Self::run_cmd(
                "cmd",
                &[
                    "appops",
                    "set",
                    "com.google.android.gms",
                    "RUN_ANY_IN_BACKGROUND",
                    "allow",
                ],
            );
            self.gms_bg_restricted = false;
            log!("[GMS] Screen active or charging -> Restored GMS RUN_ANY_IN_BACKGROUND");
        }
    }

    pub fn restore(&mut self) {
        self.battery_ctrl.restore();

        if self.doze_constants_applied || self.doze_stepped {
            Self::run_cmd("settings", &["delete", "global", "device_idle_constants"]);
            Self::run_cmd("dumpsys", &["deviceidle", "unforce"]);
            self.doze_constants_applied = false;
            self.doze_stepped = false;
        }

        if self.last_gms_state == Some(true) || self.gms_bg_restricted {
            Self::set_gms_telemetry_enabled(true);
            Self::run_cmd(
                "cmd",
                &[
                    "appops",
                    "set",
                    "com.google.android.gms",
                    "RUN_ANY_IN_BACKGROUND",
                    "allow",
                ],
            );
            Self::run_cmd(
                "cmd",
                &[
                    "appops",
                    "set",
                    "com.google.android.gms",
                    "RUN_IN_BACKGROUND",
                    "allow",
                ],
            );
            Self::run_cmd(
                "cmd",
                &["appops", "set", "com.google.android.gms", "WAKE_LOCK", "allow"],
            );
            Self::run_cmd(
                "am",
                &["set-standby-bucket", "com.google.android.gms", "active"],
            );
            self.gms_bg_restricted = false;
            self.last_gms_state = Some(false);
        }
    }
}

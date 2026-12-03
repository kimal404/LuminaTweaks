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
use std::os::unix::fs::PermissionsExt;
use std::path::Path;
use std::process::Command;
use std::ptr;
use std::sync::atomic::{AtomicU8, Ordering};
use std::time::{Duration, Instant, SystemTime, UNIX_EPOCH};

const ENABLED_FLAG: &str = "/data/adb/.config/lumina/charge_limit_enabled";
const TARGET_FILE: &str = "/data/adb/.config/lumina/charge_limit_target";
const SWITCH_FILE: &str = "/data/adb/.config/lumina/charge_switch";
const SCHEDULE_ENABLED_FILE: &str = "/data/adb/.config/lumina/charge_schedule_enabled";
const SCHEDULE_START_FILE: &str = "/data/adb/.config/lumina/charge_schedule_start";
const SCHEDULE_END_FILE: &str = "/data/adb/.config/lumina/charge_schedule_end";

const CHECK_INTERVAL: Duration = Duration::from_secs(3);
const TOGGLE_COOLDOWN: Duration = Duration::from_secs(6);
const REASSERT_INTERVAL: Duration = Duration::from_secs(15);
const ALARM_REFRESH_INTERVAL: Duration = Duration::from_secs(300);
const UNPLUG_DEBOUNCE_TICKS: u8 = 3;
const HYSTERESIS_DROP: u32 = 5;
const HARD_SAFETY_FLOOR: u32 = 15;
const SCHEDULE_BUFFER_FLOOR: u32 = 35;
const DEFAULT_SCHEDULE_START_MIN: u32 = 22 * 60;
const DEFAULT_SCHEDULE_END_MIN: u32 = 4 * 60;

const XIAOMI_STATE_UNKNOWN: u8 = 0;
const XIAOMI_STATE_FALSE: u8 = 1;
const XIAOMI_STATE_TRUE: u8 = 2;

const CLOCK_REALTIME_ALARM: i32 = 8;
const CLOCK_BOOTTIME_ALARM: i32 = 9;
const TFD_NONBLOCK: i32 = 0x800;
const TFD_CLOEXEC: i32 = 0x80000;

const INPUT_SUSPEND_CANDIDATES: [&str; 3] = [
    "/sys/class/power_supply/battery/input_suspend",
    "/sys/class/power_supply/usb/input_suspend",
    "/sys/class/qcom-battery/input_suspend",
];

static XIAOMI_CACHE: AtomicU8 = AtomicU8::new(XIAOMI_STATE_UNKNOWN);

#[repr(C)]
struct CTm {
    tm_sec: i32,
    tm_min: i32,
    tm_hour: i32,
    tm_mday: i32,
    tm_mon: i32,
    tm_year: i32,
    tm_wday: i32,
    tm_yday: i32,
    tm_isdst: i32,
    tm_gmtoff: i64,
    tm_zone: *const u8,
}

#[repr(C)]
struct CTimespec {
    tv_sec: i64,
    tv_nsec: i64,
}

#[repr(C)]
struct CItimerspec {
    it_interval: CTimespec,
    it_value: CTimespec,
}

unsafe extern "C" {
    fn tzset();
    fn localtime_r(timep: *const i64, result: *mut CTm) -> *mut CTm;
    fn timerfd_create(clockid: i32, flags: i32) -> i32;
    fn timerfd_settime(
        fd: i32,
        flags: i32,
        new_value: *const CItimerspec,
        old_value: *mut CItimerspec,
    ) -> i32;
    fn read(fd: i32, buf: *mut u8, count: usize) -> isize;
    fn close(fd: i32) -> i32;
}

#[derive(Clone, Copy)]
struct LocalClock {
    hour: u32,
    minute: u32,
    second: u32,
}

impl LocalClock {
    fn now() -> Option<Self> {
        let secs = SystemTime::now().duration_since(UNIX_EPOCH).ok()?.as_secs() as i64;
        let mut tm = CTm {
            tm_sec: 0,
            tm_min: 0,
            tm_hour: 0,
            tm_mday: 0,
            tm_mon: 0,
            tm_year: 0,
            tm_wday: 0,
            tm_yday: 0,
            tm_isdst: 0,
            tm_gmtoff: 0,
            tm_zone: ptr::null(),
        };
        let res = unsafe {
            tzset();
            localtime_r(&secs, &mut tm)
        };
        if res.is_null() {
            return None;
        }
        Some(Self {
            hour: tm.tm_hour.clamp(0, 23) as u32,
            minute: tm.tm_min.clamp(0, 59) as u32,
            second: tm.tm_sec.clamp(0, 59) as u32,
        })
    }

    fn minutes_of_day(self) -> u32 {
        self.hour * 60 + self.minute
    }

    fn seconds_until_minute(self, target_min: u32) -> u64 {
        let now_secs = (self.hour * 3600 + self.minute * 60 + self.second) as u64;
        let target_secs = (target_min.min(1439) * 60) as u64;
        if target_secs > now_secs {
            target_secs - now_secs
        } else {
            86_400 - now_secs + target_secs
        }
    }
}

fn is_in_schedule_window(now_min: u32, start_min: u32, end_min: u32) -> bool {
    if start_min == end_min {
        return false;
    }
    if start_min < end_min {
        now_min >= start_min && now_min < end_min
    } else {
        now_min >= start_min || now_min < end_min
    }
}

fn create_alarm_fd() -> i32 {
    let flags = TFD_NONBLOCK | TFD_CLOEXEC;
    let fd = unsafe { timerfd_create(CLOCK_BOOTTIME_ALARM, flags) };
    if fd >= 0 {
        return fd;
    }
    unsafe { timerfd_create(CLOCK_REALTIME_ALARM, flags) }
}

fn run_getprop(prop: &str) -> Option<String> {
    for bin in ["/system/bin/getprop", "/vendor/bin/getprop", "getprop"] {
        if let Ok(out) = Command::new(bin).arg(prop).output() {
            if out.status.success() {
                return Some(String::from_utf8_lossy(&out.stdout).trim().to_string());
            }
        }
    }
    None
}

fn is_xiaomi_device() -> bool {
    match XIAOMI_CACHE.load(Ordering::Relaxed) {
        XIAOMI_STATE_TRUE => return true,
        XIAOMI_STATE_FALSE => return false,
        _ => {}
    }

    let mut probed = false;
    for prop in [
        "ro.product.manufacturer",
        "ro.product.brand",
        "ro.product.vendor.manufacturer",
    ] {
        if let Some(raw) = run_getprop(prop) {
            probed = true;
            let val = raw.to_ascii_lowercase();
            if val.contains("xiaomi") || val.contains("redmi") || val.contains("poco") {
                XIAOMI_CACHE.store(XIAOMI_STATE_TRUE, Ordering::Relaxed);
                return true;
            }
        }
    }

    if let Some(miui) = run_getprop("ro.miui.ui.version.name") {
        probed = true;
        if !miui.is_empty() {
            XIAOMI_CACHE.store(XIAOMI_STATE_TRUE, Ordering::Relaxed);
            return true;
        }
    }

    if probed {
        XIAOMI_CACHE.store(XIAOMI_STATE_FALSE, Ordering::Relaxed);
    }
    false
}

fn resolve_input_suspend_path() -> Option<&'static str> {
    INPUT_SUSPEND_CANDIDATES
        .into_iter()
        .find(|path| Path::new(path).exists())
}

#[derive(Clone, Copy, PartialEq, Eq)]
enum PauseReason {
    None,
    ChargeLimit,
    ScheduleHold,
}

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
        if !is_xiaomi_device() {
            return None;
        }
        if let Ok(raw) = fs::read_to_string(SWITCH_FILE) {
            let parts: Vec<&str> = raw.trim().split('|').collect();
            if let Some(first) = parts.first() {
                let path = first.trim();
                if path.ends_with("input_suspend") && Path::new(path).exists() {
                    return Some(Self {
                        targets: vec![SwitchTarget {
                            path: path.to_string(),
                            stop_val: "1".to_string(),
                            resume_val: "0".to_string(),
                        }],
                    });
                }
            }
        }
        let path = resolve_input_suspend_path()?;
        Some(Self {
            targets: vec![SwitchTarget {
                path: path.to_string(),
                stop_val: "1".to_string(),
                resume_val: "0".to_string(),
            }],
        })
    }

    fn write_target(path: &str, val: &str, lock_after: bool) -> bool {
        if !Path::new(path).exists() {
            return false;
        }
        let _ = fs::set_permissions(path, fs::Permissions::from_mode(0o664));
        let ok = fs::write(path, format!("{}\n", val)).is_ok();
        if ok && lock_after && path.ends_with("input_suspend") {
            let _ = fs::set_permissions(path, fs::Permissions::from_mode(0o444));
        }
        ok
    }

    fn apply_stop(&self) -> bool {
        let mut ok = true;
        for target in &self.targets {
            if !Self::write_target(&target.path, &target.stop_val, true) {
                ok = false;
            }
        }
        ok
    }

    fn apply_resume(&self) -> bool {
        let mut ok = true;
        for target in &self.targets {
            if !Self::write_target(&target.path, &target.resume_val, false) {
                ok = false;
            }
        }
        ok
    }

    fn is_stopped_on_disk(&self) -> bool {
        self.targets.iter().all(|target| {
            fs::read_to_string(&target.path)
                .map(|v| v.trim() == target.stop_val)
                .unwrap_or(false)
        })
    }

    fn primary_path(&self) -> &str {
        self.targets
            .first()
            .map(|target| target.path.as_str())
            .unwrap_or("")
    }
}

pub struct BatteryController {
    pause_reason: PauseReason,
    unplug_streak: u8,
    last_valid_target: u32,
    last_valid_sched_start: u32,
    last_valid_sched_end: u32,
    active_switch: Option<ChargeSwitch>,
    alarm_fd: i32,
    armed_end_min: Option<u32>,
    last_alarm_arm: Instant,
    last_check: Instant,
    last_flip: Instant,
    last_assert: Instant,
}

impl Drop for BatteryController {
    fn drop(&mut self) {
        if self.alarm_fd >= 0 {
            unsafe {
                close(self.alarm_fd);
            }
            self.alarm_fd = -1;
        }
    }
}

impl BatteryController {
    pub fn new() -> Self {
        let now = Instant::now();
        Self {
            pause_reason: PauseReason::None,
            unplug_streak: 0,
            last_valid_target: 100,
            last_valid_sched_start: DEFAULT_SCHEDULE_START_MIN,
            last_valid_sched_end: DEFAULT_SCHEDULE_END_MIN,
            active_switch: None,
            alarm_fd: create_alarm_fd(),
            armed_end_min: None,
            last_alarm_arm: now - ALARM_REFRESH_INTERVAL,
            last_check: now - CHECK_INTERVAL,
            last_flip: now - TOGGLE_COOLDOWN,
            last_assert: now - REASSERT_INTERVAL,
        }
    }

    fn drain_alarm(&self) -> bool {
        if self.alarm_fd < 0 {
            return false;
        }
        let mut buf = [0u8; 8];
        let n = unsafe { read(self.alarm_fd, buf.as_mut_ptr(), buf.len()) };
        n == 8
    }

    fn arm_wake_alarm(&mut self, end_min: u32, now: LocalClock) {
        if self.alarm_fd < 0 {
            self.alarm_fd = create_alarm_fd();
            if self.alarm_fd < 0 {
                return;
            }
        }
        let needs_arm = self.armed_end_min != Some(end_min)
            || self.last_alarm_arm.elapsed() >= ALARM_REFRESH_INTERVAL;
        if !needs_arm {
            return;
        }
        let wait_secs = now.seconds_until_minute(end_min).saturating_add(2).max(5) as i64;
        let spec = CItimerspec {
            it_interval: CTimespec {
                tv_sec: 0,
                tv_nsec: 0,
            },
            it_value: CTimespec {
                tv_sec: wait_secs,
                tv_nsec: 0,
            },
        };
        let rc = unsafe { timerfd_settime(self.alarm_fd, 0, &spec, ptr::null_mut()) };
        if rc == 0 {
            let changed = self.armed_end_min != Some(end_min);
            self.armed_end_min = Some(end_min);
            self.last_alarm_arm = Instant::now();
            if changed {
                log!(
                    "[BATTERY] Armed wake alarm for {:02}:{:02} (in {}s)",
                    end_min / 60,
                    end_min % 60,
                    wait_secs
                );
            }
        }
    }

    fn disarm_wake_alarm(&mut self) {
        if self.alarm_fd < 0 || self.armed_end_min.is_none() {
            return;
        }
        let spec = CItimerspec {
            it_interval: CTimespec {
                tv_sec: 0,
                tv_nsec: 0,
            },
            it_value: CTimespec {
                tv_sec: 0,
                tv_nsec: 0,
            },
        };
        unsafe {
            timerfd_settime(self.alarm_fd, 0, &spec, ptr::null_mut());
        }
        self.armed_end_min = None;
    }

    pub fn tick(&mut self) {
        let alarm_fired = self.drain_alarm();
        if !alarm_fired && self.last_check.elapsed() < CHECK_INTERVAL {
            return;
        }
        self.last_check = Instant::now();

        let limit_enabled = fs::read_to_string(ENABLED_FLAG)
            .map(|s| s.trim() == "1")
            .unwrap_or(false);

        let target = match fs::read_to_string(TARGET_FILE)
            .ok()
            .and_then(|s| s.trim().parse::<u32>().ok())
            .map(|v| v.clamp(20, 100))
        {
            Some(v) => {
                self.last_valid_target = v;
                v
            }
            None => {
                if limit_enabled {
                    self.last_valid_target
                } else {
                    self.last_valid_target = 100;
                    100
                }
            }
        };

        let limit_active = limit_enabled && target < 100;

        let schedule_enabled = fs::read_to_string(SCHEDULE_ENABLED_FILE)
            .map(|s| s.trim() == "1")
            .unwrap_or(false);

        let sched_start = match Self::read_u32(Path::new(SCHEDULE_START_FILE)) {
            Some(v) if v < 1440 => {
                self.last_valid_sched_start = v;
                v
            }
            _ => self.last_valid_sched_start,
        };

        let sched_end = match Self::read_u32(Path::new(SCHEDULE_END_FILE)) {
            Some(v) if v < 1440 => {
                self.last_valid_sched_end = v;
                v
            }
            _ => self.last_valid_sched_end,
        };

        let local_clock = LocalClock::now();
        let schedule_window_active = schedule_enabled
            && local_clock
                .map(|c| is_in_schedule_window(c.minutes_of_day(), sched_start, sched_end))
                .unwrap_or(false);

        let hold_floor = if limit_active {
            SCHEDULE_BUFFER_FLOOR.min(target)
        } else {
            SCHEDULE_BUFFER_FLOOR
        };
        let hold_resume_at = if hold_floor <= 20 {
            18
        } else {
            hold_floor.saturating_sub(HYSTERESIS_DROP).max(HARD_SAFETY_FLOOR)
        };
        let limit_resume_at = if target <= 20 {
            18
        } else {
            target.saturating_sub(HYSTERESIS_DROP).max(HARD_SAFETY_FLOOR)
        };

        let loaded_switch = ChargeSwitch::load();

        if self.active_switch != loaded_switch {
            if self.pause_reason != PauseReason::None {
                if let Some(prev) = &self.active_switch {
                    let _ = prev.apply_resume();
                }
                self.pause_reason = PauseReason::None;
                self.unplug_streak = 0;
                self.disarm_wake_alarm();
            }
            self.active_switch = loaded_switch;
            if let Some(sw) = &self.active_switch {
                if sw.is_stopped_on_disk() {
                    let cap_now = Self::read_capacity().unwrap_or(100);
                    if schedule_window_active && cap_now >= hold_floor {
                        self.pause_reason = PauseReason::ScheduleHold;
                        self.last_assert = Instant::now();
                    } else if limit_active {
                        self.pause_reason = PauseReason::ChargeLimit;
                        self.last_assert = Instant::now();
                    }
                }
            }
        }

        let Some(sw) = self.active_switch.clone() else {
            return;
        };

        if !limit_active && !schedule_enabled {
            self.unplug_streak = 0;
            self.disarm_wake_alarm();
            if self.pause_reason != PauseReason::None || sw.is_stopped_on_disk() {
                if sw.apply_resume() {
                    self.pause_reason = PauseReason::None;
                    self.last_flip = Instant::now();
                    log!(
                        "[BATTERY] Protection off -> Resumed charging ({})",
                        sw.primary_path()
                    );
                }
            }
            return;
        }

        let Some(capacity) = Self::read_capacity() else {
            return;
        };

        if capacity < HARD_SAFETY_FLOOR {
            self.unplug_streak = 0;
            self.disarm_wake_alarm();
            if self.pause_reason != PauseReason::None || sw.is_stopped_on_disk() {
                if sw.apply_resume() {
                    self.pause_reason = PauseReason::None;
                    self.last_flip = Instant::now();
                    log!(
                        "[BATTERY] Safety floor hit ({}% < {}%) -> Resumed charging",
                        capacity,
                        HARD_SAFETY_FLOOR
                    );
                }
            }
            return;
        }

        match self.pause_reason {
            PauseReason::ScheduleHold => {
                if !schedule_window_active {
                    self.disarm_wake_alarm();
                    self.unplug_streak = 0;
                    if limit_active && capacity >= target {
                        self.pause_reason = PauseReason::ChargeLimit;
                        self.last_assert = Instant::now();
                        log!(
                            "[BATTERY] Schedule window ended, staying paused at charge limit ({}% >= {}%)",
                            capacity,
                            target
                        );
                    } else if sw.apply_resume() {
                        self.pause_reason = PauseReason::None;
                        self.last_flip = Instant::now();
                        log!(
                            "[BATTERY] Schedule window ended ({:02}:{:02}) -> Resumed charging",
                            sched_end / 60,
                            sched_end % 60
                        );
                    }
                    return;
                }

                if Self::is_usb_physically_absent() {
                    self.unplug_streak = self.unplug_streak.saturating_add(1);
                    if self.unplug_streak >= UNPLUG_DEBOUNCE_TICKS {
                        self.disarm_wake_alarm();
                        if sw.apply_resume() {
                            self.pause_reason = PauseReason::None;
                            self.unplug_streak = 0;
                            self.last_flip = Instant::now() - TOGGLE_COOLDOWN;
                            log!("[BATTERY] Charger unplugged during schedule -> Restored input_suspend");
                        }
                    }
                    return;
                }
                self.unplug_streak = 0;

                if capacity <= hold_resume_at && self.last_flip.elapsed() >= TOGGLE_COOLDOWN {
                    self.disarm_wake_alarm();
                    if sw.apply_resume() {
                        self.pause_reason = PauseReason::None;
                        self.last_flip = Instant::now();
                        log!(
                            "[BATTERY] Buffer top-up ({}% <= {}%) -> Resumed charging to {}%",
                            capacity,
                            hold_resume_at,
                            hold_floor
                        );
                    }
                    return;
                }

                if let Some(clock) = local_clock {
                    self.arm_wake_alarm(sched_end, clock);
                }

                if !sw.is_stopped_on_disk() {
                    self.last_assert = Instant::now();
                    if sw.apply_stop() {
                        log!(
                            "[BATTERY] Re-asserted schedule hold at {}% via {}",
                            capacity,
                            sw.primary_path()
                        );
                    }
                } else if self.last_assert.elapsed() >= REASSERT_INTERVAL {
                    self.last_assert = Instant::now();
                    let _ = sw.apply_stop();
                }
            }

            PauseReason::ChargeLimit => {
                if schedule_window_active && capacity >= hold_floor {
                    self.pause_reason = PauseReason::ScheduleHold;
                    self.unplug_streak = 0;
                    if let Some(clock) = local_clock {
                        self.arm_wake_alarm(sched_end, clock);
                    }
                    log!(
                        "[BATTERY] Entered schedule hold ({:02}:{:02}-{:02}:{:02}) from charge limit at {}%",
                        sched_start / 60,
                        sched_start % 60,
                        sched_end / 60,
                        sched_end % 60,
                        capacity
                    );
                    return;
                }

                self.disarm_wake_alarm();

                if !limit_active {
                    self.unplug_streak = 0;
                    if sw.apply_resume() {
                        self.pause_reason = PauseReason::None;
                        self.last_flip = Instant::now();
                        log!("[BATTERY] Charge limit off -> Resumed charging");
                    }
                    return;
                }

                if Self::is_usb_physically_absent() {
                    self.unplug_streak = self.unplug_streak.saturating_add(1);
                    if self.unplug_streak >= UNPLUG_DEBOUNCE_TICKS {
                        if sw.apply_resume() {
                            self.pause_reason = PauseReason::None;
                            self.unplug_streak = 0;
                            self.last_flip = Instant::now() - TOGGLE_COOLDOWN;
                            log!("[BATTERY] Charger unplugged -> Restored input_suspend");
                        }
                    }
                    return;
                }
                self.unplug_streak = 0;

                if capacity <= limit_resume_at && self.last_flip.elapsed() >= TOGGLE_COOLDOWN {
                    if sw.apply_resume() {
                        self.pause_reason = PauseReason::None;
                        self.last_flip = Instant::now();
                        log!(
                            "[BATTERY] Capacity dropped to {}% (<= {}%) -> Resumed charging",
                            capacity,
                            limit_resume_at
                        );
                    }
                    return;
                }

                if !sw.is_stopped_on_disk() {
                    self.last_assert = Instant::now();
                    if sw.apply_stop() {
                        log!(
                            "[BATTERY] Re-asserted input_suspend after reset at {}% via {}",
                            capacity,
                            sw.primary_path()
                        );
                    }
                } else if self.last_assert.elapsed() >= REASSERT_INTERVAL {
                    self.last_assert = Instant::now();
                    let _ = sw.apply_stop();
                }
            }

            PauseReason::None => {
                self.unplug_streak = 0;
                self.disarm_wake_alarm();
                let plugged = Self::is_cable_plugged();
                if !plugged || self.last_flip.elapsed() < TOGGLE_COOLDOWN {
                    return;
                }

                if schedule_window_active && capacity >= hold_floor {
                    if sw.apply_stop() {
                        self.pause_reason = PauseReason::ScheduleHold;
                        self.last_flip = Instant::now();
                        self.last_assert = Instant::now();
                        if let Some(clock) = local_clock {
                            self.arm_wake_alarm(sched_end, clock);
                        }
                        log!(
                            "[BATTERY] Schedule hold ({:02}:{:02}-{:02}:{:02}) at {}% -> Suspended input via {}",
                            sched_start / 60,
                            sched_start % 60,
                            sched_end / 60,
                            sched_end % 60,
                            capacity,
                            sw.primary_path()
                        );
                    }
                } else if limit_active && capacity >= target {
                    if sw.apply_stop() {
                        self.pause_reason = PauseReason::ChargeLimit;
                        self.last_flip = Instant::now();
                        self.last_assert = Instant::now();
                        log!(
                            "[BATTERY] Reached target {}% (limit {}%) -> Suspended input via {}",
                            capacity,
                            target,
                            sw.primary_path()
                        );
                    }
                }
            }
        }
    }

    pub fn restore(&mut self) {
        self.disarm_wake_alarm();
        if self.pause_reason != PauseReason::None {
            if let Some(sw) = &self.active_switch {
                let _ = sw.apply_resume();
                log!(
                    "[BATTERY] Daemon restore -> Resumed charging ({})",
                    sw.primary_path()
                );
            }
            self.pause_reason = PauseReason::None;
            self.unplug_streak = 0;
        }
    }

    fn read_u32(path: &Path) -> Option<u32> {
        fs::read_to_string(path)
            .ok()
            .and_then(|s| s.trim().parse::<u32>().ok())
    }

    fn read_u64(path: &Path) -> Option<u64> {
        fs::read_to_string(path)
            .ok()
            .and_then(|s| s.trim().parse::<u64>().ok())
    }

    fn read_capacity() -> Option<u32> {
        for path in [
            "/sys/class/power_supply/battery/capacity",
            "/sys/class/power_supply/bms/capacity",
        ] {
            if let Some(cap) = Self::read_u32(Path::new(path)) {
                return Some(cap.min(100));
            }
        }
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
        None
    }

    fn has_vbus_voltage() -> bool {
        for path in [
            "/sys/class/power_supply/usb/voltage_now",
            "/sys/class/power_supply/ac/voltage_now",
        ] {
            if let Some(v) = Self::read_u64(Path::new(path)) {
                let present = if v > 100_000 {
                    v >= 3_500_000
                } else {
                    v >= 3_500
                };
                if present {
                    return true;
                }
            }
        }
        false
    }

    fn is_cable_plugged() -> bool {
        if let Ok(mode) = fs::read_to_string("/sys/class/power_supply/usb/typec_mode") {
            let m = mode.trim();
            if !m.is_empty()
                && !m.eq_ignore_ascii_case("Nothing attached")
                && !m.eq_ignore_ascii_case("Unknown")
            {
                return true;
            }
        }
        if let Ok(present) = fs::read_to_string("/sys/class/power_supply/usb/present") {
            if present.trim() == "1" {
                return true;
            }
        }
        if Self::has_vbus_voltage() {
            return true;
        }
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
        !Self::is_cable_plugged()
    }
}

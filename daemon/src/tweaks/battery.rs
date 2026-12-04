use std::collections::BTreeSet;
use std::fs;
use std::os::unix::fs::PermissionsExt;
use std::path::Path;
use std::thread;
use std::time::{Duration, Instant};

const ENABLED_FLAG: &str = "/data/adb/.config/lumina/charge_limit_enabled";
const TARGET_FILE: &str = "/data/adb/.config/lumina/charge_limit_target";
const SWITCH_FILE: &str = "/data/adb/.config/lumina/charge_switch";
const RESTORE_STATE_FILE: &str = "/data/adb/.config/lumina/charge_restore_state";

const CHECK_INTERVAL: Duration = Duration::from_secs(3);
const TOGGLE_COOLDOWN: Duration = Duration::from_secs(6);
const SETTLE_WINDOW: Duration = Duration::from_secs(15);
const RISE_GRACE: Duration = Duration::from_secs(45);
const UNPLUG_DEBOUNCE_TICKS: u8 = 3;
const HYSTERESIS_DROP: u32 = 5;
const MAX_REASSERTS: u8 = 1;

#[derive(Clone, Copy)]
enum SwitchMode {
    Static(&'static str, &'static str),
    DynamicZero,
}

const CHARGE_SWITCH_CANDIDATES: &[(&str, SwitchMode)] = &[
    (
        "/sys/class/power_supply/battery/input_suspend",
        SwitchMode::Static("1", "0"),
    ),
    (
        "/sys/class/power_supply/battery/constant_charge_current",
        SwitchMode::DynamicZero,
    ),
    (
        "/sys/class/power_supply/usb/input_suspend",
        SwitchMode::Static("1", "0"),
    ),
    (
        "/sys/class/qcom-battery/input_suspend",
        SwitchMode::Static("1", "0"),
    ),
    (
        "/sys/class/power_supply/battery/charging_enabled",
        SwitchMode::Static("0", "1"),
    ),
    (
        "/sys/class/power_supply/battery/battery_charging_enabled",
        SwitchMode::Static("0", "1"),
    ),
    (
        "/sys/class/power_supply/battery/mmi_charging_enable",
        SwitchMode::Static("0", "1"),
    ),
    (
        "/sys/class/power_supply/battery/charge_disable",
        SwitchMode::Static("1", "0"),
    ),
    (
        "/sys/class/power_supply/mtk-master-charger/charging_enabled",
        SwitchMode::Static("0", "1"),
    ),
    (
        "/sys/devices/platform/charger/bypass_charger",
        SwitchMode::Static("1", "0"),
    ),
    (
        "/sys/class/power_supply/battery/store_mode",
        SwitchMode::Static("1", "0"),
    ),
];

fn write_node_if_changed(path: &str, desired: &str) -> bool {
    let p = Path::new(path);
    if !p.exists() {
        return false;
    }
    if let Ok(current) = fs::read_to_string(p) {
        if current.trim() == desired {
            return true;
        }
    }
    let _ = fs::set_permissions(p, fs::Permissions::from_mode(0o644));
    fs::write(p, desired).is_ok()
}

fn is_dynamic_current_node(path: &str) -> bool {
    path.ends_with("/constant_charge_current")
}

fn parse_restore_state_line(raw: &str) -> Option<(String, String)> {
    let mut parts = raw.trim().splitn(2, '|');
    let path = parts.next()?.trim();
    let val = parts.next()?.trim();
    if path.is_empty() || val.is_empty() {
        return None;
    }
    Some((path.to_string(), val.to_string()))
}

fn save_restore_state(path: &str, resume_val: &str) {
    if let Some(parent) = Path::new(RESTORE_STATE_FILE).parent() {
        let _ = fs::create_dir_all(parent);
    }
    let _ = fs::write(RESTORE_STATE_FILE, format!("{}|{}\n", path, resume_val));
}

fn load_restore_state() -> Option<(String, String)> {
    let raw = fs::read_to_string(RESTORE_STATE_FILE).ok()?;
    parse_restore_state_line(&raw)
}

fn clear_restore_state() {
    let _ = fs::remove_file(RESTORE_STATE_FILE);
}

fn resolve_dynamic_resume(path: &str) -> Option<String> {
    if let Ok(raw) = fs::read_to_string(path) {
        let trimmed = raw.trim();
        if trimmed.parse::<u64>().map(|v| v > 0).unwrap_or(false) {
            return Some(trimmed.to_string());
        }
    }
    if let Some((saved_path, saved_val)) = load_restore_state() {
        if saved_path == path && saved_val.parse::<u64>().map(|v| v > 0).unwrap_or(false) {
            return Some(saved_val);
        }
    }
    None
}

fn infer_switch_values(path: &str) -> (&'static str, &'static str) {
    for &(cand_path, mode) in CHARGE_SWITCH_CANDIDATES {
        if cand_path == path {
            if let SwitchMode::Static(stop_val, resume_val) = mode {
                return (stop_val, resume_val);
            }
        }
    }
    let name = Path::new(path)
        .file_name()
        .and_then(|n| n.to_str())
        .unwrap_or("")
        .to_ascii_lowercase();
    if name.contains("suspend")
        || name.contains("disable")
        || name.contains("bypass")
        || name.contains("store_mode")
        || name.contains("stop")
    {
        ("1", "0")
    } else {
        ("0", "1")
    }
}

#[derive(Clone, PartialEq, Eq)]
struct ChargeSwitch {
    path: String,
    stop_val: String,
    resume_val: String,
    dynamic_resume: bool,
}

impl ChargeSwitch {
    fn new_static(path: &str, stop_val: &str, resume_val: &str) -> Self {
        Self {
            path: path.to_string(),
            stop_val: stop_val.to_string(),
            resume_val: resume_val.to_string(),
            dynamic_resume: false,
        }
    }

    fn new_dynamic(path: &str) -> Option<Self> {
        let resume_val = resolve_dynamic_resume(path)?;
        Some(Self {
            path: path.to_string(),
            stop_val: "0".to_string(),
            resume_val,
            dynamic_resume: true,
        })
    }

    fn parse_switch_file() -> Option<Self> {
        let raw = fs::read_to_string(SWITCH_FILE).ok()?;
        let parts: Vec<&str> = raw.trim().split('|').collect();
        let path = parts.first()?.trim();
        if path.is_empty() || !Path::new(path).exists() {
            return None;
        }
        if is_dynamic_current_node(path) {
            if parts.len() >= 3
                && parts[2]
                    .trim()
                    .parse::<u64>()
                    .map(|v| v > 0)
                    .unwrap_or(false)
            {
                return Some(Self {
                    path: path.to_string(),
                    stop_val: "0".to_string(),
                    resume_val: parts[2].trim().to_string(),
                    dynamic_resume: true,
                });
            }
            return Self::new_dynamic(path);
        }
        let (stop_val, resume_val) = if parts.len() >= 3
            && !parts[1].trim().is_empty()
            && !parts[2].trim().is_empty()
        {
            (parts[1].trim().to_string(), parts[2].trim().to_string())
        } else {
            let (s, r) = infer_switch_values(path);
            (s.to_string(), r.to_string())
        };
        Some(Self {
            path: path.to_string(),
            stop_val,
            resume_val,
            dynamic_resume: false,
        })
    }

    fn candidates(failed: &BTreeSet<String>) -> Vec<Self> {
        let mut out = Vec::new();
        if let Some(custom) = Self::parse_switch_file() {
            if !failed.contains(&custom.path) {
                out.push(custom);
            }
        }
        for &(path, mode) in CHARGE_SWITCH_CANDIDATES {
            if failed.contains(path) || !Path::new(path).exists() {
                continue;
            }
            if out.iter().any(|sw| sw.path == path) {
                continue;
            }
            match mode {
                SwitchMode::Static(stop_val, resume_val) => {
                    out.push(Self::new_static(path, stop_val, resume_val));
                }
                SwitchMode::DynamicZero => {
                    if let Some(sw) = Self::new_dynamic(path) {
                        out.push(sw);
                    }
                }
            }
        }
        out
    }

    fn apply_stop(&self) -> bool {
        if self.dynamic_resume {
            save_restore_state(&self.path, &self.resume_val);
        }
        if write_node_if_changed(&self.path, &self.stop_val) {
            true
        } else {
            if self.dynamic_resume {
                clear_restore_state();
            }
            false
        }
    }

    fn apply_resume(&self) -> bool {
        let ok = write_node_if_changed(&self.path, &self.resume_val);
        if ok && self.dynamic_resume {
            clear_restore_state();
        }
        ok
    }

    fn is_stopped_on_disk(&self) -> bool {
        fs::read_to_string(&self.path)
            .map(|v| v.trim() == self.stop_val)
            .unwrap_or(false)
    }

    fn primary_path(&self) -> &str {
        self.path.as_str()
    }

    fn stop_val(&self) -> &str {
        self.stop_val.as_str()
    }
}

fn clear_latched_switches(active: Option<&ChargeSwitch>) -> bool {
    let mut cleared_any = false;
    let mut all_ok = true;
    let mut seen = BTreeSet::new();

    if let Some((saved_path, saved_resume)) = load_restore_state() {
        if Path::new(&saved_path).exists() {
            let needs_write = fs::read_to_string(&saved_path)
                .map(|v| v.trim() != saved_resume)
                .unwrap_or(true);
            if needs_write {
                if write_node_if_changed(&saved_path, &saved_resume) {
                    cleared_any = true;
                    clear_restore_state();
                } else {
                    all_ok = false;
                }
            } else {
                clear_restore_state();
            }
            seen.insert(saved_path);
        } else {
            clear_restore_state();
        }
    }

    let mut try_clear = |sw: &ChargeSwitch| {
        if !seen.insert(sw.path.clone()) || !Path::new(&sw.path).exists() {
            return;
        }
        if sw.is_stopped_on_disk() {
            if cleared_any {
                thread::sleep(Duration::from_millis(120));
            }
            if sw.apply_resume() {
                cleared_any = true;
            } else {
                all_ok = false;
            }
        }
    };

    if let Some(sw) = active {
        try_clear(sw);
    }
    if let Some(custom) = ChargeSwitch::parse_switch_file() {
        try_clear(&custom);
    }
    for &(path, mode) in CHARGE_SWITCH_CANDIDATES {
        if let SwitchMode::Static(stop_val, resume_val) = mode {
            let sw = ChargeSwitch::new_static(path, stop_val, resume_val);
            try_clear(&sw);
        }
    }

    all_ok
}

pub struct BatteryController {
    paused: bool,
    paused_at_capacity: u32,
    settled_capacity: Option<u32>,
    reassert_count: u8,
    last_enabled: bool,
    dirty: bool,
    exhausted: bool,
    last_switch_raw: Option<String>,
    unplug_streak: u8,
    last_valid_target: u32,
    active_switch: Option<ChargeSwitch>,
    failed_switches: BTreeSet<String>,
    last_check: Instant,
    last_flip: Instant,
}

impl BatteryController {
    pub fn new() -> Self {
        let now = Instant::now();
        let _ = clear_latched_switches(None);
        Self {
            paused: false,
            paused_at_capacity: 0,
            settled_capacity: None,
            reassert_count: 0,
            last_enabled: false,
            dirty: true,
            exhausted: false,
            last_switch_raw: fs::read_to_string(SWITCH_FILE).ok(),
            unplug_streak: 0,
            last_valid_target: 100,
            active_switch: None,
            failed_switches: BTreeSet::new(),
            last_check: now - CHECK_INTERVAL,
            last_flip: now - TOGGLE_COOLDOWN,
        }
    }

    pub fn mark_dirty(&mut self) {
        self.dirty = true;
    }

    pub fn next_wake_in(&self) -> Option<Duration> {
        if self.dirty {
            return Some(Duration::ZERO);
        }
        if (self.last_enabled && !self.exhausted) || self.paused {
            Some(CHECK_INTERVAL.saturating_sub(self.last_check.elapsed()))
        } else {
            None
        }
    }

    fn try_stop_with_fallback(&mut self, capacity: u32, target: u32) -> bool {
        let candidates = ChargeSwitch::candidates(&self.failed_switches);
        for sw in candidates {
            if !sw.apply_stop() {
                self.failed_switches.insert(sw.primary_path().to_string());
                continue;
            }
            if sw.is_stopped_on_disk() {
                log!(
                    "[BATTERY] Reached target {}% (limit {}%) -> Paused charging via {}={}",
                    capacity,
                    target,
                    sw.primary_path(),
                    sw.stop_val()
                );
                self.active_switch = Some(sw);
                self.paused = true;
                self.paused_at_capacity = capacity;
                self.settled_capacity = None;
                self.reassert_count = 0;
                self.exhausted = false;
                self.last_flip = Instant::now();
                return true;
            }
            let _ = sw.apply_resume();
            self.failed_switches.insert(sw.primary_path().to_string());
            log!(
                "[BATTERY] Switch {} did not latch '{}'; trying next candidate",
                sw.primary_path(),
                sw.stop_val()
            );
        }

        if !self.exhausted {
            self.exhausted = true;
            log!("[BATTERY] No effective charge switch found; pausing limit until toggle/config change");
        }
        false
    }

    fn failover_active_switch(&mut self, capacity: u32, target: u32, reason: &str) {
        if let Some(sw) = self.active_switch.take() {
            let _ = sw.apply_resume();
            log!(
                "[BATTERY] Switch {} ineffective ({}); failing over",
                sw.primary_path(),
                reason
            );
            self.failed_switches.insert(sw.primary_path().to_string());
        }
        self.paused = false;
        self.settled_capacity = None;
        self.reassert_count = 0;
        self.try_stop_with_fallback(capacity, target);
    }

    pub fn tick(&mut self) {
        if !self.dirty
            && (!(self.last_enabled && !self.exhausted) && !self.paused
                || self.last_check.elapsed() < CHECK_INTERVAL)
        {
            return;
        }
        self.dirty = false;
        self.last_check = Instant::now();

        let current_switch_raw = fs::read_to_string(SWITCH_FILE).ok();
        if current_switch_raw != self.last_switch_raw {
            self.last_switch_raw = current_switch_raw;
            if self.paused {
                let _ = clear_latched_switches(self.active_switch.as_ref());
                self.paused = false;
                self.settled_capacity = None;
                self.reassert_count = 0;
                self.unplug_streak = 0;
            }
            self.active_switch = None;
            self.failed_switches.clear();
            self.exhausted = false;
        }

        let enabled = fs::read_to_string(ENABLED_FLAG)
            .map(|s| s.trim() == "1")
            .unwrap_or(false);
        if enabled && !self.last_enabled {
            self.failed_switches.clear();
            self.exhausted = false;
        }
        self.last_enabled = enabled;

        let parsed_target = fs::read_to_string(TARGET_FILE)
            .ok()
            .and_then(|s| s.trim().parse::<u32>().ok())
            .filter(|&v| (1..=100).contains(&v));

        let target = match parsed_target {
            Some(v) => {
                self.last_valid_target = v;
                v
            }
            None => {
                if enabled {
                    self.last_valid_target
                } else {
                    self.last_valid_target = 100;
                    100
                }
            }
        };

        if !enabled || target >= 100 {
            self.unplug_streak = 0;
            self.reassert_count = 0;
            self.settled_capacity = None;
            self.failed_switches.clear();
            self.exhausted = false;
            let needs_resume = self.paused
                || self
                    .active_switch
                    .as_ref()
                    .map(ChargeSwitch::is_stopped_on_disk)
                    .unwrap_or(false);
            if needs_resume {
                let path_label = self
                    .active_switch
                    .as_ref()
                    .map(|s| s.primary_path().to_string())
                    .unwrap_or_else(|| "switch".to_string());
                if clear_latched_switches(self.active_switch.as_ref()) {
                    self.paused = false;
                    self.last_flip = Instant::now();
                    log!(
                        "[BATTERY] Charge limit off -> Resumed charging ({})",
                        path_label
                    );
                }
            }
            self.active_switch = None;
            return;
        }

        if self.exhausted {
            return;
        }

        let Some(capacity) = Self::read_capacity() else {
            return;
        };

        let resume_at = target.saturating_sub(HYSTERESIS_DROP);

        if self.paused {
            let Some(sw) = self.active_switch.clone() else {
                self.paused = false;
                return;
            };

            if Self::is_usb_physically_absent() {
                self.unplug_streak = self.unplug_streak.saturating_add(1);
                if self.unplug_streak >= UNPLUG_DEBOUNCE_TICKS {
                    if clear_latched_switches(Some(&sw)) {
                        self.paused = false;
                        self.settled_capacity = None;
                        self.reassert_count = 0;
                        self.unplug_streak = 0;
                        self.last_flip = Instant::now() - TOGGLE_COOLDOWN;
                        log!(
                            "[BATTERY] Charger unplugged -> Restored {}",
                            sw.primary_path()
                        );
                    }
                }
                return;
            }
            self.unplug_streak = 0;

            if capacity <= resume_at && self.last_flip.elapsed() >= TOGGLE_COOLDOWN {
                if clear_latched_switches(Some(&sw)) {
                    self.paused = false;
                    self.settled_capacity = None;
                    self.reassert_count = 0;
                    self.last_flip = Instant::now();
                    log!(
                        "[BATTERY] Capacity dropped to {}% (<= {}%) -> Resumed charging",
                        capacity,
                        resume_at
                    );
                }
                return;
            }

            if self.settled_capacity.is_none() && self.last_flip.elapsed() >= SETTLE_WINDOW {
                self.settled_capacity =
                    Some(capacity.min(self.paused_at_capacity.saturating_add(1)));
            }

            let capacity_climbing = capacity >= self.paused_at_capacity.saturating_add(2)
                || self
                    .settled_capacity
                    .map(|base| capacity > base && self.last_flip.elapsed() >= RISE_GRACE)
                    .unwrap_or(false);
            if capacity_climbing {
                let reason = format!(
                    "capacity rose {}% -> {}%",
                    self.paused_at_capacity, capacity
                );
                self.failover_active_switch(capacity, target, &reason);
                return;
            }

            if !sw.is_stopped_on_disk() && self.last_flip.elapsed() >= TOGGLE_COOLDOWN {
                if self.reassert_count >= MAX_REASSERTS {
                    let reason = format!("reverted {}x", self.reassert_count.saturating_add(1));
                    self.failover_active_switch(capacity, target, &reason);
                    return;
                }
                if sw.apply_stop() && sw.is_stopped_on_disk() {
                    self.reassert_count = self.reassert_count.saturating_add(1);
                    self.last_flip = Instant::now();
                    log!(
                        "[BATTERY] Re-asserted {}={} at {}% ({}/{})",
                        sw.primary_path(),
                        sw.stop_val(),
                        capacity,
                        self.reassert_count,
                        MAX_REASSERTS
                    );
                } else {
                    self.failover_active_switch(capacity, target, "did not latch");
                }
            }
        } else {
            self.unplug_streak = 0;
            if let Some(ref sw) = self.active_switch {
                if sw.is_stopped_on_disk() {
                    let _ = sw.apply_resume();
                }
            }
            let plugged = Self::is_cable_plugged();
            if plugged && capacity >= target && self.last_flip.elapsed() >= TOGGLE_COOLDOWN {
                self.try_stop_with_fallback(capacity, target);
            }
        }
    }

    pub fn restore(&mut self) {
        if clear_latched_switches(self.active_switch.as_ref()) && self.paused {
            log!("[BATTERY] Daemon restore -> Resumed charging");
        }
        self.paused = false;
        self.settled_capacity = None;
        self.reassert_count = 0;
        self.unplug_streak = 0;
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

#[cfg(test)]
mod tests {
    use super::{infer_switch_values, is_dynamic_current_node, parse_restore_state_line};

    #[test]
    fn parses_restore_state() {
        assert_eq!(
            parse_restore_state_line(
                "/sys/class/power_supply/battery/constant_charge_current|22000000\n"
            ),
            Some((
                "/sys/class/power_supply/battery/constant_charge_current".to_string(),
                "22000000".to_string()
            ))
        );
        assert_eq!(parse_restore_state_line("invalid"), None);
    }

    #[test]
    fn detects_dynamic_current_and_defaults() {
        assert!(is_dynamic_current_node(
            "/sys/class/power_supply/battery/constant_charge_current"
        ));
        assert!(!is_dynamic_current_node(
            "/sys/class/power_supply/battery/input_suspend"
        ));
        assert_eq!(
            infer_switch_values("/sys/class/power_supply/battery/input_suspend"),
            ("1", "0")
        );
        assert_eq!(
            infer_switch_values("/sys/class/power_supply/battery/charging_enabled"),
            ("0", "1")
        );
    }
}

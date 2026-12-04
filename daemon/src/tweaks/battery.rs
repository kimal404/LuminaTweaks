use std::fs;
use std::os::unix::fs::PermissionsExt;
use std::path::Path;
use std::sync::atomic::{AtomicU8, Ordering};
use std::thread;
use std::time::{Duration, Instant};

const ENABLED_FLAG: &str = "/data/adb/.config/lumina/charge_limit_enabled";
const TARGET_FILE: &str = "/data/adb/.config/lumina/charge_limit_target";
const SWITCH_FILE: &str = "/data/adb/.config/lumina/charge_switch";

const CHECK_INTERVAL: Duration = Duration::from_secs(3);
const TOGGLE_COOLDOWN: Duration = Duration::from_secs(6);
const UNPLUG_DEBOUNCE_TICKS: u8 = 3;
const HYSTERESIS_DROP: u32 = 5;

const XIAOMI_STATE_UNKNOWN: u8 = 0;
const XIAOMI_STATE_FALSE: u8 = 1;
const XIAOMI_STATE_TRUE: u8 = 2;

const INPUT_SUSPEND_CANDIDATES: [&str; 3] = [
    "/sys/class/power_supply/battery/input_suspend",
    "/sys/class/power_supply/usb/input_suspend",
    "/sys/class/qcom-battery/input_suspend",
];

static XIAOMI_CACHE: AtomicU8 = AtomicU8::new(XIAOMI_STATE_UNKNOWN);

fn run_getprop(prop: &str) -> Option<String> {
    let val = crate::core::detector::get_system_prop(prop);
    (!val.is_empty()).then_some(val)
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

fn clear_all_latched_suspends(extra_path: Option<&str>) -> bool {
    let mut cleared_any = false;
    let mut all_ok = true;

    for candidate in INPUT_SUSPEND_CANDIDATES {
        let p = Path::new(candidate);
        if !p.exists() {
            continue;
        }
        let is_latched = fs::read_to_string(p)
            .map(|v| v.trim() != "0")
            .unwrap_or(false);
        if is_latched {
            if cleared_any {
                thread::sleep(Duration::from_millis(150));
            }
            if write_node_if_changed(candidate, "0") {
                cleared_any = true;
            } else {
                all_ok = false;
            }
        }
    }

    if let Some(path) = extra_path {
        if !path.is_empty() && !INPUT_SUSPEND_CANDIDATES.contains(&path) {
            let p = Path::new(path);
            if p.exists() {
                let is_latched = fs::read_to_string(p)
                    .map(|v| v.trim() != "0")
                    .unwrap_or(false);
                if is_latched {
                    if cleared_any {
                        thread::sleep(Duration::from_millis(150));
                    }
                    if !write_node_if_changed(path, "0") {
                        all_ok = false;
                    }
                }
            }
        }
    }

    all_ok
}

#[derive(Clone, PartialEq, Eq)]
struct SwitchTarget {
    path: String,
    stop_val: String,
    resume_val: String,
}

#[derive(Clone, PartialEq, Eq)]
struct ChargeSwitch {
    target: SwitchTarget,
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
                        target: SwitchTarget {
                            path: path.to_string(),
                            stop_val: "1".to_string(),
                            resume_val: "0".to_string(),
                        },
                    });
                }
            }
        }
        let path = resolve_input_suspend_path()?;
        Some(Self {
            target: SwitchTarget {
                path: path.to_string(),
                stop_val: "1".to_string(),
                resume_val: "0".to_string(),
            },
        })
    }

    fn apply_stop(&self) -> bool {
        write_node_if_changed(&self.target.path, &self.target.stop_val)
    }

    fn apply_resume(&self) -> bool {
        clear_all_latched_suspends(Some(&self.target.path))
    }

    fn is_stopped_on_disk(&self) -> bool {
        fs::read_to_string(&self.target.path)
            .map(|v| v.trim() == self.target.stop_val)
            .unwrap_or(false)
    }

    fn primary_path(&self) -> &str {
        self.target.path.as_str()
    }
}

pub struct BatteryController {
    paused: bool,
    last_enabled: bool,
    dirty: bool,
    unplug_streak: u8,
    last_valid_target: u32,
    active_switch: Option<ChargeSwitch>,
    last_check: Instant,
    last_flip: Instant,
}

impl BatteryController {
    pub fn new() -> Self {
        let now = Instant::now();
        let _ = clear_all_latched_suspends(None);
        Self {
            paused: false,
            last_enabled: false,
            dirty: true,
            unplug_streak: 0,
            last_valid_target: 100,
            active_switch: None,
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
        if self.last_enabled || self.paused {
            Some(CHECK_INTERVAL.saturating_sub(self.last_check.elapsed()))
        } else {
            None
        }
    }

    pub fn tick(&mut self) {
        if !self.dirty && (!self.last_enabled && !self.paused || self.last_check.elapsed() < CHECK_INTERVAL) {
            return;
        }
        self.dirty = false;
        self.last_check = Instant::now();

        let enabled = fs::read_to_string(ENABLED_FLAG)
            .map(|s| s.trim() == "1")
            .unwrap_or(false);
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

        let loaded_switch = ChargeSwitch::load();

        if self.active_switch != loaded_switch {
            if self.paused {
                if let Some(prev) = &self.active_switch {
                    let _ = prev.apply_resume();
                } else {
                    let _ = clear_all_latched_suspends(None);
                }
                self.paused = false;
                self.unplug_streak = 0;
            }
            self.active_switch = loaded_switch;
        }

        let Some(sw) = self.active_switch.clone() else {
            return;
        };

        if !enabled || target >= 100 {
            self.unplug_streak = 0;
            if self.paused || sw.is_stopped_on_disk() {
                if sw.apply_resume() {
                    self.paused = false;
                    self.last_flip = Instant::now();
                    log!(
                        "[BATTERY] Charge limit off -> Resumed charging ({})",
                        sw.primary_path()
                    );
                }
            }
            return;
        }

        let Some(capacity) = Self::read_capacity() else {
            return;
        };

        let resume_at = target.saturating_sub(HYSTERESIS_DROP);

        if self.paused {
            if Self::is_usb_physically_absent() {
                self.unplug_streak = self.unplug_streak.saturating_add(1);
                if self.unplug_streak >= UNPLUG_DEBOUNCE_TICKS {
                    if sw.apply_resume() {
                        self.paused = false;
                        self.unplug_streak = 0;
                        self.last_flip = Instant::now() - TOGGLE_COOLDOWN;
                        log!("[BATTERY] Charger unplugged -> Restored input_suspend");
                    }
                }
                return;
            }
            self.unplug_streak = 0;

            if capacity <= resume_at && self.last_flip.elapsed() >= TOGGLE_COOLDOWN {
                if sw.apply_resume() {
                    self.paused = false;
                    self.last_flip = Instant::now();
                    log!(
                        "[BATTERY] Capacity dropped to {}% (<= {}%) -> Resumed charging",
                        capacity,
                        resume_at
                    );
                }
                return;
            }

            if !sw.is_stopped_on_disk() && self.last_flip.elapsed() >= TOGGLE_COOLDOWN {
                if sw.apply_stop() {
                    self.last_flip = Instant::now();
                    log!(
                        "[BATTERY] Re-asserted input_suspend at {}% via {}",
                        capacity,
                        sw.primary_path()
                    );
                }
            }
        } else {
            self.unplug_streak = 0;
            if sw.is_stopped_on_disk() {
                let _ = sw.apply_resume();
            }
            let plugged = Self::is_cable_plugged();
            if plugged && capacity >= target && self.last_flip.elapsed() >= TOGGLE_COOLDOWN {
                if sw.apply_stop() {
                    self.paused = true;
                    self.last_flip = Instant::now();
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

    pub fn restore(&mut self) {
        let extra = self.active_switch.as_ref().map(|sw| sw.primary_path());
        if clear_all_latched_suspends(extra) && self.paused {
            log!("[BATTERY] Daemon restore -> Resumed charging");
        }
        self.paused = false;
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

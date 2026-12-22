use crate::core::detector::get_app_config;
use serde::Serialize;
use std::collections::BTreeSet;
use std::fs;
use std::os::unix::fs::PermissionsExt;
use std::path::Path;
use std::process::Command;
use std::thread;
use std::time::{Duration, Instant};

const ENABLED_FLAG: &str = "/data/adb/.config/lumina/charge_limit_enabled";
const TARGET_FILE: &str = "/data/adb/.config/lumina/charge_limit_target";
const SWITCH_FILE: &str = "/data/adb/.config/lumina/charge_switch";
const RESTORE_STATE_FILE: &str = "/data/adb/.config/lumina/charge_restore_state";
const RUNTIME_STATE_FILE: &str = "/data/adb/.config/lumina/charge_runtime_state";
const CALIBRATE_CMD_FILE: &str = "/data/adb/.config/lumina/charge_calibrate_cmd";
const CALIBRATE_STATUS_FILE: &str = "/data/adb/.config/lumina/charge_calibrate.json";
const AVAILABLE_NODES_FILE: &str = "/data/adb/.config/lumina/charge_nodes.json";
const CHARGE_HOLD_ENABLED_FILE: &str = "/data/adb/.config/lumina/charge_hold_enabled";
const CHARGE_HOLD_RUNTIME_FILE: &str = "/data/adb/.config/lumina/charge_hold_runtime_state";
const FAST_CHARGE_ENABLED_FILE: &str = "/data/adb/.config/lumina/fast_charge_enabled";
const FAST_CHARGE_TEMP_LIMIT_ENABLED_FILE: &str =
    "/data/adb/.config/lumina/fast_charge_temp_limit_enabled";
const FAST_CHARGE_TEMP_MAX_FILE: &str = "/data/adb/.config/lumina/fast_charge_temp_max";
const FAST_CHARGE_TEMP_RESUME_FILE: &str = "/data/adb/.config/lumina/fast_charge_temp_resume";
const FAST_CHARGE_RUNTIME_FILE: &str = "/data/adb/.config/lumina/fast_charge_runtime_state";
const FAST_CHARGE_RESTORE_FILE: &str = "/data/adb/.config/lumina/fast_charge_restore_services";

const FC_TEMP_MAX_MIN: i32 = 38;
const FC_TEMP_MAX_MAX: i32 = 50;
const FC_TEMP_MAX_DEFAULT: i32 = 45;
const FC_TEMP_RESUME_MIN: i32 = 32;
const FC_TEMP_RESUME_DEFAULT: i32 = 40;
const FC_TEMP_MIN_GAP: i32 = 2;

const FAST_CHARGE_THERMAL_SERVICES: &[&str] = &[
    "mi_thermald",
    "vendor.thermal-hal",
    "thermal-engine",
    "vendor.thermal-engine",
    "thermald",
];
const FAST_CHARGE_LIMIT_NODES: &[&str] = &[
    "/sys/class/power_supply/battery/charge_control_limit",
];
const FAST_CHARGE_CURRENT_NODES: &[&str] = &[
    "/sys/class/power_supply/battery/constant_charge_current",
    "/sys/class/power_supply/mtk-master-charger/constant_charge_current_max",
];

const CHECK_INTERVAL: Duration = Duration::from_secs(3);
const CALIBRATE_TICK: Duration = Duration::from_secs(1);
const TOGGLE_COOLDOWN: Duration = Duration::from_secs(6);
const SETTLE_WINDOW: Duration = Duration::from_secs(15);
const STABLE_REASSERT_RESET: Duration = Duration::from_secs(30);
const RISE_GRACE: Duration = Duration::from_secs(45);
const UNPLUG_DEBOUNCE_TICKS: u8 = 3;
const HYSTERESIS_DROP: u32 = 5;
const CHARGE_HOLD_FLOOR_PCT: u32 = 20;
const CHARGE_HOLD_HYSTERESIS_DROP: u32 = 2;
const MAX_REASSERTS: u8 = 1;
const EXHAUSTED_RETRY_DELAY: Duration = Duration::from_secs(20);

const PRECHECK_MIN_SAMPLES: usize = 3;
const PRECHECK_MAX_SAMPLES: usize = 5;
const PRECHECK_MAX_WAIT_TICKS: u8 = 7;
const MIN_BASELINE_MA: i32 = 300;
const PASS_THRESHOLD_MA: i32 = 100;
const TREND_PLATEAU_FLOOR_MA: i32 = 350;
const PASS_STREAK_TARGET: u8 = 2;
const TREND_CHECK_SEC: u64 = 6;
const MAX_TEST_SEC: u64 = 15;
const RECOVERY_MIN_SEC: u64 = 2;
const RECOVERY_MAX_SEC: u64 = 5;

#[derive(Clone, Copy)]
enum SwitchMode {
    Static(&'static str, &'static str),
    DynamicZero,
}

const CHARGE_SWITCH_CANDIDATES: &[(&str, SwitchMode, &str, &str)] = &[
    (
        "/sys/class/power_supply/battery/constant_charge_current",
        SwitchMode::DynamicZero,
        "Constant Charge Current",
        "bypass",
    ),
    (
        "/proc/mtk_battery_cmd/current_cmd",
        SwitchMode::Static("0 1", "0 0"),
        "MTK Current Cmd",
        "bypass",
    ),
    (
        "/sys/class/power_supply/mtk-master-charger/constant_charge_current_max",
        SwitchMode::DynamicZero,
        "MTK Master FCC",
        "bypass",
    ),
    (
        "/sys/devices/platform/charger/bypass_charger",
        SwitchMode::Static("1", "0"),
        "Bypass Charger",
        "bypass",
    ),
    (
        "/sys/class/power_supply/battery/input_suspend",
        SwitchMode::Static("1", "0"),
        "Input Suspend",
        "cut",
    ),
    (
        "/sys/class/qcom-battery/input_suspend",
        SwitchMode::Static("1", "0"),
        "Qcom Input Suspend",
        "cut",
    ),
    (
        "/proc/mtk_battery_cmd/en_power_path",
        SwitchMode::Static("0", "1"),
        "MTK Power Path",
        "cut",
    ),
    (
        "/sys/class/power_supply/battery/charging_enabled",
        SwitchMode::Static("0", "1"),
        "Charging Enabled",
        "cut",
    ),
    (
        "/sys/class/power_supply/battery/charge_enabled",
        SwitchMode::Static("0", "1"),
        "Charge Enabled",
        "cut",
    ),
    (
        "/sys/class/qcom-battery/charging_enabled",
        SwitchMode::Static("0", "1"),
        "Qcom Charging Enabled",
        "cut",
    ),
    (
        "/sys/class/power_supply/usb/input_suspend",
        SwitchMode::Static("1", "0"),
        "USB Input Suspend",
        "cut",
    ),
    (
        "/sys/class/power_supply/battery/battery_charging_enabled",
        SwitchMode::Static("0", "1"),
        "Battery Charging Enabled",
        "cut",
    ),
    (
        "/sys/class/power_supply/battery/mmi_charging_enable",
        SwitchMode::Static("0", "1"),
        "MMI Charging Enable",
        "cut",
    ),
    (
        "/sys/class/power_supply/battery/charge_disable",
        SwitchMode::Static("1", "0"),
        "Charge Disable",
        "cut",
    ),
    (
        "/sys/class/power_supply/mtk-master-charger/charging_enabled",
        SwitchMode::Static("0", "1"),
        "MTK Charging Enabled",
        "cut",
    ),
    (
        "/sys/devices/platform/charger/tran_aichg_disable_charger",
        SwitchMode::Static("1", "0"),
        "Transsion AI Charge Disable",
        "cut",
    ),
    (
        "/sys/class/power_supply/battery/disable",
        SwitchMode::Static("1", "0"),
        "Battery Disable",
        "cut",
    ),
    (
        "/sys/class/power_supply/battery/store_mode",
        SwitchMode::Static("1", "0"),
        "Store Mode",
        "cut",
    ),
];

#[derive(Serialize)]
struct AvailableNodeInfo {
    path: String,
    label: String,
    mode: String,
    stop_val: String,
    resume_val: String,
}

fn write_atomic_file(path: &str, content: &str) -> bool {
    if let Some(parent) = Path::new(path).parent() {
        if fs::create_dir_all(parent).is_err() {
            return false;
        }
    }
    let tmp = format!("{}.tmp", path);
    if fs::write(&tmp, content).is_err() {
        let _ = fs::remove_file(&tmp);
        return false;
    }
    let _ = fs::set_permissions(&tmp, fs::Permissions::from_mode(0o644));
    if fs::rename(&tmp, path).is_err() {
        let _ = fs::remove_file(&tmp);
        return false;
    }
    true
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
    let payload = format!("{}\n", desired);
    fs::write(p, payload).is_ok()
}

fn is_dynamic_current_node(path: &str) -> bool {
    path.ends_with("/constant_charge_current") || path.ends_with("/constant_charge_current_max")
}

fn switch_mode_tag(path: &str) -> &'static str {
    for &(cand_path, _, _, mode_tag) in CHARGE_SWITCH_CANDIDATES {
        if cand_path == path {
            return mode_tag;
        }
    }
    if is_dynamic_current_node(path) || path.contains("bypass") || path.ends_with("/current_cmd") {
        "bypass"
    } else {
        "cut"
    }
}

fn switch_default_label(path: &str) -> &'static str {
    for &(cand_path, _, label, _) in CHARGE_SWITCH_CANDIDATES {
        if cand_path == path {
            return label;
        }
    }
    if is_dynamic_current_node(path) {
        "Constant Charge Current"
    } else {
        "Charge Switch"
    }
}

fn format_dynamic_fcc_label(supply_name: &str) -> String {
    let cleaned = supply_name
        .split(':')
        .find(|part| part.contains('@'))
        .map(|part| part.split('@').next().unwrap_or(part))
        .unwrap_or(supply_name);
    if cleaned.is_empty() {
        "Charger FCC".to_string()
    } else {
        format!("{} FCC", cleaned.to_ascii_uppercase())
    }
}

fn discover_power_supply_fcc_nodes() -> Vec<(String, String)> {
    let Ok(entries) = fs::read_dir("/sys/class/power_supply") else {
        return Vec::new();
    };
    let mut found = Vec::new();
    for entry in entries.flatten() {
        let name = entry.file_name().to_string_lossy().to_string();
        if name == "battery" {
            continue;
        }
        let fcc_path = entry.path().join("constant_charge_current");
        if !fcc_path.exists() {
            continue;
        }
        let writable = fs::metadata(&fcc_path)
            .map(|m| m.permissions().mode() & 0o200 != 0)
            .unwrap_or(false);
        if !writable {
            continue;
        }
        let Some(path_str) = fcc_path.to_str() else {
            continue;
        };
        if CHARGE_SWITCH_CANDIDATES
            .iter()
            .any(|&(p, _, _, _)| p == path_str)
        {
            continue;
        }
        found.push((path_str.to_string(), format_dynamic_fcc_label(&name)));
    }
    found.sort_by(|a, b| a.0.cmp(&b.0));
    found
}

fn export_available_nodes() {
    let mut nodes = Vec::new();
    let dynamic_fcc = discover_power_supply_fcc_nodes();
    for &(path, mode, label, mode_tag) in CHARGE_SWITCH_CANDIDATES {
        if mode_tag != "bypass" || !Path::new(path).exists() {
            continue;
        }
        let (stop_val, resume_val) = match mode {
            SwitchMode::Static(s, r) => (s.to_string(), r.to_string()),
            SwitchMode::DynamicZero => ("0".to_string(), "auto".to_string()),
        };
        nodes.push(AvailableNodeInfo {
            path: path.to_string(),
            label: label.to_string(),
            mode: mode_tag.to_string(),
            stop_val,
            resume_val,
        });
    }
    for (path, label) in &dynamic_fcc {
        nodes.push(AvailableNodeInfo {
            path: path.clone(),
            label: label.clone(),
            mode: "bypass".to_string(),
            stop_val: "0".to_string(),
            resume_val: "auto".to_string(),
        });
    }
    for &(path, mode, label, mode_tag) in CHARGE_SWITCH_CANDIDATES {
        if mode_tag == "bypass" || !Path::new(path).exists() {
            continue;
        }
        let (stop_val, resume_val) = match mode {
            SwitchMode::Static(s, r) => (s.to_string(), r.to_string()),
            SwitchMode::DynamicZero => ("0".to_string(), "auto".to_string()),
        };
        nodes.push(AvailableNodeInfo {
            path: path.to_string(),
            label: label.to_string(),
            mode: mode_tag.to_string(),
            stop_val,
            resume_val,
        });
    }
    if let Ok(json) = serde_json::to_string(&nodes) {
        let _ = write_atomic_file(AVAILABLE_NODES_FILE, &format!("{}\n", json));
    }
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
    let _ = write_atomic_file(RESTORE_STATE_FILE, &format!("{}|{}\n", path, resume_val));
}

fn load_restore_state() -> Option<(String, String)> {
    let raw = fs::read_to_string(RESTORE_STATE_FILE).ok()?;
    parse_restore_state_line(&raw)
}

fn clear_restore_state() {
    let _ = fs::remove_file(RESTORE_STATE_FILE);
}

fn resolve_dynamic_resume(path: &str) -> Option<String> {
    let mut best: Option<u64> = None;
    let mut consider = |raw: &str| {
        if let Ok(v) = raw.trim().parse::<u64>() {
            if v > 0 {
                best = Some(best.map_or(v, |cur| cur.max(v)));
            }
        }
    };

    if path.ends_with("/constant_charge_current") {
        let max_path = format!("{}_max", path);
        if let Ok(raw) = fs::read_to_string(&max_path) {
            consider(&raw);
        }
        if let Some(parent) = Path::new(path).parent() {
            let sibling_max = parent.join("current_max");
            if let Ok(raw) = fs::read_to_string(&sibling_max) {
                consider(&raw);
            }
        }
    }
    if let Some((saved_path, saved_val)) = load_restore_state() {
        if saved_path == path {
            consider(&saved_val);
        }
    }
    if let Ok(raw) = fs::read_to_string(path) {
        consider(&raw);
    }

    best.map(|v| v.to_string())
}

fn infer_switch_values(path: &str) -> (&'static str, &'static str) {
    for &(cand_path, mode, _, _) in CHARGE_SWITCH_CANDIDATES {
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

fn normalize_current_ma(raw: i64, unit_div: i64) -> i32 {
    let div = if unit_div > 0 { unit_div } else { 1 };
    (raw / div) as i32
}

fn should_fail_trend_check(elapsed: u64, inflow: i32, baseline_ma: i32, saw_low_inflow: bool) -> bool {
    elapsed >= TREND_CHECK_SEC
        && !saw_low_inflow
        && inflow > (baseline_ma * 55 / 100)
        && inflow > TREND_PLATEAU_FLOOR_MA
}

fn read_current_ma_approx() -> Option<i32> {
    let raw = read_raw_current()?;
    let div = if raw.abs() > 20_000 { 1000 } else { 1 };
    Some((raw / div) as i32)
}

fn read_raw_current() -> Option<i64> {
    for path in [
        "/sys/class/power_supply/battery/current_now",
        "/sys/class/power_supply/bms/current_now",
    ] {
        if let Ok(raw) = fs::read_to_string(path) {
            if let Ok(val) = raw.trim().parse::<i64>() {
                return Some(val);
            }
        }
    }
    None
}

fn format_runtime_state(paused: bool, path: Option<&str>, mode: &str) -> String {
    format!(
        "{}|{}|{}\n",
        if paused { "1" } else { "0" },
        path.unwrap_or(""),
        mode
    )
}

fn format_charge_hold_state(state: &str, target: u32, pkg: Option<&str>) -> String {
    format!("{}|{}|{}\n", state, target, pkg.unwrap_or(""))
}

fn format_fast_charge_state(state: &str, stopped_services: usize) -> String {
    format!("{}|{}\n", state, stopped_services)
}

fn parse_fc_temp_thresholds(max_raw: Option<&str>, resume_raw: Option<&str>) -> (i32, i32) {
    let max_c = max_raw
        .and_then(|s| s.trim().parse::<i32>().ok())
        .unwrap_or(FC_TEMP_MAX_DEFAULT)
        .clamp(FC_TEMP_MAX_MIN, FC_TEMP_MAX_MAX);
    let resume_upper = (max_c - FC_TEMP_MIN_GAP).max(FC_TEMP_RESUME_MIN);
    let resume_c = resume_raw
        .and_then(|s| s.trim().parse::<i32>().ok())
        .unwrap_or(FC_TEMP_RESUME_DEFAULT)
        .clamp(FC_TEMP_RESUME_MIN, resume_upper);
    (max_c, resume_c)
}

fn next_fc_thermal_throttled(
    currently_throttled: bool,
    temp_c: Option<f32>,
    max_c: i32,
    resume_c: i32,
) -> bool {
    let Some(t) = temp_c else {
        return currently_throttled;
    };
    if currently_throttled {
        t > resume_c as f32
    } else {
        t >= max_c as f32
    }
}

fn compute_hold_lock_target(capacity: u32, limit_active: bool, limit_target: u32) -> u32 {
    let base = capacity.max(CHARGE_HOLD_FLOOR_PCT);
    if limit_active && limit_target >= CHARGE_HOLD_FLOOR_PCT {
        base.min(limit_target)
    } else {
        base
    }
}

fn is_charger_cooling_type(raw_type: &str) -> bool {
    let t = raw_type.trim().to_ascii_lowercase();
    t.contains("charger")
        || t.contains("chg")
        || t == "battery"
        || t.contains("batt")
        || t.contains("pump")
}

fn is_android_service_running(service: &str) -> bool {
    let prop = format!("init.svc.{}", service);
    Command::new("/system/bin/getprop")
        .arg(&prop)
        .output()
        .ok()
        .and_then(|out| String::from_utf8(out.stdout).ok())
        .map(|s| s.trim() == "running")
        .unwrap_or(false)
}

fn control_android_service(action: &str, service: &str) -> bool {
    let bin = format!("/system/bin/{}", action);
    Command::new(bin)
        .arg(service)
        .status()
        .map(|st| st.success())
        .unwrap_or(false)
}

fn save_stopped_services(services: &[String]) {
    if services.is_empty() {
        let _ = fs::remove_file(FAST_CHARGE_RESTORE_FILE);
    } else {
        let content = format!("{}\n", services.join("\n"));
        let _ = write_atomic_file(FAST_CHARGE_RESTORE_FILE, &content);
    }
}

fn restore_latched_fast_charge_services() {
    let Ok(raw) = fs::read_to_string(FAST_CHARGE_RESTORE_FILE) else {
        return;
    };
    for svc in raw.lines().map(str::trim).filter(|s| !s.is_empty()) {
        let _ = control_android_service("start", svc);
    }
    let _ = fs::remove_file(FAST_CHARGE_RESTORE_FILE);
}

fn probe_fast_charge_baselines() -> Vec<(String, u64)> {
    let mut out = Vec::new();
    for &path in FAST_CHARGE_CURRENT_NODES {
        if !Path::new(path).exists() {
            continue;
        }
        let mut best = fs::read_to_string(path)
            .ok()
            .and_then(|s| s.trim().parse::<u64>().ok())
            .unwrap_or(0);
        if path.ends_with("/constant_charge_current") {
            let max_path = format!("{}_max", path);
            if let Some(m) = fs::read_to_string(&max_path)
                .ok()
                .and_then(|s| s.trim().parse::<u64>().ok())
            {
                best = best.max(m);
            }
        }
        out.push((path.to_string(), best));
    }
    out
}

#[derive(Clone, PartialEq, Eq)]
struct ChargeSwitch {
    path: String,
    stop_val: String,
    resume_val: String,
    label: String,
    mode_tag: String,
    dynamic_resume: bool,
}

impl ChargeSwitch {
    fn new_static(path: &str, stop_val: &str, resume_val: &str, label: &str, mode_tag: &str) -> Self {
        Self {
            path: path.to_string(),
            stop_val: stop_val.to_string(),
            resume_val: resume_val.to_string(),
            label: label.to_string(),
            mode_tag: mode_tag.to_string(),
            dynamic_resume: false,
        }
    }

    fn new_dynamic(path: &str, label: &str, mode_tag: &str) -> Option<Self> {
        let resume_val = resolve_dynamic_resume(path)?;
        Some(Self {
            path: path.to_string(),
            stop_val: "0".to_string(),
            resume_val,
            label: label.to_string(),
            mode_tag: mode_tag.to_string(),
            dynamic_resume: true,
        })
    }

    fn find_by_path(target_path: &str) -> Option<Self> {
        if !Path::new(target_path).exists() {
            return None;
        }
        for &(path, mode, label, mode_tag) in CHARGE_SWITCH_CANDIDATES {
            if path == target_path {
                return match mode {
                    SwitchMode::Static(stop_val, resume_val) => {
                        Some(Self::new_static(path, stop_val, resume_val, label, mode_tag))
                    }
                    SwitchMode::DynamicZero => Self::new_dynamic(path, label, mode_tag),
                };
            }
        }
        let mode_tag = switch_mode_tag(target_path);
        if is_dynamic_current_node(target_path) {
            let dyn_label = Path::new(target_path)
                .parent()
                .and_then(|p| p.file_name())
                .and_then(|n| n.to_str())
                .filter(|&n| n != "battery")
                .map(format_dynamic_fcc_label)
                .unwrap_or_else(|| switch_default_label(target_path).to_string());
            Self::new_dynamic(target_path, &dyn_label, mode_tag)
        } else {
            let label = switch_default_label(target_path);
            let (stop_val, resume_val) = infer_switch_values(target_path);
            Some(Self::new_static(target_path, stop_val, resume_val, label, mode_tag))
        }
    }

    fn parse_switch_file() -> Option<Self> {
        let raw = fs::read_to_string(SWITCH_FILE).ok()?;
        let parts: Vec<&str> = raw.trim().split('|').collect();
        let path = parts.first()?.trim();
        if path.is_empty() || !Path::new(path).exists() {
            return None;
        }
        let label = parts
            .get(3)
            .map(|s| s.trim())
            .filter(|s| !s.is_empty())
            .unwrap_or_else(|| switch_default_label(path))
            .to_string();
        let mode_tag = switch_mode_tag(path).to_string();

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
                    label,
                    mode_tag,
                    dynamic_resume: true,
                });
            }
            return Self::new_dynamic(path, &label, &mode_tag);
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
            label,
            mode_tag,
            dynamic_resume: false,
        })
    }

    fn candidates(failed: &BTreeSet<String>) -> Vec<Self> {
        let mut out: Vec<Self> = Vec::new();
        if let Some(custom) = Self::parse_switch_file() {
            if !failed.contains(&custom.path) {
                out.push(custom);
            }
        }
        for &(path, mode, label, mode_tag) in CHARGE_SWITCH_CANDIDATES {
            if mode_tag != "bypass" || failed.contains(path) || !Path::new(path).exists() {
                continue;
            }
            if out.iter().any(|sw| sw.path == path) {
                continue;
            }
            match mode {
                SwitchMode::Static(stop_val, resume_val) => {
                    out.push(Self::new_static(path, stop_val, resume_val, label, mode_tag));
                }
                SwitchMode::DynamicZero => {
                    if let Some(sw) = Self::new_dynamic(path, label, mode_tag) {
                        out.push(sw);
                    }
                }
            }
        }
        for (path, label) in discover_power_supply_fcc_nodes() {
            if failed.contains(&path) || out.iter().any(|sw| sw.path == path) {
                continue;
            }
            if let Some(sw) = Self::new_dynamic(&path, &label, "bypass") {
                out.push(sw);
            }
        }
        for &(path, mode, label, mode_tag) in CHARGE_SWITCH_CANDIDATES {
            if mode_tag == "bypass" || failed.contains(path) || !Path::new(path).exists() {
                continue;
            }
            if out.iter().any(|sw| sw.path == path) {
                continue;
            }
            match mode {
                SwitchMode::Static(stop_val, resume_val) => {
                    out.push(Self::new_static(path, stop_val, resume_val, label, mode_tag));
                }
                SwitchMode::DynamicZero => {
                    if let Some(sw) = Self::new_dynamic(path, label, mode_tag) {
                        out.push(sw);
                    }
                }
            }
        }
        out
    }

    fn calibration_candidates() -> Vec<Self> {
        let mut out: Vec<Self> = Vec::new();
        for &(path, mode, label, mode_tag) in CHARGE_SWITCH_CANDIDATES {
            if mode_tag != "bypass" || !Path::new(path).exists() {
                continue;
            }
            if out.iter().any(|sw| sw.path == path) {
                continue;
            }
            match mode {
                SwitchMode::Static(stop_val, resume_val) => {
                    out.push(Self::new_static(path, stop_val, resume_val, label, mode_tag));
                }
                SwitchMode::DynamicZero => {
                    if let Some(sw) = Self::new_dynamic(path, label, mode_tag) {
                        out.push(sw);
                    }
                }
            }
        }
        for (path, label) in discover_power_supply_fcc_nodes() {
            if out.iter().any(|sw| sw.path == path) {
                continue;
            }
            if let Some(sw) = Self::new_dynamic(&path, &label, "bypass") {
                out.push(sw);
            }
        }
        for &(path, mode, label, mode_tag) in CHARGE_SWITCH_CANDIDATES {
            if mode_tag == "bypass" || !Path::new(path).exists() {
                continue;
            }
            if out.iter().any(|sw| sw.path == path) {
                continue;
            }
            match mode {
                SwitchMode::Static(stop_val, resume_val) => {
                    out.push(Self::new_static(path, stop_val, resume_val, label, mode_tag));
                }
                SwitchMode::DynamicZero => {
                    if let Some(sw) = Self::new_dynamic(path, label, mode_tag) {
                        out.push(sw);
                    }
                }
            }
        }
        out
    }

    fn to_switch_file_line(&self) -> String {
        if self.dynamic_resume {
            format!("{}|0|auto|{}\n", self.path, self.label)
        } else {
            format!(
                "{}|{}|{}|{}\n",
                self.path, self.stop_val, self.resume_val, self.label
            )
        }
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

    fn mode_tag(&self) -> &str {
        self.mode_tag.as_str()
    }
}

#[derive(Clone, Serialize)]
struct CalibResultItem {
    node: String,
    label: String,
    mode: String,
    outcome: String,
    reason: String,
    elapsed_sec: u64,
}

#[derive(Clone, Serialize)]
struct CalibWinner {
    node: String,
    label: String,
    mode: String,
}

#[derive(Serialize)]
struct CalibStatusSnapshot {
    state: String,
    phase: String,
    step: usize,
    total: usize,
    node: Option<String>,
    label: Option<String>,
    baseline_ma: i32,
    live_ma: i32,
    polarity: i32,
    elapsed_sec: u64,
    max_sec: u64,
    winner: Option<CalibWinner>,
    error: Option<String>,
    results: Vec<CalibResultItem>,
}

enum CalibPhase {
    Precheck {
        wait_ticks: u8,
        raw_samples: Vec<i64>,
    },
    Testing {
        idx: usize,
        started_at: Instant,
        pass_streak: u8,
        saw_low_inflow: bool,
        active: ChargeSwitch,
    },
    Recovering {
        next_idx: usize,
        started_at: Instant,
    },
}

struct CalibrationSession {
    candidates: Vec<ChargeSwitch>,
    single_target: bool,
    phase: CalibPhase,
    baseline_ma: i32,
    unit_div: i64,
    polarity: i32,
    unplugged_ticks: u8,
    results: Vec<CalibResultItem>,
}

impl CalibrationSession {
    fn write_snapshot(
        &self,
        state: &str,
        phase: &str,
        step: usize,
        node: Option<&str>,
        label: Option<&str>,
        live_ma: i32,
        elapsed_sec: u64,
        max_sec: u64,
        winner: Option<CalibWinner>,
        error: Option<&str>,
    ) {
        let snapshot = CalibStatusSnapshot {
            state: state.to_string(),
            phase: phase.to_string(),
            step,
            total: self.candidates.len(),
            node: node.map(|s| s.to_string()),
            label: label.map(|s| s.to_string()),
            baseline_ma: self.baseline_ma,
            live_ma: live_ma.max(0),
            polarity: self.polarity,
            elapsed_sec,
            max_sec,
            winner,
            error: error.map(|s| s.to_string()),
            results: self.results.clone(),
        };
        if let Ok(json) = serde_json::to_string(&snapshot) {
            let _ = write_atomic_file(CALIBRATE_STATUS_FILE, &format!("{}\n", json));
        }
    }

    fn inflow_ma(&self) -> Option<i32> {
        let raw = read_raw_current()?;
        let ma = normalize_current_ma(raw, self.unit_div);
        Some(ma.saturating_mul(self.polarity))
    }
}

fn write_terminal_calib_error(
    error: &str,
    results: Vec<CalibResultItem>,
    total: usize,
    baseline_ma: i32,
    polarity: i32,
) {
    let snapshot = CalibStatusSnapshot {
        state: "failed".to_string(),
        phase: "failed".to_string(),
        step: results.len(),
        total,
        node: None,
        label: None,
        baseline_ma,
        live_ma: 0,
        polarity,
        elapsed_sec: 0,
        max_sec: MAX_TEST_SEC,
        winner: None,
        error: Some(error.to_string()),
        results,
    };
    if let Ok(json) = serde_json::to_string(&snapshot) {
        let _ = write_atomic_file(CALIBRATE_STATUS_FILE, &format!("{}\n", json));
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
    for &(path, mode, label, mode_tag) in CHARGE_SWITCH_CANDIDATES {
        if let SwitchMode::Static(stop_val, resume_val) = mode {
            let sw = ChargeSwitch::new_static(path, stop_val, resume_val, label, mode_tag);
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
    exhausted_until: Option<Instant>,
    last_switch_raw: Option<String>,
    last_runtime_state: String,
    unplug_streak: u8,
    last_valid_target: u32,
    active_switch: Option<ChargeSwitch>,
    failed_switches: BTreeSet<String>,
    calibration: Option<CalibrationSession>,
    last_hold_enabled: bool,
    hold_session_armed: bool,
    hold_active: bool,
    hold_locked_target: Option<u32>,
    hold_pkg: Option<String>,
    last_hold_runtime_state: String,
    last_fc_enabled: bool,
    fc_active: bool,
    fc_thermal_throttled: bool,
    last_fc_runtime_state: String,
    fc_stopped_services: Vec<String>,
    fc_baseline_currents: Vec<(String, u64)>,
    last_check: Instant,
    last_cal_tick: Instant,
    last_flip: Instant,
}

impl BatteryController {
    pub fn new() -> Self {
        let now = Instant::now();
        let _ = clear_latched_switches(None);
        restore_latched_fast_charge_services();
        export_available_nodes();
        let initial_sw = ChargeSwitch::parse_switch_file();
        let initial_state = format_runtime_state(
            false,
            initial_sw.as_ref().map(|s| s.primary_path()),
            initial_sw.as_ref().map(|s| s.mode_tag()).unwrap_or("cut"),
        );
        let _ = write_atomic_file(RUNTIME_STATE_FILE, &initial_state);
        let initial_hold_state = format_charge_hold_state("off", 0, None);
        let _ = write_atomic_file(CHARGE_HOLD_RUNTIME_FILE, &initial_hold_state);
        let initial_fc_state = format_fast_charge_state("off", 0);
        let _ = write_atomic_file(FAST_CHARGE_RUNTIME_FILE, &initial_fc_state);
        Self {
            paused: false,
            paused_at_capacity: 0,
            settled_capacity: None,
            reassert_count: 0,
            last_enabled: false,
            dirty: true,
            exhausted_until: None,
            last_switch_raw: fs::read_to_string(SWITCH_FILE).ok(),
            last_runtime_state: initial_state,
            unplug_streak: 0,
            last_valid_target: 100,
            active_switch: initial_sw,
            failed_switches: BTreeSet::new(),
            calibration: None,
            last_hold_enabled: false,
            hold_session_armed: false,
            hold_active: false,
            hold_locked_target: None,
            hold_pkg: None,
            last_hold_runtime_state: initial_hold_state,
            last_fc_enabled: false,
            fc_active: false,
            fc_thermal_throttled: false,
            last_fc_runtime_state: initial_fc_state,
            fc_stopped_services: Vec::new(),
            fc_baseline_currents: probe_fast_charge_baselines(),
            last_check: now - CHECK_INTERVAL,
            last_cal_tick: now - CALIBRATE_TICK,
            last_flip: now - TOGGLE_COOLDOWN,
        }
    }

    pub fn mark_dirty(&mut self) {
        self.dirty = true;
    }

    pub fn next_wake_in(&self) -> Option<Duration> {
        if self.dirty || Path::new(CALIBRATE_CMD_FILE).exists() {
            return Some(Duration::ZERO);
        }
        if self.calibration.is_some() {
            return Some(CALIBRATE_TICK.saturating_sub(self.last_cal_tick.elapsed()));
        }
        if let Some(until) = self.exhausted_until {
            if self.last_enabled || self.hold_active {
                return Some(until.saturating_duration_since(Instant::now()));
            }
        }
        if (self.last_enabled && self.exhausted_until.is_none())
            || self.paused
            || self.last_hold_enabled
            || self.hold_session_armed
            || self.hold_active
            || self.last_fc_enabled
            || self.fc_active
        {
            Some(CHECK_INTERVAL.saturating_sub(self.last_check.elapsed()))
        } else {
            None
        }
    }

    fn sync_runtime_state_file(&mut self) {
        let fallback_sw = if self.active_switch.is_none() {
            ChargeSwitch::parse_switch_file()
        } else {
            None
        };
        let sw_ref = self.active_switch.as_ref().or(fallback_sw.as_ref());
        let payload = format_runtime_state(
            self.paused,
            sw_ref.map(|s| s.primary_path()),
            sw_ref.map(|s| s.mode_tag()).unwrap_or("cut"),
        );
        if payload != self.last_runtime_state {
            if write_atomic_file(RUNTIME_STATE_FILE, &payload) {
                self.last_runtime_state = payload;
            }
        }
    }

    fn sync_charge_hold_runtime_file(&mut self, state: &str, target: u32, pkg: Option<&str>) {
        let payload = format_charge_hold_state(state, target, pkg);
        if payload != self.last_hold_runtime_state {
            if write_atomic_file(CHARGE_HOLD_RUNTIME_FILE, &payload) {
                self.last_hold_runtime_state = payload;
            }
        }
    }

    fn poll_calibrate_command(&mut self) {
        let Ok(raw) = fs::read_to_string(CALIBRATE_CMD_FILE) else {
            return;
        };
        let _ = fs::remove_file(CALIBRATE_CMD_FILE);
        let trimmed = raw.trim();
        let lower = trimmed.to_ascii_lowercase();
        if lower == "start" {
            self.start_calibration(None);
        } else if lower == "cancel" || lower == "stop" {
            self.cancel_calibration("cancelled");
        } else if let Some(path) = trimmed
            .strip_prefix("test|")
            .or_else(|| trimmed.strip_prefix("TEST|"))
        {
            let clean = path.trim();
            if !clean.is_empty() {
                self.start_calibration(Some(clean.to_string()));
            }
        }
    }

    fn start_calibration(&mut self, single_node: Option<String>) {
        if self.calibration.is_some() {
            return;
        }
        export_available_nodes();
        self.deactivate_fast_charge("calibration", "paused");
        self.hold_active = false;
        self.hold_locked_target = None;
        self.hold_pkg = None;
        self.sync_charge_hold_runtime_file("paused", 0, None);
        if self.paused {
            let _ = clear_latched_switches(self.active_switch.as_ref());
            self.paused = false;
            self.settled_capacity = None;
            self.reassert_count = 0;
            self.sync_runtime_state_file();
        }

        if !Self::is_cable_plugged() {
            write_terminal_calib_error("UNPLUGGED", Vec::new(), 0, 0, -1);
            log!("[BATTERY] Calibration aborted: charger not connected");
            return;
        }
        if let Some(cap) = Self::read_capacity() {
            if cap >= 95 {
                write_terminal_calib_error("SOC_TOO_HIGH", Vec::new(), 0, 0, -1);
                log!("[BATTERY] Calibration aborted: battery {}% >= 95%", cap);
                return;
            }
        }

        let single_target = single_node.is_some();
        let candidates = match single_node {
            Some(path) => ChargeSwitch::find_by_path(&path).into_iter().collect(),
            None => ChargeSwitch::calibration_candidates(),
        };
        if candidates.is_empty() {
            write_terminal_calib_error("NO_CANDIDATES", Vec::new(), 0, 0, -1);
            log!("[BATTERY] Calibration aborted: no candidate nodes found");
            return;
        }

        let session = CalibrationSession {
            candidates,
            single_target,
            phase: CalibPhase::Precheck {
                wait_ticks: 0,
                raw_samples: Vec::with_capacity(PRECHECK_MAX_SAMPLES),
            },
            baseline_ma: 0,
            unit_div: 1000,
            polarity: -1,
            unplugged_ticks: 0,
            results: Vec::new(),
        };
        session.write_snapshot(
            "precheck",
            "sampling_baseline",
            0,
            None,
            None,
            0,
            0,
            PRECHECK_MAX_SAMPLES as u64,
            None,
            None,
        );
        log!(
            "[BATTERY] Calibration started ({} candidate node(s), single={})",
            session.candidates.len(),
            session.single_target
        );
        self.calibration = Some(session);
        self.last_cal_tick = Instant::now() - CALIBRATE_TICK;
        self.dirty = true;
    }

    fn cancel_calibration(&mut self, reason: &str) {
        let Some(cal) = self.calibration.take() else {
            return;
        };
        if let CalibPhase::Testing { ref active, .. } = cal.phase {
            let _ = active.apply_resume();
        }
        let _ = clear_latched_switches(self.active_switch.as_ref());
        cal.write_snapshot(
            "cancelled",
            "cancelled",
            cal.results.len(),
            None,
            None,
            0,
            0,
            MAX_TEST_SEC,
            None,
            Some(reason),
        );
        log!("[BATTERY] Calibration cancelled ({})", reason);
        self.dirty = true;
    }

    fn begin_next_candidate(cal: &mut CalibrationSession, mut idx: usize) -> bool {
        while idx < cal.candidates.len() {
            let sw = cal.candidates[idx].clone();
            let applied = sw.apply_stop() && sw.is_stopped_on_disk();
            if !applied {
                let _ = sw.apply_resume();
                cal.results.push(CalibResultItem {
                    node: sw.path.clone(),
                    label: sw.label.clone(),
                    mode: sw.mode_tag.clone(),
                    outcome: "failed".to_string(),
                    reason: "write_rejected".to_string(),
                    elapsed_sec: 0,
                });
                log!(
                    "[BATTERY] Calibrate skip {} (write_rejected)",
                    sw.primary_path()
                );
                idx += 1;
                continue;
            }
            let live = cal.inflow_ma().unwrap_or(cal.baseline_ma).max(0);
            cal.write_snapshot(
                "testing",
                "fast_fail",
                idx + 1,
                Some(sw.primary_path()),
                Some(sw.label.as_str()),
                live,
                0,
                MAX_TEST_SEC,
                None,
                None,
            );
            log!(
                "[BATTERY] Calibrate testing {}/{}: {}",
                idx + 1,
                cal.candidates.len(),
                sw.primary_path()
            );
            cal.phase = CalibPhase::Testing {
                idx,
                started_at: Instant::now(),
                pass_streak: 0,
                saw_low_inflow: false,
                active: sw,
            };
            return true;
        }
        false
    }

    fn tick_calibration(&mut self) {
        let Some(mut cal) = self.calibration.take() else {
            return;
        };

        if Self::is_usb_physically_absent() {
            cal.unplugged_ticks = cal.unplugged_ticks.saturating_add(1);
            if cal.unplugged_ticks >= 2 {
                if let CalibPhase::Testing { ref active, .. } = cal.phase {
                    let _ = active.apply_resume();
                }
                let _ = clear_latched_switches(None);
                write_terminal_calib_error(
                    "UNPLUGGED_MID_TEST",
                    cal.results,
                    cal.candidates.len(),
                    cal.baseline_ma,
                    cal.polarity,
                );
                log!("[BATTERY] Calibration aborted: cable unplugged mid-test");
                self.dirty = true;
                return;
            }
        } else {
            cal.unplugged_ticks = 0;
        }

        let phase = std::mem::replace(
            &mut cal.phase,
            CalibPhase::Recovering {
                next_idx: cal.candidates.len(),
                started_at: Instant::now(),
            },
        );

        match phase {
            CalibPhase::Precheck {
                mut wait_ticks,
                mut raw_samples,
            } => {
                if let Some(cap) = Self::read_capacity() {
                    if cap >= 95 {
                        write_terminal_calib_error(
                            "SOC_TOO_HIGH",
                            cal.results,
                            cal.candidates.len(),
                            0,
                            -1,
                        );
                        self.dirty = true;
                        return;
                    }
                }
                let charging = fs::read_to_string("/sys/class/power_supply/battery/status")
                    .map(|s| s.trim().eq_ignore_ascii_case("Charging"))
                    .unwrap_or(false);
                if let Some(raw) = read_raw_current() {
                    let tentative_div = if raw.abs() > 20_000 { 1000 } else { 1 };
                    let tentative_ma = (raw.abs() / tentative_div) as i32;
                    if charging && tentative_ma >= MIN_BASELINE_MA {
                        raw_samples.push(raw);
                    } else {
                        wait_ticks = wait_ticks.saturating_add(1);
                    }
                    cal.write_snapshot(
                        "precheck",
                        "sampling_baseline",
                        0,
                        None,
                        None,
                        tentative_ma.max(0),
                        raw_samples.len() as u64,
                        PRECHECK_MAX_SAMPLES as u64,
                        None,
                        None,
                    );
                } else {
                    wait_ticks = wait_ticks.saturating_add(1);
                }

                let ready = if raw_samples.len() >= PRECHECK_MIN_SAMPLES {
                    let max_abs = raw_samples.iter().map(|v| v.abs()).max().unwrap_or(0);
                    let unit_div = if max_abs > 20_000 { 1000 } else { 1 };
                    let last_ma = (raw_samples[raw_samples.len() - 1].abs() / unit_div) as i32;
                    let prev_ma = (raw_samples[raw_samples.len() - 2].abs() / unit_div) as i32;
                    let stable = (last_ma - prev_ma).abs() <= (last_ma / 5).max(120);
                    stable || raw_samples.len() >= PRECHECK_MAX_SAMPLES
                } else {
                    false
                };

                if ready {
                    let max_abs = raw_samples.iter().map(|v| v.abs()).max().unwrap_or(0);
                    cal.unit_div = if max_abs > 20_000 { 1000 } else { 1 };
                    let tail = &raw_samples[raw_samples.len() - 2..];
                    let avg_raw = (tail[0] + tail[1]) / 2;
                    cal.polarity = if avg_raw < 0 { -1 } else { 1 };
                    cal.baseline_ma = normalize_current_ma(avg_raw, cal.unit_div)
                        .saturating_mul(cal.polarity)
                        .max(0);

                    if cal.baseline_ma < MIN_BASELINE_MA {
                        write_terminal_calib_error(
                            "LOW_BASELINE_CURRENT",
                            cal.results,
                            cal.candidates.len(),
                            cal.baseline_ma,
                            cal.polarity,
                        );
                        log!(
                            "[BATTERY] Calibration aborted: baseline {} mA < {} mA",
                            cal.baseline_ma,
                            MIN_BASELINE_MA
                        );
                        self.dirty = true;
                        return;
                    }

                    log!(
                        "[BATTERY] Calibration baseline={} mA (polarity={}, div={}, samples={})",
                        cal.baseline_ma,
                        cal.polarity,
                        cal.unit_div,
                        raw_samples.len()
                    );
                    if Self::begin_next_candidate(&mut cal, 0) {
                        self.calibration = Some(cal);
                    } else {
                        write_terminal_calib_error(
                            "NO_EFFECTIVE_SWITCH",
                            cal.results,
                            cal.candidates.len(),
                            cal.baseline_ma,
                            cal.polarity,
                        );
                        self.dirty = true;
                    }
                    return;
                }

                if wait_ticks >= PRECHECK_MAX_WAIT_TICKS {
                    let err = if charging {
                        "LOW_BASELINE_CURRENT"
                    } else {
                        "NOT_CHARGING"
                    };
                    write_terminal_calib_error(
                        err,
                        cal.results,
                        cal.candidates.len(),
                        0,
                        cal.polarity,
                    );
                    log!("[BATTERY] Calibration precheck failed ({})", err);
                    self.dirty = true;
                    return;
                }

                cal.phase = CalibPhase::Precheck {
                    wait_ticks,
                    raw_samples,
                };
                self.calibration = Some(cal);
            }

            CalibPhase::Testing {
                idx,
                started_at,
                mut pass_streak,
                mut saw_low_inflow,
                active,
            } => {
                let elapsed = started_at.elapsed().as_secs();
                let inflow = cal.inflow_ma().unwrap_or(cal.baseline_ma);

                if !active.is_stopped_on_disk() {
                    let _ = active.apply_resume();
                    cal.results.push(CalibResultItem {
                        node: active.path.clone(),
                        label: active.label.clone(),
                        mode: active.mode_tag.clone(),
                        outcome: "failed".to_string(),
                        reason: "kernel_reverted".to_string(),
                        elapsed_sec: elapsed,
                    });
                    log!(
                        "[BATTERY] Calibrate {} failed: kernel_reverted at {}s",
                        active.primary_path(),
                        elapsed
                    );
                    Self::enter_recovery_or_finish(self, cal, idx + 1, inflow);
                    return;
                }

                if inflow <= PASS_THRESHOLD_MA {
                    saw_low_inflow = true;
                    pass_streak = pass_streak.saturating_add(1);
                } else {
                    pass_streak = 0;
                }

                if pass_streak >= PASS_STREAK_TARGET {
                    let _ = active.apply_resume();
                    if !cal.single_target || !Path::new(SWITCH_FILE).exists() {
                        let switch_line = active.to_switch_file_line();
                        let _ = write_atomic_file(SWITCH_FILE, &switch_line);
                        self.last_switch_raw = Some(switch_line);
                        self.active_switch = Some(active.clone());
                        self.failed_switches.clear();
                        self.exhausted_until = None;
                        self.last_flip = Instant::now() - TOGGLE_COOLDOWN;
                        self.sync_runtime_state_file();
                    }

                    cal.results.push(CalibResultItem {
                        node: active.path.clone(),
                        label: active.label.clone(),
                        mode: active.mode_tag.clone(),
                        outcome: "passed".to_string(),
                        reason: "current_stopped".to_string(),
                        elapsed_sec: elapsed,
                    });
                    let winner = CalibWinner {
                        node: active.path.clone(),
                        label: active.label.clone(),
                        mode: active.mode_tag.clone(),
                    };
                    cal.write_snapshot(
                        "done",
                        "done",
                        idx + 1,
                        Some(active.primary_path()),
                        Some(active.label.as_str()),
                        inflow.max(0),
                        elapsed,
                        MAX_TEST_SEC,
                        Some(winner),
                        None,
                    );
                    log!(
                        "[BATTERY] Calibration winner: {} ({}) in {}s (live={} mA)",
                        active.primary_path(),
                        active.mode_tag(),
                        elapsed,
                        inflow.max(0)
                    );
                    self.dirty = true;
                    return;
                }

                if should_fail_trend_check(elapsed, inflow, cal.baseline_ma, saw_low_inflow) {
                    let _ = active.apply_resume();
                    cal.results.push(CalibResultItem {
                        node: active.path.clone(),
                        label: active.label.clone(),
                        mode: active.mode_tag.clone(),
                        outcome: "failed".to_string(),
                        reason: "no_current_drop".to_string(),
                        elapsed_sec: elapsed,
                    });
                    log!(
                        "[BATTERY] Calibrate {} failed: no_current_drop at {}s ({} mA)",
                        active.primary_path(),
                        elapsed,
                        inflow
                    );
                    Self::enter_recovery_or_finish(self, cal, idx + 1, inflow);
                    return;
                }

                if elapsed >= MAX_TEST_SEC {
                    let _ = active.apply_resume();
                    cal.results.push(CalibResultItem {
                        node: active.path.clone(),
                        label: active.label.clone(),
                        mode: active.mode_tag.clone(),
                        outcome: "failed".to_string(),
                        reason: "timeout_leak".to_string(),
                        elapsed_sec: elapsed,
                    });
                    log!(
                        "[BATTERY] Calibrate {} failed: timeout_leak at {}s ({} mA)",
                        active.primary_path(),
                        elapsed,
                        inflow
                    );
                    Self::enter_recovery_or_finish(self, cal, idx + 1, inflow);
                    return;
                }

                let sub_phase = if elapsed < 3 {
                    "fast_fail"
                } else if elapsed < TREND_CHECK_SEC {
                    "trend_check"
                } else {
                    "settling"
                };
                cal.write_snapshot(
                    "testing",
                    sub_phase,
                    idx + 1,
                    Some(active.primary_path()),
                    Some(active.label.as_str()),
                    inflow.max(0),
                    elapsed,
                    MAX_TEST_SEC,
                    None,
                    None,
                );
                cal.phase = CalibPhase::Testing {
                    idx,
                    started_at,
                    pass_streak,
                    saw_low_inflow,
                    active,
                };
                self.calibration = Some(cal);
            }

            CalibPhase::Recovering {
                next_idx,
                started_at,
            } => {
                let elapsed = started_at.elapsed().as_secs();
                let inflow = cal.inflow_ma().unwrap_or(0);
                let recovered = elapsed >= RECOVERY_MIN_SEC
                    && (inflow >= (cal.baseline_ma * 60 / 100) || elapsed >= RECOVERY_MAX_SEC);

                if recovered {
                    if Self::begin_next_candidate(&mut cal, next_idx) {
                        self.calibration = Some(cal);
                    } else {
                        write_terminal_calib_error(
                            "NO_EFFECTIVE_SWITCH",
                            cal.results,
                            cal.candidates.len(),
                            cal.baseline_ma,
                            cal.polarity,
                        );
                        log!("[BATTERY] Calibration failed: no effective switch found");
                        self.dirty = true;
                    }
                } else {
                    cal.write_snapshot(
                        "recovering",
                        "recovering",
                        next_idx,
                        None,
                        None,
                        inflow.max(0),
                        elapsed,
                        RECOVERY_MAX_SEC,
                        None,
                        None,
                    );
                    cal.phase = CalibPhase::Recovering {
                        next_idx,
                        started_at,
                    };
                    self.calibration = Some(cal);
                }
            }
        }
    }

    fn enter_recovery_or_finish(
        &mut self,
        mut cal: CalibrationSession,
        next_idx: usize,
        inflow: i32,
    ) {
        if next_idx >= cal.candidates.len() {
            write_terminal_calib_error(
                "NO_EFFECTIVE_SWITCH",
                cal.results,
                cal.candidates.len(),
                cal.baseline_ma,
                cal.polarity,
            );
            log!("[BATTERY] Calibration failed: no effective switch found");
            self.dirty = true;
            return;
        }
        cal.write_snapshot(
            "recovering",
            "recovering",
            next_idx,
            None,
            None,
            inflow.max(0),
            0,
            RECOVERY_MAX_SEC,
            None,
            None,
        );
        cal.phase = CalibPhase::Recovering {
            next_idx,
            started_at: Instant::now(),
        };
        self.calibration = Some(cal);
    }

    fn try_stop_with_fallback(&mut self, capacity: u32, target: u32) -> bool {
        let candidates = ChargeSwitch::candidates(&self.failed_switches);
        for sw in candidates {
            if !sw.apply_stop() {
                self.failed_switches.insert(sw.primary_path().to_string());
                continue;
            }
            if sw.is_stopped_on_disk() {
                let cur_ma = read_current_ma_approx().unwrap_or(0);
                let tag = if self.hold_active { "ChargeHold" } else { "Limit" };
                log!(
                    "[BATTERY] Paused [{}] cap={}% target={}% cur={}mA mode={} via {}={}",
                    tag,
                    capacity,
                    target,
                    cur_ma,
                    sw.mode_tag(),
                    sw.primary_path(),
                    sw.stop_val()
                );
                self.active_switch = Some(sw);
                self.paused = true;
                self.paused_at_capacity = capacity;
                self.settled_capacity = None;
                self.reassert_count = 0;
                self.exhausted_until = None;
                self.last_flip = Instant::now();
                self.sync_runtime_state_file();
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

        if self.exhausted_until.is_none() {
            self.exhausted_until = Some(Instant::now() + EXHAUSTED_RETRY_DELAY);
            log!(
                "[BATTERY] No effective charge switch found; retrying in {}s",
                EXHAUSTED_RETRY_DELAY.as_secs()
            );
        }
        self.sync_runtime_state_file();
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
        self.sync_runtime_state_file();
        self.try_stop_with_fallback(capacity, target);
    }

    fn sync_fast_charge_runtime_file(&mut self, state: &str) {
        let payload = format_fast_charge_state(state, self.fc_stopped_services.len());
        if payload != self.last_fc_runtime_state {
            if write_atomic_file(FAST_CHARGE_RUNTIME_FILE, &payload) {
                self.last_fc_runtime_state = payload;
            }
        }
    }

    fn refresh_fast_charge_baselines(&mut self) {
        for (path, best) in &mut self.fc_baseline_currents {
            if let Ok(raw) = fs::read_to_string(path.as_str()) {
                if let Ok(val) = raw.trim().parse::<u64>() {
                    if val > *best {
                        *best = val;
                    }
                }
            }
        }
    }

    fn stop_running_thermal_services(&mut self) {
        let mut changed = false;
        for &svc in FAST_CHARGE_THERMAL_SERVICES {
            if is_android_service_running(svc) {
                if control_android_service("stop", svc) {
                    if !self.fc_stopped_services.iter().any(|s| s == svc) {
                        self.fc_stopped_services.push(svc.to_string());
                        changed = true;
                    }
                }
            }
        }
        if changed {
            save_stopped_services(&self.fc_stopped_services);
        }
    }

    fn apply_fast_charge_nodes(&self) {
        for &path in FAST_CHARGE_LIMIT_NODES {
            let _ = write_node_if_changed(path, "0");
        }
        if let Ok(entries) = fs::read_dir("/sys/class/thermal") {
            for entry in entries.flatten() {
                let path = entry.path();
                let name = entry.file_name();
                if !name.to_string_lossy().starts_with("cooling_device") {
                    continue;
                }
                let Ok(ctype) = fs::read_to_string(path.join("type")) else {
                    continue;
                };
                if is_charger_cooling_type(&ctype) {
                    let cur_state = path.join("cur_state");
                    if let Some(p) = cur_state.to_str() {
                        let _ = write_node_if_changed(p, "0");
                    }
                }
            }
        }
        for (path, ceiling) in &self.fc_baseline_currents {
            if *ceiling == 0 {
                continue;
            }
            let current_val = fs::read_to_string(path.as_str())
                .ok()
                .and_then(|s| s.trim().parse::<u64>().ok())
                .unwrap_or(0);
            if current_val < *ceiling {
                let desired = ceiling.to_string();
                let _ = write_node_if_changed(path.as_str(), &desired);
            }
        }
    }

    fn deactivate_fast_charge(&mut self, reason: &str, runtime_state: &str) {
        let was_active = self.fc_active || !self.fc_stopped_services.is_empty();
        for svc in self.fc_stopped_services.drain(..) {
            let _ = control_android_service("start", &svc);
        }
        let _ = fs::remove_file(FAST_CHARGE_RESTORE_FILE);
        self.fc_active = false;
        self.sync_fast_charge_runtime_file(runtime_state);
        if was_active {
            log!("[BATTERY] Fast charge off ({})", reason);
        }
    }

    fn tick_fast_charge(&mut self) {
        let fc_enabled = fs::read_to_string(FAST_CHARGE_ENABLED_FILE)
            .map(|s| s.trim() == "1")
            .unwrap_or(false);
        self.last_fc_enabled = fc_enabled;

        if !self.paused {
            self.refresh_fast_charge_baselines();
        }

        if !fc_enabled {
            self.fc_thermal_throttled = false;
            if self.fc_active || !self.fc_stopped_services.is_empty() {
                self.deactivate_fast_charge("disabled", "off");
            } else {
                self.sync_fast_charge_runtime_file("off");
            }
            return;
        }

        if self.paused || self.hold_active || self.calibration.is_some() {
            self.fc_thermal_throttled = false;
            if self.fc_active || !self.fc_stopped_services.is_empty() {
                self.deactivate_fast_charge("charge_control_active", "paused");
            } else {
                self.sync_fast_charge_runtime_file("paused");
            }
            return;
        }

        let actively_charging = Self::is_cable_plugged() && Self::is_battery_charging();
        if !actively_charging {
            self.fc_thermal_throttled = false;
            if self.fc_active || !self.fc_stopped_services.is_empty() {
                self.deactivate_fast_charge("not_charging", "standby");
            } else {
                self.sync_fast_charge_runtime_file("standby");
            }
            return;
        }

        let temp_limit_enabled = fs::read_to_string(FAST_CHARGE_TEMP_LIMIT_ENABLED_FILE)
            .map(|s| s.trim() == "1")
            .unwrap_or(false);
        if temp_limit_enabled {
            let max_raw = fs::read_to_string(FAST_CHARGE_TEMP_MAX_FILE).ok();
            let resume_raw = fs::read_to_string(FAST_CHARGE_TEMP_RESUME_FILE).ok();
            let (max_c, resume_c) =
                parse_fc_temp_thresholds(max_raw.as_deref(), resume_raw.as_deref());
            let temp_c = crate::tweaks::thermal::read_battery_temp_c();
            let throttled =
                next_fc_thermal_throttled(self.fc_thermal_throttled, temp_c, max_c, resume_c);
            if throttled {
                let entering = !self.fc_thermal_throttled;
                self.fc_thermal_throttled = true;
                if entering || self.fc_active || !self.fc_stopped_services.is_empty() {
                    self.deactivate_fast_charge("thermal_limit", "cooling");
                    log!(
                        "[BATTERY] Fast charge cooling ({:.1}C >= {}C, resume <= {}C)",
                        temp_c.unwrap_or(max_c as f32),
                        max_c,
                        resume_c
                    );
                } else {
                    self.sync_fast_charge_runtime_file("cooling");
                }
                return;
            } else if self.fc_thermal_throttled {
                self.fc_thermal_throttled = false;
                log!(
                    "[BATTERY] Fast charge resumed ({:.1}C <= {}C)",
                    temp_c.unwrap_or(resume_c as f32),
                    resume_c
                );
            }
        } else {
            self.fc_thermal_throttled = false;
        }

        let was_active = self.fc_active;
        self.stop_running_thermal_services();
        self.apply_fast_charge_nodes();
        self.fc_active = true;
        self.sync_fast_charge_runtime_file("active");
        if !was_active {
            log!(
                "[BATTERY] Fast charge active (stopped_services={}, cur={}mA)",
                self.fc_stopped_services.len(),
                read_current_ma_approx().unwrap_or(0)
            );
        }
    }

    fn resolve_charge_hold_allowed(
        &mut self,
        active_game_pkg: Option<&str>,
        screen_awake: bool,
    ) -> (bool, bool) {
        let global_enabled = fs::read_to_string(CHARGE_HOLD_ENABLED_FILE)
            .map(|s| s.trim() == "1")
            .unwrap_or(false);
        self.last_hold_enabled = global_enabled;

        let Some(pkg) = active_game_pkg.filter(|p| !p.is_empty()) else {
            self.hold_session_armed = false;
            return (global_enabled, false);
        };
        if !screen_awake {
            self.hold_session_armed = false;
            return (global_enabled, false);
        }

        let per_app = get_app_config(pkg)
            .map(|cfg| cfg.charge_hold)
            .unwrap_or_else(|| "default".to_string());
        let allowed = match per_app.as_str() {
            "on" => true,
            "off" => false,
            _ => global_enabled,
        };
        self.hold_session_armed = allowed;
        (global_enabled, allowed)
    }

    pub fn tick(&mut self, active_game_pkg: Option<&str>, screen_awake: bool) {
        self.poll_calibrate_command();

        if self.calibration.is_some() {
            if self.dirty || self.last_cal_tick.elapsed() >= CALIBRATE_TICK {
                self.dirty = false;
                self.last_cal_tick = Instant::now();
                self.tick_calibration();
            }
            return;
        }

        let retry_due = self
            .exhausted_until
            .map(|until| Instant::now() >= until)
            .unwrap_or(false);
        let needs_periodic = (self.last_enabled && self.exhausted_until.is_none())
            || self.paused
            || self.last_hold_enabled
            || self.hold_session_armed
            || self.hold_active
            || self.last_fc_enabled
            || self.fc_active;
        if !self.dirty
            && !retry_due
            && (!needs_periodic || self.last_check.elapsed() < CHECK_INTERVAL)
        {
            return;
        }
        self.dirty = false;
        self.last_check = Instant::now();

        self.tick_charge_control(active_game_pkg, screen_awake);
        self.tick_fast_charge();
    }

    fn tick_charge_control(&mut self, active_game_pkg: Option<&str>, screen_awake: bool) {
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
            self.active_switch = ChargeSwitch::parse_switch_file();
            self.failed_switches.clear();
            self.exhausted_until = None;
            export_available_nodes();
            self.sync_runtime_state_file();
        }

        let limit_enabled = fs::read_to_string(ENABLED_FLAG)
            .map(|s| s.trim() == "1")
            .unwrap_or(false);
        if limit_enabled && !self.last_enabled {
            self.failed_switches.clear();
            self.exhausted_until = None;
        }
        self.last_enabled = limit_enabled;

        let parsed_target = fs::read_to_string(TARGET_FILE)
            .ok()
            .and_then(|s| s.trim().parse::<u32>().ok())
            .filter(|&v| (1..=100).contains(&v));

        let limit_target = match parsed_target {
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
        let limit_active = limit_enabled && limit_target < 100;

        let (hold_global_enabled, hold_session_allowed) =
            self.resolve_charge_hold_allowed(active_game_pkg, screen_awake);
        let plugged = Self::is_cable_plugged();
        let capacity = Self::read_capacity();

        if hold_session_allowed && plugged {
            if let Some(cap) = capacity {
                let pkg_changed = self.hold_pkg.as_deref() != active_game_pkg;
                if self.hold_locked_target.is_none() || pkg_changed {
                    let locked = compute_hold_lock_target(cap, limit_active, limit_target);
                    self.hold_locked_target = Some(locked);
                    self.hold_pkg = active_game_pkg.map(str::to_string);
                    self.failed_switches.clear();
                    self.exhausted_until = None;
                    log!(
                        "[BATTERY] ChargeHold locked target={}% for {} (cap={}%, floor={}%)",
                        locked,
                        active_game_pkg.unwrap_or("app"),
                        cap,
                        CHARGE_HOLD_FLOOR_PCT
                    );
                }
                let locked = self.hold_locked_target.unwrap_or(CHARGE_HOLD_FLOOR_PCT);
                self.hold_active = true;
                if cap < CHARGE_HOLD_FLOOR_PCT {
                    self.sync_charge_hold_runtime_file("floor", locked, active_game_pkg);
                } else {
                    self.sync_charge_hold_runtime_file("active", locked, active_game_pkg);
                }
            } else {
                self.hold_active = false;
                self.sync_charge_hold_runtime_file("standby", 0, active_game_pkg);
            }
        } else {
            if self.hold_active || self.hold_locked_target.is_some() {
                log!(
                    "[BATTERY] ChargeHold released (pkg={}, plugged={})",
                    self.hold_pkg.as_deref().unwrap_or("-"),
                    plugged
                );
                self.hold_active = false;
                self.hold_locked_target = None;
                self.hold_pkg = None;
            }
            let idle_state = if hold_global_enabled || hold_session_allowed {
                "standby"
            } else {
                "off"
            };
            self.sync_charge_hold_runtime_file(idle_state, 0, None);
        }

        let (effective_enabled, target, hysteresis, floor_pct) = if self.hold_active {
            (
                true,
                self.hold_locked_target.unwrap_or(CHARGE_HOLD_FLOOR_PCT),
                CHARGE_HOLD_HYSTERESIS_DROP,
                CHARGE_HOLD_FLOOR_PCT,
            )
        } else if limit_active {
            (true, limit_target, HYSTERESIS_DROP, 0)
        } else {
            (false, 100, HYSTERESIS_DROP, 0)
        };

        if !effective_enabled {
            self.unplug_streak = 0;
            self.reassert_count = 0;
            self.settled_capacity = None;
            self.failed_switches.clear();
            self.exhausted_until = None;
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
                        "[BATTERY] Charge control off -> Resumed charging ({})",
                        path_label
                    );
                }
            }
            self.sync_runtime_state_file();
            return;
        }

        if let Some(until) = self.exhausted_until {
            if Self::is_usb_physically_absent() || Instant::now() >= until {
                self.failed_switches.clear();
                self.exhausted_until = None;
            } else {
                return;
            }
        }

        let Some(capacity) = capacity else {
            return;
        };

        let resume_at = target.saturating_sub(hysteresis);

        if self.paused {
            let Some(sw) = self.active_switch.clone() else {
                self.paused = false;
                self.sync_runtime_state_file();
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
                        self.failed_switches.clear();
                        self.exhausted_until = None;
                        self.last_flip = Instant::now() - TOGGLE_COOLDOWN;
                        self.sync_runtime_state_file();
                        log!(
                            "[BATTERY] Charger unplugged -> Restored {}",
                            sw.primary_path()
                        );
                    }
                }
                return;
            }
            self.unplug_streak = 0;

            if floor_pct > 0 && capacity < floor_pct {
                if clear_latched_switches(Some(&sw)) {
                    self.paused = false;
                    self.settled_capacity = None;
                    self.reassert_count = 0;
                    self.last_flip = Instant::now();
                    self.sync_runtime_state_file();
                    log!(
                        "[BATTERY] Capacity {}% below {}% safety floor -> Resumed charging",
                        capacity,
                        floor_pct
                    );
                }
                return;
            }

            if capacity <= resume_at && self.last_flip.elapsed() >= TOGGLE_COOLDOWN {
                if clear_latched_switches(Some(&sw)) {
                    self.paused = false;
                    self.settled_capacity = None;
                    self.reassert_count = 0;
                    self.last_flip = Instant::now();
                    self.sync_runtime_state_file();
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

            if sw.is_stopped_on_disk() {
                if self.reassert_count > 0 && self.last_flip.elapsed() >= STABLE_REASSERT_RESET {
                    self.reassert_count = 0;
                }
            } else if sw.dynamic_resume {
                let observed = fs::read_to_string(sw.primary_path())
                    .map(|v| v.trim().to_string())
                    .unwrap_or_else(|_| "?".to_string());
                if sw.apply_stop() && sw.is_stopped_on_disk() {
                    let cur_ma = read_current_ma_approx().unwrap_or(0);
                    log!(
                        "[BATTERY] Re-asserted bypass {}={} (was {}, cap={}%, cur={}mA)",
                        sw.primary_path(),
                        sw.stop_val(),
                        observed,
                        capacity,
                        cur_ma
                    );
                } else {
                    self.failover_active_switch(capacity, target, "did not latch");
                }
            } else if self.last_flip.elapsed() >= TOGGLE_COOLDOWN {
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
            if !plugged && !self.failed_switches.is_empty() {
                self.failed_switches.clear();
            }
            if plugged
                && capacity >= target
                && capacity >= floor_pct
                && self.last_flip.elapsed() >= TOGGLE_COOLDOWN
            {
                self.try_stop_with_fallback(capacity, target);
            }
        }
    }

    pub fn restore(&mut self) {
        if self.calibration.is_some() {
            self.cancel_calibration("daemon_shutdown");
        }
        self.fc_thermal_throttled = false;
        self.deactivate_fast_charge("daemon_shutdown", "off");
        self.hold_active = false;
        self.hold_session_armed = false;
        self.hold_locked_target = None;
        self.hold_pkg = None;
        self.sync_charge_hold_runtime_file("off", 0, None);
        if clear_latched_switches(self.active_switch.as_ref()) && self.paused {
            log!("[BATTERY] Daemon restore -> Resumed charging");
        }
        self.paused = false;
        self.settled_capacity = None;
        self.reassert_count = 0;
        self.unplug_streak = 0;
        self.sync_runtime_state_file();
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

    fn is_battery_charging() -> bool {
        fs::read_to_string("/sys/class/power_supply/battery/status")
            .map(|s| s.trim().eq_ignore_ascii_case("Charging"))
            .unwrap_or(false)
    }

    fn is_usb_physically_absent() -> bool {
        !Self::is_cable_plugged()
    }
}

#[cfg(test)]
mod tests {
    use super::{
        compute_hold_lock_target, format_charge_hold_state, format_fast_charge_state,
        format_runtime_state, infer_switch_values, is_charger_cooling_type,
        is_dynamic_current_node, next_fc_thermal_throttled, normalize_current_ma,
        parse_fc_temp_thresholds, parse_restore_state_line, should_fail_trend_check,
        switch_mode_tag,
    };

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
        assert!(is_dynamic_current_node(
            "/sys/class/power_supply/mtk-master-charger/constant_charge_current_max"
        ));
        assert!(!is_dynamic_current_node(
            "/sys/class/power_supply/battery/input_suspend"
        ));
        assert_eq!(
            switch_mode_tag("/sys/class/power_supply/battery/constant_charge_current"),
            "bypass"
        );
        assert_eq!(
            switch_mode_tag("/proc/mtk_battery_cmd/current_cmd"),
            "bypass"
        );
        assert_eq!(
            switch_mode_tag("/proc/mtk_battery_cmd/en_power_path"),
            "cut"
        );
        assert_eq!(
            infer_switch_values("/proc/mtk_battery_cmd/current_cmd"),
            ("0 1", "0 0")
        );
        assert_eq!(
            infer_switch_values("/proc/mtk_battery_cmd/en_power_path"),
            ("0", "1")
        );
        assert_eq!(
            infer_switch_values("/sys/class/power_supply/battery/input_suspend"),
            ("1", "0")
        );
        assert_eq!(
            infer_switch_values("/sys/class/power_supply/battery/charging_enabled"),
            ("0", "1")
        );
    }

    #[test]
    fn charge_hold_target_and_state_formatting() {
        assert_eq!(compute_hold_lock_target(12, false, 100), 20);
        assert_eq!(compute_hold_lock_target(74, false, 100), 74);
        assert_eq!(compute_hold_lock_target(85, true, 80), 80);
        assert_eq!(compute_hold_lock_target(65, true, 80), 65);
        assert_eq!(
            format_charge_hold_state("active", 74, Some("com.mobile.legends")),
            "active|74|com.mobile.legends\n"
        );
        assert_eq!(format_charge_hold_state("off", 0, None), "off|0|\n");
    }

    #[test]
    fn normalizes_current_and_trend_check_plateau() {
        assert_eq!(normalize_current_ma(-1_950_000, 1000), -1950);
        assert_eq!(normalize_current_ma(-15_000, 1000), -15);
        assert_eq!(normalize_current_ma(1800, 1), 1800);
        assert!(!should_fail_trend_check(6, 285, 460, false));
        assert!(!should_fail_trend_check(6, 500, 750, true));
        assert!(should_fail_trend_check(6, 1800, 1900, false));
        assert_eq!(
            format_runtime_state(
                true,
                Some("/sys/class/power_supply/battery/constant_charge_current"),
                "bypass"
            ),
            "1|/sys/class/power_supply/battery/constant_charge_current|bypass\n"
        );
        assert_eq!(format_fast_charge_state("active", 2), "active|2\n");
        assert!(is_charger_cooling_type("charger-cooler"));
        assert!(is_charger_cooling_type("battery"));
        assert!(!is_charger_cooling_type("cpu-cluster0"));
    }

    #[test]
    fn fast_charge_temp_limit_thresholds_and_hysteresis() {
        assert_eq!(parse_fc_temp_thresholds(None, None), (45, 40));
        assert_eq!(parse_fc_temp_thresholds(Some("60"), Some("55")), (50, 48));
        assert_eq!(parse_fc_temp_thresholds(Some("30"), Some("37")), (38, 36));
        assert_eq!(parse_fc_temp_thresholds(Some("44"), Some("20")), (44, 32));
        assert_eq!(parse_fc_temp_thresholds(Some("bad"), Some("43")), (45, 43));

        assert!(!next_fc_thermal_throttled(false, Some(44.9), 45, 40));
        assert!(next_fc_thermal_throttled(false, Some(45.0), 45, 40));
        assert!(next_fc_thermal_throttled(true, Some(42.0), 45, 40));
        assert!(next_fc_thermal_throttled(true, Some(40.1), 45, 40));
        assert!(!next_fc_thermal_throttled(true, Some(40.0), 45, 40));
        assert!(next_fc_thermal_throttled(true, None, 45, 40));
        assert!(!next_fc_thermal_throttled(false, None, 45, 40));
    }
}

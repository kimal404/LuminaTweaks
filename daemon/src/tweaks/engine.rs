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

use crate::tweaks::soc::{self, SocProfile};
use std::collections::BTreeSet;
use std::fs;
use std::io::ErrorKind;
use std::os::unix::fs::PermissionsExt;
use std::path::Path;
use std::process::{Command, Stdio};
use std::sync::atomic::{AtomicBool, AtomicU8, Ordering};
use std::sync::mpsc::{self, RecvTimeoutError};
use std::sync::{Mutex, OnceLock};
use std::time::Duration;

const GLOBAL_CONFIG_PATH: &str = "/data/adb/.config/lumina/config.json";
const BASELINE_GOVERNOR_PATH: &str = "/data/adb/.config/lumina/baseline_governor";
const PROFILE_UNKNOWN: u8 = 0;
const PROFILE_BALANCE: u8 = 1;
const PROFILE_ECO: u8 = 2;
const PROFILE_PERFORMANCE: u8 = 3;
const PROFILE_FAS: u8 = 4;
static CURRENT_PROFILE: AtomicU8 = AtomicU8::new(PROFILE_UNKNOWN);
static CURRENT_LITE: AtomicBool = AtomicBool::new(false);
const BOOT_BACKUP_PATH: &str = "/data/adb/.config/lumina/boot_backup.json";
const ZRAM_OEM_DEFAULT_PATH: &str = "/data/adb/.config/lumina/zram_oem_default";
const PPM_MAX_PATH: &str = "/proc/ppm/policy/hard_userlimit_max_cpu_freq";
const PPM_MIN_PATH: &str = "/proc/ppm/policy/hard_userlimit_min_cpu_freq";
const PPM_USER_MAX_PATH: &str = "/proc/ppm/policy/userlimit_max_cpu_freq";
const PPM_USER_MIN_PATH: &str = "/proc/ppm/policy/userlimit_min_cpu_freq";
const UCLAMP_MAX_PATHS: &[&str] = &[
    "/dev/cpuctl/top-app/cpu.uclamp.max",
    "/dev/cpuctl/foreground/cpu.uclamp.max",
    "/dev/cpuctl/foreground_window/cpu.uclamp.max",
    "/dev/cpuctl/background/cpu.uclamp.max",
    "/dev/cpuctl/system-background/cpu.uclamp.max",
    "/sys/fs/cgroup/top-app/cpu.uclamp.max",
    "/sys/fs/cgroup/foreground/cpu.uclamp.max",
    "/sys/fs/cgroup/foreground_window/cpu.uclamp.max",
    "/sys/fs/cgroup/background/cpu.uclamp.max",
    "/sys/fs/cgroup/system-background/cpu.uclamp.max",
];
const UCLAMP_MIN_PATHS: &[&str] = &[
    "/dev/cpuctl/top-app/cpu.uclamp.min",
    "/dev/cpuctl/foreground/cpu.uclamp.min",
    "/dev/cpuctl/foreground_window/cpu.uclamp.min",
    "/sys/fs/cgroup/top-app/cpu.uclamp.min",
    "/sys/fs/cgroup/foreground/cpu.uclamp.min",
    "/sys/fs/cgroup/foreground_window/cpu.uclamp.min",
];

pub(crate) fn apply_tracked(target: &str, value: &str) -> bool {
    if !Path::new(target).exists() {
        return false;
    }
    profile_write(target, value)
}

pub(crate) fn apply_tracked_quiet(target: &str, value: &str) -> bool {
    if !Path::new(target).exists() {
        return false;
    }
    if read_string(target).as_deref() == Some(value) {
        return true;
    }
    crate::tweaks::state::write_tracked_quiet(target, value, false)
}

pub(crate) fn write_tracked_multi(target: &str, values: &[String]) -> usize {
    if !Path::new(target).exists() || values.is_empty() {
        return 0;
    }
    let mut applied = 0;
    for val in values {
        if crate::tweaks::state::write_tracked_quiet(target, val, false) {
            applied += 1;
        }
    }
    applied
}

pub(crate) fn write_sysfs_multi(target: &str, values: &[String]) -> usize {
    if !Path::new(target).exists() || values.is_empty() {
        return 0;
    }
    let mut applied = 0;
    for val in values {
        if write_sysfs_quiet(target, val, false) {
            applied += 1;
        }
    }
    applied
}

fn zero_like_current(current: &str) -> String {
    let trimmed = current.trim();
    if trimmed.is_empty() {
        return "0".to_string();
    }
    if trimmed.contains(':') {
        let pairs: Vec<String> = trimmed
            .split_whitespace()
            .filter_map(|tok| tok.split_once(':').map(|(k, _)| format!("{}:0", k)))
            .collect();
        if !pairs.is_empty() {
            return pairs.join(" ");
        }
    }
    if trimmed.contains(',') {
        let count = trimmed.split(',').filter(|s| !s.trim().is_empty()).count().max(1);
        return vec!["0"; count].join(",");
    }
    let count = trimmed.split_whitespace().count().max(1);
    vec!["0"; count].join(" ")
}

fn apply_migt_tuning() -> usize {
    let mut tuned = 0;

    let migt_param_dir = "/sys/module/migt/parameters";
    if Path::new(migt_param_dir).is_dir() {
        for (node, val) in [
            ("enable_pkg_monitor", "0"),
            ("glk_disable", "1"),
            ("glk_fbreak_enable", "0"),
            ("glk_freq_limit_start", "0"),
            ("glk_freq_limit_walt", "0"),
            ("mi_freq_enable", "0"),
            ("flw_enable", "0"),
            ("flw_freq_enable", "0"),
            ("ceiling_from_user", "0"),
            ("force_stask_to_big", "0"),
            ("force_reset_runtime", "0"),
            ("need_reset_runtime_everytime", "0"),
            ("gtask_override_schedboost", "0"),
        ] {
            let path = format!("{}/{}", migt_param_dir, node);
            if apply_tracked_quiet(&path, val) {
                tuned += 1;
            }
        }
        for node in ["migt_freq", "migt_ceiling_freq", "glk_maxfreq", "glk_minfreq"] {
            let path = format!("{}/{}", migt_param_dir, node);
            if let Some(cur) = read_string(&path) {
                let zeroed = zero_like_current(&cur);
                if apply_tracked_quiet(&path, &zeroed) {
                    tuned += 1;
                }
            }
        }
    }

    let proc_migt_dir = "/proc/sys/migt";
    if Path::new(proc_migt_dir).is_dir() {
        for (node, val) in [
            ("enable_pkg_monitor", "0"),
            ("force_stask_tob", "0"),
            ("boost_pid", "0"),
        ] {
            let path = format!("{}/{}", proc_migt_dir, node);
            if apply_tracked_quiet(&path, val) {
                tuned += 1;
            }
        }
    }

    for glk_dir in ["/proc/sys/migt/glk", "/proc/sys/glk"] {
        if !Path::new(glk_dir).is_dir() {
            continue;
        }
        for (node, val) in [("glk_disable", "1"), ("freq_break_enable", "0")] {
            let path = format!("{}/{}", glk_dir, node);
            if apply_tracked_quiet(&path, val) {
                tuned += 1;
            }
        }
        for node in ["game_minfreq_limit", "game_maxfreq_limit"] {
            let path = format!("{}/{}", glk_dir, node);
            if let Some(cur) = read_string(&path) {
                let zeroed = zero_like_current(&cur);
                if apply_tracked_quiet(&path, &zeroed) {
                    tuned += 1;
                }
            }
        }
    }

    if tuned > 0 {
        log!("[ENGINE] Tuned {} MIUI migt/glk node(s)", tuned);
    }
    tuned
}

pub fn get_zen_mode() -> String {
    match Command::new("settings")
        .args(["get", "global", "zen_mode"])
        .output()
    {
        Ok(o) => {
            let val = String::from_utf8_lossy(&o.stdout).trim().to_string();
            if !val.is_empty() && val.chars().all(|c| c.is_ascii_digit()) {
                val
            } else {
                "0".to_string()
            }
        }
        Err(_) => "0".to_string(),
    }
}

pub fn zen_to_dnd_arg(zen_mode: &str) -> &'static str {
    match zen_mode {
        "1" => "priority",
        "2" => "none",
        "3" => "alarms",
        _ => "off",
    }
}

pub fn set_dnd_mode(mode: &str) {
    let _ = Command::new("cmd")
        .args(["notification", "set_dnd", mode])
        .status();
}

struct WriteBlacklist {
    paths: BTreeSet<String>,
    path_values: BTreeSet<String>,
}

fn write_blacklist() -> &'static Mutex<WriteBlacklist> {
    static BLACKLIST: OnceLock<Mutex<WriteBlacklist>> = OnceLock::new();
    BLACKLIST.get_or_init(|| {
        Mutex::new(WriteBlacklist {
            paths: BTreeSet::new(),
            path_values: BTreeSet::new(),
        })
    })
}

fn is_write_blacklisted(path: &str, val: &str) -> bool {
    let guard = write_blacklist()
        .lock()
        .unwrap_or_else(|error| error.into_inner());
    guard.paths.contains(path) || guard.path_values.contains(&format!("{}={}", path, val))
}

fn record_write_error(path: &str, val: &str, err: &std::io::Error) {
    let raw = err.raw_os_error();
    let mut guard = write_blacklist()
        .lock()
        .unwrap_or_else(|error| error.into_inner());
    if err.kind() == ErrorKind::ReadOnlyFilesystem || matches!(raw, Some(30 | 95)) {
        guard.paths.insert(path.to_string());
    } else if matches!(raw, Some(22 | 34)) {
        guard.path_values.insert(format!("{}={}", path, val));
    }
}

fn unlock_if_readonly(path: &str) {
    if let Ok(meta) = fs::metadata(path) {
        if (meta.permissions().mode() & 0o777) == 0o444 {
            let _ = fs::set_permissions(path, fs::Permissions::from_mode(0o644));
        }
    }
}

fn lock_readonly(path: &str) {
    if Path::new(path).exists() {
        let _ = fs::set_permissions(path, fs::Permissions::from_mode(0o444));
    }
}

fn lite_uclamp_target(pct: u64) -> u64 {
    let norm = normalize_lite_cpu_limit(pct);
    (norm.saturating_mul(80) / 100).clamp(25, 95)
}

fn uclamp_exceeds_pct(path: &str, target: u64) -> bool {
    let Some(raw) = read_string(path) else {
        return false;
    };
    if raw.eq_ignore_ascii_case("max") {
        return true;
    }
    raw.parse::<f32>()
        .map(|v| v > (target as f32) + 0.5)
        .unwrap_or(true)
}

fn uclamp_min_elevated(path: &str) -> bool {
    read_string(path)
        .and_then(|raw| raw.parse::<f32>().ok())
        .map(|v| v > 0.5)
        .unwrap_or(false)
}

fn apply_lite_uclamp(pct: u64, tracked: bool) {
    let target = lite_uclamp_target(pct);
    let max_val = format!("{:.2}", target as f32);
    for path in UCLAMP_MIN_PATHS {
        if !Path::new(path).exists() {
            continue;
        }
        if tracked {
            let _ = crate::tweaks::state::write_tracked_quiet(path, "0", false);
        } else {
            write_sysfs_quiet(path, "0", false);
        }
    }
    for path in UCLAMP_MAX_PATHS {
        if !Path::new(path).exists() {
            continue;
        }
        let _ = crate::tweaks::state::restore_path(path);
        if !uclamp_exceeds_pct(path, target) {
            continue;
        }
        if tracked {
            let _ = crate::tweaks::state::write_tracked_quiet(path, &max_val, false);
        } else {
            write_sysfs_quiet(path, &max_val, false);
        }
    }
}

fn enforce_lite_uclamp(pct: u64) {
    let target = lite_uclamp_target(pct);
    let max_val = format!("{:.2}", target as f32);
    for path in UCLAMP_MIN_PATHS {
        if Path::new(path).exists() && uclamp_min_elevated(path) {
            write_sysfs_quiet(path, "0", false);
        }
    }
    for path in UCLAMP_MAX_PATHS {
        if Path::new(path).exists() && uclamp_exceeds_pct(path, target) {
            write_sysfs_quiet(path, &max_val, false);
        }
    }
}

fn restore_lite_uclamp() {
    for path in UCLAMP_MAX_PATHS {
        if !Path::new(path).exists() {
            continue;
        }
        unlock_if_readonly(path);
        if !crate::tweaks::state::restore_path(path) && path.contains("top-app") {
            write_sysfs_quiet(path, "max", false);
        }
    }
    for path in UCLAMP_MIN_PATHS {
        if Path::new(path).exists() {
            unlock_if_readonly(path);
            let _ = crate::tweaks::state::restore_path(path);
        }
    }
}

pub fn unlock_cpu_limits() {
    for base in cpu_policy_dirs() {
        unlock_if_readonly(&format!("{}/scaling_max_freq", base));
        unlock_if_readonly(&format!("{}/scaling_min_freq", base));
    }
    restore_lite_uclamp();
}

pub fn write_sysfs(path: &str, val: &str, _lock: bool) -> bool {
    if crate::tweaks::state::is_forbidden_node(path) || is_write_blacklisted(path, val) {
        return false;
    }
    if !Path::new(path).exists() {
        crate::core::capability::record_write(path, val, false);
        return false;
    }
    unlock_if_readonly(path);
    let res = match fs::write(path, val.as_bytes()) {
        Ok(_) => true,
        Err(e) => {
            record_write_error(path, val, &e);
            log!("[WARN] Failed to write '{}' to {}: {}", val, path, e);
            false
        }
    };
    crate::core::capability::record_write(path, val, res);
    res
}

pub fn write_sysfs_quiet(path: &str, val: &str, _lock: bool) -> bool {
    if crate::tweaks::state::is_forbidden_node(path) || is_write_blacklisted(path, val) {
        return false;
    }
    if !Path::new(path).exists() {
        crate::core::capability::record_write(path, val, false);
        return false;
    }
    unlock_if_readonly(path);
    let res = match fs::write(path, val.as_bytes()) {
        Ok(_) => true,
        Err(e) => {
            record_write_error(path, val, &e);
            false
        }
    };
    crate::core::capability::record_write(path, val, res);
    res
}

fn profile_write(path: &str, value: &str) -> bool {
    crate::tweaks::state::write_tracked(path, value, false)
}

fn profile_apply(path: &str, value: &str) -> bool {
    crate::tweaks::state::write_tracked(path, value, false)
}

fn read_u64(path: &str) -> Option<u64> {
    fs::read_to_string(path)
        .ok()
        .and_then(|value| value.trim().parse::<u64>().ok())
}

fn read_string(path: &str) -> Option<String> {
    fs::read_to_string(path)
        .ok()
        .map(|value| value.trim().to_string())
        .filter(|value| !value.is_empty())
}

fn cpu_frequencies(base: &str) -> Vec<u64> {
    fs::read_to_string(format!("{}/scaling_available_frequencies", base))
        .unwrap_or_default()
        .split_whitespace()
        .filter_map(|value| value.parse::<u64>().ok())
        .collect()
}

pub(crate) fn hardware_limits(base: &str) -> Option<(u64, u64, Vec<u64>)> {
    let freqs = cpu_frequencies(base);
    let hw_min = read_u64(&format!("{}/cpuinfo_min_freq", base))
        .or_else(|| crate::tweaks::devfreq::min_frequency(&freqs))?;
    let hw_max = read_u64(&format!("{}/cpuinfo_max_freq", base))
        .or_else(|| crate::tweaks::devfreq::max_frequency(&freqs))?;
    Some((hw_min, hw_max, freqs))
}

pub(crate) fn cpu_policy_dirs() -> Vec<String> {
    let mut dirs = Vec::new();
    if let Ok(entries) = fs::read_dir("/sys/devices/system/cpu/cpufreq") {
        for entry in entries.flatten() {
            let name = entry.file_name().to_string_lossy().into_owned();
            if !name.starts_with("policy") {
                continue;
            }
            let base = format!("/sys/devices/system/cpu/cpufreq/{}", name);
            if Path::new(&format!("{}/cpuinfo_max_freq", base)).exists()
                || Path::new(&format!("{}/scaling_governor", base)).exists()
            {
                dirs.push(base);
            }
        }
    }

    if dirs.is_empty() {
        if let Ok(entries) = fs::read_dir("/sys/devices/system/cpu") {
            for entry in entries.flatten() {
                let name = entry.file_name().to_string_lossy().into_owned();
                if !name.starts_with("cpu") || !name[3..].chars().all(|c| c.is_ascii_digit()) {
                    continue;
                }
                let base = format!("/sys/devices/system/cpu/{}/cpufreq", name);
                if Path::new(&base).join("scaling_governor").exists() {
                    dirs.push(base);
                }
            }
        }
    }

    dirs.sort_by_key(|base| {
        base.rsplit('/')
            .next()
            .and_then(|name| {
                name.strip_prefix("policy")
                    .or_else(|| name.strip_prefix("cpu"))
            })
            .and_then(|num| num.parse::<u32>().ok())
            .unwrap_or(u32::MAX)
    });
    dirs.dedup();
    dirs
}

fn cpu_governor_paths() -> Vec<String> {
    let mut paths: Vec<String> = cpu_policy_dirs()
        .into_iter()
        .map(|base| format!("{}/scaling_governor", base))
        .collect();

    if let Ok(entries) = fs::read_dir("/sys/devices/system/cpu") {
        for entry in entries.flatten() {
            let name = entry.file_name().to_string_lossy().into_owned();
            if !name.starts_with("cpu") || !name[3..].chars().all(|c| c.is_ascii_digit()) {
                continue;
            }
            let path = format!("/sys/devices/system/cpu/{}/cpufreq/scaling_governor", name);
            if Path::new(&path).exists() && !paths.contains(&path) {
                paths.push(path);
            }
        }
    }

    paths.retain(|path| Path::new(path).exists());
    paths
}

fn fallback_governor() -> String {
    for base in cpu_policy_dirs() {
        let available =
            fs::read_to_string(format!("{}/scaling_available_governors", base)).unwrap_or_default();
        for preferred in [
            "sugov_ext",
            "schedutil",
            "walt",
            "interactive",
            "ondemand",
            "conservative",
        ] {
            if available.split_whitespace().any(|item| item == preferred) {
                return preferred.to_string();
            }
        }
        if let Some(other) = available
            .split_whitespace()
            .find(|item| *item != "performance")
        {
            return other.to_string();
        }
    }
    "schedutil".to_string()
}

fn governor_cache() -> &'static Mutex<Option<String>> {
    static CACHE: OnceLock<Mutex<Option<String>>> = OnceLock::new();
    CACHE.get_or_init(|| Mutex::new(None))
}

pub fn init_baseline_governor() {
    {
        let guard = governor_cache()
            .lock()
            .unwrap_or_else(|error| error.into_inner());
        if guard.is_some() {
            return;
        }
    }

    let stored = read_string(BASELINE_GOVERNOR_PATH);
    let governor = stored.unwrap_or_else(|| {
        let current = cpu_policy_dirs()
            .first()
            .and_then(|base| read_string(&format!("{}/scaling_governor", base)))
            .unwrap_or_else(|| "schedutil".to_string());
        if current == "performance" {
            fallback_governor()
        } else {
            current
        }
    });

    if !Path::new(BASELINE_GOVERNOR_PATH).exists() {
        if let Some(parent) = Path::new(BASELINE_GOVERNOR_PATH).parent() {
            let _ = fs::create_dir_all(parent);
        }
        let _ = fs::write(BASELINE_GOVERNOR_PATH, &governor);
    }

    let mut guard = governor_cache()
        .lock()
        .unwrap_or_else(|error| error.into_inner());
    *guard = Some(governor);
}

fn default_governor() -> String {
    init_baseline_governor();
    let guard = governor_cache()
        .lock()
        .unwrap_or_else(|error| error.into_inner());
    guard
        .as_ref()
        .cloned()
        .unwrap_or_else(|| "schedutil".to_string())
}

fn change_cpu_governor(governor: &str) {
    if governor.is_empty() {
        return;
    }
    for path in cpu_governor_paths() {
        profile_write(&path, governor);
    }
}

fn preferred_governor(base: &str) -> String {
    let available =
        fs::read_to_string(format!("{}/scaling_available_governors", base)).unwrap_or_default();
    for preferred in ["sugov_ext", "schedutil", "walt"] {
        if available.split_whitespace().any(|item| item == preferred) {
            return preferred.to_string();
        }
    }
    default_governor()
}

fn lite_governor(base: &str) -> String {
    let available =
        fs::read_to_string(format!("{}/scaling_available_governors", base)).unwrap_or_default();
    for preferred in ["schedutil", "sugov_ext", "walt"] {
        if available.split_whitespace().any(|item| item == preferred) {
            return preferred.to_string();
        }
    }
    default_governor()
}

fn performance_governor(base: &str, lite: bool) -> String {
    if lite {
        return lite_governor(base);
    }
    let available =
        fs::read_to_string(format!("{}/scaling_available_governors", base)).unwrap_or_default();
    if available
            .split_whitespace()
            .any(|item| item == "performance")
    {
        return "performance".to_string();
    }
    preferred_governor(base)
}

fn apply_performance_governor(lite: bool) {
    for base in cpu_policy_dirs() {
        let governor = performance_governor(&base, lite);
        if !governor.is_empty() {
            let path = format!("{}/scaling_governor", base);
            profile_write(&path, &governor);
        }
    }
}

fn performance_cap(hw_max: u64, lite: bool, freqs: &[u64]) -> u64 {
    if !lite {
        return hw_max;
    }
    let target = hw_max * 78 / 100;
    crate::tweaks::devfreq::nearest_frequency(freqs, target)
        .unwrap_or(target)
        .min(hw_max)
}

fn performance_floor(hw_min: u64, cap: u64, lite: bool, freqs: &[u64]) -> u64 {
    if !lite {
        return cap;
    }
    let target = cap * 55 / 100;
    crate::tweaks::devfreq::nearest_frequency(freqs, target)
        .unwrap_or(target)
        .clamp(hw_min, cap)
}

fn cpufreq_performance(lite: bool) {
    for base in cpu_policy_dirs() {
        let Some((hw_min, hw_max, freqs)) = hardware_limits(&base) else {
            continue;
        };
        let cap = performance_cap(hw_max, lite, &freqs).max(hw_min);
        let floor = performance_floor(hw_min, cap, lite, &freqs);
        let max_path = format!("{}/scaling_max_freq", base);
        let min_path = format!("{}/scaling_min_freq", base);
        if lite {
            profile_write(&min_path, &floor.to_string());
            profile_write(&max_path, &cap.to_string());
            profile_write(&min_path, &floor.to_string());
        } else {
            profile_write(&max_path, &cap.to_string());
            let effective_max = read_u64(&max_path).unwrap_or(cap).min(cap);
            let effective_floor = floor.min(effective_max).max(hw_min);
            profile_write(&min_path, &effective_floor.to_string());
        }
    }
}

fn cpufreq_ppm_performance(lite: bool) {
    for (cluster, base) in cpu_policy_dirs().iter().enumerate() {
        let Some((hw_min, hw_max, freqs)) = hardware_limits(base) else {
            continue;
        };
        let cap = performance_cap(hw_max, lite, &freqs).max(hw_min);
        let floor = performance_floor(hw_min, cap, lite, &freqs);
        let max_val = format!("{} {}", cluster, cap);
        let min_val = format!("{} {}", cluster, floor);
        if lite {
            profile_write(PPM_MIN_PATH, &min_val);
            profile_write(PPM_MAX_PATH, &max_val);
            let _ = crate::tweaks::state::write_tracked_quiet(PPM_USER_MIN_PATH, &min_val, false);
            let _ = crate::tweaks::state::write_tracked_quiet(PPM_USER_MAX_PATH, &max_val, false);
        } else {
            profile_write(PPM_MAX_PATH, &max_val);
            profile_write(PPM_MIN_PATH, &min_val);
            let _ = crate::tweaks::state::write_tracked_quiet(PPM_USER_MAX_PATH, &max_val, false);
            let _ = crate::tweaks::state::write_tracked_quiet(PPM_USER_MIN_PATH, &min_val, false);
        }
    }
}

fn ufs_clkscale_paths() -> Vec<String> {
    let mut paths = Vec::new();
    if let Ok(entries) = fs::read_dir("/sys/devices/platform/soc") {
        for entry in entries.flatten() {
            let name = entry.file_name().to_string_lossy().to_ascii_lowercase();
            if !name.contains("ufshc") && !name.starts_with("ufs") {
                continue;
            }
            let path = format!(
                "/sys/devices/platform/soc/{}/clkscale_enable",
                entry.file_name().to_string_lossy()
            );
            if Path::new(&path).exists() {
                paths.push(path);
            }
        }
    }
    if let Ok(entries) = fs::read_dir("/sys/class/scsi_host") {
        for entry in entries.flatten() {
            let path = format!(
                "/sys/class/scsi_host/{}/clkscale_enable",
                entry.file_name().to_string_lossy()
            );
            if Path::new(&path).exists() {
                paths.push(path);
            }
        }
    }
    paths.sort();
    paths.dedup();
    paths
}

fn apply_ufs_antistall(lock: bool) {
    for path in ufs_clkscale_paths() {
        if lock {
            profile_apply(&path, "0");
        } else {
            profile_write(&path, "0");
        }
    }
}

static FIXED_PERF_ACTIVE: AtomicBool = AtomicBool::new(false);
static THERMAL_OVERRIDE_ACTIVE: AtomicBool = AtomicBool::new(false);

enum FrameworkCmd {
    FixedPerf(bool),
    ThermalOverride(bool),
    GameMode { pkg: String, mode: &'static str },
    Flush(mpsc::Sender<()>),
}

fn fw_cmd_sender() -> &'static mpsc::Sender<FrameworkCmd> {
    static TX: OnceLock<mpsc::Sender<FrameworkCmd>> = OnceLock::new();
    TX.get_or_init(|| {
        let (tx, rx) = mpsc::channel::<FrameworkCmd>();
        let _ = std::thread::Builder::new()
            .name("fw-cmd".to_string())
            .spawn(move || {
                while let Ok(cmd) = rx.recv() {
                    match cmd {
                        FrameworkCmd::FixedPerf(enabled) => {
                            let arg = if enabled { "true" } else { "false" };
                            let _ = Command::new("cmd")
                                .args(["power", "set-fixed-performance-mode-enabled", arg])
                                .stdout(Stdio::null())
                                .stderr(Stdio::null())
                                .status();
                        }
                        FrameworkCmd::ThermalOverride(enabled) => {
                            let args: &[&str] = if enabled {
                                &["thermalservice", "override-status", "0"]
                            } else {
                                &["thermalservice", "reset"]
                            };
                            let _ = Command::new("cmd")
                                .args(args)
                                .stdout(Stdio::null())
                                .stderr(Stdio::null())
                                .status();
                        }
                        FrameworkCmd::GameMode { pkg, mode } => {
                            let _ = Command::new("cmd")
                                .args(["game", "mode", mode, &pkg])
                                .stdout(Stdio::null())
                                .stderr(Stdio::null())
                                .status();
                        }
                        FrameworkCmd::Flush(ack) => {
                            let _ = ack.send(());
                        }
                    }
                }
            });
        tx
    })
}

pub fn flush_framework_cmds() {
    let (ack_tx, ack_rx) = mpsc::channel();
    if fw_cmd_sender().send(FrameworkCmd::Flush(ack_tx)).is_ok() {
        let _ = ack_rx.recv_timeout(Duration::from_millis(1500));
    }
}

fn active_game_mode_pkg() -> &'static Mutex<Option<String>> {
    static PKG: OnceLock<Mutex<Option<String>>> = OnceLock::new();
    PKG.get_or_init(|| Mutex::new(None))
}

fn set_fixed_performance_mode(enabled: bool) {
    let prev = FIXED_PERF_ACTIVE.swap(enabled, Ordering::Relaxed);
    if prev == enabled {
        return;
    }
    let _ = fw_cmd_sender().send(FrameworkCmd::FixedPerf(enabled));
}

fn set_thermal_service_override(enabled: bool) {
    let prev = THERMAL_OVERRIDE_ACTIVE.swap(enabled, Ordering::Relaxed);
    if prev == enabled {
        return;
    }
    let _ = fw_cmd_sender().send(FrameworkCmd::ThermalOverride(enabled));
}

fn apply_workqueue_power_efficient(efficient: bool) {
    let path = "/sys/module/workqueue/parameters/power_efficient";
    let Some(content) = read_string(path) else {
        return;
    };
    let numeric = content.chars().any(|c| c.is_ascii_digit());
    let val = if numeric {
        if efficient { "1" } else { "0" }
    } else if efficient {
        "Y"
    } else {
        "N"
    };
    if efficient {
        write_sysfs_quiet(path, val, false);
    } else {
        let _ = crate::tweaks::state::write_tracked_quiet(path, val, false);
    }
}

pub fn sync_game_boost(pkg: Option<&str>, _pid: i32, enable: bool) {
    let mut slot = active_game_mode_pkg()
        .lock()
        .unwrap_or_else(|e| e.into_inner());
    if !enable {
        if let Some(prev) = slot.take() {
            let _ = fw_cmd_sender().send(FrameworkCmd::GameMode {
                pkg: prev,
                mode: "standard",
            });
        }
        return;
    }
    if let Some(pkg) = pkg.filter(|s| !s.is_empty()) {
        if slot.as_deref() != Some(pkg) {
            if let Some(prev) = slot.take() {
                let _ = fw_cmd_sender().send(FrameworkCmd::GameMode {
                    pkg: prev,
                    mode: "standard",
                });
            }
            let _ = fw_cmd_sender().send(FrameworkCmd::GameMode {
                pkg: pkg.to_string(),
                mode: "performance",
            });
            *slot = Some(pkg.to_string());
        }
    }
}

pub(crate) fn set_ppm_hard_max(cluster: usize, freq: u64) -> bool {
    profile_write(PPM_MAX_PATH, &format!("{} {}", cluster, freq))
}

pub(crate) fn normalize_lite_cpu_limit(raw: u64) -> u64 {
    if raw == 0 || raw >= 100 {
        80
    } else {
        raw.clamp(40, 95)
    }
}

pub(crate) fn lite_cpu_freq_limit() -> u64 {
    let Ok(content) = fs::read_to_string(GLOBAL_CONFIG_PATH) else {
        return 80;
    };
    let Ok(json) = serde_json::from_str::<serde_json::Value>(&content) else {
        return 80;
    };
    let raw = json
        .get("lite_cpu_freq_limit")
        .or_else(|| json.get("cpu_freq_limit"))
        .and_then(|v| v.as_u64())
        .unwrap_or(80);
    normalize_lite_cpu_limit(raw)
}

pub(crate) fn lite_cap(hw_min: u64, hw_max: u64, percent: u64, freqs: &[u64]) -> u64 {
    let pct = normalize_lite_cpu_limit(percent);
    let target = hw_max.saturating_mul(pct) / 100;
    let floor_opp = freqs
        .iter()
        .copied()
        .filter(|&f| f >= hw_min && f <= target)
        .max();
    let min_opp = freqs.iter().copied().filter(|&f| f >= hw_min).min();
    floor_opp
        .or(min_opp)
        .unwrap_or(target)
        .clamp(hw_min, hw_max)
}

fn apply_cpu_unlock_stock() {
    unlock_cpu_limits();
    let has_ppm = ppm_available();
    for (cluster, base) in cpu_policy_dirs().iter().enumerate() {
        let Some((hw_min, hw_max, _)) = hardware_limits(base) else {
            continue;
        };
        let min_str = hw_min.to_string();
        let max_str = hw_max.to_string();
        if has_ppm {
            let ppm_min = format!("{} {}", cluster, hw_min);
            let ppm_max = format!("{} {}", cluster, hw_max);
            write_sysfs_quiet(PPM_MIN_PATH, &ppm_min, false);
            write_sysfs_quiet(PPM_MAX_PATH, &ppm_max, false);
            write_sysfs_quiet(PPM_USER_MIN_PATH, &ppm_min, false);
            write_sysfs_quiet(PPM_USER_MAX_PATH, &ppm_max, false);
        }
        write_sysfs_quiet(&format!("{}/scaling_min_freq", base), &min_str, false);
        write_sysfs_quiet(&format!("{}/scaling_max_freq", base), &max_str, false);
    }
}

fn apply_lite_cpu_limit(percent: u64, tracked: bool) {
    let pct = normalize_lite_cpu_limit(percent);
    let has_ppm = ppm_available();
    for (cluster, base) in cpu_policy_dirs().iter().enumerate() {
        let gov = lite_governor(base);
        if !gov.is_empty() {
            let gov_path = format!("{}/scaling_governor", base);
            if tracked {
                profile_write(&gov_path, &gov);
            } else {
                write_sysfs_quiet(&gov_path, &gov, false);
            }
        }
        let Some((hw_min, hw_max, freqs)) = hardware_limits(base) else {
            continue;
        };
        let cap = lite_cap(hw_min, hw_max, pct, &freqs);
        let min_str = hw_min.to_string();
        let cap_str = cap.to_string();
        let min_path = format!("{}/scaling_min_freq", base);
        let max_path = format!("{}/scaling_max_freq", base);
        unlock_if_readonly(&min_path);
        unlock_if_readonly(&max_path);
        if has_ppm {
            let ppm_min = format!("{} {}", cluster, hw_min);
            let ppm_max = format!("{} {}", cluster, cap);
            if tracked {
                profile_write(PPM_MIN_PATH, &ppm_min);
                profile_write(PPM_MAX_PATH, &ppm_max);
                let _ = crate::tweaks::state::write_tracked_quiet(PPM_USER_MIN_PATH, &ppm_min, false);
                let _ = crate::tweaks::state::write_tracked_quiet(PPM_USER_MAX_PATH, &ppm_max, false);
            } else {
                write_sysfs_quiet(PPM_MIN_PATH, &ppm_min, false);
                write_sysfs_quiet(PPM_MAX_PATH, &ppm_max, false);
                write_sysfs_quiet(PPM_USER_MIN_PATH, &ppm_min, false);
                write_sysfs_quiet(PPM_USER_MAX_PATH, &ppm_max, false);
            }
        }
        if tracked {
            profile_write(&min_path, &min_str);
            profile_write(&max_path, &cap_str);
            profile_write(&min_path, &min_str);
        } else {
            write_sysfs_quiet(&min_path, &min_str, false);
            write_sysfs_quiet(&max_path, &cap_str, false);
            write_sysfs_quiet(&min_path, &min_str, false);
        }
        lock_readonly(&max_path);
    }
    apply_lite_uclamp(pct, tracked);
    log!("[CPU] Applied Lite Mode (schedutil, cap {}%)", pct);
}

pub fn enforce_lite_lock() {
    let pct = lite_cpu_freq_limit();
    let has_ppm = ppm_available();
    for (cluster, base) in cpu_policy_dirs().iter().enumerate() {
        let gov_path = format!("{}/scaling_governor", base);
        let target_gov = lite_governor(base);
        if !target_gov.is_empty()
            && read_string(&gov_path).as_deref() != Some(target_gov.as_str())
        {
            write_sysfs_quiet(&gov_path, &target_gov, false);
        }
        let Some((hw_min, hw_max, freqs)) = hardware_limits(base) else {
            continue;
        };
        let cap = lite_cap(hw_min, hw_max, pct, &freqs);
        let min_path = format!("{}/scaling_min_freq", base);
        let max_path = format!("{}/scaling_max_freq", base);
        let cur_max = read_u64(&max_path);
        let cur_min = read_u64(&min_path);
        let max_exceeded = cur_max.map(|v| v > cap).unwrap_or(true);
        let min_exceeded = cur_min.map(|v| v > cap).unwrap_or(false);
        let is_locked = fs::metadata(&max_path)
            .map(|m| (m.permissions().mode() & 0o777) == 0o444)
            .unwrap_or(false);
        if max_exceeded || min_exceeded || !is_locked {
            unlock_if_readonly(&min_path);
            unlock_if_readonly(&max_path);
            if min_exceeded {
                write_sysfs_quiet(&min_path, &hw_min.to_string(), false);
            }
            if max_exceeded {
                if has_ppm {
                    let ppm_max = format!("{} {}", cluster, cap);
                    write_sysfs_quiet(PPM_MAX_PATH, &ppm_max, false);
                    write_sysfs_quiet(PPM_USER_MAX_PATH, &ppm_max, false);
                }
                write_sysfs_quiet(&max_path, &cap.to_string(), false);
            }
            lock_readonly(&max_path);
        }
    }
    enforce_lite_uclamp(pct);
    soc::enforce_lite_lock();
}

fn ppm_available() -> bool {
    Path::new("/proc/ppm").is_dir()
}

fn apply_battery_saver(enabled: bool) {
    let path = "/sys/module/battery_saver/parameters/enabled";
    let Some(content) = read_string(path) else {
        return;
    };
    let numeric = content.chars().any(|value| value.is_ascii_digit());
    let value = if numeric {
        if enabled {
            "1"
        } else {
            "0"
        }
    } else if enabled {
        "Y"
    } else {
        "N"
    };
    profile_apply(path, value);
}

fn apply_vfs_cache_pressure(value: &str) {
    profile_apply("/proc/sys/vm/vfs_cache_pressure", value);
}

fn apply_io_latency(perf: bool) {
    let read_ahead = if perf { "256" } else { "128" };

    let Ok(entries) = fs::read_dir("/sys/block") else {
        return;
    };
    for entry in entries.flatten() {
        let name = entry.file_name().to_string_lossy().into_owned();
        if name.starts_with("loop")
            || name.starts_with("zram")
            || name.starts_with("ram")
            || name.starts_with("dm-")
        {
            continue;
        }
        let base = format!("/sys/block/{}", name);
        let ra_path = format!("{}/queue/read_ahead_kb", base);
        let nr_path = format!("{}/queue/nr_requests", base);
        if perf {
            profile_write(&ra_path, read_ahead);
            if !crate::tweaks::state::write_tracked_quiet(&nr_path, "128", false) {
                crate::tweaks::state::write_tracked_quiet(&nr_path, "64", false);
            }
        } else {
            write_sysfs_quiet(&ra_path, read_ahead, false);
            if !write_sysfs_quiet(&nr_path, "64", false) {
                write_sysfs_quiet(&nr_path, "32", false);
            }
        }
    }
}

pub fn performance_profile(lite: bool) {
    CURRENT_PROFILE.store(PROFILE_PERFORMANCE, Ordering::Relaxed);
    CURRENT_LITE.store(lite, Ordering::Relaxed);
    unlock_cpu_limits();
    apply_battery_saver(false);
    apply_workqueue_power_efficient(lite);
    set_fixed_performance_mode(!lite);
    set_thermal_service_override(!lite);
    if lite {
        sync_game_boost(None, 0, false);
        crate::tweaks::sched::apply_balance();
        crate::tweaks::thermal::set_thermal_bypass(false);
        soc::apply(SocProfile::Lite);
        apply_migt_tuning();
        apply_lite_cpu_limit(lite_cpu_freq_limit(), true);
    } else {
        crate::tweaks::sched::apply_performance();
        apply_vfs_cache_pressure("80");
        crate::tweaks::thermal::set_thermal_bypass(true);
        apply_io_latency(true);
        apply_ufs_antistall(true);
        soc::apply(SocProfile::Performance);
        apply_migt_tuning();
        apply_performance_governor(false);
        if ppm_available() {
            cpufreq_ppm_performance(false);
        }
        cpufreq_performance(false);
    }
    crate::tweaks::state::flush();
}

pub fn enforce_performance_lock() {
    let has_ppm = ppm_available();
    for (cluster, base) in cpu_policy_dirs().iter().enumerate() {
        let gov_path = format!("{}/scaling_governor", base);
        let target_gov = performance_governor(base, false);
        if !target_gov.is_empty()
            && read_string(&gov_path).as_deref() != Some(target_gov.as_str())
        {
            write_sysfs_quiet(&gov_path, &target_gov, false);
        }
        let Some((_, hw_max, _)) = hardware_limits(base) else {
            continue;
        };
        let max_path = format!("{}/scaling_max_freq", base);
        let min_path = format!("{}/scaling_min_freq", base);
        if read_u64(&max_path) != Some(hw_max) || read_u64(&min_path) != Some(hw_max) {
            let max_str = hw_max.to_string();
            write_sysfs_quiet(&max_path, &max_str, false);
            write_sysfs_quiet(&min_path, &max_str, false);
            if has_ppm {
                let ppm_val = format!("{} {}", cluster, hw_max);
                write_sysfs_quiet(PPM_MAX_PATH, &ppm_val, false);
                write_sysfs_quiet(PPM_MIN_PATH, &ppm_val, false);
                write_sysfs_quiet(PPM_USER_MAX_PATH, &ppm_val, false);
                write_sysfs_quiet(PPM_USER_MIN_PATH, &ppm_val, false);
            }
        }
    }
    soc::enforce_performance_lock();
}

pub fn performance_safety_relax() -> bool {
    unlock_cpu_limits();
    let mut applied = false;
    for (cluster, base) in cpu_policy_dirs().iter().enumerate() {
        let Some((hw_min, hw_max, freqs)) = hardware_limits(base) else {
            continue;
        };
        let target = hw_max * 70 / 100;
        let cap = crate::tweaks::devfreq::nearest_frequency(&freqs, target)
            .unwrap_or(target)
            .clamp(hw_min, hw_max);
        applied |= profile_write(&format!("{}/scaling_max_freq", base), &cap.to_string());
        applied |= profile_write(&format!("{}/scaling_min_freq", base), &hw_min.to_string());
        if Path::new(PPM_MAX_PATH).exists() {
            applied |= profile_write(PPM_MAX_PATH, &format!("{} {}", cluster, cap));
            applied |= profile_write(PPM_MIN_PATH, &format!("{} {}", cluster, hw_min));
        }
    }
    applied |= soc::frame_relax() > 0;
    applied
}

pub fn balance_profile(lite: bool) {
    CURRENT_PROFILE.store(PROFILE_BALANCE, Ordering::Relaxed);
    CURRENT_LITE.store(lite, Ordering::Relaxed);
    set_fixed_performance_mode(false);
    set_thermal_service_override(false);
    sync_game_boost(None, 0, false);
    unlock_cpu_limits();
    crate::tweaks::state::restore_all();
    crate::tweaks::thermal::set_thermal_bypass(false);
    apply_battery_saver(false);
    apply_workqueue_power_efficient(true);
    crate::tweaks::sched::apply_balance();
    write_sysfs_quiet("/proc/sys/vm/vfs_cache_pressure", "120", false);
    apply_io_latency(false);
    if lite {
        soc::apply(SocProfile::Lite);
        apply_migt_tuning();
        apply_lite_cpu_limit(lite_cpu_freq_limit(), true);
        crate::tweaks::state::flush();
    } else {
        soc::apply(SocProfile::Balance);
        change_cpu_governor(&default_governor());
        apply_cpu_unlock_stock();
        crate::tweaks::state::discard();
    }
}

pub fn restore_balance() {
    balance_profile(false);
}

pub fn fas_profile() {
    CURRENT_PROFILE.store(PROFILE_FAS, Ordering::Relaxed);
    CURRENT_LITE.store(false, Ordering::Relaxed);
    set_fixed_performance_mode(false);
    set_thermal_service_override(false);
    sync_game_boost(None, 0, false);
    unlock_cpu_limits();
    crate::tweaks::state::restore_all();
    crate::tweaks::thermal::set_thermal_bypass(false);
    apply_battery_saver(false);
    apply_workqueue_power_efficient(true);
    crate::tweaks::sched::apply_balance();
    apply_vfs_cache_pressure("80");
    apply_io_latency(true);
    apply_ufs_antistall(true);
    apply_migt_tuning();
    // Pause conflicting vendor frame-boost / touch-boost daemons while Lumina FAS owns CPU ceilings.
    let _ = apply_tracked_quiet("/sys/kernel/fpsgo/common/fpsgo_enable", "0");
    let _ = apply_tracked_quiet("/sys/module/perfmgr/parameters/perfmgr_enable", "0");
    let _ = apply_tracked_quiet("/proc/touch_boost/enable", "0");
    let _ = apply_tracked_quiet("/proc/touch_boost/force_stop_boost", "1");
    apply_cpu_unlock_stock();
    crate::tweaks::state::flush();
}

pub fn eco_profile() {
    balance_profile(false);
    CURRENT_PROFILE.store(PROFILE_ECO, Ordering::Relaxed);
    CURRENT_LITE.store(false, Ordering::Relaxed);
    crate::tweaks::sched::apply_powersave();
    apply_battery_saver(true);
    change_cpu_governor(&default_governor());
    soc::apply(SocProfile::Eco);
    crate::tweaks::state::flush();
}

fn block_paths() -> Vec<String> {
    let mut paths = Vec::new();
    let Ok(entries) = fs::read_dir("/sys/block") else {
        return paths;
    };
    for entry in entries.flatten() {
        let name = entry.file_name().to_string_lossy().into_owned();
        if name.starts_with("loop")
            || name.starts_with("ram")
            || name.starts_with("dm-")
            || name.starts_with("mtdblock")
            || name.starts_with("zram")
            || name.starts_with("sr")
            || name.starts_with("fd")
        {
            continue;
        }
        let base = format!("/sys/block/{}", name);
        paths.push(format!("{}/queue/iostats", base));
        paths.push(format!("{}/queue/add_random", base));
    }
    paths
}

fn thermal_paths() -> Vec<String> {
    let mut paths = Vec::new();
    for dir in ["/sys/class/thermal", "/sys/devices/virtual/thermal"] {
        let Ok(entries) = fs::read_dir(dir) else {
            continue;
        };
        for entry in entries.flatten() {
            let name = entry.file_name().to_string_lossy().into_owned();
            if name.starts_with("thermal_zone") {
                paths.push(format!("{}/{}/policy", dir, name));
            }
        }
    }
    paths
}

fn boot_tuned_paths() -> Vec<String> {
    let mut paths: Vec<String> = [
        "/proc/sys/net/ipv4/tcp_congestion_control",
        "/proc/sys/net/ipv4/tcp_low_latency",
        "/proc/sys/net/ipv4/tcp_ecn",
        "/proc/sys/net/ipv4/tcp_fastopen",
        "/proc/sys/net/ipv4/tcp_sack",
        "/proc/sys/net/ipv4/tcp_timestamps",
        "/proc/sys/kernel/perf_cpu_time_max_percent",
        "/proc/sys/kernel/sched_schedstats",
        "/proc/sys/kernel/task_cpustats_enable",
        "/proc/sys/kernel/sched_autogroup_enabled",
        "/proc/sys/kernel/sched_child_runs_first",
        "/proc/sys/kernel/sched_nr_migrate",
        "/proc/sys/kernel/sched_migration_cost_ns",
        "/proc/sys/kernel/sched_min_granularity_ns",
        "/proc/sys/kernel/sched_wakeup_granularity_ns",
        "/proc/sys/kernel/sched_lib_name",
        "/proc/sys/kernel/sched_lib_mask_force",
        "/proc/sys/vm/page-cluster",
        "/proc/sys/vm/compaction_proactiveness",
        "/proc/sys/vm/stat_interval",
        "/sys/module/mmc_core/parameters/use_spi_crc",
        "/sys/module/opchain/parameters/chain_on",
        "/sys/module/cpufreq_bouncing/parameters/enable",
        "/proc/task_info/task_sched_info/task_sched_info_enable",
        "/proc/oplus_scheduler/sched_assist/sched_assist_enabled",
    ]
    .iter()
    .map(|path| (*path).to_string())
    .collect();

    paths.extend(block_paths());
    paths.extend(thermal_paths());
    paths
}

fn snapshot_boot_settings() -> serde_json::Map<String, serde_json::Value> {
    let mut map = serde_json::Map::new();
    for path in boot_tuned_paths() {
        if map.contains_key(&path) {
            continue;
        }
        if let Ok(value) = fs::read_to_string(&path) {
            map.insert(path, serde_json::Value::String(value));
        }
    }
    map
}

pub fn restore_boot_profile() {
    let Ok(content) = fs::read_to_string(BOOT_BACKUP_PATH) else {
        return;
    };
    let Ok(map) = serde_json::from_str::<serde_json::Map<String, serde_json::Value>>(&content)
    else {
        let _ = fs::remove_file(BOOT_BACKUP_PATH);
        return;
    };

    let mut restored = 0;
    for (path, value) in map {
        if let Some(value) = value.as_str() {
            if write_sysfs(&path, value, false) {
                restored += 1;
            }
        }
    }

    let _ = fs::remove_file(BOOT_BACKUP_PATH);
    log!("[BOOT] Restored {} original boot setting(s)", restored);
}

pub fn apply_boot_profile() {
    capture_zram_oem_default();
    if !Path::new(BOOT_BACKUP_PATH).exists() {
        let snapshot = snapshot_boot_settings();
        if !snapshot.is_empty() {
            if let Some(parent) = Path::new(BOOT_BACKUP_PATH).parent() {
                let _ = fs::create_dir_all(parent);
            }
            let _ = fs::write(
                BOOT_BACKUP_PATH,
                serde_json::Value::Object(snapshot).to_string(),
            );
        }
    }

    let _ = Command::new("sync").status();

    let mut disk_count = 0;
    for path in block_paths() {
        if write_sysfs(&path, "0", false) {
            disk_count += 1;
        }
    }
    log!(
        "[BOOT] I/O Queue: Disabled iostats & add_random on {} node(s)",
        disk_count
    );

    let avail_cc = fs::read_to_string("/proc/sys/net/ipv4/tcp_available_congestion_control")
        .unwrap_or_default();
    for algo in ["bbr3", "bbr2", "bbrplus", "bbr", "westwood", "cubic"] {
        if avail_cc.contains(algo) {
            write_sysfs("/proc/sys/net/ipv4/tcp_congestion_control", algo, false);
            log!("[BOOT] TCP Congestion Control selected: {}", algo);
            break;
        }
    }

    write_sysfs("/proc/sys/net/ipv4/tcp_low_latency", "1", false);
    write_sysfs("/proc/sys/net/ipv4/tcp_ecn", "1", false);
    write_sysfs("/proc/sys/net/ipv4/tcp_fastopen", "3", false);
    write_sysfs("/proc/sys/net/ipv4/tcp_sack", "1", false);
    write_sysfs("/proc/sys/net/ipv4/tcp_timestamps", "0", false);

    write_sysfs("/proc/sys/kernel/perf_cpu_time_max_percent", "3", false);
    write_sysfs("/proc/sys/kernel/sched_schedstats", "0", false);
    write_sysfs("/proc/sys/kernel/task_cpustats_enable", "0", false);
    write_sysfs("/proc/sys/kernel/sched_autogroup_enabled", "0", false);
    write_sysfs("/proc/sys/kernel/sched_child_runs_first", "1", false);
    write_sysfs("/proc/sys/kernel/sched_nr_migrate", "32", false);
    write_sysfs("/proc/sys/kernel/sched_migration_cost_ns", "50000", false);
    write_sysfs(
        "/proc/sys/kernel/sched_min_granularity_ns",
        "1000000",
        false,
    );
    write_sysfs(
        "/proc/sys/kernel/sched_wakeup_granularity_ns",
        "1500000",
        false,
    );

    let game_libs = "libunity.so, libil2cpp.so, libmain.so, libUE4.so, libgodot_android.so, libgdx.so, libgdx-box2d.so, libminecraftpe.so, libLive2DCubismCore.so, libyuzu-android.so, libryujinx.so, libcitra-android.so, libhdr_pro_engine.so, libandroidx.graphics.path.so, libeffect.so";
    write_sysfs("/proc/sys/kernel/sched_lib_name", game_libs, false);
    write_sysfs("/proc/sys/kernel/sched_lib_mask_force", "255", false);

    write_sysfs("/proc/sys/vm/page-cluster", "0", false);
    write_sysfs("/proc/sys/vm/compaction_proactiveness", "0", false);
    write_sysfs("/proc/sys/vm/stat_interval", "15", false);
    write_sysfs("/sys/module/mmc_core/parameters/use_spi_crc", "0", false);

    write_sysfs("/sys/module/opchain/parameters/chain_on", "0", false);
    write_sysfs("/sys/module/cpufreq_bouncing/parameters/enable", "0", false);
    write_sysfs(
        "/proc/task_info/task_sched_info/task_sched_info_enable",
        "0",
        false,
    );
    write_sysfs(
        "/proc/oplus_scheduler/sched_assist/sched_assist_enabled",
        "0",
        false,
    );

    let zones = crate::tweaks::thermal::apply_kernel_governor();
    log!("[BOOT] Thermal governor step_wise on {} zone(s)", zones);
    log!("[BOOT] Boot performance tuning applied");
}

fn zram_oem_lock() -> &'static Mutex<()> {
    static LOCK: OnceLock<Mutex<()>> = OnceLock::new();
    LOCK.get_or_init(|| Mutex::new(()))
}

fn current_boot_id() -> String {
    fs::read_to_string("/proc/sys/kernel/random/boot_id")
        .ok()
        .map(|v| v.trim().to_string())
        .filter(|v| !v.is_empty())
        .unwrap_or_else(|| "unknown".to_string())
}

pub fn capture_zram_oem_default() {
    let _guard = zram_oem_lock().lock().unwrap_or_else(|e| e.into_inner());
    let boot = current_boot_id();
    if let Ok(existing) = fs::read_to_string(ZRAM_OEM_DEFAULT_PATH) {
        let same_boot = existing
            .lines()
            .find_map(|line| line.strip_prefix("boot_id="))
            .map(|id| id.trim() == boot)
            .unwrap_or(false);
        if same_boot {
            return;
        }
    }

    let Some((sysfs, _)) = zram_device() else {
        return;
    };
    let disksize_bytes = fs::read_to_string(format!("{}/disksize", sysfs))
        .ok()
        .and_then(|v| v.trim().parse::<u64>().ok())
        .unwrap_or(0);
    if disksize_bytes == 0 {
        return;
    }
    let available = fs::read_to_string(format!("{}/comp_algorithm", sysfs)).unwrap_or_default();
    let algorithm = selected_algorithm(&available).unwrap_or("lz4").to_string();
    let swappiness = fs::read_to_string("/proc/sys/vm/swappiness")
        .ok()
        .and_then(|v| v.trim().parse::<u32>().ok())
        .unwrap_or(60);

    if let Some(parent) = Path::new(ZRAM_OEM_DEFAULT_PATH).parent() {
        let _ = fs::create_dir_all(parent);
    }
    let content = format!(
        "boot_id={}\ndisksize_bytes={}\nalgorithm={}\nswappiness={}\n",
        boot, disksize_bytes, algorithm, swappiness
    );
    let tmp = format!("{}.tmp", ZRAM_OEM_DEFAULT_PATH);
    if fs::write(&tmp, &content).is_ok() {
        let _ = fs::set_permissions(&tmp, fs::Permissions::from_mode(0o644));
        if fs::rename(&tmp, ZRAM_OEM_DEFAULT_PATH).is_err() {
            let _ = fs::remove_file(&tmp);
            return;
        }
        log!(
            "[ZRAM] Captured OEM default ({} MB, {}, swappiness={})",
            disksize_bytes / (1024 * 1024),
            algorithm,
            swappiness
        );
    }
}

static ZRAM_TX: OnceLock<mpsc::Sender<(u32, String)>> = OnceLock::new();

fn zram_sender() -> &'static mpsc::Sender<(u32, String)> {
    ZRAM_TX.get_or_init(|| {
        let (tx, rx) = mpsc::channel::<(u32, String)>();
        let _ = std::thread::Builder::new()
            .name("zram-worker".to_string())
            .spawn(move || zram_worker(rx));
        tx
    })
}

fn zram_worker(rx: mpsc::Receiver<(u32, String)>) {
    while let Ok(first) = rx.recv() {
        let mut latest = first;
        loop {
            match rx.recv_timeout(Duration::from_millis(250)) {
                Ok(next) => latest = next,
                Err(RecvTimeoutError::Timeout) => break,
                Err(RecvTimeoutError::Disconnected) => {
                    if latest.0 > 0 {
                        apply_zram(latest.0, &latest.1);
                    }
                    return;
                }
            }
        }
        if latest.0 > 0 {
            apply_zram(latest.0, &latest.1);
        }
    }
}

pub fn request_zram(size_gb: u32, algorithm: &str) {
    if size_gb == 0 {
        return;
    }
    let _ = zram_sender().send((size_gb, algorithm.to_string()));
}

fn read_swap_zram_device() -> Option<String> {
    let content = fs::read_to_string("/proc/swaps").ok()?;
    content.lines().skip(1).find_map(|line| {
        let device = line.split_whitespace().next()?;
        if device.contains("zram") {
            Some(device.to_string())
        } else {
            None
        }
    })
}

fn zram_device() -> Option<(String, String)> {
    let mut candidates: Vec<(u32, String, String)> = Vec::new();
    if let Ok(entries) = fs::read_dir("/sys/block") {
        for entry in entries.flatten() {
            let name = entry.file_name().to_string_lossy().into_owned();
            let Some(index) = name
                .strip_prefix("zram")
                .and_then(|value| value.parse::<u32>().ok())
            else {
                continue;
            };
            let block = if Path::new(&format!("/dev/block/{}", name)).exists() {
                format!("/dev/block/{}", name)
            } else if Path::new(&format!("/dev/{}", name)).exists() {
                format!("/dev/{}", name)
            } else {
                continue;
            };
            candidates.push((index, format!("/sys/block/{}", name), block));
        }
    }
    candidates.sort_by_key(|(index, _, _)| *index);

    if let Some(active) = read_swap_zram_device() {
        if let Some((_, sysfs, block)) = candidates
            .iter()
            .find(|(_, _, block)| Path::new(block).file_name() == Path::new(&active).file_name())
        {
            return Some((sysfs.clone(), block.clone()));
        }
    }

    candidates
        .into_iter()
        .next()
        .map(|(_, sysfs, block)| (sysfs, block))
}

fn selected_algorithm(available: &str) -> Option<&str> {
    available
        .split_whitespace()
        .find(|entry| entry.starts_with('['))
        .map(|entry| entry.trim_matches(|c| c == '[' || c == ']'))
}

fn reset_with_retry(path: &str) -> bool {
    for attempt in 0..3 {
        if write_sysfs(path, "1", false) {
            return true;
        }
        if attempt < 2 {
            std::thread::sleep(Duration::from_millis(150));
        }
    }
    false
}

pub fn apply_zram(size_gb: u32, algorithm: &str) {
    if size_gb == 0 {
        return;
    }
    capture_zram_oem_default();
    let Some((sysfs, zram_block)) = zram_device() else {
        log!("[ZRAM] No zram device found on system");
        return;
    };

    let target_disksize_bytes = (size_gb as u64) * 1024 * 1024 * 1024;
    let comp_path = format!("{}/comp_algorithm", sysfs);
    let available = fs::read_to_string(&comp_path).unwrap_or_default();
    let requested = algorithm.trim();

    let wanted_algo = if requested.is_empty() {
        None
    } else if available
        .split_whitespace()
        .any(|entry| entry.trim_matches(|c| c == '[' || c == ']') == requested)
    {
        Some(requested)
    } else {
        log!(
            "[ZRAM] Compression '{}' unavailable on {}; keeping device default",
            requested,
            sysfs
        );
        None
    };

    let current_algo_ok = wanted_algo
        .map(|wanted| selected_algorithm(&available) == Some(wanted))
        .unwrap_or(true);
    let current_disksize_bytes = fs::read_to_string(format!("{}/disksize", sysfs))
        .unwrap_or_default()
        .trim()
        .parse::<u64>()
        .unwrap_or(0);

    if current_algo_ok && current_disksize_bytes == target_disksize_bytes {
        log!(
            "[ZRAM] Target config already active ({}GB, {})",
            size_gb,
            wanted_algo.unwrap_or("device default")
        );
        return;
    }

    log!(
        "[ZRAM] Applying config: {}GB, compression: {}",
        size_gb,
        wanted_algo.unwrap_or("device default")
    );

    if read_swap_zram_device()
        .map(|active| Path::new(&active).file_name() == Path::new(&zram_block).file_name())
        .unwrap_or(false)
    {
        let off = Command::new("swapoff")
            .arg(&zram_block)
            .status()
            .map(|status| status.success())
            .unwrap_or(false);
        if !off {
            log!("[ZRAM] swapoff failed for {}; aborting", zram_block);
            return;
        }
    }

    if !reset_with_retry(&format!("{}/reset", sysfs)) {
        log!("[ZRAM] Failed to reset {}; aborting", sysfs);
        return;
    }

    if let Some(algo) = wanted_algo {
        if !write_sysfs(&comp_path, algo, false) {
            log!("[ZRAM] Failed to set compression '{}'", algo);
        }
    }

    let size_str = format!("{}", target_disksize_bytes);
    if !write_sysfs(&format!("{}/disksize", sysfs), &size_str, false) {
        log!(
            "[ZRAM] Failed to set size to {} bytes; aborting",
            target_disksize_bytes
        );
        return;
    }

    let formatted = Command::new("mkswap")
        .arg(&zram_block)
        .status()
        .map(|status| status.success())
        .unwrap_or(false);
    if !formatted {
        log!("[ZRAM] mkswap failed for {}; aborting", zram_block);
        return;
    }

    let swapon = Command::new("swapon")
        .args([zram_block.as_str(), "-p", "32767"])
        .status()
        .map(|status| status.success())
        .unwrap_or(false);
    if !swapon {
        log!("[ZRAM] swapon failed for {}; aborting", zram_block);
        return;
    }

    log!(
        "[ZRAM] Successfully applied {}GB with {}",
        size_gb,
        wanted_algo.unwrap_or("device default")
    );
}

pub fn apply_swappiness(val: u32) {
    capture_zram_oem_default();
    let s = val.clamp(0, 200).to_string();
    if fs::read_to_string("/proc/sys/vm/swappiness")
        .map(|current| current.trim() == s)
        .unwrap_or(false)
    {
        return;
    }
    write_sysfs("/proc/sys/vm/swappiness", &s, false);
    log!("[VM] Swappiness set to {}", s);
}

pub fn sync_global_tweaks() {
    capture_zram_oem_default();
    let (zram_size, zram_algo, swappiness) = crate::core::detector::get_global_zram_config();
    if let (Some(size), Some(algo)) = (zram_size, zram_algo) {
        request_zram(size, &algo);
    }
    if let Some(swap) = swappiness {
        apply_swappiness(swap);
    }
    if CURRENT_LITE.load(Ordering::Relaxed) {
        let cur = CURRENT_PROFILE.load(Ordering::Relaxed);
        if cur == PROFILE_BALANCE || cur == PROFILE_PERFORMANCE {
            soc::apply(SocProfile::Lite);
            apply_lite_cpu_limit(lite_cpu_freq_limit(), true);
            crate::tweaks::state::flush();
        }
    }
}

#[cfg(test)]
mod tests {
    use super::{lite_cap, normalize_lite_cpu_limit, performance_cap, performance_floor, selected_algorithm, zero_like_current};

    #[test]
    fn selects_bracketed_compression_algorithm() {
        assert_eq!(
            selected_algorithm("lzo lzo-rle lz4 [lz4hc] zstd"),
            Some("lz4hc")
        );
        assert_eq!(selected_algorithm("lzo l4 zstd"), None);
    }

    #[test]
    fn performance_lite_reduces_cap_and_floor() {
        let hw_max = 2_000_000;
        let lite_cap = performance_cap(hw_max, true, &[]);
        assert_eq!(performance_cap(hw_max, false, &[]), hw_max);
        assert_eq!(lite_cap, 1_560_000);
        assert_eq!(performance_floor(300_000, hw_max, false, &[]), hw_max);
        assert_eq!(performance_floor(300_000, lite_cap, true, &[]), 858_000);
    }

    #[test]
    fn formats_zero_like_current_for_migt() {
        assert_eq!(zero_like_current("0,0,0"), "0,0,0");
        assert_eq!(zero_like_current("1800000,2400000,3000000"), "0,0,0");
        assert_eq!(
            zero_like_current("0:0 1:1200000 2:0 7:3250000"),
            "0:0 1:0 2:0 7:0"
        );
        assert_eq!(zero_like_current("100 200 300"), "0 0 0");
    }

    #[test]
    fn lite_cpu_limit_defaults_and_snaps_to_opp() {
        let freqs = [500_000, 1_000_000, 1_500_000, 2_000_000];
        assert_eq!(normalize_lite_cpu_limit(0), 80);
        assert_eq!(normalize_lite_cpu_limit(100), 80);
        assert_eq!(normalize_lite_cpu_limit(30), 40);
        assert_eq!(normalize_lite_cpu_limit(98), 95);
        assert_eq!(lite_cap(500_000, 2_000_000, 50, &freqs), 1_000_000);
        assert_eq!(lite_cap(500_000, 2_000_000, 70, &freqs), 1_000_000);
        assert_eq!(lite_cap(500_000, 2_000_000, 75, &freqs), 1_500_000);
        assert_eq!(lite_cap(500_000, 2_000_000, 95, &freqs), 1_500_000);
    }
}

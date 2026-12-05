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
use std::ffi::CString;
use std::fs;
use std::io::ErrorKind;
use std::os::raw::{c_char, c_int, c_ulong, c_void};
use std::os::unix::fs::PermissionsExt;

const MS_BIND: c_ulong = 4096;
const MNT_DETACH: c_int = 2;

extern "C" {
    #[link_name = "mount"]
    fn sys_mount(
        source: *const c_char,
        target: *const c_char,
        filesystemtype: *const c_char,
        mountflags: c_ulong,
        data: *const c_void,
    ) -> c_int;
    #[link_name = "umount2"]
    fn sys_umount2(target: *const c_char, flags: c_int) -> c_int;
}
use std::path::Path;
use std::process::{Command, Stdio};
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::mpsc::{self, RecvTimeoutError};
use std::sync::{Mutex, OnceLock};
use std::time::Duration;

const BASELINE_GOVERNOR_PATH: &str = "/data/adb/.config/lumina/baseline_governor";
const BOOT_BACKUP_PATH: &str = "/data/adb/.config/lumina/boot_backup.json";
const ZRAM_OEM_DEFAULT_PATH: &str = "/data/adb/.config/lumina/zram_oem_default";
const PPM_MAX_PATH: &str = "/proc/ppm/policy/hard_userlimit_max_cpu_freq";
const PPM_MIN_PATH: &str = "/proc/ppm/policy/hard_userlimit_min_cpu_freq";
const PPM_USER_MAX_PATH: &str = "/proc/ppm/policy/userlimit_max_cpu_freq";
const PPM_USER_MIN_PATH: &str = "/proc/ppm/policy/userlimit_min_cpu_freq";
const SHIELD_ROOT: &str = "/dev/.lumina_shield";

fn shielded_paths() -> &'static Mutex<BTreeSet<String>> {
    static SHIELDED: OnceLock<Mutex<BTreeSet<String>>> = OnceLock::new();
    SHIELDED.get_or_init(|| Mutex::new(BTreeSet::new()))
}

pub(crate) fn is_shielded(path: &str) -> bool {
    shielded_paths()
        .lock()
        .unwrap_or_else(|e| e.into_inner())
        .contains(path)
}

fn needs_init_ns() -> bool {
    static DIFF_NS: OnceLock<bool> = OnceLock::new();
    *DIFF_NS.get_or_init(|| {
        let self_ns = fs::read_link("/proc/self/ns/mnt").ok();
        let init_ns = fs::read_link("/proc/1/ns/mnt").ok();
        match (self_ns, init_ns) {
            (Some(a), Some(b)) => a != b,
            _ => false,
        }
    })
}

fn run_nsenter_cmd(args: &[&str]) -> bool {
    Command::new("nsenter")
        .args(["-t", "1", "-m", "--"])
        .args(args)
        .stdout(Stdio::null())
        .stderr(Stdio::null())
        .status()
        .map(|s| s.success())
        .unwrap_or(false)
}

fn mount_bind_direct(src: &str, dst: &str) -> bool {
    let local = match (CString::new(src), CString::new(dst)) {
        (Ok(c_src), Ok(c_dst)) => unsafe {
            sys_mount(
                c_src.as_ptr(),
                c_dst.as_ptr(),
                std::ptr::null(),
                MS_BIND,
                std::ptr::null(),
            ) == 0
        },
        _ => false,
    };
    let global = if needs_init_ns() {
        run_nsenter_cmd(&["mount", "--bind", src, dst])
    } else {
        false
    };
    local || global
}

fn umount_detach_direct(dst: &str) -> bool {
    let local = match CString::new(dst) {
        Ok(c_dst) => unsafe { sys_umount2(c_dst.as_ptr(), MNT_DETACH) == 0 },
        Err(_) => false,
    };
    let global = if needs_init_ns() {
        run_nsenter_cmd(&["umount", "-l", dst])
    } else {
        false
    };
    local || global
}

fn shield_backing_path(target: &str) -> String {
    let trimmed = target.trim_start_matches('/');
    format!("{}/{}", SHIELD_ROOT, trimmed)
}

pub(crate) fn unshield_path(target: &str) {
    for _ in 0..8 {
        if !umount_detach_direct(target) {
            break;
        }
    }
    let backing = shield_backing_path(target);
    let _ = fs::remove_file(&backing);
    shielded_paths()
        .lock()
        .unwrap_or_else(|e| e.into_inner())
        .remove(target);
}

pub fn unshield_all() {
    let mut targets: BTreeSet<String> = {
        let mut guard = shielded_paths()
            .lock()
            .unwrap_or_else(|e| e.into_inner());
        std::mem::take(&mut *guard)
    };
    for mountinfo in ["/proc/self/mountinfo", "/proc/1/mountinfo"] {
        if let Ok(content) = fs::read_to_string(mountinfo) {
            for line in content.lines() {
                if !line.contains(".lumina_shield") {
                    continue;
                }
                if let Some(mp) = line.split_whitespace().nth(4) {
                    targets.insert(mp.to_string());
                }
            }
        }
    }
    for target in targets {
        unshield_path(&target);
    }
    let _ = fs::remove_dir_all(SHIELD_ROOT);
}

fn bind_shield(target: &str, fallback_content: &str) -> bool {
    let backing = shield_backing_path(target);
    if let Some(parent) = Path::new(&backing).parent() {
        if fs::create_dir_all(parent).is_err() {
            return false;
        }
    }
    let snapshot =
        fs::read_to_string(target).unwrap_or_else(|_| format!("{}\n", fallback_content));
    let _ = fs::set_permissions(&backing, fs::Permissions::from_mode(0o644));
    if fs::write(&backing, snapshot).is_err() {
        return false;
    }
    let _ = fs::set_permissions(&backing, fs::Permissions::from_mode(0o444));
    if mount_bind_direct(&backing, target) {
        shielded_paths()
            .lock()
            .unwrap_or_else(|e| e.into_inner())
            .insert(target.to_string());
        true
    } else {
        let _ = fs::remove_file(&backing);
        false
    }
}

pub(crate) fn shield_apply(target: &str, value: &str) -> bool {
    if !Path::new(target).exists() {
        return false;
    }
    if is_shielded(target) {
        unshield_path(target);
    }
    let ok = profile_apply(target, value);
    if ok {
        let _ = bind_shield(target, value);
    }
    ok
}

pub(crate) fn shield_apply_quiet(target: &str, value: &str) -> bool {
    if !Path::new(target).exists() {
        return false;
    }
    if is_shielded(target) {
        unshield_path(target);
    }
    let already = read_string(target).as_deref() == Some(value);
    let ok = if already {
        true
    } else {
        crate::tweaks::state::write_tracked_quiet(target, value, true)
    };
    if ok {
        let _ = bind_shield(target, value);
    }
    ok
}

pub(crate) fn shield_write_multi(target: &str, values: &[String]) -> usize {
    if !Path::new(target).exists() || values.is_empty() {
        return 0;
    }
    if is_shielded(target) {
        unshield_path(target);
    }
    let mut applied = 0;
    for val in values {
        if crate::tweaks::state::write_tracked_quiet(target, val, true) {
            applied += 1;
        }
    }
    if applied > 0 {
        let _ = bind_shield(target, "");
    }
    applied
}

pub(crate) fn shield_write_multi_raw(target: &str, values: &[String]) -> usize {
    if !Path::new(target).exists() || values.is_empty() {
        return 0;
    }
    if is_shielded(target) {
        unshield_path(target);
    }
    let mut applied = 0;
    for val in values {
        if write_sysfs_quiet(target, val, true) {
            applied += 1;
        }
    }
    if applied > 0 {
        let _ = bind_shield(target, "");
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

fn apply_migt_shield() -> usize {
    let mut shielded = 0;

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
            if shield_apply_quiet(&path, val) {
                shielded += 1;
            }
        }
        for node in ["migt_freq", "migt_ceiling_freq", "glk_maxfreq", "glk_minfreq"] {
            let path = format!("{}/{}", migt_param_dir, node);
            if let Some(cur) = read_string(&path) {
                let zeroed = zero_like_current(&cur);
                if shield_apply_quiet(&path, &zeroed) {
                    shielded += 1;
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
            if shield_apply_quiet(&path, val) {
                shielded += 1;
            }
        }
    }

    for glk_dir in ["/proc/sys/migt/glk", "/proc/sys/glk"] {
        if !Path::new(glk_dir).is_dir() {
            continue;
        }
        for (node, val) in [("glk_disable", "1"), ("freq_break_enable", "0")] {
            let path = format!("{}/{}", glk_dir, node);
            if shield_apply_quiet(&path, val) {
                shielded += 1;
            }
        }
        for node in ["game_minfreq_limit", "game_maxfreq_limit"] {
            let path = format!("{}/{}", glk_dir, node);
            if let Some(cur) = read_string(&path) {
                let zeroed = zero_like_current(&cur);
                if shield_apply_quiet(&path, &zeroed) {
                    shielded += 1;
                }
            }
        }
    }

    if shielded > 0 {
        log!("[ENGINE] Shielded {} MIUI migt/glk node(s)", shielded);
    }
    shielded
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

pub fn write_sysfs(path: &str, val: &str, lock: bool) -> bool {
    if crate::tweaks::state::is_forbidden_node(path) || is_write_blacklisted(path, val) {
        return false;
    }
    if !Path::new(path).exists() {
        crate::core::capability::record_write(path, val, false);
        return false;
    }
    let _ = fs::set_permissions(path, fs::Permissions::from_mode(0o644));
    let res = match fs::write(path, val.as_bytes()) {
        Ok(_) => true,
        Err(e) => {
            record_write_error(path, val, &e);
            log!("[WARN] Failed to write '{}' to {}: {}", val, path, e);
            false
        }
    };
    if res {
        let mode = if lock { 0o444 } else { 0o644 };
        let _ = fs::set_permissions(path, fs::Permissions::from_mode(mode));
    }
    crate::core::capability::record_write(path, val, res);
    res
}

pub fn write_sysfs_quiet(path: &str, val: &str, lock: bool) -> bool {
    if crate::tweaks::state::is_forbidden_node(path) || is_write_blacklisted(path, val) {
        return false;
    }
    if !Path::new(path).exists() {
        crate::core::capability::record_write(path, val, false);
        return false;
    }
    let _ = fs::set_permissions(path, fs::Permissions::from_mode(0o644));
    let res = match fs::write(path, val.as_bytes()) {
        Ok(_) => true,
        Err(e) => {
            record_write_error(path, val, &e);
            false
        }
    };
    if res {
        let mode = if lock { 0o444 } else { 0o644 };
        let _ = fs::set_permissions(path, fs::Permissions::from_mode(mode));
    }
    crate::core::capability::record_write(path, val, res);
    res
}

fn profile_write(path: &str, value: &str) -> bool {
    crate::tweaks::state::write_tracked(path, value, false)
}

fn profile_apply(path: &str, value: &str) -> bool {
    crate::tweaks::state::write_tracked(path, value, true)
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

fn performance_governor(base: &str, lite: bool) -> String {
    if lite {
        return preferred_governor(base);
    }
    let available =
        fs::read_to_string(format!("{}/scaling_available_governors", base)).unwrap_or_default();
    if !crate::tweaks::mitigation::has("NO_PERFORMANCE_CPUGOV")
        && available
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
            if lite {
                profile_write(&path, &governor);
            } else {
                shield_apply(&path, &governor);
            }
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
            shield_apply(&max_path, &cap.to_string());
            let effective_max = read_u64(&max_path).unwrap_or(cap).min(cap);
            let effective_floor = floor.min(effective_max).max(hw_min);
            shield_apply(&min_path, &effective_floor.to_string());
        }
    }
}

fn cpufreq_ppm_performance(lite: bool) {
    let mut max_cmds = Vec::new();
    let mut min_cmds = Vec::new();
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
            max_cmds.push(max_val);
            min_cmds.push(min_val);
        }
    }
    if !lite {
        shield_write_multi(PPM_MAX_PATH, &max_cmds);
        shield_write_multi(PPM_MIN_PATH, &min_cmds);
        shield_write_multi(PPM_USER_MAX_PATH, &max_cmds);
        shield_write_multi(PPM_USER_MIN_PATH, &min_cmds);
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

fn cpufreq_unlock() {
    for base in cpu_policy_dirs() {
        let Some((hw_min, hw_max, _)) = hardware_limits(&base) else {
            continue;
        };
        profile_write(&format!("{}/scaling_max_freq", base), &hw_max.to_string());
        profile_write(&format!("{}/scaling_min_freq", base), &hw_min.to_string());
    }
}

fn cpufreq_ppm_unlock() {
    for (cluster, base) in cpu_policy_dirs().iter().enumerate() {
        let Some((hw_min, hw_max, _)) = hardware_limits(base) else {
            continue;
        };
        let max_val = format!("{} {}", cluster, hw_max);
        let min_val = format!("{} {}", cluster, hw_min);
        profile_write(PPM_MAX_PATH, &max_val);
        profile_write(PPM_MIN_PATH, &min_val);
        let _ = write_sysfs_quiet(PPM_USER_MAX_PATH, &max_val, false);
        let _ = write_sysfs_quiet(PPM_USER_MIN_PATH, &min_val, false);
    }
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
            profile_apply(&ra_path, read_ahead);
            if !crate::tweaks::state::write_tracked_quiet(&nr_path, "128", true) {
                crate::tweaks::state::write_tracked_quiet(&nr_path, "64", true);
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
    unshield_all();
    apply_battery_saver(false);
    apply_workqueue_power_efficient(lite);
    set_fixed_performance_mode(!lite);
    set_thermal_service_override(!lite);
    if lite {
        sync_game_boost(None, 0, false);
        crate::tweaks::sched::apply_balance();
    } else {
        crate::tweaks::sched::apply_performance();
    }
    apply_vfs_cache_pressure("80");
    crate::tweaks::thermal::set_thermal_bypass(!lite);
    apply_io_latency(!lite);
    apply_ufs_antistall(!lite);
    soc::apply(if lite {
        SocProfile::Lite
    } else {
        SocProfile::Performance
    });
    if !lite {
        apply_migt_shield();
    }
    apply_performance_governor(lite);
    cpufreq_performance(lite);
    if ppm_available() {
        cpufreq_ppm_performance(lite);
    }
    crate::tweaks::state::flush();
}

pub fn enforce_performance_lock() {
    let has_ppm = ppm_available();
    for (cluster, base) in cpu_policy_dirs().iter().enumerate() {
        let gov_path = format!("{}/scaling_governor", base);
        if !is_shielded(&gov_path) {
            let target_gov = performance_governor(base, false);
            if !target_gov.is_empty()
                && read_string(&gov_path).as_deref() != Some(target_gov.as_str())
            {
                write_sysfs_quiet(&gov_path, &target_gov, true);
            }
        }
        let Some((_, hw_max, _)) = hardware_limits(base) else {
            continue;
        };
        let max_path = format!("{}/scaling_max_freq", base);
        let min_path = format!("{}/scaling_min_freq", base);
        if (!is_shielded(&max_path) && read_u64(&max_path) != Some(hw_max))
            || (!is_shielded(&min_path) && read_u64(&min_path) != Some(hw_max))
        {
            let max_str = hw_max.to_string();
            write_sysfs_quiet(&max_path, &max_str, true);
            write_sysfs_quiet(&min_path, &max_str, true);
            if has_ppm && !is_shielded(PPM_MAX_PATH) {
                let ppm_val = format!("{} {}", cluster, hw_max);
                write_sysfs_quiet(PPM_MAX_PATH, &ppm_val, true);
                write_sysfs_quiet(PPM_MIN_PATH, &ppm_val, true);
                write_sysfs_quiet(PPM_USER_MAX_PATH, &ppm_val, true);
                write_sysfs_quiet(PPM_USER_MIN_PATH, &ppm_val, true);
            }
        }
    }
    soc::enforce_performance_lock();
}

pub fn performance_safety_relax() -> bool {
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

pub fn balance_profile() {
    unshield_all();
    set_fixed_performance_mode(false);
    set_thermal_service_override(false);
    sync_game_boost(None, 0, false);
    crate::tweaks::state::restore_all();
    crate::tweaks::thermal::set_thermal_bypass(false);
    apply_battery_saver(false);
    apply_workqueue_power_efficient(true);
    crate::tweaks::sched::apply_balance();
    write_sysfs_quiet("/proc/sys/vm/vfs_cache_pressure", "120", false);
    change_cpu_governor(&default_governor());
    cpufreq_unlock();
    if ppm_available() {
        cpufreq_ppm_unlock();
    }
    apply_io_latency(false);
    soc::apply(SocProfile::Balance);
    crate::tweaks::state::discard();
}

pub fn restore_balance() {
    balance_profile();
}

pub fn eco_profile() {
    balance_profile();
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

pub fn apply_io_scheduler(scheduler: &str) {
    if scheduler.is_empty() {
        return;
    }
    let mut applied_count = 0;
    let mut already_set = 0;
    if let Ok(entries) = fs::read_dir("/sys/block") {
        for entry in entries.flatten() {
            let name = entry.file_name().to_string_lossy().into_owned();
            if name.starts_with("loop")
                || name.starts_with("zram")
                || name.starts_with("ram")
                || name.starts_with("dm-")
            {
                continue;
            }
            let sched_path = format!("/sys/block/{}/queue/scheduler", name);
            if !Path::new(&sched_path).exists() {
                continue;
            }
            let current = fs::read_to_string(&sched_path).unwrap_or_default();
            if current.contains(&format!("[{}]", scheduler)) {
                already_set += 1;
                continue;
            }
            if write_sysfs(&sched_path, scheduler, false) {
                applied_count += 1;
            }
        }
    }
    if applied_count > 0 {
        log!(
            "[IO] Applied scheduler '{}' across {} block device(s) ({} already set)",
            scheduler,
            applied_count,
            already_set
        );
    }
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
    if let Some(sched) = crate::core::detector::get_global_io_scheduler() {
        apply_io_scheduler(&sched);
    }
}

#[cfg(test)]
mod tests {
    use super::{performance_cap, performance_floor, selected_algorithm, zero_like_current};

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
}

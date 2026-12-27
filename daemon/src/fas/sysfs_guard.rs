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

use crate::fas::types::{ClusterSpec, ClusterTarget};
use std::collections::BTreeMap;
use std::fs;
use std::path::{Path, PathBuf};

pub const DEFAULT_CPU_SYSFS_ROOT: &str = "/sys/devices/system/cpu";
pub const DEFAULT_PERFSERV_FREQ_PATH: &str = "/proc/powerhal_cpu_ctrl/perfserv_freq";
const UCLAMP_TOP_APP_CANDIDATES: &[&str] = &["/dev/cpuctl/top-app", "/sys/fs/cgroup/top-app"];

pub fn is_eas_governor(gov: &str) -> bool {
    matches!(gov, "schedutil" | "sugov_ext" | "walt" | "scmi")
}

fn pick_eas_governor(current: Option<&str>, avail_govs: &str) -> Option<String> {
    if let Some(cur) = current {
        if is_eas_governor(cur) {
            return Some(cur.to_string());
        }
    }
    for preferred in ["sugov_ext", "walt", "schedutil"] {
        if avail_govs.split_whitespace().any(|g| g == preferred) {
            return Some(preferred.to_string());
        }
    }
    None
}

fn discover_uclamp_top_app_dir() -> Option<PathBuf> {
    UCLAMP_TOP_APP_CANDIDATES
        .iter()
        .map(PathBuf::from)
        .find(|dir| dir.join("cpu.uclamp.max").exists())
}

fn discover_gpu_devfreq_dir() -> Option<PathBuf> {
    let kgsl = PathBuf::from("/sys/class/kgsl/kgsl-3d0/devfreq");
    if kgsl.join("max_freq").exists() && kgsl.join("available_frequencies").exists() {
        return Some(kgsl);
    }
    if let Ok(entries) = fs::read_dir("/sys/class/devfreq") {
        for entry in entries.flatten() {
            let name = entry.file_name().to_string_lossy().to_ascii_lowercase();
            if !name.contains("gpu") && !name.contains("mali") && !name.contains("kgsl") {
                continue;
            }
            let path = entry.path();
            if path.join("max_freq").exists() && path.join("available_frequencies").exists() {
                return Some(path);
            }
        }
    }
    None
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct CpuFreqSnapshot {
    pub policy: i32,
    pub governor: Option<String>,
    pub min_freq_khz: Option<u64>,
    pub max_freq_khz: Option<u64>,
    pub hw_max_khz: Option<u64>,
    pub target_governor: Option<String>,
    pub supports_schedutil: bool,
}

pub fn discover_clusters() -> Vec<ClusterSpec> {
    discover_clusters_at(Path::new(DEFAULT_CPU_SYSFS_ROOT))
}

pub fn discover_clusters_at(root: &Path) -> Vec<ClusterSpec> {
    let cpufreq_dir = root.join("cpufreq");
    let Ok(entries) = fs::read_dir(&cpufreq_dir) else {
        return Vec::new();
    };

    let mut specs = Vec::new();
    for entry in entries.flatten() {
        let path = entry.path();
        if !path.is_dir() {
            continue;
        }
        let Some(name) = path.file_name().and_then(|s| s.to_str()) else {
            continue;
        };
        let Some(policy_num) = name
            .strip_prefix("policy")
            .and_then(|s| s.parse::<i32>().ok())
        else {
            continue;
        };

        let mut freqs = read_u64_list(&path.join("scaling_available_frequencies"));
        if freqs.is_empty() {
            let min_f = read_trimmed_u64(&path.join("cpuinfo_min_freq"))
                .or_else(|| read_trimmed_u64(&path.join("scaling_min_freq")));
            let max_f = read_trimmed_u64(&path.join("cpuinfo_max_freq"))
                .or_else(|| read_trimmed_u64(&path.join("scaling_max_freq")));
            if let (Some(lo), Some(hi)) = (min_f, max_f) {
                freqs.push(lo);
                if hi > lo {
                    freqs.push(hi);
                }
            }
        }
        freqs.retain(|&f| f > 0);
        freqs.sort_unstable();
        freqs.dedup();
        if freqs.is_empty() {
            continue;
        }

        let first_cpu = read_u64_list(&path.join("affected_cpus"))
            .into_iter()
            .next()
            .or_else(|| {
                read_u64_list(&path.join("related_cpus"))
                    .into_iter()
                    .next()
            });
        let capacity = first_cpu
            .and_then(|cpu_id| {
                read_trimmed_u64(&root.join(format!("cpu{cpu_id}/cpu_capacity")))
            })
            .map(|c| c.clamp(1, 4096) as u32)
            .unwrap_or(1024);

        specs.push(ClusterSpec {
            policy: policy_num,
            freqs_khz: freqs,
            capacity,
        });
    }

    specs.sort_by_key(|s| s.policy);
    specs
}

fn read_trimmed_string(path: &Path) -> Option<String> {
    fs::read_to_string(path)
        .ok()
        .map(|s| s.trim().to_string())
        .filter(|s| !s.is_empty())
}

fn read_trimmed_u64(path: &Path) -> Option<u64> {
    read_trimmed_string(path)?.parse::<u64>().ok()
}

fn read_u64_list(path: &Path) -> Vec<u64> {
    let Ok(raw) = fs::read_to_string(path) else {
        return Vec::new();
    };
    raw.split_whitespace()
        .filter_map(|tok| tok.parse::<u64>().ok())
        .collect()
}

fn unlock_writable(path: &Path) {
    #[cfg(unix)]
    {
        use std::os::unix::fs::PermissionsExt;
        if let Ok(meta) = fs::metadata(path) {
            let mode = meta.permissions().mode() & 0o777;
            if (mode & 0o200) == 0 {
                let _ = fs::set_permissions(path, fs::Permissions::from_mode(mode | 0o644));
            }
        }
    }
    #[cfg(not(unix))]
    let _ = path;
}

fn lock_readonly(path: &Path) {
    #[cfg(unix)]
    {
        use std::os::unix::fs::PermissionsExt;
        if path.exists() {
            let _ = fs::set_permissions(path, fs::Permissions::from_mode(0o444));
        }
    }
    #[cfg(not(unix))]
    let _ = path;
}

fn is_locked_readonly(path: &Path) -> bool {
    #[cfg(unix)]
    {
        use std::os::unix::fs::PermissionsExt;
        return fs::metadata(path)
            .map(|m| (m.permissions().mode() & 0o777) == 0o444)
            .unwrap_or(false);
    }
    #[cfg(not(unix))]
    {
        let _ = path;
        false
    }
}

fn write_ppm_limits(cluster: usize, lo: u64, hi: u64, raising: bool) {
    const PPM_MAX_PATH: &str = "/proc/ppm/policy/hard_userlimit_max_cpu_freq";
    const PPM_MIN_PATH: &str = "/proc/ppm/policy/hard_userlimit_min_cpu_freq";
    const PPM_USER_MAX_PATH: &str = "/proc/ppm/policy/userlimit_max_cpu_freq";
    const PPM_USER_MIN_PATH: &str = "/proc/ppm/policy/userlimit_min_cpu_freq";
    if !Path::new("/proc/ppm").is_dir() {
        return;
    }
    let min_val = format!("{cluster} {lo}");
    let max_val = format!("{cluster} {hi}");
    if raising {
        let _ = write_sysfs(Path::new(PPM_MAX_PATH), &max_val);
        let _ = write_sysfs(Path::new(PPM_MIN_PATH), &min_val);
        let _ = write_sysfs(Path::new(PPM_USER_MAX_PATH), &max_val);
        let _ = write_sysfs(Path::new(PPM_USER_MIN_PATH), &min_val);
    } else {
        let _ = write_sysfs(Path::new(PPM_MIN_PATH), &min_val);
        let _ = write_sysfs(Path::new(PPM_MAX_PATH), &max_val);
        let _ = write_sysfs(Path::new(PPM_USER_MIN_PATH), &min_val);
        let _ = write_sysfs(Path::new(PPM_USER_MAX_PATH), &max_val);
    }
}

fn write_sysfs(path: &Path, val: &str) -> bool {
    unlock_writable(path);
    fs::write(path, val).is_ok()
}

fn uclamp_min_elevated(actual: Option<&str>) -> bool {
    actual
        .and_then(|s| s.trim().parse::<f64>().ok())
        .map(|v| v > 0.5)
        .unwrap_or(false)
}

fn uclamp_max_matches(actual: Option<&str>, desired_pct: u32) -> bool {
    let Some(raw) = actual.map(str::trim).filter(|s| !s.is_empty()) else {
        return false;
    };
    if desired_pct >= 98 {
        return raw.eq_ignore_ascii_case("max")
            || raw.parse::<f64>().map(|v| v >= 98.0).unwrap_or(false);
    }
    if raw.eq_ignore_ascii_case("max") {
        return false;
    }
    raw.parse::<f64>()
        .map(|v| (v - (desired_pct as f64)).abs() <= 0.5)
        .unwrap_or(false)
}

#[derive(Debug)]
pub struct SysfsGuard {
    root: PathBuf,
    perfserv_path: Option<PathBuf>,
    uclamp_dir: Option<PathBuf>,
    gpu_dir: Option<PathBuf>,
    snapshots: BTreeMap<i32, CpuFreqSnapshot>,
    applied_cache: BTreeMap<i32, (u64, u64)>,
    governor_set: BTreeMap<i32, bool>,
    cap_rejected_streak: BTreeMap<i32, u8>,
    cpufreq_cap_ignored: BTreeMap<i32, bool>,
    perfserv_snapshot: BTreeMap<i32, (i64, i64)>,
    perfserv_cache: BTreeMap<i32, (i64, i64)>,
    uclamp_orig_min: Option<String>,
    uclamp_orig_max: Option<String>,
    uclamp_last_max: Option<String>,
    uclamp_modified: bool,
    gpu_freqs_hz: Vec<u64>,
    gpu_orig_max: Option<u64>,
    gpu_last_max: Option<u64>,
    gpu_cap_ignored: bool,
    clobber_count: u64,
}

impl Default for SysfsGuard {
    fn default() -> Self {
        Self::new()
    }
}

impl SysfsGuard {
    pub fn new() -> Self {
        Self::with_all_paths(
            PathBuf::from(DEFAULT_CPU_SYSFS_ROOT),
            Some(PathBuf::from(DEFAULT_PERFSERV_FREQ_PATH)).filter(|p| p.exists()),
            discover_uclamp_top_app_dir(),
            discover_gpu_devfreq_dir(),
        )
    }

    pub fn with_root(root: PathBuf) -> Self {
        Self::with_paths(root, None, None)
    }

    pub fn with_paths(
        root: PathBuf,
        perfserv_path: Option<PathBuf>,
        uclamp_dir: Option<PathBuf>,
    ) -> Self {
        Self::with_all_paths(root, perfserv_path, uclamp_dir, None)
    }

    pub fn with_all_paths(
        root: PathBuf,
        perfserv_path: Option<PathBuf>,
        uclamp_dir: Option<PathBuf>,
        gpu_dir: Option<PathBuf>,
    ) -> Self {
        Self {
            root,
            perfserv_path,
            uclamp_dir,
            gpu_dir,
            snapshots: BTreeMap::new(),
            applied_cache: BTreeMap::new(),
            governor_set: BTreeMap::new(),
            cap_rejected_streak: BTreeMap::new(),
            cpufreq_cap_ignored: BTreeMap::new(),
            perfserv_snapshot: BTreeMap::new(),
            perfserv_cache: BTreeMap::new(),
            uclamp_orig_min: None,
            uclamp_orig_max: None,
            uclamp_last_max: None,
            uclamp_modified: false,
            gpu_freqs_hz: Vec::new(),
            gpu_orig_max: None,
            gpu_last_max: None,
            gpu_cap_ignored: false,
            clobber_count: 0,
        }
    }

    pub fn clobber_count(&self) -> u64 {
        self.clobber_count
    }

    pub fn is_active(&self) -> bool {
        !self.snapshots.is_empty()
    }

    pub fn clear_snapshot(&mut self) {
        self.snapshots.clear();
        self.applied_cache.clear();
        self.governor_set.clear();
        self.cap_rejected_streak.clear();
        self.cpufreq_cap_ignored.clear();
        self.perfserv_snapshot.clear();
        self.perfserv_cache.clear();
        self.uclamp_orig_min = None;
        self.uclamp_orig_max = None;
        self.uclamp_last_max = None;
        self.uclamp_modified = false;
        self.gpu_freqs_hz.clear();
        self.gpu_orig_max = None;
        self.gpu_last_max = None;
        self.gpu_cap_ignored = false;
    }

    pub fn capture(&mut self) -> bool {
        if self.is_active() {
            return true;
        }
        self.clobber_count = 0;
        self.cap_rejected_streak.clear();
        self.cpufreq_cap_ignored.clear();
        self.perfserv_snapshot.clear();
        self.perfserv_cache.clear();
        self.uclamp_orig_min = None;
        self.uclamp_orig_max = None;
        self.uclamp_last_max = None;
        self.uclamp_modified = false;
        self.gpu_freqs_hz.clear();
        self.gpu_orig_max = None;
        self.gpu_last_max = None;
        self.gpu_cap_ignored = false;

        let cpufreq_dir = self.root.join("cpufreq");
        let Ok(entries) = fs::read_dir(&cpufreq_dir) else {
            return false;
        };

        for entry in entries.flatten() {
            let path = entry.path();
            if !path.is_dir() {
                continue;
            }
            let Some(name) = path.file_name().and_then(|s| s.to_str()) else {
                continue;
            };
            let Some(policy) = name
                .strip_prefix("policy")
                .and_then(|s| s.parse::<i32>().ok())
            else {
                continue;
            };

            let governor = read_trimmed_string(&path.join("scaling_governor"));
            let min_freq_khz = read_trimmed_u64(&path.join("scaling_min_freq"));
            let max_freq_khz = read_trimmed_u64(&path.join("scaling_max_freq"));
            let hw_max_khz = read_trimmed_u64(&path.join("cpuinfo_max_freq")).or(max_freq_khz);
            let avail_govs =
                read_trimmed_string(&path.join("scaling_available_governors")).unwrap_or_default();
            let supports_schedutil = avail_govs.split_whitespace().any(|g| g == "schedutil");
            let target_governor = pick_eas_governor(governor.as_deref(), &avail_govs);

            if governor.is_some() || min_freq_khz.is_some() || max_freq_khz.is_some() {
                self.snapshots.insert(
                    policy,
                    CpuFreqSnapshot {
                        policy,
                        governor,
                        min_freq_khz,
                        max_freq_khz,
                        hw_max_khz,
                        target_governor,
                        supports_schedutil,
                    },
                );
            }
        }

        if self.snapshots.is_empty() {
            return false;
        }

        if let Some(ref pf_path) = self.perfserv_path {
            if let Some(raw) = read_trimmed_string(pf_path) {
                let vals: Vec<i64> = raw
                    .split_whitespace()
                    .filter_map(|tok| tok.parse::<i64>().ok())
                    .collect();
                for (&policy, snap) in &self.snapshots {
                    if policy >= 0 {
                        let base = (policy as usize).saturating_mul(2);
                        if base + 1 < vals.len() {
                            self.perfserv_snapshot
                                .insert(policy, (vals[base], vals[base + 1]));
                        } else if let Some(hw) = snap.hw_max_khz {
                            self.perfserv_snapshot.insert(policy, (0, hw as i64));
                        }
                    }
                }
            }
        }

        if let Some(ref dir) = self.uclamp_dir {
            self.uclamp_orig_min = read_trimmed_string(&dir.join("cpu.uclamp.min"));
            self.uclamp_orig_max = read_trimmed_string(&dir.join("cpu.uclamp.max"));
        }

        if let Some(ref gpu_dir) = self.gpu_dir {
            let mut freqs = read_u64_list(&gpu_dir.join("available_frequencies"));
            freqs.retain(|&f| f > 0);
            freqs.sort_unstable();
            freqs.dedup();
            if freqs.len() >= 2 {
                self.gpu_freqs_hz = freqs;
                self.gpu_orig_max = read_trimmed_u64(&gpu_dir.join("max_freq"));
            }
        }

        true
    }

    pub fn apply_targets(&mut self, targets: &[ClusterTarget]) {
        if targets.is_empty() {
            return;
        }
        if !self.is_active() && !self.capture() {
            return;
        }

        let cpufreq_dir = self.root.join("cpufreq");
        let sync_ppm = self.root == Path::new(DEFAULT_CPU_SYSFS_ROOT);
        let cluster_indices: BTreeMap<i32, usize> = self
            .snapshots
            .keys()
            .copied()
            .enumerate()
            .map(|(idx, p)| (p, idx))
            .collect();

        for target in targets {
            let Some(snap) = self.snapshots.get(&target.policy).cloned() else {
                continue;
            };
            let policy_dir = cpufreq_dir.join(format!("policy{}", target.policy));
            let gov_path = policy_dir.join("scaling_governor");
            let min_path = policy_dir.join("scaling_min_freq");
            let max_path = policy_dir.join("scaling_max_freq");

            if let Some(ref target_gov) = snap.target_governor {
                let was_set = self.governor_set.get(&target.policy).copied().unwrap_or(false);
                let gov_matches =
                    read_trimmed_string(&gov_path).as_deref() == Some(target_gov.as_str());
                if was_set && !gov_matches {
                    self.clobber_count = self.clobber_count.saturating_add(1);
                }
                if !(was_set && gov_matches) && write_sysfs(&gov_path, target_gov) {
                    self.governor_set.insert(target.policy, true);
                }
            }

            let lo = target.min_freq_khz.min(target.max_freq_khz);
            let hi = target.max_freq_khz.max(target.min_freq_khz);
            let lo_s = lo.to_string();
            let hi_s = hi.to_string();
            let cached = self.applied_cache.get(&target.policy).copied();
            let cur_max = read_trimmed_u64(&max_path);
            let ro_ok = is_locked_readonly(&max_path);

            let prev_hi = cached
                .map(|(_, h)| h)
                .or(snap.max_freq_khz)
                .unwrap_or(hi);
            let raising = hi >= prev_hi;

            // Keep vendor limiters synced before cpufreq readback so perfserv/PPM ceilings apply cleanly.
            if sync_ppm {
                if let Some(&cluster) = cluster_indices.get(&target.policy) {
                    write_ppm_limits(cluster, lo, hi, raising);
                }
            }
            if let Some(ref pf_path) = self.perfserv_path {
                if self.perfserv_snapshot.contains_key(&target.policy) {
                    let desired = (0_i64, hi as i64);
                    if self.perfserv_cache.get(&target.policy).copied() != Some(desired)
                        && write_sysfs(pf_path, &format!("{} {} {}", target.policy, desired.0, desired.1))
                    {
                        self.perfserv_cache.insert(target.policy, desired);
                    }
                }
            }

            // Always drop scaling_min_freq below elevated PowerHAL/touch-boost floors so schedutil idles cleanly.
            let min_elevated = read_trimmed_u64(&min_path)
                .map(|cur_min| cur_min > lo)
                .unwrap_or(false);
            if cached.is_none() || min_elevated {
                unlock_writable(&min_path);
                let _ = write_sysfs(&min_path, &lo_s);
                if cached.is_some() && min_elevated {
                    // Lock min_freq against non-root PowerHAL (libperfmgr) interaction boosts.
                    lock_readonly(&min_path);
                }
            }

            let cap_ignored = self
                .cpufreq_cap_ignored
                .get(&target.policy)
                .copied()
                .unwrap_or(false);
            if cap_ignored {
                continue;
            }

            // Only count a real upward clobber when an earlier accepted ceiling was raised externally.
            if let Some((_, cached_hi)) = cached {
                if let Some(actual_max) = cur_max {
                    if actual_max > cached_hi {
                        self.clobber_count = self.clobber_count.saturating_add(1);
                    }
                }
            }

            let max_already_enforced = cached.map(|(_, cached_hi)| cached_hi) == Some(hi)
                && cur_max.map(|actual| actual <= hi).unwrap_or(false)
                && ro_ok;
            if max_already_enforced {
                continue;
            }

            let ok_max = write_sysfs(&max_path, &hi_s);
            if ok_max {
                let hw_max = snap.hw_max_khz.or(snap.max_freq_khz).unwrap_or(hi);
                let readback = read_trimmed_u64(&max_path);
                let effective = hi >= hw_max || readback.map(|v| v <= hi).unwrap_or(false);
                if effective {
                    lock_readonly(&max_path);
                    self.applied_cache.insert(target.policy, (lo, hi));
                    self.cap_rejected_streak.insert(target.policy, 0);
                } else {
                    unlock_writable(&max_path);
                    let streak = self.cap_rejected_streak.entry(target.policy).or_insert(0);
                    *streak = streak.saturating_add(1);
                    if *streak >= 2 {
                        self.cpufreq_cap_ignored.insert(target.policy, true);
                    }
                }
            }
        }

        if sync_ppm {
            write_msm_perf_max(targets);
        }

        // Universal GKI fallback: if vendor QoS locks scaling_max_freq at hw_max, scale top-app uclamp.max.
        let any_cap_ignored = self.cpufreq_cap_ignored.values().any(|&ignored| ignored);
        if any_cap_ignored {
            if let Some(ref dir) = self.uclamp_dir {
                let mut ratio_sum = 0.0_f64;
                let mut ratio_cnt = 0_usize;
                for target in targets {
                    if let Some(hw) = self
                        .snapshots
                        .get(&target.policy)
                        .and_then(|s| s.hw_max_khz.or(s.max_freq_khz))
                        .filter(|&m| m > 0)
                    {
                        ratio_sum += (target.max_freq_khz as f64 / hw as f64).clamp(0.15, 1.0);
                        ratio_cnt += 1;
                    }
                }
                if ratio_cnt > 0 {
                    let avg_ratio = ratio_sum / ratio_cnt as f64;
                    let pct = (avg_ratio * 100.0).round().clamp(25.0, 100.0) as u32;
                    let desired_max = if pct >= 98 {
                        "max".to_string()
                    } else {
                        pct.to_string()
                    };
                    let min_path = dir.join("cpu.uclamp.min");
                    let max_path = dir.join("cpu.uclamp.max");

                    if pct < 98 && min_path.exists() {
                        let actual_min = read_trimmed_string(&min_path);
                        if !self.uclamp_modified
                            || uclamp_min_elevated(actual_min.as_deref())
                            || !is_locked_readonly(&min_path)
                        {
                            if write_sysfs(&min_path, "0") {
                                self.uclamp_modified = true;
                            }
                            lock_readonly(&min_path);
                        }
                    } else if min_path.exists() {
                        unlock_writable(&min_path);
                    }

                    let actual_max = read_trimmed_string(&max_path);
                    let max_stale = !uclamp_max_matches(actual_max.as_deref(), pct);
                    let need_lock = pct < 98 && !is_locked_readonly(&max_path);
                    if self.uclamp_last_max.as_deref() != Some(desired_max.as_str())
                        || max_stale
                        || need_lock
                    {
                        if write_sysfs(&max_path, &desired_max) {
                            self.uclamp_last_max = Some(desired_max);
                            self.uclamp_modified = true;
                        }
                        if pct < 98 {
                            lock_readonly(&max_path);
                        } else {
                            unlock_writable(&max_path);
                        }
                    }
                }
            }
        }
    }

    pub fn restore(&mut self) -> bool {
        if !self.is_active() {
            return false;
        }
        let cpufreq_dir = self.root.join("cpufreq");
        let snapshots = std::mem::take(&mut self.snapshots);
        let perfserv_snapshot = std::mem::take(&mut self.perfserv_snapshot);
        self.applied_cache.clear();
        self.governor_set.clear();
        self.cap_rejected_streak.clear();
        self.cpufreq_cap_ignored.clear();
        self.perfserv_cache.clear();

        let restore_vendor = self.root == Path::new(DEFAULT_CPU_SYSFS_ROOT);
        let mut restore_targets = Vec::with_capacity(snapshots.len());
        for (idx, (policy, snap)) in snapshots.into_iter().enumerate() {
            let policy_dir = cpufreq_dir.join(format!("policy{policy}"));
            let min_path = policy_dir.join("scaling_min_freq");
            let max_path = policy_dir.join("scaling_max_freq");
            unlock_writable(&min_path);
            unlock_writable(&max_path);
            if let Some(gov) = snap.governor.as_deref() {
                let _ = write_sysfs(&policy_dir.join("scaling_governor"), gov);
            }
            if restore_vendor {
                if let (Some(lo), Some(hi)) = (snap.min_freq_khz, snap.max_freq_khz) {
                    write_ppm_limits(idx, lo, hi, true);
                    restore_targets.push(ClusterTarget {
                        policy,
                        min_freq_khz: lo,
                        max_freq_khz: hi,
                    });
                }
            }
            if let Some(hi) = snap.max_freq_khz {
                let _ = write_sysfs(&max_path, &hi.to_string());
            }
            if let Some(lo) = snap.min_freq_khz {
                let _ = write_sysfs(&min_path, &lo.to_string());
            }
            if let Some(hi) = snap.max_freq_khz {
                let _ = write_sysfs(&max_path, &hi.to_string());
            }
            unlock_writable(&min_path);
            unlock_writable(&max_path);
        }
        if restore_vendor && !restore_targets.is_empty() {
            write_msm_perf_max(&restore_targets);
        }
        if let Some(ref pf_path) = self.perfserv_path {
            for (policy, (orig_min, orig_max)) in perfserv_snapshot {
                let _ = write_sysfs(pf_path, &format!("{policy} {orig_min} {orig_max}"));
            }
        }
        if let Some(ref dir) = self.uclamp_dir {
            let max_path = dir.join("cpu.uclamp.max");
            let min_path = dir.join("cpu.uclamp.min");
            unlock_writable(&max_path);
            unlock_writable(&min_path);
            if self.uclamp_modified {
                if let Some(orig_max) = self.uclamp_orig_max.take() {
                    let _ = write_sysfs(&max_path, &orig_max);
                }
                if let Some(orig_min) = self.uclamp_orig_min.take() {
                    let _ = write_sysfs(&min_path, &orig_min);
                }
            }
            unlock_writable(&max_path);
            unlock_writable(&min_path);
        }
        if let (Some(ref gpu_dir), Some(orig_gpu_max)) =
            (self.gpu_dir.as_ref(), self.gpu_orig_max.take())
        {
            let _ = write_sysfs(&gpu_dir.join("max_freq"), &orig_gpu_max.to_string());
        }
        self.gpu_freqs_hz.clear();
        self.gpu_last_max = None;
        self.gpu_cap_ignored = false;
        self.uclamp_last_max = None;
        self.uclamp_modified = false;
        true
    }

    pub fn apply_gpu_ratio(&mut self, ratio: f64) {
        if self.gpu_cap_ignored || self.gpu_freqs_hz.len() < 2 {
            return;
        }
        let Some(ref gpu_dir) = self.gpu_dir else {
            return;
        };
        let clamped = if ratio.is_finite() {
            ratio.clamp(0.25, 1.0)
        } else {
            1.0
        };
        let max_idx = self.gpu_freqs_hz.len() - 1;
        let idx = ((clamped * (max_idx as f64)).round() as usize).min(max_idx);
        let desired = self.gpu_freqs_hz[idx];
        let hw_max = self.gpu_freqs_hz[max_idx];
        if self.gpu_last_max == Some(desired) {
            return;
        }
        let max_path = gpu_dir.join("max_freq");
        if write_sysfs(&max_path, &desired.to_string()) {
            let readback = read_trimmed_u64(&max_path);
            if desired < hw_max && readback.map(|v| v > desired).unwrap_or(false) {
                self.gpu_cap_ignored = true;
            } else {
                self.gpu_last_max = Some(desired);
            }
        }
    }
}

fn write_msm_perf_max(targets: &[ClusterTarget]) {
    const MSM_PERF_PATHS: &[&str] = &[
        "/sys/module/msm_performance/parameters/cpu_max_freq",
        "/sys/kernel/msm_performance/parameters/cpu_max_freq",
    ];
    let Some(path) = MSM_PERF_PATHS.iter().copied().find(|p| Path::new(p).exists()) else {
        return;
    };
    let mut pairs = Vec::with_capacity(targets.len());
    for t in targets {
        pairs.push(format!("{}:{}", t.policy, t.max_freq_khz));
    }
    if !pairs.is_empty() {
        let _ = write_sysfs(Path::new(path), &pairs.join(" "));
    }
}

impl Drop for SysfsGuard {
    fn drop(&mut self) {
        let _ = self.restore();
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::fas::types::ClusterTarget;
    use std::fs;
    use std::path::PathBuf;

    fn make_fake_cpu_root(tag: &str) -> PathBuf {
        let root = std::env::temp_dir().join(format!(
            "lumina_fas_sysfs_test_{}_{}",
            std::process::id(),
            tag
        ));
        let _ = fs::remove_dir_all(&root);
        let p0 = root.join("cpufreq/policy0");
        let p4 = root.join("cpufreq/policy4");
        let cpu0 = root.join("cpu0");
        let cpu4 = root.join("cpu4");
        fs::create_dir_all(&p0).unwrap();
        fs::create_dir_all(&p4).unwrap();
        fs::create_dir_all(&cpu0).unwrap();
        fs::create_dir_all(&cpu4).unwrap();

        fs::write(p0.join("affected_cpus"), "0 1 2 3\n").unwrap();
        fs::write(p0.join("scaling_available_frequencies"), "300000 1000000 1800000\n").unwrap();
        fs::write(p0.join("scaling_available_governors"), "schedutil performance powersave\n").unwrap();
        fs::write(p0.join("scaling_governor"), "performance\n").unwrap();
        fs::write(p0.join("scaling_min_freq"), "1800000\n").unwrap();
        fs::write(p0.join("scaling_max_freq"), "1800000\n").unwrap();
        fs::write(cpu0.join("cpu_capacity"), "320\n").unwrap();

        fs::write(p4.join("affected_cpus"), "4 5 6 7\n").unwrap();
        fs::write(p4.join("scaling_available_frequencies"), "800000 2000000 3000000\n").unwrap();
        fs::write(p4.join("scaling_available_governors"), "schedutil performance\n").unwrap();
        fs::write(p4.join("scaling_governor"), "performance\n").unwrap();
        fs::write(p4.join("scaling_min_freq"), "3000000\n").unwrap();
        fs::write(p4.join("scaling_max_freq"), "3000000\n").unwrap();
        fs::write(cpu4.join("cpu_capacity"), "1024\n").unwrap();

        root
    }

    #[test]
    fn discovers_clusters_applies_targets_and_restores_exact_snapshot() {
        let root = make_fake_cpu_root("restore");
        let specs = discover_clusters_at(&root);
        assert_eq!(specs.len(), 2);
        assert_eq!(specs[0].policy, 0);
        assert_eq!(specs[0].capacity, 320);
        assert_eq!(specs[1].policy, 4);
        assert_eq!(specs[1].capacity, 1024);

        let mut guard = SysfsGuard::with_root(root.clone());
        assert!(guard.capture());
        assert!(guard.is_active());

        let targets = vec![
            ClusterTarget {
                policy: 0,
                min_freq_khz: 300_000,
                max_freq_khz: 1_000_000,
            },
            ClusterTarget {
                policy: 4,
                min_freq_khz: 800_000,
                max_freq_khz: 2_000_000,
            },
        ];
        guard.apply_targets(&targets);

        assert_eq!(
            fs::read_to_string(root.join("cpufreq/policy0/scaling_governor")).unwrap().trim(),
            "schedutil"
        );
        assert_eq!(
            fs::read_to_string(root.join("cpufreq/policy0/scaling_min_freq")).unwrap().trim(),
            "300000"
        );
        assert_eq!(
            fs::read_to_string(root.join("cpufreq/policy0/scaling_max_freq")).unwrap().trim(),
            "1000000"
        );

        assert!(guard.restore());
        assert!(!guard.is_active());
        assert_eq!(
            fs::read_to_string(root.join("cpufreq/policy0/scaling_governor")).unwrap().trim(),
            "performance"
        );
        assert_eq!(
            fs::read_to_string(root.join("cpufreq/policy0/scaling_min_freq")).unwrap().trim(),
            "1800000"
        );
        assert_eq!(
            fs::read_to_string(root.join("cpufreq/policy0/scaling_max_freq")).unwrap().trim(),
            "1800000"
        );
        assert_eq!(
            fs::read_to_string(root.join("cpufreq/policy4/scaling_governor")).unwrap().trim(),
            "performance"
        );
        assert_eq!(
            fs::read_to_string(root.join("cpufreq/policy4/scaling_min_freq")).unwrap().trim(),
            "3000000"
        );
        assert_eq!(
            fs::read_to_string(root.join("cpufreq/policy4/scaling_max_freq")).unwrap().trim(),
            "3000000"
        );

        let _ = fs::remove_dir_all(&root);
    }

    #[test]
    fn unlocks_readonly_0444_nodes_before_applying_and_restoring() {
        use std::os::unix::fs::PermissionsExt;
        let root = make_fake_cpu_root("readonly_0444");
        let max_p0 = root.join("cpufreq/policy0/scaling_max_freq");
        fs::set_permissions(&max_p0, fs::Permissions::from_mode(0o444)).unwrap();

        let mut guard = SysfsGuard::with_root(root.clone());
        guard.apply_targets(&[ClusterTarget {
            policy: 0,
            min_freq_khz: 300_000,
            max_freq_khz: 1_000_000,
        }]);
        assert_eq!(fs::read_to_string(&max_p0).unwrap().trim(), "1000000");

        assert!(guard.restore());
        assert_eq!(fs::read_to_string(&max_p0).unwrap().trim(), "1800000");
        let _ = fs::remove_dir_all(&root);
    }

    #[test]
    fn drop_automatically_restores_sysfs_when_still_active() {
        let root = make_fake_cpu_root("drop_restore");
        {
            let mut guard = SysfsGuard::with_root(root.clone());
            guard.apply_targets(&[ClusterTarget {
                policy: 0,
                min_freq_khz: 300_000,
                max_freq_khz: 1_000_000,
            }]);
            assert_eq!(
                fs::read_to_string(root.join("cpufreq/policy0/scaling_max_freq")).unwrap().trim(),
                "1000000"
            );
        }
        assert_eq!(
            fs::read_to_string(root.join("cpufreq/policy0/scaling_governor")).unwrap().trim(),
            "performance"
        );
        assert_eq!(
            fs::read_to_string(root.join("cpufreq/policy0/scaling_max_freq")).unwrap().trim(),
            "1800000"
        );
        let _ = fs::remove_dir_all(&root);
    }

    #[test]
    fn ignores_min_freq_touch_boost_and_counts_only_upward_max_clobber() {
        let root = make_fake_cpu_root("clobber_check");
        let min_p0 = root.join("cpufreq/policy0/scaling_min_freq");
        let max_p0 = root.join("cpufreq/policy0/scaling_max_freq");
        let target = [ClusterTarget {
            policy: 0,
            min_freq_khz: 300_000,
            max_freq_khz: 1_000_000,
        }];

        let mut guard = SysfsGuard::with_root(root.clone());
        guard.apply_targets(&target);
        assert_eq!(guard.clobber_count(), 0);

        // Simulate kernel touch-boost writing scaling_min_freq while keeping it <= max
        fs::write(&min_p0, "800000").unwrap();
        guard.apply_targets(&target);
        assert_eq!(guard.clobber_count(), 0, "touch-boost min_freq must not count as clobber");

        // Simulate kernel thermal throttling lowering scaling_max_freq below FAS ceiling
        unlock_writable(&max_p0);
        fs::write(&max_p0, "900000").unwrap();
        guard.apply_targets(&target);
        assert_eq!(guard.clobber_count(), 0, "thermal downward cap must not count as clobber");

        // Simulate vendor PowerHAL raising scaling_max_freq ABOVE FAS ceiling
        unlock_writable(&max_p0);
        fs::write(&max_p0, "1800000").unwrap();
        guard.apply_targets(&target);
        assert_eq!(guard.clobber_count(), 1, "upward max override must count as real clobber");
        assert_eq!(fs::read_to_string(&max_p0).unwrap().trim(), "1000000");

        let _ = guard.restore();
        let _ = fs::remove_dir_all(&root);
    }

    #[test]
    fn preserves_native_eas_governors_and_clamps_elevated_min_freq() {
        let root = make_fake_cpu_root("eas_preserv");
        fs::write(
            root.join("cpufreq/policy0/scaling_available_governors"),
            "sugov_ext schedutil performance",
        )
        .unwrap();
        fs::write(root.join("cpufreq/policy0/scaling_governor"), "sugov_ext").unwrap();
        fs::write(
            root.join("cpufreq/policy4/scaling_available_governors"),
            "walt schedutil performance",
        )
        .unwrap();
        fs::write(root.join("cpufreq/policy4/scaling_governor"), "walt").unwrap();

        let mut guard = SysfsGuard::with_root(root.clone());
        let targets = [
            ClusterTarget {
                policy: 0,
                min_freq_khz: 300_000,
                max_freq_khz: 1_500_000,
            },
            ClusterTarget {
                policy: 4,
                min_freq_khz: 400_000,
                max_freq_khz: 2_400_000,
            },
        ];
        guard.apply_targets(&targets);

        assert_eq!(
            fs::read_to_string(root.join("cpufreq/policy0/scaling_governor"))
                .unwrap()
                .trim(),
            "sugov_ext"
        );
        assert_eq!(
            fs::read_to_string(root.join("cpufreq/policy4/scaling_governor"))
                .unwrap()
                .trim(),
            "walt"
        );
        assert_eq!(guard.clobber_count(), 0);

        // Touch-boost / libperfmgr lifts scaling_min_freq below ceiling (2_000_000 <= 2_400_000):
        // SysfsGuard must lower scaling_min_freq back to lo (400_000) without counting a clobber.
        fs::write(root.join("cpufreq/policy4/scaling_min_freq"), "2000000").unwrap();
        guard.apply_targets(&targets);
        assert_eq!(
            fs::read_to_string(root.join("cpufreq/policy4/scaling_min_freq"))
                .unwrap()
                .trim(),
            "400000"
        );
        assert_eq!(guard.clobber_count(), 0);

        assert!(guard.restore());
        assert_eq!(
            fs::read_to_string(root.join("cpufreq/policy0/scaling_governor"))
                .unwrap()
                .trim(),
            "sugov_ext"
        );
        assert_eq!(
            fs::read_to_string(root.join("cpufreq/policy4/scaling_governor"))
                .unwrap()
                .trim(),
            "walt"
        );
        let _ = fs::remove_dir_all(&root);
    }

    #[test]
    fn writes_perfserv_freq_and_restores_uclamp_when_cpufreq_cap_ignored() {
        let root = make_fake_cpu_root("perfserv_uclamp");
        let extras = root.join("extras");
        let uclamp = extras.join("uclamp");
        fs::create_dir_all(&uclamp).unwrap();
        let pf = extras.join("perfserv_freq");
        fs::write(
            &pf,
            "0 1800000 0 1800000 0 1800000 0 1800000 0 3000000 0 3000000",
        )
        .unwrap();
        fs::write(uclamp.join("cpu.uclamp.min"), "10.00").unwrap();
        fs::write(uclamp.join("cpu.uclamp.max"), "max").unwrap();

        let mut guard = SysfsGuard::with_paths(root.clone(), Some(pf.clone()), Some(uclamp.clone()));
        assert!(guard.capture());
        // Simulate kernel ignoring scaling_max_freq writes on both policies while keeping perfserv/uclamp writable
        guard.cpufreq_cap_ignored.insert(0, true);
        guard.cpufreq_cap_ignored.insert(4, true);

        let targets = [
            ClusterTarget {
                policy: 0,
                min_freq_khz: 300_000,
                max_freq_khz: 900_000,
            },
            ClusterTarget {
                policy: 4,
                min_freq_khz: 400_000,
                max_freq_khz: 1_500_000,
            },
        ];
        for _ in 0..5 {
            guard.apply_targets(&targets);
        }

        assert_eq!(
            guard.clobber_count(),
            0,
            "kernel-ignored scaling_max_freq must not generate fake clobbers"
        );
        assert_eq!(
            fs::read_to_string(&pf).unwrap().trim(),
            "4 0 1500000",
            "perfserv_freq receives <policy> 0 <hi>"
        );
        assert_eq!(fs::read_to_string(uclamp.join("cpu.uclamp.min")).unwrap().trim(), "0");
        assert_eq!(fs::read_to_string(uclamp.join("cpu.uclamp.max")).unwrap().trim(), "50");
        assert!(is_locked_readonly(&uclamp.join("cpu.uclamp.min")));
        assert!(is_locked_readonly(&uclamp.join("cpu.uclamp.max")));

        // Simulate external PowerHAL clobbering uclamp back to 30.00 / max
        unlock_writable(&uclamp.join("cpu.uclamp.min"));
        unlock_writable(&uclamp.join("cpu.uclamp.max"));
        fs::write(uclamp.join("cpu.uclamp.min"), "30.00").unwrap();
        fs::write(uclamp.join("cpu.uclamp.max"), "max").unwrap();
        guard.apply_targets(&targets);
        assert_eq!(fs::read_to_string(uclamp.join("cpu.uclamp.min")).unwrap().trim(), "0");
        assert_eq!(fs::read_to_string(uclamp.join("cpu.uclamp.max")).unwrap().trim(), "50");
        assert!(is_locked_readonly(&uclamp.join("cpu.uclamp.min")));
        assert!(is_locked_readonly(&uclamp.join("cpu.uclamp.max")));

        assert!(guard.restore());
        assert!(!is_locked_readonly(&uclamp.join("cpu.uclamp.min")));
        assert!(!is_locked_readonly(&uclamp.join("cpu.uclamp.max")));
        assert_eq!(fs::read_to_string(uclamp.join("cpu.uclamp.min")).unwrap().trim(), "10.00");
        assert_eq!(fs::read_to_string(uclamp.join("cpu.uclamp.max")).unwrap().trim(), "max");
        assert_eq!(fs::read_to_string(&pf).unwrap().trim(), "4 0 3000000");
        let _ = fs::remove_dir_all(&root);
    }

    #[test]
    fn scales_and_restores_gpu_devfreq_max_freq() {
        let root = make_fake_cpu_root("gpu_devfreq");
        let gpu = root.join("gpu_devfreq");
        fs::create_dir_all(&gpu).unwrap();
        fs::write(
            gpu.join("available_frequencies"),
            "260000000 400000000 598000000 800000000 1000000000",
        )
        .unwrap();
        fs::write(gpu.join("max_freq"), "1000000000").unwrap();

        let mut guard = SysfsGuard::with_all_paths(root.clone(), None, None, Some(gpu.clone()));
        assert!(guard.capture());

        guard.apply_gpu_ratio(0.50);
        assert_eq!(
            fs::read_to_string(gpu.join("max_freq")).unwrap().trim(),
            "598000000"
        );

        guard.apply_gpu_ratio(1.0);
        assert_eq!(
            fs::read_to_string(gpu.join("max_freq")).unwrap().trim(),
            "1000000000"
        );

        guard.apply_gpu_ratio(0.25);
        assert_eq!(
            fs::read_to_string(gpu.join("max_freq")).unwrap().trim(),
            "400000000"
        );

        assert!(guard.restore());
        assert_eq!(
            fs::read_to_string(gpu.join("max_freq")).unwrap().trim(),
            "1000000000"
        );
        let _ = fs::remove_dir_all(&root);
    }
}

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

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct CpuFreqSnapshot {
    pub policy: i32,
    pub governor: Option<String>,
    pub min_freq_khz: Option<u64>,
    pub max_freq_khz: Option<u64>,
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

#[derive(Debug)]
pub struct SysfsGuard {
    root: PathBuf,
    snapshots: BTreeMap<i32, CpuFreqSnapshot>,
    applied_cache: BTreeMap<i32, (u64, u64)>,
    schedutil_set: BTreeMap<i32, bool>,
    clobber_count: u64,
}

impl Default for SysfsGuard {
    fn default() -> Self {
        Self::new()
    }
}

impl SysfsGuard {
    pub fn new() -> Self {
        Self::with_root(PathBuf::from(DEFAULT_CPU_SYSFS_ROOT))
    }

    pub fn with_root(root: PathBuf) -> Self {
        Self {
            root,
            snapshots: BTreeMap::new(),
            applied_cache: BTreeMap::new(),
            schedutil_set: BTreeMap::new(),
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
        self.schedutil_set.clear();
    }

    pub fn capture(&mut self) -> bool {
        if self.is_active() {
            return true;
        }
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
            let avail_govs =
                read_trimmed_string(&path.join("scaling_available_governors")).unwrap_or_default();
            let supports_schedutil = avail_govs.split_whitespace().any(|g| g == "schedutil");

            if governor.is_some() || min_freq_khz.is_some() || max_freq_khz.is_some() {
                self.snapshots.insert(
                    policy,
                    CpuFreqSnapshot {
                        policy,
                        governor,
                        min_freq_khz,
                        max_freq_khz,
                        supports_schedutil,
                    },
                );
            }
        }

        !self.snapshots.is_empty()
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
            let Some(snap) = self.snapshots.get(&target.policy) else {
                continue;
            };
            let policy_dir = cpufreq_dir.join(format!("policy{}", target.policy));
            let gov_path = policy_dir.join("scaling_governor");
            let min_path = policy_dir.join("scaling_min_freq");
            let max_path = policy_dir.join("scaling_max_freq");

            if snap.supports_schedutil {
                let was_set = self.schedutil_set.get(&target.policy).copied().unwrap_or(false);
                let gov_matches = read_trimmed_string(&gov_path).as_deref() == Some("schedutil");
                if was_set && !gov_matches {
                    self.clobber_count = self.clobber_count.saturating_add(1);
                }
                if !(was_set && gov_matches) && write_sysfs(&gov_path, "schedutil") {
                    self.schedutil_set.insert(target.policy, true);
                }
            }

            let lo = target.min_freq_khz.min(target.max_freq_khz);
            let hi = target.max_freq_khz.max(target.min_freq_khz);
            let cached = self.applied_cache.get(&target.policy).copied();
            let cur_max = read_trimmed_u64(&max_path);
            let ro_ok = is_locked_readonly(&max_path);

            // Only count a real upward clobber (external daemon raised max above FAS ceiling).
            // Never fight kernel thermal throttling (cur_max < prev_hi) or touch-boost min_freq.
            if let Some((_, prev_hi)) = cached {
                if let Some(actual_max) = cur_max {
                    if actual_max > prev_hi {
                        self.clobber_count = self.clobber_count.saturating_add(1);
                    }
                }
            }

            let max_already_enforced = cached.map(|(_, prev_hi)| prev_hi) == Some(hi)
                && cur_max.map(|actual| actual <= hi).unwrap_or(false)
                && ro_ok;
            if max_already_enforced {
                continue;
            }

            let prev_hi = cached
                .map(|(_, h)| h)
                .or(snap.max_freq_khz)
                .unwrap_or(hi);

            let lo_s = lo.to_string();
            let hi_s = hi.to_string();
            let raising = hi >= prev_hi;

            if sync_ppm {
                if let Some(&cluster) = cluster_indices.get(&target.policy) {
                    write_ppm_limits(cluster, lo, hi, raising);
                }
            }

            // Ensure scaling_min_freq is unlocked at idle floor on first apply, then leave it
            // writable so kernel schedutil/touch-boost never clash with FAS's max ceiling.
            if cached.is_none() {
                unlock_writable(&min_path);
                let _ = write_sysfs(&min_path, &lo_s);
            } else if let Some(cur_min) = read_trimmed_u64(&min_path) {
                if cur_min > hi {
                    let _ = write_sysfs(&min_path, &lo_s);
                }
            }

            let ok_max = write_sysfs(&max_path, &hi_s);
            if ok_max {
                lock_readonly(&max_path);
                self.applied_cache.insert(target.policy, (lo, hi));
            }
        }

        if sync_ppm {
            write_msm_perf_max(targets);
        }
    }

    pub fn restore(&mut self) -> bool {
        if !self.is_active() {
            return false;
        }
        let cpufreq_dir = self.root.join("cpufreq");
        let snapshots = std::mem::take(&mut self.snapshots);
        self.applied_cache.clear();
        self.schedutil_set.clear();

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
        true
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
}

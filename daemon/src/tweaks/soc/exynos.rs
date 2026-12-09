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

use super::SocProfile;
use std::fs;
use std::path::Path;

const GPU_DIRS: &[&str] = &["/sys/kernel/gpu", "/sys/devices/platform/gpu"];
const FREQ_TABLES: &[&str] = &["gpu_available_frequencies", "gpu_freq_table"];
const BUS_NEEDLES: &[&str] = &[
    "devfreq_mif",
    "devfreq_int",
    "devfreq_disp",
    "devfreq_memlat",
];
const EXYNOS_HOTPLUG_PATHS: &[&str] = &[
    "/sys/power/cpuhotplug/enabled",
    "/sys/devices/system/cpu/cpuhotplug/enabled",
];
const INPUT_BOOSTER_DIR: &str = "/sys/class/input_booster";

fn epic_node_paths(cluster: usize) -> (String, String) {
    (
        format!("/dev/cluster{}_freq_min", cluster),
        format!("/dev/cluster{}_freq_max", cluster),
    )
}

fn write_epic_node(path: &str, freq: u64) -> bool {
    if !Path::new(path).exists() {
        return false;
    }
    fs::write(path, freq.to_string().as_bytes()).is_ok()
}

fn apply_epic_cpu(profile: SocProfile) -> usize {
    let mut applied = 0;
    for (cluster, base) in crate::tweaks::engine::cpu_policy_dirs().iter().enumerate() {
        let (min_path, max_path) = epic_node_paths(cluster);
        if !Path::new(&min_path).exists() && !Path::new(&max_path).exists() {
            continue;
        }
        let Some((hw_min, hw_max, freqs)) = crate::tweaks::engine::hardware_limits(base) else {
            continue;
        };
        let (floor, cap) = match profile {
            SocProfile::Performance => (hw_max, hw_max),
            SocProfile::Lite => {
                let cap = crate::tweaks::engine::lite_cap(
                    hw_min,
                    hw_max,
                    crate::tweaks::engine::lite_cpu_freq_limit(),
                    &freqs,
                );
                (hw_min, cap)
            }
            SocProfile::Balance => (hw_min, hw_max),
            SocProfile::Eco => (hw_min, hw_min),
        };
        if matches!(profile, SocProfile::Eco | SocProfile::Lite) {
            applied += usize::from(write_epic_node(&min_path, floor));
            applied += usize::from(write_epic_node(&max_path, cap));
        } else {
            applied += usize::from(write_epic_node(&max_path, cap));
            applied += usize::from(write_epic_node(&min_path, floor));
        }
    }
    applied
}

pub(crate) fn enforce_lite_lock() {
    let pct = crate::tweaks::engine::lite_cpu_freq_limit();
    for (cluster, base) in crate::tweaks::engine::cpu_policy_dirs().iter().enumerate() {
        let (min_path, max_path) = epic_node_paths(cluster);
        if !Path::new(&min_path).exists() && !Path::new(&max_path).exists() {
            continue;
        }
        let Some((hw_min, hw_max, freqs)) = crate::tweaks::engine::hardware_limits(base) else {
            continue;
        };
        let cap = crate::tweaks::engine::lite_cap(hw_min, hw_max, pct, &freqs);
        let cur_min = super::read_node(&min_path).and_then(|v| v.parse::<u64>().ok());
        let cur_max = super::read_node(&max_path).and_then(|v| v.parse::<u64>().ok());
        if cur_min.map(|v| v > cap).unwrap_or(false) {
            let _ = write_epic_node(&min_path, hw_min);
        }
        if cur_max.map(|v| v > cap).unwrap_or(true) {
            let _ = write_epic_node(&max_path, cap);
        }
    }
}

fn enforce_epic_lock() {
    for (cluster, base) in crate::tweaks::engine::cpu_policy_dirs().iter().enumerate() {
        let (min_path, max_path) = epic_node_paths(cluster);
        if !Path::new(&min_path).exists() && !Path::new(&max_path).exists() {
            continue;
        }
        let Some((_, hw_max, _)) = crate::tweaks::engine::hardware_limits(base) else {
            continue;
        };
        let _ = write_epic_node(&max_path, hw_max);
        let _ = write_epic_node(&min_path, hw_max);
    }
}

fn apply_exynos_platform(perf: bool, mute_booster: bool) -> usize {
    let mut applied = 0;
    for path in EXYNOS_HOTPLUG_PATHS {
        if !Path::new(path).exists() {
            continue;
        }
        let ok = if perf {
            crate::tweaks::state::write_tracked_quiet(path, "0", true)
        } else {
            crate::tweaks::state::restore_path(path)
                || crate::tweaks::engine::write_sysfs_quiet(path, "1", false)
        };
        if ok {
            applied += 1;
        }
    }
    if let Ok(entries) = fs::read_dir(INPUT_BOOSTER_DIR) {
        for entry in entries.flatten() {
            let p = entry.path();
            if !p.is_file() {
                continue;
            }
            let path = p.to_string_lossy().into_owned();
            let ok = if mute_booster {
                crate::tweaks::engine::apply_tracked_quiet(&path, "0")
            } else {
                crate::tweaks::state::restore_path(&path)
            };
            if ok {
                applied += 1;
            }
        }
    }
    applied
}

fn gpu_dir() -> Option<&'static str> {
    GPU_DIRS.iter().copied().find(|dir| Path::new(dir).is_dir())
}

fn freq_table(dir: &str) -> Option<String> {
    FREQ_TABLES.iter().find_map(|name| {
        let path = format!("{}/{}", dir, name);
        Path::new(&path).exists().then_some(path)
    })
}

fn write_clock(dir: &str, primary: &str, fallback: &str, value: u64, lock: bool) -> usize {
    let writer: fn(&str, &str) -> bool = if lock { super::apply_node } else { super::write_node };
    let primary_path = format!("{}/{}", dir, primary);
    if Path::new(&primary_path).exists() {
        return usize::from(writer(&primary_path, &value.to_string()));
    }
    let fallback_path = format!("{}/{}", dir, fallback);
    usize::from(writer(&fallback_path, &value.to_string()))
}

fn apply_gpu(profile: SocProfile) -> usize {
    let Some(dir) = gpu_dir() else {
        return 0;
    };
    let Some(table) = freq_table(dir) else {
        return 0;
    };
    let values = super::read_frequencies(&table);
    let (Some(min), Some(max)) = (
        crate::tweaks::devfreq::min_frequency(&values),
        crate::tweaks::devfreq::max_frequency(&values),
    ) else {
        return 0;
    };
    let mid = crate::tweaks::devfreq::mid_frequency(&values).unwrap_or(min);
    let (max_target, min_target) = match profile {
        SocProfile::Lite => (max, mid),
        SocProfile::Balance => (max, min),
        SocProfile::Eco => (min, min),
        SocProfile::Performance => (max, max),
    };

    if matches!(profile, SocProfile::Performance) {
        let max_p = format!("{}/gpu_max_clock", dir);
        let max_path = if Path::new(&max_p).exists() {
            max_p
        } else {
            format!("{}/scaling_max_freq", dir)
        };
        let min_p = format!("{}/gpu_min_clock", dir);
        let min_path = if Path::new(&min_p).exists() {
            min_p
        } else {
            format!("{}/scaling_min_freq", dir)
        };
        let mut applied = usize::from(crate::tweaks::engine::apply_tracked(
            &max_path,
            &max_target.to_string(),
        ));
        let effective_max = super::read_node(&max_path)
            .and_then(|v| v.parse::<u64>().ok())
            .unwrap_or(max_target)
            .min(max_target);
        let effective_min = min_target.min(effective_max).max(min);
        applied += usize::from(crate::tweaks::engine::apply_tracked(
            &min_path,
            &effective_min.to_string(),
        ));
        return applied;
    }
    let lock = matches!(profile, SocProfile::Eco);
    let mut applied = 0;
    if matches!(profile, SocProfile::Eco) {
        applied += write_clock(dir, "gpu_min_clock", "scaling_min_freq", min_target, lock);
        applied += write_clock(dir, "gpu_max_clock", "scaling_max_freq", max_target, lock);
    } else {
        applied += write_clock(dir, "gpu_max_clock", "scaling_max_freq", max_target, lock);
        applied += write_clock(dir, "gpu_min_clock", "scaling_min_freq", min_target, lock);
    }
    applied
}

pub(crate) fn enforce_performance_lock() {
    enforce_epic_lock();
    let Some(dir) = gpu_dir() else {
        return;
    };
    let Some(table) = freq_table(dir) else {
        return;
    };
    let values = super::read_frequencies(&table);
    let Some(max) = crate::tweaks::devfreq::max_frequency(&values) else {
        return;
    };
    let max_str = max.to_string();
    for (primary, fallback) in [
        ("gpu_max_clock", "scaling_max_freq"),
        ("gpu_min_clock", "scaling_min_freq"),
    ] {
        let p = format!("{}/{}", dir, primary);
        let path = if Path::new(&p).exists() { p } else { format!("{}/{}", dir, fallback) };
        if Path::new(&path).exists()
            && super::read_node(&path).as_deref() != Some(max_str.as_str())
        {
            crate::tweaks::engine::write_sysfs_quiet(&path, &max_str, true);
        }
    }
}

fn mif(profile: SocProfile) -> usize {
    if crate::tweaks::mitigation::has("DISABLE_DDR_TWEAK") {
        return 0;
    }
    super::devfreq_group_profile(BUS_NEEDLES, profile)
}

pub(crate) fn frame_boost() -> usize {
    apply_epic_cpu(SocProfile::Performance)
        + apply_gpu(SocProfile::Performance)
        + mif(SocProfile::Performance)
}

pub(crate) fn frame_relax() -> usize {
    apply_epic_cpu(SocProfile::Balance)
        + apply_gpu(SocProfile::Balance)
        + mif(SocProfile::Balance)
}

pub fn apply(profile: SocProfile) -> usize {
    let mut applied = apply_epic_cpu(profile);
    applied += apply_exynos_platform(
        matches!(profile, SocProfile::Performance),
        matches!(profile, SocProfile::Performance | SocProfile::Lite),
    );
    let effective = if matches!(profile, SocProfile::Lite) {
        SocProfile::Balance
    } else {
        profile
    };
    applied += apply_gpu(effective);
    applied += super::mali::apply_power_policy(profile);
    applied += mif(effective);
    applied
}

#[cfg(test)]
mod tests {
    use super::{epic_node_paths, BUS_NEEDLES, FREQ_TABLES, GPU_DIRS};

    #[test]
    fn has_exynos_gpu_nodes() {
        assert!(GPU_DIRS.contains(&"/sys/kernel/gpu"));
        assert!(FREQ_TABLES.contains(&"gpu_available_frequencies"));
        assert!(FREQ_TABLES.contains(&"gpu_freq_table"));
        assert!(BUS_NEEDLES.contains(&"devfreq_mif"));
        assert!(BUS_NEEDLES.contains(&"devfreq_int"));
        assert_eq!(
            epic_node_paths(0),
            (
                "/dev/cluster0_freq_min".to_string(),
                "/dev/cluster0_freq_max".to_string()
            )
        );
    }
}

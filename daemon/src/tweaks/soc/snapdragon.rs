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

const KGSL_CANDIDATES: &[&str] = &["/sys/class/kgsl/kgsl-3d0", "/sys/class/kgsl/kgsl-2d0"];
const ADRENO_IDLER_DIR: &str = "/sys/module/adreno_idler/parameters";
const LPM_SLEEP_DISABLED_PATH: &str = "/sys/module/lpm_levels/parameters/sleep_disabled";
const LPM_PARAM_DIR: &str = "/sys/module/lpm_levels/parameters";
const METIS_PARAM_DIR: &str = "/sys/module/metis/parameters";
const PERFMGR_ENABLE_PATH: &str = "/sys/module/perfmgr/parameters/perfmgr_enable";
const MSM_PERF_DIRS: &[&str] = &[
    "/sys/module/msm_performance/parameters",
    "/sys/kernel/msm_performance/parameters",
];
const METIS_NODES: &[&str] = &[
    "cluaff_control",
    "mi_fboost_enable",
    "mi_freq_enable",
    "mi_link_enable",
    "mi_switch_enable",
    "mi_viptask",
    "mpc_fboost_enable",
    "vip_link_enable",
];
const DDR_NEEDLES: &[&str] = &["memlat", "latfloor", "ddr-lat", "llcc-ddr", "cpu-ddr"];
const BUS_COMPONENTS: &[&str] = &["DDR", "LLCC", "L3", "DDRQOS"];

fn policy_cpu_id(base: &str) -> Option<u32> {
    let last = base.rsplit('/').next()?;
    if let Some(n) = last.strip_prefix("policy") {
        return n.parse::<u32>().ok();
    }
    base.rsplit('/')
        .nth(1)
        .and_then(|seg| seg.strip_prefix("cpu"))
        .and_then(|n| n.parse::<u32>().ok())
}

fn msm_perf_cpu(profile: SocProfile) -> usize {
    let Some(dir) = MSM_PERF_DIRS
        .iter()
        .copied()
        .find(|d| Path::new(d).join("cpu_max_freq").exists())
    else {
        return 0;
    };
    let max_path = format!("{}/cpu_max_freq", dir);
    let min_path = format!("{}/cpu_min_freq", dir);
    let mut max_pairs = Vec::new();
    let mut min_pairs = Vec::new();

    for base in crate::tweaks::engine::cpu_policy_dirs() {
        let Some(cpu) = policy_cpu_id(&base) else {
            continue;
        };
        let Some((hw_min, hw_max, freqs)) = crate::tweaks::engine::hardware_limits(&base) else {
            continue;
        };
        match profile {
            SocProfile::Performance => {
                max_pairs.push(format!("{}:{}", cpu, hw_max));
                min_pairs.push(format!("{}:{}", cpu, hw_max));
            }
            SocProfile::Lite => {
                let cap = crate::tweaks::engine::lite_cap(
                    hw_min,
                    hw_max,
                    crate::tweaks::engine::lite_cpu_freq_limit(),
                    &freqs,
                );
                max_pairs.push(format!("{}:{}", cpu, cap));
                min_pairs.push(format!("{}:0", cpu));
            }
            SocProfile::Balance => {
                max_pairs.push(format!("{}:9999000", cpu));
                min_pairs.push(format!("{}:0", cpu));
            }
            SocProfile::Eco => {
                max_pairs.push(format!("{}:{}", cpu, hw_min));
                min_pairs.push(format!("{}:0", cpu));
            }
        }
    }
    if max_pairs.is_empty() {
        return 0;
    }

    let max_str = max_pairs.join(" ");
    let min_str = min_pairs.join(" ");
    let mut applied = 0;
    if matches!(profile, SocProfile::Performance) {
        if crate::tweaks::engine::apply_tracked_quiet(&max_path, &max_str) {
            applied += 1;
        }
        if crate::tweaks::engine::apply_tracked_quiet(&min_path, &min_str) {
            applied += 1;
        }
    } else if matches!(profile, SocProfile::Lite | SocProfile::Eco) {
        if crate::tweaks::engine::apply_tracked_quiet(&min_path, &min_str) {
            applied += 1;
        }
        if crate::tweaks::engine::apply_tracked_quiet(&max_path, &max_str) {
            applied += 1;
        }
    } else {
        if crate::tweaks::engine::write_sysfs_quiet(&max_path, &max_str, false) {
            applied += 1;
        }
        if crate::tweaks::engine::write_sysfs_quiet(&min_path, &min_str, false) {
            applied += 1;
        }
    }
    applied
}

fn msm_perf_exceeds_cap(content: &str, expected: &[(u32, u64)]) -> bool {
    let mut matched = false;
    for tok in content.split_whitespace() {
        let Some((cpu_s, freq_s)) = tok.split_once(':') else {
            continue;
        };
        let (Ok(cpu), Ok(cur)) = (cpu_s.parse::<u32>(), freq_s.parse::<u64>()) else {
            continue;
        };
        if let Some(&(_, cap)) = expected.iter().find(|(c, _)| *c == cpu) {
            matched = true;
            if cur > cap {
                return true;
            }
        }
    }
    !matched
}

pub(crate) fn enforce_lite_lock() {
    let Some(dir) = MSM_PERF_DIRS
        .iter()
        .copied()
        .find(|d| Path::new(d).join("cpu_max_freq").exists())
    else {
        return;
    };
    let max_path = format!("{}/cpu_max_freq", dir);
    let min_path = format!("{}/cpu_min_freq", dir);
    let pct = crate::tweaks::engine::lite_cpu_freq_limit();
    let mut caps = Vec::new();
    let mut max_pairs = Vec::new();
    let mut min_pairs = Vec::new();

    for base in crate::tweaks::engine::cpu_policy_dirs() {
        let Some(cpu) = policy_cpu_id(&base) else {
            continue;
        };
        let Some((hw_min, hw_max, freqs)) = crate::tweaks::engine::hardware_limits(&base) else {
            continue;
        };
        let cap = crate::tweaks::engine::lite_cap(hw_min, hw_max, pct, &freqs);
        caps.push((cpu, cap));
        max_pairs.push(format!("{}:{}", cpu, cap));
        min_pairs.push(format!("{}:0", cpu));
    }
    if caps.is_empty() {
        return;
    }

    let needs_write = super::read_node(&max_path)
        .map(|content| msm_perf_exceeds_cap(&content, &caps))
        .unwrap_or(true);
    if needs_write {
        let _ = crate::tweaks::engine::write_sysfs_quiet(&min_path, &min_pairs.join(" "), false);
        let _ = crate::tweaks::engine::write_sysfs_quiet(&max_path, &max_pairs.join(" "), false);
    }
}

fn walt_and_vendor_hooks(performance: bool, mute_boosters: bool) -> usize {
    let mut applied = 0;

    for (name, perf_val) in [
        ("lpm_ipi_prediction", "0"),
        ("lpm_prediction", "0"),
        ("bias_hyst", "2"),
    ] {
        let path = format!("{}/{}", LPM_PARAM_DIR, name);
        if !Path::new(&path).exists() {
            continue;
        }
        let ok = if performance {
            crate::tweaks::state::write_tracked_quiet(&path, perf_val, true)
        } else {
            crate::tweaks::state::restore_path(&path)
        };
        if ok {
            applied += 1;
        }
    }

    for dir in ["/proc/sys/walt", "/proc/sys/kernel"] {
        for (name, perf_val) in [
            ("sched_busy_hysteresis_enable_cpus", "255"),
            ("sched_busy_hyst_ns", "2000000"),
            ("sched_force_lb_enable", "0"),
        ] {
            let path = format!("{}/{}", dir, name);
            if !Path::new(&path).exists() {
                continue;
            }
            let ok = if performance {
                crate::tweaks::state::write_tracked_quiet(&path, perf_val, true)
            } else {
                crate::tweaks::state::restore_path(&path)
            };
            if ok {
                applied += 1;
            }
        }
    }

    let walt_boost = "/proc/sys/walt/sched_boost";
    if Path::new(walt_boost).exists() {
        let ok = if mute_boosters {
            crate::tweaks::engine::apply_tracked_quiet(walt_boost, "0")
        } else {
            crate::tweaks::state::restore_path(walt_boost)
        };
        if ok {
            applied += 1;
        }
    }

    if let Ok(entries) = fs::read_dir("/proc/sys/walt/input_boost") {
        for entry in entries.flatten() {
            let p = entry.path();
            if !p.is_file() {
                continue;
            }
            let path = p.to_string_lossy().into_owned();
            let ok = if mute_boosters {
                crate::tweaks::engine::apply_tracked_quiet(&path, "0")
            } else {
                crate::tweaks::state::restore_path(&path)
            };
            if ok {
                applied += 1;
            }
        }
    }

    if Path::new(METIS_PARAM_DIR).is_dir() {
        for name in METIS_NODES {
            let path = format!("{}/{}", METIS_PARAM_DIR, name);
            if !Path::new(&path).exists() {
                continue;
            }
            let ok = if mute_boosters {
                crate::tweaks::engine::apply_tracked_quiet(&path, "0")
            } else {
                crate::tweaks::state::restore_path(&path)
            };
            if ok {
                applied += 1;
            }
        }
    }

    if Path::new(PERFMGR_ENABLE_PATH).exists() {
        let ok = if mute_boosters {
            crate::tweaks::engine::apply_tracked_quiet(PERFMGR_ENABLE_PATH, "0")
        } else {
            crate::tweaks::state::restore_path(PERFMGR_ENABLE_PATH)
        };
        if ok {
            applied += 1;
        }
    }

    applied
}

fn bus_dcvs_subdirs_tune(base: &str, perf: bool) -> usize {
    let Ok(entries) = fs::read_dir(base) else {
        return 0;
    };
    let hw_max = super::read_node(&format!("{}/hw_max_freq", base)).or_else(|| {
        let freqs = super::read_frequencies(&format!("{}/available_frequencies", base));
        crate::tweaks::devfreq::max_frequency(&freqs).map(|v| v.to_string())
    });
    let mut applied = 0;
    for entry in entries.flatten() {
        let sub = entry.path();
        if !sub.is_dir() {
            continue;
        }
        let max_p = sub.join("max_freq");
        if !max_p.exists() {
            continue;
        }
        let path = max_p.to_string_lossy().into_owned();
        if perf {
            if let Some(ref max_val) = hw_max {
                if crate::tweaks::state::write_tracked_quiet(&path, max_val, true) {
                    applied += 1;
                }
            }
        } else if crate::tweaks::state::restore_path(&path) {
            applied += 1;
        }
    }
    applied
}

fn kgsl_base() -> Option<&'static str> {
    KGSL_CANDIDATES.iter().copied().find(|base| {
        Path::new(base).is_dir()
            && Path::new(base).join("devfreq").is_dir()
            && Path::new(base).join("num_pwrlevels").exists()
    })
}

fn kgsl_devfreq() -> Option<String> {
    KGSL_CANDIDATES
        .iter()
        .copied()
        .find(|base| Path::new(base).join("devfreq").is_dir())
        .map(|base| format!("{}/devfreq", base))
}

fn gpu_devfreq_profile(profile: SocProfile) -> usize {
    if kgsl_devfreq().is_some() {
        return 0;
    }
    super::find_devfreq(&["gpu", "kgsl"])
        .map(|base| super::devfreq_gpu_profile(&base, profile))
        .unwrap_or(0)
}

fn kgsl_node(name: &str) -> Option<String> {
    let base = kgsl_base()?;
    let path = format!("{}/{}", base, name);
    Path::new(&path).exists().then_some(path)
}

fn pwrlevel_bounds(count: u64, profile: SocProfile) -> Option<(u64, u64)> {
    if count == 0 {
        return None;
    }
    let lowest = count.saturating_sub(1);
    let bounds = match profile {
        SocProfile::Performance => (0, 0),
        SocProfile::Lite => ((count / 3).min(lowest), 0),
        SocProfile::Balance => (lowest, 0),
        SocProfile::Eco => (lowest, (count / 2).min(lowest)),
    };
    Some(bounds)
}

fn set_pwrlevels(profile: SocProfile) -> usize {
    let Some(base) = kgsl_base() else {
        return 0;
    };
    let Some(count) = fs::read_to_string(format!("{}/num_pwrlevels", base))
        .ok()
        .and_then(|value| value.trim().parse::<u64>().ok())
    else {
        return 0;
    };
    let Some((min_value, max_value)) = pwrlevel_bounds(count, profile) else {
        return 0;
    };
    let writer: fn(&str, &str) -> bool = match profile {
        SocProfile::Performance | SocProfile::Eco => super::apply_node,
        SocProfile::Balance | SocProfile::Lite => super::write_node,
    };
    let max_path = format!("{}/max_pwrlevel", base);
    let min_path = format!("{}/min_pwrlevel", base);
    let max_str = max_value.to_string();
    let min_str = min_value.to_string();
    if matches!(profile, SocProfile::Performance) {
        let mut applied = usize::from(crate::tweaks::engine::apply_tracked(&max_path, &max_str));
        let actual_max = super::read_node(&max_path)
            .and_then(|v| v.parse::<u64>().ok())
            .unwrap_or(max_value);
        let effective_min = min_value.max(actual_max);
        applied += usize::from(crate::tweaks::engine::apply_tracked(
            &min_path,
            &effective_min.to_string(),
        ));
        return applied;
    }
    let mut applied = 0;
    if matches!(profile, SocProfile::Eco) {
        if writer(&min_path, &min_str) {
            applied += 1;
        }
        if writer(&max_path, &max_str) {
            applied += 1;
        }
    } else {
        if writer(&max_path, &max_str) {
            applied += 1;
        }
        if writer(&min_path, &min_str) {
            applied += 1;
        }
    }
    applied
}

fn kgsl_flags(profile: SocProfile) -> usize {
    let is_perf = matches!(profile, SocProfile::Performance);
    let bus_split = if is_perf { "0" } else { "1" };
    let force_on = if is_perf { "1" } else { "0" };
    let throttling = if is_perf { "0" } else { "1" };

    let writer: fn(&str, &str) -> bool = if is_perf {
        super::apply_node
    } else {
        super::write_node
    };
    let mut applied = 0;
    for (name, val) in [
        ("bus_split", bus_split),
        ("force_clk_on", force_on),
        ("force_bus_on", force_on),
        ("force_rail_on", force_on),
        ("force_no_nap", force_on),
        ("throttling", throttling),
    ] {
        if let Some(path) = kgsl_node(name) {
            if writer(&path, val) {
                applied += 1;
            }
        }
    }
    if let Some(path) = kgsl_node("thermal_pwrlevel") {
        let ok = if is_perf {
            crate::tweaks::engine::apply_tracked_quiet(&path, "0")
        } else {
            crate::tweaks::state::restore_path(&path)
        };
        if ok {
            applied += 1;
        }
    }
    applied
}

fn adreno_idler(profile: SocProfile) -> usize {
    if !Path::new(ADRENO_IDLER_DIR).is_dir() {
        return 0;
    }
    let (active, diff, wait) = match profile {
        SocProfile::Performance => ("N", "10", "30"),
        SocProfile::Lite => ("Y", "15", "25"),
        SocProfile::Balance => ("Y", "20", "20"),
        SocProfile::Eco => ("Y", "35", "10"),
    };
    let mut applied = 0;
    for (name, val) in [
        ("adreno_idler_active", active),
        ("adreno_idler_downdifferential", diff),
        ("adreno_idler_idlewait", wait),
    ] {
        let writer: fn(&str, &str) -> bool = match profile {
            SocProfile::Performance | SocProfile::Eco => super::apply_node,
            SocProfile::Balance | SocProfile::Lite => super::write_node,
        };
        let path = format!("{}/{}", ADRENO_IDLER_DIR, name);
        if Path::new(&path).exists() && writer(&path, val) {
            applied += 1;
        }
    }
    applied
}

fn lpm_and_core_ctl(performance: bool, mute_boosters: bool) -> usize {
    let writer: fn(&str, &str) -> bool = if performance {
        super::apply_node
    } else {
        super::write_node
    };
    let mut applied = 0;
    if Path::new(LPM_SLEEP_DISABLED_PATH).exists() {
        let val = if performance { "1" } else { "0" };
        if writer(LPM_SLEEP_DISABLED_PATH, val) {
            applied += 1;
        }
    }
    let ctl_val = if performance { "0" } else { "1" };
    for cpu in 0..16 {
        let path = format!("/sys/devices/system/cpu/cpu{}/core_ctl/enable", cpu);
        if Path::new(&path).exists() && writer(&path, ctl_val) {
            applied += 1;
        }
    }
    applied += walt_and_vendor_hooks(performance, mute_boosters);
    applied
}

fn cpudcvs_eco(base: &str) -> usize {
    let values = super::read_frequencies(&format!("{}/available_frequencies", base));
    let Some(min) = crate::tweaks::devfreq::min_frequency(&values) else {
        return 0;
    };
    let value = min.to_string();
    usize::from(super::apply_node(&format!("{}/hw_min_freq", base), &value))
        + usize::from(super::apply_node(&format!("{}/hw_max_freq", base), &value))
}

fn ddr_profile(lite: bool) -> usize {
    if crate::tweaks::mitigation::has("DISABLE_DDR_TWEAK") {
        return 0;
    }
    let mut applied = 0;
    for base in super::devfreq_matching(DDR_NEEDLES) {
        applied += if lite {
            super::devfreq_mid_perf(&base)
        } else {
            super::devfreq_max_perf(&base)
        };
    }
    for component in BUS_COMPONENTS {
        let base = format!("/sys/devices/system/cpu/bus_dcvs/{}", component);
        if !Path::new(&base).is_dir() {
            continue;
        }
        applied += if lite {
            super::apply_profile_cpudcvs(&base, SocProfile::Lite)
        } else {
            super::apply_profile_cpudcvs(&base, SocProfile::Performance)
                + bus_dcvs_subdirs_tune(&base, true)
        };
    }
    applied
}

fn ddr_balance() -> usize {
    let mut applied = 0;
    for base in super::devfreq_matching(DDR_NEEDLES) {
        applied += super::devfreq_unlock(&base);
    }
    for component in BUS_COMPONENTS {
        let base = format!("/sys/devices/system/cpu/bus_dcvs/{}", component);
        if Path::new(&base).is_dir() {
            applied += super::apply_profile_cpudcvs(&base, SocProfile::Balance);
            applied += bus_dcvs_subdirs_tune(&base, false);
        }
    }
    applied
}

fn ddr_eco() -> usize {
    let mut applied = 0;
    for base in super::devfreq_matching(DDR_NEEDLES) {
        applied += super::devfreq_min_perf(&base);
    }
    for component in BUS_COMPONENTS {
        let base = format!("/sys/devices/system/cpu/bus_dcvs/{}", component);
        if Path::new(&base).is_dir() {
            applied += cpudcvs_eco(&base);
        }
    }
    applied
}

fn lite_profile() -> usize {
    let mut applied = ddr_balance() + gpu_devfreq_profile(SocProfile::Balance);
    if let Some(base) = kgsl_devfreq() {
        applied += super::devfreq_unlock(&base);
    }
    applied += set_pwrlevels(SocProfile::Balance);
    applied += kgsl_flags(SocProfile::Lite);
    applied += adreno_idler(SocProfile::Lite);
    applied += lpm_and_core_ctl(false, true);
    applied += msm_perf_cpu(SocProfile::Lite);
    applied
}

fn performance_profile() -> usize {
    let mut applied = ddr_profile(false) + gpu_devfreq_profile(SocProfile::Performance);
    if let Some(base) = kgsl_devfreq() {
        applied += super::devfreq_gpu_max_perf(&base);
    }
    applied += set_pwrlevels(SocProfile::Performance);
    applied += kgsl_flags(SocProfile::Performance);
    applied += adreno_idler(SocProfile::Performance);
    applied += lpm_and_core_ctl(true, true);
    applied += msm_perf_cpu(SocProfile::Performance);
    applied
}

fn balance_profile() -> usize {
    let mut applied = ddr_balance() + gpu_devfreq_profile(SocProfile::Balance);
    if let Some(base) = kgsl_devfreq() {
        applied += super::devfreq_unlock(&base);
    }
    applied += set_pwrlevels(SocProfile::Balance);
    applied += kgsl_flags(SocProfile::Balance);
    applied += adreno_idler(SocProfile::Balance);
    applied += lpm_and_core_ctl(false, false);
    applied += msm_perf_cpu(SocProfile::Balance);
    applied
}

fn powersave_profile() -> usize {
    if crate::tweaks::mitigation::has("QCOM_NO_GPU_POWERSAVE") {
        return ddr_eco() + lpm_and_core_ctl(false, false) + msm_perf_cpu(SocProfile::Eco);
    }
    let mut applied = ddr_eco() + gpu_devfreq_profile(SocProfile::Eco);
    if let Some(base) = kgsl_devfreq() {
        applied += super::devfreq_min_perf(&base);
    }
    applied += set_pwrlevels(SocProfile::Eco);
    applied += kgsl_flags(SocProfile::Eco);
    applied += adreno_idler(SocProfile::Eco);
    applied += lpm_and_core_ctl(false, false);
    applied += msm_perf_cpu(SocProfile::Eco);
    applied
}

pub(crate) fn enforce_performance_lock() {
    if let Some(base) = kgsl_base() {
        let max_path = format!("{}/max_pwrlevel", base);
        if super::read_node(&max_path).as_deref() != Some("0")
        {
            crate::tweaks::engine::write_sysfs_quiet(&max_path, "0", true);
        }
        let min_path = format!("{}/min_pwrlevel", base);
        let target_min = super::read_node(&max_path).unwrap_or_else(|| "0".to_string());
        if super::read_node(&min_path).as_deref() != Some(target_min.as_str()) {
            crate::tweaks::engine::write_sysfs_quiet(&min_path, &target_min, true);
        }
    }
    if let Some(base) = kgsl_devfreq().or_else(|| super::find_devfreq(&["gpu", "kgsl"])) {
        super::enforce_devfreq_max(&base);
    }
}

pub(crate) fn frame_boost() -> usize {
    let mut applied = ddr_profile(false) + gpu_devfreq_profile(SocProfile::Performance);
    if let Some(base) = kgsl_devfreq() {
        applied += super::devfreq_gpu_max_perf(&base);
    }
    applied += set_pwrlevels(SocProfile::Performance);
    applied += msm_perf_cpu(SocProfile::Performance);
    applied
}

pub(crate) fn frame_relax() -> usize {
    let mut applied = ddr_balance() + gpu_devfreq_profile(SocProfile::Balance);
    if let Some(base) = kgsl_devfreq() {
        applied += super::devfreq_unlock(&base);
    }
    applied += set_pwrlevels(SocProfile::Balance);
    applied += msm_perf_cpu(SocProfile::Balance);
    applied
}

pub fn apply(profile: SocProfile) -> usize {
    match profile {
        SocProfile::Lite => lite_profile(),
        SocProfile::Balance => balance_profile(),
        SocProfile::Eco => powersave_profile(),
        SocProfile::Performance => performance_profile(),
    }
}

#[cfg(test)]
mod tests {
    use super::{policy_cpu_id, pwrlevel_bounds, SocProfile, BUS_COMPONENTS, DDR_NEEDLES};

    #[test]
    fn covers_qualcomm_bus_components() {
        assert!(BUS_COMPONENTS.contains(&"DDR"));
        assert!(BUS_COMPONENTS.contains(&"LLCC"));
        assert!(BUS_COMPONENTS.contains(&"L3"));
        assert!(BUS_COMPONENTS.contains(&"DDRQOS"));
    }

    #[test]
    fn covers_qualcomm_latency_nodes() {
        assert!(DDR_NEEDLES.contains(&"memlat"));
        assert!(DDR_NEEDLES.contains(&"latfloor"));
        assert!(DDR_NEEDLES.contains(&"ddr-lat"));
    }

    #[test]
    fn computes_valid_kgsl_power_levels() {
        assert_eq!(pwrlevel_bounds(0, SocProfile::Performance), None);
        assert_eq!(pwrlevel_bounds(8, SocProfile::Performance), Some((0, 0)));
        assert_eq!(pwrlevel_bounds(8, SocProfile::Lite), Some((2, 0)));
        assert_eq!(pwrlevel_bounds(8, SocProfile::Balance), Some((7, 0)));
        assert_eq!(pwrlevel_bounds(8, SocProfile::Eco), Some((7, 4)));
        assert_eq!(
            policy_cpu_id("/sys/devices/system/cpu/cpufreq/policy4"),
            Some(4)
        );
        assert_eq!(
            policy_cpu_id("/sys/devices/system/cpu/cpu7/cpufreq"),
            Some(7)
        );
    }
}

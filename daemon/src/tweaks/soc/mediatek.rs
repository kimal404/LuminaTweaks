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
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::{Mutex, OnceLock};

const FPSGO_COMMON_DIR: &str = "/sys/kernel/fpsgo/common";
const FPSGO_FBT_DIR: &str = "/sys/kernel/fpsgo/fbt";
const FPSGO_FSTB_DIR: &str = "/sys/kernel/fpsgo/fstb";
const FPSGO_XGF_DIR: &str = "/sys/kernel/fpsgo/xgf";
const TASK_TURBO_FEATS_PATH: &str = "/sys/module/task_turbo/parameters/feats";
const GED_HAL_DIR: &str = "/sys/kernel/ged/hal";
const GED_PARAM_DIR: &str = "/sys/module/ged/parameters";
const GED_HAL_SAFE_NODES: &[&str] = &[
    "gx_game_mode",
    "gx_force_cpu_boost",
    "disp_dejitter",
    "gpu_boost_level",
    "custom_upbound_gpu_freq",
    "custom_boost_gpu_freq",
    "fastdvfs_mode",
];
const CCI_MODE_PATH: &str = "/proc/cpufreq/cpufreq_cci_mode";
const POWER_MODE_PATH: &str = "/proc/cpufreq/cpufreq_power_mode";
const DRAMBOOST_PATH: &str = "/sys/devices/platform/boot_dramboost/dramboost/dramboost";
const EAS_PATH: &str = "/sys/devices/system/cpu/eas/enable";
const GED_KPI_PATH: &str = "/sys/module/sspm_v3/holders/ged/parameters/is_GED_KPI_enabled";
const LEGACY_GPUFREQ_PATH: &str = "/proc/gpufreq/gpufreq_opp_freq";
const FIX_OPP_PATH: &str = "/proc/gpufreqv2/fix_target_opp_index";
const GPUFREQ_V2_TABLE: &str = "/proc/gpufreqv2/gpu_working_opp_table";
const GPUFREQ_V1_TABLE: &str = "/proc/gpufreq/gpufreq_opp_dump";
const POWER_LIMITED_PATH: &str = "/proc/gpufreq/gpufreq_power_limited";
const POWER_LIMITED_V2_PATHS: &[&str] = &[
    "/proc/gpufreqv2/power_limited",
    "/proc/gpufreqv2/gpufreq_power_limited",
];
const BATOC_PATH: &str = "/proc/mtk_batoc_throttling/battery_oc_protect_stop";
const HELIO_FORCE_PATH: &str = "/sys/kernel/helio-dvfsrc/dvfsrc_force_vcore_dvfs_opp";
const EARA_THERMAL_PATH: &str = "/sys/kernel/eara_thermal/enable";
const PPM_STATUS_PATH: &str = "/proc/ppm/policy_status";
const POWER_LIMIT_KEYS: &[&str] = &[
    "ignore_batt_oc",
    "ignore_batt_percent",
    "ignore_low_batt",
    "ignore_thermal_protect",
    "ignore_pbm_limited",
];
const PPM_ENABLED_PATH: &str = "/proc/ppm/enabled";
const SYSLIMITER_DISABLE_PATH: &str = "/proc/perfmgr/syslimiter/syslimiter_force_disable";
const COBRA_LIMIT_PATH: &str = "/proc/ppm/cobra_limit_to_budget";
const COBRA_BUDGET_PATH: &str = "/proc/ppm/cobra_budget_to_limit";
const MTK_CORE_CTL_POLICY_PATH: &str = "/sys/module/mtk_core_ctl/parameters/policy_enable";
const GPU_AGING_MODE_PATH: &str = "/proc/gpufreqv2/aging_mode";
const GPU_LIMIT_TABLE_V2_PATH: &str = "/proc/gpufreqv2/limit_table";
const GPU_LIMIT_TABLE_V1_PATH: &str = "/proc/gpufreq/gpufreq_limit_table";
const USRTCH_PATH: &str = "/proc/perfmgr/tchbst/user/usrtch";
const GPU_LIMIT_DISABLE_NAMES: &[&str] = &[
    "THERMAL_AP",
    "THERMAL_EB",
    "THERMAL_PROTECT",
    "BATT_OC",
    "BATT_PERCENT",
    "LOW_BATT",
    "PBM",
    "POWERHAL",
    "PEAK_POWER",
];
const PPM_LIMIT_POLICIES: &[&str] = &[
    "PTPOD",
    "UT",
    "FORCE_LIMIT",
    "PWR_THRO",
    "THERMAL",
    "DLPT",
    "USER_LIMIT",
    "LCM_OFF",
    "SYS_BOOST",
];
const PPM_DEFAULT_POLICIES: &[&str] = &[
    "FORCE_LIMIT",
    "PWR_THRO",
    "THERMAL",
    "DLPT",
    "HARD_USER_LIMIT",
    "USER_LIMIT",
];
const GPU_DEVFREQ_NEEDLES: &[&str] = &["mali", "gpufreq"];
const BUS_NEEDLES: &[&str] = &["ddr", "emi", "emc", "memlat"];

fn parse_opp_table(path: &str) -> Vec<(usize, u64)> {
    let Ok(content) = fs::read_to_string(path) else {
        return Vec::new();
    };
    content
        .lines()
        .filter_map(|line| {
            let index = line
                .split('[')
                .nth(1)?
                .split(']')
                .next()?
                .trim()
                .parse::<usize>()
                .ok()?;
            let after_freq = line
                .split("freq:")
                .nth(1)
                .or_else(|| line.split("freq =").nth(1))
                .or_else(|| line.split("freq=").nth(1))?;
            let freq = after_freq
                .split(',')
                .next()?
                .split_whitespace()
                .next()?
                .trim()
                .parse::<u64>()
                .ok()?;
            Some((index, freq))
        })
        .collect()
}

fn min_opp_index(table: &str) -> Option<usize> {
    parse_opp_table(table)
        .into_iter()
        .min_by_key(|(_, freq)| *freq)
        .map(|(index, _)| index)
}

fn max_opp_index(table: &str) -> Option<usize> {
    parse_opp_table(table)
        .into_iter()
        .max_by_key(|(_, freq)| *freq)
        .map(|(index, _)| index)
}

fn sustained_opp_index(table: &str) -> Option<usize> {
    let opps = parse_opp_table(table);
    let max_freq = opps.iter().map(|(_, freq)| *freq).max()?;
    let target = max_freq * 78 / 100;
    opps.iter()
        .min_by_key(|(_, freq)| freq.abs_diff(target))
        .map(|(index, _)| *index)
}

fn sustained_opp_freq(table: &str) -> Option<u64> {
    let opps = parse_opp_table(table);
    let max_freq = opps.iter().map(|(_, freq)| *freq).max()?;
    let target = max_freq * 78 / 100;
    opps.iter()
        .min_by_key(|(_, freq)| freq.abs_diff(target))
        .map(|(_, freq)| *freq)
}

fn first_opp_freq(table: &str) -> Option<u64> {
    parse_opp_table(table)
        .into_iter()
        .map(|(_, freq)| freq)
        .max()
}

fn last_opp_freq(table: &str) -> Option<u64> {
    parse_opp_table(table)
        .into_iter()
        .map(|(_, freq)| freq)
        .min()
}

fn ppm_policies(enabled: bool) -> usize {
    let Ok(content) = fs::read_to_string(PPM_STATUS_PATH) else {
        return 0;
    };
    let _ = crate::tweaks::engine::write_sysfs_quiet(PPM_ENABLED_PATH, "1", false);
    if !enabled {
        let mut cmds = Vec::new();
        for line in content.lines() {
            let Some(index) = line
                .split('[')
                .nth(1)
                .and_then(|rest| rest.split(']').next())
                .map(str::trim)
                .filter(|v| !v.is_empty())
            else {
                continue;
            };
            if line.contains("HARD_USER_LIMIT") {
                cmds.push(format!("{} 1", index));
            } else if PPM_LIMIT_POLICIES.iter().any(|p| line.contains(p)) {
                cmds.push(format!("{} 0", index));
            }
        }
        return crate::tweaks::engine::write_tracked_multi(PPM_STATUS_PATH, &cmds);
    }
    let mut applied = 0;
    for line in content.lines() {
        if !PPM_DEFAULT_POLICIES.iter().any(|p| line.contains(p)) {
            continue;
        }
        let Some(index) = line
            .split('[')
            .nth(1)
            .and_then(|rest| rest.split(']').next())
            .map(str::trim)
            .filter(|v| !v.is_empty())
        else {
            continue;
        };
        if super::write_node(PPM_STATUS_PATH, &format!("{} 1", index)) {
            applied += 1;
        }
    }
    applied
}

fn saved_gpu_limits() -> &'static Mutex<Vec<(String, usize, u8, u8)>> {
    static SAVED: OnceLock<Mutex<Vec<(String, usize, u8, u8)>>> = OnceLock::new();
    SAVED.get_or_init(|| Mutex::new(Vec::new()))
}

fn parse_gpu_limit_table(content: &str) -> Vec<(usize, String, u8, u8)> {
    let mut rows = Vec::new();
    for line in content.lines() {
        let parts: Vec<&str> = line.split_whitespace().collect();
        if parts.len() < 7 {
            continue;
        }
        let Ok(id) = parts[0]
            .trim_matches(|c| c == '[' || c == ']')
            .parse::<usize>()
        else {
            continue;
        };
        let name = parts[1].to_ascii_uppercase();
        let c_en = parts[5].parse::<u8>().unwrap_or(1);
        let f_en = parts[6].parse::<u8>().unwrap_or(1);
        rows.push((id, name, c_en, f_en));
    }
    rows
}

fn active_gpu_limit_table_path() -> Option<&'static str> {
    if Path::new(GPU_LIMIT_TABLE_V2_PATH).exists() {
        Some(GPU_LIMIT_TABLE_V2_PATH)
    } else if Path::new(GPU_LIMIT_TABLE_V1_PATH).exists() {
        Some(GPU_LIMIT_TABLE_V1_PATH)
    } else {
        None
    }
}

static GPU_LIMIT_TABLE_UNSUPPORTED: AtomicBool = AtomicBool::new(false);

fn gpu_limit_table(restore: bool) -> usize {
    if GPU_LIMIT_TABLE_UNSUPPORTED.load(Ordering::Relaxed) {
        return 0;
    }
    let Some(path) = active_gpu_limit_table_path() else {
        return 0;
    };
    let Ok(content) = fs::read_to_string(path) else {
        return 0;
    };
    let rows = parse_gpu_limit_table(&content);
    if rows.is_empty() {
        return 0;
    }

    if !restore {
        let targets: Vec<(usize, u8, u8)> = rows
            .iter()
            .filter(|(_, name, _, _)| GPU_LIMIT_DISABLE_NAMES.iter().any(|k| name == k))
            .map(|(id, _, c_en, f_en)| (*id, *c_en, *f_en))
            .collect();
        if targets.is_empty() {
            return 0;
        }

        if let Some((probe_id, _, _)) = targets.iter().copied().find(|(_, c, f)| *c != 0 || *f != 0) {
            let probe_cmd = format!("{} 0 0", probe_id);
            if !crate::tweaks::engine::write_sysfs_quiet(path, &probe_cmd, false) {
                GPU_LIMIT_TABLE_UNSUPPORTED.store(true, Ordering::Relaxed);
                return 0;
            }
            let effective = fs::read_to_string(path)
                .ok()
                .map(|after| {
                    parse_gpu_limit_table(&after)
                        .into_iter()
                        .any(|(id, _, c, f)| id == probe_id && (c == 0 || f == 0))
                })
                .unwrap_or(false);
            if !effective {
                GPU_LIMIT_TABLE_UNSUPPORTED.store(true, Ordering::Relaxed);
                return 0;
            }
        }

        let mut cmds = Vec::new();
        {
            let mut saved = saved_gpu_limits()
                .lock()
                .unwrap_or_else(|e| e.into_inner());
            for (id, c_en, f_en) in targets {
                if !saved.iter().any(|(p, sid, _, _)| p == path && *sid == id) {
                    saved.push((path.to_string(), id, c_en, f_en));
                }
                cmds.push(format!("{} 0 0", id));
            }
        }
        return crate::tweaks::engine::write_sysfs_multi(path, &cmds);
    }

    let entries: Vec<(usize, u8, u8)> = {
        let mut saved = saved_gpu_limits()
            .lock()
            .unwrap_or_else(|e| e.into_inner());
        let mut out = Vec::new();
        saved.retain(|(p, id, c_en, f_en)| {
            if p == path {
                out.push((*id, *c_en, *f_en));
                false
            } else {
                true
            }
        });
        out
    };

    let mut applied = 0;
    if !entries.is_empty() {
        for (id, c_en, f_en) in entries {
            let cmd = format!("{} {} {}", id, c_en, f_en);
            if crate::tweaks::engine::write_sysfs_quiet(path, &cmd, false) {
                applied += 1;
            }
        }
    } else {
        for (id, name, c_en, f_en) in &rows {
            if GPU_LIMIT_DISABLE_NAMES.iter().any(|k| name == k) && (*c_en == 0 || *f_en == 0) {
                let cmd = format!("{} 1 1", id);
                if crate::tweaks::engine::write_sysfs_quiet(path, &cmd, false) {
                    applied += 1;
                }
            }
        }
    }
    applied
}

fn mtk_extra_limiters(perf: bool) -> usize {
    let mut applied = 0;
    let writer: fn(&str, &str) -> bool = if perf {
        super::apply_node
    } else {
        super::write_node
    };
    for (path, val) in [
        (SYSLIMITER_DISABLE_PATH, if perf { "1" } else { "0" }),
        (COBRA_LIMIT_PATH, if perf { "0" } else { "1" }),
        (COBRA_BUDGET_PATH, if perf { "0" } else { "1" }),
        (MTK_CORE_CTL_POLICY_PATH, if perf { "0" } else { "1" }),
    ] {
        if Path::new(path).exists() && writer(path, val) {
            applied += 1;
        }
    }
    if perf && Path::new(GPU_AGING_MODE_PATH).exists() && super::apply_node(GPU_AGING_MODE_PATH, "disable") {
        applied += 1;
    }
    if Path::new(USRTCH_PATH).exists() {
        let val = if perf { "enable 0" } else { "enable 1" };
        let ok = if perf {
            crate::tweaks::state::write_tracked_quiet(USRTCH_PATH, val, true)
        } else {
            crate::tweaks::engine::write_sysfs_quiet(USRTCH_PATH, val, false)
        };
        if ok {
            applied += 1;
        }
    }
    applied += gpu_limit_table(!perf);
    let ctl_val = if perf { "0" } else { "1" };
    for cpu in 0..16 {
        let path = format!("/sys/devices/system/cpu/cpu{}/core_ctl/enable", cpu);
        if Path::new(&path).exists() && writer(&path, ctl_val) {
            applied += 1;
        }
    }
    for (name, val) in [
        ("thrm_enable", if perf { "0" } else { "1" }),
        ("thrm_temp_th", if perf { "300000" } else { "65" }),
        ("thrm_limit_cpu", "-1"),
        ("thrm_sub_cpu", "-1"),
    ] {
        let path = format!("{}/{}", FPSGO_FBT_DIR, name);
        if Path::new(&path).exists() && writer(&path, val) {
            applied += 1;
        }
    }
    applied
}

fn ged_hal_node(name: &str) -> Option<String> {
    if !GED_HAL_SAFE_NODES.contains(&name) {
        return None;
    }
    let path = format!("{}/{}", GED_HAL_DIR, name);
    Path::new(&path).exists().then_some(path)
}

fn ged_gpu_opp_bounds(profile: SocProfile) -> usize {
    if !matches!(profile, SocProfile::Balance) {
        return 0;
    }
    let min_opp = if Path::new("/proc/gpufreqv2").is_dir() {
        min_opp_index(GPUFREQ_V2_TABLE)
    } else {
        min_opp_index(GPUFREQ_V1_TABLE)
    };
    let mut applied = 0;
    if let Some(path) = ged_hal_node("custom_boost_gpu_freq") {
        let ok = crate::tweaks::state::restore_path(&path)
            || min_opp
                .map(|idx| super::write_node(&path, &idx.to_string()))
                .unwrap_or(false);
        if ok {
            applied += 1;
        }
    }
    applied
}

fn ged_parameters(profile: SocProfile) -> usize {
    let is_boost = matches!(profile, SocProfile::Performance | SocProfile::Lite);
    let is_peak = matches!(profile, SocProfile::Performance);
    let boost_flag = if is_boost { "1" } else { "0" };
    let peak_flag = if is_peak { "1" } else { "0" };
    let smart_flag = if matches!(profile, SocProfile::Eco) {
        "0"
    } else {
        "1"
    };
    let writer: fn(&str, &str) -> bool = match profile {
        SocProfile::Performance | SocProfile::Eco => super::apply_node,
        SocProfile::Balance | SocProfile::Lite => super::write_node,
    };
    let mut applied = 0;
    for (name, val) in [
        ("gx_game_mode", boost_flag),
        ("gx_3D_benchmark_on", peak_flag),
        ("ged_boost_enable", boost_flag),
        ("boost_gpu_enable", boost_flag),
        ("enable_gpu_boost", boost_flag),
        ("boost_extra", peak_flag),
        ("ged_smart_boost", smart_flag),
        ("gpu_dvfs_enable", "1"),
    ] {
        let path = format!("{}/{}", GED_PARAM_DIR, name);
        if Path::new(&path).exists() && writer(&path, val) {
            applied += 1;
        }
    }
    applied
}

fn apply_sugov_ext(profile: SocProfile) -> usize {
    let (up_us, down_us) = match profile {
        SocProfile::Performance => ("0", "4000"),
        SocProfile::Lite => ("500", "2500"),
        SocProfile::Balance => ("1000", "1000"),
        SocProfile::Eco => ("4000", "500"),
    };
    let mut applied = 0;
    for base in crate::tweaks::engine::cpu_policy_dirs() {
        let sugov_dir = format!("{}/sugov_ext", base);
        if !Path::new(&sugov_dir).is_dir() {
            continue;
        }
        let writer: fn(&str, &str) -> bool = match profile {
            SocProfile::Performance | SocProfile::Eco => super::apply_node,
            SocProfile::Balance | SocProfile::Lite => super::write_node,
        };
        if writer(&format!("{}/up_rate_limit_us", sugov_dir), up_us) {
            applied += 1;
        }
        if writer(&format!("{}/down_rate_limit_us", sugov_dir), down_us) {
            applied += 1;
        }
    }
    applied
}

fn fpsgo_tuning(profile: SocProfile) -> usize {
    let mut applied = 0;
    let (force_onoff, gpu_block, fbt_nodes, adopt_low_fps, xgf_uboost): (
        &str,
        &str,
        &[(&str, &str)],
        &str,
        &str,
    ) = match profile {
        SocProfile::Performance => (
            "0",
            "100",
            &[
                ("enable_ceiling", "0"),
                ("engine_cooler_enable", "0"),
                ("boost_ta", "1"),
                ("boost_VIP", "1"),
                ("ultra_rescue", "1"),
                ("rescue_enhance_f", "1"),
                ("bhr_opp", "1"),
                ("switch_idleprefer", "0"),
            ],
            "0",
            "1",
        ),
        SocProfile::Lite => (
            "1",
            "0",
            &[
                ("enable_ceiling", "1"),
                ("engine_cooler_enable", "1"),
                ("boost_ta", "0"),
                ("boost_VIP", "0"),
                ("ultra_rescue", "0"),
                ("rescue_enhance_f", "0"),
                ("bhr_opp", "5"),
                ("switch_idleprefer", "1"),
            ],
            "0",
            "0",
        ),
        SocProfile::Balance => (
            "2",
            "0",
            &[
                ("enable_ceiling", "1"),
                ("engine_cooler_enable", "1"),
                ("boost_ta", "0"),
                ("boost_VIP", "0"),
                ("ultra_rescue", "0"),
                ("rescue_enhance_f", "0"),
                ("bhr_opp", "5"),
                ("switch_idleprefer", "1"),
            ],
            "1",
            "0",
        ),
        SocProfile::Eco => (
            "0",
            "0",
            &[
                ("enable_ceiling", "1"),
                ("engine_cooler_enable", "1"),
                ("boost_ta", "0"),
                ("boost_VIP", "0"),
                ("ultra_rescue", "0"),
                ("rescue_enhance_f", "0"),
                ("bhr_opp", "8"),
                ("switch_idleprefer", "1"),
            ],
            "1",
            "0",
        ),
    };

    let writer: fn(&str, &str) -> bool = match profile {
        SocProfile::Performance | SocProfile::Eco => super::apply_node,
        SocProfile::Balance | SocProfile::Lite => super::write_node,
    };
    for (name, val) in [
        ("force_onoff", force_onoff),
        ("gpu_block_boost", gpu_block),
        (
            "fpsgo_enable",
            if matches!(profile, SocProfile::Performance | SocProfile::Eco) {
                "0"
            } else {
                "1"
            },
        ),
    ] {
        let path = format!("{}/{}", FPSGO_COMMON_DIR, name);
        if Path::new(&path).exists() && writer(&path, val) {
            applied += 1;
        }
    }

    for (name, val) in fbt_nodes {
        let path = format!("{}/{}", FPSGO_FBT_DIR, name);
        if Path::new(&path).exists() && writer(&path, val) {
            applied += 1;
        }
    }

    let adopt_path = format!("{}/adopt_low_fps", FPSGO_FSTB_DIR);
    if Path::new(&adopt_path).exists() && writer(&adopt_path, adopt_low_fps) {
        applied += 1;
    }

    let xgf_path = format!("{}/xgf_uboost", FPSGO_XGF_DIR);
    if Path::new(&xgf_path).exists() && writer(&xgf_path, xgf_uboost) {
        applied += 1;
    }

    applied
}

fn task_turbo(profile: SocProfile) -> usize {
    if !Path::new(TASK_TURBO_FEATS_PATH).exists() {
        return 0;
    }
    if matches!(profile, SocProfile::Balance) {
        if crate::tweaks::state::restore_path(TASK_TURBO_FEATS_PATH) {
            return 1;
        }
        return usize::from(crate::tweaks::engine::write_sysfs_quiet(
            TASK_TURBO_FEATS_PATH,
            "3",
            false,
        ));
    }
    let feats = match profile {
        SocProfile::Performance => "15",
        SocProfile::Lite => "11",
        SocProfile::Eco => "0",
        SocProfile::Balance => "3",
    };
    let lock = matches!(profile, SocProfile::Performance | SocProfile::Eco);
    usize::from(crate::tweaks::state::write_tracked_quiet(
        TASK_TURBO_FEATS_PATH,
        feats,
        lock,
    ))
}

fn power_limited(value: &str) -> usize {
    let mut applied = 0;
    for key in POWER_LIMIT_KEYS {
        if super::apply_node(POWER_LIMITED_PATH, &format!("{} {}", key, value)) {
            applied += 1;
        }
    }
    applied
}

fn dvfsrc_platform_nodes() -> Vec<String> {
    super::platform_matching(".dvfsrc")
        .into_iter()
        .map(|dir| format!("{}/helio-dvfsrc/dvfsrc_req_ddr_opp", dir))
        .filter(|path| Path::new(path).exists())
        .collect()
}

fn release_dvfsrc_node(path: &str) -> bool {
    if !Path::new(path).exists() {
        return false;
    }
    if crate::tweaks::state::restore_path(path) {
        return true;
    }
    crate::tweaks::engine::write_sysfs_quiet(path, "-1", false)
        || crate::tweaks::engine::write_sysfs_quiet(path, "255", false)
}

fn ddr_performance(lite: bool) -> usize {
    if crate::tweaks::mitigation::has("DISABLE_DDR_TWEAK") {
        return 0;
    }
    let mut applied = 0;
    if lite {
        if release_dvfsrc_node(HELIO_FORCE_PATH) {
            applied += 1;
        }
        for path in dvfsrc_platform_nodes() {
            if release_dvfsrc_node(&path) {
                applied += 1;
            }
        }
    } else {
        applied += usize::from(super::apply_node(HELIO_FORCE_PATH, "0"));
        for path in dvfsrc_platform_nodes() {
            if super::apply_node(&path, "0") {
                applied += 1;
            }
        }
    }
    if let Some(base) = super::find_devfreq(&["mtk-dvfsrc-devfreq"]) {
        applied += if lite {
            super::devfreq_mid_perf(&base)
        } else {
            super::devfreq_max_perf(&base)
        };
    }
    applied += super::devfreq_group_profile(
        BUS_NEEDLES,
        if lite {
            SocProfile::Lite
        } else {
            SocProfile::Performance
        },
    );
    applied
}

fn ddr_balance() -> usize {
    let mut applied = 0;
    if release_dvfsrc_node(HELIO_FORCE_PATH) {
        applied += 1;
    }
    for path in dvfsrc_platform_nodes() {
        if release_dvfsrc_node(&path) {
            applied += 1;
        }
    }
    if let Some(base) = super::find_devfreq(&["mtk-dvfsrc-devfreq"]) {
        applied += super::devfreq_unlock(&base);
    }
    applied += super::devfreq_group_profile(BUS_NEEDLES, SocProfile::Balance);
    applied
}

fn ddr_eco() -> usize {
    let mut applied = ddr_balance();
    if let Some(base) = super::find_devfreq(&["mtk-dvfsrc-devfreq"]) {
        applied += super::devfreq_profile(&base, SocProfile::Eco);
    }
    applied += super::devfreq_group_profile(BUS_NEEDLES, SocProfile::Eco);
    applied
}

fn gpu_devfreq_profile(profile: SocProfile) -> usize {
    super::find_devfreq(GPU_DEVFREQ_NEEDLES)
        .map(|base| super::devfreq_gpu_profile(&base, profile))
        .unwrap_or(0)
}

fn gpu_max_performance() -> usize {
    if Path::new("/proc/gpufreqv2").is_dir() {
        let _ = crate::tweaks::engine::write_sysfs_quiet(FIX_OPP_PATH, "-1", false);
        if let Some(index) = max_opp_index(GPUFREQ_V2_TABLE) {
            return usize::from(super::apply_node(FIX_OPP_PATH, &index.to_string()));
        }
    }
    let _ = crate::tweaks::engine::write_sysfs_quiet(LEGACY_GPUFREQ_PATH, "0", false);
    let Some(freq) = first_opp_freq(GPUFREQ_V1_TABLE) else {
        return 0;
    };
    usize::from(super::apply_node(LEGACY_GPUFREQ_PATH, &freq.to_string()))
}

fn gpu_sustained_performance() -> usize {
    if Path::new("/proc/gpufreqv2").is_dir() {
        if let Some(index) = sustained_opp_index(GPUFREQ_V2_TABLE) {
            return usize::from(super::apply_node(FIX_OPP_PATH, &index.to_string()));
        }
    }
    if let Some(freq) = sustained_opp_freq(GPUFREQ_V1_TABLE) {
        return usize::from(super::apply_node(LEGACY_GPUFREQ_PATH, &freq.to_string()));
    }
    gpu_devfreq_profile(SocProfile::Lite)
}

fn gpu_performance_or_devfreq() -> usize {
    let applied = gpu_max_performance();
    applied + gpu_devfreq_profile(SocProfile::Performance)
}

fn gpu_balance_or_devfreq() -> usize {
    let mut applied = 0;
    if super::write_node(LEGACY_GPUFREQ_PATH, "0") {
        applied += 1;
    }
    if super::write_node(FIX_OPP_PATH, "-1") {
        applied += 1;
    }
    applied + gpu_devfreq_profile(SocProfile::Balance)
}

fn gpu_eco_or_devfreq() -> usize {
    let mut applied = 0;
    if Path::new("/proc/gpufreqv2").is_dir() {
        if let Some(index) = min_opp_index(GPUFREQ_V2_TABLE) {
            if super::apply_node(FIX_OPP_PATH, &index.to_string()) {
                applied += 1;
            }
        }
    } else if let Some(freq) = last_opp_freq(GPUFREQ_V1_TABLE) {
        if super::apply_node(LEGACY_GPUFREQ_PATH, &freq.to_string()) {
            applied += 1;
        }
    }
    if applied > 0 {
        applied
    } else {
        gpu_devfreq_profile(SocProfile::Eco)
    }
}

fn performance_base_profile(lite: bool) -> usize {
    let profile = if lite {
        SocProfile::Lite
    } else {
        SocProfile::Performance
    };
    let mut applied = ppm_policies(lite);
    applied += fpsgo_tuning(profile);
    applied += task_turbo(profile);
    for (name, value) in [
        ("gx_game_mode", "1"),
        ("gx_force_cpu_boost", if lite { "0" } else { "1" }),
        ("disp_dejitter", "1"),
        ("gpu_boost_level", if lite { "1" } else { "2" }),
    ] {
        if let Some(path) = ged_hal_node(name) {
            if super::apply_node(&path, value) {
                applied += 1;
            }
        }
    }
    if !lite {
        if let Some(path) = ged_hal_node("fastdvfs_mode") {
            if super::apply_node(&path, "0") {
                applied += 1;
            }
        }
    }
    applied += ged_gpu_opp_bounds(profile);
    applied += ged_parameters(profile);
    for (path, value) in [
        (EAS_PATH, if lite { "2" } else { "0" }),
        (GED_KPI_PATH, "0"),
        (BATOC_PATH, if lite { "stop 0" } else { "stop 1" }),
        (EARA_THERMAL_PATH, if lite { "1" } else { "0" }),
    ] {
        if super::apply_node(path, value) {
            applied += 1;
        }
    }
    for path in POWER_LIMITED_V2_PATHS {
        if super::apply_node(path, if lite { "1" } else { "0" }) {
            applied += 1;
        }
    }
    applied += power_limited(if lite { "0" } else { "1" });
    applied += mtk_extra_limiters(!lite);
    applied += ddr_performance(lite);
    applied += apply_sugov_ext(profile);
    applied
}

fn performance_profile() -> usize {
    let mut applied = performance_base_profile(false);
    applied += usize::from(super::apply_node(CCI_MODE_PATH, "1"));
    applied += usize::from(super::apply_node(POWER_MODE_PATH, "3"));
    applied += usize::from(super::apply_node(DRAMBOOST_PATH, "1"));
    applied += gpu_performance_or_devfreq();
    applied += super::mali::apply_power_policy(SocProfile::Performance);
    applied
}

fn lite_profile() -> usize {
    let mut applied = ppm_policies(true);
    applied += fpsgo_tuning(SocProfile::Lite);
    applied += task_turbo(SocProfile::Balance);
    for (name, value) in [
        ("gx_game_mode", "1"),
        ("gx_force_cpu_boost", "0"),
        ("disp_dejitter", "1"),
        ("gpu_boost_level", "0"),
    ] {
        if let Some(path) = ged_hal_node(name) {
            if super::write_node(&path, value) {
                applied += 1;
            }
        }
    }
    applied += ged_gpu_opp_bounds(SocProfile::Balance);
    applied += ged_parameters(SocProfile::Balance);
    for (path, value) in [
        (CCI_MODE_PATH, "0"),
        (POWER_MODE_PATH, "0"),
        (DRAMBOOST_PATH, "0"),
        (EAS_PATH, "2"),
        (GED_KPI_PATH, "1"),
        (BATOC_PATH, "stop 0"),
        (EARA_THERMAL_PATH, "1"),
    ] {
        if super::write_node(path, value) {
            applied += 1;
        }
    }
    for path in POWER_LIMITED_V2_PATHS {
        if super::write_node(path, "1") {
            applied += 1;
        }
    }
    applied += power_limited("0");
    applied += mtk_extra_limiters(false);
    if Path::new(USRTCH_PATH).exists()
        && crate::tweaks::state::write_tracked_quiet(USRTCH_PATH, "enable 0", false)
    {
        applied += 1;
    }
    applied += gpu_balance_or_devfreq();
    applied += ddr_balance();
    applied += super::mali::apply_power_policy(SocProfile::Lite);
    applied += apply_sugov_ext(SocProfile::Lite);
    applied
}

fn balance_profile() -> usize {
    let mut applied = ppm_policies(true);
    applied += fpsgo_tuning(SocProfile::Balance);
    applied += task_turbo(SocProfile::Balance);
    for (name, value) in [
        ("gx_game_mode", "0"),
        ("gx_force_cpu_boost", "0"),
        ("disp_dejitter", "0"),
        ("gpu_boost_level", "0"),
    ] {
        if let Some(path) = ged_hal_node(name) {
            if super::write_node(&path, value) {
                applied += 1;
            }
        }
    }
    applied += ged_gpu_opp_bounds(SocProfile::Balance);
    applied += ged_parameters(SocProfile::Balance);
    for (path, value) in [
        (CCI_MODE_PATH, "0"),
        (POWER_MODE_PATH, "0"),
        (DRAMBOOST_PATH, "0"),
        (EAS_PATH, "2"),
        (GED_KPI_PATH, "1"),
    ] {
        if super::write_node(path, value) {
            applied += 1;
        }
    }
    for path in POWER_LIMITED_V2_PATHS {
        if super::write_node(path, "1") {
            applied += 1;
        }
    }
    applied += gpu_balance_or_devfreq();
    applied += power_limited("0");
    applied += super::mali::apply_power_policy(SocProfile::Balance);
    if super::write_node(BATOC_PATH, "stop 0") {
        applied += 1;
    }
    applied += mtk_extra_limiters(false);
    applied += ddr_balance();
    applied += apply_sugov_ext(SocProfile::Balance);
    if super::write_node(EARA_THERMAL_PATH, "1") {
        applied += 1;
    }
    applied
}

fn powersave_profile() -> usize {
    let mut applied = ppm_policies(true);
    applied += fpsgo_tuning(SocProfile::Eco);
    applied += task_turbo(SocProfile::Eco);
    applied += ged_gpu_opp_bounds(SocProfile::Eco);
    applied += ged_parameters(SocProfile::Eco);
    applied += usize::from(super::apply_node(POWER_MODE_PATH, "1"));
    applied += usize::from(super::apply_node(CCI_MODE_PATH, "0"));
    applied += usize::from(super::apply_node(DRAMBOOST_PATH, "0"));
    applied += usize::from(super::apply_node(EAS_PATH, "1"));
    applied += usize::from(super::apply_node(EARA_THERMAL_PATH, "1"));
    applied += gpu_eco_or_devfreq();
    applied += super::mali::apply_power_policy(SocProfile::Eco);
    applied += mtk_extra_limiters(false);
    applied += ddr_eco();
    applied += apply_sugov_ext(SocProfile::Eco);
    applied
}

fn gpufreqv2_locked_at(index: usize) -> bool {
    let Ok(status) = fs::read_to_string("/proc/gpufreqv2/gpufreq_status") else {
        return false;
    };
    let mut opp_ok = false;
    let mut fixed_ok = false;
    for line in status.lines() {
        let lower = line.to_ascii_lowercase();
        if lower.contains("oppidx") || lower.contains("cur_opp") {
            if line
                .split(|c: char| !c.is_ascii_digit())
                .filter(|s| !s.is_empty())
                .any(|tok| tok.parse::<usize>().ok() == Some(index))
            {
                opp_ok = true;
            }
        }
        if lower.contains("fix")
            && (lower.contains("enable") || lower.contains("on") || lower.contains("yes"))
        {
            fixed_ok = true;
        }
    }
    opp_ok && fixed_ok
}

pub(crate) fn enforce_performance_lock() {
    if Path::new("/proc/gpufreqv2").is_dir() {
        if let Some(index) = max_opp_index(GPUFREQ_V2_TABLE) {
            let idx_str = index.to_string();
            if !gpufreqv2_locked_at(index) {
                crate::tweaks::engine::write_sysfs_quiet(FIX_OPP_PATH, &idx_str, true);
            }
        }
    } else if let Some(freq) = first_opp_freq(GPUFREQ_V1_TABLE) {
        let freq_str = freq.to_string();
        if super::read_node(LEGACY_GPUFREQ_PATH).as_deref() != Some(freq_str.as_str()) {
            crate::tweaks::engine::write_sysfs_quiet(LEGACY_GPUFREQ_PATH, &freq_str, true);
        }
    }
    if let Some(base) = super::find_devfreq(GPU_DEVFREQ_NEEDLES) {
        super::enforce_devfreq_max(&base);
    }
}

pub(crate) fn frame_boost() -> usize {
    gpu_limit_table(false) + ddr_performance(false) + gpu_performance_or_devfreq()
}

pub(crate) fn frame_relax() -> usize {
    gpu_limit_table(true) + ddr_balance() + gpu_balance_or_devfreq()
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
    use super::{
        first_opp_freq, last_opp_freq, min_opp_index, parse_gpu_limit_table, parse_opp_table,
        sustained_opp_index, BUS_NEEDLES, GPU_DEVFREQ_NEEDLES, GPU_LIMIT_DISABLE_NAMES,
    };

    fn sample_table(name: &str) -> String {
        let dir = std::env::temp_dir().join(name);
        std::fs::write(
            &dir,
            "[00] freq: 1300000, volt: 93750, vsram: 93750\n[01] freq = 1040000, volt = 85000, vsram = 85000\n[02] freq: 780000, volt: 75000, vsram: 75000\n",
        )
        .unwrap();
        dir.to_string_lossy().into_owned()
    }

    #[test]
    fn parses_gpufreq_opp_table() {
        let path = sample_table("lumina_mtk_opp_table_parse");
        let opps = parse_opp_table(&path);
        assert_eq!(opps, vec![(0, 1300000), (1, 1040000), (2, 780000)]);
        let _ = std::fs::remove_file(path);
    }

    #[test]
    fn picks_opp_indices() {
        let path = sample_table("lumina_mtk_opp_table_indices");
        assert_eq!(min_opp_index(&path), Some(2));
        assert_eq!(sustained_opp_index(&path), Some(1));
        assert_eq!(first_opp_freq(&path), Some(1300000));
        assert_eq!(last_opp_freq(&path), Some(780000));
        let _ = std::fs::remove_file(path);
    }

    #[test]
    fn covers_mediatek_devfreq_nodes() {
        assert!(GPU_DEVFREQ_NEEDLES.contains(&"mali"));
        assert!(BUS_NEEDLES.contains(&"ddr"));
        assert!(BUS_NEEDLES.contains(&"emc"));
    }

    #[test]
    fn parses_gpufreqv2_limit_table_and_protects_critical_rows() {
        let sample = "\
[id]          [name]  [priority]  [ceiling]  [floor]  [c_enable]  [f_enable]
   0         SEGMENT           9          0       40           1           1
   2         GPM_3.0           7         -1       -1           1           1
   4      THERMAL_AP           6         21       -1           1           1
   6          SRAMRC           5         -1       -1           1           1
  12        POWERHAL           2         -1       40           1           1
  13          FIXCMD           2         -1       -1           1           1
";
        let rows = parse_gpu_limit_table(sample);
        assert_eq!(rows.len(), 6);
        let disabled: Vec<String> = rows
            .into_iter()
            .filter(|(_, name, _, _)| GPU_LIMIT_DISABLE_NAMES.contains(&name.as_str()))
            .map(|(_, name, _, _)| name)
            .collect();
        assert_eq!(disabled, vec!["THERMAL_AP", "POWERHAL"]);
    }
}

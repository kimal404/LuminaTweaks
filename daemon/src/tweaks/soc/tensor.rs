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
use std::path::Path;

const BUS_NEEDLES: &[&str] = &[
    "devfreq_mif",
    "devfreq_int",
    "devfreq_disp",
    "devfreq_memlat",
    "devfreq_bci",
];

fn gpu_dir() -> Option<String> {
    let candidates = super::platform_matching("mali");
    for base in candidates {
        if Path::new(&base).join("available_frequencies").exists() {
            return Some(base);
        }
    }
    if Path::new("/sys/kernel/gpu/gpu_available_frequencies").exists() {
        return Some("/sys/kernel/gpu".to_string());
    }
    super::mali_dir().filter(|base| Path::new(base).join("available_frequencies").exists())
}

fn write_clock(base: &str, primary: &str, fallback: &str, value: u64, lock: bool) -> usize {
    let writer: fn(&str, &str) -> bool = if lock { super::apply_node } else { super::write_node };
    let primary_path = format!("{}/{}", base, primary);
    if Path::new(&primary_path).exists() {
        return usize::from(writer(&primary_path, &value.to_string()));
    }
    let fallback_path = format!("{}/{}", base, fallback);
    usize::from(writer(&fallback_path, &value.to_string()))
}

fn apply_gpu(profile: SocProfile) -> usize {
    let Some(base) = gpu_dir() else {
        return super::mali::apply_power_policy(profile);
    };
    let freq_path = if Path::new(&format!("{}/available_frequencies", base)).exists() {
        format!("{}/available_frequencies", base)
    } else {
        format!("{}/gpu_available_frequencies", base)
    };
    let values = super::read_frequencies(&freq_path);
    let (Some(min), Some(max)) = (
        crate::tweaks::devfreq::min_frequency(&values),
        crate::tweaks::devfreq::max_frequency(&values),
    ) else {
        return super::mali::apply_power_policy(profile);
    };
    let mid = crate::tweaks::devfreq::mid_frequency(&values).unwrap_or(min);
    let (floor, cap) = match profile {
        SocProfile::Lite => (mid, max),
        SocProfile::Balance => (min, max),
        SocProfile::Eco => (min, min),
        SocProfile::Performance => (max, max),
    };

    let mut applied = 0;
    if matches!(profile, SocProfile::Performance) {
        let max_p = format!("{}/scaling_max_freq", base);
        let max_path = if Path::new(&max_p).exists() {
            max_p
        } else {
            format!("{}/gpu_max_clock", base)
        };
        let min_p = format!("{}/scaling_min_freq", base);
        let min_path = if Path::new(&min_p).exists() {
            min_p
        } else {
            format!("{}/gpu_min_clock", base)
        };
        applied += usize::from(crate::tweaks::engine::shield_apply(
            &max_path,
            &cap.to_string(),
        ));
        let effective_max = super::read_node(&max_path)
            .and_then(|v| v.parse::<u64>().ok())
            .unwrap_or(cap)
            .min(cap);
        let effective_min = floor.min(effective_max).max(min);
        applied += usize::from(crate::tweaks::engine::shield_apply(
            &min_path,
            &effective_min.to_string(),
        ));
    } else if matches!(profile, SocProfile::Eco) {
        applied += write_clock(&base, "scaling_min_freq", "gpu_min_clock", floor, true);
        applied += write_clock(&base, "scaling_max_freq", "gpu_max_clock", cap, true);
    } else {
        applied += write_clock(&base, "scaling_max_freq", "gpu_max_clock", cap, false);
        applied += write_clock(&base, "scaling_min_freq", "gpu_min_clock", floor, false);
    }
    applied += super::mali::apply_power_policy(profile);
    applied
}

pub(crate) fn enforce_performance_lock() {
    let Some(base) = gpu_dir() else {
        return;
    };
    let freq_path = if Path::new(&format!("{}/available_frequencies", base)).exists() {
        format!("{}/available_frequencies", base)
    } else {
        format!("{}/gpu_available_frequencies", base)
    };
    let values = super::read_frequencies(&freq_path);
    let Some(max) = crate::tweaks::devfreq::max_frequency(&values) else {
        return;
    };
    let max_str = max.to_string();
    for (primary, fallback) in [
        ("scaling_max_freq", "gpu_max_clock"),
        ("scaling_min_freq", "gpu_min_clock"),
    ] {
        let p = format!("{}/{}", base, primary);
        let path = if Path::new(&p).exists() { p } else { format!("{}/{}", base, fallback) };
        if Path::new(&path).exists()
            && !crate::tweaks::engine::is_shielded(&path)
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
    apply_gpu(SocProfile::Performance) + mif(SocProfile::Performance)
}

pub(crate) fn frame_relax() -> usize {
    apply_gpu(SocProfile::Balance) + mif(SocProfile::Balance)
}

pub fn apply(profile: SocProfile) -> usize {
    apply_gpu(profile) + mif(profile)
}

#[cfg(test)]
mod tests {
    use super::BUS_NEEDLES;

    #[test]
    fn covers_tensor_bus_nodes() {
        assert!(BUS_NEEDLES.contains(&"devfreq_mif"));
        assert!(BUS_NEEDLES.contains(&"devfreq_int"));
    }
}

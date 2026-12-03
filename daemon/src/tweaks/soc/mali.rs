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

use super::{apply_node, mali_dir, mali_power_policy, write_node, SocProfile};
use std::path::Path;

fn apply_dvfs_tuning(base: &str, profile: SocProfile) -> usize {
    let (period, hs_load) = match profile {
        SocProfile::Performance => ("10", "65"),
        SocProfile::Lite => ("20", "75"),
        SocProfile::Balance => ("50", "85"),
        SocProfile::Eco => ("100", "95"),
    };
    let writer: fn(&str, &str) -> bool = match profile {
        SocProfile::Performance | SocProfile::Eco => apply_node,
        SocProfile::Balance | SocProfile::Lite => write_node,
    };
    let mut applied = 0;
    let period_path = format!("{}/dvfs_period", base);
    if Path::new(&period_path).exists() && writer(&period_path, period) {
        applied += 1;
    }
    let load_path = format!("{}/highspeed_load", base);
    if Path::new(&load_path).exists() && writer(&load_path, hs_load) {
        applied += 1;
    }
    applied
}

pub fn apply_power_policy(profile: SocProfile) -> usize {
    let mut applied = mali_power_policy(profile);
    if let Some(base) = mali_dir() {
        applied += apply_dvfs_tuning(&base, profile);
    }
    applied
}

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

use serde::{Deserialize, Serialize};
use std::collections::{BTreeMap, BTreeSet};

pub const DEFAULT_FPS_GEARS: [u32; 5] = [30, 60, 90, 120, 144];
pub const DEFAULT_MARGIN_FPS: f64 = 3.0;
pub const DEFAULT_CORE_TEMP_THRESH_MC: i64 = 78_000;
pub const DEFAULT_FREQ_STEPS_BELOW: usize = 1;
pub const DEFAULT_POLL_INTERVAL_MS: u64 = 150;
pub const MIN_POLL_INTERVAL_MS: u64 = 80;
pub const MAX_POLL_INTERVAL_MS: u64 = 1_000;
pub const DEFAULT_CPU_CEIL: f64 = 1.0;
pub const MIN_CPU_CEIL: f64 = 0.45;

fn default_poll_interval_ms() -> u64 {
    DEFAULT_POLL_INTERVAL_MS
}

fn default_cpu_ceil() -> f64 {
    DEFAULT_CPU_CEIL
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum SchedulerMode {
    Static,
    Fas,
}

impl Default for SchedulerMode {
    fn default() -> Self {
        Self::Static
    }
}

impl SchedulerMode {
    pub fn from_token(raw: &str) -> Option<Self> {
        match raw.trim().to_ascii_lowercase().as_str() {
            "static" | "profile" | "default" => Some(Self::Static),
            "fas" | "adaptive" => Some(Self::Fas),
            _ => None,
        }
    }

    pub fn as_str(&self) -> &'static str {
        match self {
            Self::Static => "static",
            Self::Fas => "fas",
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum FasStatus {
    Disabled,
    WaitingGame,
    ActiveEbpf,
    ActiveFallback,
    PausedFreeform,
    PausedLoading,
    KernelUnsupported,
    Blacklisted,
}

impl Default for FasStatus {
    fn default() -> Self {
        Self::Disabled
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum FpsBackend {
    #[serde(rename = "ringbuf")]
    RingBuf,
    Perf,
    Tracefs,
    None,
}

impl Default for FpsBackend {
    fn default() -> Self {
        Self::None
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum CpuBackend {
    EbpfSched,
    Proc,
    None,
}

impl Default for CpuBackend {
    fn default() -> Self {
        Self::None
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum AttachDecision {
    Attach,
    SkipNotWhitelisted,
    SkipBlacklisted,
    SkipNoConsent,
    SkipModeStatic,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub struct GameFasOverride {
    pub enabled: bool,
    pub target_fps_gears: Vec<u32>,
    pub margin_fps: f64,
}

impl Default for GameFasOverride {
    fn default() -> Self {
        Self {
            enabled: true,
            target_fps_gears: DEFAULT_FPS_GEARS.to_vec(),
            margin_fps: DEFAULT_MARGIN_FPS,
        }
    }
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize, Default)]
#[serde(rename_all = "snake_case")]
pub struct FasTuningUpdate {
    #[serde(default)]
    pub core_temp_thresh_mc: Option<i64>,
    #[serde(default)]
    pub default_margin_fps: Option<f64>,
    #[serde(default)]
    pub poll_interval_ms: Option<u64>,
    #[serde(default)]
    pub default_cpu_ceil: Option<f64>,
    #[serde(default)]
    pub fallback_target_fps: Option<u32>,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub struct FasConfig {
    pub mode: SchedulerMode,
    pub risk_accepted: bool,
    pub whitelist: BTreeSet<String>,
    pub blacklist: BTreeSet<String>,
    pub default_gears: Vec<u32>,
    pub default_margin_fps: f64,
    pub core_temp_thresh_mc: i64,
    pub freq_range_steps_below: usize,
    #[serde(default = "default_poll_interval_ms")]
    pub poll_interval_ms: u64,
    #[serde(default = "default_cpu_ceil")]
    pub default_cpu_ceil: f64,
    #[serde(default)]
    pub fallback_target_fps: u32,
    pub overrides: BTreeMap<String, GameFasOverride>,
}

impl Default for FasConfig {
    fn default() -> Self {
        Self {
            mode: SchedulerMode::Static,
            risk_accepted: false,
            whitelist: BTreeSet::new(),
            blacklist: BTreeSet::new(),
            default_gears: DEFAULT_FPS_GEARS.to_vec(),
            default_margin_fps: DEFAULT_MARGIN_FPS,
            core_temp_thresh_mc: DEFAULT_CORE_TEMP_THRESH_MC,
            freq_range_steps_below: DEFAULT_FREQ_STEPS_BELOW,
            poll_interval_ms: DEFAULT_POLL_INTERVAL_MS,
            default_cpu_ceil: DEFAULT_CPU_CEIL,
            fallback_target_fps: 0,
            overrides: BTreeMap::new(),
        }
    }
}

impl FasConfig {
    pub fn clamped_poll_interval_ms(&self) -> u64 {
        self.poll_interval_ms
            .clamp(MIN_POLL_INTERVAL_MS, MAX_POLL_INTERVAL_MS)
    }

    pub fn clamped_cpu_ceil(&self) -> f64 {
        if self.default_cpu_ceil.is_finite() {
            self.default_cpu_ceil.clamp(MIN_CPU_CEIL, 1.0)
        } else {
            DEFAULT_CPU_CEIL
        }
    }

    pub fn gears_for<'a>(&'a self, pkg: &str) -> &'a [u32] {
        if let Some(ov) = self.overrides.get(pkg) {
            if !ov.target_fps_gears.is_empty() {
                return &ov.target_fps_gears;
            }
        }
        if self.default_gears.is_empty() {
            &DEFAULT_FPS_GEARS
        } else {
            &self.default_gears
        }
    }

    pub fn margin_for(&self, pkg: &str) -> f64 {
        let raw = self
            .overrides
            .get(pkg)
            .map(|ov| ov.margin_fps)
            .unwrap_or(self.default_margin_fps);
        if raw.is_finite() && raw >= 0.0 {
            raw
        } else {
            DEFAULT_MARGIN_FPS
        }
    }
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub struct FasDiagnostics {
    pub status: FasStatus,
    pub fps_backend: FpsBackend,
    pub cpu_backend: CpuBackend,
    pub target_fps: Option<u32>,
    pub perf_index: f64,
    pub attach_errors: u64,
    pub dropped_events: u64,
    #[serde(default)]
    pub governor_clobbers: u64,
    #[serde(default)]
    pub zero_frame_warning: bool,
    pub active_package: Option<String>,
    pub note: Option<String>,
}

impl Default for FasDiagnostics {
    fn default() -> Self {
        Self {
            status: FasStatus::Disabled,
            fps_backend: FpsBackend::None,
            cpu_backend: CpuBackend::None,
            target_fps: None,
            perf_index: 0.0,
            attach_errors: 0,
            dropped_events: 0,
            governor_clobbers: 0,
            zero_frame_warning: false,
            active_package: None,
            note: None,
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct FrameSample {
    pub pid: i32,
    pub frametime_ns: u64,
    pub timestamp_ns: u64,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ClusterSpec {
    pub policy: i32,
    pub freqs_khz: Vec<u64>,
    pub capacity: u32,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct ClusterTarget {
    pub policy: i32,
    pub min_freq_khz: u64,
    pub max_freq_khz: u64,
}

pub fn should_attach_uprobe(pkg: &str, cfg: &FasConfig) -> AttachDecision {
    if cfg.mode != SchedulerMode::Fas {
        return AttachDecision::SkipModeStatic;
    }
    if !cfg.risk_accepted {
        return AttachDecision::SkipNoConsent;
    }
    let clean = pkg.trim();
    if clean.is_empty() {
        return AttachDecision::SkipNotWhitelisted;
    }
    if cfg.blacklist.contains(clean) {
        return AttachDecision::SkipBlacklisted;
    }
    if !cfg.whitelist.contains(clean) {
        return AttachDecision::SkipNotWhitelisted;
    }
    if let Some(ov) = cfg.overrides.get(clean) {
        if !ov.enabled {
            return AttachDecision::SkipNotWhitelisted;
        }
    }
    AttachDecision::Attach
}

#[cfg(test)]
mod tests {
    use super::*;

    fn sample_config() -> FasConfig {
        let mut cfg = FasConfig::default();
        cfg.mode = SchedulerMode::Fas;
        cfg.risk_accepted = true;
        cfg.whitelist.insert("com.mobile.legends".to_string());
        cfg.blacklist.insert("id.co.bank.mobile".to_string());
        cfg
    }

    #[test]
    fn static_mode_never_attaches_uprobe() {
        let mut cfg = sample_config();
        cfg.mode = SchedulerMode::Static;
        assert_eq!(
            should_attach_uprobe("com.mobile.legends", &cfg),
            AttachDecision::SkipModeStatic
        );
    }

    #[test]
    fn missing_risk_consent_blocks_uprobe() {
        let mut cfg = sample_config();
        cfg.risk_accepted = false;
        assert_eq!(
            should_attach_uprobe("com.mobile.legends", &cfg),
            AttachDecision::SkipNoConsent
        );
    }

    #[test]
    fn blacklist_wins_even_when_package_is_whitelisted() {
        let mut cfg = sample_config();
        cfg.whitelist.insert("id.co.bank.mobile".to_string());
        assert_eq!(
            should_attach_uprobe("id.co.bank.mobile", &cfg),
            AttachDecision::SkipBlacklisted
        );
    }

    #[test]
    fn unlisted_app_is_skipped() {
        let cfg = sample_config();
        assert_eq!(
            should_attach_uprobe("com.whatsapp", &cfg),
            AttachDecision::SkipNotWhitelisted
        );
        assert_eq!(
            should_attach_uprobe("   ", &cfg),
            AttachDecision::SkipNotWhitelisted
        );
    }

    #[test]
    fn whitelisted_game_with_consent_attaches() {
        let cfg = sample_config();
        assert_eq!(
            should_attach_uprobe("com.mobile.legends", &cfg),
            AttachDecision::Attach
        );
    }

    #[test]
    fn removed_from_whitelist_skips_even_if_override_entry_remains_enabled() {
        let mut cfg = sample_config();
        cfg.overrides.insert(
            "com.mobile.legends".to_string(),
            GameFasOverride {
                enabled: true,
                ..Default::default()
            },
        );
        cfg.whitelist.remove("com.mobile.legends");
        assert_eq!(
            should_attach_uprobe("com.mobile.legends", &cfg),
            AttachDecision::SkipNotWhitelisted
        );
    }

    #[test]
    fn disabled_override_skips_attach() {
        let mut cfg = sample_config();
        cfg.overrides.insert(
            "com.mobile.legends".to_string(),
            GameFasOverride {
                enabled: false,
                ..Default::default()
            },
        );
        assert_eq!(
            should_attach_uprobe("com.mobile.legends", &cfg),
            AttachDecision::SkipNotWhitelisted
        );
    }

    #[test]
    fn diagnostics_and_config_roundtrip_json() {
        let cfg = sample_config();
        let json = serde_json::to_string(&cfg).expect("serialize config");
        let parsed: FasConfig = serde_json::from_str(&json).expect("deserialize config");
        assert_eq!(parsed.mode, SchedulerMode::Fas);
        assert!(parsed.risk_accepted);

        let diag = FasDiagnostics {
            status: FasStatus::ActiveEbpf,
            fps_backend: FpsBackend::RingBuf,
            cpu_backend: CpuBackend::EbpfSched,
            target_fps: Some(60),
            perf_index: 0.55,
            attach_errors: 0,
            dropped_events: 0,
            governor_clobbers: 2,
            zero_frame_warning: false,
            active_package: Some("com.mobile.legends".to_string()),
            note: None,
        };
        let d_json = serde_json::to_string(&diag).expect("serialize diag");
        assert!(d_json.contains("\"active_ebpf\""));
        assert!(d_json.contains("\"ringbuf\""));
        assert!(d_json.contains("\"ebpf_sched\""));
        assert!(d_json.contains("\"governor_clobbers\":2"));
    }
}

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

use crate::fas::buffer::{match_target_fps_top_down, FrameBuffer, LoadingGuard};
use crate::fas::cluster::{ClusterMapper, DEFAULT_FREQ_HYSTERESIS};
use crate::fas::controller::{
    is_gpu_bound, thermal_perf_ceil, CeilingValidator, GpuHeadroomController, PidController,
    PidParams, ThermalBrake, UclampPulseController, UclampPulseInput,
};
use crate::fas::ebpf_loader::FasEbpfHandle;
use crate::fas::sysfs_guard::{discover_clusters, SysfsGuard};
use crate::fas::types::{
    should_attach_uprobe, AttachDecision, ClusterSpec, CpuBackend, FasConfig, FasDiagnostics,
    FasStatus, FasTuningUpdate, FpsBackend, GameFasOverride, SchedulerMode, MIN_CPU_CEIL,
};
use serde::{Deserialize, Serialize};
use std::fs;
use std::path::{Path, PathBuf};

pub const DEFAULT_FAS_CONFIG_PATH: &str = "/data/adb/.config/lumina/fas.json";
pub const STALE_FRAME_TIMEOUT_MS: u64 = 2_000;
pub const ZERO_FRAME_WARN_MS: u64 = 3_000;
pub const FREEFORM_GRACE_MS: u64 = 5_000;
pub const DEFAULT_INIT_PERF_INDEX: f64 = 0.45;
pub const LOADING_PERF_INDEX: f64 = 0.50;
pub const CEILING_PROBE_FRAMES: u32 = 10;
pub const PROBE_ARM_DELTA: f64 = 0.008;

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub struct FasIpcSnapshot {
    pub scheduler_mode: SchedulerMode,
    pub fas_risk_accepted: bool,
    pub fas_status: FasStatus,
    pub fas_diag: FasDiagnostics,
}

impl Default for FasIpcSnapshot {
    fn default() -> Self {
        Self {
            scheduler_mode: SchedulerMode::Static,
            fas_risk_accepted: false,
            fas_status: FasStatus::Disabled,
            fas_diag: FasDiagnostics::default(),
        }
    }
}

#[derive(Debug, Clone)]
pub struct FasInput {
    pub now_ms: u64,
    pub screen_awake: bool,
    pub freeform_visible: bool,
    pub foreground_package: Option<String>,
    pub foreground_pid: i32,
    pub core_temp_mc: Option<i64>,
    pub gpu_load_pct: Option<f64>,
    pub fallback_frametimes_ns: Vec<u64>,
}

struct IngestedBatch {
    pkg: String,
    fps_backend: FpsBackend,
    cpu_backend: CpuBackend,
    frames_ns: Vec<u64>,
    cpu_util_max: Option<f64>,
}

enum IngestOutcome {
    EarlyExit(FasDiagnostics),
    Ready(IngestedBatch),
}

struct PolicyDecision {
    status: FasStatus,
    target_fps: Option<u32>,
    perf_index: f64,
    gpu_perf_index: f64,
    uclamp_pulse_pct: Option<u32>,
    should_apply_sysfs: bool,
    zero_frame_warning: bool,
    note: Option<String>,
}

pub struct FasEngine {
    config: FasConfig,
    config_path: Option<PathBuf>,
    buffer: FrameBuffer,
    loading_guard: LoadingGuard,
    pid: PidController,
    validator: CeilingValidator,
    unprobed_anchor: Option<(f64, f64)>,
    thermal_brake: ThermalBrake,
    gpu_ctrl: GpuHeadroomController,
    uclamp_pulse: UclampPulseController,
    mapper: ClusterMapper,
    sysfs_guard: SysfsGuard,
    ebpf: FasEbpfHandle,
    active_session_pkg: Option<String>,
    active_session_pid: i32,
    fallback_active: bool,
    last_frame_at_ms: Option<u64>,
    zero_frame_since_ms: Option<u64>,
    freeform_since_ms: Option<u64>,
    last_diag: FasDiagnostics,
    last_ebpf_frametimes_ms: Vec<f32>,
}

impl FasEngine {
    pub fn load_system() -> Self {
        let path = PathBuf::from(DEFAULT_FAS_CONFIG_PATH);
        let cfg = load_config_from(&path).unwrap_or_default();
        let clusters = discover_clusters();
        let sysfs = SysfsGuard::new();
        let ebpf = FasEbpfHandle::probe_system();
        let mut engine = Self::with_components(cfg, clusters, sysfs, ebpf);
        engine.config_path = Some(path);
        engine
    }

    pub fn with_components(
        config: FasConfig,
        clusters: Vec<ClusterSpec>,
        sysfs_guard: SysfsGuard,
        ebpf: FasEbpfHandle,
    ) -> Self {
        let initial_status = if config.mode == SchedulerMode::Fas && config.risk_accepted {
            FasStatus::WaitingGame
        } else {
            FasStatus::Disabled
        };
        let mut diag = FasDiagnostics::default();
        diag.status = initial_status;
        diag.cpu_backend = ebpf.cpu_backend();

        Self {
            config,
            config_path: None,
            buffer: FrameBuffer::new(144),
            loading_guard: LoadingGuard::default(),
            pid: PidController::new(PidParams::default(), DEFAULT_INIT_PERF_INDEX),
            validator: CeilingValidator::new(),
            unprobed_anchor: None,
            thermal_brake: ThermalBrake::default(),
            gpu_ctrl: GpuHeadroomController::new(),
            uclamp_pulse: UclampPulseController::new(),
            mapper: ClusterMapper::new(clusters, DEFAULT_FREQ_HYSTERESIS),
            sysfs_guard,
            ebpf,
            active_session_pkg: None,
            active_session_pid: 0,
            fallback_active: false,
            last_frame_at_ms: None,
            zero_frame_since_ms: None,
            freeform_since_ms: None,
            last_diag: diag,
            last_ebpf_frametimes_ms: Vec::new(),
        }
    }

    pub fn take_ebpf_frametimes_ms(&mut self) -> Vec<f32> {
        std::mem::take(&mut self.last_ebpf_frametimes_ms)
    }

    pub fn config(&self) -> &FasConfig {
        &self.config
    }

    pub fn config_mut(&mut self) -> &mut FasConfig {
        &mut self.config
    }

    pub fn diagnostics(&self) -> &FasDiagnostics {
        &self.last_diag
    }

    pub fn ipc_snapshot(&self) -> FasIpcSnapshot {
        FasIpcSnapshot {
            scheduler_mode: self.config.mode,
            fas_risk_accepted: self.config.risk_accepted,
            fas_status: self.last_diag.status,
            fas_diag: self.last_diag.clone(),
        }
    }

    pub fn is_controlling_sysfs(&self) -> bool {
        self.sysfs_guard.is_active()
    }

    pub fn is_ebpf_attached(&self) -> bool {
        self.ebpf.attached_pid().is_some()
    }

    pub fn is_uclamp_pulse_active(&self) -> bool {
        self.uclamp_pulse.is_active()
    }

    pub fn next_pulse_wake_in(&self, now_ms: u64) -> Option<std::time::Duration> {
        self.uclamp_pulse
            .next_wake_in_ms(now_ms)
            .map(std::time::Duration::from_millis)
    }

    pub fn push_simulated_frame_ns(&mut self, frametime_ns: u64) {
        self.ebpf.push_simulated_frame_ns(frametime_ns);
    }

    pub fn persist_config(&self) {
        let Some(ref path) = self.config_path else {
            return;
        };
        if let Some(parent) = path.parent() {
            let _ = fs::create_dir_all(parent);
        }
        let Ok(json) = serde_json::to_string_pretty(&self.config) else {
            return;
        };
        let tmp_path = path.with_extension("json.tmp");
        if fs::write(&tmp_path, json).is_ok() {
            if fs::rename(&tmp_path, path).is_err() {
                let _ = fs::remove_file(&tmp_path);
            }
        }
    }

    pub fn switch_mode(&mut self, mode: SchedulerMode) {
        self.ebpf.clear_attach_backoff();
        self.release_control();
        self.config.mode = mode;
        self.last_diag.status = if mode == SchedulerMode::Fas && self.config.risk_accepted {
            FasStatus::WaitingGame
        } else {
            FasStatus::Disabled
        };
        self.last_diag.fps_backend = FpsBackend::None;
        self.last_diag.target_fps = None;
        self.last_diag.perf_index = 0.0;
        self.last_diag.active_package = None;
        self.persist_config();
    }

    pub fn set_risk_accepted(&mut self, accepted: bool) {
        if !accepted {
            self.release_control();
        }
        self.config.risk_accepted = accepted;
        if !accepted {
            self.last_diag.status = FasStatus::Disabled;
            self.last_diag.note = Some("risk consent required".to_string());
        } else if self.config.mode == SchedulerMode::Fas
            && self.last_diag.status == FasStatus::Disabled
        {
            self.last_diag.status = FasStatus::WaitingGame;
            self.last_diag.note = None;
        }
        self.persist_config();
    }

    pub fn set_override(&mut self, pkg: String, ov: Option<GameFasOverride>) {
        let clean = pkg.trim().to_string();
        if clean.is_empty() {
            return;
        }
        match ov {
            Some(entry) => {
                if entry.enabled {
                    self.config.whitelist.insert(clean.clone());
                }
                self.config.overrides.insert(clean.clone(), entry);
            }
            None => {
                self.config.overrides.remove(&clean);
            }
        }
        if self.active_session_pkg.as_deref() == Some(clean.as_str())
            && should_attach_uprobe(&clean, &self.config) != AttachDecision::Attach
        {
            self.release_control();
        }
        self.persist_config();
    }

    pub fn set_whitelist(&mut self, pkg: &str, enabled: bool) {
        let clean = pkg.trim();
        if clean.is_empty() {
            return;
        }
        if enabled {
            self.config.whitelist.insert(clean.to_string());
            if let Some(ov) = self.config.overrides.get_mut(clean) {
                ov.enabled = true;
            }
        } else {
            self.config.whitelist.remove(clean);
            if let Some(ov) = self.config.overrides.get_mut(clean) {
                ov.enabled = false;
            }
            if self.active_session_pkg.as_deref() == Some(clean) {
                self.release_control();
            }
        }
        self.persist_config();
    }

    pub fn set_blacklist(&mut self, pkg: &str, blocked: bool) {
        let clean = pkg.trim();
        if clean.is_empty() {
            return;
        }
        if blocked {
            self.config.blacklist.insert(clean.to_string());
            if self.active_session_pkg.as_deref() == Some(clean) {
                self.release_control();
            }
        } else {
            self.config.blacklist.remove(clean);
        }
        self.persist_config();
    }

    pub fn set_tuning(&mut self, update: FasTuningUpdate) {
        if let Some(temp_mc) = update.core_temp_thresh_mc {
            if temp_mc == 0 || (55_000..=105_000).contains(&temp_mc) {
                self.config.core_temp_thresh_mc = temp_mc;
            }
        }
        if let Some(margin) = update.default_margin_fps {
            if margin.is_finite() {
                self.config.default_margin_fps = margin.clamp(0.0, 10.0);
            }
        }
        if let Some(poll_ms) = update.poll_interval_ms {
            self.config.poll_interval_ms = poll_ms.clamp(
                crate::fas::types::MIN_POLL_INTERVAL_MS,
                crate::fas::types::MAX_POLL_INTERVAL_MS,
            );
        }
        if let Some(ceil) = update.default_cpu_ceil {
            if ceil.is_finite() {
                self.config.default_cpu_ceil = ceil.clamp(MIN_CPU_CEIL, 1.0);
            }
        }
        if let Some(fallback_fps) = update.fallback_target_fps {
            self.config.fallback_target_fps = if fallback_fps == 0 {
                0
            } else {
                fallback_fps.clamp(24, 165)
            };
        }
        self.persist_config();
    }

    pub fn shutdown(&mut self) {
        self.release_control();
        self.last_diag.status = FasStatus::Disabled;
    }

    fn reset_session_math(&mut self) {
        self.buffer.clear();
        self.loading_guard.reset();
        self.pid.reset(DEFAULT_INIT_PERF_INDEX);
        self.validator.reset();
        self.unprobed_anchor = None;
        self.thermal_brake.reset();
        self.gpu_ctrl.reset();
        self.uclamp_pulse.reset();
        self.mapper.reset_hysteresis();
        self.last_frame_at_ms = None;
        self.zero_frame_since_ms = None;
        self.last_ebpf_frametimes_ms.clear();
    }

    pub fn release_control(&mut self) {
        self.ebpf.detach();
        let _ = self.sysfs_guard.restore();
        self.reset_session_math();
        self.fallback_active = false;
        self.active_session_pkg = None;
        self.active_session_pid = 0;
        self.freeform_since_ms = None;
    }

    pub fn reset_sysfs_state(&mut self) {
        self.uclamp_pulse.reset();
        if self.sysfs_guard.is_active() {
            let _ = self.sysfs_guard.restore();
        } else {
            self.sysfs_guard.clear_snapshot();
        }
        self.mapper.reset_hysteresis();
    }

    fn make_diag(
        &self,
        status: FasStatus,
        fps_backend: FpsBackend,
        target_fps: Option<u32>,
        perf_index: f64,
        active_package: Option<String>,
        note: Option<String>,
    ) -> FasDiagnostics {
        FasDiagnostics {
            status,
            fps_backend,
            cpu_backend: self.ebpf.cpu_backend(),
            target_fps,
            perf_index,
            attach_errors: self.ebpf.attach_errors(),
            dropped_events: self.ebpf.dropped_events(),
            governor_clobbers: self.sysfs_guard.clobber_count(),
            zero_frame_warning: false,
            active_package,
            note,
        }
    }

    fn ingest(&mut self, input: &FasInput) -> IngestOutcome {
        if self.config.mode != SchedulerMode::Fas {
            self.release_control();
            return IngestOutcome::EarlyExit(self.make_diag(
                FasStatus::Disabled,
                FpsBackend::None,
                None,
                0.0,
                None,
                None,
            ));
        }

        if !self.config.risk_accepted {
            self.release_control();
            return IngestOutcome::EarlyExit(self.make_diag(
                FasStatus::Disabled,
                FpsBackend::None,
                None,
                0.0,
                None,
                Some("risk consent required".to_string()),
            ));
        }

        if !input.screen_awake {
            self.release_control();
            return IngestOutcome::EarlyExit(self.make_diag(
                FasStatus::WaitingGame,
                FpsBackend::None,
                None,
                0.0,
                None,
                Some("screen off".to_string()),
            ));
        }

        let Some(raw_pkg) = input.foreground_package.as_deref() else {
            self.release_control();
            return IngestOutcome::EarlyExit(self.make_diag(
                FasStatus::WaitingGame,
                FpsBackend::None,
                None,
                0.0,
                None,
                None,
            ));
        };
        let pkg = raw_pkg.trim().to_string();

        match should_attach_uprobe(&pkg, &self.config) {
            AttachDecision::SkipModeStatic => {
                self.release_control();
                return IngestOutcome::EarlyExit(self.make_diag(
                    FasStatus::Disabled,
                    FpsBackend::None,
                    None,
                    0.0,
                    None,
                    None,
                ));
            }
            AttachDecision::SkipNoConsent => {
                self.release_control();
                return IngestOutcome::EarlyExit(self.make_diag(
                    FasStatus::Disabled,
                    FpsBackend::None,
                    None,
                    0.0,
                    None,
                    Some("risk consent required".to_string()),
                ));
            }
            AttachDecision::SkipBlacklisted => {
                self.release_control();
                return IngestOutcome::EarlyExit(self.make_diag(
                    FasStatus::Blacklisted,
                    FpsBackend::None,
                    None,
                    0.0,
                    Some(pkg),
                    Some("package is in dynamic anti-tamper blacklist".to_string()),
                ));
            }
            AttachDecision::SkipNotWhitelisted => {
                self.release_control();
                return IngestOutcome::EarlyExit(self.make_diag(
                    FasStatus::WaitingGame,
                    FpsBackend::None,
                    None,
                    0.0,
                    None,
                    None,
                ));
            }
            AttachDecision::Attach => {}
        }

        if input.foreground_pid <= 0 {
            self.release_control();
            return IngestOutcome::EarlyExit(self.make_diag(
                FasStatus::WaitingGame,
                FpsBackend::None,
                None,
                0.0,
                Some(pkg),
                Some("waiting for valid game PID".to_string()),
            ));
        }

        if self.active_session_pkg.as_deref() != Some(pkg.as_str()) {
            if self.active_session_pkg.is_some() || self.is_controlling_sysfs() {
                self.release_control();
            }
            self.active_session_pkg = Some(pkg.clone());
            self.active_session_pid = input.foreground_pid;
        } else if self.active_session_pid != input.foreground_pid && input.foreground_pid > 0 {
            self.active_session_pid = input.foreground_pid;
        }

        if input.freeform_visible {
            let since = *self.freeform_since_ms.get_or_insert(input.now_ms);
            if input.now_ms.saturating_sub(since) >= FREEFORM_GRACE_MS {
                let _ = self.sysfs_guard.restore();
                self.reset_session_math();
                return IngestOutcome::EarlyExit(self.make_diag(
                    FasStatus::PausedFreeform,
                    self.ebpf.fps_backend(),
                    None,
                    0.0,
                    Some(pkg),
                    Some("paused while freeform window is active".to_string()),
                ));
            }
        } else {
            self.freeform_since_ms = None;
        }

        match self.ebpf.attach_pid(input.foreground_pid) {
            Ok(fps_backend) => {
                self.fallback_active = false;
                let frames_ns = self.ebpf.drain_frames_ns();
                if matches!(fps_backend, FpsBackend::RingBuf | FpsBackend::Perf)
                    && !frames_ns.is_empty()
                {
                    self.last_ebpf_frametimes_ms.clear();
                    self.last_ebpf_frametimes_ms.extend(
                        frames_ns
                            .iter()
                            .map(|&ns| (ns as f64 / 1_000_000.0) as f32)
                            .filter(|ft| ft.is_finite() && (1.0..=500.0).contains(ft)),
                    );
                }
                let cpu_util_max = self.ebpf.sample_cpu_util_max(input.foreground_pid);
                IngestOutcome::Ready(IngestedBatch {
                    pkg,
                    fps_backend,
                    cpu_backend: self.ebpf.cpu_backend(),
                    frames_ns,
                    cpu_util_max,
                })
            }
            Err(reason) => {
                if !input.fallback_frametimes_ns.is_empty() {
                    self.fallback_active = true;
                    let cpu_util_max = self.ebpf.sample_cpu_util_max(input.foreground_pid);
                    IngestOutcome::Ready(IngestedBatch {
                        pkg,
                        fps_backend: FpsBackend::Tracefs,
                        cpu_backend: CpuBackend::Proc,
                        frames_ns: input.fallback_frametimes_ns.clone(),
                        cpu_util_max,
                    })
                } else if self.fallback_active {
                    let timed_out = self
                        .last_frame_at_ms
                        .map(|last| input.now_ms.saturating_sub(last) > STALE_FRAME_TIMEOUT_MS)
                        .unwrap_or(true);
                    if timed_out {
                        self.fallback_active = false;
                        let _ = self.sysfs_guard.restore();
                        self.reset_session_math();
                        IngestOutcome::EarlyExit(self.make_diag(
                            FasStatus::KernelUnsupported,
                            FpsBackend::None,
                            None,
                            0.0,
                            Some(pkg),
                            Some(reason),
                        ))
                    } else {
                        let cpu_util_max = self.ebpf.sample_cpu_util_max(input.foreground_pid);
                        IngestOutcome::Ready(IngestedBatch {
                            pkg,
                            fps_backend: FpsBackend::Tracefs,
                            cpu_backend: CpuBackend::Proc,
                            frames_ns: Vec::new(),
                            cpu_util_max,
                        })
                    }
                } else {
                    let _ = self.sysfs_guard.restore();
                    self.reset_session_math();
                    IngestOutcome::EarlyExit(self.make_diag(
                        FasStatus::KernelUnsupported,
                        FpsBackend::None,
                        None,
                        0.0,
                        Some(pkg),
                        Some(reason),
                    ))
                }
            }
        }
    }

    fn decide(&mut self, input: &FasInput, batch: &IngestedBatch) -> PolicyDecision {
        let mut accepted_count = 0usize;
        let mut rolled_back_this_tick = false;

        for &ft_ns in &batch.frames_ns {
            let was_loading = self.loading_guard.is_loading();
            let ft_ms = (ft_ns as f64) / 1_000_000.0;
            if (1_000_000..=500_000_000).contains(&ft_ns) {
                let now_loading = self.loading_guard.update(ft_ms);
                if was_loading && !now_loading {
                    // Purge heavy loading frames so gameplay gear matching starts clean
                    self.buffer.clear();
                    self.validator.reset();
                    self.unprobed_anchor = None;
                }
                if !now_loading {
                    if self.buffer.push(ft_ns) {
                        accepted_count += 1;
                        if let Some(rollback_perf) =
                            self.validator.observe_frame(ft_ms, input.now_ms)
                        {
                            self.pid.set_perf_index(rollback_perf);
                            self.pid.decay_positive_integral();
                            self.unprobed_anchor = None;
                            rolled_back_this_tick = true;
                        }
                    }
                } else {
                    accepted_count += 1;
                }
            }
        }

        let mut zero_frame_warning = false;
        let mut diag_note = None;

        if accepted_count > 0 {
            self.last_frame_at_ms = Some(input.now_ms);
            self.zero_frame_since_ms = None;
        } else {
            if matches!(
                batch.fps_backend,
                FpsBackend::RingBuf | FpsBackend::Perf
            ) {
                let since = *self.zero_frame_since_ms.get_or_insert(input.now_ms);
                if input.now_ms.saturating_sub(since) >= ZERO_FRAME_WARN_MS {
                    zero_frame_warning = true;
                    diag_note = Some(
                        "eBPF attached with 0 frames received (check target PID/symbol)"
                            .to_string(),
                    );
                }
            }
            if let Some(last_ms) = self.last_frame_at_ms {
                if input.now_ms.saturating_sub(last_ms) > STALE_FRAME_TIMEOUT_MS {
                    let _ = self.sysfs_guard.restore();
                    self.reset_session_math();
                    self.fallback_active = false;
                    let active_status = if batch.fps_backend == FpsBackend::Tracefs {
                        FasStatus::ActiveFallback
                    } else {
                        FasStatus::ActiveEbpf
                    };
                    return PolicyDecision {
                        status: active_status,
                        target_fps: None,
                        perf_index: 0.0,
                        gpu_perf_index: 1.0,
                        uclamp_pulse_pct: None,
                        should_apply_sysfs: false,
                        zero_frame_warning,
                        note: diag_note,
                    };
                }
            }
        }

        let base_active_status = if batch.fps_backend == FpsBackend::Tracefs {
            FasStatus::ActiveFallback
        } else {
            FasStatus::ActiveEbpf
        };

        if self.loading_guard.is_loading() {
            self.uclamp_pulse.abort(input.now_ms);
            self.pid.set_perf_index(LOADING_PERF_INDEX.min(self.config.clamped_cpu_ceil()));
            return PolicyDecision {
                status: FasStatus::PausedLoading,
                target_fps: None,
                perf_index: self.pid.perf_index(),
                gpu_perf_index: self.gpu_ctrl.perf_index(),
                uclamp_pulse_pct: None,
                should_apply_sysfs: true,
                zero_frame_warning: false,
                note: None,
            };
        }

        if !self.buffer.is_warm() {
            self.uclamp_pulse.abort(input.now_ms);
            return PolicyDecision {
                status: base_active_status,
                target_fps: None,
                perf_index: self.pid.perf_index(),
                gpu_perf_index: self.gpu_ctrl.perf_index(),
                uclamp_pulse_pct: None,
                should_apply_sysfs: false,
                zero_frame_warning,
                note: diag_note,
            };
        }

        let Some(avg_fps) = self.buffer.avg_fps() else {
            self.uclamp_pulse.abort(input.now_ms);
            return PolicyDecision {
                status: base_active_status,
                target_fps: None,
                perf_index: self.pid.perf_index(),
                gpu_perf_index: self.gpu_ctrl.perf_index(),
                uclamp_pulse_pct: None,
                should_apply_sysfs: false,
                zero_frame_warning,
                note: diag_note,
            };
        };

        let gears = self.config.gears_for(&batch.pkg);
        let matched_gear = match_target_fps_top_down(avg_fps, gears).or_else(|| {
            let fb = self.config.fallback_target_fps;
            if fb > 0 {
                Some(fb)
            } else {
                None
            }
        });
        let Some(matched_gear) = matched_gear else {
            self.uclamp_pulse.abort(input.now_ms);
            let _ = self.sysfs_guard.restore();
            return PolicyDecision {
                status: base_active_status,
                target_fps: None,
                perf_index: self.pid.perf_index(),
                gpu_perf_index: self.gpu_ctrl.perf_index(),
                uclamp_pulse_pct: None,
                should_apply_sysfs: false,
                zero_frame_warning,
                note: diag_note,
            };
        };

        let (thermal_offset, temp_ceil) = match input.core_temp_mc {
            Some(temp_mc) => (
                self.thermal_brake.update(
                    temp_mc,
                    self.config.core_temp_thresh_mc,
                    input.now_ms,
                ),
                thermal_perf_ceil(temp_mc, self.config.core_temp_thresh_mc),
            ),
            None => (0.0, 1.0),
        };
        let effective_ceil = temp_ceil.min(self.config.clamped_cpu_ceil());
        let effective_target_fps = ((matched_gear as f64) + thermal_offset).max(15.0);
        let margin = self.config.margin_for(&batch.pkg);

        let mut frame_missed = false;
        let gpu_bound = is_gpu_bound(input.gpu_load_pct, batch.cpu_util_max);
        let pulse_allowed = self.sysfs_guard.can_apply_uclamp_pulse(input.now_ms);
        let uclamp_pulse_pct;
        if accepted_count > 0 && !rolled_back_this_tick {
            if let Some(batch_ms) = self
                .buffer
                .short_avg_frametime_ms(accepted_count)
                .or_else(|| self.buffer.last_frametime_ms())
            {
                let prev_perf = self.pid.perf_index();
                let can_boost = self.validator.can_boost(input.now_ms);
                let is_probing = self.validator.is_probing();

                let (next_perf, raw_error) = self.pid.step_with_gpu(
                    batch_ms,
                    effective_target_fps,
                    margin,
                    batch.cpu_util_max,
                    input.gpu_load_pct,
                );
                frame_missed = raw_error > 0.015;

                uclamp_pulse_pct = self.uclamp_pulse.update(UclampPulseInput {
                    now_ms: input.now_ms,
                    raw_error,
                    frametime_ms: batch_ms,
                    accepted_frames: accepted_count,
                    has_new_frames: true,
                    active_allowed: pulse_allowed,
                    gpu_bound,
                    core_temp_mc: input.core_temp_mc,
                    core_temp_thresh_mc: self.config.core_temp_thresh_mc,
                });

                if next_perf > prev_perf {
                    if !can_boost || is_probing {
                        self.pid.set_perf_index(prev_perf);
                        self.pid.decay_positive_integral();
                    } else if uclamp_pulse_pct.is_some() {
                        self.unprobed_anchor = None;
                    } else {
                        let (anchor_perf, anchor_ms) =
                            *self.unprobed_anchor.get_or_insert((prev_perf, batch_ms));
                        if next_perf - anchor_perf >= PROBE_ARM_DELTA {
                            self.validator.begin_probe(
                                anchor_perf,
                                next_perf,
                                anchor_ms,
                                CEILING_PROBE_FRAMES,
                            );
                            self.unprobed_anchor = None;
                        }
                    }
                } else {
                    self.unprobed_anchor = None;
                }
            } else {
                uclamp_pulse_pct = self.uclamp_pulse.update(UclampPulseInput {
                    now_ms: input.now_ms,
                    raw_error: 0.0,
                    frametime_ms: 0.0,
                    accepted_frames: 0,
                    has_new_frames: false,
                    active_allowed: pulse_allowed,
                    gpu_bound,
                    core_temp_mc: input.core_temp_mc,
                    core_temp_thresh_mc: self.config.core_temp_thresh_mc,
                });
            }

            if self.validator.can_boost(input.now_ms) && !self.validator.is_probing() {
                let _ = self
                    .pid
                    .check_deadlock_rescue(avg_fps, effective_target_fps);
            }
        } else {
            uclamp_pulse_pct = self.uclamp_pulse.update(UclampPulseInput {
                now_ms: input.now_ms,
                raw_error: 0.0,
                frametime_ms: 0.0,
                accepted_frames: 0,
                has_new_frames: false,
                active_allowed: pulse_allowed,
                gpu_bound,
                core_temp_mc: input.core_temp_mc,
                core_temp_thresh_mc: self.config.core_temp_thresh_mc,
            });
        }

        if self.pid.perf_index() > effective_ceil {
            self.pid.set_perf_index(effective_ceil);
            self.pid.decay_positive_integral();
        }

        let gpu_perf_index = self
            .gpu_ctrl
            .update(input.gpu_load_pct, frame_missed, temp_ceil);

        PolicyDecision {
            status: base_active_status,
            target_fps: Some(matched_gear),
            perf_index: self.pid.perf_index(),
            gpu_perf_index,
            uclamp_pulse_pct,
            should_apply_sysfs: true,
            zero_frame_warning,
            note: diag_note,
        }
    }

    fn apply(&mut self, decision: &PolicyDecision, now_ms: u64) {
        if decision.should_apply_sysfs {
            let targets = self.mapper.map_perf_index_max_only(decision.perf_index);
            self.sysfs_guard.apply_targets(&targets);
            self.sysfs_guard.apply_gpu_ratio(decision.gpu_perf_index);
            let applied = self
                .sysfs_guard
                .apply_uclamp_pulse(decision.uclamp_pulse_pct, now_ms);
            if decision.uclamp_pulse_pct.is_some() && !applied {
                self.uclamp_pulse.abort(now_ms);
            }
        } else {
            self.sysfs_guard.apply_uclamp_pulse(None, now_ms);
        }
    }

    pub fn tick(&mut self, input: &FasInput) -> FasDiagnostics {
        let batch = match self.ingest(input) {
            IngestOutcome::EarlyExit(diag) => {
                self.last_diag = diag.clone();
                return diag;
            }
            IngestOutcome::Ready(b) => b,
        };

        let decision = self.decide(input, &batch);
        self.apply(&decision, input.now_ms);

        let diag = FasDiagnostics {
            status: decision.status,
            fps_backend: batch.fps_backend,
            cpu_backend: batch.cpu_backend,
            target_fps: decision.target_fps,
            perf_index: decision.perf_index,
            attach_errors: self.ebpf.attach_errors(),
            dropped_events: self.ebpf.dropped_events(),
            governor_clobbers: self.sysfs_guard.clobber_count(),
            zero_frame_warning: decision.zero_frame_warning,
            active_package: Some(batch.pkg),
            note: decision.note,
        };
        self.last_diag = diag.clone();
        diag
    }
}

impl Drop for FasEngine {
    fn drop(&mut self) {
        self.release_control();
    }
}

pub fn load_config_from(path: &Path) -> Option<FasConfig> {
    let raw = fs::read_to_string(path).ok()?;
    serde_json::from_str::<FasConfig>(&raw).ok()
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::fas::ebpf_loader::{EbpfSupport, FasEbpfHandle};
    use crate::fas::sysfs_guard::{discover_clusters_at, SysfsGuard};
    use crate::fas::types::{FasConfig, FasStatus, FpsBackend, SchedulerMode};
    use std::fs;
    use std::path::PathBuf;

    fn setup_fake_sysfs(tag: &str) -> PathBuf {
        let root = std::env::temp_dir().join(format!(
            "lumina_fas_engine_test_{}_{}",
            std::process::id(),
            tag
        ));
        let _ = fs::remove_dir_all(&root);
        let p0 = root.join("cpufreq/policy0");
        let cpu0 = root.join("cpu0");
        fs::create_dir_all(&p0).unwrap();
        fs::create_dir_all(&cpu0).unwrap();
        fs::write(p0.join("affected_cpus"), "0 1 2 3\n").unwrap();
        fs::write(
            p0.join("scaling_available_frequencies"),
            "500000 1000000 1500000 2000000 2500000\n",
        )
        .unwrap();
        fs::write(
            p0.join("scaling_available_governors"),
            "schedutil performance\n",
        )
        .unwrap();
        fs::write(p0.join("scaling_governor"), "performance\n").unwrap();
        fs::write(p0.join("scaling_min_freq"), "2500000\n").unwrap();
        fs::write(p0.join("scaling_max_freq"), "2500000\n").unwrap();
        fs::write(cpu0.join("cpu_capacity"), "1024\n").unwrap();
        root
    }

    fn make_engine(tag: &str, ebpf_supported: bool) -> (FasEngine, PathBuf) {
        let root = setup_fake_sysfs(tag);
        let clusters = discover_clusters_at(&root);
        let sysfs = SysfsGuard::with_root(root.clone());
        let ebpf = FasEbpfHandle::simulated(EbpfSupport {
            supported: ebpf_supported,
            reason: if ebpf_supported {
                None
            } else {
                Some("BPF syscall unavailable".to_string())
            },
            ringbuf_ok: true,
            sched_switch_ok: true,
        });
        let mut cfg = FasConfig::default();
        cfg.mode = SchedulerMode::Fas;
        cfg.risk_accepted = true;
        cfg.whitelist.insert("com.miHoYo.GenshinImpact".to_string());
        cfg.blacklist.insert("id.co.bank.app".to_string());

        let engine = FasEngine::with_components(cfg, clusters, sysfs, ebpf);
        (engine, root)
    }

    #[test]
    fn switching_fas_to_static_restores_sysfs_and_detaches_ebpf() {
        let (mut engine, root) = make_engine("switch_static", true);
        for _ in 0..65 {
            engine.push_simulated_frame_ns(16_666_667);
        }
        let diag = engine.tick(&FasInput {
            now_ms: 1000,
            screen_awake: true,
            freeform_visible: false,
            foreground_package: Some("com.miHoYo.GenshinImpact".to_string()),
            foreground_pid: 4242,
            core_temp_mc: Some(70_000),
            gpu_load_pct: None,
            fallback_frametimes_ns: Vec::new(),
        });
        assert_eq!(diag.status, FasStatus::ActiveEbpf);
        assert_eq!(diag.fps_backend, FpsBackend::RingBuf);
        assert!(engine.is_controlling_sysfs());
        assert_eq!(
            fs::read_to_string(root.join("cpufreq/policy0/scaling_governor"))
                .unwrap()
                .trim(),
            "schedutil"
        );

        engine.switch_mode(SchedulerMode::Static);
        assert!(!engine.is_controlling_sysfs());
        assert_eq!(
            fs::read_to_string(root.join("cpufreq/policy0/scaling_governor"))
                .unwrap()
                .trim(),
            "performance"
        );
        assert_eq!(
            fs::read_to_string(root.join("cpufreq/policy0/scaling_max_freq"))
                .unwrap()
                .trim(),
            "2500000"
        );
        let _ = fs::remove_dir_all(&root);
    }

    #[test]
    fn stale_frames_beyond_two_seconds_release_sysfs_cleanly() {
        let (mut engine, root) = make_engine("stale", true);
        for _ in 0..65 {
            engine.push_simulated_frame_ns(16_666_667);
        }
        let input = FasInput {
            now_ms: 1000,
            screen_awake: true,
            freeform_visible: false,
            foreground_package: Some("com.miHoYo.GenshinImpact".to_string()),
            foreground_pid: 4242,
            core_temp_mc: Some(70_000),
            gpu_load_pct: None,
            fallback_frametimes_ns: Vec::new(),
        };
        let d1 = engine.tick(&input);
        assert_eq!(d1.status, FasStatus::ActiveEbpf);
        assert!(engine.is_controlling_sysfs());

        let mut stale_input = input.clone();
        stale_input.now_ms = 3500;
        let _ = engine.tick(&stale_input);
        assert!(!engine.is_controlling_sysfs());
        assert_eq!(
            fs::read_to_string(root.join("cpufreq/policy0/scaling_governor"))
                .unwrap()
                .trim(),
            "performance"
        );
        let _ = fs::remove_dir_all(&root);
    }

    #[test]
    fn freeform_window_pauses_after_5s_grace_and_resumes_when_closed() {
        let (mut engine, root) = make_engine("freeform", true);
        for _ in 0..65 {
            engine.push_simulated_frame_ns(16_666_667);
        }
        let mut input = FasInput {
            now_ms: 1000,
            screen_awake: true,
            freeform_visible: false,
            foreground_package: Some("com.miHoYo.GenshinImpact".to_string()),
            foreground_pid: 4242,
            core_temp_mc: Some(70_000),
            gpu_load_pct: None,
            fallback_frametimes_ns: Vec::new(),
        };
        assert_eq!(engine.tick(&input).status, FasStatus::ActiveEbpf);

        input.freeform_visible = true;
        input.now_ms = 2000;
        engine.push_simulated_frame_ns(16_666_667);
        assert_eq!(engine.tick(&input).status, FasStatus::ActiveEbpf);

        input.now_ms = 4000;
        engine.push_simulated_frame_ns(16_666_667);
        assert_eq!(engine.tick(&input).status, FasStatus::ActiveEbpf);

        input.now_ms = 7100;
        let paused = engine.tick(&input);
        assert_eq!(paused.status, FasStatus::PausedFreeform);
        assert!(!engine.is_controlling_sysfs());

        input.freeform_visible = false;
        input.now_ms = 7500;
        for _ in 0..65 {
            engine.push_simulated_frame_ns(16_666_667);
        }
        let resumed = engine.tick(&input);
        assert_eq!(resumed.status, FasStatus::ActiveEbpf);
        assert!(engine.is_controlling_sysfs());

        let _ = fs::remove_dir_all(&root);
    }

    #[test]
    fn blocks_upward_micro_creep_and_deadlock_rescue_during_2s_cooldown() {
        let (mut engine, root) = make_engine("cooldown_lock", true);
        let input = FasInput {
            now_ms: 1000,
            screen_awake: true,
            freeform_visible: false,
            foreground_package: Some("com.miHoYo.GenshinImpact".to_string()),
            foreground_pid: 4242,
            core_temp_mc: Some(70_000),
            gpu_load_pct: None,
            fallback_frametimes_ns: Vec::new(),
        };
        for _ in 0..62 {
            engine.push_simulated_frame_ns(16_666_667);
        }
        let base_diag = engine.tick(&input);
        assert_eq!(base_diag.target_fps, Some(60));

        // Very low CPU util (0.01 -> micro steps < 0.01 per frame) + GPU bottleneck (24ms frames)
        engine.ebpf.set_simulated_cpu_util(Some(0.01));
        let mut t = 1050u64;
        let mut saw_rollback = false;
        let mut prev_p = base_diag.perf_index;
        let mut rollback_perf = prev_p;
        for _ in 0..30 {
            t += 20;
            engine.push_simulated_frame_ns(24_000_000);
            let mut step_in = input.clone();
            step_in.now_ms = t;
            let d = engine.tick(&step_in);
            if d.perf_index < prev_p - 1e-4 {
                saw_rollback = true;
                rollback_perf = d.perf_index;
                break;
            }
            prev_p = d.perf_index;
        }
        assert!(saw_rollback, "expected CeilingValidator rollback under micro-step GPU bottleneck");

        // Force perf_index down to floor to also verify deadlock rescue cannot fire mid-cooldown
        let floor = engine.pid.params().perf_floor;
        engine.pid.set_perf_index(floor);
        for _ in 0..15 {
            t += 100; // stays within 2000ms cooldown window
            engine.push_simulated_frame_ns(26_000_000);
            let mut step_in = input.clone();
            step_in.now_ms = t;
            let d = engine.tick(&step_in);
            assert!(
                d.perf_index <= floor + 1e-6 && d.perf_index <= rollback_perf + 1e-6,
                "perf_index crept or rescued during cooldown: {}",
                d.perf_index
            );
        }
        let _ = fs::remove_dir_all(&root);
    }

    #[test]
    fn exiting_loading_screen_purges_heavy_frames_preventing_false_30fps_downshift() {
        let (mut engine, root) = make_engine("loading_purge", true);
        let mut input = FasInput {
            now_ms: 1000,
            screen_awake: true,
            freeform_visible: false,
            foreground_package: Some("com.miHoYo.GenshinImpact".to_string()),
            foreground_pid: 4242,
            core_temp_mc: Some(70_000),
            gpu_load_pct: None,
            fallback_frametimes_ns: Vec::new(),
        };
        for _ in 0..15 {
            engine.push_simulated_frame_ns(200_000_000);
        }
        assert_eq!(engine.tick(&input).status, FasStatus::PausedLoading);

        input.now_ms = 2000;
        for _ in 0..64 {
            engine.push_simulated_frame_ns(16_666_667);
        }
        let after = engine.tick(&input);
        assert_eq!(after.status, FasStatus::ActiveEbpf);
        assert_eq!(after.target_fps, Some(60));
        let _ = fs::remove_dir_all(&root);
    }

    #[test]
    fn non_whitelisted_blacklisted_and_unsupported_kernel_report_honest_status() {
        let (mut engine, root) = make_engine("policy", true);

        let d_unlisted = engine.tick(&FasInput {
            now_ms: 1000,
            screen_awake: true,
            freeform_visible: false,
            foreground_package: Some("com.whatsapp".to_string()),
            foreground_pid: 1111,
            core_temp_mc: None,
            gpu_load_pct: None,
            fallback_frametimes_ns: Vec::new(),
        });
        assert_eq!(d_unlisted.status, FasStatus::WaitingGame);
        assert!(!engine.is_ebpf_attached());

        engine
            .config_mut()
            .whitelist
            .insert("id.co.bank.app".to_string());
        let d_black = engine.tick(&FasInput {
            now_ms: 1200,
            screen_awake: true,
            freeform_visible: false,
            foreground_package: Some("id.co.bank.app".to_string()),
            foreground_pid: 2222,
            core_temp_mc: None,
            gpu_load_pct: None,
            fallback_frametimes_ns: Vec::new(),
        });
        assert_eq!(d_black.status, FasStatus::Blacklisted);
        assert!(!engine.is_ebpf_attached());

        // Set override then remove from whitelist -> must skip attach
        engine.set_override(
            "com.miHoYo.GenshinImpact".to_string(),
            Some(GameFasOverride::default()),
        );
        engine.set_whitelist("com.miHoYo.GenshinImpact", false);
        let d_removed = engine.tick(&FasInput {
            now_ms: 1400,
            screen_awake: true,
            freeform_visible: false,
            foreground_package: Some("com.miHoYo.GenshinImpact".to_string()),
            foreground_pid: 4242,
            core_temp_mc: None,
            gpu_load_pct: None,
            fallback_frametimes_ns: Vec::new(),
        });
        assert_eq!(d_removed.status, FasStatus::WaitingGame);

        let _ = fs::remove_dir_all(&root);

        let (mut unsupported_engine, root2) = make_engine("unsupported", false);
        let d_unsup = unsupported_engine.tick(&FasInput {
            now_ms: 1000,
            screen_awake: true,
            freeform_visible: false,
            foreground_package: Some("com.miHoYo.GenshinImpact".to_string()),
            foreground_pid: 4242,
            core_temp_mc: None,
            gpu_load_pct: None,
            fallback_frametimes_ns: Vec::new(),
        });
        assert_eq!(d_unsup.status, FasStatus::KernelUnsupported);
        assert!(!unsupported_engine.is_controlling_sysfs());

        // When passive fallback frametime is supplied on unsupported kernel -> ActiveFallback (Tracefs)
        let d_fallback = unsupported_engine.tick(&FasInput {
            now_ms: 1050,
            screen_awake: true,
            freeform_visible: false,
            foreground_package: Some("com.miHoYo.GenshinImpact".to_string()),
            foreground_pid: 4242,
            core_temp_mc: Some(72_000),
            gpu_load_pct: None,
            fallback_frametimes_ns: vec![16_666_667],
        });
        assert_eq!(d_fallback.status, FasStatus::ActiveFallback);
        assert_eq!(d_fallback.fps_backend, FpsBackend::Tracefs);
        let _ = fs::remove_dir_all(&root2);
    }

    #[test]
    fn preserves_session_across_same_package_subprocess_pid_switches() {
        let (mut engine, root) = make_engine("same_pkg_pid_switch", true);
        for _ in 0..65 {
            engine.push_simulated_frame_ns(16_666_667);
        }
        let d = engine.tick(&FasInput {
            now_ms: 1000,
            screen_awake: true,
            freeform_visible: false,
            foreground_package: Some("com.miHoYo.GenshinImpact".to_string()),
            foreground_pid: 4242,
            core_temp_mc: Some(45_000),
            gpu_load_pct: None,
            fallback_frametimes_ns: Vec::new(),
        });
        assert_eq!(d.status, FasStatus::ActiveEbpf);
        assert!(engine.is_controlling_sysfs());
        let len_before = engine.buffer.len();
        assert!(len_before >= 60);
        let before_max = fs::read_to_string(root.join("cpufreq/policy0/scaling_max_freq"))
            .unwrap()
            .trim()
            .to_string();

        // Simulate subprocess focus flicker (e.g. :UnityKillsMe PID 4343) for the same package
        engine.push_simulated_frame_ns(16_666_667);
        let d_sub = engine.tick(&FasInput {
            now_ms: 1150,
            screen_awake: true,
            freeform_visible: false,
            foreground_package: Some("com.miHoYo.GenshinImpact".to_string()),
            foreground_pid: 4343,
            core_temp_mc: Some(45_000),
            gpu_load_pct: None,
            fallback_frametimes_ns: Vec::new(),
        });
        assert_eq!(d_sub.status, FasStatus::ActiveEbpf);
        assert!(engine.is_controlling_sysfs());
        assert!(
            engine.buffer.len() >= len_before,
            "FrameBuffer history must stay intact when only subprocess PID changes"
        );
        assert_eq!(
            fs::read_to_string(root.join("cpufreq/policy0/scaling_max_freq"))
                .unwrap()
                .trim(),
            before_max
        );

        let _ = fs::remove_dir_all(&root);
    }

    #[test]
    fn perf_backend_records_ebpf_frametimes_and_release_clears_buffer() {
        let root = setup_fake_sysfs("perf_frametimes");
        let clusters = discover_clusters_at(&root);
        let sysfs = SysfsGuard::with_root(root.clone());
        let ebpf = FasEbpfHandle::simulated(EbpfSupport {
            supported: true,
            reason: None,
            ringbuf_ok: false,
            sched_switch_ok: true,
        });
        let mut cfg = FasConfig::default();
        cfg.mode = SchedulerMode::Fas;
        cfg.risk_accepted = true;
        cfg.whitelist.insert("com.miHoYo.GenshinImpact".to_string());

        let mut engine = FasEngine::with_components(cfg, clusters, sysfs, ebpf);
        engine.push_simulated_frame_ns(16_666_667);
        engine.push_simulated_frame_ns(16_500_000);
        let d = engine.tick(&FasInput {
            now_ms: 1000,
            screen_awake: true,
            freeform_visible: false,
            foreground_package: Some("com.miHoYo.GenshinImpact".to_string()),
            foreground_pid: 4242,
            core_temp_mc: Some(45_000),
            gpu_load_pct: None,
            fallback_frametimes_ns: Vec::new(),
        });
        assert_eq!(d.fps_backend, FpsBackend::Perf);

        // release_control() before draining must discard buffered frametimes
        engine.release_control();
        assert!(engine.take_ebpf_frametimes_ms().is_empty());

        // New frames on FpsBackend::Perf must be captured when drained while active
        engine.push_simulated_frame_ns(16_666_667);
        let d2 = engine.tick(&FasInput {
            now_ms: 1150,
            screen_awake: true,
            freeform_visible: false,
            foreground_package: Some("com.miHoYo.GenshinImpact".to_string()),
            foreground_pid: 4242,
            core_temp_mc: Some(45_000),
            gpu_load_pct: None,
            fallback_frametimes_ns: Vec::new(),
        });
        assert_eq!(d2.fps_backend, FpsBackend::Perf);
        let drained = engine.take_ebpf_frametimes_ms();
        assert_eq!(drained.len(), 1);
        assert!((drained[0] - 16.666_666).abs() < 0.01);

        let _ = fs::remove_dir_all(&root);
    }

    #[test]
    fn uclamp_pulse_defers_validator_probe_and_aborts_on_loading_and_gpu_bound() {
        let root = setup_fake_sysfs("uclamp_pulse_engine");
        let uclamp = root.join("uclamp");
        fs::create_dir_all(&uclamp).unwrap();
        let min_p = uclamp.join("cpu.uclamp.min");
        fs::write(&min_p, "5.00").unwrap();
        fs::write(uclamp.join("cpu.uclamp.max"), "max").unwrap();

        let clusters = discover_clusters_at(&root);
        let sysfs = SysfsGuard::with_pulse_paths(root.clone(), None, Some(uclamp.clone()), None, None);
        let ebpf = FasEbpfHandle::simulated(EbpfSupport {
            supported: true,
            reason: None,
            ringbuf_ok: true,
            sched_switch_ok: true,
        });
        let mut cfg = FasConfig::default();
        cfg.mode = SchedulerMode::Fas;
        cfg.risk_accepted = true;
        cfg.whitelist.insert("com.miHoYo.GenshinImpact".to_string());
        let mut engine = FasEngine::with_components(cfg, clusters, sysfs, ebpf);
        engine.ebpf.set_simulated_cpu_util(Some(0.85));

        for _ in 0..65 {
            engine.push_simulated_frame_ns(16_666_667);
        }
        let base_in = FasInput {
            now_ms: 1000,
            screen_awake: true,
            freeform_visible: false,
            foreground_package: Some("com.miHoYo.GenshinImpact".to_string()),
            foreground_pid: 4242,
            core_temp_mc: Some(60_000),
            gpu_load_pct: Some(50.0),
            fallback_frametimes_ns: Vec::new(),
        };
        let d0 = engine.tick(&base_in);
        assert_eq!(d0.target_fps, Some(60));
        assert!(!engine.is_uclamp_pulse_active());

        let mut spike_in = base_in.clone();
        spike_in.now_ms = 1100;
        engine.push_simulated_frame_ns(28_000_000);
        let d1 = engine.tick(&spike_in);
        assert!(d1.perf_index > d0.perf_index);
        assert!(engine.is_uclamp_pulse_active());
        assert!(!engine.validator.is_probing());
        assert_eq!(fs::read_to_string(&min_p).unwrap().trim(), "50");
        assert!(engine.next_pulse_wake_in(1100).is_some());

        let mut load_in = base_in.clone();
        load_in.now_ms = 1150;
        for _ in 0..15 {
            engine.push_simulated_frame_ns(200_000_000);
        }
        assert_eq!(engine.tick(&load_in).status, FasStatus::PausedLoading);
        assert!(!engine.is_uclamp_pulse_active());
        assert_eq!(fs::read_to_string(&min_p).unwrap().trim(), "5.00");

        let mut resume_in = base_in.clone();
        resume_in.now_ms = 2700;
        for _ in 0..64 {
            engine.push_simulated_frame_ns(16_666_667);
        }
        let _ = engine.tick(&resume_in);
        resume_in.now_ms = 2750;
        engine.push_simulated_frame_ns(28_000_000);
        let _ = engine.tick(&resume_in);
        assert!(engine.is_uclamp_pulse_active());

        engine.ebpf.set_simulated_cpu_util(Some(0.40));
        resume_in.now_ms = 2800;
        resume_in.gpu_load_pct = Some(95.0);
        engine.push_simulated_frame_ns(28_000_000);
        let _ = engine.tick(&resume_in);
        assert!(!engine.is_uclamp_pulse_active());
        assert_eq!(fs::read_to_string(&min_p).unwrap().trim(), "5.00");
        let _ = fs::remove_dir_all(&root);
    }

    #[test]
    fn frame_missed_uses_raw_error_even_when_perf_pinned_at_ceil() {
        let (mut engine, root) = make_engine("frame_missed_ceil", true);
        engine.pid.set_perf_index(1.0);
        for _ in 0..65 {
            engine.push_simulated_frame_ns(16_666_667);
        }
        let before_gpu = engine.gpu_ctrl.perf_index();
        let mut input = FasInput {
            now_ms: 1000,
            screen_awake: true,
            freeform_visible: false,
            foreground_package: Some("com.miHoYo.GenshinImpact".to_string()),
            foreground_pid: 4242,
            core_temp_mc: Some(60_000),
            gpu_load_pct: Some(95.0),
            fallback_frametimes_ns: Vec::new(),
        };
        let _ = engine.tick(&input);

        input.now_ms = 1100;
        engine.pid.set_perf_index(1.0);
        engine.push_simulated_frame_ns(24_000_000);
        let _ = engine.tick(&input);
        assert!(
            engine.gpu_ctrl.perf_index() > before_gpu,
            "expected gpu headroom to increase on missed frame at perf_ceil"
        );
        let _ = fs::remove_dir_all(&root);
    }
}

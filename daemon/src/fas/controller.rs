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

pub const CEILING_VALIDATION_MIN_IMPROVEMENT: f64 = 0.05; // 5%
pub const CEILING_VALIDATION_COOLDOWN_MS: u64 = 2000; // 2s
pub const DEADLOCK_RESCUE_TICKS: u32 = 5;

#[derive(Debug, Clone, Copy, PartialEq)]
pub struct PidParams {
    pub kp: f64,
    pub ki: f64,
    pub kd: f64,
    pub integral_leak: f64,
    pub d_alpha: f64,
    pub max_inc: f64,
    pub max_dec: f64,
    pub perf_floor: f64,
    pub perf_ceil: f64,
    pub perf_cold_boot: f64,
}

impl Default for PidParams {
    fn default() -> Self {
        Self {
            kp: 0.055,
            ki: 0.008,
            kd: 0.010,
            integral_leak: 0.90,
            d_alpha: 0.30,
            max_inc: 0.045,
            max_dec: 0.038,
            perf_floor: 0.15,
            perf_ceil: 1.0,
            perf_cold_boot: 0.65,
        }
    }
}

#[derive(Debug, Clone)]
pub struct PidController {
    params: PidParams,
    perf_index: f64,
    integral: f64,
    prev_error: f64,
    d_filtered: f64,
    jank_cooldown: u32,
    smooth_streak: u32,
    floor_stall_ticks: u32,
}

impl PidController {
    pub fn new(params: PidParams, init_perf: f64) -> Self {
        let floor = params.perf_floor.clamp(0.0, 1.0);
        let ceil = params.perf_ceil.clamp(floor, 1.0);
        let safe_init = if init_perf.is_finite() {
            init_perf.clamp(floor, ceil)
        } else {
            0.50_f64.clamp(floor, ceil)
        };
        Self {
            params,
            perf_index: safe_init,
            integral: 0.0,
            prev_error: 0.0,
            d_filtered: 0.0,
            jank_cooldown: 0,
            smooth_streak: 0,
            floor_stall_ticks: 0,
        }
    }

    pub fn params(&self) -> &PidParams {
        &self.params
    }

    pub fn perf_index(&self) -> f64 {
        self.perf_index
    }

    pub fn set_perf_index(&mut self, next: f64) {
        if next.is_finite() {
            let floor = self.params.perf_floor.clamp(0.0, 1.0);
            let ceil = self.params.perf_ceil.clamp(floor, 1.0);
            self.perf_index = next.clamp(floor, ceil);
        }
    }

    pub fn reset(&mut self, init_perf: f64) {
        self.set_perf_index(init_perf);
        self.integral = 0.0;
        self.prev_error = 0.0;
        self.d_filtered = 0.0;
        self.jank_cooldown = 0;
        self.smooth_streak = 0;
        self.floor_stall_ticks = 0;
    }

    pub fn decay_positive_integral(&mut self) {
        if self.integral > 0.0 {
            self.integral *= 0.5;
            if self.integral < 1e-4 {
                self.integral = 0.0;
            }
        }
        self.floor_stall_ticks = 0;
    }

    pub fn scaled_margin_fps(base_margin: f64, target_fps: f64) -> f64 {
        if !base_margin.is_finite()
            || base_margin <= 0.0
            || !target_fps.is_finite()
            || target_fps <= 0.0
        {
            return 0.0;
        }
        let max_margin = (target_fps * 0.20).max(0.25);
        (base_margin * (target_fps / 60.0)).clamp(0.25, max_margin)
    }

    pub fn step(
        &mut self,
        frametime_ms: f64,
        target_fps: f64,
        margin_fps: f64,
        cpu_util_max: Option<f64>,
    ) -> f64 {
        self.step_with_gpu(frametime_ms, target_fps, margin_fps, cpu_util_max, None)
            .0
    }

    pub fn step_with_gpu(
        &mut self,
        frametime_ms: f64,
        target_fps: f64,
        margin_fps: f64,
        cpu_util_max: Option<f64>,
        gpu_load_pct: Option<f64>,
    ) -> (f64, f64) {
        if !frametime_ms.is_finite()
            || frametime_ms <= 0.0
            || !target_fps.is_finite()
            || target_fps <= 0.0
        {
            return (self.perf_index, 0.0);
        }

        let scaled_margin = Self::scaled_margin_fps(margin_fps, target_fps);
        let effective_fps = (target_fps - scaled_margin).max(10.0);
        let budget_ms = 1000.0 / effective_fps;
        let raw_error = ((frametime_ms - budget_ms) / budget_ms).clamp(-1.0, 3.0);

        let floor = self.params.perf_floor.clamp(0.0, 1.0);
        let ceil = self.params.perf_ceil.clamp(floor, 1.0);

        // VSync-aware downward probing:
        // At VSync (e.g., 8.33ms for 120 FPS), frametime cannot go meaningfully below budget_ms,
        // so a pure linear PID error (-0.016) can never scale clocks down while a single missed
        // frame (+0.95) shoots clocks straight up. When frames are cleanly within budget, actively
        // walk perf_index downward to find the lowest frequency that still holds target FPS.
        if raw_error <= 0.015 {
            self.smooth_streak = self.smooth_streak.saturating_add(1);
            self.integral = (self.integral * 0.5).min(0.0);
            self.prev_error = 0.0;
            self.d_filtered *= 0.5;

            if self.jank_cooldown > 0 {
                self.jank_cooldown -= 1;
                return (self.perf_index, raw_error);
            }

            if self.smooth_streak >= 2 {
                let headroom_mul = match cpu_util_max {
                    Some(u) if u.is_finite() && u < 0.45 => 1.6,
                    Some(u) if u.is_finite() && u < 0.65 => 1.25,
                    Some(u) if u.is_finite() && u > 0.85 => 0.6,
                    _ => 1.0,
                };
                let probe_dec = (0.016_f64 * headroom_mul).min(self.params.max_dec);
                self.perf_index = (self.perf_index - probe_dec).clamp(floor, ceil);
            }
            return (self.perf_index, raw_error);
        }

        // Frame missed budget: reset smooth streak and compute proportional + derivative boost.
        self.smooth_streak = 0;
        let error = raw_error;
        self.integral = (self.integral * self.params.integral_leak + error).clamp(0.0, 1.0);
        let raw_d = (error - self.prev_error).max(0.0);
        self.prev_error = error;
        self.d_filtered =
            self.d_filtered * (1.0 - self.params.d_alpha) + raw_d * self.params.d_alpha;

        let mut delta = self.params.kp * error
            + self.params.ki * self.integral
            + self.params.kd * self.d_filtered;

        if delta > 0.0 {
            if let Some(util) = cpu_util_max {
                if util.is_finite() {
                    let scale = (util.clamp(0.0, 1.0) / 0.65).clamp(0.25, 1.0);
                    delta *= scale;
                }
            }
            if is_gpu_bound(gpu_load_pct, cpu_util_max) {
                delta *= 0.25;
            }
        }

        // Brief settle hold so clocks don't ping-pong immediately after recovering from jank.
        self.jank_cooldown = if error > 0.45 { 4 } else { 2 };

        let bounded_delta = delta.clamp(0.0, self.params.max_inc);
        self.perf_index = (self.perf_index + bounded_delta).clamp(floor, ceil);
        (self.perf_index, raw_error)
    }

    pub fn check_deadlock_rescue(&mut self, avg_fps: f64, target_fps: f64) -> bool {
        if !avg_fps.is_finite() || !target_fps.is_finite() || target_fps <= 0.0 {
            return false;
        }
        let floor = self.params.perf_floor.clamp(0.0, 1.0);
        let pinned_at_floor = self.perf_index <= floor + 0.015;
        let fps_starved = avg_fps < (target_fps - 8.0).max(10.0);

        if pinned_at_floor && fps_starved {
            self.floor_stall_ticks = self.floor_stall_ticks.saturating_add(1);
            if self.floor_stall_ticks >= DEADLOCK_RESCUE_TICKS {
                self.reset(self.params.perf_cold_boot);
                return true;
            }
        } else {
            self.floor_stall_ticks = 0;
        }
        false
    }
}

#[derive(Debug, Clone, Copy)]
struct ActiveCeilingProbe {
    prev_perf: f64,
    baseline_ms: f64,
    target_frames: u32,
    collected_frames: u32,
    sum_ms: f64,
}

#[derive(Debug, Clone, Default)]
pub struct CeilingValidator {
    probe: Option<ActiveCeilingProbe>,
    cooldown_until_ms: u64,
}

impl CeilingValidator {
    pub fn new() -> Self {
        Self::default()
    }

    pub fn reset(&mut self) {
        self.probe = None;
        self.cooldown_until_ms = 0;
    }

    pub fn is_probing(&self) -> bool {
        self.probe.is_some()
    }

    pub fn can_boost(&self, now_ms: u64) -> bool {
        now_ms >= self.cooldown_until_ms
    }

    pub fn begin_probe(
        &mut self,
        prev_perf: f64,
        new_perf: f64,
        baseline_frametime_ms: f64,
        eval_frames: u32,
    ) {
        if !prev_perf.is_finite()
            || !new_perf.is_finite()
            || new_perf <= prev_perf
            || !baseline_frametime_ms.is_finite()
            || baseline_frametime_ms <= 0.0
        {
            return;
        }
        self.probe = Some(ActiveCeilingProbe {
            prev_perf,
            baseline_ms: baseline_frametime_ms,
            target_frames: eval_frames.max(1),
            collected_frames: 0,
            sum_ms: 0.0,
        });
    }

    /// Observes a new frame after a ceiling boost.
    /// Returns `Some(rollback_perf)` if the probe finishes with `< 5%` frametime improvement.
    pub fn observe_frame(&mut self, frametime_ms: f64, now_ms: u64) -> Option<f64> {
        let mut active = self.probe?;
        if !frametime_ms.is_finite() || frametime_ms <= 0.0 {
            return None;
        }
        active.collected_frames += 1;
        active.sum_ms += frametime_ms;

        if active.collected_frames < active.target_frames {
            self.probe = Some(active);
            return None;
        }

        self.probe = None;
        let avg_ms = active.sum_ms / (active.collected_frames as f64);
        let improvement = (active.baseline_ms - avg_ms) / active.baseline_ms;
        if improvement < CEILING_VALIDATION_MIN_IMPROVEMENT {
            self.cooldown_until_ms = now_ms.saturating_add(CEILING_VALIDATION_COOLDOWN_MS);
            Some(active.prev_perf)
        } else {
            None
        }
    }
}

pub const THERMAL_HYSTERESIS_MC: i64 = 3_000;

/// Returns a ceiling cap in `[0.45, 1.0]` when core temperature exceeds `thresh_mc`.
pub fn thermal_perf_ceil(temp_mc: i64, thresh_mc: i64) -> f64 {
    if thresh_mc <= 0 || temp_mc <= thresh_mc {
        return 1.0;
    }
    let excess_c = (temp_mc - thresh_mc) as f64 / 1000.0;
    (1.0 - excess_c * 0.03).clamp(0.45, 1.0)
}

pub const THERMAL_STEP_INTERVAL_MS: u64 = 1_000;

#[derive(Debug, Clone, Default)]
pub struct ThermalBrake {
    offset_fps: f64,
    last_step_ms: Option<u64>,
}

impl ThermalBrake {
    pub fn offset(&self) -> f64 {
        self.offset_fps
    }

    pub fn reset(&mut self) {
        self.offset_fps = 0.0;
        self.last_step_ms = None;
    }

    pub fn update(&mut self, temp_mc: i64, thresh_mc: i64, now_ms: u64) -> f64 {
        if thresh_mc <= 0 {
            self.offset_fps = 0.0;
            self.last_step_ms = None;
            return 0.0;
        }
        if let Some(last_ms) = self.last_step_ms {
            if now_ms.saturating_sub(last_ms) < THERMAL_STEP_INTERVAL_MS {
                return self.offset_fps;
            }
        }
        self.last_step_ms = Some(now_ms);
        if temp_mc > thresh_mc {
            let excess_c = (temp_mc - thresh_mc) as f64 / 1000.0;
            let step = (0.5 + excess_c * 0.2).clamp(0.5, 2.0);
            self.offset_fps = (self.offset_fps - step).max(-20.0);
        } else if temp_mc <= thresh_mc - THERMAL_HYSTERESIS_MC {
            self.offset_fps = (self.offset_fps + 0.5).min(0.0);
        }
        if self.offset_fps.abs() < 1e-9 {
            self.offset_fps = 0.0;
        }
        self.offset_fps
    }
}

pub const GPU_PERF_FLOOR: f64 = 0.35;
pub const GPU_PERF_INIT: f64 = 0.75;

#[derive(Debug, Clone)]
pub struct GpuHeadroomController {
    perf_index: f64,
}

impl Default for GpuHeadroomController {
    fn default() -> Self {
        Self::new()
    }
}

impl GpuHeadroomController {
    pub fn new() -> Self {
        Self {
            perf_index: GPU_PERF_INIT,
        }
    }

    pub fn perf_index(&self) -> f64 {
        self.perf_index
    }

    pub fn reset(&mut self) {
        self.perf_index = GPU_PERF_INIT;
    }

    pub fn update(
        &mut self,
        gpu_load_pct: Option<f64>,
        frame_missed: bool,
        temp_ceil: f64,
    ) -> f64 {
        let safe_ceil = if temp_ceil.is_finite() {
            temp_ceil.clamp(GPU_PERF_FLOOR, 1.0)
        } else {
            1.0
        };

        let Some(load) = gpu_load_pct.filter(|v| v.is_finite()) else {
            // Without GPU load feedback, keep GPU unlocked up to thermal ceiling.
            self.perf_index = safe_ceil;
            return self.perf_index;
        };

        if frame_missed {
            let step = if load >= 90.0 { 0.14 } else { 0.06 };
            self.perf_index = (self.perf_index + step).clamp(GPU_PERF_FLOOR, safe_ceil);
        } else if load >= 85.0 {
            self.perf_index = (self.perf_index + 0.03).clamp(GPU_PERF_FLOOR, safe_ceil);
        } else if load < 70.0 {
            self.perf_index = (self.perf_index - 0.025).clamp(GPU_PERF_FLOOR, safe_ceil);
        } else {
            self.perf_index = self.perf_index.clamp(GPU_PERF_FLOOR, safe_ceil);
        }

        self.perf_index
    }
}

pub fn is_gpu_bound(gpu_load_pct: Option<f64>, cpu_util_max: Option<f64>) -> bool {
    gpu_load_pct.is_some_and(|g| g.is_finite() && g >= 90.0)
        && cpu_util_max.is_some_and(|u| u.is_finite() && u < 0.55)
}

pub const UCLAMP_PULSE_TRIGGER_ERROR: f64 = 0.30;
pub const UCLAMP_PULSE_HIGH_ERROR: f64 = 0.50;
pub const UCLAMP_PULSE_RELEASE_ERROR: f64 = 0.05;
pub const UCLAMP_PULSE_RECOVERED_ERROR: f64 = 0.20;
pub const UCLAMP_PULSE_MAX_FRAMETIME_MS: f64 = 150.0;
pub const UCLAMP_PULSE_LOW_PCT: u32 = 35;
pub const UCLAMP_PULSE_HIGH_PCT: u32 = 50;
pub const UCLAMP_PULSE_MIN_MS: u64 = 200;
pub const UCLAMP_PULSE_MAX_MS: u64 = 800;
pub const UCLAMP_PULSE_RELEASE_TICKS: u32 = 2;
pub const UCLAMP_PULSE_RELEASE_FRAMES: usize = 4;
pub const UCLAMP_PULSE_COOLDOWN_MS: u64 = 1_500;
pub const UCLAMP_PULSE_COOLDOWN_MAX_MS: u64 = 8_000;
pub const UCLAMP_PULSE_TEMP_MARGIN_MC: i64 = THERMAL_HYSTERESIS_MC;

#[derive(Debug, Clone, Copy, PartialEq)]
pub struct UclampPulseInput {
    pub now_ms: u64,
    pub raw_error: f64,
    pub frametime_ms: f64,
    pub accepted_frames: usize,
    pub has_new_frames: bool,
    pub active_allowed: bool,
    pub gpu_bound: bool,
    pub core_temp_mc: Option<i64>,
    pub core_temp_thresh_mc: i64,
}

#[derive(Debug, Clone, Copy)]
struct ActiveUclampPulse {
    started_at_ms: u64,
    target_pct: u32,
    smooth_ticks: u32,
    smooth_frames: usize,
    ever_recovered: bool,
}

#[derive(Debug, Clone, Default)]
pub struct UclampPulseController {
    active: Option<ActiveUclampPulse>,
    cooldown_until_ms: u64,
    unrecovered_streak: u32,
}

impl UclampPulseController {
    pub fn new() -> Self {
        Self::default()
    }

    pub fn is_active(&self) -> bool {
        self.active.is_some()
    }

    pub fn target_pct(&self) -> Option<u32> {
        self.active.map(|p| p.target_pct)
    }

    pub fn cooldown_until_ms(&self) -> u64 {
        self.cooldown_until_ms
    }

    pub fn reset(&mut self) {
        self.active = None;
        self.cooldown_until_ms = 0;
        self.unrecovered_streak = 0;
    }

    pub fn abort(&mut self, now_ms: u64) {
        if self.active.take().is_some() {
            self.cooldown_until_ms = now_ms.saturating_add(UCLAMP_PULSE_COOLDOWN_MS);
        }
    }

    pub fn next_wake_in_ms(&self, now_ms: u64) -> Option<u64> {
        let active = self.active?;
        let min_deadline = active.started_at_ms.saturating_add(UCLAMP_PULSE_MIN_MS);
        let max_deadline = active.started_at_ms.saturating_add(UCLAMP_PULSE_MAX_MS);
        let early_ready = active.smooth_ticks >= UCLAMP_PULSE_RELEASE_TICKS
            || active.smooth_frames >= UCLAMP_PULSE_RELEASE_FRAMES;
        let deadline = if early_ready && now_ms < min_deadline {
            min_deadline
        } else {
            max_deadline
        };
        Some(deadline.saturating_sub(now_ms))
    }

    pub fn update(&mut self, input: UclampPulseInput) -> Option<u32> {
        let temp_abort = input.core_temp_thresh_mc > 0
            && input
                .core_temp_mc
                .is_some_and(|t| t >= input.core_temp_thresh_mc);
        if !input.active_allowed || input.gpu_bound || temp_abort {
            self.abort(input.now_ms);
            return None;
        }

        if let Some(mut active) = self.active {
            let elapsed = input.now_ms.saturating_sub(active.started_at_ms);
            if elapsed >= UCLAMP_PULSE_MAX_MS {
                self.active = None;
                let cooldown = if active.ever_recovered {
                    self.unrecovered_streak = 0;
                    UCLAMP_PULSE_COOLDOWN_MS
                } else {
                    self.unrecovered_streak = self.unrecovered_streak.saturating_add(1).min(4);
                    UCLAMP_PULSE_COOLDOWN_MS
                        .saturating_mul(1u64 << self.unrecovered_streak)
                        .min(UCLAMP_PULSE_COOLDOWN_MAX_MS)
                };
                self.cooldown_until_ms = input.now_ms.saturating_add(cooldown);
                return None;
            }

            if input.has_new_frames && input.raw_error.is_finite() {
                if input.raw_error < UCLAMP_PULSE_RECOVERED_ERROR {
                    active.ever_recovered = true;
                }
                if input.raw_error <= UCLAMP_PULSE_RELEASE_ERROR {
                    active.smooth_ticks = active.smooth_ticks.saturating_add(1);
                    active.smooth_frames =
                        active.smooth_frames.saturating_add(input.accepted_frames);
                } else {
                    active.smooth_ticks = 0;
                    active.smooth_frames = 0;
                    if input.raw_error > UCLAMP_PULSE_HIGH_ERROR
                        && input.frametime_ms.is_finite()
                        && input.frametime_ms > 0.0
                        && input.frametime_ms < UCLAMP_PULSE_MAX_FRAMETIME_MS
                    {
                        active.target_pct = active.target_pct.max(UCLAMP_PULSE_HIGH_PCT);
                    }
                }
            }

            let early_ready = active.smooth_ticks >= UCLAMP_PULSE_RELEASE_TICKS
                || active.smooth_frames >= UCLAMP_PULSE_RELEASE_FRAMES;
            if elapsed >= UCLAMP_PULSE_MIN_MS && early_ready {
                self.active = None;
                self.unrecovered_streak = 0;
                self.cooldown_until_ms = input.now_ms.saturating_add(UCLAMP_PULSE_COOLDOWN_MS);
                return None;
            }

            self.active = Some(active);
            return Some(active.target_pct);
        }

        if input.now_ms < self.cooldown_until_ms || !input.has_new_frames {
            return None;
        }
        if !input.raw_error.is_finite() || input.raw_error <= UCLAMP_PULSE_TRIGGER_ERROR {
            return None;
        }
        if !input.frametime_ms.is_finite()
            || input.frametime_ms <= 0.0
            || input.frametime_ms >= UCLAMP_PULSE_MAX_FRAMETIME_MS
        {
            return None;
        }
        let temp_ok = input.core_temp_thresh_mc <= 0
            || input.core_temp_mc.is_some_and(|t| {
                t < input
                    .core_temp_thresh_mc
                    .saturating_sub(UCLAMP_PULSE_TEMP_MARGIN_MC)
            });
        if !temp_ok {
            return None;
        }

        let target_pct = if input.raw_error > UCLAMP_PULSE_HIGH_ERROR {
            UCLAMP_PULSE_HIGH_PCT
        } else {
            UCLAMP_PULSE_LOW_PCT
        };
        self.active = Some(ActiveUclampPulse {
            started_at_ms: input.now_ms,
            target_pct,
            smooth_ticks: 0,
            smooth_frames: 0,
            ever_recovered: false,
        });
        Some(target_pct)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn pid_steps_up_when_over_budget_and_down_when_under_budget() {
        let mut pid = PidController::new(PidParams::default(), 0.50);
        let up = pid.step(25.0, 60.0, 2.0, Some(0.85));
        assert!(up > 0.50, "expected perf_index > 0.50, got {up}");

        let mut cur = up;
        for _ in 0..20 {
            cur = pid.step(10.0, 60.0, 2.0, Some(0.35));
        }
        assert!(cur < up, "expected perf_index to decrease below {up}, got {cur}");
    }

    #[test]
    fn pid_handles_nan_zero_and_negative_inputs_without_nan() {
        let mut pid = PidController::new(PidParams::default(), 0.45);
        for bad in [0.0, -5.0, f64::NAN, f64::INFINITY] {
            let v = pid.step(bad, 60.0, 2.0, Some(f64::NAN));
            assert!(v.is_finite(), "expected finite output for {bad}, got {v}");
            assert!((0.0..=1.0).contains(&v));
        }
        let v2 = pid.step(16.6, 0.0, -10.0, None);
        assert!(v2.is_finite());
    }

    #[test]
    fn ceiling_validator_rolls_back_under_five_percent_and_enforces_2s_cooldown() {
        let mut val = CeilingValidator::new();
        assert!(val.can_boost(1000));

        val.begin_probe(0.55, 0.72, 22.0, 4);
        assert_eq!(val.observe_frame(21.6, 1020), None);
        assert_eq!(val.observe_frame(21.7, 1040), None);
        assert_eq!(val.observe_frame(21.5, 1060), None);
        let rollback = val.observe_frame(21.6, 1080);
        assert_eq!(rollback, Some(0.55));

        assert!(!val.can_boost(2500));
        assert!(val.can_boost(3080));

        val.begin_probe(0.55, 0.72, 22.0, 3);
        assert_eq!(val.observe_frame(18.0, 3100), None);
        assert_eq!(val.observe_frame(18.0, 3120), None);
        assert_eq!(val.observe_frame(18.0, 3140), None);
        assert!(val.can_boost(3150));
    }

    #[test]
    fn thermal_brake_steps_smoothly_and_clamps_non_positive() {
        let mut brake = ThermalBrake::default();
        // 2C over threshold -> step = 0.5 + 2 * 0.2 = 0.9
        let first = brake.update(80_000, 78_000, 1_000);
        assert!((first - (-0.9)).abs() < 1e-6, "got {first}");
        // Repeated ticks within 1000ms (cached thermal sample) must not double-step
        let throttled = brake.update(80_000, 78_000, 1_150);
        assert!((throttled - (-0.9)).abs() < 1e-6, "got {throttled}");
        // 3C over threshold after 1000ms -> step = 0.5 + 3 * 0.2 = 1.1
        let second = brake.update(81_000, 78_000, 2_000);
        assert!((second - (-2.0)).abs() < 1e-6, "got {second}");

        // Within 3C hysteresis band -> holds offset
        let held = brake.update(76_000, 78_000, 3_000);
        assert!((held - (-2.0)).abs() < 1e-6, "got {held}");

        // Below thresh - 3C -> recovers by +0.5 per 1000ms step
        let rec1 = brake.update(74_000, 78_000, 4_000);
        assert!((rec1 - (-1.5)).abs() < 1e-6, "got {rec1}");
        for i in 1..=3 {
            brake.update(74_000, 78_000, 4_000 + i * 1_000);
        }
        assert_eq!(brake.offset(), 0.0);

        // Ceiling cap scales down smoothly above threshold
        assert_eq!(thermal_perf_ceil(75_000, 78_000), 1.0);
        assert!((thermal_perf_ceil(88_000, 78_000) - 0.70).abs() < 1e-6);
        assert_eq!(thermal_perf_ceil(110_000, 78_000), 0.45);
    }

    #[test]
    fn deadlock_rescue_recovers_when_pinned_at_floor_with_low_fps() {
        let params = PidParams::default();
        let floor = params.perf_floor;
        let cold = params.perf_cold_boot;
        let mut pid = PidController::new(params, floor);

        let mut rescued = false;
        for _ in 0..10 {
            if pid.check_deadlock_rescue(38.0, 60.0) {
                rescued = true;
                break;
            }
        }
        assert!(rescued);
        assert!((pid.perf_index() - cold).abs() < 1e-6);
    }

    #[test]
    fn vsync_capped_smooth_frames_actively_scale_down() {
        let mut pid = PidController::new(PidParams::default(), 0.85);
        // Simulate MLBB running smoothly at 119-120 FPS (8.33ms VSync floor) with 40% CPU load
        for _ in 0..25 {
            pid.step(8.333, 120.0, 2.0, Some(0.40));
        }
        assert!(
            pid.perf_index() < 0.45,
            "expected VSync-smooth 120 FPS to cool down below 0.45, got {}",
            pid.perf_index()
        );
    }

    #[test]
    fn scaled_margin_scales_proportionally_and_dampens_gpu_bound_cpu_boost() {
        assert!((PidController::scaled_margin_fps(2.0, 30.0) - 1.0).abs() < 1e-6);
        assert!((PidController::scaled_margin_fps(2.0, 60.0) - 2.0).abs() < 1e-6);
        assert!((PidController::scaled_margin_fps(2.0, 120.0) - 4.0).abs() < 1e-6);
        assert_eq!(PidController::scaled_margin_fps(0.0, 120.0), 0.0);

        let mut cpu_bound = PidController::new(PidParams::default(), 0.50);
        let mut gpu_bound = PidController::new(PidParams::default(), 0.50);
        let (up_cpu, err_cpu) = cpu_bound.step_with_gpu(24.0, 60.0, 2.0, Some(0.40), Some(45.0));
        let (up_gpu, err_gpu) = gpu_bound.step_with_gpu(24.0, 60.0, 2.0, Some(0.40), Some(96.0));
        assert!(err_cpu > 0.015 && err_gpu > 0.015);
        assert!(
            up_gpu < up_cpu,
            "GPU-bound miss should dampen CPU boost ({up_gpu} vs {up_cpu})"
        );
    }

    #[test]
    fn gpu_headroom_controller_scales_with_load_miss_and_thermal_ceil() {
        let mut gpu = GpuHeadroomController::new();
        // Low GPU load & smooth frames -> steps down toward 0.35 floor
        for _ in 0..20 {
            gpu.update(Some(40.0), false, 1.0);
        }
        assert!((gpu.perf_index() - GPU_PERF_FLOOR).abs() < 1e-6);

        // GPU-bound miss -> steps up quickly
        let boosted = gpu.update(Some(95.0), true, 1.0);
        assert!(boosted > GPU_PERF_FLOOR + 0.10);

        // Thermal ceiling caps GPU ratio
        let capped = gpu.update(Some(98.0), true, 0.60);
        assert!(capped <= 0.60 + 1e-6);
    }

    fn pulse_in(
        now_ms: u64,
        raw_error: f64,
        frametime_ms: f64,
        accepted_frames: usize,
    ) -> UclampPulseInput {
        UclampPulseInput {
            now_ms,
            raw_error,
            frametime_ms,
            accepted_frames,
            has_new_frames: true,
            active_allowed: true,
            gpu_bound: false,
            core_temp_mc: Some(60_000),
            core_temp_thresh_mc: 78_000,
        }
    }

    #[test]
    fn uclamp_pulse_thresholds_and_frametime_gate() {
        let mut ctrl = UclampPulseController::new();
        assert_eq!(ctrl.update(pulse_in(1000, 0.30, 24.0, 2)), None);
        assert_eq!(ctrl.update(pulse_in(1050, 0.55, 150.0, 1)), None);
        assert_eq!(ctrl.update(pulse_in(1100, 0.60, 180.0, 1)), None);
        assert_eq!(ctrl.update(pulse_in(1150, 0.31, 24.0, 2)), Some(35));
        assert_eq!(ctrl.update(pulse_in(1200, 0.51, 28.0, 2)), Some(50));
        assert_eq!(ctrl.next_wake_in_ms(1200), Some(750));
    }

    #[test]
    fn uclamp_pulse_gpu_bound_and_thermal_suppress_and_abort() {
        let mut ctrl = UclampPulseController::new();
        let mut gpu = pulse_in(1000, 0.55, 28.0, 1);
        gpu.gpu_bound = true;
        assert_eq!(ctrl.update(gpu), None);

        let mut hot = pulse_in(1050, 0.55, 28.0, 1);
        hot.core_temp_mc = Some(75_000);
        assert_eq!(ctrl.update(hot), None);

        let mut unknown = pulse_in(1060, 0.55, 28.0, 1);
        unknown.core_temp_mc = None;
        assert_eq!(ctrl.update(unknown), None);

        let mut ok = pulse_in(1100, 0.45, 25.0, 1);
        ok.core_temp_mc = Some(74_999);
        assert_eq!(ctrl.update(ok), Some(35));

        let mut gpu_abort = pulse_in(1150, 0.45, 25.0, 1);
        gpu_abort.gpu_bound = true;
        assert_eq!(ctrl.update(gpu_abort), None);
        assert_eq!(ctrl.cooldown_until_ms(), 1150 + UCLAMP_PULSE_COOLDOWN_MS);

        assert_eq!(ctrl.update(pulse_in(2650, 0.60, 28.0, 1)), Some(50));
        let mut temp_abort = pulse_in(2700, 0.60, 28.0, 1);
        temp_abort.core_temp_mc = Some(78_000);
        assert_eq!(ctrl.update(temp_abort), None);

        assert_eq!(ctrl.update(pulse_in(4200, 0.40, 25.0, 1)), Some(35));
        let mut inactive = pulse_in(4250, 0.40, 25.0, 1);
        inactive.active_allowed = false;
        assert_eq!(ctrl.update(inactive), None);
        assert_eq!(ctrl.next_wake_in_ms(4250), None);
    }

    #[test]
    fn uclamp_pulse_timing_early_release_max_and_backoff() {
        let mut ctrl = UclampPulseController::new();
        assert_eq!(ctrl.update(pulse_in(1000, 0.40, 25.0, 1)), Some(35));
        assert_eq!(ctrl.update(pulse_in(1050, 0.04, 16.0, 1)), Some(35));
        assert_eq!(ctrl.update(pulse_in(1100, 0.02, 16.0, 1)), Some(35));
        assert_eq!(ctrl.next_wake_in_ms(1100), Some(100));
        assert_eq!(ctrl.update(pulse_in(1200, 0.02, 16.0, 1)), None);
        assert_eq!(ctrl.cooldown_until_ms(), 2700);

        assert_eq!(ctrl.update(pulse_in(2699, 0.60, 28.0, 1)), None);
        assert_eq!(ctrl.update(pulse_in(2700, 0.60, 28.0, 1)), Some(50));
        assert_eq!(ctrl.update(pulse_in(2750, 0.01, 16.0, 4)), Some(50));
        let mut poll = pulse_in(2900, 0.0, 0.0, 0);
        poll.has_new_frames = false;
        assert_eq!(ctrl.update(poll), None);

        let mut t = 4400u64;
        for expected_cd in [3000u64, 6000, 8000, 8000] {
            assert_eq!(ctrl.update(pulse_in(t, 0.55, 28.0, 1)), Some(50));
            assert_eq!(ctrl.update(pulse_in(t + 799, 0.30, 24.0, 1)), Some(50));
            assert_eq!(ctrl.update(pulse_in(t + 800, 0.30, 24.0, 1)), None);
            assert_eq!(ctrl.cooldown_until_ms(), t + 800 + expected_cd);
            t = t + 800 + expected_cd;
        }

        assert_eq!(ctrl.update(pulse_in(t, 0.55, 28.0, 1)), Some(50));
        assert_eq!(ctrl.update(pulse_in(t + 100, 0.15, 20.0, 1)), Some(50));
        assert_eq!(ctrl.update(pulse_in(t + 800, 0.35, 24.0, 1)), None);
        assert_eq!(ctrl.cooldown_until_ms(), t + 800 + UCLAMP_PULSE_COOLDOWN_MS);
    }

    #[test]
    fn step_with_gpu_reports_raw_error_when_pinned_at_ceil() {
        let mut pid = PidController::new(PidParams::default(), 1.0);
        let (perf, raw_err) = pid.step_with_gpu(24.0, 60.0, 2.0, Some(0.85), Some(95.0));
        assert!((perf - 1.0).abs() < 1e-6);
        assert!(raw_err > 0.015);
    }
}

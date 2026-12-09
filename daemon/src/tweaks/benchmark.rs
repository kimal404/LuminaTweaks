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

use serde::Serialize;
use std::fs;
use std::os::unix::fs::PermissionsExt;
use std::path::Path;
use std::sync::OnceLock;
use std::time::{Duration, Instant, SystemTime, UNIX_EPOCH};

pub const BENCHMARK_DIR: &str = "/data/adb/.config/lumina/benchmarks";
pub const AUTO_CONFIG_PATH: &str = "/data/adb/.config/lumina/benchmark_auto";
const BENCH_PROP: &str = "sys.lumina.bench";

const HIST_BUCKETS: usize = 256;
const MAX_SAVED_SESSIONS: usize = 30;
const MAX_TIMELINE_POINTS: usize = 7200;
const MIN_AUTO_DURATION_SECS: u64 = 60;
const MIN_MANUAL_DURATION_SECS: u64 = 10;
const AUTO_WARMUP_SECS: u64 = 15;
const MANUAL_WARMUP_SECS: u64 = 1;
const MAX_VALID_FRAMETIME_MS: f32 = 250.0;
const MIN_VALID_FPS: f32 = 5.0;
const JANK_MIN_FT_MS: f32 = 25.0;
const JANK_EMA_MULTIPLIER: f32 = 2.5;
const LOADING_FT_THRESHOLD_MS: f32 = 50.0;
const LOADING_FPS_THRESHOLD: f32 = 20.0;
const LOADING_CONFIRM_DURATION: Duration = Duration::from_secs(2);
const LOADING_RECOVERY_FRAMES: u32 = 15;
const NORMAL_STREAK_TO_FLUSH: u32 = 5;
const MAX_PENDING_SLOW_FRAMES: usize = 128;
const TIMELINE_INTERVAL: Duration = Duration::from_secs(1);

fn epoch_ms() -> u64 {
    SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map(|d| d.as_millis() as u64)
        .unwrap_or(0)
}

fn round1(value: f32) -> f32 {
    if !value.is_finite() {
        return 0.0;
    }
    (value * 10.0).round() / 10.0
}

fn round2(value: f32) -> f32 {
    if !value.is_finite() {
        return 0.0;
    }
    (value * 100.0).round() / 100.0
}

fn to_x10(value: f32) -> u16 {
    if !value.is_finite() || value <= 0.0 {
        return 0;
    }
    (value * 10.0).round().clamp(0.0, u16::MAX as f32) as u16
}

pub fn reload_auto_config() -> bool {
    let enabled = fs::read_to_string(AUTO_CONFIG_PATH)
        .map(|raw| matches!(raw.trim().to_ascii_lowercase().as_str(), "1" | "true" | "on"))
        .unwrap_or(false);
    crate::core::ipc::set_bench_auto_flag(enabled);
    enabled
}

pub fn is_auto_enabled() -> bool {
    crate::core::ipc::bench_auto_flag()
}

pub fn set_auto_enabled(enabled: bool) {
    crate::core::ipc::set_bench_auto_flag(enabled);
    if let Some(parent) = Path::new(AUTO_CONFIG_PATH).parent() {
        let _ = fs::create_dir_all(parent);
    }
    let temp = format!("{}.tmp", AUTO_CONFIG_PATH);
    let body = if enabled { "1\n" } else { "0\n" };
    if fs::write(&temp, body).is_ok() {
        let _ = fs::set_permissions(&temp, fs::Permissions::from_mode(0o644));
        let _ = fs::rename(&temp, AUTO_CONFIG_PATH);
    }
}

fn publish_status(active: Option<(&str, u64, Instant)>) {
    match active {
        Some((pkg, start_ms, started)) => {
            crate::core::ipc::set_bench_status(Some((pkg, started)));
            let elapsed = started.elapsed().as_secs();
            let val = format!("1 {} {} {}", start_ms, elapsed, pkg);
            let _ = crate::core::sysprop::set(BENCH_PROP, &val);
        }
        None => {
            crate::core::ipc::set_bench_status(None);
            let _ = crate::core::sysprop::set(BENCH_PROP, "0");
        }
    }
}

fn temp_sysfs_path() -> Option<&'static str> {
    static PATH: OnceLock<Option<&'static str>> = OnceLock::new();
    *PATH.get_or_init(|| {
        for candidate in [
            "/sys/class/power_supply/battery/temp",
            "/sys/class/power_supply/bms/temp",
            "/sys/class/thermal/thermal_zone0/temp",
        ] {
            if Path::new(candidate).exists() {
                return Some(candidate);
            }
        }
        None
    })
}

fn read_temp_c() -> f32 {
    let Some(path) = temp_sysfs_path() else {
        return 0.0;
    };
    let Ok(raw) = fs::read_to_string(path) else {
        return 0.0;
    };
    let Ok(val) = raw.trim().parse::<f32>() else {
        return 0.0;
    };
    let c = if val > 1000.0 {
        val / 1000.0
    } else if val > 100.0 {
        val / 10.0
    } else {
        val
    };
    c.clamp(0.0, 100.0)
}

fn battery_supply_dir() -> Option<&'static str> {
    static DIR: OnceLock<Option<&'static str>> = OnceLock::new();
    *DIR.get_or_init(|| {
        for candidate in ["/sys/class/power_supply/battery", "/sys/class/power_supply/bms"] {
            if Path::new(candidate).is_dir() {
                return Some(candidate);
            }
        }
        None
    })
}

fn read_battery_pct() -> Option<u8> {
    let dir = battery_supply_dir()?;
    let raw = fs::read_to_string(format!("{}/capacity", dir)).ok()?;
    let pct = raw.trim().parse::<i32>().ok()?;
    Some(pct.clamp(0, 100) as u8)
}

fn read_discharge_power_w() -> Option<f32> {
    let dir = battery_supply_dir()?;
    if let Ok(status) = fs::read_to_string(format!("{}/status", dir)) {
        let s = status.trim();
        if s.eq_ignore_ascii_case("Charging") || s.eq_ignore_ascii_case("Full") {
            return None;
        }
    }
    let raw_v = fs::read_to_string(format!("{}/voltage_now", dir))
        .ok()?
        .trim()
        .parse::<f32>()
        .ok()?;
    let raw_c = fs::read_to_string(format!("{}/current_now", dir))
        .ok()?
        .trim()
        .parse::<f32>()
        .ok()?
        .abs();
    if raw_v <= 0.0 || raw_c <= 0.0 {
        return None;
    }
    let volts = if raw_v > 100_000.0 {
        raw_v / 1_000_000.0
    } else if raw_v > 100.0 {
        raw_v / 1_000.0
    } else {
        raw_v
    };
    let amps = if raw_c > 20_000.0 {
        raw_c / 1_000_000.0
    } else {
        raw_c / 1_000.0
    };
    let watts = volts * amps;
    if watts.is_finite() && (0.1..=35.0).contains(&watts) {
        Some(watts)
    } else {
        None
    }
}

fn bucket_index(ft_ms: f32) -> usize {
    if !ft_ms.is_finite() || ft_ms <= 0.0 {
        return 0;
    }
    if ft_ms < 100.0 {
        ((ft_ms * 2.0) as usize).min(199)
    } else {
        let extra = ((ft_ms - 100.0) / 5.0) as usize;
        (200 + extra).min(HIST_BUCKETS - 1)
    }
}

fn bucket_midpoint_ms(idx: usize) -> f64 {
    if idx < 200 {
        (idx as f64) * 0.5 + 0.25
    } else if idx < HIST_BUCKETS - 1 {
        100.0 + ((idx - 200) as f64) * 5.0 + 2.5
    } else {
        400.0
    }
}

fn sanitize_pkg(pkg: &str) -> String {
    pkg.chars()
        .map(|c| {
            if c.is_ascii_alphanumeric() || c == '.' || c == '_' || c == '-' {
                c
            } else {
                '_'
            }
        })
        .collect()
}

#[derive(Clone, Copy, PartialEq, Eq)]
pub enum RecordMode {
    Auto,
    Manual,
}

impl RecordMode {
    fn as_str(self) -> &'static str {
        match self {
            RecordMode::Auto => "auto",
            RecordMode::Manual => "manual",
        }
    }

    fn min_duration_secs(self) -> u64 {
        match self {
            RecordMode::Auto => MIN_AUTO_DURATION_SECS,
            RecordMode::Manual => MIN_MANUAL_DURATION_SECS,
        }
    }

    fn warmup_duration(self) -> Duration {
        match self {
            RecordMode::Auto => Duration::from_secs(AUTO_WARMUP_SECS),
            RecordMode::Manual => Duration::from_secs(MANUAL_WARMUP_SECS),
        }
    }
}

#[derive(Serialize)]
struct BenchmarkReport {
    version: u8,
    id: String,
    package: String,
    mode: &'static str,
    profile: String,
    backend: String,
    target_hz: u32,
    start_ms: u64,
    end_ms: u64,
    duration_s: u64,
    frames: u64,
    avg_fps: f32,
    one_percent_low: f32,
    min_fps: f32,
    avg_frametime_ms: f32,
    jank_count: u32,
    temp_avg: f32,
    temp_max: f32,
    batt_start: i16,
    batt_end: i16,
    power_avg_w: f32,
    timeline: Vec<[u16; 3]>,
}

struct ActiveSession {
    package: String,
    mode: RecordMode,
    profile: String,
    backend: String,
    target_hz: u32,
    start_ms: u64,
    started_at: Instant,
    last_timeline_at: Option<Instant>,
    buckets: [u32; HIST_BUCKETS],
    total_frames: u64,
    total_ft_ms: f64,
    has_raw_frames: bool,
    ema_ft_ms: f32,
    jank_count: u32,
    min_fps: f32,
    temp_sum: f64,
    temp_samples: u32,
    temp_max: f32,
    batt_start: Option<u8>,
    power_sum_w: f64,
    power_samples: u32,
    timeline: Vec<[u16; 3]>,
    pending_slow_frames: Vec<f32>,
    pending_slow_ticks: Vec<(f32, f32, f32)>,
    pending_slow_started: Option<Instant>,
    idle_since: Option<Instant>,
    in_loading: bool,
    normal_frame_streak: u32,
    recovery_frames_left: u32,
}

impl ActiveSession {
    fn new(package: &str, mode: RecordMode, profile: &str, target_hz: u32) -> Self {
        let start_ms = epoch_ms();
        let started_at = Instant::now();
        let initial_ema = if target_hz >= 30 {
            (1000.0 / target_hz as f32).clamp(4.0, 33.3)
        } else {
            16.6
        };
        publish_status(Some((package, start_ms, started_at)));
        Self {
            package: package.to_string(),
            mode,
            profile: profile.to_string(),
            backend: "unknown".to_string(),
            target_hz,
            start_ms,
            started_at,
            last_timeline_at: None,
            buckets: [0u32; HIST_BUCKETS],
            total_frames: 0,
            total_ft_ms: 0.0,
            has_raw_frames: false,
            ema_ft_ms: initial_ema,
            jank_count: 0,
            min_fps: f32::MAX,
            temp_sum: 0.0,
            temp_samples: 0,
            temp_max: 0.0,
            batt_start: read_battery_pct(),
            power_sum_w: 0.0,
            power_samples: 0,
            timeline: Vec::with_capacity(128),
            pending_slow_frames: Vec::with_capacity(32),
            pending_slow_ticks: Vec::with_capacity(4),
            pending_slow_started: None,
            idle_since: None,
            in_loading: false,
            normal_frame_streak: 0,
            recovery_frames_left: 0,
        }
    }

    fn fps_cap(&self) -> f32 {
        if self.target_hz >= 30 {
            self.target_hz as f32
        } else {
            360.0
        }
    }

    fn in_warmup(&self) -> bool {
        self.started_at.elapsed() < self.mode.warmup_duration()
    }

    fn enter_loading(&mut self) {
        self.in_loading = true;
        self.recovery_frames_left = LOADING_RECOVERY_FRAMES;
        self.normal_frame_streak = 0;
        self.pending_slow_frames.clear();
        self.pending_slow_ticks.clear();
    }

    fn commit_frametime(&mut self, ft_ms: f32, count_jank: bool) {
        let idx = bucket_index(ft_ms);
        self.buckets[idx] = self.buckets[idx].saturating_add(1);
        self.total_frames = self.total_frames.saturating_add(1);
        self.total_ft_ms += ft_ms as f64;

        if count_jank {
            if self.total_frames > 30
                && ft_ms > JANK_MIN_FT_MS
                && ft_ms > self.ema_ft_ms * JANK_EMA_MULTIPLIER
            {
                self.jank_count = self.jank_count.saturating_add(1);
            }
            self.ema_ft_ms = self.ema_ft_ms * 0.92 + ft_ms * 0.08;
        }
    }

    fn commit_timeline_point(&mut self, fps: f32, ft_ms: f32, temp: f32) {
        if temp > 0.0 {
            self.temp_sum += temp as f64;
            self.temp_samples = self.temp_samples.saturating_add(1);
            if temp > self.temp_max {
                self.temp_max = temp;
            }
        }
        if let Some(power_w) = read_discharge_power_w() {
            self.power_sum_w += power_w as f64;
            self.power_samples = self.power_samples.saturating_add(1);
        }
        if fps < self.min_fps {
            self.min_fps = fps;
        }
        if self.timeline.len() < MAX_TIMELINE_POINTS {
            self.timeline.push([to_x10(fps), to_x10(ft_ms), to_x10(temp)]);
        }
    }

    fn record_frametime(&mut self, ft_ms: f32, count_jank: bool) {
        if self.in_warmup() || !ft_ms.is_finite() || ft_ms <= 0.1 {
            return;
        }

        if ft_ms > MAX_VALID_FRAMETIME_MS {
            self.normal_frame_streak = 0;
            let started = *self.pending_slow_started.get_or_insert_with(Instant::now);
            if self.in_loading
                || ft_ms >= 1000.0
                || started.elapsed() >= LOADING_CONFIRM_DURATION
            {
                self.enter_loading();
            }
            return;
        }

        self.idle_since = None;

        if ft_ms >= LOADING_FT_THRESHOLD_MS {
            self.normal_frame_streak = 0;
            if self.in_loading {
                self.recovery_frames_left = LOADING_RECOVERY_FRAMES;
                return;
            }
            let started = *self.pending_slow_started.get_or_insert_with(Instant::now);
            if started.elapsed() >= LOADING_CONFIRM_DURATION {
                self.enter_loading();
                return;
            }
            if self.pending_slow_frames.len() < MAX_PENDING_SLOW_FRAMES {
                self.pending_slow_frames.push(ft_ms);
            }
            return;
        }

        if self.in_loading {
            if self.recovery_frames_left > 0 {
                self.recovery_frames_left -= 1;
                self.ema_ft_ms = self.ema_ft_ms * 0.80 + ft_ms * 0.20;
                self.commit_frametime(ft_ms, false);
                if self.recovery_frames_left == 0 {
                    self.in_loading = false;
                    self.pending_slow_started = None;
                }
                return;
            }
            self.in_loading = false;
            self.pending_slow_started = None;
        }

        if !self.pending_slow_frames.is_empty() || self.pending_slow_started.is_some() {
            self.normal_frame_streak = self.normal_frame_streak.saturating_add(1);
            if self.normal_frame_streak >= NORMAL_STREAK_TO_FLUSH {
                let pending = std::mem::take(&mut self.pending_slow_frames);
                for slow_ft in pending {
                    self.commit_frametime(slow_ft, count_jank);
                }
                self.pending_slow_started = None;
                self.normal_frame_streak = 0;
            }
        }

        self.commit_frametime(ft_ms, count_jank);
    }

    fn push_raw_frame(&mut self, ft_ms: f32) {
        self.has_raw_frames = true;
        self.record_frametime(ft_ms, true);
    }

    fn push_tick(&mut self, fps: f32, ft_ms: f32, backend: &str, feed_histogram: bool) {
        if self.backend == "unknown" || backend == "ebpf" {
            self.backend = backend.to_string();
        }

        let cap = self.fps_cap();
        let clamped_fps = if fps.is_finite() {
            fps.clamp(0.0, cap)
        } else {
            0.0
        };
        let clamped_ft = if !ft_ms.is_finite() || ft_ms <= 0.0 {
            if clamped_fps > 0.0 {
                1000.0 / clamped_fps
            } else {
                0.0
            }
        } else if fps > cap && clamped_fps > 0.0 {
            ft_ms.max(1000.0 / cap)
        } else {
            ft_ms
        };

        if feed_histogram
            && !self.has_raw_frames
            && clamped_fps >= MIN_VALID_FPS
            && clamped_ft > 0.0
            && clamped_ft <= MAX_VALID_FRAMETIME_MS
        {
            self.record_frametime(clamped_ft, true);
        }

        let due = self
            .last_timeline_at
            .map(|at| at.elapsed() >= TIMELINE_INTERVAL)
            .unwrap_or(true);
        if !due {
            return;
        }
        self.last_timeline_at = Some(Instant::now());
        publish_status(Some((&self.package, self.start_ms, self.started_at)));

        if self.in_warmup() {
            return;
        }

        if clamped_fps < MIN_VALID_FPS || clamped_ft > MAX_VALID_FRAMETIME_MS {
            let started = *self.pending_slow_started.get_or_insert_with(Instant::now);
            if self.in_loading || started.elapsed() >= LOADING_CONFIRM_DURATION {
                self.enter_loading();
            }
            return;
        }

        self.idle_since = None;
        let temp = read_temp_c();

        if clamped_fps < LOADING_FPS_THRESHOLD {
            if self.in_loading {
                self.recovery_frames_left = LOADING_RECOVERY_FRAMES;
                return;
            }
            let started = *self.pending_slow_started.get_or_insert_with(Instant::now);
            self.pending_slow_ticks.push((clamped_fps, clamped_ft, temp));
            if self.pending_slow_ticks.len() >= 2 || started.elapsed() >= LOADING_CONFIRM_DURATION {
                self.enter_loading();
            }
            return;
        }

        if self.in_loading {
            if !self.has_raw_frames || self.recovery_frames_left == 0 {
                self.in_loading = false;
                self.pending_slow_started = None;
            } else {
                return;
            }
        }

        if !self.pending_slow_ticks.is_empty() {
            let pending = std::mem::take(&mut self.pending_slow_ticks);
            for (p_fps, p_ft, p_temp) in pending {
                self.commit_timeline_point(p_fps, p_ft, p_temp);
            }
        }

        self.commit_timeline_point(clamped_fps, clamped_ft, temp);
    }

    fn heartbeat(&mut self) {
        publish_status(Some((&self.package, self.start_ms, self.started_at)));
        if self.in_warmup() {
            return;
        }
        let idle_at = *self.idle_since.get_or_insert_with(Instant::now);
        let slow_expired = self
            .pending_slow_started
            .map(|at| at.elapsed() >= LOADING_CONFIRM_DURATION)
            .unwrap_or(false);
        if idle_at.elapsed() >= LOADING_CONFIRM_DURATION || slow_expired {
            self.enter_loading();
        }
    }

    fn compute_one_percent_low(&self) -> f32 {
        if self.total_frames == 0 {
            return 0.0;
        }
        let target = ((self.total_frames as f64) * 0.01).ceil().max(1.0) as u64;
        let mut remaining = target;
        let mut worst_ms = 0.0f64;
        for idx in (0..HIST_BUCKETS).rev() {
            let count = self.buckets[idx] as u64;
            if count == 0 {
                continue;
            }
            let take = count.min(remaining);
            worst_ms += (take as f64) * bucket_midpoint_ms(idx);
            remaining -= take;
            if remaining == 0 {
                break;
            }
        }
        if worst_ms <= 0.0 {
            return 0.0;
        }
        let avg_worst_ft = worst_ms / (target as f64);
        ((1000.0 / avg_worst_ft) as f32).clamp(0.0, self.fps_cap())
    }

    fn finish_and_save(self) {
        publish_status(None);

        let duration_s = self.started_at.elapsed().as_secs();
        let min_dur = self.mode.min_duration_secs();
        if duration_s < min_dur || self.total_frames < 5 || self.timeline.len() < 3 {
            crate::log!(
                "[BENCH] discarded {} ({}s < {}s min, frames={})",
                self.package,
                duration_s,
                min_dur,
                self.total_frames
            );
            return;
        }

        let cap = self.fps_cap();
        let raw_avg_ft = (self.total_ft_ms / self.total_frames as f64) as f32;
        let avg_fps = if raw_avg_ft > 0.0 {
            (1000.0 / raw_avg_ft).clamp(0.0, cap)
        } else {
            0.0
        };
        let avg_ft = if self.target_hz >= 30 && raw_avg_ft > 0.0 {
            raw_avg_ft.max(1000.0 / cap)
        } else {
            raw_avg_ft
        };
        let one_pct = self.compute_one_percent_low().min(cap);
        let min_fps = if self.min_fps.is_finite() && self.min_fps < f32::MAX {
            self.min_fps.min(cap)
        } else {
            one_pct
        };
        let temp_avg = if self.temp_samples > 0 {
            (self.temp_sum / self.temp_samples as f64) as f32
        } else {
            0.0
        };

        let cap_x10 = to_x10(cap);
        let min_ft_x10 = if self.target_hz >= 30 {
            to_x10(1000.0 / cap)
        } else {
            0
        };
        let mut timeline = self.timeline;
        for pt in &mut timeline {
            if pt[0] > cap_x10 {
                pt[0] = cap_x10;
            }
            if min_ft_x10 > 0 && pt[1] > 0 && pt[1] < min_ft_x10 {
                pt[1] = min_ft_x10;
            }
        }

        let safe_pkg = sanitize_pkg(&self.package);
        let id = format!("{}_{}", self.start_ms, safe_pkg);
        let report = BenchmarkReport {
            version: 1,
            id: id.clone(),
            package: self.package.clone(),
            mode: self.mode.as_str(),
            profile: self.profile.clone(),
            backend: self.backend.clone(),
            target_hz: self.target_hz,
            start_ms: self.start_ms,
            end_ms: epoch_ms(),
            duration_s,
            frames: self.total_frames,
            avg_fps: round1(avg_fps),
            one_percent_low: round1(one_pct),
            min_fps: round1(min_fps),
            avg_frametime_ms: round1(avg_ft),
            jank_count: self.jank_count,
            temp_avg: round1(temp_avg),
            temp_max: round1(self.temp_max),
            batt_start: self.batt_start.map(i16::from).unwrap_or(-1),
            batt_end: read_battery_pct().map(i16::from).unwrap_or(-1),
            power_avg_w: if self.power_samples > 0 {
                round2((self.power_sum_w / self.power_samples as f64) as f32)
            } else {
                0.0
            },
            timeline,
        };

        if let Err(err) = write_report(&id, &report) {
            crate::log!("[BENCH] save failed ({}): {}", id, err);
            return;
        }
        prune_old_reports();
        crate::log!(
            "[BENCH] saved {} ({}s, avg={:.1}, 1%low={:.1}, max_temp={:.1}C, mode={})",
            self.package,
            duration_s,
            report.avg_fps,
            report.one_percent_low,
            report.temp_max,
            report.mode
        );
    }
}

fn write_report(id: &str, report: &BenchmarkReport) -> std::io::Result<()> {
    fs::create_dir_all(BENCHMARK_DIR)?;
    let _ = fs::set_permissions(BENCHMARK_DIR, fs::Permissions::from_mode(0o755));
    let json = serde_json::to_string(report)
        .map_err(|e| std::io::Error::new(std::io::ErrorKind::Other, e))?;
    let path = format!("{}/{}.json", BENCHMARK_DIR, id);
    let temp = format!("{}.tmp", path);
    fs::write(&temp, json.as_bytes())?;
    let _ = fs::set_permissions(&temp, fs::Permissions::from_mode(0o644));
    fs::rename(&temp, &path)?;
    Ok(())
}

fn prune_old_reports() {
    let Ok(entries) = fs::read_dir(BENCHMARK_DIR) else {
        return;
    };
    let mut files: Vec<String> = entries
        .flatten()
        .filter_map(|e| {
            let name = e.file_name().to_string_lossy().into_owned();
            name.ends_with(".json").then_some(name)
        })
        .collect();
    if files.len() <= MAX_SAVED_SESSIONS {
        return;
    }
    files.sort_unstable();
    let remove_count = files.len().saturating_sub(MAX_SAVED_SESSIONS);
    for old in files.into_iter().take(remove_count) {
        let _ = fs::remove_file(format!("{}/{}", BENCHMARK_DIR, old));
    }
}

pub struct BenchmarkRecorder {
    active: Option<ActiveSession>,
    auto_suppressed_pkg: Option<String>,
    cached_auto_pkg: Option<String>,
    cached_auto_enabled: bool,
    cached_auto_at: Option<Instant>,
}

impl BenchmarkRecorder {
    pub fn new() -> Self {
        reload_auto_config();
        publish_status(None);
        Self {
            active: None,
            auto_suppressed_pkg: None,
            cached_auto_pkg: None,
            cached_auto_enabled: false,
            cached_auto_at: None,
        }
    }

    fn is_pkg_auto_enabled(&mut self, pkg: &str) -> bool {
        let fresh = self.cached_auto_pkg.as_deref() == Some(pkg)
            && self
                .cached_auto_at
                .map(|at| at.elapsed() < Duration::from_secs(2))
                .unwrap_or(false);
        if !fresh {
            self.cached_auto_pkg = Some(pkg.to_string());
            self.cached_auto_enabled = crate::core::detector::is_app_benchmark_enabled(pkg);
            self.cached_auto_at = Some(Instant::now());
        }
        self.cached_auto_enabled
    }

    pub fn is_active(&self) -> bool {
        self.active.is_some()
    }

    pub fn sync_target(
        &mut self,
        package: Option<&str>,
        game_active: bool,
        profile: &str,
        target_hz: u32,
    ) {
        let pkg_changed = self
            .active
            .as_ref()
            .map(|s| Some(s.package.as_str()) != package)
            .unwrap_or(false);

        if pkg_changed || package.is_none() {
            if let Some(session) = self.active.take() {
                session.finish_and_save();
            }
            if package.is_none() || self.auto_suppressed_pkg.as_deref() != package {
                self.auto_suppressed_pkg = None;
            }
        }

        let pkg_auto = package
            .map(|pkg| self.is_pkg_auto_enabled(pkg))
            .unwrap_or(false);

        if let Some(session) = self.active.as_mut() {
            if !profile.is_empty() {
                session.profile = profile.to_string();
            }
            if target_hz >= 30 {
                session.target_hz = target_hz;
            }
            if session.mode == RecordMode::Auto && (!game_active || !pkg_auto) {
                if let Some(s) = self.active.take() {
                    s.finish_and_save();
                }
            }
            return;
        }

        if let Some(pkg) = package {
            if game_active
                && pkg_auto
                && self.auto_suppressed_pkg.as_deref() != Some(pkg)
            {
                self.active = Some(ActiveSession::new(pkg, RecordMode::Auto, profile, target_hz));
                crate::log!("[BENCH] started auto ({}, profile={})", pkg, profile);
            }
        }
    }

    pub fn start_manual(&mut self, package: Option<&str>, profile: &str, target_hz: u32) {
        let Some(pkg) = package else {
            return;
        };
        if self.active.is_some() {
            return;
        }
        self.auto_suppressed_pkg = None;
        self.active = Some(ActiveSession::new(pkg, RecordMode::Manual, profile, target_hz));
        crate::log!("[BENCH] started manual ({}, profile={})", pkg, profile);
    }

    pub fn stop_manual(&mut self) {
        if let Some(session) = self.active.take() {
            self.auto_suppressed_pkg = Some(session.package.clone());
            session.finish_and_save();
        }
    }

    pub fn toggle_manual(&mut self, package: Option<&str>, profile: &str, target_hz: u32) {
        if self.active.is_some() {
            self.stop_manual();
        } else {
            self.start_manual(package, profile, target_hz);
        }
    }

    pub fn on_auto_changed(
        &mut self,
        enabled: bool,
        package: Option<&str>,
        game_active: bool,
        profile: &str,
        target_hz: u32,
    ) {
        set_auto_enabled(enabled);
        self.cached_auto_at = None;
        if !enabled {
            if self
                .active
                .as_ref()
                .map(|s| s.mode == RecordMode::Auto)
                .unwrap_or(false)
            {
                if let Some(s) = self.active.take() {
                    s.finish_and_save();
                }
            }
        } else {
            self.auto_suppressed_pkg = None;
            self.sync_target(package, game_active, profile, target_hz);
        }
    }

    pub fn push_raw_frame(&mut self, ft_ms: f32) {
        if let Some(session) = self.active.as_mut() {
            session.push_raw_frame(ft_ms);
        }
    }

    pub fn push_ebpf_tick(&mut self, fps: f32, ft_ms: f32) {
        if let Some(session) = self.active.as_mut() {
            session.push_tick(fps, ft_ms, "ebpf", false);
        }
    }

    pub fn push_fallback_tick(&mut self, fps: f32, ft_ms: f32, backend: &str) {
        if let Some(session) = self.active.as_mut() {
            session.push_tick(fps, ft_ms, backend, true);
        }
    }

    pub fn heartbeat(&mut self) {
        if let Some(session) = self.active.as_mut() {
            session.heartbeat();
        }
    }

    pub fn shutdown(&mut self) {
        if let Some(session) = self.active.take() {
            session.finish_and_save();
        }
        publish_status(None);
    }
}

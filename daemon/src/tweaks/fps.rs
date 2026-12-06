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

use std::collections::{HashMap, HashSet, VecDeque};
use std::fs;
use std::os::unix::fs::PermissionsExt;
use std::path::Path;
use std::process::{Command, Stdio};
use std::sync::mpsc::{self, Receiver, Sender};
use std::sync::{Arc, Mutex, OnceLock};
use std::thread;
use std::time::{Duration, Instant, SystemTime, UNIX_EPOCH};

use kala_ebpf::FrameProbe;

const STATUS_PATH: &str = "/data/adb/.config/lumina/fps.txt";
pub const PUBLIC_STATUS_PATH: &str = "/data/local/tmp/lumina.fps";
const METHOD_PIN_PATH: &str = "/data/adb/.config/lumina/fps_method";

const APP_FPS_PATH: &str = "/data/data/com.luminatweaks/files/lumina.fps";
const APP_PACKAGE_DIR: &str = "/data/data/com.luminatweaks";
const FAST_INTERVAL: Duration = Duration::from_millis(200);
const SAMPLE_INTERVAL: Duration = Duration::from_millis(500);
const SLOW_INTERVAL: Duration = Duration::from_millis(1000);
const IDLE_INTERVAL: Duration = Duration::from_secs(20);
const LOAD_SAMPLE_INTERVAL: Duration = Duration::from_millis(500);
const PIN_CHECK_INTERVAL: Duration = Duration::from_secs(2);
const RETRY_SOURCE_AFTER: Duration = Duration::from_secs(10);
const MAX_CONSECUTIVE_MISSES: u32 = 3;
const WINDOW_NS: u64 = 500_000_000;
const STALE_NS: u64 = 1_000_000_000;
const EBPF_WINDOW: Duration = Duration::from_millis(500);
const TASK_FPS_WARMUP: Duration = Duration::from_millis(2500);
const TASK_FPS_STALE: Duration = Duration::from_millis(2500);
const TIMESTATS_ARM_WARMUP: Duration = Duration::from_millis(450);
const EBPF_MAX_AGE: Duration = Duration::from_millis(1000);
const EBPF_STALE_AFTER: Duration = Duration::from_millis(1000);
const EBPF_WARMUP_TIMEOUT: Duration = Duration::from_secs(3);
const EBPF_RETRY_AFTER: Duration = Duration::from_secs(30);
const EBPF_RESCAN_INTERVAL: Duration = Duration::from_secs(4);
const EBPF_MAX_HISTORY: usize = 144;
const EBPF_MAX_FRAME_TIME: Duration = Duration::from_secs(2);
const IDLE_MARKER: f32 = -1.0;
const FPSGO_STATUS_PATHS: &[&str] = &[
    "/sys/kernel/debug/fpsgo/fstb/fpsgo_status",
    "/sys/kernel/fpsgo/fstb/fpsgo_status",
];

#[repr(C)]
struct Timespec {
    tv_sec: i64,
    tv_nsec: i64,
}

extern "C" {
    fn clock_gettime(clock_id: i32, tp: *mut Timespec) -> i32;
}

const CLOCK_MONOTONIC: i32 = 1;

fn monotonic_ns() -> u64 {
    let mut value = Timespec {
        tv_sec: 0,
        tv_nsec: 0,
    };
    let result = unsafe { clock_gettime(CLOCK_MONOTONIC, &mut value) };
    if result != 0 || value.tv_sec < 0 {
        return 0;
    }
    (value.tv_sec as u64)
        .saturating_mul(1_000_000_000)
        .saturating_add(value.tv_nsec.max(0) as u64)
}

fn bump_memlock() {
    static DONE: OnceLock<()> = OnceLock::new();
    DONE.get_or_init(|| {
        let limit = libc::rlimit {
            rlim_cur: libc::RLIM_INFINITY,
            rlim_max: libc::RLIM_INFINITY,
        };
        unsafe {
            libc::setrlimit(libc::RLIMIT_MEMLOCK, &limit);
        }
    });
}

fn write_status_file(path: &str, frame: &str) {
    let Some(parent) = Path::new(path).parent() else {
        return;
    };
    if fs::create_dir_all(parent).is_err() {
        return;
    }

    let temp = format!("{}.tmp", path);
    if fs::write(&temp, frame).is_ok() {
        let _ = fs::set_permissions(&temp, fs::Permissions::from_mode(0o644));
        let _ = fs::rename(&temp, path);
    }
}

enum GpuSource {
    Pair(String),
    Percent(String),
}

struct LoadSampler {
    previous_cpu: Option<(u64, u64)>,
    gpu_sources: Vec<GpuSource>,
    gpu_clock_sources: Vec<(String, String)>,
    last_cpu: f32,
    last_gpu: f32,
    last_sampled: Option<Instant>,
}

impl LoadSampler {
    fn new() -> Self {
        Self {
            previous_cpu: None,
            gpu_sources: discover_gpu_sources(),
            gpu_clock_sources: discover_gpu_clock_sources(),
            last_cpu: 0.0,
            last_gpu: 0.0,
            last_sampled: None,
        }
    }

    fn sample(&mut self) -> (f32, f32, bool) {
        let now = Instant::now();
        if self
            .last_sampled
            .map(|at| now.saturating_duration_since(at) < LOAD_SAMPLE_INTERVAL)
            .unwrap_or(false)
        {
            return (self.last_cpu, self.last_gpu, false);
        }
        self.last_sampled = Some(now);
        if let Some(value) = self.sample_cpu() {
            self.last_cpu = value;
        }
        if let Some(value) = self.sample_gpu() {
            self.last_gpu = value;
        }
        (self.last_cpu, self.last_gpu, true)
    }

    fn sample_cpu(&mut self) -> Option<f32> {
        let text = fs::read_to_string("/proc/stat").ok()?;
        let line = text.lines().find(|line| line.starts_with("cpu "))?;
        let values: Vec<u64> = line
            .split_whitespace()
            .skip(1)
            .filter_map(|value| value.parse::<u64>().ok())
            .collect();
        if values.len() < 5 {
            return None;
        }
        let idle = values[3].saturating_add(values[4]);
        let total = values
            .iter()
            .fold(0u64, |acc, value| acc.saturating_add(*value));
        let (previous_total, previous_idle) = self.previous_cpu.replace((total, idle))?;
        let total_delta = total.saturating_sub(previous_total);
        let idle_delta = idle.saturating_sub(previous_idle);
        if total_delta == 0 {
            return None;
        }
        let busy = total_delta.saturating_sub(idle_delta) as f32;
        Some((busy * 100.0 / total_delta as f32).clamp(0.0, 100.0))
    }

    fn sample_gpu(&self) -> Option<f32> {
        let mut fallback = None;
        for source in &self.gpu_sources {
            let value = match source {
                GpuSource::Pair(path) => read_gpu_pair(path),
                GpuSource::Percent(path) => read_gpu_percent(path),
            };
            if let Some(value) = value {
                if value > 0.0 {
                    return Some(value);
                }
                fallback = Some(value);
            }
        }
        read_gpu_clock_percent(&self.gpu_clock_sources).or(fallback)
    }
}

fn discover_gpu_clock_sources() -> Vec<(String, String)> {
    let mut pairs = Vec::new();
    for (cur_path, max_path) in [
        ("/sys/kernel/gpu/gpu_clock", "/sys/kernel/gpu/gpu_max_clock"),
        (
            "/sys/class/kgsl/kgsl-3d0/devfreq/cur_freq",
            "/sys/class/kgsl/kgsl-3d0/devfreq/max_freq",
        ),
        (
            "/sys/class/kgsl/kgsl-3d0/gpuclk",
            "/sys/class/kgsl/kgsl-3d0/max_gpuclk",
        ),
    ] {
        if Path::new(cur_path).exists() && Path::new(max_path).exists() {
            pairs.push((cur_path.to_string(), max_path.to_string()));
        }
    }
    if let Ok(entries) = fs::read_dir("/sys/class/devfreq") {
        for entry in entries.flatten() {
            let name = entry.file_name().to_string_lossy().to_ascii_lowercase();
            if !name.contains("gpu") && !name.contains("mali") && !name.contains("kgsl") {
                continue;
            }
            let cur = entry.path().join("cur_freq");
            let max = entry.path().join("max_freq");
            if cur.exists() && max.exists() {
                pairs.push((
                    cur.to_string_lossy().into_owned(),
                    max.to_string_lossy().into_owned(),
                ));
            }
        }
    }
    pairs
}

fn read_gpu_clock_percent(sources: &[(String, String)]) -> Option<f32> {
    for (cur_path, max_path) in sources {
        let cur = fs::read_to_string(cur_path)
            .ok()
            .and_then(|text| text.trim().parse::<u64>().ok());
        let max = fs::read_to_string(max_path)
            .ok()
            .and_then(|text| text.trim().parse::<u64>().ok());
        if let (Some(cur), Some(max)) = (cur, max) {
            if max > 0 {
                return Some((cur as f32 * 100.0 / max as f32).clamp(1.0, 100.0));
            }
        }
    }
    None
}

fn discover_gpu_sources() -> Vec<GpuSource> {
    let mut sources = Vec::new();
    let pair_path = "/sys/class/kgsl/kgsl-3d0/gpubusy";
    if Path::new(pair_path).exists() {
        sources.push(GpuSource::Pair(pair_path.to_string()));
    }
    for path in [
        "/sys/module/ged/parameters/gpu_loading",
        "/sys/kernel/ged/hal/gpu_utilization",
        "/sys/kernel/ged/hal/gpu_loading",
        "/sys/kernel/gpu/gpu_busy",
        "/sys/class/misc/mali0/device/utilization",
        "/sys/class/misc/mali0/device/utilisation",
        "/proc/mali/utilization",
        "/sys/class/devfreq/gpufreq/gpu_busy_percentage",
        "/sys/class/devfreq/gpufreq/gpu_loading",
    ] {
        if Path::new(path).exists() {
            sources.push(GpuSource::Percent(path.to_string()));
        }
    }
    if let Ok(entries) = fs::read_dir("/sys/devices/platform") {
        for entry in entries.flatten() {
            let name = entry.file_name().to_string_lossy().to_ascii_lowercase();
            if !name.contains("mali") && !name.contains("gpu") {
                continue;
            }
            for node in ["utilisation", "utilization", "gpu_loading", "load"] {
                let path = entry.path().join(node);
                if path.is_file() {
                    sources.push(GpuSource::Percent(path.to_string_lossy().into_owned()));
                }
            }
        }
    }
    if let Ok(entries) = fs::read_dir("/sys/class/devfreq") {
        for entry in entries.flatten() {
            let name = entry.file_name().to_string_lossy().to_ascii_lowercase();
            if !name.contains("gpu") && !name.contains("mali") && !name.contains("kgsl") {
                continue;
            }
            for node in [
                "gpu_busy_percentage",
                "gpu_load",
                "utilisation",
                "utilization",
                "load",
            ] {
                let path = entry.path().join(node);
                if path.is_file() {
                    sources.push(GpuSource::Percent(path.to_string_lossy().into_owned()));
                }
            }
        }
    }
    if sources.is_empty() {
        for path in [
            "/sys/class/kgsl/kgsl-3d0/devfreq/gpu_busy_percentage",
            "/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage",
        ] {
            if Path::new(path).exists() {
                sources.push(GpuSource::Percent(path.to_string()));
            }
        }
    }
    sources
}

fn read_gpu_pair(path: &str) -> Option<f32> {
    let text = fs::read_to_string(path).ok()?;
    let mut parts = text.split_whitespace();
    let busy = parts.next()?.parse::<f32>().ok()?;
    let total = parts.next()?.parse::<f32>().ok()?;
    if !busy.is_finite() || !total.is_finite() || total <= 0.0 {
        return None;
    }
    Some((busy / total * 100.0).clamp(0.0, 100.0))
}

fn read_gpu_percent(path: &str) -> Option<f32> {
    let text = fs::read_to_string(path).ok()?;
    parse_leading_number(&text)
        .filter(|value| value.is_finite() && *value >= 0.0)
        .map(|value| value.clamp(0.0, 100.0))
}

fn parse_leading_number(text: &str) -> Option<f32> {
    let start = text
        .char_indices()
        .find(|(_, ch)| ch.is_ascii_digit() || *ch == '-')
        .map(|(index, _)| index)?;
    let rest = &text[start..];
    let end = rest
        .char_indices()
        .find(|(_, ch)| !(ch.is_ascii_digit() || *ch == '.' || *ch == '-'))
        .map(|(index, _)| index)
        .unwrap_or(rest.len());
    rest[..end].parse::<f32>().ok()
}

fn sample_load() -> (f32, f32, bool) {
    static SAMPLER: OnceLock<Mutex<LoadSampler>> = OnceLock::new();
    let sampler = SAMPLER.get_or_init(|| Mutex::new(LoadSampler::new()));
    match sampler.lock() {
        Ok(mut guard) => guard.sample(),
        Err(_) => (0.0, 0.0, false),
    }
}

fn write_status(fps: f32, frametime_ms: f32, game_active: bool, package: Option<&str>) {
    let (cpu, gpu, load_updated) = sample_load();
    let frame = format!(
        "{:.1} {} {:.1} {} {} {:.1} {:.1}",
        fps,
        epoch_ms(),
        frametime_ms.max(0.0),
        if game_active { 1 } else { 0 },
        package.unwrap_or("-"),
        cpu,
        gpu,
    );
    write_status_file(STATUS_PATH, &frame);
    write_status_file(PUBLIC_STATUS_PATH, &frame);
    if Path::new(APP_PACKAGE_DIR).exists() {
        write_status_file(APP_FPS_PATH, &frame);
    }
    publish_property(&frame);
    if load_updated {
        publish_load(cpu, gpu);
    }
}

fn publish_load(cpu: f32, gpu: f32) {
    let _ = crate::core::sysprop::set("sys.lumina.cpu", &format!("{:.1}", cpu));
    let _ = crate::core::sysprop::set("sys.lumina.gpu", &format!("{:.1}", gpu));
}

fn write_idle(game_active: bool, package: Option<&str>) {
    write_status(IDLE_MARKER, 0.0, game_active, package);
}

fn publish_property(frame: &str) {
    let _ = crate::core::sysprop::set("sys.lumina.fps", frame);
}

fn epoch_ms() -> u128 {
    SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map(|duration| duration.as_millis())
        .unwrap_or(0)
}

fn run_command(args: &[&str]) -> Option<String> {
    let (program, rest) = args.split_first()?;
    let output = Command::new(program)
        .args(rest)
        .stdin(Stdio::null())
        .stderr(Stdio::null())
        .output()
        .ok()?;
    if !output.status.success() {
        return None;
    }
    Some(String::from_utf8_lossy(&output.stdout).into_owned())
}

fn dump_sf(args: &[&str]) -> Option<String> {
    if let Some(output) = crate::binder::dump_service("SurfaceFlinger", args) {
        if !output.is_empty() {
            return Some(output);
        }
    }
    let mut cmd = Vec::with_capacity(args.len() + 2);
    cmd.push("dumpsys");
    cmd.push("SurfaceFlinger");
    cmd.extend_from_slice(args);
    run_command(&cmd)
}

fn run_sf_control(args: &[&str]) {
    if crate::binder::dump_service("SurfaceFlinger", args).is_some() {
        return;
    }
    let mut cmd = Vec::with_capacity(args.len() + 2);
    cmd.push("dumpsys");
    cmd.push("SurfaceFlinger");
    cmd.extend_from_slice(args);
    let _ = run_command(&cmd);
}

#[derive(Clone)]
struct RawLayer {
    name: String,
    frames: u64,
    average_fps: f32,
}

fn score_layer(name: &str) -> u8 {
    let lower = name.to_ascii_lowercase();
    let mut score = 0u8;
    if lower.contains("surfaceview") {
        score += 4;
    }
    if lower.contains("blast") {
        score += 2;
    }
    if lower.contains("vulkan") || lower.contains("angle") {
        score += 1;
    }
    score
}

fn is_ignored_layer(lower: &str) -> bool {
    lower.is_empty()
        || lower == "none"
        || lower.contains("background for")
        || lower.contains("dim layer")
        || lower.contains("screenshot")
}

fn parse_timestats_layers(text: &str, package: &str) -> Vec<RawLayer> {
    let package = package.to_ascii_lowercase();
    let mut layers = Vec::new();

    let mut name: Option<String> = None;
    let mut frames: u64 = 0;
    let mut fps: f32 = 0.0;
    let mut waiting_name = false;

    let flush = |name: &Option<String>, frames: u64, fps: f32, out: &mut Vec<RawLayer>| {
        let Some(layer) = name.as_deref() else {
            return;
        };
        let lower = layer.to_ascii_lowercase();
        if !lower.contains(&package) || is_ignored_layer(&lower) || frames == 0 {
            return;
        }
        let average_fps = if fps.is_finite() && (0.0..=360.0).contains(&fps) {
            fps
        } else {
            0.0
        };
        if let Some(existing) = out.iter_mut().find(|item| item.name == layer) {
            existing.frames = existing.frames.saturating_add(frames);
            if average_fps > 0.0 {
                existing.average_fps = average_fps;
            }
        } else {
            out.push(RawLayer {
                name: layer.to_string(),
                frames,
                average_fps,
            });
        }
    };

    for raw in text.lines() {
        let line = raw.trim();
        if line.starts_with("layerName =") {
            flush(&name, frames, fps, &mut layers);
            let value = line["layerName =".len()..].trim();
            name = if value.is_empty() {
                waiting_name = true;
                None
            } else {
                Some(value.to_string())
            };
            frames = 0;
            fps = 0.0;
        } else if waiting_name && !line.is_empty() {
            name = Some(line.to_string());
            waiting_name = false;
        } else if name.is_some() {
            if let Some(value) = line.strip_prefix("totalFrames =") {
                frames = value.trim().parse().unwrap_or(0);
            } else if let Some(value) = line.strip_prefix("averageFPS =") {
                fps = value.trim().parse().unwrap_or(0.0);
            }
        }
    }
    flush(&name, frames, fps, &mut layers);
    layers
}

enum TimeStatsSample {
    Reading(f32, f32),
    Warming,
    Failed,
}

struct TimeStatsTracker {
    enabled: bool,
    armed_at: Option<Instant>,
    prev_frames: HashMap<String, u64>,
    last_sample_ns: u64,
    active_layer: Option<String>,
    last_reading: Option<(f32, f32)>,
    idle_ticks: u32,
    empty_ticks: u32,
    rearmed: bool,
}

impl TimeStatsTracker {
    fn new() -> Self {
        Self {
            enabled: false,
            armed_at: None,
            prev_frames: HashMap::new(),
            last_sample_ns: 0,
            active_layer: None,
            last_reading: None,
            idle_ticks: 0,
            empty_ticks: 0,
            rearmed: false,
        }
    }

    fn ensure_enabled(&mut self) -> bool {
        if !self.enabled {
            run_sf_control(&["--timestats", "-clear", "-enable"]);
            self.enabled = true;
            self.reset_tracking();
            self.armed_at = Some(Instant::now());
            return true;
        }
        false
    }

    fn disable(&mut self) {
        if self.enabled {
            run_sf_control(&["--timestats", "-disable"]);
            self.enabled = false;
        }
        self.reset_tracking();
    }

    fn reset_tracking(&mut self) {
        self.armed_at = None;
        self.prev_frames.clear();
        self.last_sample_ns = 0;
        self.active_layer = None;
        self.last_reading = None;
        self.idle_ticks = 0;
        self.empty_ticks = 0;
        self.rearmed = false;
    }

    fn rearm(&mut self) {
        run_sf_control(&["--timestats", "-disable"]);
        run_sf_control(&["--timestats", "-clear", "-enable"]);
        self.enabled = true;
        self.armed_at = Some(Instant::now());
        self.prev_frames.clear();
        self.last_sample_ns = 0;
        self.active_layer = None;
        self.empty_ticks = 0;
        self.rearmed = true;
    }

    fn sample(&mut self, package: &str, now_ns: u64) -> TimeStatsSample {
        if self.ensure_enabled() {
            return TimeStatsSample::Warming;
        }
        if self
            .armed_at
            .map(|at| at.elapsed() < TIMESTATS_ARM_WARMUP)
            .unwrap_or(false)
        {
            return TimeStatsSample::Warming;
        }
        let Some(text) = dump_sf(&["--timestats", "-dump"]) else {
            return TimeStatsSample::Failed;
        };
        let layers = parse_timestats_layers(&text, package);
        if layers.is_empty() {
            self.empty_ticks = self.empty_ticks.saturating_add(1);
            if self.empty_ticks == 2 && !self.rearmed {
                log!("[FPS] rearm backend=timestats pkg={} reason=empty", package);
                self.rearm();
                return self
                    .last_reading
                    .map(|(fps, ft)| TimeStatsSample::Reading(fps, ft))
                    .unwrap_or(TimeStatsSample::Warming);
            }
            if self.empty_ticks <= 2 {
                if let Some((fps, ft)) = self.last_reading {
                    return TimeStatsSample::Reading(fps, ft);
                }
            }
            return TimeStatsSample::Failed;
        }
        self.empty_ticks = 0;

        let dt_ns = if self.last_sample_ns > 0 {
            now_ns.saturating_sub(self.last_sample_ns)
        } else {
            0
        };

        let mut best_delta: Option<(u8, u64, String)> = None;
        let mut best_initial: Option<(u8, u64, f32)> = None;
        let mut active_present = false;
        let mut counter_reset = false;
        let mut next_frames = HashMap::with_capacity(layers.len());

        for layer in &layers {
            let score = score_layer(&layer.name);
            if self.active_layer.as_deref() == Some(layer.name.as_str()) {
                active_present = true;
            }
            if let Some(&prev) = self.prev_frames.get(&layer.name) {
                if layer.frames > prev {
                    let delta = layer.frames - prev;
                    let replace = best_delta
                        .as_ref()
                        .map(|(bs, bd, _)| score > *bs || (score == *bs && delta > *bd))
                        .unwrap_or(true);
                    if replace {
                        best_delta = Some((score, delta, layer.name.clone()));
                    }
                } else if layer.frames < prev {
                    counter_reset = true;
                }
            }
            if layer.average_fps > 0.0 {
                let replace = best_initial
                    .as_ref()
                    .map(|(bs, bf, _)| score > *bs || (score == *bs && layer.frames > *bf))
                    .unwrap_or(true);
                if replace {
                    best_initial = Some((score, layer.frames, layer.average_fps));
                }
            }
            next_frames.insert(layer.name.clone(), layer.frames);
        }

        let first_sample = self.last_sample_ns == 0;
        self.prev_frames = next_frames;
        self.last_sample_ns = now_ns;

        if let Some((_, delta, layer_name)) = best_delta {
            if dt_ns >= 100_000_000 {
                let fps = delta as f32 * 1_000_000_000.0 / dt_ns as f32;
                if fps.is_finite() && (0.0..=360.0).contains(&fps) {
                    let frametime = dt_ns as f32 / delta as f32 / 1_000_000.0;
                    self.active_layer = Some(layer_name);
                    self.last_reading = Some((fps, frametime));
                    self.idle_ticks = 0;
                    self.rearmed = false;
                    return TimeStatsSample::Reading(fps, frametime);
                }
            }
        }

        if counter_reset {
            self.idle_ticks = 0;
            if let Some((fps, ft)) = self.last_reading {
                return TimeStatsSample::Reading(fps, ft);
            }
        }

        if first_sample {
            if let Some((_, _, avg_fps)) = best_initial {
                let reading = (avg_fps, 1000.0 / avg_fps);
                self.last_reading = Some(reading);
                return TimeStatsSample::Reading(reading.0, reading.1);
            }
        }

        if active_present {
            self.idle_ticks = self.idle_ticks.saturating_add(1);
            if self.idle_ticks <= 2 {
                if let Some((fps, ft)) = self.last_reading {
                    return TimeStatsSample::Reading(fps, ft);
                }
            }
            if self.idle_ticks == 3 && !self.rearmed {
                log!("[FPS] rearm backend=timestats pkg={} reason=stalled", package);
                self.rearm();
                return self
                    .last_reading
                    .map(|(fps, ft)| TimeStatsSample::Reading(fps, ft))
                    .unwrap_or(TimeStatsSample::Warming);
            }
            if self.idle_ticks >= 6 {
                self.last_reading = None;
                return TimeStatsSample::Failed;
            }
            self.last_reading = None;
            return TimeStatsSample::Reading(0.0, 0.0);
        }

        self.idle_ticks = self.idle_ticks.saturating_add(1);
        TimeStatsSample::Failed
    }
}

fn find_layer(package: &str) -> Option<String> {
    let text = dump_sf(&["--list"])?;
    let package = package.to_ascii_lowercase();
    let mut best: Option<(u8, String)> = None;
    for line in text.lines().map(str::trim) {
        let lower = line.to_ascii_lowercase();
        if !lower.contains(&package) || is_ignored_layer(&lower) {
            continue;
        }
        let score = score_layer(line);
        if best
            .as_ref()
            .map(|(current, _)| score >= *current)
            .unwrap_or(true)
        {
            best = Some((score, line.to_string()));
        }
    }
    best.map(|(_, layer)| layer)
}

struct LatencyTracker {
    cached_layer: Option<(String, String)>,
}

impl LatencyTracker {
    fn new() -> Self {
        Self { cached_layer: None }
    }

    fn reset(&mut self) {
        self.cached_layer = None;
    }

    fn query(&mut self, package: &str) -> Option<(f32, f32)> {
        let layer = match self.cached_layer.as_ref() {
            Some((pkg, name)) if pkg == package => name.clone(),
            _ => {
                let resolved = find_layer(package)?;
                self.cached_layer = Some((package.to_string(), resolved.clone()));
                resolved
            }
        };

        let text = match dump_sf(&["--latency", &layer]) {
            Some(t) => t,
            None => {
                self.cached_layer = None;
                return None;
            }
        };

        let mut timestamps: Vec<u64> = Vec::new();
        for line in text.lines().skip(1) {
            let values: Vec<u64> = line
                .split_whitespace()
                .filter_map(|value| value.parse().ok())
                .collect();
            let present = if values.len() >= 6 {
                values[5]
            } else if values.len() >= 3 {
                values[1]
            } else {
                continue;
            };
            if present == 0 || present == i64::MAX as u64 || present == u64::MAX {
                continue;
            }
            timestamps.push(present);
        }

        if timestamps.len() < 2 {
            self.cached_layer = None;
            return None;
        }

        timestamps.sort_unstable();
        timestamps.dedup();
        let newest = *timestamps.last()?;
        let now = monotonic_ns();
        if now > 0 && now.saturating_sub(newest) > STALE_NS {
            return None;
        }
        let cutoff = newest.saturating_sub(WINDOW_NS);
        let window: Vec<u64> = timestamps.into_iter().filter(|ts| *ts >= cutoff).collect();
        if window.len() < 2 {
            return None;
        }
        let span = window[window.len() - 1].saturating_sub(window[0]);
        if span == 0 {
            return None;
        }
        let fps = ((window.len() - 1) as f64 * 1_000_000_000.0 / span as f64) as f32;
        if !fps.is_finite() || !(0.0..=360.0).contains(&fps) {
            return None;
        }
        let frametime = span as f32 / (window.len() - 1) as f32 / 1_000_000.0;
        Some((fps, frametime))
    }
}

fn query_gfxinfo(package: &str) -> Option<(f32, f32)> {
    let text = run_command(&["dumpsys", "gfxinfo", package, "framestats"])?;
    let mut in_data = false;
    let mut timestamps: Vec<u64> = Vec::new();
    for line in text.lines() {
        let line = line.trim();
        if line == "---PROFILEDATA---" {
            in_data = !in_data;
            continue;
        }
        if !in_data || line.is_empty() || line.starts_with("Flags") {
            continue;
        }
        let values: Vec<&str> = line.split(',').collect();
        if values.len() < 13 {
            continue;
        }

        let present = values
            .get(18)
            .and_then(|v| v.trim().parse::<u64>().ok())
            .filter(|v| *v > 0)
            .or_else(|| values.get(12).and_then(|v| v.trim().parse::<u64>().ok()));
        if let Some(present) = present {
            timestamps.push(present);
        }
    }
    if timestamps.len() < 2 {
        return None;
    }
    timestamps.sort_unstable();
    let newest = *timestamps.last()?;
    let now = monotonic_ns();
    if now > 0 && now.saturating_sub(newest) > STALE_NS {
        return None;
    }
    let cutoff = newest.saturating_sub(WINDOW_NS);
    let window: Vec<u64> = timestamps.into_iter().filter(|ts| *ts >= cutoff).collect();
    if window.len() < 2 {
        return None;
    }
    let span = window[window.len() - 1].saturating_sub(window[0]);
    if span == 0 {
        return None;
    }
    let fps = ((window.len() - 1) as f64 * 1_000_000_000.0 / span as f64) as f32;
    let frametime = span as f32 / (window.len() - 1) as f32 / 1_000_000.0;
    Some((fps, frametime))
}

fn collect_tids(pid: i32) -> HashSet<i32> {
    let mut tids = HashSet::new();
    tids.insert(pid);
    if let Ok(entries) = fs::read_dir(format!("/proc/{}/task", pid)) {
        for entry in entries.flatten() {
            if let Ok(tid) = entry.file_name().to_string_lossy().parse::<i32>() {
                tids.insert(tid);
            }
        }
    }
    tids
}

fn query_fpsgo(pid: i32) -> Option<(f32, f32)> {
    if pid <= 0 {
        return None;
    }
    for path in FPSGO_STATUS_PATHS {
        let Ok(text) = fs::read_to_string(path) else {
            continue;
        };
        let tids = collect_tids(pid);
        for line in text.lines() {
            let fields: Vec<&str> = line.split_whitespace().collect();
            if fields.len() < 6 {
                continue;
            }
            let Some(row_tid) = fields[0].parse::<i32>().ok() else {
                continue;
            };
            if !tids.contains(&row_tid) {
                continue;
            }
            let Ok(fps) = fields[5].parse::<f32>() else {
                continue;
            };
            if fps.is_finite() && fps > 0.0 && fps <= 360.0 {
                return Some((fps, 1000.0 / fps));
            }
        }
    }
    None
}

fn parse_leading_i32(text: &str) -> Option<i32> {
    let digits: String = text.chars().take_while(|c| c.is_ascii_digit()).collect();
    digits.parse::<i32>().ok().filter(|&v| v > 0)
}

fn parse_task_id_from_top(text: &str, package: &str) -> Option<i32> {
    let pkg = package.to_ascii_lowercase();
    let pkg_slash = format!("{}/", pkg);
    let mut current_task: Option<i32> = None;
    for raw in text.lines() {
        let trimmed = raw.trim();
        let lower = trimmed.to_ascii_lowercase();
        if trimmed.starts_with("TASK ") {
            current_task = trimmed
                .split("id=")
                .nth(1)
                .and_then(parse_leading_i32);
            if lower.contains(&pkg) && current_task.is_some() {
                return current_task;
            }
        } else if trimmed.starts_with("ACTIVITY ") {
            if let Some(id) = current_task {
                if lower.contains(&pkg_slash) || lower.contains(&pkg) {
                    return Some(id);
                }
            }
        }
    }
    None
}

fn parse_task_id_from_recents(text: &str, package: &str) -> Option<i32> {
    let pkg = package.to_ascii_lowercase();
    let pkg_slash = format!("{}/", pkg);
    let mut current_task: Option<i32> = None;
    for raw in text.lines() {
        let trimmed = raw.trim();
        let lower = trimmed.to_ascii_lowercase();
        if let Some(pos) = trimmed.find("Task{").or_else(|| trimmed.find("TaskRecord{")) {
            let after = &trimmed[pos..];
            current_task = after.split('#').nth(1).and_then(parse_leading_i32);
            if lower.contains(&pkg) && current_task.is_some() {
                return current_task;
            }
        } else if let Some(id) = current_task {
            if lower.contains(&pkg_slash) || lower.contains(&pkg) {
                return Some(id);
            }
        }
    }
    None
}

fn find_task_id(package: &str) -> Option<i32> {
    if let Some(top) = crate::binder::dump_service("activity", &["top"]) {
        if let Some(id) = parse_task_id_from_top(&top, package) {
            return Some(id);
        }
    }
    if let Some(recents) = crate::binder::dump_service("activity", &["recents"]) {
        if let Some(id) = parse_task_id_from_recents(&recents, package) {
            return Some(id);
        }
    }
    None
}

enum TaskFpsSample {
    Reading(f32, f32),
    Warming,
    Failed,
}

struct TaskFpsTracker {
    session: Option<crate::binder::TaskFpsSession>,
    package: Option<String>,
    attached_at: Option<Instant>,
    seen_report: bool,
}

impl TaskFpsTracker {
    fn new() -> Self {
        Self {
            session: None,
            package: None,
            attached_at: None,
            seen_report: false,
        }
    }

    fn reset(&mut self) {
        self.session = None;
        self.package = None;
        self.attached_at = None;
        self.seen_report = false;
    }

    fn sample(&mut self, package: &str) -> TaskFpsSample {
        if self.package.as_deref() != Some(package) {
            self.reset();
        }
        if self.session.is_none() {
            let Some(task_id) = find_task_id(package) else {
                return TaskFpsSample::Failed;
            };
            match crate::binder::TaskFpsSession::attach(task_id) {
                Ok(session) => {
                    self.session = Some(session);
                    self.package = Some(package.to_string());
                    self.attached_at = Some(Instant::now());
                    self.seen_report = false;
                    log!("[FPS] attach backend=taskfps pkg={} task={}", package, task_id);
                }
                Err(err) => {
                    log!("[FPS] attach_err backend=taskfps pkg={} err={}", package, err);
                    return TaskFpsSample::Failed;
                }
            }
        }

        let Some(session) = self.session.as_ref() else {
            return TaskFpsSample::Failed;
        };
        if let Some(fps) = session.latest(TASK_FPS_STALE) {
            if fps > 0.0 {
                self.seen_report = true;
                return TaskFpsSample::Reading(fps, 1000.0 / fps);
            }
            if self.seen_report {
                return TaskFpsSample::Reading(0.0, 0.0);
            }
        }

        if !self.seen_report
            && self
                .attached_at
                .map(|at| at.elapsed() < TASK_FPS_WARMUP)
                .unwrap_or(false)
        {
            return TaskFpsSample::Warming;
        }

        self.reset();
        TaskFpsSample::Failed
    }
}

#[derive(Clone, Copy, PartialEq, Eq)]
enum MethodPin {
    Auto,
    Ebpf,
    TimeStats,
    TaskFps,
    Latency,
    GfxInfo,
    Vendor,
}

fn read_method_pin() -> MethodPin {
    let Ok(raw) = fs::read_to_string(METHOD_PIN_PATH) else {
        return MethodPin::Auto;
    };
    match raw.trim().to_ascii_lowercase().as_str() {
        "ebpf" | "uprobe" => MethodPin::Ebpf,
        "timestats" | "sf" => MethodPin::TimeStats,
        "taskfps" | "task_fps" | "wm" => MethodPin::TaskFps,
        "latency" => MethodPin::Latency,
        "gfxinfo" => MethodPin::GfxInfo,
        "vendor" | "fpsgo" => MethodPin::Vendor,
        _ => MethodPin::Auto,
    }
}

#[derive(Clone, Copy, PartialEq, Eq)]
enum Source {
    TimeStats,
    TaskFps,
    Latency,
    GfxInfo,
    Vendor,
    Unavailable,
}

impl Source {
    fn as_str(self) -> &'static str {
        match self {
            Source::TimeStats => "timestats",
            Source::TaskFps => "taskfps",
            Source::Latency => "latency",
            Source::GfxInfo => "gfxinfo",
            Source::Vendor => "fpsgo",
            Source::Unavailable => "unavailable",
        }
    }

    fn next(self) -> Self {
        match self {
            Source::TimeStats => Source::TaskFps,
            Source::TaskFps => Source::Latency,
            Source::Latency => Source::GfxInfo,
            Source::GfxInfo => Source::Vendor,
            Source::Vendor | Source::Unavailable => Source::Unavailable,
        }
    }
}

struct EbpfSource {
    probe: FrameProbe,
    pid: i32,
    attached_at: Instant,
    frames: VecDeque<(Instant, Duration)>,
    last_frame: Option<Instant>,
}

impl EbpfSource {
    fn attach(pid: i32) -> Result<Self, String> {
        bump_memlock();
        let mut probe = FrameProbe::new().map_err(|e| format!("init: {:?}", e))?;
        probe
            .attach(pid)
            .map_err(|e| format!("attach(pid={}): {:?}", pid, e))?;
        Ok(Self {
            probe,
            pid,
            attached_at: Instant::now(),
            frames: VecDeque::new(),
            last_frame: None,
        })
    }

    fn drain(&mut self) {
        while let Some((pid, frametime)) = self.probe.recv_with_deadline(Duration::ZERO) {
            if pid != self.pid || frametime.is_zero() || frametime > EBPF_MAX_FRAME_TIME {
                continue;
            }
            let now = Instant::now();
            self.frames.push_back((now, frametime));
            self.last_frame = Some(now);
        }

        let now = Instant::now();
        while self
            .frames
            .front()
            .map(|(at, _)| now.saturating_duration_since(*at) > EBPF_MAX_FRAME_TIME)
            .unwrap_or(false)
        {
            self.frames.pop_front();
        }
        while self.frames.len() > EBPF_MAX_HISTORY {
            self.frames.pop_front();
        }
    }

    fn reading(&self) -> Option<(f32, f32)> {
        let last = self.last_frame?;
        if last.elapsed() > EBPF_STALE_AFTER {
            return None;
        }

        let now = Instant::now();
        let mut count = 0usize;
        let mut total = Duration::ZERO;
        for (at, frametime) in self.frames.iter().rev() {
            if now.saturating_duration_since(*at) > EBPF_MAX_AGE {
                break;
            }
            total = total.saturating_add(*frametime);
            count += 1;
            if count >= 2 && total >= EBPF_WINDOW {
                break;
            }
        }
        if count < 2 {
            return None;
        }

        let total_ns = total.as_nanos().max(1) as f64;
        let fps = count as f64 * 1_000_000_000.0 / total_ns;
        if !fps.is_finite() || !(0.1..=360.0).contains(&fps) {
            return None;
        }
        let frametime_ms = (total_ns / count as f64 / 1_000_000.0) as f32;
        Some((fps as f32, frametime_ms))
    }

    fn has_recent_frames(&self) -> bool {
        self.last_frame
            .map(|at| at.elapsed() <= EBPF_STALE_AFTER)
            .unwrap_or(false)
    }

    fn warming_up(&self) -> bool {
        self.last_frame.is_none() && self.attached_at.elapsed() < EBPF_WARMUP_TIMEOUT
    }

    fn timed_out(&self) -> bool {
        self.last_frame.is_none() && self.attached_at.elapsed() >= EBPF_WARMUP_TIMEOUT
    }

    fn has_produced(&self) -> bool {
        self.last_frame.is_some()
    }

    fn idle_for(&self) -> Option<Duration> {
        self.last_frame.map(|at| at.elapsed())
    }
}

fn proc_cmdline_name(pid: i32) -> Option<String> {
    let raw = fs::read(format!("/proc/{}/cmdline", pid)).ok()?;
    let end = raw.iter().position(|&b| b == 0).unwrap_or(raw.len());
    let name = String::from_utf8_lossy(&raw[..end]).trim().to_string();
    if name.is_empty() {
        None
    } else {
        Some(name)
    }
}

fn is_aux_process(name: &str) -> bool {
    let Some((_, suffix)) = name.split_once(':') else {
        return false;
    };
    let lower = suffix.to_ascii_lowercase();
    [
        "push",
        "xg_vip",
        "remote",
        "channel",
        "daemon",
        "download",
        "crash",
        "report",
        "sandbox",
        "webview",
    ]
    .iter()
    .any(|kw| lower.contains(kw))
}

fn score_render_process(name: &str, pid: i32, hint_pid: i32) -> (usize, bool, i32) {
    let threads = fs::read_dir(format!("/proc/{}/task", pid))
        .map(|entries| entries.count())
        .unwrap_or(0);
    let suffix_bonus = match name.to_ascii_lowercase().split_once(':') {
        Some((_, suffix))
            if suffix.contains("unity")
                || suffix.contains("game")
                || suffix.contains("render") =>
        {
            32
        }
        _ => 0,
    };
    (threads.saturating_add(suffix_bonus), pid == hint_pid, pid)
}

fn find_package_pids(package: &str, hint_pid: i32) -> Vec<i32> {
    let prefix = format!("{}:", package);
    let mut candidates: Vec<((usize, bool, i32), i32)> = Vec::new();
    let Ok(entries) = fs::read_dir("/proc") else {
        return if hint_pid > 0 { vec![hint_pid] } else { Vec::new() };
    };
    for entry in entries.flatten() {
        let Some(pid) = entry
            .file_name()
            .to_str()
            .and_then(|s| s.parse::<i32>().ok())
            .filter(|&p| p > 0)
        else {
            continue;
        };
        let Some(name) = proc_cmdline_name(pid) else {
            continue;
        };
        if name != package && !name.starts_with(&prefix) {
            continue;
        }
        if is_aux_process(&name) {
            continue;
        }
        let key = score_render_process(&name, pid, hint_pid);
        candidates.push((key, pid));
    }
    candidates.sort_by(|a, b| b.0.cmp(&a.0));
    candidates.into_iter().map(|(_, pid)| pid).collect()
}

fn maintain_ebpf(
    ebpf: &mut Option<EbpfSource>,
    failed_pids: &mut HashSet<i32>,
    failed_at: &mut Option<Instant>,
    last_scan: &mut Option<Instant>,
    package: &str,
    hint_pid: i32,
) {
    if let Some(source) = ebpf.as_ref() {
        let alive = Path::new(&format!("/proc/{}", source.pid)).exists();
        if !alive {
            *ebpf = None;
            *last_scan = None;
        } else if source.timed_out() {
            log!(
                "[FPS] detach backend=ebpf pkg={} pid={} reason=0_frames_{}s",
                package,
                source.pid,
                EBPF_WARMUP_TIMEOUT.as_secs()
            );
            failed_pids.insert(source.pid);
            *ebpf = None;
            *last_scan = None;
        } else if source
            .idle_for()
            .map(|d| d >= EBPF_RESCAN_INTERVAL)
            .unwrap_or(false)
            && last_scan
                .map(|at| at.elapsed() >= EBPF_RESCAN_INTERVAL)
                .unwrap_or(true)
        {
            *last_scan = Some(Instant::now());
            let candidates = find_package_pids(package, hint_pid);
            if let Some(best_pid) = candidates.into_iter().find(|p| !failed_pids.contains(p)) {
                if best_pid != source.pid {
                    log!(
                        "[FPS] rebind backend=ebpf pkg={} from_pid={} to_pid={}",
                        package,
                        source.pid,
                        best_pid
                    );
                    *ebpf = None;
                    *last_scan = None;
                } else {
                    return;
                }
            } else {
                return;
            }
        } else {
            return;
        }
    }

    if failed_at
        .map(|at| at.elapsed() < EBPF_RETRY_AFTER)
        .unwrap_or(false)
    {
        return;
    }

    if last_scan
        .map(|at| at.elapsed() < EBPF_RESCAN_INTERVAL)
        .unwrap_or(false)
    {
        return;
    }
    *last_scan = Some(Instant::now());

    let candidates = find_package_pids(package, hint_pid);
    let Some(pid) = candidates.into_iter().find(|p| !failed_pids.contains(p)) else {
        return;
    };

    match EbpfSource::attach(pid) {
        Ok(source) => {
            *ebpf = Some(source);
            *failed_at = None;
            let proc_name = proc_cmdline_name(pid).unwrap_or_else(|| package.to_string());
            let threads = fs::read_dir(format!("/proc/{}/task", pid))
                .map(|entries| entries.count())
                .unwrap_or(0);
            log!(
                "[FPS] attach backend=ebpf pkg={} pid={} proc={} threads={}",
                package,
                pid,
                proc_name,
                threads
            );
        }
        Err(err) => {
            failed_pids.insert(pid);
            *failed_at = Some(Instant::now());
            log!(
                "[FPS] attach_err backend=ebpf pkg={} pid={} err={}",
                package,
                pid,
                err
            );
        }
    }
}

enum Request {
    Track {
        package: Option<String>,
        game_active: bool,
        pid: i32,
    },
    Stop,
}

pub struct FpsMonitor {
    tx: Sender<Request>,
    last: Option<(Option<String>, bool, i32)>,
    stopped: Arc<Mutex<bool>>,
}

impl FpsMonitor {
    pub fn new() -> Self {
        let (tx, rx) = mpsc::channel();
        let stopped = Arc::new(Mutex::new(false));
        let worker_stopped = Arc::clone(&stopped);

        let _ = thread::Builder::new()
            .name("fps-sampler".to_string())
            .spawn(move || sampler_loop(rx, worker_stopped));

        Self {
            tx,
            last: None,
            stopped,
        }
    }

    pub fn observe(&mut self, package: Option<&str>, game_active: bool, pid: i32) {
        let package = package.map(str::to_string);
        let pid = pid.max(0);
        let current = (package, game_active, pid);

        if self.last.as_ref() == Some(&current) {
            return;
        }

        let (package, game_active, pid) = current.clone();
        self.last = Some(current);
        let _ = self.tx.send(Request::Track {
            package,
            game_active,
            pid,
        });
    }

    pub fn stop(&self) {
        if let Ok(mut stopped) = self.stopped.lock() {
            *stopped = true;
        }
        let _ = self.tx.send(Request::Stop);
    }
}

fn sampler_loop(rx: Receiver<Request>, stopped: Arc<Mutex<bool>>) {
    let mut package: Option<String> = None;
    let mut game_active = false;
    let mut pid = 0;

    let mut pin = read_method_pin();
    let mut last_pin_check = Instant::now();
    let mut source = Source::TimeStats;
    let mut active_source: Option<&'static str> = None;
    let mut missing = 0u32;
    let mut unavailable_at: Option<Instant> = None;

    let mut timestats = TimeStatsTracker::new();
    let mut taskfps = TaskFpsTracker::new();
    let mut latency = LatencyTracker::new();
    let mut slow = false;
    let mut ebpf: Option<EbpfSource> = None;
    let mut ebpf_failed_pids: HashSet<i32> = HashSet::new();
    let mut ebpf_failed_at: Option<Instant> = None;
    let mut ebpf_last_scan: Option<Instant> = None;

    loop {
        if stopped.lock().map(|s| *s).unwrap_or(true) {
            timestats.disable();
            taskfps.reset();
            drop(ebpf.take());
            write_idle(false, None);
            return;
        }

        let ebpf_active = ebpf
            .as_ref()
            .map(|s| s.has_recent_frames() || s.warming_up())
            .unwrap_or(false);

        let wait = if package.is_some() {
            if ebpf_active || source == Source::Vendor {
                FAST_INTERVAL
            } else if slow {
                SLOW_INTERVAL
            } else {
                SAMPLE_INTERVAL
            }
        } else {
            IDLE_INTERVAL
        };

        match rx.recv_timeout(wait) {
            Ok(Request::Track {
                package: next,
                game_active: next_game,
                pid: next_pid,
            }) => {
                let changed = next != package || next_game != game_active || next_pid != pid;
                if next != package {
                    timestats.reset_tracking();
                    taskfps.reset();
                    latency.reset();
                    missing = 0;
                    source = Source::TimeStats;
                    active_source = None;
                    unavailable_at = None;
                    ebpf = None;
                    ebpf_failed_pids.clear();
                    ebpf_failed_at = None;
                    ebpf_last_scan = None;
                }
                if next_pid != pid {
                    ebpf_last_scan = None;
                }
                package = next;
                game_active = next_game;
                pid = next_pid;
                if changed {
                    if package.is_none() {
                        timestats.disable();
                        taskfps.reset();
                        latency.reset();
                        drop(ebpf.take());
                        ebpf_failed_pids.clear();
                        ebpf_failed_at = None;
                        ebpf_last_scan = None;
                        active_source = None;
                        write_idle(false, None);
                        continue;
                    }
                    write_idle(game_active, package.as_deref());
                }
            }
            Ok(Request::Stop) | Err(mpsc::RecvTimeoutError::Disconnected) => {
                timestats.disable();
                taskfps.reset();
                drop(ebpf.take());
                write_idle(false, None);
                return;
            }
            Err(mpsc::RecvTimeoutError::Timeout) => {}
        }

        let Some(ref target) = package else {
            continue;
        };

        if last_pin_check.elapsed() >= PIN_CHECK_INTERVAL {
            last_pin_check = Instant::now();
            let next_pin = read_method_pin();
            if next_pin != pin {
                pin = next_pin;
                missing = 0;
                unavailable_at = None;
                active_source = None;
                timestats.disable();
                taskfps.reset();
                latency.reset();
                ebpf = None;
                ebpf_failed_pids.clear();
                ebpf_failed_at = None;
                ebpf_last_scan = None;
                source = match pin {
                    MethodPin::Auto | MethodPin::Ebpf | MethodPin::TimeStats => Source::TimeStats,
                    MethodPin::TaskFps => Source::TaskFps,
                    MethodPin::Latency => Source::Latency,
                    MethodPin::GfxInfo => Source::GfxInfo,
                    MethodPin::Vendor => Source::Vendor,
                };
            }
        }

        let allow_ebpf = matches!(pin, MethodPin::Auto | MethodPin::Ebpf);
        if allow_ebpf {
            maintain_ebpf(
                &mut ebpf,
                &mut ebpf_failed_pids,
                &mut ebpf_failed_at,
                &mut ebpf_last_scan,
                target,
                pid,
            );
            if let Some(probe) = ebpf.as_mut() {
                probe.drain();
            }

            let ebpf_reading = ebpf.as_ref().and_then(EbpfSource::reading);
            let ebpf_fresh = ebpf
                .as_ref()
                .map(EbpfSource::has_recent_frames)
                .unwrap_or(false);
            let ebpf_proven = ebpf
                .as_ref()
                .map(EbpfSource::has_produced)
                .unwrap_or(false);

            if let Some((fps, frametime)) = ebpf_reading {
                missing = 0;
                slow = fps < 1.0;
                source = Source::TimeStats;
                unavailable_at = None;
                timestats.disable();
                taskfps.reset();
                latency.reset();
                if active_source != Some("ebpf") {
                    let prev = active_source.unwrap_or("none");
                    active_source = Some("ebpf");
                    let active_pid = ebpf.as_ref().map(|s| s.pid).unwrap_or(pid);
                    log!(
                        "[FPS] active backend=ebpf prev={} pkg={} pid={} fps={:.1}",
                        prev,
                        target,
                        active_pid,
                        fps
                    );
                }
                write_status(fps, frametime, game_active, package.as_deref());
                continue;
            }
            if ebpf_fresh {
                continue;
            }
            if ebpf_proven {
                slow = true;
                timestats.disable();
                taskfps.reset();
                latency.reset();
                write_status(0.0, 0.0, game_active, package.as_deref());
                continue;
            }
            if pin == MethodPin::Ebpf {
                write_idle(game_active, package.as_deref());
                continue;
            }
        }

        if pin == MethodPin::Auto && source == Source::Unavailable {
            if unavailable_at
                .map(|at| at.elapsed() >= RETRY_SOURCE_AFTER)
                .unwrap_or(true)
            {
                source = Source::TimeStats;
                unavailable_at = None;
                timestats.reset_tracking();
                taskfps.reset();
                latency.reset();
            } else {
                write_idle(game_active, package.as_deref());
                continue;
            }
        }

        let now = monotonic_ns();
        let reading = match source {
            Source::TimeStats => match timestats.sample(target, now) {
                TimeStatsSample::Reading(fps, ft) => Some((fps, ft)),
                TimeStatsSample::Warming => continue,
                TimeStatsSample::Failed => None,
            },
            Source::TaskFps => match taskfps.sample(target) {
                TaskFpsSample::Reading(fps, ft) => Some((fps, ft)),
                TaskFpsSample::Warming => continue,
                TaskFpsSample::Failed => None,
            },
            Source::Latency => latency.query(target),
            Source::GfxInfo => query_gfxinfo(target),
            Source::Vendor => query_fpsgo(pid),
            Source::Unavailable => None,
        };

        match reading {
            Some((fps, frametime)) => {
                missing = 0;
                slow = fps < 1.0;
                let src_name = source.as_str();
                if active_source != Some(src_name) && (fps > 0.0 || active_source.is_none()) {
                    let prev = active_source.unwrap_or("none");
                    active_source = Some(src_name);
                    log!(
                        "[FPS] active backend={} prev={} pkg={} pid={} fps={:.1}",
                        src_name,
                        prev,
                        target,
                        pid,
                        fps
                    );
                }
                write_status(fps, frametime, game_active, package.as_deref());
            }
            None => {
                missing += 1;
                if missing >= MAX_CONSECUTIVE_MISSES {
                    missing = 0;
                    if pin == MethodPin::Auto {
                        let next = source.next();
                        if next != source {
                            log!(
                                "[FPS] fallback from={} to={} pkg={} reason=miss_{}",
                                source.as_str(),
                                next.as_str(),
                                target,
                                MAX_CONSECUTIVE_MISSES
                            );
                        }
                        if source == Source::TimeStats {
                            timestats.disable();
                        }
                        if source == Source::TaskFps {
                            taskfps.reset();
                        }
                        if source == Source::Latency {
                            latency.reset();
                        }
                        source = next;
                        slow = false;
                        if source == Source::Unavailable {
                            unavailable_at = Some(Instant::now());
                        }
                    }
                    write_idle(game_active, package.as_deref());
                }
            }
        }
    }
}

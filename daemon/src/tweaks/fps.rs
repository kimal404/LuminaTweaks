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

use std::collections::{HashMap, HashSet};
use std::fs;
use std::os::unix::fs::PermissionsExt;
use std::path::Path;
use std::process::{Command, Stdio};
use std::sync::mpsc::{self, Receiver, Sender};
use std::sync::{Arc, Mutex, OnceLock};
use std::thread;
use std::time::{Duration, Instant, SystemTime, UNIX_EPOCH};

use crate::core::ipc::BenchRequest;
use crate::tweaks::benchmark::BenchmarkRecorder;

pub const PUBLIC_STATUS_PATH: &str = "/data/local/tmp/lumina.fps";

const APP_FPS_PATH: &str = "/data/data/com.luminatweaks/files/lumina.fps";
const APP_PACKAGE_DIR: &str = "/data/data/com.luminatweaks";
const SAMPLE_INTERVAL: Duration = Duration::from_millis(500);
const SLOW_INTERVAL: Duration = Duration::from_millis(1000);
const IDLE_INTERVAL: Duration = Duration::from_secs(20);
const LOAD_SAMPLE_INTERVAL: Duration = Duration::from_millis(500);
const TELEMETRY_SAMPLE_INTERVAL: Duration = Duration::from_secs(1);
const RETRY_SOURCE_AFTER: Duration = Duration::from_secs(10);
const MAX_CONSECUTIVE_MISSES: u32 = 3;
const WINDOW_NS: u64 = 500_000_000;
const STALE_NS: u64 = 1_000_000_000;
const TIMESTATS_ARM_WARMUP: Duration = Duration::from_millis(450);
const TASK_FPS_WARMUP: Duration = Duration::from_millis(2500);
const TASK_FPS_STALE: Duration = Duration::from_millis(2500);
const TASK_FPS_RECHECK: Duration = Duration::from_secs(6);
const FPSGO_TID_REFRESH: Duration = Duration::from_secs(3);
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

fn write_status_file(path: &str, frame: &str) {
    let temp = format!("{}.tmp", path);
    if fs::write(&temp, frame).is_err() {
        let Some(parent) = Path::new(path).parent() else {
            return;
        };
        if fs::create_dir_all(parent).is_err() || fs::write(&temp, frame).is_err() {
            return;
        }
    }
    let _ = fs::set_permissions(&temp, fs::Permissions::from_mode(0o644));
    let _ = fs::rename(&temp, path);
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

#[derive(Copy, Clone, PartialEq, Eq)]
enum ThermalBucket {
    Battery,
    Cpu,
    Gpu,
    Skin,
}

fn normalize_thermal_temp_c(raw: i64) -> Option<f32> {
    if raw == 0 || raw <= -40_000 || raw >= 150_000 {
        return None;
    }
    let abs = raw.unsigned_abs();
    let c = if abs >= 1_000 {
        raw as f32 / 1_000.0
    } else if abs >= 100 {
        raw as f32 / 10.0
    } else {
        raw as f32
    };
    if (1.0..=125.0).contains(&c) {
        Some(c)
    } else {
        None
    }
}

fn thermal_zone_priority(raw_type: &str) -> Option<(ThermalBucket, u8)> {
    let t = raw_type.trim().to_ascii_lowercase();
    if t.is_empty() {
        return None;
    }
    if t.contains("modem")
        || t.contains("usb")
        || t.contains("flash")
        || t.contains("cam")
        || t.contains("charger")
        || t.contains("chg")
        || t.contains("wlan")
        || t.contains("wifi")
        || t.contains("pmic")
        || t.contains("pm8")
        || t.contains("vbat")
        || t.contains("pa_therm")
        || t.contains("pa-therm")
        || t.contains("xo_therm")
        || t.contains("xo-therm")
        || t.contains("tsens_tz_sensor")
    {
        return None;
    }

    if t.contains("mtktsbattery") || t.contains("battery") || t.contains("batt") {
        Some((ThermalBucket::Battery, 100))
    } else if t.contains("bms") {
        Some((ThermalBucket::Battery, 70))
    } else if t.contains("gpuss")
        || t.contains("gpu0")
        || t.contains("gpu-0")
        || t.contains("gpu_therm")
        || t.contains("gpu-therm")
        || t.contains("mtktsgpu")
    {
        Some((ThermalBucket::Gpu, 100))
    } else if t.contains("adreno") || t.contains("mali") || t.contains("kgsl") || t.contains("gpu") {
        Some((ThermalBucket::Gpu, 75))
    } else if t.contains("skin")
        || t.contains("shell_front")
        || t.contains("shell_back")
        || t.contains("shell_frame")
        || t.contains("shell")
    {
        Some((ThermalBucket::Skin, 100))
    } else if t.contains("quiet-therm")
        || t.contains("quiet_therm")
        || t.contains("chassis")
        || t.contains("surface")
        || t.contains("rear")
        || t.contains("front")
    {
        Some((ThermalBucket::Skin, 85))
    } else if t.contains("board") {
        Some((ThermalBucket::Skin, 50))
    } else if t.contains("mtktscpu")
        || t.contains("cpuss")
        || t.contains("cpu0")
        || t.contains("cpu-0")
        || t.contains("cpu1")
        || t.contains("cpu-1")
        || t.contains("cpu_therm")
        || t.contains("cpu-therm")
    {
        Some((ThermalBucket::Cpu, 100))
    } else if t.contains("cluster")
        || t.contains("prime")
        || t.contains("little")
        || t.contains("big")
        || t.contains("core")
    {
        Some((ThermalBucket::Cpu, 85))
    } else if t.contains("mtktsap")
        || t.contains("ap_therm")
        || t.contains("ap-therm")
        || t.contains("soc_therm")
        || t.contains("soc-therm")
        || t.contains("socd")
    {
        Some((ThermalBucket::Cpu, 70))
    } else if t.contains("cpu") {
        Some((ThermalBucket::Cpu, 60))
    } else {
        None
    }
}

struct TelemetrySampler {
    cpu_freq_paths: Vec<String>,
    bat_paths: Vec<String>,
    cpu_temp_paths: Vec<String>,
    gpu_temp_paths: Vec<String>,
    skin_temp_paths: Vec<String>,
    last_sampled: Option<Instant>,
}

impl TelemetrySampler {
    fn new() -> Self {
        let cpu_freq_paths = discover_cpu_freq_paths();
        let (bat_paths, cpu_temp_paths, gpu_temp_paths, skin_temp_paths) = discover_thermal_paths();
        Self {
            cpu_freq_paths,
            bat_paths,
            cpu_temp_paths,
            gpu_temp_paths,
            skin_temp_paths,
            last_sampled: None,
        }
    }

    fn sample_and_publish(&mut self, force: bool) {
        let now = Instant::now();
        if !force
            && self
                .last_sampled
                .map(|at| now.saturating_duration_since(at) < TELEMETRY_SAMPLE_INTERVAL)
                .unwrap_or(false)
        {
            return;
        }
        self.last_sampled = Some(now);

        let peak_mhz = read_peak_cpu_mhz(&self.cpu_freq_paths);
        let bat = read_first_temp_c(&self.bat_paths);
        let cpu = read_first_temp_c(&self.cpu_temp_paths);
        let gpu = read_first_temp_c(&self.gpu_temp_paths);
        let skin = read_first_temp_c(&self.skin_temp_paths);

        let payload = format_telemetry_payload(epoch_secs(), peak_mhz, bat, cpu, gpu, skin);
        let _ = crate::core::sysprop::set("sys.lumina.telemetry", &payload);
    }
}

fn format_telemetry_payload(
    ts_secs: u64,
    peak_mhz: Option<u64>,
    bat: Option<f32>,
    cpu: Option<f32>,
    gpu: Option<f32>,
    skin: Option<f32>,
) -> String {
    let mut out = format!("ts={}", ts_secs);
    if let Some(mhz) = peak_mhz.filter(|v| *v > 0) {
        out.push_str(&format!(" clk={}", mhz));
    }
    if let Some(t) = bat {
        out.push_str(&format!(" bat={:.1}", t));
    }
    if let Some(t) = cpu {
        out.push_str(&format!(" cpu={:.1}", t));
    }
    if let Some(t) = gpu {
        out.push_str(&format!(" gpu={:.1}", t));
    }
    if let Some(t) = skin {
        out.push_str(&format!(" skin={:.1}", t));
    }
    out
}

fn discover_cpu_freq_paths() -> Vec<String> {
    let mut paths = Vec::new();
    if let Ok(entries) = fs::read_dir("/sys/devices/system/cpu/cpufreq") {
        for entry in entries.flatten() {
            let name = entry.file_name().to_string_lossy().into_owned();
            if !name.starts_with("policy") {
                continue;
            }
            let scaling = entry.path().join("scaling_cur_freq");
            if scaling.is_file() {
                paths.push(scaling.to_string_lossy().into_owned());
            } else {
                let info = entry.path().join("cpuinfo_cur_freq");
                if info.is_file() {
                    paths.push(info.to_string_lossy().into_owned());
                }
            }
        }
    }
    if paths.is_empty() {
        for idx in 0..16 {
            let scaling = format!("/sys/devices/system/cpu/cpu{}/cpufreq/scaling_cur_freq", idx);
            if Path::new(&scaling).is_file() {
                paths.push(scaling);
            }
        }
    }
    paths
}

fn discover_thermal_paths() -> (Vec<String>, Vec<String>, Vec<String>, Vec<String>) {
    let mut bat: Vec<(u8, u32, String)> = Vec::new();
    let mut cpu: Vec<(u8, u32, String)> = Vec::new();
    let mut gpu: Vec<(u8, u32, String)> = Vec::new();
    let mut skin: Vec<(u8, u32, String)> = Vec::new();

    for (idx, path) in [
        "/sys/class/power_supply/battery/temp",
        "/sys/class/power_supply/bms/temp",
    ]
    .iter()
    .enumerate()
    {
        if read_raw_temp(path)
            .and_then(normalize_thermal_temp_c)
            .is_some()
        {
            bat.push((120, idx as u32, (*path).to_string()));
        }
    }

    if let Ok(entries) = fs::read_dir("/sys/class/thermal") {
        for entry in entries.flatten() {
            let name = entry.file_name().to_string_lossy().into_owned();
            let Some(suffix) = name.strip_prefix("thermal_zone") else {
                continue;
            };
            let zone_idx = suffix.parse::<u32>().unwrap_or(u32::MAX);
            let type_path = entry.path().join("type");
            let temp_path = entry.path().join("temp");
            let Ok(zone_type) = fs::read_to_string(&type_path) else {
                continue;
            };
            let Some((bucket, priority)) = thermal_zone_priority(&zone_type) else {
                continue;
            };
            let temp_str = temp_path.to_string_lossy().into_owned();
            if read_raw_temp(&temp_str)
                .and_then(normalize_thermal_temp_c)
                .is_none()
            {
                continue;
            }
            match bucket {
                ThermalBucket::Battery => bat.push((priority, zone_idx, temp_str)),
                ThermalBucket::Cpu => cpu.push((priority, zone_idx, temp_str)),
                ThermalBucket::Gpu => gpu.push((priority, zone_idx, temp_str)),
                ThermalBucket::Skin => skin.push((priority, zone_idx, temp_str)),
            }
        }
    }

    let finalize = |mut list: Vec<(u8, u32, String)>| -> Vec<String> {
        list.sort_by(|a, b| b.0.cmp(&a.0).then_with(|| a.1.cmp(&b.1)));
        list.truncate(4);
        list.into_iter().map(|(_, _, p)| p).collect()
    };

    (finalize(bat), finalize(cpu), finalize(gpu), finalize(skin))
}

fn read_raw_temp(path: &str) -> Option<i64> {
    fs::read_to_string(path).ok()?.trim().parse::<i64>().ok()
}

fn read_first_temp_c(paths: &[String]) -> Option<f32> {
    for path in paths {
        if let Some(c) = read_raw_temp(path).and_then(normalize_thermal_temp_c) {
            return Some(c);
        }
    }
    None
}

fn read_peak_cpu_mhz(paths: &[String]) -> Option<u64> {
    let mut peak_khz = 0u64;
    for path in paths {
        if let Some(khz) = fs::read_to_string(path)
            .ok()
            .and_then(|s| s.trim().parse::<u64>().ok())
        {
            if khz > peak_khz {
                peak_khz = khz;
            }
        }
    }
    if peak_khz > 0 {
        Some(peak_khz / 1_000)
    } else {
        None
    }
}

fn publish_telemetry(force: bool) {
    static TELEMETRY: OnceLock<Mutex<TelemetrySampler>> = OnceLock::new();
    let sampler = TELEMETRY.get_or_init(|| Mutex::new(TelemetrySampler::new()));
    if let Ok(mut guard) = sampler.lock() {
        guard.sample_and_publish(force);
    }
}

static LATEST_GPU_LOAD_X10: std::sync::atomic::AtomicI32 =
    std::sync::atomic::AtomicI32::new(-1);

pub fn latest_gpu_load_pct() -> Option<f64> {
    let raw = LATEST_GPU_LOAD_X10.load(std::sync::atomic::Ordering::Relaxed);
    if raw < 0 {
        None
    } else {
        Some((raw as f64) / 10.0)
    }
}

fn sample_load() -> (f32, f32, bool) {
    static SAMPLER: OnceLock<Mutex<LoadSampler>> = OnceLock::new();
    let sampler = SAMPLER.get_or_init(|| Mutex::new(LoadSampler::new()));
    match sampler.lock() {
        Ok(mut guard) => {
            let (cpu, gpu, updated) = guard.sample();
            if updated && gpu.is_finite() && (0.0..=100.0).contains(&gpu) {
                LATEST_GPU_LOAD_X10.store(
                    (gpu * 10.0).round() as i32,
                    std::sync::atomic::Ordering::Relaxed,
                );
            }
            (cpu, gpu, updated)
        }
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
    if !publish_property(&frame) {
        if Path::new(APP_PACKAGE_DIR).exists() {
            write_status_file(APP_FPS_PATH, &frame);
        } else {
            write_status_file(PUBLIC_STATUS_PATH, &frame);
        }
    }
    if load_updated {
        publish_load(cpu, gpu);
    }
    publish_telemetry(false);
}

fn publish_load(cpu: f32, gpu: f32) {
    let _ = crate::core::sysprop::set("sys.lumina.cpu", &format!("{:.1}", cpu));
    let _ = crate::core::sysprop::set("sys.lumina.gpu", &format!("{:.1}", gpu));
}

fn write_idle(game_active: bool, package: Option<&str>) {
    write_status(IDLE_MARKER, 0.0, game_active, package);
}

fn publish_property(frame: &str) -> bool {
    crate::core::sysprop::set("sys.lumina.fps", frame)
}

fn epoch_secs() -> u64 {
    SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map(|duration| duration.as_secs())
        .unwrap_or(0)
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

struct FpsgoTracker {
    cached_pid: i32,
    tids: HashSet<i32>,
    last_tid_scan: Option<Instant>,
    cached_path: Option<&'static str>,
}

impl FpsgoTracker {
    fn new() -> Self {
        Self {
            cached_pid: 0,
            tids: HashSet::new(),
            last_tid_scan: None,
            cached_path: None,
        }
    }

    fn reset(&mut self) {
        self.cached_pid = 0;
        self.tids.clear();
        self.last_tid_scan = None;
    }

    fn refresh_tids(&mut self, pid: i32) {
        let expired = self
            .last_tid_scan
            .map(|at| at.elapsed() >= FPSGO_TID_REFRESH)
            .unwrap_or(true);
        if self.cached_pid != pid || expired {
            self.cached_pid = pid;
            self.tids = collect_tids(pid);
            self.last_tid_scan = Some(Instant::now());
        }
    }

    fn read_status(&mut self) -> Option<String> {
        if let Some(path) = self.cached_path {
            if let Ok(text) = fs::read_to_string(path) {
                return Some(text);
            }
            self.cached_path = None;
        }
        for &path in FPSGO_STATUS_PATHS {
            if let Ok(text) = fs::read_to_string(path) {
                self.cached_path = Some(path);
                return Some(text);
            }
        }
        None
    }

    fn query(&mut self, pid: i32) -> Option<(f32, f32)> {
        if pid <= 0 {
            return None;
        }
        let text = self.read_status()?;
        self.refresh_tids(pid);

        let mut best_fps: f32 = 0.0;
        for line in text.lines() {
            let fields: Vec<&str> = line.split_whitespace().collect();
            if fields.len() < 6 {
                continue;
            }
            let Ok(row_tid) = fields[0].parse::<i32>() else {
                continue;
            };
            if !self.tids.contains(&row_tid) {
                continue;
            }
            let Ok(fps) = fields[5].parse::<f32>() else {
                continue;
            };
            if fps.is_finite() && fps > best_fps && fps <= 360.0 {
                best_fps = fps;
            }
        }

        if best_fps > 0.0 {
            Some((best_fps, 1000.0 / best_fps))
        } else {
            None
        }
    }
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
    task_id: Option<i32>,
    attached_at: Option<Instant>,
    stale_since: Option<Instant>,
    seen_report: bool,
}

impl TaskFpsTracker {
    fn new() -> Self {
        Self {
            session: None,
            package: None,
            task_id: None,
            attached_at: None,
            stale_since: None,
            seen_report: false,
        }
    }

    fn reset(&mut self) {
        self.session = None;
        self.package = None;
        self.task_id = None;
        self.attached_at = None;
        self.stale_since = None;
        self.seen_report = false;
    }

    fn attach_task(&mut self, package: &str, task_id: i32) -> bool {
        match crate::binder::TaskFpsSession::attach(task_id) {
            Ok(session) => {
                self.session = Some(session);
                self.package = Some(package.to_string());
                self.task_id = Some(task_id);
                self.attached_at = Some(Instant::now());
                self.stale_since = None;
                self.seen_report = false;
                true
            }
            Err(_) => {
                self.reset();
                false
            }
        }
    }

    fn sample(&mut self, package: &str) -> TaskFpsSample {
        if self.package.as_deref() != Some(package) {
            self.reset();
        }
        if self.session.is_none() {
            let Some(task_id) = find_task_id(package) else {
                return TaskFpsSample::Failed;
            };
            if !self.attach_task(package, task_id) {
                return TaskFpsSample::Failed;
            }
        }

        let Some(session) = self.session.as_ref() else {
            return TaskFpsSample::Failed;
        };
        if let Some(fps) = session.latest(TASK_FPS_STALE) {
            self.stale_since = None;
            if fps > 0.0 {
                self.seen_report = true;
                return TaskFpsSample::Reading(fps, 1000.0 / fps);
            }
            if self.seen_report {
                return TaskFpsSample::Reading(0.0, 0.0);
            }
        }

        if self.seen_report {
            let since = *self.stale_since.get_or_insert_with(Instant::now);
            if since.elapsed() >= TASK_FPS_RECHECK {
                self.stale_since = Some(Instant::now());
                match find_task_id(package) {
                    Some(next_id) if Some(next_id) != self.task_id => {
                        if self.attach_task(package, next_id) {
                            return TaskFpsSample::Warming;
                        }
                        return TaskFpsSample::Failed;
                    }
                    None => {
                        self.reset();
                        return TaskFpsSample::Failed;
                    }
                    _ => {}
                }
            }
            return TaskFpsSample::Reading(0.0, 0.0);
        }

        if self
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
enum Source {
    TraceFs,
    TaskFps,
    TimeStats,
    Latency,
    Vendor,
    Unavailable,
}

impl Source {
    fn as_str(self) -> &'static str {
        match self {
            Source::TraceFs => "tracefs",
            Source::TaskFps => "taskfps",
            Source::TimeStats => "timestats",
            Source::Latency => "latency",
            Source::Vendor => "fpsgo",
            Source::Unavailable => "unavailable",
        }
    }

    fn next(self) -> Self {
        match self {
            Source::TraceFs => Source::TaskFps,
            Source::TaskFps => Source::TimeStats,
            Source::TimeStats => Source::Latency,
            Source::Latency => Source::Vendor,
            Source::Vendor | Source::Unavailable => Source::Unavailable,
        }
    }
}

enum Request {
    Track {
        package: Option<String>,
        game_active: bool,
        pid: i32,
        profile: String,
        target_hz: u32,
    },
    Bench(BenchRequest),
    Stop,
}

pub struct FpsMonitor {
    tx: Sender<Request>,
    last: Option<(Option<String>, bool, i32, String, u32)>,
    stopped: Arc<Mutex<bool>>,
    worker: Mutex<Option<thread::JoinHandle<()>>>,
}

impl FpsMonitor {
    pub fn new() -> Self {
        let (tx, rx) = mpsc::channel();
        let stopped = Arc::new(Mutex::new(false));
        let worker_stopped = Arc::clone(&stopped);

        let handle = thread::Builder::new()
            .name("fps-sampler".to_string())
            .spawn(move || sampler_loop(rx, worker_stopped))
            .ok();

        Self {
            tx,
            last: None,
            stopped,
            worker: Mutex::new(handle),
        }
    }

    pub fn observe(
        &mut self,
        package: Option<&str>,
        game_active: bool,
        pid: i32,
        profile: &str,
        target_hz: u32,
    ) {
        let package = package.map(str::to_string);
        let pid = pid.max(0);
        let profile = profile.to_string();
        let current = (package, game_active, pid, profile, target_hz);

        if self.last.as_ref() == Some(&current) {
            return;
        }

        let (package, game_active, pid, profile, target_hz) = current.clone();
        self.last = Some(current);
        let _ = self.tx.send(Request::Track {
            package,
            game_active,
            pid,
            profile,
            target_hz,
        });
    }

    pub fn bench_command(&self, cmd: BenchRequest) {
        let _ = self.tx.send(Request::Bench(cmd));
    }

    pub fn take_fas_fallback_frametime_ns(&self) -> Option<u64> {
        take_fas_fallback_frame_ns()
    }

    pub fn take_fas_fallback_frametimes_ns(&self) -> Vec<u64> {
        take_fas_fallback_frames_ns()
    }

    pub fn stop(&self) {
        if let Ok(mut stopped) = self.stopped.lock() {
            *stopped = true;
        }
        let _ = self.tx.send(Request::Stop);
        if let Ok(mut guard) = self.worker.lock() {
            if let Some(handle) = guard.take() {
                let _ = handle.join();
            }
        }
    }
}

fn fas_fallback_slot() -> &'static Mutex<std::collections::VecDeque<u64>> {
    static SLOT: std::sync::OnceLock<Mutex<std::collections::VecDeque<u64>>> =
        std::sync::OnceLock::new();
    SLOT.get_or_init(|| Mutex::new(std::collections::VecDeque::with_capacity(128)))
}

fn push_fas_fallback_frame_ms(ft_ms: f32) {
    if !ft_ms.is_finite() || ft_ms < 1.0 || ft_ms > 500.0 {
        return;
    }
    let ns = (ft_ms as f64 * 1_000_000.0) as u64;
    if let Ok(mut q) = fas_fallback_slot().lock() {
        if q.len() >= 128 {
            q.pop_front();
        }
        q.push_back(ns);
    }
}

fn clear_fas_fallback_frames() {
    if let Ok(mut q) = fas_fallback_slot().lock() {
        q.clear();
    }
}

pub fn take_fas_fallback_frame_ns() -> Option<u64> {
    fas_fallback_slot().lock().ok().and_then(|mut q| q.pop_front())
}

pub fn take_fas_fallback_frames_ns() -> Vec<u64> {
    fas_fallback_slot()
        .lock()
        .map(|mut q| q.drain(..).collect())
        .unwrap_or_default()
}

fn ebpf_bench_slot() -> &'static Mutex<(Option<String>, Vec<f32>)> {
    static SLOT: std::sync::OnceLock<Mutex<(Option<String>, Vec<f32>)>> =
        std::sync::OnceLock::new();
    SLOT.get_or_init(|| Mutex::new((None, Vec::with_capacity(64))))
}

pub fn push_fas_ebpf_frames_ms(package: &str, frames: Vec<f32>) {
    if frames.is_empty() {
        return;
    }
    if let Ok(mut slot) = ebpf_bench_slot().lock() {
        if slot.0.as_deref() != Some(package) {
            slot.0 = Some(package.to_string());
            slot.1.clear();
        }
        for ft in frames {
            if ft.is_finite() && (1.0..=500.0).contains(&ft) {
                if slot.1.len() >= 256 {
                    slot.1.remove(0);
                }
                slot.1.push(ft);
            }
        }
    }
}

fn take_ebpf_bench_frames_ms(package: &str) -> Vec<f32> {
    if let Ok(mut slot) = ebpf_bench_slot().lock() {
        if slot.0.as_deref() == Some(package) {
            return std::mem::take(&mut slot.1);
        }
    }
    Vec::new()
}

fn sampler_loop(rx: Receiver<Request>, stopped: Arc<Mutex<bool>>) {
    let mut package: Option<String> = None;
    let mut game_active = false;
    let mut pid = 0;
    let mut profile = "Balanced".to_string();
    let mut target_hz = 0u32;

    let mut source = Source::TraceFs;
    let mut active_source: Option<&'static str> = None;
    let mut missing = 0u32;
    let mut unavailable_at: Option<Instant> = None;

    let mut tracefs = crate::tweaks::tracefs_fps::TraceFsTracker::new();
    let mut taskfps = TaskFpsTracker::new();
    let mut timestats = TimeStatsTracker::new();
    let mut latency = LatencyTracker::new();
    let mut fpsgo = FpsgoTracker::new();
    let mut bench = BenchmarkRecorder::new();
    let mut slow = false;
    publish_telemetry(true);

    loop {
        if stopped.lock().map(|s| *s).unwrap_or(true) {
            bench.shutdown();
            tracefs.reset();
            timestats.disable();
            taskfps.reset();
            write_idle(false, None);
            return;
        }

        let wait = if package.is_some() {
            if source == Source::Unavailable || slow {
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
                profile: next_profile,
                target_hz: next_hz,
            }) => {
                let changed = next != package || next_game != game_active || next_pid != pid;
                let pid_restarted = next_pid > 0 && pid > 0 && next_pid != pid;
                if next != package || pid_restarted {
                    tracefs.reset();
                    timestats.disable();
                    taskfps.reset();
                    latency.reset();
                    fpsgo.reset();
                    missing = 0;
                    source = Source::TraceFs;
                    active_source = None;
                    unavailable_at = None;
                    slow = false;
                    clear_fas_fallback_frames();
                } else if next_pid != pid {
                    fpsgo.reset();
                }
                package = next;
                game_active = next_game;
                pid = next_pid;
                profile = next_profile;
                target_hz = next_hz;
                bench.sync_target(package.as_deref(), game_active, &profile, target_hz);
                if changed {
                    if package.is_none() {
                        tracefs.reset();
                        timestats.disable();
                        taskfps.reset();
                        latency.reset();
                        fpsgo.reset();
                        active_source = None;
                        slow = false;
                        clear_fas_fallback_frames();
                        write_idle(false, None);
                        continue;
                    }
                    write_idle(game_active, package.as_deref());
                }
            }
            Ok(Request::Bench(cmd)) => {
                match cmd {
                    BenchRequest::Start => {
                        bench.start_manual(package.as_deref(), &profile, target_hz);
                    }
                    BenchRequest::Stop => {
                        bench.stop_manual();
                    }
                    BenchRequest::Toggle => {
                        bench.toggle_manual(package.as_deref(), &profile, target_hz);
                    }
                    BenchRequest::SetAuto(enabled) => {
                        bench.on_auto_changed(
                            enabled,
                            package.as_deref(),
                            game_active,
                            &profile,
                            target_hz,
                        );
                    }
                }
            }
            Ok(Request::Stop) | Err(mpsc::RecvTimeoutError::Disconnected) => {
                bench.shutdown();
                tracefs.reset();
                timestats.disable();
                taskfps.reset();
                write_idle(false, None);
                return;
            }
            Err(mpsc::RecvTimeoutError::Timeout) => {}
        }

        let Some(ref target) = package else {
            publish_telemetry(false);
            continue;
        };

        if source == Source::Unavailable {
            let ebpf_fts = take_ebpf_bench_frames_ms(target);
            if !ebpf_fts.is_empty() {
                let n = ebpf_fts.len() as f32;
                let avg_ft = (ebpf_fts.iter().sum::<f32>() / n).clamp(1.0, 250.0);
                let fps = (1000.0 / avg_ft).clamp(1.0, 360.0);
                if active_source != Some("ebpf") {
                    active_source = Some("ebpf");
                    log!("[FPS] active: ebpf ({})", target);
                }
                for &ft in &ebpf_fts {
                    bench.push_raw_frame(ft);
                }
                bench.push_trace_tick(fps, avg_ft, "ebpf");
                write_status(fps, avg_ft, game_active, package.as_deref());
                continue;
            }
            if unavailable_at
                .map(|at| at.elapsed() >= RETRY_SOURCE_AFTER)
                .unwrap_or(true)
            {
                source = Source::TraceFs;
                unavailable_at = None;
                slow = false;
                tracefs.reset();
                timestats.reset_tracking();
                taskfps.reset();
                latency.reset();
                fpsgo.reset();
            } else {
                continue;
            }
        }

        let now = monotonic_ns();
        let reading = match source {
            Source::TraceFs => match tracefs.sample(target, pid) {
                crate::tweaks::tracefs_fps::TraceFsSample::Reading {
                    fps,
                    frametime_ms,
                    raw_frametimes,
                } => {
                    if fps >= 1.0 {
                        for &ft in raw_frametimes {
                            bench.push_raw_frame(ft);
                            push_fas_fallback_frame_ms(ft);
                        }
                    }
                    Some((fps, frametime_ms, true))
                }
                crate::tweaks::tracefs_fps::TraceFsSample::Warming => continue,
                crate::tweaks::tracefs_fps::TraceFsSample::Failed => None,
            },
            Source::TaskFps => match taskfps.sample(target) {
                TaskFpsSample::Reading(fps, ft) => Some((fps, ft, false)),
                TaskFpsSample::Warming => continue,
                TaskFpsSample::Failed => None,
            },
            Source::TimeStats => match timestats.sample(target, now) {
                TimeStatsSample::Reading(fps, ft) => Some((fps, ft, false)),
                TimeStatsSample::Warming => continue,
                TimeStatsSample::Failed => None,
            },
            Source::Latency => latency.query(target).map(|(fps, ft)| (fps, ft, false)),
            Source::Vendor => fpsgo.query(pid).map(|(fps, ft)| (fps, ft, false)),
            Source::Unavailable => None,
        };

        match reading {
            Some((fps, frametime, raw_fed)) => {
                missing = 0;
                slow = fps < 1.0;
                let src_name = source.as_str();
                if fps > 0.0 && active_source != Some(src_name) {
                    active_source = Some(src_name);
                    log!("[FPS] active: {} ({})", src_name, target);
                }
                if fps >= 1.0 {
                    if raw_fed {
                        bench.push_trace_tick(fps, frametime, src_name);
                    } else {
                        bench.push_fallback_tick(fps, frametime, src_name);
                        push_fas_fallback_frame_ms(frametime);
                    }
                } else {
                    bench.heartbeat();
                }
                write_status(fps, frametime, game_active, package.as_deref());
            }
            None => {
                missing += 1;
                if missing >= MAX_CONSECUTIVE_MISSES {
                    missing = 0;
                    let next = source.next();
                    if source == Source::TraceFs {
                        tracefs.reset();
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
                    if source == Source::Vendor {
                        fpsgo.reset();
                    }
                    source = next;
                    slow = false;
                    if source == Source::Unavailable {
                        unavailable_at = Some(Instant::now());
                    }
                    write_idle(game_active, package.as_deref());
                }
            }
        }
    }
}

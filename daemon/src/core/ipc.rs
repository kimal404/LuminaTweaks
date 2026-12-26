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

use crate::fas::engine::FasIpcSnapshot;
use crate::fas::types::{GameFasOverride, SchedulerMode};
use serde::Deserialize;
use std::fs;
use std::io::{BufRead, BufReader, Read, Write};
use std::os::raw::{c_int, c_void};
use std::os::unix::fs::PermissionsExt;

const EFD_NONBLOCK: c_int = 0o4000;
const EFD_CLOEXEC: c_int = 0o2000000;

extern "C" {
    fn eventfd(initval: u32, flags: c_int) -> c_int;
    #[link_name = "read"]
    fn ipc_read(fd: c_int, buf: *mut c_void, count: usize) -> isize;
    #[link_name = "write"]
    fn ipc_write(fd: c_int, buf: *const c_void, count: usize) -> isize;
    #[link_name = "close"]
    fn ipc_close(fd: c_int) -> c_int;
}
use std::os::unix::net::{UnixListener, UnixStream};
use std::sync::atomic::{AtomicBool, AtomicU64, Ordering};
use std::sync::Arc;
use std::thread;
use std::time::Duration;

pub const IPC_SOCKET_PRIMARY: &str = "/data/adb/.config/lumina/lumina.sock";
pub const IPC_SOCKET_FALLBACK: &str = "/data/local/tmp/lumina_ipc.sock";
const MAX_IPC_LINE_BYTES: u64 = 1024;

fn ensure_parent_dir(path: &str) {
    if let Some(parent) = std::path::Path::new(path).parent() {
        let _ = fs::create_dir_all(parent);
    }
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum ProfileOverrideRequest {
    Set(String),
    Clear,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum BenchRequest {
    Start,
    Stop,
    Toggle,
    SetAuto(bool),
}

#[derive(Debug, Clone, PartialEq)]
pub enum FasCommand {
    SetMode(SchedulerMode),
    SetConsent(bool),
    SetOverride(String, Option<GameFasOverride>),
    SetWhitelist(String, bool),
    SetBlacklist(String, bool),
    SetTuning(crate::fas::types::FasTuningUpdate),
}

#[derive(Debug, Deserialize)]
struct FasOverrideWirePayload {
    package: String,
    #[serde(default = "default_true")]
    enabled: bool,
    #[serde(default)]
    target_fps_gears: Vec<u32>,
    #[serde(default = "default_margin")]
    margin_fps: f64,
}

fn default_true() -> bool {
    true
}

fn default_margin() -> f64 {
    crate::fas::types::DEFAULT_MARGIN_FPS
}

static BENCH_AUTO_ENABLED: AtomicBool = AtomicBool::new(false);
static BENCH_RECORDING: AtomicBool = AtomicBool::new(false);
static BENCH_STATUS: std::sync::OnceLock<std::sync::Mutex<Option<(String, std::time::Instant)>>> =
    std::sync::OnceLock::new();

fn bench_status_slot() -> &'static std::sync::Mutex<Option<(String, std::time::Instant)>> {
    BENCH_STATUS.get_or_init(|| std::sync::Mutex::new(None))
}

pub fn set_bench_auto_flag(enabled: bool) {
    BENCH_AUTO_ENABLED.store(enabled, Ordering::Relaxed);
}

pub fn bench_auto_flag() -> bool {
    BENCH_AUTO_ENABLED.load(Ordering::Relaxed)
}

pub fn bench_is_recording() -> bool {
    BENCH_RECORDING.load(Ordering::Relaxed)
}

pub fn set_bench_status(active: Option<(&str, std::time::Instant)>) {
    match active {
        Some((pkg, started)) => {
            BENCH_RECORDING.store(true, Ordering::Relaxed);
            if let Ok(mut guard) = bench_status_slot().lock() {
                *guard = Some((pkg.to_string(), started));
            }
        }
        None => {
            BENCH_RECORDING.store(false, Ordering::Relaxed);
            if let Ok(mut guard) = bench_status_slot().lock() {
                *guard = None;
            }
        }
    }
}

pub fn bench_status_line() -> String {
    if !bench_is_recording() {
        return "IDLE".to_string();
    }
    if let Ok(guard) = bench_status_slot().lock() {
        if let Some((ref pkg, started)) = *guard {
            return format!("REC {} {}", started.elapsed().as_secs(), pkg);
        }
    }
    "IDLE".to_string()
}

pub struct SharedState {
    pub current_profile: std::sync::Mutex<String>,
    pub active_package: std::sync::Mutex<Option<String>>,
    pub profile_override_request: std::sync::Mutex<Option<ProfileOverrideRequest>>,
    pub bench_request: std::sync::Mutex<Option<BenchRequest>>,
    pub fas_requests: std::sync::Mutex<Vec<FasCommand>>,
    pub fas_snapshot: std::sync::Mutex<FasIpcSnapshot>,
    fas_submitted_seq: AtomicU64,
    fas_applied_lock: std::sync::Mutex<u64>,
    fas_applied_cv: std::sync::Condvar,
    pub reload_flag: AtomicBool,
    pub fps_preview_until_ms: AtomicU64,
    wake_fd: c_int,
}

impl SharedState {
    pub fn new() -> Self {
        let wake_fd = unsafe { eventfd(0, EFD_NONBLOCK | EFD_CLOEXEC) };
        Self {
            current_profile: std::sync::Mutex::new("Balanced".to_string()),
            active_package: std::sync::Mutex::new(None),
            profile_override_request: std::sync::Mutex::new(None),
            bench_request: std::sync::Mutex::new(None),
            fas_requests: std::sync::Mutex::new(Vec::new()),
            fas_snapshot: std::sync::Mutex::new(FasIpcSnapshot::default()),
            fas_submitted_seq: AtomicU64::new(0),
            fas_applied_lock: std::sync::Mutex::new(0),
            fas_applied_cv: std::sync::Condvar::new(),
            reload_flag: AtomicBool::new(false),
            fps_preview_until_ms: AtomicU64::new(0),
            wake_fd,
        }
    }

    pub fn wake_fd(&self) -> Option<c_int> {
        (self.wake_fd >= 0).then_some(self.wake_fd)
    }

    pub fn wake(&self) {
        if self.wake_fd >= 0 {
            let val: u64 = 1;
            unsafe {
                let _ = ipc_write(
                    self.wake_fd,
                    &val as *const u64 as *const c_void,
                    std::mem::size_of::<u64>(),
                );
            }
        }
    }

    pub fn drain_wake(&self) {
        if self.wake_fd >= 0 {
            let mut buf: u64 = 0;
            loop {
                let n = unsafe {
                    ipc_read(
                        self.wake_fd,
                        &mut buf as *mut u64 as *mut c_void,
                        std::mem::size_of::<u64>(),
                    )
                };
                if n <= 0 {
                    break;
                }
            }
        }
    }

    pub fn has_pending_work(&self) -> bool {
        if self.reload_flag.load(Ordering::Relaxed) {
            return true;
        }
        let has_profile = self
            .profile_override_request
            .lock()
            .map(|slot| slot.is_some())
            .unwrap_or(false);
        let has_bench = self
            .bench_request
            .lock()
            .map(|slot| slot.is_some())
            .unwrap_or(false);
        let has_fas = self
            .fas_requests
            .lock()
            .map(|q| !q.is_empty())
            .unwrap_or(false);
        has_profile || has_bench || has_fas
    }

    pub fn push_fas_command(&self, cmd: FasCommand) {
        let _ = self.push_fas_command_with_seq(cmd);
    }

    pub fn push_fas_command_with_seq(&self, cmd: FasCommand) -> u64 {
        let seq = if let Ok(mut q) = self.fas_requests.lock() {
            q.push(cmd);
            self.fas_submitted_seq.fetch_add(1, Ordering::AcqRel) + 1
        } else {
            self.fas_submitted_seq.load(Ordering::Acquire)
        };
        self.wake();
        seq
    }

    pub fn take_fas_requests(&self) -> Vec<FasCommand> {
        self.take_fas_requests_with_seq().0
    }

    pub fn take_fas_requests_with_seq(&self) -> (Vec<FasCommand>, u64) {
        if let Ok(mut q) = self.fas_requests.lock() {
            let seq = self.fas_submitted_seq.load(Ordering::Acquire);
            (std::mem::take(&mut *q), seq)
        } else {
            (Vec::new(), self.fas_submitted_seq.load(Ordering::Acquire))
        }
    }

    pub fn mark_fas_applied(&self, seq: u64) {
        if let Ok(mut done) = self.fas_applied_lock.lock() {
            if seq > *done {
                *done = seq;
                self.fas_applied_cv.notify_all();
            }
        }
    }

    pub fn wait_fas_applied(&self, seq: u64, timeout: Duration) -> bool {
        let deadline = std::time::Instant::now() + timeout;
        let Ok(mut done) = self.fas_applied_lock.lock() else {
            return false;
        };
        while *done < seq {
            let rem = deadline.saturating_duration_since(std::time::Instant::now());
            if rem.is_zero() {
                return false;
            }
            match self.fas_applied_cv.wait_timeout(done, rem) {
                Ok((guard, wait_res)) => {
                    done = guard;
                    if wait_res.timed_out() && *done < seq {
                        return false;
                    }
                }
                Err(_) => return false,
            }
        }
        true
    }

    pub fn update_fas_snapshot(&self, snap: FasIpcSnapshot) {
        if let Ok(mut guard) = self.fas_snapshot.lock() {
            *guard = snap;
        }
    }

    pub fn read_fas_snapshot(&self) -> FasIpcSnapshot {
        self.fas_snapshot
            .lock()
            .map(|g| g.clone())
            .unwrap_or_default()
    }

    pub fn request_bench(&self, req: BenchRequest) {
        if let Ok(mut slot) = self.bench_request.lock() {
            *slot = Some(req);
        }
        self.wake();
    }

    pub fn take_bench_request(&self) -> Option<BenchRequest> {
        self.bench_request
            .lock()
            .ok()
            .and_then(|mut slot| slot.take())
    }

    pub fn request_reload(&self) {
        self.reload_flag.store(true, Ordering::Relaxed);
        self.wake();
    }

    pub fn request_profile_override(&self, name: &str) {
        if let Ok(mut slot) = self.profile_override_request.lock() {
            *slot = Some(ProfileOverrideRequest::Set(name.trim().to_string()));
        }
        self.wake();
    }

    pub fn request_profile_override_clear(&self) {
        if let Ok(mut slot) = self.profile_override_request.lock() {
            *slot = Some(ProfileOverrideRequest::Clear);
        }
        self.wake();
    }

    pub fn take_profile_override_request(&self) -> Option<ProfileOverrideRequest> {
        self.profile_override_request
            .lock()
            .ok()
            .and_then(|mut slot| slot.take())
    }

    pub fn request_fps_preview(&self, seconds: u64) {
        let seconds = seconds.clamp(1, 3600);
        let until = now_ms().saturating_add(seconds.saturating_mul(1000));
        self.fps_preview_until_ms.store(until, Ordering::Relaxed);
        self.wake();
    }

    pub fn stop_fps_preview(&self) {
        self.fps_preview_until_ms.store(0, Ordering::Relaxed);
        self.wake();
    }

    pub fn fps_preview_active(&self) -> bool {
        self.fps_preview_until_ms.load(Ordering::Relaxed) > now_ms()
    }
}

impl Drop for SharedState {
    fn drop(&mut self) {
        if self.wake_fd >= 0 {
            unsafe {
                let _ = ipc_close(self.wake_fd);
            }
        }
    }
}

fn now_ms() -> u64 {
    std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .map(|duration| duration.as_millis() as u64)
        .unwrap_or(0)
}

pub struct IpcServer;

impl IpcServer {
    pub fn start(shared_state: Arc<SharedState>) {
        let spawned = thread::Builder::new()
            .name("lumina-ipc".to_string())
            .spawn(move || {
                run_server(shared_state);
            });
        if let Err(error) = spawned {
            crate::log!("[WARN] Failed to start IPC server: {}", error);
        }
    }
}

pub fn cleanup_socket() {
    for path in [IPC_SOCKET_PRIMARY, IPC_SOCKET_FALLBACK] {
        let _ = fs::remove_file(path);
    }
}

fn bind_socket() -> Option<(UnixListener, String)> {
    for path in [IPC_SOCKET_PRIMARY, IPC_SOCKET_FALLBACK] {
        ensure_parent_dir(path);

        if let Ok(meta) = fs::symlink_metadata(path) {
            if !meta.is_dir() {
                let _ = fs::remove_file(path);
            }
        }

        match UnixListener::bind(path) {
            Ok(listener) => {
                let _ = fs::set_permissions(path, fs::Permissions::from_mode(0o600));
                return Some((listener, path.to_string()));
            }
            Err(error) => {
                crate::log!("[WARN] IPC bind {} failed: {}", path, error);
            }
        }
    }

    None
}

fn run_server(shared_state: Arc<SharedState>) {
    let Some((listener, active_path)) = bind_socket() else {
        crate::log!("[WARN] IPC unavailable: failed to bind any socket path");
        return;
    };
    crate::log!("[SYSTEM] IPC Server listening on {}", active_path);

    for incoming in listener.incoming() {
        match incoming {
            Ok(stream) => {
                let _ = stream.set_read_timeout(Some(Duration::from_millis(200)));
                let _ = stream.set_write_timeout(Some(Duration::from_millis(200)));
                let state_clone = Arc::clone(&shared_state);
                thread::spawn(move || {
                    handle_client(stream, state_clone);
                });
            }
            Err(error) => {
                crate::log!("[SYSTEM] IPC accept error: {}", error);
            }
        }
    }
}

fn handle_client(stream: UnixStream, shared_state: Arc<SharedState>) {
    let mut reader = BufReader::new(stream);
    let mut line = String::new();

    loop {
        line.clear();
        let read = reader
            .by_ref()
            .take(MAX_IPC_LINE_BYTES)
            .read_line(&mut line);
        match read {
            Ok(0) => break,
            Ok(bytes) => {
                if bytes as u64 >= MAX_IPC_LINE_BYTES && !line.ends_with('\n') {
                    crate::log!(
                        "[WARN] IPC request exceeded {} bytes; closing client",
                        MAX_IPC_LINE_BYTES
                    );
                    break;
                }
                let trimmed = line.trim();
                if trimmed.is_empty() {
                    continue;
                }

                if trimmed == "PING" {
                    let writer = reader.get_mut();
                    let _ = writer.write_all(b"PONG\n");
                    let _ = writer.flush();
                } else if trimmed == "GET_PROFILE" {
                    let current = shared_state
                        .current_profile
                        .lock()
                        .map(|p| p.clone())
                        .unwrap_or_else(|p| p.into_inner().clone());
                    let resp = format!("PROFILE {}\n", current);
                    let writer = reader.get_mut();
                    let _ = writer.write_all(resp.as_bytes());
                    let _ = writer.flush();
                } else if trimmed == "FPS_PREVIEW_STOP" {
                    shared_state.stop_fps_preview();
                    let writer = reader.get_mut();
                    let _ = writer.write_all(b"OK\n");
                    let _ = writer.flush();
                } else if let Some(rest) = trimmed.strip_prefix("FPS_PREVIEW") {
                    let seconds = rest.trim().parse::<u64>().unwrap_or(0);
                    if seconds == 0 {
                        shared_state.stop_fps_preview();
                    } else {
                        shared_state.request_fps_preview(seconds);
                    }
                    let writer = reader.get_mut();
                    let _ = writer.write_all(b"OK\n");
                    let _ = writer.flush();
                } else if let Some(rest) = trimmed.strip_prefix("SET_PROFILE_OVERRIDE ") {
                    let normalized = match rest.trim().to_ascii_lowercase().as_str() {
                        "eco" | "powersave" | "power save" | "hemat daya" => Some("eco"),
                        "balanced" | "balance" | "seimbang" => Some("balanced"),
                        "performance" | "performa" => Some("performance"),
                        "performance lite" | "performance_lite" | "performance-lite"
                        | "performa lite" => Some("performance_lite"),
                        _ => None,
                    };
                    let writer = reader.get_mut();
                    if let Some(name) = normalized {
                        shared_state.request_profile_override(name);
                        let _ = writer.write_all(b"OK\n");
                    } else {
                        let _ = writer.write_all(b"ERR invalid profile\n");
                    }
                    let _ = writer.flush();
                } else if trimmed == "CLEAR_PROFILE_OVERRIDE" {
                    shared_state.request_profile_override_clear();
                    let writer = reader.get_mut();
                    let _ = writer.write_all(b"OK\n");
                    let _ = writer.flush();
                } else if trimmed == "RELOAD" || trimmed == "RELOAD_CONFIG" {
                    shared_state.request_reload();
                    let writer = reader.get_mut();
                    let _ = writer.write_all(b"OK\n");
                    let _ = writer.flush();
                } else if trimmed == "CAPABILITY_REPORT" {
                    let report = crate::core::capability::report_json();
                    let writer = reader.get_mut();
                    let _ = writer.write_all(report.as_bytes());
                    let _ = writer.write_all(b"\n");
                    let _ = writer.flush();
                } else if trimmed == "CAPABILITY_REPROBE" {
                    crate::core::capability::probe_all();
                    let writer = reader.get_mut();
                    let _ = writer.write_all(b"OK\n");
                    let _ = writer.flush();
                } else if let Some(rest) = trimmed.strip_prefix("CAPABILITY_MODE") {
                    let ok = crate::core::capability::set_mode(rest.trim());
                    let writer = reader.get_mut();
                    let _ = writer.write_all(if ok { b"OK\n" } else { b"ERR\n" });
                    let _ = writer.flush();
                } else if trimmed == "BENCH_START" {
                    shared_state.request_bench(BenchRequest::Start);
                    let writer = reader.get_mut();
                    let _ = writer.write_all(b"OK\n");
                    let _ = writer.flush();
                } else if trimmed == "BENCH_STOP" {
                    shared_state.request_bench(BenchRequest::Stop);
                    let writer = reader.get_mut();
                    let _ = writer.write_all(b"OK\n");
                    let _ = writer.flush();
                } else if trimmed == "BENCH_TOGGLE" {
                    let next_rec = !bench_is_recording();
                    shared_state.request_bench(BenchRequest::Toggle);
                    let writer = reader.get_mut();
                    let _ = writer.write_all(if next_rec { b"REC\n" } else { b"IDLE\n" });
                    let _ = writer.flush();
                } else if trimmed == "BENCH_STATUS" {
                    let resp = format!("{}\n", bench_status_line());
                    let writer = reader.get_mut();
                    let _ = writer.write_all(resp.as_bytes());
                    let _ = writer.flush();
                } else if let Some(resp) = handle_fas_ipc_line_wait(
                    trimmed,
                    &shared_state,
                    Some(Duration::from_millis(1200)),
                ) {
                    let writer = reader.get_mut();
                    let _ = writer.write_all(resp.as_bytes());
                    let _ = writer.flush();
                } else if let Some(rest) = trimmed.strip_prefix("BENCH_AUTO") {
                    let arg = rest.trim();
                    let writer = reader.get_mut();
                    if arg.is_empty() {
                        let resp = if bench_auto_flag() {
                            b"AUTO 1\n"
                        } else {
                            b"AUTO 0\n"
                        };
                        let _ = writer.write_all(resp);
                    } else {
                        let enabled = matches!(arg.to_ascii_lowercase().as_str(), "1" | "true" | "on");
                        set_bench_auto_flag(enabled);
                        shared_state.request_bench(BenchRequest::SetAuto(enabled));
                        let _ = writer.write_all(b"OK\n");
                    }
                    let _ = writer.flush();
                }
            }
            Err(e)
                if e.kind() == std::io::ErrorKind::WouldBlock
                    || e.kind() == std::io::ErrorKind::TimedOut =>
            {
                thread::sleep(Duration::from_millis(50));
            }
            Err(_) => break,
        }
    }
}


fn parse_bool_token(raw: &str) -> Option<bool> {
    match raw.trim().to_ascii_lowercase().as_str() {
        "1" | "true" | "on" | "yes" => Some(true),
        "0" | "false" | "off" | "no" => Some(false),
        _ => None,
    }
}

fn strip_cmd_ci<'a>(line: &'a str, cmd_upper: &str, cmd_lower: &str) -> Option<&'a str> {
    if line == cmd_upper || line == cmd_lower {
        return Some("");
    }
    if let Some(rest) = line.strip_prefix(cmd_upper) {
        if rest.starts_with(char::is_whitespace) {
            return Some(rest.trim());
        }
    }
    if let Some(rest) = line.strip_prefix(cmd_lower) {
        if rest.starts_with(char::is_whitespace) {
            return Some(rest.trim());
        }
    }
    None
}

fn submit_fas_cmd(
    shared_state: &SharedState,
    cmd: FasCommand,
    wait_timeout: Option<Duration>,
) -> String {
    let seq = shared_state.push_fas_command_with_seq(cmd);
    if let Some(timeout) = wait_timeout {
        if !shared_state.wait_fas_applied(seq, timeout) {
            return "OK PENDING\n".to_string();
        }
    }
    "OK\n".to_string()
}

pub fn handle_fas_ipc_line(trimmed: &str, shared_state: &SharedState) -> Option<String> {
    handle_fas_ipc_line_wait(trimmed, shared_state, None)
}

pub fn handle_fas_ipc_line_wait(
    trimmed: &str,
    shared_state: &SharedState,
    wait_timeout: Option<Duration>,
) -> Option<String> {
    if trimmed == "GET_FAS_STATUS" || trimmed == "get_fas_status" {
        let snap = shared_state.read_fas_snapshot();
        let json = serde_json::to_string(&snap).unwrap_or_else(|_| "{}".to_string());
        return Some(format!("{json}\n"));
    }

    if let Some(arg) = strip_cmd_ci(trimmed, "SET_SCHEDULER_MODE", "set_scheduler_mode") {
        return match SchedulerMode::from_token(arg) {
            Some(mode) => {
                Some(submit_fas_cmd(
                    shared_state,
                    FasCommand::SetMode(mode),
                    wait_timeout,
                ))
            }
            None => Some("ERR invalid scheduler mode\n".to_string()),
        };
    }

    if let Some(arg) = strip_cmd_ci(trimmed, "SET_FAS_CONSENT", "set_fas_consent") {
        return match parse_bool_token(arg) {
            Some(accepted) => {
                Some(submit_fas_cmd(
                    shared_state,
                    FasCommand::SetConsent(accepted),
                    wait_timeout,
                ))
            }
            None => Some("ERR invalid consent flag\n".to_string()),
        };
    }

    if let Some(arg) = strip_cmd_ci(trimmed, "SET_FAS_OVERRIDE", "set_fas_override") {
        if let Some(pkg) = arg
            .strip_prefix("CLEAR ")
            .or_else(|| arg.strip_prefix("clear "))
        {
            let clean = pkg.trim();
            if clean.is_empty() {
                return Some("ERR invalid package\n".to_string());
            }
            return Some(submit_fas_cmd(
                shared_state,
                FasCommand::SetOverride(clean.to_string(), None),
                wait_timeout,
            ));
        }
        return match serde_json::from_str::<FasOverrideWirePayload>(arg) {
            Ok(payload) if !payload.package.trim().is_empty() => {
                let gears = if payload.target_fps_gears.is_empty() {
                    crate::fas::types::DEFAULT_FPS_GEARS.to_vec()
                } else {
                    payload.target_fps_gears
                };
                let ov = GameFasOverride {
                    enabled: payload.enabled,
                    target_fps_gears: gears,
                    margin_fps: payload.margin_fps,
                };
                Some(submit_fas_cmd(
                    shared_state,
                    FasCommand::SetOverride(payload.package.trim().to_string(), Some(ov)),
                    wait_timeout,
                ))
            }
            _ => Some("ERR invalid fas override\n".to_string()),
        };
    }

    if let Some(arg) = strip_cmd_ci(trimmed, "SET_FAS_WHITELIST", "set_fas_whitelist") {
        let mut parts = arg.split_whitespace();
        let action = parts.next().unwrap_or("");
        let pkg = parts.next().unwrap_or("").trim();
        let enabled = match action.to_ascii_lowercase().as_str() {
            "add" | "1" | "on" | "true" => Some(true),
            "remove" | "del" | "0" | "off" | "false" => Some(false),
            _ => None,
        };
        return match (enabled, pkg.is_empty()) {
            (Some(flag), false) => {
                Some(submit_fas_cmd(
                    shared_state,
                    FasCommand::SetWhitelist(pkg.to_string(), flag),
                    wait_timeout,
                ))
            }
            _ => Some("ERR invalid whitelist command\n".to_string()),
        };
    }

    if let Some(arg) = strip_cmd_ci(trimmed, "SET_FAS_BLACKLIST", "set_fas_blacklist") {
        let mut parts = arg.split_whitespace();
        let action = parts.next().unwrap_or("");
        let pkg = parts.next().unwrap_or("").trim();
        let blocked = match action.to_ascii_lowercase().as_str() {
            "add" | "1" | "on" | "true" => Some(true),
            "remove" | "del" | "0" | "off" | "false" => Some(false),
            _ => None,
        };
        return match (blocked, pkg.is_empty()) {
            (Some(flag), false) => {
                Some(submit_fas_cmd(
                    shared_state,
                    FasCommand::SetBlacklist(pkg.to_string(), flag),
                    wait_timeout,
                ))
            }
            _ => Some("ERR invalid blacklist command\n".to_string()),
        };
    }

    if let Some(arg) = strip_cmd_ci(trimmed, "SET_FAS_TUNING", "set_fas_tuning") {
        return match serde_json::from_str::<crate::fas::types::FasTuningUpdate>(arg) {
            Ok(update) => Some(submit_fas_cmd(
                shared_state,
                FasCommand::SetTuning(update),
                wait_timeout,
            )),
            Err(_) => Some("ERR invalid fas tuning payload\n".to_string()),
        };
    }

    None
}

#[cfg(test)]
mod fas_ipc_tests {
    use super::*;

    #[test]
    fn handles_fas_ipc_commands_and_status_snapshot() {
        let state = SharedState::new();
        let status = handle_fas_ipc_line("get_fas_status", &state).expect("status");
        assert!(status.contains("\"scheduler_mode\":\"static\""));
        assert!(status.contains("\"fas_risk_accepted\":false"));

        assert_eq!(
            handle_fas_ipc_line("set_scheduler_mode fas", &state).as_deref(),
            Some("OK\n")
        );
        assert_eq!(
            handle_fas_ipc_line("set_scheduler_mode bogus", &state).as_deref(),
            Some("ERR invalid scheduler mode\n")
        );
        assert_eq!(
            handle_fas_ipc_line("set_fas_consent true", &state).as_deref(),
            Some("OK\n")
        );
        assert_eq!(
            handle_fas_ipc_line(
                "set_fas_override {\"package\":\"com.miHoYo.GenshinImpact\",\"enabled\":true,\"target_fps_gears\":[60,120],\"margin_fps\":2.5}",
                &state
            )
            .as_deref(),
            Some("OK\n")
        );
        assert_eq!(
            handle_fas_ipc_line("SET_FAS_BLACKLIST add id.co.bank.app", &state).as_deref(),
            Some("OK\n")
        );

        let cmds = state.take_fas_requests();
        assert_eq!(cmds.len(), 4);
        assert_eq!(cmds[0], FasCommand::SetMode(SchedulerMode::Fas));
        assert_eq!(cmds[1], FasCommand::SetConsent(true));
    }
}

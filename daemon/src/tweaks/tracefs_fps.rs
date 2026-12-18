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

use std::collections::{HashMap, VecDeque};
use std::ffi::CString;
use std::fs::{self, File, OpenOptions};
use std::io::{self, Read};
use std::os::unix::ffi::OsStrExt;
use std::os::unix::io::FromRawFd;
use std::path::{Path, PathBuf};
use std::time::{Duration, Instant};

const INSTANCE_NAME: &str = "lumina_fps";
const EVENT_REL_PATH: &str = "events/binder/binder_transaction";
const FRAME_CODE: u64 = 8;
const BUFFER_SIZE_KB: u32 = 64;
const MAX_BYTES_PER_TICK: usize = 512 * 1024;
const MAX_PENDING_BYTES: usize = 64 * 1024;
const MIN_FRAME_GAP_NS: u64 = 2_000_000;
const WINDOW_NS: u64 = 1_000_000_000;
const MAX_WINDOW_SAMPLES: usize = 400;
const MAX_RAW_FRAMETIME_MS: f32 = 250.0;
const MAX_FPS: f32 = 300.0;
const MAX_WARMUP_TICKS: u32 = 4;
const IDLE_GRACE: Duration = Duration::from_millis(1000);
const STALE_TID_TTL: Duration = Duration::from_secs(3);
const MAX_CACHE_ENTRIES: usize = 512;

pub enum TraceFsSample<'a> {
    Reading {
        fps: f32,
        frametime_ms: f32,
        raw_frametimes: &'a [f32],
    },
    Warming,
    Failed,
}

enum PollOutcome {
    Reading(f32, f32),
    Warming,
    Failed,
}

struct ParsedEvent {
    tid: u32,
    ts_ns: u64,
}

#[derive(Clone)]
struct TraceCaps {
    root: PathBuf,
    proc_field: &'static str,
    has_reply: bool,
}

struct TraceInstance {
    dir: PathBuf,
    sf_pid: i32,
    pipe: Option<File>,
    pending: Vec<u8>,
    read_buf: [u8; 8192],
}

impl TraceInstance {
    fn open(caps: &TraceCaps, sf_pid: i32) -> Option<Self> {
        let root = &caps.root;
        let dir = root.join("instances").join(INSTANCE_NAME);
        if dir.exists() {
            let _ = fs::write(dir.join("tracing_on"), "0");
            let _ = fs::write(dir.join("events/enable"), "0");
            let _ = fs::remove_dir(&dir);
        }
        fs::create_dir(&dir).ok()?;

        let mut inst = Self {
            dir,
            sf_pid,
            pipe: None,
            pending: Vec::with_capacity(4096),
            read_buf: [0u8; 8192],
        };

        let event_dir = inst.dir.join(EVENT_REL_PATH);
        let _ = fs::write(inst.dir.join("tracing_on"), "0");
        let _ = fs::write(event_dir.join("enable"), "0");
        let _ = fs::write(
            inst.dir.join("buffer_size_kb"),
            BUFFER_SIZE_KB.to_string(),
        );
        let _ = OpenOptions::new()
            .write(true)
            .truncate(true)
            .open(inst.dir.join("trace"));

        let pf = caps.proc_field;
        let mut filters = Vec::with_capacity(4);
        if caps.has_reply {
            filters.push(format!(
                "{} == {} && reply == 0 && code == {} && (flags & 1)\n",
                pf, sf_pid, FRAME_CODE
            ));
            filters.push(format!(
                "{} == {} && reply == 0 && code == {}\n",
                pf, sf_pid, FRAME_CODE
            ));
        }
        filters.push(format!(
            "{} == {} && code == {} && (flags & 1)\n",
            pf, sf_pid, FRAME_CODE
        ));
        filters.push(format!("{} == {} && code == {}\n", pf, sf_pid, FRAME_CODE));

        let filter_path = event_dir.join("filter");
        let filter_ok = filters.iter().any(|expr| fs::write(&filter_path, expr).is_ok());
        if !filter_ok {
            return None;
        }

        let pipe_path = inst.dir.join("trace_pipe");
        let c_path = CString::new(pipe_path.as_os_str().as_bytes()).ok()?;
        let fd = unsafe {
            libc::open(
                c_path.as_ptr(),
                libc::O_RDONLY | libc::O_NONBLOCK | libc::O_CLOEXEC,
            )
        };
        if fd < 0 {
            return None;
        }
        inst.pipe = Some(unsafe { File::from_raw_fd(fd) });

        if fs::write(event_dir.join("enable"), "1").is_err() {
            return None;
        }
        if fs::write(inst.dir.join("tracing_on"), "1").is_err() {
            return None;
        }

        Some(inst)
    }

    fn drain<F>(&mut self, mut on_line: F) -> bool
    where
        F: FnMut(&str),
    {
        let Some(ref mut pipe) = self.pipe else {
            return false;
        };

        let mut total_read = 0usize;
        while total_read < MAX_BYTES_PER_TICK {
            match pipe.read(&mut self.read_buf) {
                Ok(0) => break,
                Ok(n) => {
                    total_read += n;
                    self.pending.extend_from_slice(&self.read_buf[..n]);
                    let mut consumed = 0usize;
                    for i in 0..self.pending.len() {
                        if self.pending[i] == b'\n' {
                            if let Ok(line) = std::str::from_utf8(&self.pending[consumed..i]) {
                                let trimmed = line.trim_end_matches('\r');
                                if !trimmed.is_empty() {
                                    on_line(trimmed);
                                }
                            }
                            consumed = i + 1;
                        }
                    }
                    if consumed > 0 {
                        self.pending.drain(..consumed);
                    } else if self.pending.len() > MAX_PENDING_BYTES {
                        self.pending.clear();
                    }
                }
                Err(e) if e.kind() == io::ErrorKind::WouldBlock => break,
                Err(e) if e.kind() == io::ErrorKind::Interrupted => continue,
                Err(_) => return false,
            }
        }
        true
    }
}

impl Drop for TraceInstance {
    fn drop(&mut self) {
        let _ = fs::write(self.dir.join("tracing_on"), "0");
        let _ = fs::write(self.dir.join("events/enable"), "0");
        self.pipe.take();
        let _ = fs::remove_dir(&self.dir);
    }
}

struct TidWindow {
    last_ts_ns: u64,
    timestamps: VecDeque<u64>,
    tick_deltas: Vec<f32>,
    tick_count: u32,
    last_seen: Instant,
}

impl TidWindow {
    fn new(now: Instant) -> Self {
        Self {
            last_ts_ns: 0,
            timestamps: VecDeque::with_capacity(160),
            tick_deltas: Vec::with_capacity(96),
            tick_count: 0,
            last_seen: now,
        }
    }
}

struct FrameState {
    package: String,
    pkg_prefix: String,
    primary_pid: i32,
    tid_to_tgid: HashMap<u32, i32>,
    tgid_match: HashMap<i32, bool>,
    tid_windows: HashMap<u32, TidWindow>,
    raw_out: Vec<f32>,
    seen_frames: bool,
    warmup_ticks: u32,
    last_frame_at: Option<Instant>,
}

impl FrameState {
    fn new(package: &str, pid: i32) -> Self {
        let mut state = Self {
            package: package.to_string(),
            pkg_prefix: format!("{}:", package),
            primary_pid: pid.max(0),
            tid_to_tgid: HashMap::with_capacity(64),
            tgid_match: HashMap::with_capacity(32),
            tid_windows: HashMap::with_capacity(8),
            raw_out: Vec::with_capacity(96),
            seen_frames: false,
            warmup_ticks: 0,
            last_frame_at: None,
        };
        if state.primary_pid > 0 {
            state.seed_pid(state.primary_pid);
        }
        state
    }

    fn update_pid(&mut self, pid: i32) {
        if pid > 0 && pid != self.primary_pid {
            self.primary_pid = pid;
            self.seed_pid(pid);
        }
    }

    fn seed_pid(&mut self, pid: i32) {
        self.tgid_match.insert(pid, true);
        let task_dir = format!("/proc/{}/task", pid);
        if let Ok(entries) = fs::read_dir(&task_dir) {
            for entry in entries.flatten() {
                if let Ok(tid) = entry.file_name().to_string_lossy().parse::<u32>() {
                    self.tid_to_tgid.insert(tid, pid);
                }
            }
        }
    }

    fn matches_target(&mut self, tid: u32) -> bool {
        let tgid = if let Some(&cached) = self.tid_to_tgid.get(&tid) {
            cached
        } else {
            let Some(resolved) = read_tgid(tid) else {
                return false;
            };
            if self.tid_to_tgid.len() >= MAX_CACHE_ENTRIES {
                self.tid_to_tgid.clear();
            }
            self.tid_to_tgid.insert(tid, resolved);
            resolved
        };

        if let Some(&matched) = self.tgid_match.get(&tgid) {
            return matched;
        }

        let matched = if self.primary_pid > 0 && tgid == self.primary_pid {
            true
        } else {
            read_cmdline_matches(tgid, &self.package, &self.pkg_prefix)
        };

        if self.tgid_match.len() >= MAX_CACHE_ENTRIES {
            self.tgid_match.clear();
        }
        self.tgid_match.insert(tgid, matched);
        matched
    }

    fn on_line(&mut self, line: &str, sf_pid: i32, now: Instant) {
        let Some(ev) = parse_binder_line(line, sf_pid) else {
            return;
        };
        if !self.matches_target(ev.tid) {
            return;
        }

        let w = self
            .tid_windows
            .entry(ev.tid)
            .or_insert_with(|| TidWindow::new(now));
        if w.last_ts_ns > 0 {
            if ev.ts_ns <= w.last_ts_ns {
                return;
            }
            let delta_ns = ev.ts_ns - w.last_ts_ns;
            if delta_ns < MIN_FRAME_GAP_NS {
                return;
            }
            let ft_ms = delta_ns as f32 / 1_000_000.0;
            if ft_ms <= MAX_RAW_FRAMETIME_MS {
                w.tick_deltas.push(ft_ms);
            }
        }

        w.last_ts_ns = ev.ts_ns;
        w.timestamps.push_back(ev.ts_ns);
        let cutoff = ev.ts_ns.saturating_sub(WINDOW_NS);
        while w.timestamps.len() > MAX_WINDOW_SAMPLES
            || w.timestamps.front().is_some_and(|&ts| ts < cutoff)
        {
            if w.timestamps.len() <= 2 {
                break;
            }
            w.timestamps.pop_front();
        }
        w.tick_count = w.tick_count.saturating_add(1);
        w.last_seen = now;
    }
}

struct TraceFsSession {
    instance: TraceInstance,
    state: FrameState,
}

impl TraceFsSession {
    fn poll_tick(&mut self) -> PollOutcome {
        let now = Instant::now();
        self.state.raw_out.clear();
        for w in self.state.tid_windows.values_mut() {
            w.tick_deltas.clear();
            w.tick_count = 0;
        }

        let sf_pid = self.instance.sf_pid;
        let state = &mut self.state;
        if !self
            .instance
            .drain(|line| state.on_line(line, sf_pid, now))
        {
            return PollOutcome::Failed;
        }

        self.state
            .tid_windows
            .retain(|_, w| now.duration_since(w.last_seen) <= STALE_TID_TTL);

        let best_tid = self
            .state
            .tid_windows
            .iter()
            .filter(|(_, w)| w.tick_count > 0)
            .max_by_key(|(_, w)| (w.timestamps.len(), w.tick_count))
            .map(|(&tid, _)| tid);

        if let Some(tid) = best_tid {
            self.state.seen_frames = true;
            self.state.warmup_ticks = 0;
            self.state.last_frame_at = Some(now);

            if let Some(w) = self.state.tid_windows.get(&tid) {
                self.state.raw_out.extend_from_slice(&w.tick_deltas);
                if w.timestamps.len() >= 2 {
                    let first = w.timestamps.front().copied().unwrap_or(0);
                    let last = w.timestamps.back().copied().unwrap_or(0);
                    let span_ns = last.saturating_sub(first);
                    if span_ns >= MIN_FRAME_GAP_NS {
                        let fps = (((w.timestamps.len() - 1) as f64 * 1_000_000_000.0)
                            / span_ns as f64) as f32;
                        let fps = fps.clamp(0.0, MAX_FPS);
                        let ft_ms = if fps > 0.0 { 1000.0 / fps } else { 0.0 };
                        return PollOutcome::Reading(fps, ft_ms);
                    }
                }
            }
            return PollOutcome::Warming;
        }

        if !Path::new(&format!("/proc/{}", sf_pid)).exists() {
            return PollOutcome::Failed;
        }

        if !self.state.seen_frames {
            self.state.warmup_ticks = self.state.warmup_ticks.saturating_add(1);
            if self.state.warmup_ticks <= MAX_WARMUP_TICKS {
                return PollOutcome::Warming;
            }
            return PollOutcome::Failed;
        }

        if self
            .state
            .last_frame_at
            .is_some_and(|at| now.duration_since(at) < IDLE_GRACE)
        {
            PollOutcome::Warming
        } else {
            PollOutcome::Reading(0.0, 0.0)
        }
    }
}

pub struct TraceFsTracker {
    caps: Option<TraceCaps>,
    probed: bool,
    session: Option<TraceFsSession>,
}

impl TraceFsTracker {
    pub fn new() -> Self {
        Self {
            caps: None,
            probed: false,
            session: None,
        }
    }

    pub fn reset(&mut self) {
        self.session = None;
    }

    fn ensure_caps(&mut self) -> Option<TraceCaps> {
        if !self.probed {
            self.probed = true;
            self.caps = detect_tracefs_caps();
        }
        self.caps.clone()
    }

    pub fn sample(&mut self, package: &str, pid: i32) -> TraceFsSample<'_> {
        let needs_init = match self.session.as_ref() {
            Some(s) => s.state.package != package,
            None => true,
        };

        if needs_init {
            self.session = None;
            let Some(caps) = self.ensure_caps() else {
                return TraceFsSample::Failed;
            };
            let Some(sf_pid) = find_surfaceflinger_pid() else {
                return TraceFsSample::Failed;
            };
            let Some(instance) = TraceInstance::open(&caps, sf_pid) else {
                return TraceFsSample::Failed;
            };
            self.session = Some(TraceFsSession {
                instance,
                state: FrameState::new(package, pid),
            });
            return TraceFsSample::Warming;
        }

        if let Some(session) = self.session.as_mut() {
            session.state.update_pid(pid);
        }

        let outcome = match self.session.as_mut() {
            Some(session) => session.poll_tick(),
            None => return TraceFsSample::Failed,
        };

        match outcome {
            PollOutcome::Reading(fps, frametime_ms) => {
                let raw = self
                    .session
                    .as_ref()
                    .map(|s| s.state.raw_out.as_slice())
                    .unwrap_or(&[]);
                TraceFsSample::Reading {
                    fps,
                    frametime_ms,
                    raw_frametimes: raw,
                }
            }
            PollOutcome::Warming => TraceFsSample::Warming,
            PollOutcome::Failed => {
                self.session = None;
                TraceFsSample::Failed
            }
        }
    }
}

fn detect_tracefs_caps() -> Option<TraceCaps> {
    for candidate in ["/sys/kernel/tracing", "/sys/kernel/debug/tracing"] {
        let root = Path::new(candidate);
        if !root.join("instances").is_dir() {
            continue;
        }
        let fmt_path = root.join(EVENT_REL_PATH).join("format");
        let Ok(fmt) = fs::read_to_string(&fmt_path) else {
            continue;
        };
        if !fmt.contains(" code;") || !fmt.contains(" flags;") {
            continue;
        }
        let proc_field = if fmt.contains(" to_proc;") {
            "to_proc"
        } else if fmt.contains(" dest_proc;") {
            "dest_proc"
        } else {
            continue;
        };
        return Some(TraceCaps {
            root: root.to_path_buf(),
            proc_field,
            has_reply: fmt.contains(" reply;"),
        });
    }
    None
}

fn find_surfaceflinger_pid() -> Option<i32> {
    let entries = fs::read_dir("/proc").ok()?;
    for entry in entries.flatten() {
        let Ok(pid) = entry.file_name().to_string_lossy().parse::<i32>() else {
            continue;
        };
        if let Ok(comm) = fs::read_to_string(format!("/proc/{}/comm", pid)) {
            if comm.trim() == "surfaceflinger" {
                return Some(pid);
            }
        }
    }
    None
}

fn read_tgid(tid: u32) -> Option<i32> {
    let status = fs::read_to_string(format!("/proc/{}/status", tid)).ok()?;
    for line in status.lines() {
        if let Some(rest) = line.strip_prefix("Tgid:") {
            return rest.trim().parse::<i32>().ok();
        }
    }
    None
}

fn read_cmdline_matches(tgid: i32, package: &str, pkg_prefix: &str) -> bool {
    let Ok(raw) = fs::read(format!("/proc/{}/cmdline", tgid)) else {
        return false;
    };
    let end = raw.iter().position(|&b| b == 0).unwrap_or(raw.len());
    let Ok(cmd) = std::str::from_utf8(&raw[..end]) else {
        return false;
    };
    let cmd = cmd.trim();
    cmd == package || cmd.starts_with(pkg_prefix)
}

fn parse_u64_num(tok: &str) -> Option<u64> {
    let tok = tok.trim();
    if let Some(hex) = tok.strip_prefix("0x").or_else(|| tok.strip_prefix("0X")) {
        u64::from_str_radix(hex, 16).ok()
    } else {
        tok.parse::<u64>().ok()
    }
}

fn parse_ts_ns(tok: &str) -> Option<u64> {
    let (sec, frac) = tok.split_once('.').unwrap_or((tok, ""));
    let sec = sec.parse::<u64>().ok()?;
    let mut ns = 0u64;
    let mut digits = 0u32;
    for b in frac.bytes().take(9) {
        if !b.is_ascii_digit() {
            return None;
        }
        ns = ns * 10 + u64::from(b - b'0');
        digits += 1;
    }
    while digits < 9 {
        ns *= 10;
        digits += 1;
    }
    sec.checked_mul(1_000_000_000)?.checked_add(ns)
}

fn parse_binder_line(line: &str, sf_pid: i32) -> Option<ParsedEvent> {
    if line.starts_with('#') {
        return None;
    }
    let open = line.find(" [")?;
    let (_, tid_str) = line[..open].trim().rsplit_once('-')?;
    let tid = tid_str.trim().parse::<u32>().ok()?;
    let (_, rest) = line[open + 2..].split_once(']')?;
    let (pre, after) = rest.split_once(": ")?;
    let ts_ns = parse_ts_ns(pre.split_whitespace().last()?)?;
    let (event, body) = after.split_once(':')?;
    if event.trim() != "binder_transaction" {
        return None;
    }

    let mut code = None;
    let mut flags = None;
    let mut reply = None;
    let mut dest_proc = None;

    for token in body.split_whitespace() {
        let Some((k, v)) = token.split_once('=') else {
            continue;
        };
        match k {
            "code" => code = parse_u64_num(v),
            "flags" => flags = parse_u64_num(v),
            "reply" => reply = parse_u64_num(v),
            "dest_proc" | "to_proc" => dest_proc = parse_u64_num(v),
            _ => {}
        }
    }

    if code != Some(FRAME_CODE) {
        return None;
    }
    if reply.unwrap_or(0) != 0 {
        return None;
    }
    if flags.unwrap_or(0) & 1 == 0 {
        return None;
    }
    if let Some(dp) = dest_proc {
        if dp != sf_pid as u64 {
            return None;
        }
    }

    Some(ParsedEvent { tid, ts_ns })
}

#[cfg(test)]
mod tests {
    use super::{parse_binder_line, parse_ts_ns, parse_u64_num};

    #[test]
    fn parses_real_frame_transaction() {
        let line = "    RenderThread-21312   [000] ..... 48779.089053: binder_transaction: transaction=16400539 dest_node=2308 dest_proc=1213 dest_thread=0 reply=0 flags=0x11 code=0x8";
        let ev = parse_binder_line(line, 1213).unwrap();
        assert_eq!(ev.tid, 21312);
        assert_eq!(ev.ts_ns, 48_779_089_053_000);
    }

    #[test]
    fn parses_thread_with_hyphen() {
        let line = "      Thread-13-1540   [001] .n... 48779.149962: binder_transaction: transaction=16400617 dest_node=2308 dest_proc=1213 dest_thread=0 reply=0 flags=0x11 code=0x8";
        let ev = parse_binder_line(line, 1213).unwrap();
        assert_eq!(ev.tid, 1540);
    }

    #[test]
    fn rejects_sync_or_non_frame_transactions() {
        let sync_line = " InsetsAnimation-1670 [000] ..... 10.001000: binder_transaction: transaction=1 dest_node=2 dest_proc=1213 dest_thread=0 reply=0 flags=0x10 code=0x8";
        let vsync_line = "      com.termux-21297 [001] ..... 10.002000: binder_transaction: transaction=2 dest_node=2 dest_proc=1213 dest_thread=0 reply=0 flags=0x11 code=0x3";
        let reply_line = "    RenderThread-21312 [000] ..... 10.003000: binder_transaction: transaction=3 dest_node=2 dest_proc=1213 dest_thread=0 reply=1 flags=0x11 code=0x8";
        assert!(parse_binder_line(sync_line, 1213).is_none());
        assert!(parse_binder_line(vsync_line, 1213).is_none());
        assert!(parse_binder_line(reply_line, 1213).is_none());
        assert_eq!(parse_u64_num("0x11"), Some(17));
        assert_eq!(parse_ts_ns("12.345678"), Some(12_345_678_000));
    }
}

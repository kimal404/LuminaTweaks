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

#![allow(dead_code)]

#[macro_use]
mod core;
mod binder;
mod fas;
mod tweaks;

use binder::client as binder_client;
use core::detector::{
    get_app_config, get_focused_package, is_app_enabled, is_auto_dnd_enabled,
    is_background_grace_enabled, is_lite_mode_active, is_low_power_active, is_master_enabled,
};
use core::ipc::{FasCommand, IpcServer, ProfileOverrideRequest, SharedState};
use core::{capability, detector, notify, perf, watcher};
use std::collections::hash_map::DefaultHasher;
use std::fs::{File, OpenOptions};
use std::hash::{Hash, Hasher};
use std::os::raw::{c_int, c_uint, c_void};
use std::os::unix::fs::PermissionsExt;
use std::os::unix::io::AsRawFd;
use std::sync::atomic::{AtomicBool, AtomicI32, Ordering};
use std::sync::Arc;
use std::thread;
use std::time::{Duration, Instant, SystemTime, UNIX_EPOCH};
use tweaks::texture::TextureController;
use tweaks::utility::UtilityController;
use tweaks::{benchmark, display, engine, fps, renderer, sched, soc, thermal};

static SHUTDOWN: AtomicBool = AtomicBool::new(false);
static WAKE_FD: AtomicI32 = AtomicI32::new(-1);

#[repr(C)]
struct PollFd {
    fd: c_int,
    events: i16,
    revents: i16,
}

const POLLIN: i16 = 0x0001;

extern "C" {
    fn signal(signum: i32, handler: extern "C" fn(i32)) -> usize;
    fn flock(fd: i32, operation: i32) -> i32;
    #[link_name = "poll"]
    fn sys_poll(fds: *mut PollFd, nfds: c_uint, timeout: c_int) -> c_int;
    #[link_name = "write"]
    fn sys_write(fd: c_int, buf: *const c_void, count: usize) -> isize;
}

const SIGINT: i32 = 2;
const SIGTERM: i32 = 15;
const LOCK_EX: i32 = 2;
const LOCK_NB: i32 = 4;

const RUNTIME_DIR: &str = "/data/adb/.config/lumina";
const PID_FILE_PATH: &str = "/data/adb/.config/lumina/luminad.pid";
const HEARTBEAT_FILE_PATH: &str = "/data/adb/.config/lumina/luminad.alive";
const LEGACY_PID_FILE_PATH: &str = "/data/local/tmp/lumina.pid";
const LEGACY_HEARTBEAT_FILE_PATH: &str = "/data/local/tmp/lumina.alive";
const PROFILE_FILE_PATH: &str = "/data/adb/.config/lumina/current_profile";
const LEGACY_PROFILE_FILE_PATH: &str = "/data/local/tmp/lumina.profile";
const HEARTBEAT_INTERVAL: Duration = Duration::from_secs(5);
const CONFIG_FALLBACK_INTERVAL: Duration = Duration::from_secs(2);
const SCREEN_OFF_RELEASE_GRACE: Duration = Duration::from_secs(10);
const BACKGROUND_GRACE_DURATION: Duration = Duration::from_secs(30);

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
enum BackgroundDecision {
    Keep,
    ReleaseTaskRemoved,
    ReleaseGraceExpired,
}

fn evaluate_background_leave(
    grace_enabled: bool,
    elapsed_since_left: Option<Duration>,
    task_present: bool,
) -> BackgroundDecision {
    if !task_present {
        return BackgroundDecision::ReleaseTaskRemoved;
    }
    if grace_enabled {
        if let Some(elapsed) = elapsed_since_left {
            if elapsed >= BACKGROUND_GRACE_DURATION {
                return BackgroundDecision::ReleaseGraceExpired;
            }
        }
    }
    BackgroundDecision::Keep
}

const FOCUS_VERIFY_INTERVAL: Duration = Duration::from_secs(3);
const CGROUP_SCAN_INTERVAL: Duration = Duration::from_secs(2);
const TASK_CHECK_INTERVAL: Duration = Duration::from_secs(2);
const RELOAD_DEBOUNCE: Duration = Duration::from_millis(250);
const PERF_LOCK_REASSERT_INTERVAL: Duration = Duration::from_secs(3);
const LITE_LOCK_REASSERT_INTERVAL: Duration = Duration::from_secs(1);
const LEGACY_PROFILE_STATE_PATH: &str = "/data/adb/.config/lumina/profile.conf";

extern "C" fn handle_signal(_: i32) {
    SHUTDOWN.store(true, Ordering::Relaxed);
    let fd = WAKE_FD.load(Ordering::Relaxed);
    if fd >= 0 {
        let val: u64 = 1;
        unsafe {
            let _ = sys_write(
                fd,
                &val as *const u64 as *const c_void,
                std::mem::size_of::<u64>(),
            );
        }
    }
}

fn acquire_instance_lock() -> Option<File> {
    let _ = std::fs::create_dir_all(RUNTIME_DIR);
    for lock_path in [
        "/data/adb/.config/lumina/luminad.lock",
        "/data/local/tmp/luminad.lock",
    ] {
        if let Ok(file) = OpenOptions::new()
            .create(true)
            .read(true)
            .write(true)
            .open(lock_path)
        {
            let rc = unsafe { flock(file.as_raw_fd(), LOCK_EX | LOCK_NB) };
            if rc == 0 {
                return Some(file);
            }
            return None;
        }
    }
    None
}

#[derive(Debug, PartialEq, Eq, Clone, Copy)]
pub enum Profile {
    Eco,
    Balance,
    Performance,
    Fas,
}

impl Profile {
    pub fn as_str(&self) -> &'static str {
        match self {
            Profile::Eco => "Eco",
            Profile::Balance => "Balanced",
            Profile::Performance => "Performance",
            Profile::Fas => "Frame Aware Scheduling",
        }
    }

    pub fn display_name(&self, lite: bool) -> &'static str {
        match (self, lite) {
            (Profile::Balance, true) => "Balance Lite",
            (Profile::Performance, true) => "Performance Lite",
            _ => self.as_str(),
        }
    }

    pub fn from_name(name: &str) -> Option<Profile> {
        match name.trim().to_ascii_lowercase().as_str() {
            "eco" | "powersave" | "power save" | "hemat daya" => Some(Profile::Eco),
            "balanced" | "balance" | "seimbang" | "balance lite" | "balance_lite"
            | "balance-lite" | "balanced lite" | "balanced_lite" | "balanced-lite" => {
                Some(Profile::Balance)
            }
            "performance" | "performa" | "performance lite" | "performance_lite"
            | "performance-lite" => Some(Profile::Performance),
            "fas" | "frame aware scheduling" | "frame_aware_scheduling"
            | "frame-aware-scheduling" => Some(Profile::Fas),
            _ => None,
        }
    }
}

fn apply_profile(profile: Profile, lite: bool) {
    match profile {
        Profile::Eco => engine::eco_profile(),
        Profile::Balance => engine::balance_profile(lite),
        Profile::Performance => engine::performance_profile(lite),
        Profile::Fas => engine::fas_profile(),
    }
    capability::log_summary("profile");
}

fn config_hash() -> u64 {
    let mut hasher = DefaultHasher::new();
    for path in [
        "/data/adb/.config/lumina/config.json",
        "/data/adb/modules/luminatweaks/config.json",
        "/data/adb/modules/lumina_tweaks/config.json",
        "/data/adb/.config/lumina/app_config.json",
        "/data/adb/modules/luminatweaks/app_config.json",
        "/data/adb/modules/lumina_tweaks/app_config.json",
        "/data/adb/.config/lumina/gamelist.json",
        "/data/adb/.config/lumina/master.conf",
        "/data/adb/.config/lumina/lite_mode.conf",
        "/data/adb/.config/lumina/benchmark_auto",
    ] {
        if let Ok(content) = std::fs::read(path) {
            content.hash(&mut hasher);
        }
    }
    hasher.finish()
}

fn kernel_release() -> String {
    std::fs::read_to_string("/proc/sys/kernel/osrelease")
        .map(|value| value.trim().to_string())
        .unwrap_or_else(|_| "unknown".to_string())
}

fn set_system_profile_prop(name: &str) {
    let _ = write_runtime_file(PROFILE_FILE_PATH, name);
    let _ = write_runtime_file(LEGACY_PROFILE_FILE_PATH, name);
    let _ = core::sysprop::set("sys.lumina.profile", name);
}

fn set_profile_override_prop(name: &str) {
    let _ = core::sysprop::set("sys.lumina.profile_override", name);
}

fn decode_profile_override(name: &str) -> Option<(Profile, bool)> {
    match name.trim().to_ascii_lowercase().as_str() {
        "eco" => Some((Profile::Eco, false)),
        "balanced" => Some((Profile::Balance, false)),
        "balance_lite" | "balanced_lite" => Some((Profile::Balance, true)),
        "performance" => Some((Profile::Performance, false)),
        "performance_lite" => Some((Profile::Performance, true)),
        _ => None,
    }
}

fn set_dnd(binder: &mut binder_client::BinderClient, mode: &str) {
    if !binder.set_dnd(mode) {
        engine::set_dnd_mode(mode);
    }
}

fn send_toast_with_fallback(binder: &mut binder_client::BinderClient, text: &str) {
    if !detector::is_toast_enabled() {
        return;
    }
    if !binder.show_toast(text) {
        notify::notify_toast(text);
    }
}

fn dispatch_profile_feedback(
    binder: &mut binder_client::BinderClient,
    profile: Profile,
    lite: bool,
    game_pkg: Option<&str>,
    toast_override: Option<&str>,
) {
    let display = profile.display_name(lite);
    notify::notify_profile(display, game_pkg);

    if !detector::is_toast_enabled() {
        return;
    }

    if let Some(custom) = toast_override {
        send_toast_with_fallback(binder, custom);
        return;
    }

    if let Some(pkg) = game_pkg {
        notify::notify_game_toast(pkg);
        return;
    }

    let message = match (profile, lite) {
        (Profile::Performance, false) => "Applying Performance",
        (Profile::Performance, true) => "Applying Performance Lite",
        (Profile::Balance, true) => "Applying Balance Lite",
        (Profile::Balance, false) => "Applying Balanced",
        (Profile::Eco, _) => "Applying Eco Mode",
        (Profile::Fas, _) => "Applying Frame Aware Scheduling",
    };
    send_toast_with_fallback(binder, message);
}

fn write_runtime_file(path: &str, value: &str) -> bool {
    if let Some(parent) = std::path::Path::new(path).parent() {
        if std::fs::create_dir_all(parent).is_err() {
            return false;
        }
    }
    let temp_path = format!("{}.tmp", path);
    if std::fs::write(&temp_path, value).is_err() {
        let _ = std::fs::remove_file(&temp_path);
        return false;
    }
    let _ = std::fs::set_permissions(&temp_path, std::fs::Permissions::from_mode(0o644));
    match std::fs::rename(&temp_path, path) {
        Ok(()) => true,
        Err(_) => {
            let _ = std::fs::remove_file(&temp_path);
            false
        }
    }
}

fn publish_pid() {
    let pid = format!("{}\n", std::process::id());
    if !write_runtime_file(PID_FILE_PATH, &pid) {
        log!("[WARN] PID file unavailable; manager may not detect daemon");
    }
    let _ = write_runtime_file(LEGACY_PID_FILE_PATH, &pid);
}

fn publish_heartbeat() {
    let timestamp = SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map(|duration| duration.as_millis())
        .unwrap_or(0)
        .to_string();
    let _ = write_runtime_file(HEARTBEAT_FILE_PATH, &timestamp);
    let _ = write_runtime_file(LEGACY_HEARTBEAT_FILE_PATH, &timestamp);
    let _ = core::sysprop::set("sys.lumina.alive", &timestamp);
}

fn cleanup_runtime_files() {
    for path in [
        PID_FILE_PATH,
        HEARTBEAT_FILE_PATH,
        LEGACY_PID_FILE_PATH,
        LEGACY_HEARTBEAT_FILE_PATH,
        PROFILE_FILE_PATH,
        LEGACY_PROFILE_FILE_PATH,
        "/data/adb/.config/lumina/fps.txt",
        "/data/local/tmp/lumina.fps",
        "/data/data/com.luminatweaks/files/lumina.fps",
    ] {
        let _ = std::fs::remove_file(path);
        let _ = std::fs::remove_file(format!("{}.tmp", path));
    }
}

fn publish_selinux_status() {
    let status = match std::fs::read_to_string("/sys/fs/selinux/enforce") {
        Ok(value) => match value.trim() {
            "1" => "Enforcing",
            "0" => "Permissive",
            _ => "Unknown",
        },
        Err(_) => "Disabled",
    };
    let _ = core::sysprop::set("sys.lumina.selinux", status);
}

struct ProfileOverride {
    profile: Profile,
    lite: bool,
    target_pkg: Option<String>,
}

struct EngineRuntime {
    current_profile: Option<Profile>,
    current_lite: bool,
    profile_override: Option<ProfileOverride>,
    active_target_pkg: Option<String>,
    last_notified_target: Option<String>,
    active_target_pid: i32,
    target_game_pid: i32,
    current_applied_rr: Option<i32>,
    current_applied_renderer: String,
    last_config_hash: Option<u64>,
    left_foreground_at: Option<Instant>,
    screen_off_at: Option<Instant>,
    dnd_override: bool,
    prev_zen_mode: String,
    last_config_poll: Instant,
    low_power: bool,
    shared_state: Arc<SharedState>,
}

impl EngineRuntime {
    fn new(shared_state: Arc<SharedState>) -> Self {
        let init_lite = is_master_enabled() && is_lite_mode_active();
        set_system_profile_prop(Profile::Balance.display_name(init_lite));
        set_profile_override_prop("Auto");
        TextureController::ensure_setup();

        Self {
            current_profile: None,
            current_lite: false,
            profile_override: None,
            active_target_pkg: None,
            last_notified_target: None,
            active_target_pid: 0,
            target_game_pid: 0,
            current_applied_rr: display::get_saved_mode_id(),
            current_applied_renderer: renderer::get_saved_renderer(),
            last_config_hash: Some(config_hash()),
            left_foreground_at: None,
            screen_off_at: None,
            dnd_override: false,
            prev_zen_mode: "0".to_string(),
            last_config_poll: Instant::now(),
            low_power: is_low_power_active(),
            shared_state,
        }
    }

    fn update_shared_state(&self, profile: Profile, lite: bool, target_pkg: Option<&str>) {
        if let Ok(mut p) = self.shared_state.current_profile.lock() {
            *p = profile.display_name(lite).to_string();
        }
        if let Ok(mut pkg) = self.shared_state.active_package.lock() {
            *pkg = target_pkg.map(|s| s.to_string());
        }
    }

    fn apply_profile_override(
        &mut self,
        profile: Profile,
        lite: bool,
        trigger: &str,
        binder: &mut binder_client::BinderClient,
    ) {
        let target_pkg = self.active_target_pkg.clone();
        let already_applied = matches!(
            self.profile_override.as_ref(),
            Some(current)
                if current.profile == profile
                    && current.lite == lite
                    && current.target_pkg == target_pkg
        ) && self.current_profile == Some(profile)
            && self.current_lite == lite;

        self.profile_override = Some(ProfileOverride {
            profile,
            lite,
            target_pkg,
        });
        set_profile_override_prop(profile.display_name(lite));

        if already_applied {
            return;
        }

        let had_profile = self.current_profile.is_some();
        apply_profile(profile, lite);
        self.current_profile = Some(profile);
        self.current_lite = lite;
        self.last_notified_target = self.active_target_pkg.clone();
        engine::sync_game_boost(
            self.active_target_pkg.as_deref(),
            self.target_game_pid.max(self.active_target_pid),
            profile == Profile::Performance && !lite,
        );
        set_system_profile_prop(profile.display_name(lite));
        self.update_shared_state(profile, lite, self.active_target_pkg.as_deref());
        if had_profile {
            let message = match (profile, lite) {
                (Profile::Performance, false) => "Applying Performance",
                (Profile::Performance, true) => "Applying Performance Lite",
                (Profile::Balance, true) => "Applying Balance Lite",
                (Profile::Balance, false) => "Applying Balanced",
                (Profile::Eco, _) => "Applying Eco Mode",
                (Profile::Fas, _) => "Applying Frame Aware Scheduling",
            };
            dispatch_profile_feedback(
                binder,
                profile,
                lite,
                self.active_target_pkg.as_deref(),
                Some(message),
            );
        }
        log!(
            "[PROFILE] Deck override -> {} [{}]",
            profile.display_name(lite),
            trigger
        );
    }

    fn clear_profile_override(&mut self, trigger: &str) -> bool {
        if self.profile_override.take().is_none() {
            return false;
        }
        set_profile_override_prop("Auto");
        log!("[PROFILE] Deck override cleared [{}]", trigger);
        true
    }

    fn sync_profile_override_target(&mut self) -> bool {
        let active_pkg = self.active_target_pkg.clone();
        let Some(override_state) = self.profile_override.as_ref() else {
            return false;
        };

        override_state.target_pkg != active_pkg
    }

    fn apply_target(
        &mut self,
        target_pkg: Option<&str>,
        binder: &mut binder_client::BinderClient,
        update_profile: bool,
    ) {
        let is_global_lite = is_lite_mode_active();
        let target_cfg = target_pkg.and_then(get_app_config);

        let desired_dnd = match target_cfg.as_ref() {
            Some(cfg) => match cfg.dnd.as_str() {
                "on" => true,
                "off" => false,
                _ => target_pkg.is_some() && is_auto_dnd_enabled(),
            },
            None => target_pkg.is_some() && is_auto_dnd_enabled(),
        };

        if desired_dnd && !self.dnd_override {
            self.prev_zen_mode = engine::get_zen_mode();
            set_dnd(binder, "priority");
            self.dnd_override = true;
            log!("[SYSTEM] DND ON (prev zen_mode={})", self.prev_zen_mode);
        } else if !desired_dnd && self.dnd_override {
            let restore = engine::zen_to_dnd_arg(&self.prev_zen_mode);
            set_dnd(binder, restore);
            self.dnd_override = false;
            log!("[SYSTEM] DND restored -> {}", restore);
        }

        if update_profile {
            let target_profile = if target_cfg.is_some() {
                Profile::Performance
            } else if self.low_power {
                Profile::Eco
            } else {
                Profile::Balance
            };
            let target_lite = if target_profile == Profile::Eco {
                false
            } else {
                match target_cfg.as_ref() {
                    Some(cfg) => match cfg.lite_mode.as_str() {
                        "on" => true,
                        "off" => false,
                        _ => is_global_lite,
                    },
                    None => is_global_lite,
                }
            };

            let had_profile = self.current_profile.is_some();
            let is_profile_changing =
                self.current_profile != Some(target_profile) || self.current_lite != target_lite;
            let target_changed = self.last_notified_target.as_deref() != target_pkg;

            if is_profile_changing {
                apply_profile(target_profile, target_lite);
                set_system_profile_prop(target_profile.display_name(target_lite));
                match target_profile {
                    Profile::Eco => {
                        log!("[POWER] ECO \u{2794} CPU powersave");
                    }
                    Profile::Balance => {
                        log!(
                            "[RESET]  {} ({}) \u{2794} BALANCED{} [Trigger: Inactive]",
                            target_pkg.unwrap_or("system"),
                            self.active_target_pid,
                            if target_lite { " LITE" } else { "" }
                        );
                    }
                    Profile::Performance => {
                        log!(
                            "[BOOST]  {} ({}) \u{2794} PERFORMANCE{} [Static Peak]",
                            target_pkg.unwrap_or("system"),
                            self.active_target_pid,
                            if target_lite { " LITE" } else { "" }
                        );
                    }
                    Profile::Fas => {
                        log!(
                            "[FAS]    {} ({}) \u{2794} FRAME AWARE SCHEDULING [Locked]",
                            target_pkg.unwrap_or("system"),
                            self.active_target_pid
                        );
                    }
                }
                self.current_profile = Some(target_profile);
                self.current_lite = target_lite;
                self.last_notified_target = target_pkg.map(|s| s.to_string());
                self.update_shared_state(target_profile, target_lite, target_pkg);
                if had_profile {
                    dispatch_profile_feedback(
                        binder,
                        target_profile,
                        target_lite,
                        target_pkg,
                        None,
                    );
                } else {
                    notify::notify_profile(target_profile.display_name(target_lite), target_pkg);
                }
            } else if target_changed && had_profile {
                self.last_notified_target = target_pkg.map(|s| s.to_string());
                self.update_shared_state(target_profile, target_lite, target_pkg);
                dispatch_profile_feedback(binder, target_profile, target_lite, target_pkg, None);
            }
        }

        let perf_boost_active =
            self.current_profile == Some(Profile::Performance) && !self.current_lite;
        engine::sync_game_boost(
            target_pkg,
            self.target_game_pid.max(self.active_target_pid),
            perf_boost_active,
        );

        let global_rr = display::get_saved_mode_id();
        let desired_rr = if let Some(ref cfg) = target_cfg {
            if cfg.refresh_rate != "default" && !cfg.refresh_rate.is_empty() {
                display::resolve_mode_id(&cfg.refresh_rate).or(global_rr)
            } else {
                global_rr
            }
        } else {
            global_rr
        };

        if desired_rr != self.current_applied_rr {
            if let Some(id) = desired_rr {
                display::apply_refresh_rate_id(id);
                log!("[DISPLAY] Refresh rate applied: Mode ID {}", id);
            } else {
                display::apply_refresh_rate_id(-1);
                log!("[DISPLAY] Refresh rate reset to system default");
            }
            self.current_applied_rr = desired_rr;
        }

        let desired_renderer = renderer::get_saved_renderer();

        if desired_renderer != self.current_applied_renderer {
            renderer::setrender(&desired_renderer);
            log!("[RENDERER] Graphics backend applied: {}", desired_renderer);
            self.current_applied_renderer = desired_renderer;
        }
    }

    fn reset_to_balance(&mut self, binder: &mut binder_client::BinderClient) {
        self.reset_to_balance_with_lite("Inactive", false, binder);
    }

    fn reset_to_balance_triggered(
        &mut self,
        trigger: &str,
        binder: &mut binder_client::BinderClient,
    ) {
        let lite = is_master_enabled() && is_lite_mode_active();
        self.reset_to_balance_with_lite(trigger, lite, binder);
    }

    fn reset_to_balance_with_lite(
        &mut self,
        trigger: &str,
        lite: bool,
        binder: &mut binder_client::BinderClient,
    ) {
        self.clear_profile_override(trigger);

        if self.dnd_override {
            let restore = engine::zen_to_dnd_arg(&self.prev_zen_mode);
            set_dnd(binder, restore);
            self.dnd_override = false;
            log!("[SYSTEM] DND restored -> {}", restore);
        }

        let had_profile = self.current_profile.is_some();
        let had_game = self.active_target_pkg.is_some();
        let display = Profile::Balance.display_name(lite);
        if self.current_profile != Some(Profile::Balance) || self.current_lite != lite || had_game {
            engine::balance_profile(lite);
            set_system_profile_prop(display);
            if had_profile {
                let toast_override = if had_game {
                    Some(if lite {
                        "Game closed, restored Balance Lite"
                    } else {
                        "Game closed, restored Balanced"
                    })
                } else {
                    None
                };
                dispatch_profile_feedback(
                    binder,
                    Profile::Balance,
                    lite,
                    None,
                    toast_override,
                );
            }
            log!(
                "[RESET]  {} ({}) \u{2794} BALANCED{} [Trigger: {}]",
                self.active_target_pkg.as_deref().unwrap_or("system"),
                self.active_target_pid,
                if lite { " LITE" } else { "" },
                trigger
            );
            capability::log_summary("reset");
        }

        self.current_profile = Some(Profile::Balance);
        self.current_lite = lite;
        self.left_foreground_at = None;
        self.screen_off_at = None;
        self.active_target_pkg = None;
        self.last_notified_target = None;
        self.active_target_pid = 0;
        self.target_game_pid = 0;
        self.update_shared_state(Profile::Balance, lite, None);

        let global_rr = display::get_saved_mode_id();
        if global_rr != self.current_applied_rr {
            if let Some(id) = global_rr {
                display::apply_refresh_rate_id(id);
            } else {
                display::apply_refresh_rate_id(-1);
            }
            self.current_applied_rr = global_rr;
        }

        let global_renderer = renderer::get_saved_renderer();
        if global_renderer != self.current_applied_renderer {
            renderer::setrender(&global_renderer);
            self.current_applied_renderer = global_renderer;
        }
    }
}

fn isolate_process_cpuset() {
    let pid = std::process::id();
    let payload = format!("{}\n", pid);
    for path in [
        "/dev/cpuset/background/cgroup.procs",
        "/sys/fs/cgroup/background/cgroup.procs",
        "/sys/fs/cgroup/cpuset/background/cgroup.procs",
        "/dev/cpuset/background/tasks",
    ] {
        if std::path::Path::new(path).exists() && std::fs::write(path, payload.as_bytes()).is_ok() {
            log!("[SYSTEM] Isolated luminad (pid={}) -> {}", pid, path);
            return;
        }
    }
}

fn main() {
    if std::env::args_os().any(|arg| arg == "--restore-all") {
        engine::unlock_cpu_limits();
        tweaks::state::restore_all();
        engine::restore_boot_profile();
        capability::log_summary("restore_boot");
        return;
    }
    if std::env::args_os().any(|arg| arg == "--restore-boot") {
        engine::restore_boot_profile();
        capability::log_summary("restore_boot");
        return;
    }

    let _instance_lock = match acquire_instance_lock() {
        Some(lock) => lock,
        None => {
            log!("[SYSTEM] Another luminad instance is already active, exiting");
            return;
        }
    };

    unsafe {
        signal(SIGINT, handle_signal);
        signal(SIGTERM, handle_signal);
    }

    publish_pid();
    publish_heartbeat();
    publish_selinux_status();
    notify::notify_startup_init();

    log!(
        "[SYSTEM] Online | v{} build {} | Kernel {} | Binder Socket pending",
        env!("CARGO_PKG_VERSION"),
        option_env!("LUMINA_BUILD_ID").unwrap_or("dev"),
        kernel_release()
    );
    sched::tune_daemon();
    isolate_process_cpuset();
    display::init_display_subsystem();
    renderer::init_renderer_subsystem();
    tweaks::state::restore_all();
    engine::init_baseline_governor();
    engine::sync_global_tweaks();
    engine::apply_boot_profile();

    let _ = std::fs::remove_file(LEGACY_PROFILE_STATE_PATH);
    let boot_lite = is_master_enabled() && is_lite_mode_active();
    engine::balance_profile(boot_lite);
    let boot_display = Profile::Balance.display_name(boot_lite);
    set_system_profile_prop(boot_display);
    log!(
        "[PROFILE] Boot reset -> auto/{} (legacy manual state cleared)",
        boot_display
    );
    capability::log_summary("boot");
    soc::vendor();

    let shared_state = Arc::new(SharedState::new());
    WAKE_FD.store(shared_state.wake_fd().unwrap_or(-1), Ordering::Relaxed);
    IpcServer::start(Arc::clone(&shared_state));

    let mut utility_ctrl = UtilityController::new();

    log!("[DAEMON] Subsystems online, entering main event loop");
    capability::probe_all();
    let mut runtime = EngineRuntime::new(Arc::clone(&shared_state));
    let mut binder_client = binder_client::BinderClient::new();
    let _ = binder_client.poll(Duration::from_millis(200));
    if binder_client.is_push() {
        log!("[SYSTEM] Binder Socket Linked | Event stream active");
    } else if binder_client.ping() {
        log!("[SYSTEM] Binder Socket Linked | Legacy protocol");
    } else {
        log!("[SYSTEM] Binder Socket Unavailable | cgroup fallback");
    }
    notify::notify_startup_ready(std::process::id());

    let mut config_watcher = watcher::ConfigWatcher::new();
    let mut last_pkg_for_texture: Option<String> = None;
    let mut last_battery_target: Option<String> = None;
    let mut fallback_blocked_until = Instant::now();
    let mut last_screen_state: Option<bool> = None;
    let mut fps_monitor = fps::FpsMonitor::new();
    let mut fas_engine = fas::engine::FasEngine::load_system();
    shared_state.update_fas_snapshot(fas_engine.ipc_snapshot());
    let mut last_fas_log_key: Option<(fas::types::FasStatus, Option<String>, Option<String>, u64)> =
        None;
    let mut last_heartbeat = Instant::now();
    let mut last_focus_verify = Instant::now() - FOCUS_VERIFY_INTERVAL;
    let mut last_verified_pkg: Option<String> = None;
    let mut stale_binder_focus: Option<Option<String>> = None;
    let mut last_perf_lock = Instant::now();
    let mut last_lite_lock = Instant::now();
    let mut last_cgroup_scan = Instant::now() - CGROUP_SCAN_INTERVAL;
    let mut last_task_check = Instant::now() - TASK_CHECK_INTERVAL;
    let mut pending_files_changed = false;
    let mut pending_utility_changed = false;
    let mut reload_pending_at: Option<Instant> = None;
    let mut reload_force = false;

    loop {
        if SHUTDOWN.load(Ordering::Relaxed) {
            log!("[SYSTEM] Shutdown signal | Restoring baseline");
            fas_engine.shutdown();
            runtime.reset_to_balance(&mut binder_client);
            engine::restore_balance();
            engine::flush_framework_cmds();
            utility_ctrl.restore();
            TextureController::restore();
            fps_monitor.stop();
            core::ipc::cleanup_socket();
            capability::flush(true);
            cleanup_runtime_files();
            break;
        }

        if last_heartbeat.elapsed() >= HEARTBEAT_INTERVAL {
            publish_heartbeat();
            capability::flush_if_due();
            last_heartbeat = Instant::now();
        }

        if let Some(request) = shared_state.take_profile_override_request() {
            match request {
                ProfileOverrideRequest::Set(name) => {
                    if let Some((profile, lite)) = decode_profile_override(&name) {
                        fas_engine.release_control();
                        runtime.apply_profile_override(
                            profile,
                            lite,
                            "Game Deck",
                            &mut binder_client,
                        );
                    } else {
                        log!("[PROFILE] Ignored invalid deck override: {}", name);
                    }
                }
                ProfileOverrideRequest::Clear => {
                    runtime.clear_profile_override("Game Deck");
                }
            }
        }

        let pending_bench_req = shared_state.take_bench_request();

        let (fas_cmds, fas_seq) = shared_state.take_fas_requests_with_seq();
        if !fas_cmds.is_empty() {
            for cmd in fas_cmds {
                match cmd {
                    FasCommand::SetMode(mode) => {
                        log!("[FAS] Scheduler mode -> {}", mode.as_str());
                        if mode == fas::types::SchedulerMode::Fas {
                            let fg_would_attach = fas_engine.config().risk_accepted
                                && runtime.profile_override.is_none()
                                && runtime
                                    .active_target_pkg
                                    .as_deref()
                                    .map(|pkg| {
                                        let mut tmp_cfg = fas_engine.config().clone();
                                        tmp_cfg.mode = fas::types::SchedulerMode::Fas;
                                        fas::types::should_attach_uprobe(pkg, &tmp_cfg)
                                            == fas::types::AttachDecision::Attach
                                    })
                                    .unwrap_or(false);
                            if fg_would_attach
                                && (runtime.current_profile == Some(Profile::Performance)
                                    || runtime.current_lite)
                            {
                                fas_engine.reset_sysfs_state();
                                engine::unlock_cpu_limits();
                                runtime.current_profile = Some(Profile::Balance);
                                runtime.current_lite = false;
                            }
                        } else if runtime.profile_override.is_none() {
                            runtime.current_profile = None;
                        }
                        fas_engine.switch_mode(mode);
                    }
                    FasCommand::SetConsent(accepted) => {
                        log!("[FAS] Risk consent -> {}", accepted);
                        fas_engine.set_risk_accepted(accepted);
                    }
                    FasCommand::SetOverride(pkg, ov) => {
                        fas_engine.set_override(pkg, ov);
                    }
                    FasCommand::SetWhitelist(pkg, enabled) => {
                        fas_engine.set_whitelist(&pkg, enabled);
                    }
                    FasCommand::SetBlacklist(pkg, blocked) => {
                        fas_engine.set_blacklist(&pkg, blocked);
                    }
                    FasCommand::SetTuning(tuning) => {
                        log!(
                            "[FAS] Tuning updated (temp={:?}, margin={:?}, poll={:?}ms, ceil={:?}, fallback={:?})",
                            tuning.core_temp_thresh_mc,
                            tuning.default_margin_fps,
                            tuning.poll_interval_ms,
                            tuning.default_cpu_ceil,
                            tuning.fallback_target_fps
                        );
                        fas_engine.set_tuning(tuning);
                    }
                }
            }
            shared_state.update_fas_snapshot(fas_engine.ipc_snapshot());
            shared_state.mark_fas_applied(fas_seq);
        }

        let loop_started = Instant::now();
        let screen_awake = binder_client
            .screen_state()
            .unwrap_or_else(UtilityController::is_screen_on);
        if last_screen_state != Some(screen_awake) {
            if screen_awake {
                display::reapply_saved_mode();
                if runtime.current_lite
                    && matches!(
                        runtime.current_profile,
                        Some(Profile::Balance | Profile::Performance)
                    )
                {
                    engine::enforce_lite_lock();
                    last_lite_lock = Instant::now();
                }
                match display::saved_mode_hz() {
                    Some(hz) => log!("[POWER]  Screen ON ({}Hz) \u{2794} Workers resumed", hz),
                    None => log!("[POWER]  Screen ON \u{2794} Workers resumed"),
                }
            } else {
                log!("[POWER]  Screen OFF \u{2794} Background workers paused");
                fps_monitor.observe(None, false, 0, "Balanced", 0);
            }
            last_screen_state = Some(screen_awake);
        }
        runtime.low_power = binder_client
            .power_save_state()
            .unwrap_or_else(is_low_power_active);

        let reload_requested = shared_state.reload_flag.swap(false, Ordering::Relaxed);
        let (polled_files, polled_utility) = config_watcher.poll_events();
        let files_changed = std::mem::take(&mut pending_files_changed) || polled_files;
        let utility_changed = std::mem::take(&mut pending_utility_changed) || polled_utility;
        if utility_changed {
            utility_ctrl.mark_dirty();
        }
        if reload_requested || files_changed {
            reload_pending_at = Some(Instant::now() + RELOAD_DEBOUNCE);
            reload_force |= reload_requested;
        }

        let reload_due = reload_pending_at
            .map(|deadline| Instant::now() >= deadline)
            .unwrap_or(false);

        if reload_due {
            reload_pending_at = None;
            runtime.last_config_poll = Instant::now();
            let hash = config_hash();
            let hash_changed = runtime.last_config_hash != Some(hash);
            if hash_changed {
                runtime.last_config_hash = Some(hash);
                log!("[SYSTEM] Config reload applied");
                detector::invalidate_config_cache();
                renderer::invalidate_cache();
                engine::sync_global_tweaks();
                benchmark::reload_auto_config();
            } else if reload_force {
                detector::invalidate_config_cache();
                renderer::invalidate_cache();
                benchmark::reload_auto_config();
            }
            reload_force = false;
        } else if reload_pending_at.is_none()
            && !config_watcher.is_watching_config()
            && runtime.last_config_poll.elapsed() >= CONFIG_FALLBACK_INTERVAL
        {
            runtime.last_config_poll = Instant::now();
            utility_ctrl.mark_dirty();
            let hash = config_hash();
            if runtime.last_config_hash != Some(hash) {
                runtime.last_config_hash = Some(hash);
                log!("[SYSTEM] Config reload applied");
                detector::invalidate_config_cache();
                renderer::invalidate_cache();
                engine::sync_global_tweaks();
            }
        }

        let focus_now = binder_client.active_focus().cloned();
        let active_pid = focus_now.as_ref().map(|focus| focus.pid).unwrap_or(0);
        let active_pkg = runtime.active_target_pkg.clone();
        let mut suppress_fallback = false;

        while let Some(died) = binder_client.take_died() {
            let Some(ref pkg) = active_pkg else {
                continue;
            };
            let died_is_target_pid =
                runtime.target_game_pid > 0 && runtime.target_game_pid == died.pid;
            let died_is_active_pid = active_pid > 0 && active_pid == died.pid;
            let died_matches_pkg = died
                .package
                .as_deref()
                .map(detector::sanitize_pkg_name)
                == Some(pkg.as_str());
            let main_proc_gone = detector::find_main_pid_for_pkg(pkg).is_none();

            let matches_target = died_matches_pkg
                || died_is_target_pid
                || died_is_active_pid
                || (died.package.is_none() && main_proc_gone);
            if !matches_target {
                continue;
            }

            let target_alive = runtime.target_game_pid > 0
                && detector::process_exists(runtime.target_game_pid)
                && detector::pid_matches_package(runtime.target_game_pid, pkg);
            let task_gone = !detector::package_has_task_fresh(pkg);
            let confirmed_dead = task_gone
                || (!target_alive
                    && (died_is_target_pid
                        || died_is_active_pid
                        || died.pid <= 0
                        || main_proc_gone));

            if confirmed_dead {
                let trigger = if task_gone {
                    format!("Task removed | uid {}", died.uid)
                } else {
                    format!("Died 0ms | uid {}", died.uid)
                };
                runtime.reset_to_balance_triggered(&trigger, &mut binder_client);
                fps_monitor.observe(None, false, 0, "Balanced", 0);
                TextureController::sync_config(None);
                last_pkg_for_texture = None;
                let dead_focus = binder_client
                    .focused_package()
                    .map(|p| detector::sanitize_pkg_name(&p).to_string())
                    .filter(|p| !p.is_empty());
                stale_binder_focus = Some(dead_focus);
                last_verified_pkg = None;
                suppress_fallback = true;
                break;
            }
        }

        if suppress_fallback {
            fallback_blocked_until = Instant::now() + Duration::from_millis(1500);
        }
        if Instant::now() < fallback_blocked_until {
            suppress_fallback = true;
        }

        let binder_push = binder_client.is_push();
        let raw_binder_focus = binder_client
            .focused_package()
            .map(|package| detector::sanitize_pkg_name(&package).to_string())
            .filter(|package| !package.is_empty());

        if let Some(ref stale) = stale_binder_focus {
            if *stale != raw_binder_focus {
                stale_binder_focus = None;
            }
        }

        let mut focused = if screen_awake {
            if suppress_fallback {
                None
            } else if stale_binder_focus.is_some() {
                last_verified_pkg.clone()
            } else {
                match raw_binder_focus.clone() {
                    Some(package) if is_app_enabled(&package) => {
                        if runtime.active_target_pkg.as_deref() != Some(package.as_str()) {
                            let (pid, uid) = focus_now
                                .as_ref()
                                .map(|focus| (focus.pid, focus.uid))
                                .unwrap_or((0, 0));
                            log!("[SYSTEM] APP_FOCUS {} (pid={}, uid={})", package, pid, uid);
                        }
                        Some(package)
                    }
                    Some(package) if binder_push => {
                        if !suppress_fallback
                            && runtime.active_target_pkg.is_none()
                            && last_cgroup_scan.elapsed() >= CGROUP_SCAN_INTERVAL
                        {
                            last_cgroup_scan = Instant::now();
                            if let Some(cg_game) = detector::find_enabled_app_in_top_cgroup() {
                                let confirmed = detector::get_top_resumed_package_cached()
                                    .map(|top| detector::sanitize_pkg_name(&top) == cg_game.as_str())
                                    .unwrap_or(false);
                                if confirmed {
                                    log!("[SYSTEM] CGROUP_FOCUS {} (binder={})", cg_game, package);
                                    stale_binder_focus = Some(raw_binder_focus.clone());
                                    last_verified_pkg = Some(cg_game.clone());
                                    Some(cg_game)
                                } else {
                                    Some(package)
                                }
                            } else {
                                Some(package)
                            }
                        } else {
                            Some(package)
                        }
                    }
                    None if binder_push => {
                        if !suppress_fallback
                            && last_cgroup_scan.elapsed() >= CGROUP_SCAN_INTERVAL
                        {
                            last_cgroup_scan = Instant::now();
                            if let Some(cg_game) = detector::find_enabled_app_in_top_cgroup() {
                                let confirmed = detector::get_top_resumed_package_cached()
                                    .map(|top| detector::sanitize_pkg_name(&top) == cg_game.as_str())
                                    .unwrap_or(false);
                                if confirmed {
                                    if runtime.active_target_pkg.as_deref() != Some(cg_game.as_str()) {
                                        log!("[SYSTEM] CGROUP_FOCUS {} (binder=-)", cg_game);
                                    }
                                    stale_binder_focus = Some(None);
                                    last_verified_pkg = Some(cg_game.clone());
                                    Some(cg_game)
                                } else {
                                    None
                                }
                            } else {
                                None
                            }
                        } else {
                            None
                        }
                    }
                    Some(_) | None if suppress_fallback => None,
                    Some(_) | None => get_focused_package(),
                }
            }
        } else {
            None
        };

        focused = focused
            .map(|package| detector::sanitize_pkg_name(&package).to_string())
            .filter(|package| !package.is_empty());

        let need_focus_verify = screen_awake
            && !suppress_fallback
            && (stale_binder_focus.is_some()
                || runtime.active_target_pkg.is_some()
                || if binder_push {
                    !focused.as_deref().map(is_app_enabled).unwrap_or(false)
                } else {
                    focused.as_deref() != runtime.active_target_pkg.as_deref()
                        || runtime.active_target_pkg.is_none()
                });

        if need_focus_verify && last_focus_verify.elapsed() >= FOCUS_VERIFY_INTERVAL {
            last_focus_verify = Instant::now();
            if let Some(top) = detector::get_top_resumed_package_cached() {
                let top = detector::sanitize_pkg_name(&top).to_string();
                if !top.is_empty() {
                    if binder_push {
                        if raw_binder_focus.as_deref() == Some(top.as_str()) {
                            stale_binder_focus = None;
                        } else if is_app_enabled(&top)
                            || runtime.active_target_pkg.is_some()
                            || stale_binder_focus.is_some()
                        {
                            stale_binder_focus = Some(raw_binder_focus.clone());
                        }
                    }
                    if focused.as_deref() != Some(top.as_str()) {
                        if last_verified_pkg.as_deref() != Some(top.as_str()) {
                            log!("[SYSTEM] Focus verify -> {}", top);
                        }
                        focused = Some(top.clone());
                    }
                    last_verified_pkg = Some(top);
                }
            } else if stale_binder_focus.is_some() {
                last_verified_pkg = None;
                focused = None;
            }
        }

        let active_pid = if focused.as_deref() == raw_binder_focus.as_deref() {
            active_pid
        } else {
            0
        };

        let current_target = if is_master_enabled() {
            let newly_focused_target = focused.as_deref().filter(|pkg| {
                is_app_enabled(pkg)
                    && ((active_pid > 0 && detector::pid_matches_package(active_pid, pkg))
                        || detector::find_main_pid_for_pkg(pkg).is_some())
            });

            let target = if let Some(pkg) = newly_focused_target {
                let pkg_str = pkg.to_string();
                runtime.left_foreground_at = None;
                runtime.screen_off_at = None;
                let resolved_pid = if active_pid > 0 && detector::pid_matches_package(active_pid, &pkg_str) {
                    active_pid
                } else {
                    detector::find_main_pid_for_pkg(&pkg_str).unwrap_or(0)
                };
                if resolved_pid > 0 {
                    runtime.active_target_pid = resolved_pid;
                    runtime.target_game_pid = resolved_pid;
                }
                runtime.active_target_pkg = Some(pkg_str.clone());
                Some(pkg_str)
            } else if let Some(ref saved_pkg) = runtime.active_target_pkg {
                let verified_pid = if runtime.target_game_pid > 0
                    && detector::pid_matches_package(runtime.target_game_pid, saved_pkg)
                {
                    Some(runtime.target_game_pid)
                } else {
                    detector::find_main_pid_for_pkg(saved_pkg)
                };

                if !screen_awake {
                    if runtime.screen_off_at.is_none() {
                        runtime.screen_off_at = Some(Instant::now());
                    }
                    let expired = runtime
                        .screen_off_at
                        .map(|since| since.elapsed() >= SCREEN_OFF_RELEASE_GRACE)
                        .unwrap_or(true);
                    if expired || verified_pid.is_none() {
                        log!("[SYSTEM] Screen off grace expired -> {} BALANCED", saved_pkg);
                        runtime.active_target_pkg = None;
                        runtime.active_target_pid = 0;
                        runtime.target_game_pid = 0;
                        runtime.left_foreground_at = None;
                        runtime.screen_off_at = None;
                        None
                    } else {
                        Some(saved_pkg.clone())
                    }
                } else {
                    runtime.screen_off_at = None;
                    if !is_app_enabled(saved_pkg) {
                        runtime.active_target_pkg = None;
                        runtime.active_target_pid = 0;
                        runtime.target_game_pid = 0;
                        runtime.left_foreground_at = None;
                        None
                    } else if verified_pid.is_none() {
                        log!("[SYSTEM] Process {} gone -> BALANCED", saved_pkg);
                        runtime.active_target_pkg = None;
                        runtime.active_target_pid = 0;
                        runtime.target_game_pid = 0;
                        runtime.left_foreground_at = None;
                        None
                    } else {
                        let pid = verified_pid.unwrap();
                        runtime.target_game_pid = pid;
                        let is_transient = focused
                            .as_deref()
                            .map(detector::is_transient_overlay)
                            .unwrap_or(false);

                        if is_transient {
                            if last_task_check.elapsed() >= TASK_CHECK_INTERVAL {
                                last_task_check = Instant::now();
                                if !detector::package_has_task(saved_pkg) {
                                    log!("[SYSTEM] Task removed -> {} BALANCED", saved_pkg);
                                    runtime.active_target_pkg = None;
                                    runtime.active_target_pid = 0;
                                    runtime.target_game_pid = 0;
                                    runtime.left_foreground_at = None;
                                    None
                                } else {
                                    Some(saved_pkg.clone())
                                }
                            } else {
                                Some(saved_pkg.clone())
                            }
                        } else {
                            let grace_enabled = is_background_grace_enabled();
                            let just_left;
                            let elapsed_since_left;
                            if grace_enabled {
                                just_left = runtime.left_foreground_at.is_none();
                                let since = *runtime.left_foreground_at.get_or_insert_with(Instant::now);
                                if just_left {
                                    log!(
                                        "[SYSTEM] Left foreground ({}) -> {} grace {}s",
                                        focused.as_deref().unwrap_or("-"),
                                        saved_pkg,
                                        BACKGROUND_GRACE_DURATION.as_secs()
                                    );
                                }
                                elapsed_since_left = Some(since.elapsed());
                            } else {
                                just_left = runtime.left_foreground_at.is_some();
                                if just_left {
                                    runtime.left_foreground_at = None;
                                }
                                elapsed_since_left = None;
                            }

                            let task_present = if just_left
                                || last_task_check.elapsed() >= TASK_CHECK_INTERVAL
                            {
                                last_task_check = Instant::now();
                                detector::package_has_task(saved_pkg)
                            } else {
                                true
                            };

                            match evaluate_background_leave(
                                grace_enabled,
                                elapsed_since_left,
                                task_present,
                            ) {
                                BackgroundDecision::ReleaseTaskRemoved => {
                                    log!("[SYSTEM] Task removed -> {} BALANCED", saved_pkg);
                                    runtime.active_target_pkg = None;
                                    runtime.active_target_pid = 0;
                                    runtime.target_game_pid = 0;
                                    runtime.left_foreground_at = None;
                                    None
                                }
                                BackgroundDecision::ReleaseGraceExpired => {
                                    log!(
                                        "[SYSTEM] Background grace {}s expired -> {} BALANCED",
                                        BACKGROUND_GRACE_DURATION.as_secs(),
                                        saved_pkg
                                    );
                                    runtime.active_target_pkg = None;
                                    runtime.active_target_pid = 0;
                                    runtime.target_game_pid = 0;
                                    runtime.left_foreground_at = None;
                                    None
                                }
                                BackgroundDecision::Keep => Some(saved_pkg.clone()),
                            }
                        }
                    }
                }
            } else {
                runtime.screen_off_at = None;
                runtime.left_foreground_at = None;
                None
            };

            if target != last_pkg_for_texture {
                if let Some(ref pkg) = target {
                    TextureController::apply_foreground(pkg);
                    if TextureController::is_angle_active_for(pkg) {
                        TextureController::verify_runtime_driver(pkg);
                    }
                } else {
                    TextureController::sync_config(None);
                }
                last_pkg_for_texture = target.clone();
            }

            if runtime.sync_profile_override_target() {
                runtime.clear_profile_override("Target changed");
            }
            let focused_is_blacklisted = focused
                .as_deref()
                .map(|pkg| fas_engine.config().blacklist.contains(pkg.trim()))
                .unwrap_or(false);
            let fas_blacklisted_fg = fas_engine.config().mode == fas::types::SchedulerMode::Fas
                && fas_engine.config().risk_accepted
                && focused_is_blacklisted;
            let override_active = runtime.profile_override.is_some();
            let fas_controls_fg = !override_active
                && !focused_is_blacklisted
                && target
                    .as_deref()
                    .or(focused.as_deref())
                    .map(|pkg| {
                        fas::types::should_attach_uprobe(pkg, fas_engine.config())
                            == fas::types::AttachDecision::Attach
                    })
                    .unwrap_or(false);
            if fas_controls_fg {
                let fas_pkg = target.as_deref().or(focused.as_deref());
                let fas_pkg_changed = runtime.last_notified_target.as_deref() != fas_pkg;
                if runtime.current_profile != Some(Profile::Fas)
                    || runtime.current_lite
                    || fas_pkg_changed
                {
                    let had_profile = runtime.current_profile.is_some();
                    if runtime.current_profile != Some(Profile::Fas) || runtime.current_lite {
                        fas_engine.reset_sysfs_state();
                        engine::fas_profile();
                        runtime.current_profile = Some(Profile::Fas);
                        runtime.current_lite = false;
                        set_system_profile_prop(Profile::Fas.display_name(false));
                        log!(
                            "[FAS]    {} ({}) \u{2794} FRAME AWARE SCHEDULING [Locked]",
                            fas_pkg.unwrap_or("system"),
                            runtime.target_game_pid.max(runtime.active_target_pid)
                        );
                    }
                    runtime.last_notified_target = fas_pkg.map(|s| s.to_string());
                    runtime.update_shared_state(Profile::Fas, false, fas_pkg);
                    if had_profile {
                        dispatch_profile_feedback(
                            &mut binder_client,
                            Profile::Fas,
                            false,
                            fas_pkg,
                            Some("Applying Frame Aware Scheduling"),
                        );
                    } else {
                        notify::notify_profile(Profile::Fas.display_name(false), fas_pkg);
                    }
                }
            }
            let effective_apply_target = if fas_blacklisted_fg {
                None
            } else {
                target.as_deref()
            };
            runtime.apply_target(
                effective_apply_target,
                &mut binder_client,
                !override_active && !fas_controls_fg,
            );
            target
        } else {
            runtime.reset_to_balance(&mut binder_client);
            TextureController::restore();
            last_pkg_for_texture = None;
            None
        };

        if current_target != last_battery_target {
            last_battery_target = current_target.clone();
            utility_ctrl.mark_dirty();
        }
        utility_ctrl.tick(screen_awake, current_target.as_deref());

        let focused_is_blacklisted = focused
            .as_deref()
            .map(|pkg| fas_engine.config().blacklist.contains(pkg.trim()))
            .unwrap_or(false);
        let focused_is_fas_attachable = focused
            .as_deref()
            .map(|pkg| {
                fas::types::should_attach_uprobe(pkg, fas_engine.config())
                    == fas::types::AttachDecision::Attach
            })
            .unwrap_or(false);
        let fas_raw_fg = if screen_awake
            && is_master_enabled()
            && runtime.profile_override.is_none()
        {
            if focused_is_blacklisted || focused_is_fas_attachable {
                focused.clone()
            } else {
                current_target.clone().or_else(|| focused.clone())
            }
        } else {
            None
        };
        let fas_whitelisted_fg = fas_raw_fg
            .as_deref()
            .filter(|pkg| {
                fas::types::should_attach_uprobe(pkg, fas_engine.config())
                    == fas::types::AttachDecision::Attach
            })
            .map(str::to_string);

        let preview_active = screen_awake && shared_state.fps_preview_active();
        let bench_active =
            screen_awake && (core::ipc::bench_is_recording() || pending_bench_req.is_some());
        let fps_package = if preview_active || bench_active {
            current_target
                .clone()
                .or_else(|| fas_whitelisted_fg.clone())
                .or_else(|| focused.clone())
        } else if screen_awake {
            current_target.clone().or_else(|| fas_whitelisted_fg.clone())
        } else {
            None
        };
        let fps_game_active = screen_awake && (current_target.is_some() || fas_whitelisted_fg.is_some());
        let fps_pid = if fps_game_active {
            fps_package
                .as_deref()
                .map(|pkg| {
                    if runtime.target_game_pid > 0
                        && detector::pid_matches_package(runtime.target_game_pid, pkg)
                    {
                        runtime.target_game_pid
                    } else {
                        detector::find_main_pid_for_pkg(pkg)
                            .or_else(|| detector::find_pid_for_pkg(pkg))
                            .unwrap_or(0)
                    }
                })
                .unwrap_or(0)
        } else {
            0
        };

        let fas_now_ms = SystemTime::now()
            .duration_since(UNIX_EPOCH)
            .map(|d| d.as_millis() as u64)
            .unwrap_or(0);
        let fas_pid = if let Some(ref pkg) = fas_raw_fg {
            if fps_package.as_deref() == Some(pkg.as_str()) && fps_pid > 0 {
                fps_pid
            } else if fas_whitelisted_fg.as_deref() == Some(pkg.as_str()) {
                detector::find_main_pid_for_pkg(pkg)
                    .or_else(|| detector::find_pid_for_pkg(pkg))
                    .unwrap_or(0)
            } else {
                0
            }
        } else {
            0
        };
        let fas_temp_mc = if fas_whitelisted_fg.is_some() {
            thermal::read_max_core_temp_mc()
        } else {
            None
        };
        let fas_fallback_fts = if fas_whitelisted_fg.is_some() {
            fps_monitor.take_fas_fallback_frametimes_ns()
        } else {
            Vec::new()
        };
        let fas_gpu_load_pct = if fas_whitelisted_fg.is_some() {
            fps::latest_gpu_load_pct()
        } else {
            None
        };
        let fas_diag = fas_engine.tick(&fas::engine::FasInput {
            now_ms: fas_now_ms,
            screen_awake: screen_awake && is_master_enabled(),
            freeform_visible: false,
            foreground_package: fas_raw_fg,
            foreground_pid: fas_pid,
            core_temp_mc: fas_temp_mc,
            gpu_load_pct: fas_gpu_load_pct,
            fallback_frametimes_ns: fas_fallback_fts,
        });
        if let Some(ref pkg) = fas_whitelisted_fg {
            let ebpf_fts = fas_engine.take_ebpf_frametimes_ms();
            if !ebpf_fts.is_empty() {
                fps::push_fas_ebpf_frames_ms(pkg, ebpf_fts);
            }
        }
        let fas_log_key = (
            fas_diag.status,
            fas_diag.active_package.clone(),
            fas_diag.note.clone(),
            fas_diag.attach_errors,
        );
        if last_fas_log_key.as_ref() != Some(&fas_log_key) {
            let pkg_str = fas_diag.active_package.as_deref().unwrap_or("-");
            let err_str = fas_diag.note.as_deref().unwrap_or("");
            match fas_diag.status {
                fas::types::FasStatus::KernelUnsupported => {
                    log!(
                        "[FAS] KernelUnsupported ({}) err#{} | {}",
                        pkg_str,
                        fas_diag.attach_errors,
                        err_str
                    );
                }
                fas::types::FasStatus::Blacklisted => {
                    log!("[FAS] Blacklisted ({}) | {}", pkg_str, err_str);
                }
                fas::types::FasStatus::ActiveEbpf | fas::types::FasStatus::ActiveFallback => {
                    log!(
                        "[FAS] {:?} ({}) fps={:?} cpu={:?} errs={}",
                        fas_diag.status,
                        pkg_str,
                        fas_diag.fps_backend,
                        fas_diag.cpu_backend,
                        fas_diag.attach_errors
                    );
                }
                fas::types::FasStatus::PausedFreeform | fas::types::FasStatus::PausedLoading => {
                    log!("[FAS] {:?} ({}) | {}", fas_diag.status, pkg_str, err_str);
                }
                fas::types::FasStatus::Disabled | fas::types::FasStatus::WaitingGame => {
                    if last_fas_log_key.is_some() {
                        if err_str.is_empty() {
                            log!("[FAS] {:?} ({})", fas_diag.status, pkg_str);
                        } else {
                            log!("[FAS] {:?} ({}) | {}", fas_diag.status, pkg_str, err_str);
                        }
                    }
                }
            }
            last_fas_log_key = Some(fas_log_key);
        }
        shared_state.update_fas_snapshot(fas_engine.ipc_snapshot());

        if screen_awake
            && !fas_engine.is_controlling_sysfs()
            && runtime.current_profile == Some(Profile::Performance)
            && !runtime.current_lite
            && last_perf_lock.elapsed() >= PERF_LOCK_REASSERT_INTERVAL
        {
            engine::enforce_performance_lock();
            last_perf_lock = Instant::now();
        } else if screen_awake
            && !fas_engine.is_controlling_sysfs()
            && runtime.current_lite
            && matches!(
                runtime.current_profile,
                Some(Profile::Balance | Profile::Performance)
            )
            && last_lite_lock.elapsed() >= LITE_LOCK_REASSERT_INTERVAL
        {
            engine::enforce_lite_lock();
            last_lite_lock = Instant::now();
        }

        let fps_profile = runtime
            .current_profile
            .map(|p| p.display_name(runtime.current_lite))
            .unwrap_or("Balanced");
        let fps_target_hz =
            if (fps_game_active && runtime.left_foreground_at.is_none())
                || preview_active
                || bench_active
            {
                display::active_refresh_rate_hz(runtime.current_applied_rr)
                    .map(|hz| hz as u32)
                    .unwrap_or(0)
            } else {
                0
            };
        fps_monitor.observe(
            fps_package.as_deref(),
            fps_game_active,
            fps_pid,
            fps_profile,
            fps_target_hz,
        );
        if let Some(bench_req) = pending_bench_req {
            fps_monitor.bench_command(bench_req);
        }
        perf::record(loop_started.elapsed());

        let now = Instant::now();
        let mut wait_timeout = HEARTBEAT_INTERVAL.saturating_sub(last_heartbeat.elapsed());

        if let Some(deadline) = reload_pending_at {
            wait_timeout = wait_timeout.min(deadline.saturating_duration_since(now));
        }
        if !config_watcher.is_watching_config() {
            wait_timeout = wait_timeout.min(
                CONFIG_FALLBACK_INTERVAL.saturating_sub(runtime.last_config_poll.elapsed()),
            );
        }
        if screen_awake
            && (fas_engine.is_controlling_sysfs()
                || fas_engine.is_ebpf_attached()
                || matches!(
                    fas_engine.diagnostics().status,
                    fas::types::FasStatus::ActiveEbpf | fas::types::FasStatus::ActiveFallback
                ))
        {
            let poll_ms = if fas_engine.is_controlling_sysfs() { 200 } else { 100 };
            wait_timeout = wait_timeout.min(Duration::from_millis(poll_ms));
            if let Some(pulse_rem) = fas_engine.next_pulse_wake_in(fas_now_ms) {
                wait_timeout = wait_timeout.min(pulse_rem);
            }
        } else if screen_awake
            && runtime.current_profile == Some(Profile::Performance)
            && !runtime.current_lite
        {
            wait_timeout = wait_timeout.min(
                PERF_LOCK_REASSERT_INTERVAL.saturating_sub(last_perf_lock.elapsed()),
            );
        } else if screen_awake
            && runtime.current_lite
            && matches!(
                runtime.current_profile,
                Some(Profile::Balance | Profile::Performance)
            )
        {
            wait_timeout = wait_timeout.min(
                LITE_LOCK_REASSERT_INTERVAL.saturating_sub(last_lite_lock.elapsed()),
            );
        }
        if let Some(cgroup_wait) = cgroup_scan_wait_timeout(
            screen_awake,
            is_master_enabled(),
            runtime.active_target_pkg.is_some(),
            binder_push,
            stale_binder_focus.is_some(),
            suppress_fallback,
            fallback_blocked_until.saturating_duration_since(now),
            last_cgroup_scan.elapsed(),
        ) {
            wait_timeout = wait_timeout.min(cgroup_wait);
        }
        if !screen_awake && runtime.active_target_pkg.is_some() {
            let rem = runtime
                .screen_off_at
                .map(|since| SCREEN_OFF_RELEASE_GRACE.saturating_sub(since.elapsed()))
                .unwrap_or(SCREEN_OFF_RELEASE_GRACE);
            wait_timeout = wait_timeout.min(rem);
        }
        if screen_awake && runtime.active_target_pkg.is_some() {
            if let Some(since) = runtime.left_foreground_at {
                let grace_rem = BACKGROUND_GRACE_DURATION.saturating_sub(since.elapsed());
                let task_rem = TASK_CHECK_INTERVAL.saturating_sub(last_task_check.elapsed());
                wait_timeout = wait_timeout.min(grace_rem).min(task_rem);
            } else if focused.as_deref() != runtime.active_target_pkg.as_deref()
                || focused
                    .as_deref()
                    .map(detector::is_transient_overlay)
                    .unwrap_or(false)
            {
                wait_timeout = wait_timeout.min(
                    TASK_CHECK_INTERVAL.saturating_sub(last_task_check.elapsed()),
                );
            }
        }
        if screen_awake && fas_whitelisted_fg.is_some() {
            let poll_ms = fas_engine.config().clamped_poll_interval_ms();
            wait_timeout = wait_timeout.min(Duration::from_millis(poll_ms));
        }
        if let Some(util_wait) = utility_ctrl.next_wake_in(screen_awake) {
            wait_timeout = wait_timeout.min(util_wait);
        }
        if need_focus_verify {
            wait_timeout = wait_timeout.min(
                FOCUS_VERIFY_INTERVAL.saturating_sub(last_focus_verify.elapsed()),
            );
        }
        if let Some(reconnect_wait) = binder_client.reconnect_wait() {
            wait_timeout = wait_timeout.min(reconnect_wait);
        }
        if !binder_client.is_push() {
            let fallback_sleep = Duration::from_millis(if current_target.is_some() {
                400
            } else {
                1200
            });
            wait_timeout = wait_timeout.min(fallback_sleep);
        }

        let immediate = SHUTDOWN.load(Ordering::Relaxed)
            || binder_client.has_pending_rx()
            || shared_state.has_pending_work()
            || pending_files_changed
            || pending_utility_changed;

        if !immediate {
            let poll_deadline = Instant::now() + wait_timeout;
            loop {
                let remaining = poll_deadline.saturating_duration_since(Instant::now());
                if remaining.is_zero() || SHUTDOWN.load(Ordering::Relaxed) {
                    break;
                }

                let mut fds = [
                    PollFd { fd: -1, events: POLLIN, revents: 0 },
                    PollFd { fd: -1, events: POLLIN, revents: 0 },
                    PollFd { fd: -1, events: POLLIN, revents: 0 },
                ];
                let mut nfds = 0usize;
                let mut binder_idx = None;
                let mut watcher_idx = None;
                let mut wake_idx = None;

                if let Some(fd) = binder_client.push_fd() {
                    binder_idx = Some(nfds);
                    fds[nfds].fd = fd;
                    nfds += 1;
                }
                if let Some(fd) = config_watcher.raw_fd() {
                    watcher_idx = Some(nfds);
                    fds[nfds].fd = fd;
                    nfds += 1;
                }
                if let Some(fd) = shared_state.wake_fd() {
                    wake_idx = Some(nfds);
                    fds[nfds].fd = fd;
                    nfds += 1;
                }

                let timeout_ms = remaining.as_millis().max(1).min(i32::MAX as u128) as c_int;
                if nfds == 0 {
                    if timeout_ms > 0 {
                        thread::sleep(remaining);
                    }
                    break;
                }

                let rc = unsafe { sys_poll(fds.as_mut_ptr(), nfds as c_uint, timeout_ms) };
                if rc <= 0 {
                    break;
                }

                let binder_ready = binder_idx.map(|i| fds[i].revents != 0).unwrap_or(false);
                let wake_ready = wake_idx.map(|i| fds[i].revents != 0).unwrap_or(false);
                let watcher_ready = watcher_idx.map(|i| fds[i].revents != 0).unwrap_or(false);

                if watcher_ready {
                    let (cfg_ch, util_ch) = config_watcher.poll_events();
                    pending_files_changed |= cfg_ch;
                    pending_utility_changed |= util_ch;
                }

                if binder_ready
                    || wake_ready
                    || pending_files_changed
                    || pending_utility_changed
                {
                    break;
                }
            }
        }

        shared_state.drain_wake();
        if !binder_client.is_connected() {
            let _ = binder_client.ensure_connected();
        }
        if binder_client.is_push() {
            let _ = binder_client.drain_push();
        } else if binder_client.is_connected() {
            let _ = binder_client.poll(Duration::from_millis(50));
        }
    }
}

#[allow(clippy::too_many_arguments)]
fn cgroup_scan_wait_timeout(
    screen_awake: bool,
    master_enabled: bool,
    has_active_target: bool,
    binder_push: bool,
    has_stale_binder_focus: bool,
    suppress_fallback: bool,
    unblock_in: Duration,
    cgroup_elapsed: Duration,
) -> Option<Duration> {
    if !screen_awake || !master_enabled || has_active_target || !binder_push || has_stale_binder_focus {
        return None;
    }
    if suppress_fallback {
        (!unblock_in.is_zero()).then_some(unblock_in)
    } else {
        Some(CGROUP_SCAN_INTERVAL.saturating_sub(cgroup_elapsed))
    }
}

#[cfg(test)]
mod profile_tests {
    use super::{
        cgroup_scan_wait_timeout, decode_profile_override, evaluate_background_leave,
        BackgroundDecision, Profile, BACKGROUND_GRACE_DURATION, CGROUP_SCAN_INTERVAL,
    };
    use std::time::Duration;

    #[test]
    fn grace_off_keeps_profile_while_task_present() {
        assert_eq!(
            evaluate_background_leave(false, None, true),
            BackgroundDecision::Keep
        );
        assert_eq!(
            evaluate_background_leave(false, Some(BACKGROUND_GRACE_DURATION), true),
            BackgroundDecision::Keep
        );
        assert_eq!(
            evaluate_background_leave(false, None, false),
            BackgroundDecision::ReleaseTaskRemoved
        );
    }

    #[test]
    fn grace_on_expires_after_30s_or_task_removal() {
        assert_eq!(
            evaluate_background_leave(
                true,
                Some(BACKGROUND_GRACE_DURATION - Duration::from_secs(1)),
                true
            ),
            BackgroundDecision::Keep
        );
        assert_eq!(
            evaluate_background_leave(true, Some(BACKGROUND_GRACE_DURATION), true),
            BackgroundDecision::ReleaseGraceExpired
        );
        assert_eq!(
            evaluate_background_leave(true, Some(Duration::from_secs(1)), false),
            BackgroundDecision::ReleaseTaskRemoved
        );
    }

    #[test]
    fn decodes_deck_profile_override() {
        assert_eq!(decode_profile_override("eco"), Some((Profile::Eco, false)));
        assert_eq!(
            decode_profile_override("balanced"),
            Some((Profile::Balance, false))
        );
        assert_eq!(
            decode_profile_override("balance_lite"),
            Some((Profile::Balance, true))
        );
        assert_eq!(
            decode_profile_override("performance"),
            Some((Profile::Performance, false))
        );
        assert_eq!(
            decode_profile_override("performance_lite"),
            Some((Profile::Performance, true))
        );
        assert_eq!(decode_profile_override("invalid"), None);
    }

    #[test]
    fn resolves_dynamic_profiles() {
        assert_eq!(
            Profile::from_name("Performance"),
            Some(Profile::Performance)
        );
        assert_eq!(
            Profile::from_name("performance"),
            Some(Profile::Performance)
        );
        assert_eq!(
            Profile::from_name("Performance Lite"),
            Some(Profile::Performance)
        );
        assert_eq!(Profile::from_name("Eco"), Some(Profile::Eco));
        assert_eq!(Profile::from_name("Balanced"), Some(Profile::Balance));
        assert_eq!(Profile::Performance.as_str(), "Performance");
        assert_eq!(Profile::Balance.display_name(true), "Balance Lite");
        assert_eq!(Profile::Performance.display_name(true), "Performance Lite");
    }

    #[test]
    fn idle_wait_does_not_busy_spin_while_stale_binder_focus_is_active() {
        // When stale_binder_focus is active after task removal, cgroup scan is skipped and
        // last_cgroup_scan stops advancing; wait_timeout must NOT clamp down to 0ms.
        assert_eq!(
            cgroup_scan_wait_timeout(
                true,
                true,
                false,
                true,
                true,
                false,
                Duration::ZERO,
                CGROUP_SCAN_INTERVAL + Duration::from_secs(60),
            ),
            None
        );

        // When binder focus is fresh and idle scan is eligible, CGROUP_SCAN_INTERVAL bounds wake.
        assert_eq!(
            cgroup_scan_wait_timeout(
                true,
                true,
                false,
                true,
                false,
                false,
                Duration::ZERO,
                Duration::from_millis(100),
            ),
            Some(CGROUP_SCAN_INTERVAL - Duration::from_millis(100))
        );
    }
}

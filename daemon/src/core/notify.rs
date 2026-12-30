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

use crate::core::detector;
use std::path::Path;
use std::process::Command;
use std::sync::{Condvar, Mutex, OnceLock};
use std::time::{Duration, Instant};

const RECEIVER_ACTION: &str = "com.luminatweaks.ACTION_NOTIFY";
const RECEIVER_COMPONENT: &str = "com.luminatweaks/.receiver.LuminaReceiver";

const NOTIF_ID_SYSTEM: i32 = 1001;
const NOTIF_ID_PROFILE: i32 = 1002;
const NOTIF_ID_THERMAL: i32 = 1003;
const NOTIF_ID_MODULE: i32 = 1004;
const NOTIF_ID_SUMMARY: i32 = 1005;

#[derive(Clone)]
struct BroadcastNotif {
    id: i32,
    notif_type: &'static str,
    title: String,
    text: String,
    target_pkg: Option<String>,
    timeout_ms: u64,
}

#[derive(Clone)]
struct BroadcastToast {
    text: String,
    mode: Option<&'static str>,
    target_pkg: Option<String>,
}

#[derive(Clone)]
struct SessionSummary {
    target_pkg: String,
    played_min: u32,
    battery_used: i32,
    peak_temp_x10: i32,
}

#[derive(Default)]
struct NotifyQueue {
    system: Option<BroadcastNotif>,
    profile: Option<BroadcastNotif>,
    thermal: Option<BroadcastNotif>,
    module: Option<BroadcastNotif>,
    summary: Option<SessionSummary>,
    toast: Option<BroadcastToast>,
    gamedeck: Option<bool>,
    welcome_at: Option<Instant>,
    grant_requested: bool,
}

struct NotifyHub {
    queue: Mutex<NotifyQueue>,
    cv: Condvar,
}

static HUB: OnceLock<NotifyHub> = OnceLock::new();

fn hub() -> &'static NotifyHub {
    HUB.get_or_init(|| {
        let instance = NotifyHub {
            queue: Mutex::new(NotifyQueue::default()),
            cv: Condvar::new(),
        };
        let _ = std::thread::Builder::new()
            .name("notify-worker".to_string())
            .spawn(worker_loop);
        instance
    })
}

fn worker_loop() {
    let hub = hub();
    loop {
        let (grant, system, profile, thermal, module, summary, toast, gamedeck) = {
            let mut guard = hub
                .queue
                .lock()
                .unwrap_or_else(|poisoned| poisoned.into_inner());

            loop {
                let now = Instant::now();
                if let Some(deadline) = guard.welcome_at {
                    if now >= deadline {
                        guard.welcome_at = None;
                        if detector::is_startup_notif_enabled() {
                            guard.system = Some(BroadcastNotif {
                                id: NOTIF_ID_SYSTEM,
                                notif_type: "startup",
                                title: "Systems Primed — Let's Roll!".to_string(),
                                text: "Lumina daemon is active — optimizing stability and performance."
                                    .to_string(),
                                target_pkg: None,
                                timeout_ms: 12_000,
                            });
                        }
                    }
                }

                let has_work = guard.grant_requested
                    || guard.system.is_some()
                    || guard.profile.is_some()
                    || guard.thermal.is_some()
                    || guard.module.is_some()
                    || guard.summary.is_some()
                    || guard.toast.is_some()
                    || guard.gamedeck.is_some();

                if has_work {
                    break;
                }

                if let Some(deadline) = guard.welcome_at {
                    let wait = deadline.saturating_duration_since(Instant::now());
                    let (next_guard, _) = hub
                        .cv
                        .wait_timeout(guard, wait)
                        .unwrap_or_else(|poisoned| poisoned.into_inner());
                    guard = next_guard;
                } else {
                    guard = hub
                        .cv
                        .wait(guard)
                        .unwrap_or_else(|poisoned| poisoned.into_inner());
                }
            }

            // Brief coalesce window so profile + toast + gamedeck queued in the same tick
            // travel in one foreground broadcast instead of 3 separate `am` spawns.
            if (guard.profile.is_some() || guard.toast.is_some() || guard.gamedeck.is_some())
                && !(guard.profile.is_some() && guard.toast.is_some() && guard.gamedeck.is_some())
            {
                let (next_guard, _) = hub
                    .cv
                    .wait_timeout(guard, Duration::from_millis(25))
                    .unwrap_or_else(|poisoned| poisoned.into_inner());
                guard = next_guard;
            }

            let grant = std::mem::take(&mut guard.grant_requested);
            let system = guard.system.take();
            let profile = guard.profile.take();
            let thermal = guard.thermal.take();
            let module = guard.module.take();
            let summary = guard.summary.take();
            let toast = guard.toast.take();
            let gamedeck = guard.gamedeck.take();
            (grant, system, profile, thermal, module, summary, toast, gamedeck)
        };

        if grant {
            grant_notification_permissions();
        }
        if gamedeck.is_some() || profile.is_some() || toast.is_some() {
            let args = build_combined_broadcast_args(
                gamedeck,
                profile.as_ref(),
                toast.as_ref(),
            );
            let label = format!(
                "deck={} prof={} toast={}",
                gamedeck.map(|v| if v { "start" } else { "stop" }).unwrap_or("-"),
                profile.as_ref().map(|p| p.title.as_str()).unwrap_or("-"),
                if toast.is_some() { "1" } else { "0" }
            );
            run_am_broadcast(&label, &args);
        }
        if let Some(item) = system {
            send_notification(&item);
        }
        if let Some(item) = thermal {
            send_notification(&item);
        }
        if let Some(item) = module {
            send_notification(&item);
        }
        if let Some(item) = summary {
            send_session_summary(&item);
        }
    }
}

fn grant_notification_permissions() {
    let pm = if Path::new("/system/bin/pm").exists() {
        "/system/bin/pm"
    } else {
        "pm"
    };
    let _ = Command::new(pm)
        .args([
            "grant",
            "com.luminatweaks",
            "android.permission.POST_NOTIFICATIONS",
        ])
        .output();

    let cmd = if Path::new("/system/bin/cmd").exists() {
        "/system/bin/cmd"
    } else {
        "cmd"
    };
    for op in [
        "POST_NOTIFICATION",
        "RUN_IN_BACKGROUND",
        "RUN_ANY_IN_BACKGROUND",
        "START_FOREGROUND",
    ] {
        let _ = Command::new(cmd)
            .args(["appops", "set", "com.luminatweaks", op, "allow"])
            .output();
    }

    let am = if Path::new("/system/bin/am").exists() {
        "/system/bin/am"
    } else {
        "am"
    };
    let _ = Command::new(am)
        .args(["set-standby-bucket", "com.luminatweaks", "active"])
        .output();
}

// FLAG_RECEIVER_FOREGROUND (0x10000000) | FLAG_RECEIVER_INCLUDE_BACKGROUND (0x01000000)
// | FLAG_INCLUDE_STOPPED_PACKAGES (0x00000020)
const BROADCAST_URGENT_FLAGS: &str = "0x11000020";

fn run_am_broadcast(label: &str, args: &[String]) {
    let am = if Path::new("/system/bin/am").exists() {
        "/system/bin/am"
    } else {
        "am"
    };
    let started = Instant::now();
    let res = Command::new(am)
        .args([
            "broadcast",
            "--user",
            "0",
            "-f",
            BROADCAST_URGENT_FLAGS,
            "-a",
            RECEIVER_ACTION,
            "-n",
            RECEIVER_COMPONENT,
        ])
        .args(args)
        .output();
    let ms = started.elapsed().as_millis();
    match res {
        Ok(out) if out.status.success() => {
            crate::log!("[NOTIFY] {} ({}ms)", label, ms);
        }
        Ok(out) => {
            let err = String::from_utf8_lossy(&out.stderr);
            crate::log!(
                "[NOTIFY] failed {} rc={:?} ({}ms) {}",
                label,
                out.status.code(),
                ms,
                err.trim()
            );
        }
        Err(e) => {
            crate::log!("[NOTIFY] exec error {} ({}ms): {}", label, ms, e);
        }
    }
}

fn build_combined_broadcast_args(
    gamedeck: Option<bool>,
    profile: Option<&BroadcastNotif>,
    toast: Option<&BroadcastToast>,
) -> Vec<String> {
    let mut args = Vec::new();
    if let Some(active) = gamedeck {
        args.push("--es".to_string());
        args.push("gamedeck_event".to_string());
        args.push(if active { "start" } else { "stop" }.to_string());
    }
    if let Some(item) = profile {
        args.push("--es".to_string());
        args.push("notif_type".to_string());
        args.push(item.notif_type.to_string());
        args.push("--ei".to_string());
        args.push("notif_id".to_string());
        args.push(item.id.to_string());
        args.push("--es".to_string());
        args.push("notifytitle".to_string());
        args.push(item.title.clone());
        args.push("--es".to_string());
        args.push("notifytext".to_string());
        args.push(item.text.clone());
        if item.timeout_ms > 0 {
            args.push("--el".to_string());
            args.push("timeout".to_string());
            args.push(item.timeout_ms.to_string());
        }
    }
    if let Some(item) = toast {
        args.push("--es".to_string());
        args.push("toasttext".to_string());
        args.push(item.text.clone());
        if let Some(mode) = item.mode {
            args.push("--es".to_string());
            args.push("toast_mode".to_string());
            args.push(mode.to_string());
        }
    }
    let target_pkg = profile
        .and_then(|p| p.target_pkg.as_deref())
        .filter(|s| !s.is_empty())
        .or_else(|| {
            toast
                .and_then(|t| t.target_pkg.as_deref())
                .filter(|s| !s.is_empty())
        });
    if let Some(pkg) = target_pkg {
        args.push("--es".to_string());
        args.push("targetpkg".to_string());
        args.push(pkg.to_string());
    }
    args
}

fn send_notification(item: &BroadcastNotif) {
    let mut args = vec![
        "--es".to_string(),
        "notif_type".to_string(),
        item.notif_type.to_string(),
        "--ei".to_string(),
        "notif_id".to_string(),
        item.id.to_string(),
        "--es".to_string(),
        "notifytitle".to_string(),
        item.title.clone(),
        "--es".to_string(),
        "notifytext".to_string(),
        item.text.clone(),
    ];
    if let Some(ref pkg) = item.target_pkg {
        if !pkg.is_empty() {
            args.push("--es".to_string());
            args.push("targetpkg".to_string());
            args.push(pkg.clone());
        }
    }
    if item.timeout_ms > 0 {
        args.push("--el".to_string());
        args.push("timeout".to_string());
        args.push(item.timeout_ms.to_string());
    }
    run_am_broadcast(item.notif_type, &args);
}

pub fn notify_startup_init() {
    let hub = hub();
    let mut guard = hub
        .queue
        .lock()
        .unwrap_or_else(|poisoned| poisoned.into_inner());
    guard.grant_requested = true;
    if detector::is_startup_notif_enabled() {
        guard.system = Some(BroadcastNotif {
            id: NOTIF_ID_SYSTEM,
            notif_type: "startup",
            title: "Lumina Engine".to_string(),
            text: "Starting daemon service...".to_string(),
            target_pkg: None,
            timeout_ms: 0,
        });
    }
    hub.cv.notify_one();
}

pub fn notify_startup_ready(pid: u32) {
    if !detector::is_startup_notif_enabled() {
        return;
    }
    let hub = hub();
    let mut guard = hub
        .queue
        .lock()
        .unwrap_or_else(|poisoned| poisoned.into_inner());
    guard.system = Some(BroadcastNotif {
        id: NOTIF_ID_SYSTEM,
        notif_type: "startup",
        title: "Lumina Daemon Active".to_string(),
        text: format!("Service running smoothly (PID: {})", pid),
        target_pkg: None,
        timeout_ms: 0,
    });
    guard.welcome_at = Some(Instant::now() + Duration::from_millis(1500));
    hub.cv.notify_one();
}

pub fn notify_profile(display_name: &str, target_pkg: Option<&str>) {
    if !detector::is_profile_notif_enabled() {
        return;
    }
    let lower = display_name.trim().to_ascii_lowercase();
    let (title, text) = match lower.as_str() {
        "performance" => (
            "Performance Profile",
            if target_pkg.is_some() {
                "Peak boost active for {app}"
            } else {
                "System is running at peak power state"
            },
        ),
        "performance lite" => (
            "Performance Lite",
            if target_pkg.is_some() {
                "Sustained boost active for {app}"
            } else {
                "Sustained optimization & thermal balance active"
            },
        ),
        "eco" => ("Eco Mode", "Power-saving & efficiency state active"),
        _ => (
            "Balanced Profile",
            "Adaptive optimization & balanced state active",
        ),
    };

    let hub = hub();
    let mut guard = hub
        .queue
        .lock()
        .unwrap_or_else(|poisoned| poisoned.into_inner());
    guard.profile = Some(BroadcastNotif {
        id: NOTIF_ID_PROFILE,
        notif_type: "profile",
        title: title.to_string(),
        text: text.to_string(),
        target_pkg: target_pkg.map(|s| s.to_string()),
        timeout_ms: 0,
    });
    hub.cv.notify_one();
}

pub fn notify_thermal_guard() {
    if !detector::is_profile_notif_enabled() {
        return;
    }
    let hub = hub();
    let mut guard = hub
        .queue
        .lock()
        .unwrap_or_else(|poisoned| poisoned.into_inner());
    guard.thermal = Some(BroadcastNotif {
        id: NOTIF_ID_THERMAL,
        notif_type: "thermal",
        title: "Thermal Guard Active".to_string(),
        text: "System moderated to stabilize device temperature".to_string(),
        target_pkg: None,
        timeout_ms: 15_000,
    });
    hub.cv.notify_one();
}

pub fn notify_module_event(title: &str, text: &str) {
    let hub = hub();
    let mut guard = hub
        .queue
        .lock()
        .unwrap_or_else(|poisoned| poisoned.into_inner());
    guard.module = Some(BroadcastNotif {
        id: NOTIF_ID_MODULE,
        notif_type: "module",
        title: title.to_string(),
        text: text.to_string(),
        target_pkg: None,
        timeout_ms: 0,
    });
    hub.cv.notify_one();
}

pub fn notify_toast(text: &str) {
    if !detector::is_toast_enabled() {
        return;
    }
    let clean: String = text.chars().filter(|c| *c != '\r' && *c != '\n').collect();
    if clean.is_empty() {
        return;
    }
    let hub = hub();
    let mut guard = hub
        .queue
        .lock()
        .unwrap_or_else(|poisoned| poisoned.into_inner());
    guard.toast = Some(BroadcastToast {
        text: clean,
        mode: None,
        target_pkg: None,
    });
    hub.cv.notify_one();
}

pub fn notify_game_toast(target_pkg: &str) {
    if !detector::is_toast_enabled() {
        return;
    }
    let clean = target_pkg.trim();
    if clean.is_empty() {
        return;
    }
    let hub = hub();
    let mut guard = hub
        .queue
        .lock()
        .unwrap_or_else(|poisoned| poisoned.into_inner());
    guard.toast = Some(BroadcastToast {
        text: format!("Game Mode: {}", clean),
        mode: Some("game_mode"),
        target_pkg: Some(clean.to_string()),
    });
    hub.cv.notify_one();
}

fn send_session_summary(item: &SessionSummary) {
    let args = vec![
        "--es".to_string(),
        "notif_type".to_string(),
        "session_summary".to_string(),
        "--ei".to_string(),
        "notif_id".to_string(),
        NOTIF_ID_SUMMARY.to_string(),
        "--es".to_string(),
        "targetpkg".to_string(),
        item.target_pkg.clone(),
        "--ei".to_string(),
        "played_min".to_string(),
        item.played_min.to_string(),
        "--ei".to_string(),
        "battery_used".to_string(),
        item.battery_used.to_string(),
        "--ei".to_string(),
        "peak_temp_x10".to_string(),
        item.peak_temp_x10.to_string(),
    ];
    run_am_broadcast("session_summary", &args);
}

pub fn notify_session_summary(
    target_pkg: &str,
    played_min: u32,
    battery_used: i32,
    peak_temp_x10: i32,
) {
    let clean = target_pkg.trim();
    if clean.is_empty() || played_min == 0 {
        return;
    }
    let hub = hub();
    let mut guard = hub
        .queue
        .lock()
        .unwrap_or_else(|poisoned| poisoned.into_inner());
    guard.summary = Some(SessionSummary {
        target_pkg: clean.to_string(),
        played_min,
        battery_used,
        peak_temp_x10,
    });
    hub.cv.notify_one();
}

pub fn notify_gamedeck_state(active: bool) {
    let hub = hub();
    let mut guard = hub
        .queue
        .lock()
        .unwrap_or_else(|poisoned| poisoned.into_inner());
    guard.gamedeck = Some(active);
    hub.cv.notify_one();
}

#[cfg(test)]
mod tests {
    use super::{build_combined_broadcast_args, BroadcastNotif, BroadcastToast, NOTIF_ID_PROFILE};

    #[test]
    fn coalesces_gamedeck_profile_and_toast_into_one_broadcast() {
        let profile = BroadcastNotif {
            id: NOTIF_ID_PROFILE,
            notif_type: "profile",
            title: "Performance Lite".to_string(),
            text: "Sustained boost active for {app}".to_string(),
            target_pkg: Some("com.mobile.legends".to_string()),
            timeout_ms: 0,
        };
        let toast = BroadcastToast {
            text: "Game Mode: com.mobile.legends".to_string(),
            mode: Some("game_mode"),
            target_pkg: Some("com.mobile.legends".to_string()),
        };
        let args = build_combined_broadcast_args(Some(true), Some(&profile), Some(&toast));
        assert!(args.windows(3).any(|w| w == ["--es", "gamedeck_event", "start"]));
        assert!(args.windows(3).any(|w| w == ["--es", "notif_type", "profile"]));
        assert!(args.windows(3).any(|w| w == ["--es", "toast_mode", "game_mode"]));
        assert_eq!(args.iter().filter(|a| a.as_str() == "targetpkg").count(), 1);
    }
}

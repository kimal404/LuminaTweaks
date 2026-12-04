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
use std::collections::BTreeMap;
use std::fs;
use std::os::unix::fs::PermissionsExt;
use std::path::Path;
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::{Mutex, OnceLock};

const STATE_DIR: &str = "/data/adb/.config/lumina";
const STATE_PATH: &str = "/data/adb/.config/lumina/engine_state.json";
const BOOT_ID_PATH: &str = "/proc/sys/kernel/random/boot_id";
const FORBIDDEN_NODES: &[&str] = &["/sys/kernel/ged/hal/ged_kpi_hint_frame_info"];
const GED_HAL_PREFIX: &str = "/sys/kernel/ged/hal/";
const GED_HAL_SAFE_NODES: &[&str] = &[
    "gx_game_mode",
    "gx_force_cpu_boost",
    "gx_dfps",
    "disp_dejitter",
    "gpu_boost_level",
    "custom_upbound_gpu_freq",
    "custom_boost_gpu_freq",
    "fastdvfs_mode",
];

pub fn is_forbidden_node(path: &str) -> bool {
    let path = path.trim_end_matches('/');
    if FORBIDDEN_NODES.iter().any(|node| path == *node) {
        return true;
    }
    let Some(rest) = path.strip_prefix(GED_HAL_PREFIX) else {
        return false;
    };
    let name = rest.split('/').next().unwrap_or(rest);
    !GED_HAL_SAFE_NODES.contains(&name)
}

#[derive(Clone, Serialize, Deserialize)]
struct Entry {
    value: String,
    mode: u32,
}

#[derive(Serialize, Deserialize)]
struct Snapshot {
    boot_id: String,
    entries: BTreeMap<String, Entry>,
}

static STATE: Mutex<Option<Snapshot>> = Mutex::new(None);
static STATE_DIRTY: AtomicBool = AtomicBool::new(false);

fn boot_id() -> &'static str {
    static BOOT_ID: OnceLock<String> = OnceLock::new();
    BOOT_ID.get_or_init(|| {
        let boot_id = fs::read_to_string(BOOT_ID_PATH)
            .ok()
            .map(|value| value.trim().to_string())
            .filter(|value| !value.is_empty());
        if let Some(boot_id) = boot_id {
            return boot_id;
        }

        let btime = fs::read_to_string("/proc/stat").ok().and_then(|content| {
            content.lines().find_map(|line| {
                line.strip_prefix("btime ")
                    .map(|value| value.trim().to_string())
                    .filter(|value| !value.is_empty())
            })
        });
        btime
            .map(|value| format!("btime:{}", value))
            .unwrap_or_else(|| "unknown".to_string())
    })
}

fn load_snapshot() -> Snapshot {
    let boot_id = boot_id().to_string();
    let content = match fs::read_to_string(STATE_PATH) {
        Ok(content) => content,
        Err(_) => {
            return Snapshot {
                boot_id,
                entries: BTreeMap::new(),
            }
        }
    };

    match serde_json::from_str::<Snapshot>(&content) {
        Ok(snapshot) if snapshot.boot_id == boot_id => snapshot,
        Ok(_) => {
            let _ = fs::remove_file(STATE_PATH);
            Snapshot {
                boot_id,
                entries: BTreeMap::new(),
            }
        }
        Err(_) => {
            let _ = fs::remove_file(STATE_PATH);
            Snapshot {
                boot_id,
                entries: BTreeMap::new(),
            }
        }
    }
}

fn persist(snapshot: &Snapshot) {
    let Ok(content) = serde_json::to_string(snapshot) else {
        return;
    };
    let _ = fs::create_dir_all(STATE_DIR);
    let temp_path = format!("{}.tmp", STATE_PATH);
    if fs::write(&temp_path, content).is_err() {
        let _ = fs::remove_file(&temp_path);
        return;
    }
    let _ = fs::set_permissions(&temp_path, fs::Permissions::from_mode(0o644));
    if fs::rename(&temp_path, STATE_PATH).is_err() {
        let _ = fs::remove_file(&temp_path);
    }
}

fn capture(path: &str) -> bool {
    if is_forbidden_node(path) {
        return false;
    }
    let metadata = match fs::metadata(path) {
        Ok(metadata) => metadata,
        Err(_) => return false,
    };
    let value = match fs::read_to_string(path) {
        Ok(value) => value,
        Err(_) => return false,
    };
    let mode = metadata.permissions().mode() & 0o777;

    let mut guard = STATE.lock().unwrap_or_else(|error| error.into_inner());
    let snapshot = guard.get_or_insert_with(load_snapshot);

    let current_boot = boot_id();
    if snapshot.boot_id != current_boot {
        snapshot.boot_id = current_boot.to_string();
        snapshot.entries.clear();
    }

    if snapshot.entries.contains_key(path) {
        return true;
    }

    snapshot
        .entries
        .insert(path.to_string(), Entry { value, mode });
    STATE_DIRTY.store(true, Ordering::Relaxed);
    true
}

pub fn flush() {
    if !STATE_DIRTY.swap(false, Ordering::Relaxed) {
        return;
    }
    let guard = STATE.lock().unwrap_or_else(|error| error.into_inner());
    if let Some(snapshot) = guard.as_ref() {
        persist(snapshot);
    }
}

pub fn write_tracked(path: &str, value: &str, lock: bool) -> bool {
    if is_forbidden_node(path) {
        return false;
    }
    capture(path);
    let ok = crate::tweaks::engine::write_sysfs(path, value, lock);
    if crate::core::capability::strict_mode() {
        if let Some(status) = crate::core::capability::last_status(path) {
            if status.needs_rollback() {
                restore_path(path);
            }
        }
    }
    ok
}

pub fn write_tracked_quiet(path: &str, value: &str, lock: bool) -> bool {
    if is_forbidden_node(path) {
        return false;
    }
    capture(path);
    let ok = crate::tweaks::engine::write_sysfs_quiet(path, value, lock);
    if crate::core::capability::strict_mode() {
        if let Some(status) = crate::core::capability::last_status(path) {
            if status.needs_rollback() {
                restore_path(path);
            }
        }
    }
    ok
}

pub fn restore_path(path: &str) -> bool {
    if is_forbidden_node(path) || !Path::new(path).exists() {
        return false;
    }
    let mut guard = STATE.lock().unwrap_or_else(|error| error.into_inner());
    let snapshot = guard.get_or_insert_with(load_snapshot);
    let Some(entry) = snapshot.entries.get(path) else {
        return false;
    };
    let _ = fs::set_permissions(path, fs::Permissions::from_mode(0o644));
    let ok = fs::write(path, entry.value.as_bytes()).is_ok();
    let _ = fs::set_permissions(path, fs::Permissions::from_mode(entry.mode));
    if ok {
        crate::core::capability::record_rollback(path);
    }
    ok
}

pub fn discard() {
    STATE_DIRTY.store(false, Ordering::Relaxed);
    let mut guard = STATE.lock().unwrap_or_else(|error| error.into_inner());
    *guard = None;
    let _ = fs::remove_file(STATE_PATH);
}

pub fn restore_all() {
    STATE_DIRTY.store(false, Ordering::Relaxed);
    let mut guard = STATE.lock().unwrap_or_else(|error| error.into_inner());
    let snapshot = match guard.take() {
        Some(snapshot) => snapshot,
        None => load_snapshot(),
    };

    if snapshot.entries.is_empty() {
        let _ = fs::remove_file(STATE_PATH);
        return;
    }

    if snapshot.boot_id != boot_id() {
        let _ = fs::remove_file(STATE_PATH);
        crate::log!("[ENGINE] Discarded stale snapshot from another boot");
        return;
    }

    let mut restored = 0;
    for (path, entry) in &snapshot.entries {
        if is_forbidden_node(path) || !Path::new(path).exists() {
            continue;
        }
        let _ = fs::set_permissions(path, fs::Permissions::from_mode(0o644));
        if fs::write(path, entry.value.as_bytes()).is_ok() {
            restored += 1;
            crate::core::capability::record_rollback(path);
        }
        let _ = fs::set_permissions(path, fs::Permissions::from_mode(entry.mode));
    }

    let _ = fs::remove_file(STATE_PATH);
    crate::log!("[ENGINE] Restored {} original node(s)", restored);
}

#[cfg(test)]
mod tests {
    use super::is_forbidden_node;

    #[test]
    fn blocks_ged_trap_and_unlisted_nodes() {
        assert!(is_forbidden_node(
            "/sys/kernel/ged/hal/ged_kpi_hint_frame_info"
        ));
        assert!(is_forbidden_node(
            "/sys/kernel/ged/hal/unlisted_ged_node"
        ));
        assert!(!is_forbidden_node(
            "/sys/kernel/ged/hal/custom_boost_gpu_freq"
        ));
        assert!(!is_forbidden_node("/sys/kernel/ged/hal/gx_dfps"));
        assert!(!is_forbidden_node("/sys/kernel/ged/hal/gx_game_mode"));
        assert!(!is_forbidden_node("/sys/devices/system/cpu"));
    }
}

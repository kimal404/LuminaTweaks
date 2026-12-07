// Copyright (C) 2026 kimal
//
// Licensed under the Apache License, Version 2.0 (the "License");
// you may not use this file except in compliance with the License.
// You may obtain a copy of the License at
//
//     http://www.apache.org/licenses/LICENSE-2.0
//
// Unless required by applicable law or agreed to in writing, software
// distributed under the License is distributed on an "AS IS" BASIS,
// WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
// See the License for the specific language governing permissions and
// limitations under the License.

use serde_json::Value;
use std::fs;
use std::process::Command;
use std::sync::Mutex;
use std::time::{Duration, Instant};

pub const CONFIG_DIR: &str = "/data/adb/.config/lumina";

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct DisplayMode {
    pub id: i32,
    pub hz: i32,
}

pub fn parse_display_modes(output: &str) -> Vec<DisplayMode> {
    let mut modes: Vec<DisplayMode> = Vec::new();
    for part in output.split("id=") {
        if !part.contains("vsyncRate=") {
            continue;
        }
        let id_str: String = part.chars().take_while(|c| c.is_ascii_digit()).collect();
        if let Ok(id) = id_str.parse::<i32>() {
            if let Some(pos) = part.find("vsyncRate=") {
                let hz_sub = &part[pos + 10..];
                let hz_str: String = hz_sub.chars().take_while(|c| c.is_ascii_digit()).collect();
                if let Ok(hz) = hz_str.parse::<i32>() {
                    if hz > 0 && !modes.iter().any(|m| m.hz == hz) {
                        modes.push(DisplayMode { id, hz });
                    }
                }
            }
        }
    }
    modes.sort_by_key(|m| m.hz);
    modes
}

pub fn apply_refresh_rate_id(id: i32) {
    let _ = Command::new("/system/bin/service")
        .args(["call", "SurfaceFlinger", "1035", "i32", &id.to_string()])
        .output();
}

static MODE_CACHE: Mutex<Option<(Instant, Option<i32>)>> = Mutex::new(None);
static ACTIVE_HZ_CACHE: Mutex<Option<(Instant, Option<i32>, Option<i32>)>> = Mutex::new(None);
const MODE_CACHE_TTL: Duration = Duration::from_millis(1000);
const ACTIVE_HZ_CACHE_TTL: Duration = Duration::from_secs(3);

pub fn get_saved_mode_id() -> Option<i32> {
    if let Ok(guard) = MODE_CACHE.lock() {
        if let Some((at, value)) = guard.as_ref() {
            if at.elapsed() < MODE_CACHE_TTL {
                return *value;
            }
        }
    }

    let mut value = None;
    for path in [
        format!("{}/current_rr.txt", CONFIG_DIR),
        "/data/adb/modules/lumina_tweaks/current_rr.txt".to_string(),
    ] {
        if let Ok(content) = fs::read_to_string(path) {
            if let Ok(id) = content.trim().parse::<i32>() {
                value = Some(id);
                break;
            }
        }
    }

    if let Ok(mut guard) = MODE_CACHE.lock() {
        *guard = Some((Instant::now(), value));
    }
    value
}

pub fn mode_hz_for_id(id: i32) -> Option<i32> {
    if id < 0 {
        return None;
    }
    let content = fs::read_to_string(format!("{}/rr_modes.json", CONFIG_DIR)).ok()?;
    let json = serde_json::from_str::<Value>(&content).ok()?;
    json.as_array()?
        .iter()
        .find(|item| item.get("id").and_then(|v| v.as_i64()) == Some(id as i64))
        .and_then(|item| item.get("hz").and_then(|v| v.as_i64()))
        .map(|hz| hz as i32)
        .filter(|&hz| (30..=240).contains(&hz))
}

pub fn max_mode_hz() -> Option<i32> {
    let content = fs::read_to_string(format!("{}/rr_modes.json", CONFIG_DIR)).ok()?;
    let json = serde_json::from_str::<Value>(&content).ok()?;
    json.as_array()?
        .iter()
        .filter_map(|item| item.get("hz").and_then(|v| v.as_i64()))
        .map(|hz| hz as i32)
        .filter(|&hz| (30..=240).contains(&hz))
        .max()
}

pub fn saved_mode_hz() -> Option<i32> {
    let id = get_saved_mode_id()?;
    mode_hz_for_id(id)
}

fn parse_leading_hz(text: &str) -> Option<i32> {
    let start = text
        .char_indices()
        .find(|(_, ch)| ch.is_ascii_digit())
        .map(|(idx, _)| idx)?;
    let rest = &text[start..];
    let mut seen_dot = false;
    let mut end = rest.len();
    for (idx, ch) in rest.char_indices() {
        if ch.is_ascii_digit() {
            continue;
        }
        if ch == '.' && !seen_dot {
            seen_dot = true;
            continue;
        }
        end = idx;
        break;
    }
    let val = rest[..end].parse::<f32>().ok()?;
    if !val.is_finite() {
        return None;
    }
    let hz = val.round() as i32;
    (30..=240).contains(&hz).then_some(hz)
}

fn parse_active_refresh_rate(output: &str) -> Option<i32> {
    for raw in output.lines() {
        let trimmed = raw.trim();
        let lower = trimmed.to_ascii_lowercase();
        if lower.starts_with("refresh-rate") {
            if let Some((_, rhs)) = trimmed.split_once(':') {
                if let Some(hz) = parse_leading_hz(rhs) {
                    return Some(hz);
                }
            }
        }
    }

    for raw in output.lines() {
        let trimmed = raw.trim();
        let lower = trimmed.to_ascii_lowercase();
        if lower.contains("activemode") || lower.contains("active mode") {
            if let Some(pos) = lower.find("vsyncrate=") {
                if let Some(hz) = parse_leading_hz(&trimmed[pos + 10..]) {
                    return Some(hz);
                }
            }
            if let Some(pos) = lower.find("fps=") {
                if let Some(hz) = parse_leading_hz(&trimmed[pos + 4..]) {
                    return Some(hz);
                }
            }
        }
    }

    for raw in output.lines() {
        let trimmed = raw.trim();
        let lower = trimmed.to_ascii_lowercase();
        if let Some(pos) = lower.find("renderframerate") {
            if let Some(hz) = parse_leading_hz(&trimmed[pos + 15..]) {
                return Some(hz);
            }
        }
        if let Some(pos) = lower.find("mrefreshrate=") {
            if let Some(hz) = parse_leading_hz(&trimmed[pos + 13..]) {
                return Some(hz);
            }
        }
    }

    None
}

fn query_live_refresh_rate() -> Option<i32> {
    let sf = crate::binder::dump_service("SurfaceFlinger", &[]).or_else(|| {
        Command::new("/system/bin/dumpsys")
            .arg("SurfaceFlinger")
            .output()
            .ok()
            .map(|out| String::from_utf8_lossy(&out.stdout).into_owned())
    });
    if let Some(ref text) = sf {
        if let Some(hz) = parse_active_refresh_rate(text) {
            return Some(hz);
        }
    }

    if let Some(text) = crate::binder::dump_service("display", &[]) {
        if let Some(hz) = parse_active_refresh_rate(&text) {
            return Some(hz);
        }
    }

    max_mode_hz()
}

pub fn active_refresh_rate_hz(applied_mode_id: Option<i32>) -> Option<i32> {
    if let Some(id) = applied_mode_id {
        if let Some(hz) = mode_hz_for_id(id) {
            return Some(hz);
        }
    }

    if let Ok(guard) = ACTIVE_HZ_CACHE.lock() {
        if let Some((at, cached_id, cached_hz)) = guard.as_ref() {
            if *cached_id == applied_mode_id && at.elapsed() < ACTIVE_HZ_CACHE_TTL {
                return *cached_hz;
            }
        }
    }

    let hz = query_live_refresh_rate();
    if let Ok(mut guard) = ACTIVE_HZ_CACHE.lock() {
        *guard = Some((Instant::now(), applied_mode_id, hz));
    }
    hz
}

pub fn resolve_mode_id(val: &str) -> Option<i32> {
    let trimmed = val.trim();
    if trimmed.is_empty() || trimmed.eq_ignore_ascii_case("default") {
        return None;
    }

    let num = trimmed.parse::<i32>().ok()?;

    let rr_path = format!("{}/rr_modes.json", CONFIG_DIR);
    if let Ok(content) = fs::read_to_string(rr_path) {
        if let Ok(json) = serde_json::from_str::<Value>(&content) {
            if let Some(arr) = json.as_array() {
                for item in arr {
                    if item.get("id").and_then(|v| v.as_i64()) == Some(num as i64) {
                        return Some(num);
                    }
                }
                for item in arr {
                    if item.get("hz").and_then(|v| v.as_i64()) == Some(num as i64) {
                        if let Some(id) = item.get("id").and_then(|v| v.as_i64()) {
                            return Some(id as i32);
                        }
                    }
                }
            }
        }
    }

    Some(num)
}

pub fn reapply_saved_mode() {
    if let Some(saved_id) = get_saved_mode_id() {
        apply_refresh_rate_id(saved_id);
    }
}

pub fn init_display_subsystem() {
    let output = match Command::new("/system/bin/dumpsys")
        .arg("SurfaceFlinger")
        .output()
    {
        Ok(out) => String::from_utf8_lossy(&out.stdout).to_string(),
        Err(_) => String::new(),
    };

    let modes = parse_display_modes(&output);
    if !modes.is_empty() {
        let entries: Vec<String> = modes
            .iter()
            .map(|m| format!(r#"{{"id":{},"hz":{}}}"#, m.id, m.hz))
            .collect();
        let json_str = format!("[{}]", entries.join(","));

        let _ = fs::create_dir_all(CONFIG_DIR);
        let _ = fs::write(format!("{}/rr_modes.json", CONFIG_DIR), &json_str);
    }

    if let Some(saved_id) = get_saved_mode_id() {
        apply_refresh_rate_id(saved_id);
    }
}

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

use std::ffi::CString;
use std::os::raw::{c_char, c_int, c_void};
use std::path::Path;

use crate::core::detector::CONFIG_DIR;

const MODULE_DIR: &str = "/data/adb/modules/luminatweaks";
const MODULE_UPDATE_DIR: &str = "/data/adb/modules_update/luminatweaks";

const IN_NONBLOCK: c_int = 0o4000;
const IN_CLOEXEC: c_int = 0o2000000;

const IN_CLOSE_WRITE: u32 = 0x0000_0008;
const IN_MOVED_TO: u32 = 0x0000_0080;
const IN_CREATE: u32 = 0x0000_0100;
const IN_DELETE: u32 = 0x0000_0200;
const IN_DELETE_SELF: u32 = 0x0000_0400;
const IN_IGNORED: u32 = 0x0000_8000;
const IN_Q_OVERFLOW: u32 = 0x0000_4000;

const WATCH_MASK: u32 = IN_CLOSE_WRITE | IN_MOVED_TO | IN_CREATE | IN_DELETE;

const CONFIG_FILES: [&str; 7] = [
    "config.json",
    "app_config.json",
    "gamelist.json",
    "soc.conf",
    "master.conf",
    "lite_mode.conf",
    "benchmark_auto",
];

const UTILITY_FILES: [&str; 11] = [
    "aggressive_doze",
    "gms_limit",
    "charge_limit_enabled",
    "fast_charge_enabled",
    "fast_charge_temp_limit_enabled",
    "fast_charge_temp_max",
    "fast_charge_temp_resume",
    "charge_hold_enabled",
    "charge_limit_target",
    "charge_switch",
    "charge_calibrate_cmd",
];

const EVENT_HEADER_SIZE: usize = 16;

extern "C" {
    fn inotify_init1(flags: c_int) -> c_int;
    fn inotify_add_watch(fd: c_int, pathname: *const c_char, mask: u32) -> c_int;
    #[link_name = "read"]
    fn c_read(fd: c_int, buf: *mut c_void, count: usize) -> isize;
    #[link_name = "close"]
    fn c_close(fd: c_int) -> c_int;
}

pub struct ConfigWatcher {
    fd: c_int,
    config_wd: c_int,
    module_wd: c_int,
    update_notified: bool,
    remove_notified: bool,
}

impl ConfigWatcher {
    pub fn new() -> Self {
        let fd = unsafe { inotify_init1(IN_NONBLOCK | IN_CLOEXEC) };
        let mut watcher = Self {
            fd,
            config_wd: -1,
            module_wd: -1,
            update_notified: false,
            remove_notified: false,
        };
        watcher.ensure_watch();
        watcher
    }

    fn ensure_watch(&mut self) {
        if self.fd < 0 {
            return;
        }
        if self.config_wd < 0 && Path::new(CONFIG_DIR).exists() {
            if let Ok(cpath) = CString::new(CONFIG_DIR) {
                let wd = unsafe { inotify_add_watch(self.fd, cpath.as_ptr(), WATCH_MASK) };
                if wd >= 0 {
                    self.config_wd = wd;
                }
            }
        }
        if self.module_wd < 0 && Path::new(MODULE_DIR).exists() {
            if let Ok(cpath) = CString::new(MODULE_DIR) {
                let wd = unsafe { inotify_add_watch(self.fd, cpath.as_ptr(), WATCH_MASK) };
                if wd >= 0 {
                    self.module_wd = wd;
                }
            }
        }
    }

    pub fn raw_fd(&self) -> Option<c_int> {
        (self.fd >= 0).then_some(self.fd)
    }

    pub fn is_watching_config(&self) -> bool {
        self.fd >= 0 && self.config_wd >= 0
    }

    pub fn poll_changed(&mut self) -> bool {
        self.poll_events().0
    }

    pub fn poll_events(&mut self) -> (bool, bool) {
        if self.fd < 0 {
            return (false, false);
        }
        if self.config_wd < 0 || self.module_wd < 0 {
            self.ensure_watch();
        }

        let mut buf = [0u8; 4096];
        let mut changed = false;
        let mut utility_changed = false;

        loop {
            let n = unsafe { c_read(self.fd, buf.as_mut_ptr() as *mut c_void, buf.len()) };
            if n <= 0 {
                break;
            }

            let total = n as usize;
            let mut offset = 0usize;

            while offset + EVENT_HEADER_SIZE <= total {
                let wd = match buf
                    .get(offset..offset + 4)
                    .and_then(|bytes| <[u8; 4]>::try_from(bytes).ok())
                {
                    Some(bytes) => i32::from_ne_bytes(bytes),
                    None => break,
                };

                let mask = match buf
                    .get(offset + 4..offset + 8)
                    .and_then(|bytes| <[u8; 4]>::try_from(bytes).ok())
                {
                    Some(bytes) => u32::from_ne_bytes(bytes),
                    None => break,
                };

                let len = match buf
                    .get(offset + 12..offset + 16)
                    .and_then(|bytes| <[u8; 4]>::try_from(bytes).ok())
                {
                    Some(bytes) => u32::from_ne_bytes(bytes) as usize,
                    None => break,
                };

                if len > total.saturating_sub(offset + EVENT_HEADER_SIZE) {
                    break;
                }

                if mask & (IN_IGNORED | IN_DELETE_SELF) != 0 {
                    if wd == self.config_wd {
                        self.config_wd = -1;
                    } else if wd == self.module_wd {
                        self.module_wd = -1;
                    }
                }

                let name = buf
                    .get(offset + EVENT_HEADER_SIZE..offset + EVENT_HEADER_SIZE + len)
                    .and_then(|bytes| std::str::from_utf8(bytes).ok())
                    .map(|raw| raw.trim_end_matches('\0'))
                    .unwrap_or("");

                if mask & IN_Q_OVERFLOW != 0 {
                    changed = true;
                    utility_changed = true;
                } else if wd == self.config_wd && mask & WATCH_MASK != 0 {
                    if name.is_empty() || CONFIG_FILES.contains(&name) {
                        changed = true;
                    }
                    if name.is_empty() || UTILITY_FILES.contains(&name) {
                        utility_changed = true;
                    }
                } else if wd == self.module_wd {
                    if name == "update" && !self.update_notified {
                        self.update_notified = true;
                        crate::core::notify::notify_module_event(
                            "Module Updated",
                            "Reboot device to complete changes",
                        );
                    } else if name == "remove" && !self.remove_notified {
                        self.remove_notified = true;
                        crate::core::notify::notify_module_event(
                            "Module Removed",
                            "Reboot device to complete changes",
                        );
                    }
                }

                offset += EVENT_HEADER_SIZE + len;
            }
        }

        if !self.update_notified && Path::new(MODULE_UPDATE_DIR).is_dir() {
            self.update_notified = true;
            crate::core::notify::notify_module_event(
                "Module Updated",
                "Reboot device to complete changes",
            );
        }

        (changed, utility_changed)
    }
}

impl Drop for ConfigWatcher {
    fn drop(&mut self) {
        if self.fd >= 0 {
            unsafe {
                c_close(self.fd);
            }
        }
    }
}

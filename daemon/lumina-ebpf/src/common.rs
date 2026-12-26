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

pub const BPF_MAP_TYPE_HASH: u32 = 1;
pub const BPF_MAP_TYPE_ARRAY: u32 = 2;
pub const BPF_MAP_TYPE_PERF_EVENT_ARRAY: u32 = 4;
pub const BPF_MAP_TYPE_PERCPU_ARRAY: u32 = 6;
pub const BPF_MAP_TYPE_LRU_HASH: u32 = 9;
pub const BPF_MAP_TYPE_RINGBUF: u32 = 27;

pub const BPF_ANY: u64 = 0;
pub const BPF_F_CURRENT_CPU: u64 = 0xffff_ffff;

#[repr(C)]
pub struct BpfMapDef {
    pub ty: u32,
    pub key_size: u32,
    pub value_size: u32,
    pub max_entries: u32,
    pub map_flags: u32,
}

unsafe impl Sync for BpfMapDef {}

#[repr(C)]
#[derive(Clone, Copy)]
pub struct FrameEvent {
    pub pid: u32,
    pub _pad: u32,
    pub timestamp_ns: u64,
    pub frametime_ns: u64,
}

#[repr(C)]
#[derive(Clone, Copy)]
pub struct CpuCoreStat {
    pub busy_ns: u64,
    pub idle_ns: u64,
    pub last_switch_ns: u64,
    pub active_tid: u32,
    pub active_tgid: u32,
}

#[inline(always)]
pub unsafe fn bpf_ktime_get_ns() -> u64 {
    let f: unsafe extern "C" fn() -> u64 = core::mem::transmute(5usize);
    f()
}

#[inline(always)]
pub unsafe fn bpf_get_current_pid_tgid() -> u64 {
    let f: unsafe extern "C" fn() -> u64 = core::mem::transmute(14usize);
    f()
}

#[inline(always)]
pub unsafe fn bpf_map_lookup_elem(map: *const BpfMapDef, key: *const u8) -> *mut u8 {
    let f: unsafe extern "C" fn(*const BpfMapDef, *const u8) -> *mut u8 =
        core::mem::transmute(1usize);
    f(map, key)
}

#[inline(always)]
pub unsafe fn bpf_map_update_elem(
    map: *const BpfMapDef,
    key: *const u8,
    val: *const u8,
    flags: u64,
) -> i64 {
    let f: unsafe extern "C" fn(*const BpfMapDef, *const u8, *const u8, u64) -> i64 =
        core::mem::transmute(2usize);
    f(map, key, val, flags)
}

#[inline(always)]
pub unsafe fn bpf_perf_event_output(
    ctx: *mut u8,
    map: *const BpfMapDef,
    flags: u64,
    data: *const u8,
    size: u64,
) -> i64 {
    let f: unsafe extern "C" fn(*mut u8, *const BpfMapDef, u64, *const u8, u64) -> i64 =
        core::mem::transmute(25usize);
    f(ctx, map, flags, data, size)
}

#[inline(always)]
pub unsafe fn bpf_ringbuf_output(
    ringbuf: *const BpfMapDef,
    data: *const u8,
    size: u64,
    flags: u64,
) -> i64 {
    let f: unsafe extern "C" fn(*const BpfMapDef, *const u8, u64, u64) -> i64 =
        core::mem::transmute(130usize);
    f(ringbuf, data, size, flags)
}

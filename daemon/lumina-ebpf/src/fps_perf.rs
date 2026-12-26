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

#![cfg_attr(target_arch = "bpf", no_std)]
#![cfg_attr(target_arch = "bpf", no_main)]

mod common;

use common::{
    bpf_get_current_pid_tgid, bpf_ktime_get_ns, bpf_map_lookup_elem, bpf_map_update_elem,
    bpf_perf_event_output, BpfMapDef, FrameEvent, BPF_ANY, BPF_F_CURRENT_CPU,
    BPF_MAP_TYPE_ARRAY, BPF_MAP_TYPE_LRU_HASH, BPF_MAP_TYPE_PERF_EVENT_ARRAY,
};

#[link_section = "maps"]
#[no_mangle]
pub static TARGET_PID: BpfMapDef = BpfMapDef {
    ty: BPF_MAP_TYPE_ARRAY,
    key_size: 4,
    value_size: 4,
    max_entries: 1,
    map_flags: 0,
};

#[link_section = "maps"]
#[no_mangle]
pub static LAST_FRAME_NS: BpfMapDef = BpfMapDef {
    ty: BPF_MAP_TYPE_LRU_HASH,
    key_size: 4,
    value_size: 8,
    max_entries: 16,
    map_flags: 0,
};

#[link_section = "maps"]
#[no_mangle]
pub static FRAME_PERF_EVENTS: BpfMapDef = BpfMapDef {
    ty: BPF_MAP_TYPE_PERF_EVENT_ARRAY,
    key_size: 4,
    value_size: 4,
    max_entries: 16,
    map_flags: 0,
};

#[link_section = "uprobe/queue_buffer"]
#[no_mangle]
pub unsafe extern "C" fn lumina_fps_perf(ctx: *mut u8) -> i32 {
    let tgid = (bpf_get_current_pid_tgid() >> 32) as u32;
    let zero: u32 = 0;
    let wanted_ptr = bpf_map_lookup_elem(&TARGET_PID, &zero as *const u32 as *const u8) as *const u32;
    if !wanted_ptr.is_null() {
        let wanted = *wanted_ptr;
        if wanted != 0 && wanted != tgid {
            return 0;
        }
    }

    let now = bpf_ktime_get_ns();
    let prev_ptr =
        bpf_map_lookup_elem(&LAST_FRAME_NS, &tgid as *const u32 as *const u8) as *const u64;
    if !prev_ptr.is_null() {
        let prev = *prev_ptr;
        if now > prev {
            let delta = now - prev;
            if (1_000_000..=500_000_000).contains(&delta) {
                let evt = FrameEvent {
                    pid: tgid,
                    _pad: 0,
                    timestamp_ns: now,
                    frametime_ns: delta,
                };
                let _ = bpf_perf_event_output(
                    ctx,
                    &FRAME_PERF_EVENTS,
                    BPF_F_CURRENT_CPU,
                    &evt as *const FrameEvent as *const u8,
                    core::mem::size_of::<FrameEvent>() as u64,
                );
            }
        }
    }
    let _ = bpf_map_update_elem(
        &LAST_FRAME_NS,
        &tgid as *const u32 as *const u8,
        &now as *const u64 as *const u8,
        BPF_ANY,
    );
    0
}

#[link_section = "license"]
#[no_mangle]
pub static _LICENSE: [u8; 13] = *b"Dual BSD/GPL\0";

#[cfg(target_arch = "bpf")]
#[panic_handler]
fn panic(_info: &core::panic::PanicInfo) -> ! {
    loop {}
}

#[cfg(not(target_arch = "bpf"))]
fn main() {}

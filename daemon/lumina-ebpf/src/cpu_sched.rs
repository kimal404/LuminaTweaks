/*
 * Copyright (C) 2026 kimal
 *
 * SPDX-License-Identifier: Apache-2.0 OR BSD-2-Clause OR GPL-2.0-only
 */

#![cfg_attr(target_arch = "bpf", no_std)]
#![cfg_attr(target_arch = "bpf", no_main)]

mod common;

use common::{
    bpf_get_current_pid_tgid, bpf_ktime_get_ns, bpf_map_lookup_elem, bpf_map_update_elem,
    BpfMapDef, CpuCoreStat, BPF_ANY, BPF_MAP_TYPE_ARRAY, BPF_MAP_TYPE_LRU_HASH,
    BPF_MAP_TYPE_PERCPU_ARRAY,
};

#[repr(C)]
pub struct SchedSwitchArgs {
    _common: [u8; 8],
    prev_comm: [u8; 16],
    prev_pid: i32,
    prev_prio: i32,
    prev_state: i64,
    next_comm: [u8; 16],
    next_pid: i32,
    next_prio: i32,
}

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
pub static CORE_STATS: BpfMapDef = BpfMapDef {
    ty: BPF_MAP_TYPE_PERCPU_ARRAY,
    key_size: 4,
    value_size: core::mem::size_of::<CpuCoreStat>() as u32,
    max_entries: 1,
    map_flags: 0,
};

#[link_section = "maps"]
#[no_mangle]
pub static THREAD_RUNTIME_NS: BpfMapDef = BpfMapDef {
    ty: BPF_MAP_TYPE_LRU_HASH,
    key_size: 4,
    value_size: 8,
    max_entries: 1024,
    map_flags: 0,
};

#[link_section = "tracepoint/sched/sched_switch"]
#[no_mangle]
pub unsafe extern "C" fn lumina_cpu_sched(ctx: *const SchedSwitchArgs) -> i32 {
    if ctx.is_null() {
        return 0;
    }
    let now = bpf_ktime_get_ns();
    let zero: u32 = 0;
    let stat_ptr =
        bpf_map_lookup_elem(&CORE_STATS, &zero as *const u32 as *const u8) as *mut CpuCoreStat;
    if stat_ptr.is_null() {
        return 0;
    }

    // In trace_sched_switch, `current` is still the outgoing `prev` task.
    let prev_tgid = (bpf_get_current_pid_tgid() >> 32) as u32;
    let prev_tid = (*ctx).prev_pid as u32;
    let next_tid = (*ctx).next_pid as u32;
    let stat = &mut *stat_ptr;

    if stat.last_switch_ns != 0 && now > stat.last_switch_ns {
        let elapsed = now - stat.last_switch_ns;
        if prev_tid == 0 {
            stat.idle_ns = stat.idle_ns.saturating_add(elapsed);
        } else {
            stat.busy_ns = stat.busy_ns.saturating_add(elapsed);

            let wanted_ptr =
                bpf_map_lookup_elem(&TARGET_PID, &zero as *const u32 as *const u8) as *const u32;
            if !wanted_ptr.is_null() {
                let wanted = *wanted_ptr;
                if wanted != 0 && prev_tgid == wanted {
                    let cur_ptr = bpf_map_lookup_elem(
                        &THREAD_RUNTIME_NS,
                        &prev_tid as *const u32 as *const u8,
                    ) as *const u64;
                    let total = if cur_ptr.is_null() {
                        elapsed
                    } else {
                        (*cur_ptr).saturating_add(elapsed)
                    };
                    let _ = bpf_map_update_elem(
                        &THREAD_RUNTIME_NS,
                        &prev_tid as *const u32 as *const u8,
                        &total as *const u64 as *const u8,
                        BPF_ANY,
                    );
                }
            }
        }
    }

    stat.last_switch_ns = now;
    stat.active_tid = next_tid;
    stat.active_tgid = 0;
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

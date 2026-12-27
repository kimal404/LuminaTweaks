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

use crate::fas::types::{CpuBackend, FpsBackend};
use std::collections::{HashMap, VecDeque};
use std::fs;
use std::path::Path;
use std::time::Instant;

/// Priority-ordered candidate mangled symbols in `/system/lib64/libgui.so`:
/// 1. Android <= 15 / early 16 `Surface::queueBuffer(ANativeWindowBuffer*, int)`
/// 2. Android 16 transitional `Surface::queueBuffer(sp<GraphicBuffer>&&, int)`
/// 3. Android 17+ `Surface::queueBuffer(const sp<GraphicBuffer>&, const sp<Fence>&)`
/// 4. Long-term stable `ANativeWindow` C trampoline `Surface::hook_queueBuffer(...)`
pub const QUEUE_BUFFER_CANDIDATES: &[&str] = &[
    "_ZN7android7Surface11queueBufferEP19ANativeWindowBufferi",
    "_ZN7android7Surface11queueBufferEONS_2spINS_13GraphicBufferEEEi",
    "_ZN7android7Surface11queueBufferERKNS_2spINS_13GraphicBufferEEERKNS1_INS_5FenceEEE",
    "_ZN7android7Surface16hook_queueBufferEP13ANativeWindowP19ANativeWindowBufferi",
];

pub const DEFAULT_LIBGUI_PATH: &str = "/system/lib64/libgui.so";
pub const BPF_TS_MAP_ENTRIES: u32 = 256;
pub const BPF_RING_SLOTS: u64 = 64;
pub const BPF_RING_BASE_INDEX: u32 = 2;
pub const BPF_STATE_MAP_ENTRIES: u32 = 66;
pub const ATTACH_RETRY_COOLDOWN_MS: u64 = 15_000;
const MAX_TARGET_TIDS: usize = 512;

#[repr(C)]
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct BpfInsn {
    pub code: u8,
    pub regs: u8,
    pub off: i16,
    pub imm: i32,
}

impl BpfInsn {
    #[inline]
    const fn new(code: u8, dst: u8, src: u8, off: i16, imm: i32) -> Self {
        Self {
            code,
            regs: ((src & 0x0f) << 4) | (dst & 0x0f),
            off,
            imm,
        }
    }
}

pub fn build_uprobe_kprobe_insns(
    target_uid: u32,
    ts_map_fd: i32,
    ring_map_fd: i32,
) -> Vec<BpfInsn> {
    let mut insns = Vec::with_capacity(68);
    let mut exit_jumps = Vec::with_capacity(10);

    let push_ld_map_fd = |out: &mut Vec<BpfInsn>, dst: u8, fd: i32| {
        out.push(BpfInsn::new(0x18, dst, 1, 0, fd));
        out.push(BpfInsn::new(0x00, 0, 0, 0, 0));
    };

    insns.push(BpfInsn::new(0x85, 0, 0, 0, 15));
    insns.push(BpfInsn::new(0xbc, 1, 0, 0, 0));
    exit_jumps.push(insns.len());
    insns.push(BpfInsn::new(0x55, 1, 0, 0, target_uid as i32));

    insns.push(BpfInsn::new(0x85, 0, 0, 0, 14));
    insns.push(BpfInsn::new(0xbc, 7, 0, 0, 0));
    insns.push(BpfInsn::new(0x63, 10, 7, -4, 0));

    insns.push(BpfInsn::new(0x85, 0, 0, 0, 5));
    insns.push(BpfInsn::new(0xbf, 8, 0, 0, 0));

    push_ld_map_fd(&mut insns, 1, ts_map_fd);
    insns.push(BpfInsn::new(0xbf, 2, 10, 0, 0));
    insns.push(BpfInsn::new(0x07, 2, 0, 0, -4));
    insns.push(BpfInsn::new(0x85, 0, 0, 0, 1));
    let insert_jmp = insns.len();
    insns.push(BpfInsn::new(0x15, 0, 0, 0, 0));
    insns.push(BpfInsn::new(0x79, 9, 0, 0, 0));
    insns.push(BpfInsn::new(0x7b, 0, 8, 0, 0));
    let compute_jmp = insns.len();
    insns.push(BpfInsn::new(0x05, 0, 0, 0, 0));

    let insert_idx = insns.len();
    insns.push(BpfInsn::new(0x7b, 10, 8, -16, 0));
    push_ld_map_fd(&mut insns, 1, ts_map_fd);
    insns.push(BpfInsn::new(0xbf, 2, 10, 0, 0));
    insns.push(BpfInsn::new(0x07, 2, 0, 0, -4));
    insns.push(BpfInsn::new(0xbf, 3, 10, 0, 0));
    insns.push(BpfInsn::new(0x07, 3, 0, 0, -16));
    insns.push(BpfInsn::new(0xb7, 4, 0, 0, 0));
    insns.push(BpfInsn::new(0x85, 0, 0, 0, 2));
    exit_jumps.push(insns.len());
    insns.push(BpfInsn::new(0x05, 0, 0, 0, 0));

    let compute_idx = insns.len();
    exit_jumps.push(insns.len());
    insns.push(BpfInsn::new(0x15, 9, 0, 0, 0));
    exit_jumps.push(insns.len());
    insns.push(BpfInsn::new(0x3d, 9, 8, 0, 0));
    insns.push(BpfInsn::new(0x1f, 8, 9, 0, 0));
    insns.push(BpfInsn::new(0xb7, 1, 0, 0, 999_999));
    exit_jumps.push(insns.len());
    insns.push(BpfInsn::new(0x3d, 1, 8, 0, 0));
    exit_jumps.push(insns.len());
    insns.push(BpfInsn::new(0x25, 8, 0, 0, 500_000_000));

    insns.push(BpfInsn::new(0x62, 10, 0, -4, 0));
    push_ld_map_fd(&mut insns, 1, ring_map_fd);
    insns.push(BpfInsn::new(0xbf, 2, 10, 0, 0));
    insns.push(BpfInsn::new(0x07, 2, 0, 0, -4));
    insns.push(BpfInsn::new(0x85, 0, 0, 0, 1));
    exit_jumps.push(insns.len());
    insns.push(BpfInsn::new(0x15, 0, 0, 0, 0));
    insns.push(BpfInsn::new(0x79, 6, 0, 0, 0));
    insns.push(BpfInsn::new(0xbf, 1, 6, 0, 0));
    insns.push(BpfInsn::new(0x07, 1, 0, 0, 1));
    insns.push(BpfInsn::new(0x7b, 0, 1, 0, 0));
    insns.push(BpfInsn::new(0x57, 6, 0, 0, (BPF_RING_SLOTS - 1) as i32));
    insns.push(BpfInsn::new(0x07, 6, 0, 0, BPF_RING_BASE_INDEX as i32));

    insns.push(BpfInsn::new(0x67, 7, 0, 0, 32));
    insns.push(BpfInsn::new(0x4f, 8, 7, 0, 0));

    insns.push(BpfInsn::new(0x63, 10, 6, -4, 0));
    push_ld_map_fd(&mut insns, 1, ring_map_fd);
    insns.push(BpfInsn::new(0xbf, 2, 10, 0, 0));
    insns.push(BpfInsn::new(0x07, 2, 0, 0, -4));
    insns.push(BpfInsn::new(0x85, 0, 0, 0, 1));
    exit_jumps.push(insns.len());
    insns.push(BpfInsn::new(0x15, 0, 0, 0, 0));
    insns.push(BpfInsn::new(0x7b, 0, 8, 0, 0));

    let exit_idx = insns.len();
    insns.push(BpfInsn::new(0xb7, 0, 0, 0, 0));
    insns.push(BpfInsn::new(0x95, 0, 0, 0, 0));

    insns[insert_jmp].off = (insert_idx as isize - insert_jmp as isize - 1) as i16;
    insns[compute_jmp].off = (compute_idx as isize - compute_jmp as isize - 1) as i16;
    for jmp_idx in exit_jumps {
        insns[jmp_idx].off = (exit_idx as isize - jmp_idx as isize - 1) as i16;
    }
    insns
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct EbpfSupport {
    pub supported: bool,
    pub reason: Option<String>,
    pub ringbuf_ok: bool,
    pub sched_switch_ok: bool,
}

pub fn resolve_queue_buffer_symbol(symbols: &[String]) -> Option<&'static str> {
    for &candidate in QUEUE_BUFFER_CANDIDATES {
        if symbols.iter().any(|s| s == candidate) {
            return Some(candidate);
        }
    }
    None
}

pub fn evaluate_support(
    arch_aarch64: bool,
    kernel_major_minor: Option<(u32, u32)>,
    bpf_syscall_ok: bool,
    ringbuf_map_ok: bool,
    sched_tracepoint_exists: bool,
) -> EbpfSupport {
    if !arch_aarch64 {
        return EbpfSupport {
            supported: false,
            reason: Some("eBPF FAS requires 64-bit ARM (aarch64)".to_string()),
            ringbuf_ok: false,
            sched_switch_ok: false,
        };
    }
    if let Some((maj, min)) = kernel_major_minor {
        if (maj, min) < (4, 14) {
            return EbpfSupport {
                supported: false,
                reason: Some(format!("kernel {maj}.{min} is older than 4.14 minimum")),
                ringbuf_ok: false,
                sched_switch_ok: false,
            };
        }
    }
    if !bpf_syscall_ok {
        return EbpfSupport {
            supported: false,
            reason: Some("BPF syscall unavailable or blocked by SELinux/CONFIG_BPF".to_string()),
            ringbuf_ok: false,
            sched_switch_ok: sched_tracepoint_exists,
        };
    }

    EbpfSupport {
        supported: true,
        reason: None,
        ringbuf_ok: ringbuf_map_ok,
        sched_switch_ok: sched_tracepoint_exists,
    }
}

pub fn parse_kernel_release(raw: &str) -> Option<(u32, u32)> {
    let (maj, min, _) = parse_kernel_version_triplet(raw)?;
    Some((maj, min))
}

pub fn parse_kernel_version_triplet(raw: &str) -> Option<(u32, u32, u32)> {
    let mut parts = raw.trim().split(|c: char| !c.is_ascii_digit());
    let major = parts.next()?.parse::<u32>().ok()?;
    let minor = parts.next()?.parse::<u32>().ok()?;
    let patch = parts
        .next()
        .and_then(|s| s.parse::<u32>().ok())
        .unwrap_or(0);
    Some((major, minor, patch))
}

pub fn linux_version_code_from_osrelease() -> u32 {
    fs::read_to_string("/proc/sys/kernel/osrelease")
        .ok()
        .and_then(|s| parse_kernel_version_triplet(&s))
        .map(|(maj, min, pat)| (maj << 16) | (min << 8) | pat.min(255))
        .unwrap_or(0)
}

#[cfg(target_arch = "aarch64")]
mod kernel_uprobe {
    use super::*;
    use std::ffi::CString;

    const SYS_BPF: libc::c_long = 280;
    const SYS_PERF_EVENT_OPEN: libc::c_long = 241;

    const BPF_MAP_CREATE: libc::c_int = 0;
    const BPF_MAP_LOOKUP_ELEM: libc::c_int = 1;
    const BPF_PROG_LOAD: libc::c_int = 5;

    const BPF_MAP_TYPE_HASH: u32 = 1;
    const BPF_MAP_TYPE_ARRAY: u32 = 2;
    const BPF_MAP_TYPE_PERCPU_ARRAY: u32 = 6;
    const BPF_MAP_TYPE_LRU_HASH: u32 = 9;
    const BPF_MAP_TYPE_RINGBUF: u32 = 27;
    const BPF_PROG_TYPE_KPROBE: u32 = 2;

    const PERF_TYPE_TRACEPOINT: u32 = 2;
    const PERF_ATTR_FLAG_INHERIT: u64 = 1 << 1;
    const PERF_FLAG_FD_CLOEXEC: libc::c_ulong = 1 << 3;
    const PERF_EVENT_IOC_ENABLE: libc::c_ulong = 0x0000_2400;
    const PERF_EVENT_IOC_SET_BPF: libc::c_ulong = 0x4004_2408;

    #[repr(C)]
    struct BpfAttrMapCreate {
        map_type: u32,
        key_size: u32,
        value_size: u32,
        max_entries: u32,
        map_flags: u32,
        inner_map_fd: u32,
        numa_node: u32,
        map_name: [u8; 16],
    }

    #[repr(C)]
    struct BpfAttrMapElem {
        map_fd: u32,
        _pad: u32,
        key: u64,
        value: u64,
        flags: u64,
    }

    #[repr(C)]
    struct BpfAttrProgLoad {
        prog_type: u32,
        insn_cnt: u32,
        insns: u64,
        license: u64,
        log_level: u32,
        log_size: u32,
        log_buf: u64,
        kern_version: u32,
        prog_flags: u32,
        prog_name: [u8; 16],
    }

    #[repr(C)]
    #[derive(Default, Clone, Copy)]
    struct PerfEventAttr {
        type_: u32,
        size: u32,
        config: u64,
        sample_period: u64,
        sample_type: u64,
        read_format: u64,
        flags: u64,
        wakeup_events: u32,
        bp_type: u32,
        config1: u64,
        config2: u64,
        branch_sample_type: u64,
        sample_regs_user: u64,
        sample_stack_user: u32,
        clockid: i32,
        sample_regs_intr: u64,
        aux_watermark: u32,
        sample_max_stack: u16,
        _reserved2: u16,
    }

    pub fn probe_maps() -> (bool, bool) {
        let array_attr = BpfAttrMapCreate {
            map_type: BPF_MAP_TYPE_ARRAY,
            key_size: 4,
            value_size: 8,
            max_entries: 1,
            map_flags: 0,
            inner_map_fd: 0,
            numa_node: 0,
            map_name: [0; 16],
        };
        let fd_array = unsafe {
            libc::syscall(
                SYS_BPF,
                BPF_MAP_CREATE,
                &array_attr as *const BpfAttrMapCreate,
                std::mem::size_of::<BpfAttrMapCreate>(),
            )
        };
        if fd_array < 0 {
            return (false, false);
        }
        unsafe {
            libc::close(fd_array as libc::c_int);
        }

        let rb_attr = BpfAttrMapCreate {
            map_type: BPF_MAP_TYPE_RINGBUF,
            key_size: 0,
            value_size: 0,
            max_entries: 4096,
            map_flags: 0,
            inner_map_fd: 0,
            numa_node: 0,
            map_name: [0; 16],
        };
        let fd_rb = unsafe {
            libc::syscall(
                SYS_BPF,
                BPF_MAP_CREATE,
                &rb_attr as *const BpfAttrMapCreate,
                std::mem::size_of::<BpfAttrMapCreate>(),
            )
        };
        let rb_ok = if fd_rb >= 0 {
            unsafe {
                libc::close(fd_rb as libc::c_int);
            }
            true
        } else {
            false
        };
        (true, rb_ok)
    }

    fn create_map(map_type: u32, key_size: u32, value_size: u32, max_entries: u32) -> i32 {
        let attr = BpfAttrMapCreate {
            map_type,
            key_size,
            value_size,
            max_entries,
            map_flags: 0,
            inner_map_fd: 0,
            numa_node: 0,
            map_name: [0; 16],
        };
        unsafe {
            libc::syscall(
                SYS_BPF,
                BPF_MAP_CREATE,
                &attr as *const BpfAttrMapCreate,
                std::mem::size_of::<BpfAttrMapCreate>(),
            ) as i32
        }
    }

    pub(super) fn read_pid_uid(pid: i32) -> Option<u32> {
        use std::os::unix::fs::MetadataExt;
        fs::metadata(format!("/proc/{pid}")).ok().map(|m| m.uid())
    }

    #[derive(Debug)]
    pub struct LiveUprobeSession {
        ts_map_fd: i32,
        ring_map_fd: i32,
        prog_fd: i32,
        perf_fds: Vec<i32>,
        tracefs_uprobe_event: Option<(String, String)>,
        target_uid: u32,
        system_wide: bool,
        possible_cpus: usize,
        last_seq_per_cpu: Vec<u64>,
        tid_counts: HashMap<u32, u64>,
        dominant_tid: Option<u32>,
    }

    impl LiveUprobeSession {
        pub fn is_system_wide_for_uid(&self, uid: u32) -> bool {
            self.system_wide && self.target_uid == uid
        }

        pub fn attach(libgui_path: &str, file_offset: u64, target_pid: i32) -> Result<Self, String> {
            let mut ts_map_fd = create_map(BPF_MAP_TYPE_LRU_HASH, 4, 8, BPF_TS_MAP_ENTRIES);
            if ts_map_fd < 0 {
                ts_map_fd = create_map(BPF_MAP_TYPE_HASH, 4, 8, BPF_TS_MAP_ENTRIES);
            }
            if ts_map_fd < 0 {
                return Err(format!(
                    "BPF_MAP_CREATE (ts_map) failed: {}",
                    std::io::Error::last_os_error()
                ));
            }

            let ring_map_fd = create_map(BPF_MAP_TYPE_PERCPU_ARRAY, 4, 8, BPF_STATE_MAP_ENTRIES);
            if ring_map_fd < 0 {
                let err = std::io::Error::last_os_error();
                unsafe {
                    libc::close(ts_map_fd);
                }
                return Err(format!("BPF_MAP_CREATE (ring_map) failed: {err}"));
            }

            let target_uid = read_pid_uid(target_pid).ok_or_else(|| {
                unsafe {
                    libc::close(ring_map_fd);
                    libc::close(ts_map_fd);
                }
                format!("failed to resolve UID for pid {target_pid}")
            })?;
            let insns = build_uprobe_kprobe_insns(target_uid, ts_map_fd, ring_map_fd);
            let license = b"Dual BSD/GPL\0";
            let mut log_buf = vec![0u8; 4096];
            let prog_attr = BpfAttrProgLoad {
                prog_type: BPF_PROG_TYPE_KPROBE,
                insn_cnt: insns.len() as u32,
                insns: insns.as_ptr() as u64,
                license: license.as_ptr() as u64,
                log_level: 1,
                log_size: log_buf.len() as u32,
                log_buf: log_buf.as_mut_ptr() as u64,
                kern_version: linux_version_code_from_osrelease(),
                prog_flags: 0,
                prog_name: [0; 16],
            };
            let prog_fd = unsafe {
                libc::syscall(
                    SYS_BPF,
                    BPF_PROG_LOAD,
                    &prog_attr as *const BpfAttrProgLoad,
                    std::mem::size_of::<BpfAttrProgLoad>(),
                )
            } as i32;
            if prog_fd < 0 {
                let errno = std::io::Error::last_os_error();
                let end = log_buf.iter().position(|&b| b == 0).unwrap_or(log_buf.len());
                let verifier_msg = String::from_utf8_lossy(&log_buf[..end]).trim().to_string();
                unsafe {
                    libc::close(ring_map_fd);
                    libc::close(ts_map_fd);
                }
                return Err(if verifier_msg.is_empty() {
                    format!("BPF_PROG_LOAD failed: {errno}")
                } else {
                    format!("BPF_PROG_LOAD failed ({errno}): {verifier_msg}")
                });
            }

            let possible_cpus = possible_cpu_count();
            match attach_uprobe_fds(libgui_path, file_offset, prog_fd, target_pid, target_uid) {
                Ok((perf_fds, tracefs_uprobe_event, system_wide)) => Ok(Self {
                    ts_map_fd,
                    ring_map_fd,
                    prog_fd,
                    perf_fds,
                    tracefs_uprobe_event,
                    target_uid,
                    system_wide,
                    possible_cpus,
                    last_seq_per_cpu: vec![0u64; possible_cpus],
                    tid_counts: HashMap::new(),
                    dominant_tid: None,
                }),
                Err(err) => {
                    unsafe {
                        libc::close(prog_fd);
                        libc::close(ring_map_fd);
                        libc::close(ts_map_fd);
                    }
                    Err(err)
                }
            }
        }

        pub fn drain_frames(&mut self) -> (Vec<u64>, u64) {
            let mut seqs = vec![0u64; self.possible_cpus];
            if !bpf_percpu_array_read_u64(self.ring_map_fd, 0, &mut seqs) {
                return (Vec::new(), 0);
            }

            let mut dropped = 0u64;
            let mut raw_batch: Vec<(u32, u64)> = Vec::new();
            let mut slot_cache: HashMap<u32, Vec<u64>> = HashMap::new();

            for cpu in 0..self.possible_cpus {
                let write_seq = seqs[cpu];
                let last_seq = self.last_seq_per_cpu[cpu];
                if write_seq <= last_seq {
                    continue;
                }
                let unread = write_seq - last_seq;
                let start_seq = if unread > BPF_RING_SLOTS {
                    dropped = dropped.saturating_add(unread - BPF_RING_SLOTS);
                    write_seq - BPF_RING_SLOTS
                } else {
                    last_seq
                };

                for seq in start_seq..write_seq {
                    let slot = BPF_RING_BASE_INDEX + ((seq & (BPF_RING_SLOTS - 1)) as u32);
                    let vals = slot_cache.entry(slot).or_insert_with(|| {
                        let mut buf = vec![0u64; self.possible_cpus];
                        let _ = bpf_percpu_array_read_u64(self.ring_map_fd, slot, &mut buf);
                        buf
                    });
                    let packed = vals[cpu];
                    let tid = (packed >> 32) as u32;
                    let delta_ns = packed & 0xFFFF_FFFF;
                    if tid != 0 && (1_000_000..=500_000_000).contains(&delta_ns) {
                        *self.tid_counts.entry(tid).or_insert(0) += 1;
                        raw_batch.push((tid, delta_ns));
                    }
                }
                self.last_seq_per_cpu[cpu] = write_seq;
            }

            if raw_batch.is_empty() {
                return (Vec::new(), dropped);
            }

            let mut best_tid = self.dominant_tid;
            let mut best_count = best_tid
                .and_then(|t| self.tid_counts.get(&t).copied())
                .unwrap_or(0);
            for (&tid, &count) in &self.tid_counts {
                if count > best_count {
                    best_count = count;
                    best_tid = Some(tid);
                }
            }
            self.dominant_tid = best_tid;

            let total_seen: u64 = self.tid_counts.values().copied().sum();
            if total_seen >= 120 {
                for count in self.tid_counts.values_mut() {
                    *count /= 2;
                }
                self.tid_counts.retain(|_, v| *v > 0);
            }

            let Some(chosen_tid) = best_tid else {
                return (Vec::new(), dropped);
            };
            let frames = raw_batch
                .into_iter()
                .filter_map(|(tid, delta_ns)| (tid == chosen_tid).then_some(delta_ns))
                .collect();
            (frames, dropped)
        }
    }

    impl Drop for LiveUprobeSession {
        fn drop(&mut self) {
            for &fd in &self.perf_fds {
                if fd >= 0 {
                    unsafe {
                        libc::close(fd);
                    }
                }
            }
            self.perf_fds.clear();
            if let Some((ref events_path, ref ev_name)) = self.tracefs_uprobe_event {
                let _ = fs::OpenOptions::new()
                    .append(true)
                    .open(events_path)
                    .and_then(|mut f| {
                        std::io::Write::write_all(&mut f, format!("-:uprobes/{ev_name}\n").as_bytes())
                    });
            }
            if self.prog_fd >= 0 {
                unsafe {
                    libc::close(self.prog_fd);
                }
                self.prog_fd = -1;
            }
            if self.ring_map_fd >= 0 {
                unsafe {
                    libc::close(self.ring_map_fd);
                }
                self.ring_map_fd = -1;
            }
            if self.ts_map_fd >= 0 {
                unsafe {
                    libc::close(self.ts_map_fd);
                }
                self.ts_map_fd = -1;
            }
        }
    }

    fn parse_cpu_list_max_plus_one(raw: &str) -> Option<usize> {
        let mut max_cpu: Option<usize> = None;
        for part in raw.trim().split(',') {
            let p = part.trim();
            if p.is_empty() {
                continue;
            }
            if let Some((_, hi)) = p.split_once('-') {
                if let Ok(h) = hi.trim().parse::<usize>() {
                    max_cpu = Some(max_cpu.map_or(h, |m| m.max(h)));
                }
            } else if let Ok(c) = p.parse::<usize>() {
                max_cpu = Some(max_cpu.map_or(c, |m| m.max(c)));
            }
        }
        max_cpu.map(|m| m + 1)
    }

    fn possible_cpu_count() -> usize {
        if let Ok(raw) = fs::read_to_string("/sys/devices/system/cpu/possible") {
            if let Some(count) = parse_cpu_list_max_plus_one(&raw) {
                return count.max(1);
            }
        }
        let conf = unsafe { libc::sysconf(libc::_SC_NPROCESSORS_CONF) };
        if conf > 0 {
            return conf as usize;
        }
        online_cpus().len().max(1)
    }

    fn online_cpus() -> Vec<i32> {
        if let Ok(raw) = fs::read_to_string("/sys/devices/system/cpu/online") {
            let mut cpus = Vec::new();
            for part in raw.trim().split(',') {
                if let Some((a, b)) = part.split_once('-') {
                    if let (Ok(lo), Ok(hi)) = (a.parse::<i32>(), b.parse::<i32>()) {
                        for c in lo..=hi {
                            cpus.push(c);
                        }
                    }
                } else if let Ok(c) = part.parse::<i32>() {
                    cpus.push(c);
                }
            }
            if !cpus.is_empty() {
                return cpus;
            }
        }
        vec![0]
    }

    fn uid_tids(target_uid: u32, fallback_tgid: i32) -> Vec<i32> {
        use std::os::unix::fs::MetadataExt;
        let mut tids = Vec::new();
        if let Ok(procs) = fs::read_dir("/proc") {
            for proc_entry in procs.flatten() {
                let Some(pid) = proc_entry
                    .file_name()
                    .to_str()
                    .and_then(|s| s.parse::<i32>().ok())
                else {
                    continue;
                };
                if pid <= 0 {
                    continue;
                }
                let ok_uid = fs::metadata(proc_entry.path())
                    .ok()
                    .map(|m| m.uid() == target_uid)
                    .unwrap_or(false);
                if !ok_uid {
                    continue;
                }
                if let Ok(tasks) = fs::read_dir(proc_entry.path().join("task")) {
                    for task_entry in tasks.flatten() {
                        if let Some(tid) = task_entry
                            .file_name()
                            .to_str()
                            .and_then(|s| s.parse::<i32>().ok())
                        {
                            if tid > 0 {
                                tids.push(tid);
                            }
                        }
                    }
                }
            }
        }
        if tids.is_empty() && fallback_tgid > 0 {
            tids.push(fallback_tgid);
        }
        tids.sort_unstable();
        tids.dedup();
        tids
    }

    fn attach_uprobe_fds(
        libgui_path: &str,
        file_offset: u64,
        prog_fd: i32,
        target_pid: i32,
        target_uid: u32,
    ) -> Result<(Vec<i32>, Option<(String, String)>, bool), String> {
        let cpus = online_cpus();

        if let Ok(raw_type) = fs::read_to_string("/sys/bus/event_source/devices/uprobe/type") {
            if let Ok(pmu_type) = raw_type.trim().parse::<u32>() {
                if let Ok(c_path) = CString::new(libgui_path) {
                    let mut attr = PerfEventAttr::default();
                    attr.type_ = pmu_type;
                    attr.size = std::mem::size_of::<PerfEventAttr>() as u32;
                    attr.config1 = c_path.as_ptr() as u64;
                    attr.config2 = file_offset;
                    if let Ok((fds, system_wide)) =
                        open_and_bind_system_or_uid(&attr, target_pid, target_uid, &cpus, prog_fd)
                    {
                        return Ok((fds, None, system_wide));
                    }
                }
            }
        }

        for trace_root in ["/sys/kernel/tracing", "/sys/kernel/debug/tracing"] {
            let events_file = format!("{trace_root}/uprobe_events");
            if !Path::new(&events_file).exists() {
                continue;
            }
            let ev_name = format!("lumina_fas_qb_{target_uid}");
            let del_cmd = format!("-:uprobes/{ev_name}\n");
            let _ = fs::OpenOptions::new()
                .append(true)
                .open(&events_file)
                .and_then(|mut f| std::io::Write::write_all(&mut f, del_cmd.as_bytes()));

            let reg_cmd = format!("p:uprobes/{ev_name} {libgui_path}:0x{file_offset:x}\n");
            let wrote = fs::OpenOptions::new()
                .append(true)
                .open(&events_file)
                .and_then(|mut f| std::io::Write::write_all(&mut f, reg_cmd.as_bytes()));
            if wrote.is_err() {
                continue;
            }
            let id_path = format!("{trace_root}/events/uprobes/{ev_name}/id");
            let event_id = fs::read_to_string(&id_path)
                .ok()
                .and_then(|s| s.trim().parse::<u64>().ok());
            if let Some(id) = event_id {
                let mut attr = PerfEventAttr::default();
                attr.type_ = PERF_TYPE_TRACEPOINT;
                attr.size = std::mem::size_of::<PerfEventAttr>() as u32;
                attr.config = id;
                if let Ok((fds, system_wide)) =
                    open_and_bind_system_or_uid(&attr, target_pid, target_uid, &cpus, prog_fd)
                {
                    return Ok((fds, Some((events_file, ev_name)), system_wide));
                }
            }
            let _ = fs::OpenOptions::new()
                .append(true)
                .open(&events_file)
                .and_then(|mut f| std::io::Write::write_all(&mut f, del_cmd.as_bytes()));
        }

        Err("failed to attach uprobe via PMU and tracefs uprobe_events".to_string())
    }

    fn open_and_bind_system_or_uid(
        base_attr: &PerfEventAttr,
        target_pid: i32,
        target_uid: u32,
        cpus: &[i32],
        prog_fd: i32,
    ) -> Result<(Vec<i32>, bool), String> {
        if let Ok(fds) = open_and_bind_perf_fds(base_attr, cpus, prog_fd) {
            if !fds.is_empty() {
                return Ok((fds, true));
            }
        }
        let tids = uid_tids(target_uid, target_pid);
        if !tids.is_empty() && tids.len() <= MAX_TARGET_TIDS {
            let mut inherit_attr = *base_attr;
            inherit_attr.flags |= PERF_ATTR_FLAG_INHERIT;
            if let Ok(fds) = open_and_bind_tids(&inherit_attr, &tids, prog_fd) {
                if !fds.is_empty() {
                    return Ok((fds, false));
                }
            }
            let plain_attr = *base_attr;
            if let Ok(fds) = open_and_bind_tids(&plain_attr, &tids, prog_fd) {
                if !fds.is_empty() {
                    return Ok((fds, false));
                }
            }
        }
        Err("failed to bind uprobe on CPUs and UID threads".to_string())
    }

    fn open_and_bind_tids(
        attr: &PerfEventAttr,
        tids: &[i32],
        prog_fd: i32,
    ) -> Result<Vec<i32>, String> {
        let mut fds = Vec::with_capacity(tids.len());
        for &tid in tids {
            let pfd = unsafe {
                libc::syscall(
                    SYS_PERF_EVENT_OPEN,
                    attr as *const PerfEventAttr,
                    tid,
                    -1i32,
                    -1i32,
                    PERF_FLAG_FD_CLOEXEC,
                )
            } as i32;
            if pfd < 0 {
                let err = std::io::Error::last_os_error();
                if err.raw_os_error() == Some(libc::ESRCH) {
                    continue;
                }
                for fd in fds {
                    unsafe {
                        libc::close(fd);
                    }
                }
                return Err(format!("perf_event_open failed on tid {tid}: {err}"));
            }
            let rc_set = unsafe { libc::ioctl(pfd, PERF_EVENT_IOC_SET_BPF as _, prog_fd) };
            let rc_en = unsafe { libc::ioctl(pfd, PERF_EVENT_IOC_ENABLE as _, 0) };
            if rc_set < 0 || rc_en < 0 {
                let err = std::io::Error::last_os_error();
                unsafe {
                    libc::close(pfd);
                }
                if err.raw_os_error() == Some(libc::ESRCH) {
                    continue;
                }
                for fd in fds {
                    unsafe {
                        libc::close(fd);
                    }
                }
                return Err(format!("PERF_EVENT_IOC_SET_BPF/ENABLE failed on tid {tid}: {err}"));
            }
            fds.push(pfd);
        }
        Ok(fds)
    }

    fn open_and_bind_perf_fds(
        attr: &PerfEventAttr,
        cpus: &[i32],
        prog_fd: i32,
    ) -> Result<Vec<i32>, String> {
        let mut fds = Vec::with_capacity(cpus.len());
        for &cpu in cpus {
            let pfd = unsafe {
                libc::syscall(
                    SYS_PERF_EVENT_OPEN,
                    attr as *const PerfEventAttr,
                    -1i32,
                    cpu,
                    -1i32,
                    PERF_FLAG_FD_CLOEXEC,
                )
            } as i32;
            if pfd < 0 {
                let err = std::io::Error::last_os_error();
                for fd in fds {
                    unsafe {
                        libc::close(fd);
                    }
                }
                return Err(format!("perf_event_open failed on cpu {cpu}: {err}"));
            }
            let rc_set = unsafe { libc::ioctl(pfd, PERF_EVENT_IOC_SET_BPF as _, prog_fd) };
            let rc_en = unsafe { libc::ioctl(pfd, PERF_EVENT_IOC_ENABLE as _, 0) };
            if rc_set < 0 || rc_en < 0 {
                let err = std::io::Error::last_os_error();
                unsafe {
                    libc::close(pfd);
                }
                for fd in fds {
                    unsafe {
                        libc::close(fd);
                    }
                }
                return Err(format!("PERF_EVENT_IOC_SET_BPF/ENABLE failed: {err}"));
            }
            fds.push(pfd);
        }
        Ok(fds)
    }

    fn bpf_percpu_array_read_u64(map_fd: i32, key: u32, out: &mut [u64]) -> bool {
        let attr = BpfAttrMapElem {
            map_fd: map_fd as u32,
            _pad: 0,
            key: &key as *const u32 as u64,
            value: out.as_mut_ptr() as u64,
            flags: 0,
        };
        let rc = unsafe {
            libc::syscall(
                SYS_BPF,
                BPF_MAP_LOOKUP_ELEM,
                &attr as *const BpfAttrMapElem,
                std::mem::size_of::<BpfAttrMapElem>(),
            )
        };
        rc == 0
    }
}

#[cfg(target_arch = "aarch64")]
fn probe_bpf_maps_aarch64() -> (bool, bool) {
    kernel_uprobe::probe_maps()
}

#[cfg(not(target_arch = "aarch64"))]
fn probe_bpf_maps_aarch64() -> (bool, bool) {
    (false, false)
}

fn sched_switch_tracepoint_exists() -> bool {
    [
        "/sys/kernel/tracing/events/sched/sched_switch",
        "/sys/kernel/debug/tracing/events/sched/sched_switch",
    ]
    .iter()
    .any(|p| Path::new(p).exists())
}

pub fn check_support() -> EbpfSupport {
    let arch_aarch64 = cfg!(target_arch = "aarch64");
    let kernel_ver = fs::read_to_string("/proc/sys/kernel/osrelease")
        .ok()
        .and_then(|s| parse_kernel_release(&s));
    let (bpf_ok, rb_ok) = if arch_aarch64 {
        probe_bpf_maps_aarch64()
    } else {
        (false, false)
    };
    let sched_ok = sched_switch_tracepoint_exists();
    evaluate_support(arch_aarch64, kernel_ver, bpf_ok, rb_ok, sched_ok)
}

/// Lightweight zero-`su` `/proc/<pid>/task/*/stat` sampler computing the heaviest thread CPU
/// utilization (`0.0..=1.0`) for `PidController` CPU-util assist.
#[derive(Debug, Default)]
pub struct ProcCpuSampler {
    tracked_pid: i32,
    prev_ticks: HashMap<i32, u64>,
    last_at: Option<Instant>,
    cached_util: Option<f64>,
}

impl ProcCpuSampler {
    pub fn reset(&mut self) {
        self.tracked_pid = 0;
        self.prev_ticks.clear();
        self.last_at = None;
        self.cached_util = None;
    }

    pub fn sample(&mut self, pid: i32) -> Option<f64> {
        if pid <= 0 {
            self.reset();
            return None;
        }
        if self.tracked_pid != pid {
            self.reset();
            self.tracked_pid = pid;
        }

        let now = Instant::now();
        if let Some(prev_at) = self.last_at {
            if now.saturating_duration_since(prev_at).as_millis() < 120 && self.cached_util.is_some()
            {
                return self.cached_util;
            }
        }

        let current_ticks = read_process_thread_ticks(pid)?;
        let result = if let Some(prev_at) = self.last_at {
            let elapsed_secs = now.saturating_duration_since(prev_at).as_secs_f64();
            if elapsed_secs >= 0.005 {
                let hz = clk_tck_hz();
                let mut max_delta_ticks = 0u64;
                for (&tid, &ticks) in &current_ticks {
                    if let Some(&old_ticks) = self.prev_ticks.get(&tid) {
                        max_delta_ticks = max_delta_ticks.max(ticks.saturating_sub(old_ticks));
                    }
                }
                let util = ((max_delta_ticks as f64) / (elapsed_secs * hz)).clamp(0.0, 1.0);
                Some(util)
            } else {
                self.cached_util
            }
        } else {
            None
        };

        self.prev_ticks = current_ticks;
        self.last_at = Some(now);
        self.cached_util = result;
        result
    }
}

fn clk_tck_hz() -> f64 {
    #[cfg(unix)]
    {
        let v = unsafe { libc::sysconf(libc::_SC_CLK_TCK) };
        if v > 0 {
            return v as f64;
        }
    }
    100.0
}

fn parse_tid_stat_ticks(raw: &str) -> Option<u64> {
    let close_paren = raw.rfind(')')?;
    let after = raw.get(close_paren + 1..)?.trim_start();
    // Fields after `(comm)`: [0]=state [1]=ppid ... [11]=utime [12]=stime
    let mut iter = after.split_whitespace();
    let utime = iter.nth(11)?.parse::<u64>().ok()?;
    let stime = iter.next()?.parse::<u64>().ok()?;
    Some(utime.saturating_add(stime))
}

fn read_process_thread_ticks(pid: i32) -> Option<HashMap<i32, u64>> {
    let task_dir = format!("/proc/{pid}/task");
    let entries = fs::read_dir(task_dir).ok()?;
    let mut map = HashMap::new();
    for entry in entries.flatten() {
        let Some(tid) = entry
            .file_name()
            .to_str()
            .and_then(|s| s.parse::<i32>().ok())
        else {
            continue;
        };
        if let Ok(stat) = fs::read_to_string(entry.path().join("stat")) {
            if let Some(ticks) = parse_tid_stat_ticks(&stat) {
                map.insert(tid, ticks);
            }
        }
    }
    (!map.is_empty()).then_some(map)
}

fn read_u16_le(bytes: &[u8], off: usize) -> Option<u16> {
    let slice = bytes.get(off..off + 2)?;
    Some(u16::from_le_bytes([slice[0], slice[1]]))
}

fn read_u32_le(bytes: &[u8], off: usize) -> Option<u32> {
    let slice = bytes.get(off..off + 4)?;
    Some(u32::from_le_bytes([slice[0], slice[1], slice[2], slice[3]]))
}

fn read_u64_le(bytes: &[u8], off: usize) -> Option<u64> {
    let slice = bytes.get(off..off + 8)?;
    Some(u64::from_le_bytes([
        slice[0], slice[1], slice[2], slice[3], slice[4], slice[5], slice[6], slice[7],
    ]))
}

/// Zero-dependency 64-bit little-endian ELF `.dynsym` extractor returning `(symbol_name, file_offset)`.
pub fn extract_elf64_dynsym_offsets(elf: &[u8]) -> Vec<(String, u64)> {
    const SHT_DYNSYM: u32 = 11;
    const PT_LOAD: u32 = 1;

    if elf.len() < 64 || &elf[0..4] != b"\x7FELF" || elf[4] != 2 || elf[5] != 1 {
        return Vec::new();
    }
    let Some(phoff) = read_u64_le(elf, 32).map(|v| v as usize) else {
        return Vec::new();
    };
    let Some(shoff) = read_u64_le(elf, 40).map(|v| v as usize) else {
        return Vec::new();
    };
    let Some(phentsize) = read_u16_le(elf, 54).map(|v| v as usize) else {
        return Vec::new();
    };
    let Some(phnum) = read_u16_le(elf, 56).map(|v| v as usize) else {
        return Vec::new();
    };
    let Some(shentsize) = read_u16_le(elf, 58).map(|v| v as usize) else {
        return Vec::new();
    };
    let Some(shnum) = read_u16_le(elf, 60).map(|v| v as usize) else {
        return Vec::new();
    };
    if shentsize < 64 || shnum == 0 {
        return Vec::new();
    }

    let mut load_segments: Vec<(u64, u64, u64)> = Vec::new();
    if phentsize >= 56 {
        for i in 0..phnum {
            let base = phoff.saturating_add(i.saturating_mul(phentsize));
            if read_u32_le(elf, base) == Some(PT_LOAD) {
                if let (Some(p_off), Some(p_vaddr), Some(p_memsz)) = (
                    read_u64_le(elf, base + 8),
                    read_u64_le(elf, base + 16),
                    read_u64_le(elf, base + 40),
                ) {
                    load_segments.push((p_vaddr, p_memsz, p_off));
                }
            }
        }
    }

    let mut out = Vec::new();
    for i in 0..shnum {
        let sh = shoff.saturating_add(i.saturating_mul(shentsize));
        if read_u32_le(elf, sh + 4) != Some(SHT_DYNSYM) {
            continue;
        }
        let Some(str_idx) = read_u32_le(elf, sh + 40).map(|v| v as usize) else {
            continue;
        };
        let Some(sym_off) = read_u64_le(elf, sh + 24).map(|v| v as usize) else {
            continue;
        };
        let Some(sym_size) = read_u64_le(elf, sh + 32).map(|v| v as usize) else {
            continue;
        };
        let entsize = read_u64_le(elf, sh + 56)
            .map(|v| v as usize)
            .unwrap_or(24)
            .max(24);
        if str_idx >= shnum {
            continue;
        }

        let str_sh = shoff.saturating_add(str_idx.saturating_mul(shentsize));
        let (Some(str_off), Some(str_size)) = (
            read_u64_le(elf, str_sh + 24).map(|v| v as usize),
            read_u64_le(elf, str_sh + 32).map(|v| v as usize),
        ) else {
            continue;
        };
        let Some(strtab) = elf.get(str_off..str_off.saturating_add(str_size)) else {
            continue;
        };

        let count = sym_size / entsize;
        for s_idx in 0..count {
            let entry = sym_off.saturating_add(s_idx.saturating_mul(entsize));
            let (Some(st_name), Some(st_shndx), Some(st_value)) = (
                read_u32_le(elf, entry).map(|v| v as usize),
                read_u16_le(elf, entry + 6),
                read_u64_le(elf, entry + 8),
            ) else {
                continue;
            };
            if st_name == 0 || st_shndx == 0 || st_value == 0 || st_name >= strtab.len() {
                continue;
            }
            let end = strtab[st_name..]
                .iter()
                .position(|&b| b == 0)
                .map(|rel| st_name + rel)
                .unwrap_or(strtab.len());
            let Ok(sym_name) = std::str::from_utf8(&strtab[st_name..end]) else {
                continue;
            };
            if sym_name.is_empty() {
                continue;
            }
            let clean_vaddr = st_value & !1u64;
            let file_off = load_segments
                .iter()
                .find(|&&(vaddr, memsz, _)| {
                    clean_vaddr >= vaddr && clean_vaddr < vaddr.saturating_add(memsz)
                })
                .map(|&(vaddr, _, p_off)| clean_vaddr - vaddr + p_off)
                .unwrap_or(clean_vaddr);
            out.push((sym_name.to_string(), file_off));
        }
    }
    out
}

pub fn resolve_libgui_uprobe_offset(elf: &[u8]) -> Result<(&'static str, u64), String> {
    let table = extract_elf64_dynsym_offsets(elf);
    if table.is_empty() {
        return Err("failed to parse ELF64 dynamic symbols from libgui.so".to_string());
    }
    let names: Vec<String> = table.iter().map(|(n, _)| n.clone()).collect();
    let chosen = resolve_queue_buffer_symbol(&names)
        .ok_or_else(|| "no known queueBuffer symbol found in libgui.so".to_string())?;
    let (_, offset) = table
        .into_iter()
        .find(|(n, _)| n == chosen)
        .ok_or_else(|| "resolved symbol offset missing".to_string())?;
    Ok((chosen, offset))
}

#[derive(Debug)]
pub struct FasEbpfHandle {
    support: EbpfSupport,
    attached_pid: Option<i32>,
    resolved_symbol: Option<&'static str>,
    resolved_offset: Option<u64>,
    fps_backend: FpsBackend,
    cpu_backend: CpuBackend,
    attach_errors: u64,
    dropped_events: u64,
    simulated_mode: bool,
    pending_frames_ns: VecDeque<u64>,
    simulated_cpu_util: Option<f64>,
    proc_cpu: ProcCpuSampler,
    failed_attach_backoff: Option<(i32, Instant, String)>,
    #[cfg(target_arch = "aarch64")]
    live_session: Option<kernel_uprobe::LiveUprobeSession>,
}

impl FasEbpfHandle {
    pub fn probe_system() -> Self {
        let support = check_support();
        Self {
            support,
            attached_pid: None,
            resolved_symbol: None,
            resolved_offset: None,
            fps_backend: FpsBackend::None,
            // Honestly report Proc CPU thread sampler until sched_switch BPF program is attached
            cpu_backend: CpuBackend::Proc,
            attach_errors: 0,
            dropped_events: 0,
            simulated_mode: false,
            pending_frames_ns: VecDeque::new(),
            simulated_cpu_util: None,
            proc_cpu: ProcCpuSampler::default(),
            failed_attach_backoff: None,
            #[cfg(target_arch = "aarch64")]
            live_session: None,
        }
    }

    pub fn simulated(support: EbpfSupport) -> Self {
        let cpu_backend = if support.supported && support.sched_switch_ok {
            CpuBackend::EbpfSched
        } else {
            CpuBackend::Proc
        };
        Self {
            support,
            attached_pid: None,
            resolved_symbol: Some(QUEUE_BUFFER_CANDIDATES[0]),
            resolved_offset: Some(0x1000),
            fps_backend: FpsBackend::None,
            cpu_backend,
            attach_errors: 0,
            dropped_events: 0,
            simulated_mode: true,
            pending_frames_ns: VecDeque::new(),
            simulated_cpu_util: None,
            proc_cpu: ProcCpuSampler::default(),
            failed_attach_backoff: None,
            #[cfg(target_arch = "aarch64")]
            live_session: None,
        }
    }

    pub fn clear_attach_backoff(&mut self) {
        self.failed_attach_backoff = None;
    }

    pub fn support(&self) -> &EbpfSupport {
        &self.support
    }

    pub fn attached_pid(&self) -> Option<i32> {
        self.attached_pid
    }

    pub fn fps_backend(&self) -> FpsBackend {
        self.fps_backend
    }

    pub fn cpu_backend(&self) -> CpuBackend {
        self.cpu_backend
    }

    pub fn attach_errors(&self) -> u64 {
        self.attach_errors
    }

    pub fn dropped_events(&self) -> u64 {
        self.dropped_events
    }

    pub fn push_simulated_frame_ns(&mut self, frametime_ns: u64) {
        self.pending_frames_ns.push_back(frametime_ns);
    }

    pub fn set_simulated_cpu_util(&mut self, util: Option<f64>) {
        self.simulated_cpu_util = util;
    }

    pub fn attach_pid(&mut self, pid: i32) -> Result<FpsBackend, String> {
        if pid <= 0 {
            self.attach_errors += 1;
            return Err("invalid PID for uprobe attach".to_string());
        }
        if self.attached_pid == Some(pid) && self.fps_backend != FpsBackend::None {
            return Ok(self.fps_backend);
        }
        #[cfg(target_arch = "aarch64")]
        if self.fps_backend != FpsBackend::None {
            if let Some(ref session) = self.live_session {
                if let Some(uid) = kernel_uprobe::read_pid_uid(pid) {
                    if session.is_system_wide_for_uid(uid) {
                        self.attached_pid = Some(pid);
                        self.failed_attach_backoff = None;
                        return Ok(self.fps_backend);
                    }
                }
            }
        }
        if self.attached_pid.is_some() {
            self.detach();
        }
        if let Some((failed_pid, retry_at, ref reason)) = self.failed_attach_backoff {
            if failed_pid == pid && Instant::now() < retry_at {
                return Err(reason.clone());
            }
        }

        if !self.support.supported {
            let reason = self
                .support
                .reason
                .clone()
                .unwrap_or_else(|| "kernel eBPF unsupported".to_string());
            self.attach_errors += 1;
            self.failed_attach_backoff = Some((
                pid,
                Instant::now() + std::time::Duration::from_millis(ATTACH_RETRY_COOLDOWN_MS),
                reason.clone(),
            ));
            return Err(reason);
        }

        if self.simulated_mode {
            let backend = if self.support.ringbuf_ok {
                FpsBackend::RingBuf
            } else {
                FpsBackend::Perf
            };
            self.failed_attach_backoff = None;
            self.attached_pid = Some(pid);
            self.fps_backend = backend;
            return Ok(backend);
        }

        #[cfg(target_arch = "aarch64")]
        {
            let offset = match (self.resolved_symbol, self.resolved_offset) {
                (Some(_), Some(off)) => off,
                _ => {
                    let elf_bytes = match fs::read(DEFAULT_LIBGUI_PATH) {
                        Ok(b) => b,
                        Err(e) => {
                            let msg = format!("failed to read {DEFAULT_LIBGUI_PATH}: {e}");
                            self.attach_errors += 1;
                            self.failed_attach_backoff = Some((
                                pid,
                                Instant::now()
                                    + std::time::Duration::from_millis(ATTACH_RETRY_COOLDOWN_MS),
                                msg.clone(),
                            ));
                            return Err(msg);
                        }
                    };
                    match resolve_libgui_uprobe_offset(&elf_bytes) {
                        Ok((sym, off)) => {
                            self.resolved_symbol = Some(sym);
                            self.resolved_offset = Some(off);
                            off
                        }
                        Err(e) => {
                            self.attach_errors += 1;
                            self.failed_attach_backoff = Some((
                                pid,
                                Instant::now()
                                    + std::time::Duration::from_millis(ATTACH_RETRY_COOLDOWN_MS),
                                e.clone(),
                            ));
                            return Err(e);
                        }
                    }
                }
            };
            let session =
                match kernel_uprobe::LiveUprobeSession::attach(DEFAULT_LIBGUI_PATH, offset, pid) {
                    Ok(sess) => sess,
                    Err(e) => {
                        self.attach_errors += 1;
                        self.failed_attach_backoff = Some((
                            pid,
                            Instant::now()
                                + std::time::Duration::from_millis(ATTACH_RETRY_COOLDOWN_MS),
                            e.clone(),
                        ));
                        return Err(e);
                    }
                };
            let chosen_backend = if self.support.ringbuf_ok {
                FpsBackend::RingBuf
            } else {
                FpsBackend::Perf
            };
            self.failed_attach_backoff = None;
            self.attached_pid = Some(pid);
            self.fps_backend = chosen_backend;
            self.live_session = Some(session);
            crate::log!(
                "[FAS] uprobe attached pid={} sym={} off=0x{:x}",
                pid,
                self.resolved_symbol.unwrap_or("-"),
                offset
            );
            Ok(chosen_backend)
        }

        #[cfg(not(target_arch = "aarch64"))]
        {
            let msg = "live kernel uprobe requires aarch64 Android target".to_string();
            self.attach_errors += 1;
            self.failed_attach_backoff = Some((
                pid,
                Instant::now() + std::time::Duration::from_millis(ATTACH_RETRY_COOLDOWN_MS),
                msg.clone(),
            ));
            Err(msg)
        }
    }

    pub fn detach(&mut self) {
        #[cfg(target_arch = "aarch64")]
        {
            self.live_session = None;
        }
        self.attached_pid = None;
        self.fps_backend = FpsBackend::None;
        self.pending_frames_ns.clear();
        self.proc_cpu.reset();
    }

    pub fn drain_frames_ns(&mut self) -> Vec<u64> {
        if self.simulated_mode {
            return self.pending_frames_ns.drain(..).collect();
        }
        #[cfg(target_arch = "aarch64")]
        if let Some(ref mut live) = self.live_session {
            let (frames, dropped) = live.drain_frames();
            self.dropped_events = self.dropped_events.saturating_add(dropped);
            return frames;
        }
        Vec::new()
    }

    pub fn sample_cpu_util_max(&mut self, pid: i32) -> Option<f64> {
        if self.simulated_mode {
            return self.simulated_cpu_util;
        }
        self.proc_cpu.sample(pid)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn resolves_queue_buffer_symbols_in_strict_android_version_priority() {
        let all = vec![
            "_ZN7android7Surface16hook_queueBufferEP13ANativeWindowP19ANativeWindowBufferi".to_string(),
            "_ZN7android7Surface11queueBufferERKNS_2spINS_13GraphicBufferEEERKNS1_INS_5FenceEEE".to_string(),
            "_ZN7android7Surface11queueBufferEONS_2spINS_13GraphicBufferEEEi".to_string(),
            "_ZN7android7Surface11queueBufferEP19ANativeWindowBufferi".to_string(),
        ];
        assert_eq!(
            resolve_queue_buffer_symbol(&all),
            Some("_ZN7android7Surface11queueBufferEP19ANativeWindowBufferi")
        );

        let a16 = vec![
            "_ZN7android7Surface16hook_queueBufferEP13ANativeWindowP19ANativeWindowBufferi".to_string(),
            "_ZN7android7Surface11queueBufferERKNS_2spINS_13GraphicBufferEEERKNS1_INS_5FenceEEE".to_string(),
            "_ZN7android7Surface11queueBufferEONS_2spINS_13GraphicBufferEEEi".to_string(),
        ];
        assert_eq!(
            resolve_queue_buffer_symbol(&a16),
            Some("_ZN7android7Surface11queueBufferEONS_2spINS_13GraphicBufferEEEi")
        );

        let a17 = vec![
            "_ZN7android7Surface16hook_queueBufferEP13ANativeWindowP19ANativeWindowBufferi".to_string(),
            "_ZN7android7Surface11queueBufferERKNS_2spINS_13GraphicBufferEEERKNS1_INS_5FenceEEE".to_string(),
        ];
        assert_eq!(
            resolve_queue_buffer_symbol(&a17),
            Some("_ZN7android7Surface11queueBufferERKNS_2spINS_13GraphicBufferEEERKNS1_INS_5FenceEEE")
        );

        let fallback = vec![
            "unrelated_symbol".to_string(),
            "_ZN7android7Surface16hook_queueBufferEP13ANativeWindowP19ANativeWindowBufferi".to_string(),
        ];
        assert_eq!(
            resolve_queue_buffer_symbol(&fallback),
            Some("_ZN7android7Surface16hook_queueBufferEP13ANativeWindowP19ANativeWindowBufferi")
        );

        let none = vec!["malloc".to_string(), "_ZN7android7Surface4lockEv".to_string()];
        assert_eq!(resolve_queue_buffer_symbol(&none), None);
    }

    #[test]
    fn evaluates_ebpf_support_across_arch_kernel_and_ringbuf_capabilities() {
        let non_arm64 = evaluate_support(false, Some((6, 1)), true, true, true);
        assert!(!non_arm64.supported);
        assert!(non_arm64.reason.as_deref().unwrap_or("").contains("aarch64"));

        let old_kernel = evaluate_support(true, Some((4, 9)), true, false, true);
        assert!(!old_kernel.supported);

        let no_bpf = evaluate_support(true, Some((5, 10)), false, false, true);
        assert!(!no_bpf.supported);

        let perf_only = evaluate_support(true, Some((5, 4)), true, false, true);
        assert!(perf_only.supported);
        assert!(!perf_only.ringbuf_ok);

        let full = evaluate_support(true, Some((6, 1)), true, true, true);
        assert!(full.supported);
        assert!(full.ringbuf_ok);
        assert!(full.reason.is_none());

        let host = check_support();
        if !cfg!(target_arch = "aarch64") {
            assert!(!host.supported);
        }
    }

    #[test]
    fn uprobe_bytecode_generator_resolves_all_exit_jumps_and_map_fds() {
        let insns = build_uprobe_kprobe_insns(4242, 10, 11);
        assert!(insns.len() >= 45);
        let exit_mov_idx = insns.len() - 2;
        assert_eq!(insns[exit_mov_idx], BpfInsn::new(0xb7, 0, 0, 0, 0));
        assert_eq!(insns[insns.len() - 1], BpfInsn::new(0x95, 0, 0, 0, 0));

        let mut ts_loads = 0;
        let mut ring_loads = 0;
        for (i, insn) in insns.iter().enumerate() {
            if insn.code == 0x18 {
                assert_eq!(insn.regs >> 4, 1);
                if insn.imm == 10 {
                    ts_loads += 1;
                } else if insn.imm == 11 {
                    ring_loads += 1;
                } else {
                    panic!("unexpected map fd: {}", insn.imm);
                }
            }
            if matches!(insn.code, 0x05 | 0x15 | 0x55 | 0x5d | 0x3d | 0x25) {
                let target = (i as isize) + 1 + (insn.off as isize);
                assert!(target > i as isize && (target as usize) < insns.len());
            }
        }
        assert_eq!(ts_loads, 2);
        assert_eq!(ring_loads, 2);
    }

    #[test]
    fn proc_cpu_sampler_reads_live_process_threads_and_honest_probe_system_backend() {
        let handle = FasEbpfHandle::probe_system();
        assert_eq!(handle.cpu_backend(), CpuBackend::Proc);

        let self_pid = std::process::id() as i32;
        let mut sampler = ProcCpuSampler::default();
        assert_eq!(sampler.sample(self_pid), None); // establishes baseline
        std::thread::sleep(std::time::Duration::from_millis(15));
        // Force refresh past 120ms throttle by backdating last_at
        sampler.last_at = Some(Instant::now() - std::time::Duration::from_millis(150));
        let util = sampler.sample(self_pid).expect("second sample yields util");
        assert!((0.0..=1.0).contains(&util));
    }

    #[test]
    fn parses_synthetic_elf64_dynsym_and_computes_uprobe_file_offset() {
        let sym_name = b"_ZN7android7Surface11queueBufferERKNS_2spINS_13GraphicBufferEEERKNS1_INS_5FenceEEE\0";
        let mut strtab = vec![0u8];
        let name_off = strtab.len() as u32;
        strtab.extend_from_slice(sym_name);

        let mut dynsym = vec![0u8; 48];
        dynsym[24..28].copy_from_slice(&name_off.to_le_bytes());
        dynsym[28] = 0x12;
        dynsym[30..32].copy_from_slice(&1u16.to_le_bytes());
        dynsym[32..40].copy_from_slice(&0x12340u64.to_le_bytes());

        let phoff = 64usize;
        let phentsize = 56usize;
        let str_off = phoff + phentsize;
        let sym_off = str_off + strtab.len();
        let shoff = sym_off + dynsym.len();
        let shentsize = 64usize;

        let mut elf = vec![0u8; shoff + 3 * shentsize];
        elf[0..4].copy_from_slice(b"\x7FELF");
        elf[4] = 2;
        elf[5] = 1;
        elf[6] = 1;
        elf[32..40].copy_from_slice(&(phoff as u64).to_le_bytes());
        elf[40..48].copy_from_slice(&(shoff as u64).to_le_bytes());
        elf[54..56].copy_from_slice(&(phentsize as u16).to_le_bytes());
        elf[56..58].copy_from_slice(&1u16.to_le_bytes());
        elf[58..60].copy_from_slice(&(shentsize as u16).to_le_bytes());
        elf[60..62].copy_from_slice(&3u16.to_le_bytes());

        elf[phoff..phoff + 4].copy_from_slice(&1u32.to_le_bytes());
        elf[phoff + 8..phoff + 16].copy_from_slice(&0x2000u64.to_le_bytes());
        elf[phoff + 16..phoff + 24].copy_from_slice(&0x10000u64.to_le_bytes());
        elf[phoff + 40..phoff + 48].copy_from_slice(&0x8000u64.to_le_bytes());

        elf[str_off..str_off + strtab.len()].copy_from_slice(&strtab);
        elf[sym_off..sym_off + dynsym.len()].copy_from_slice(&dynsym);

        let sh1 = shoff + shentsize;
        elf[sh1 + 4..sh1 + 8].copy_from_slice(&3u32.to_le_bytes());
        elf[sh1 + 24..sh1 + 32].copy_from_slice(&(str_off as u64).to_le_bytes());
        elf[sh1 + 32..sh1 + 40].copy_from_slice(&(strtab.len() as u64).to_le_bytes());

        let sh2 = shoff + 2 * shentsize;
        elf[sh2 + 4..sh2 + 8].copy_from_slice(&11u32.to_le_bytes());
        elf[sh2 + 24..sh2 + 32].copy_from_slice(&(sym_off as u64).to_le_bytes());
        elf[sh2 + 32..sh2 + 40].copy_from_slice(&(dynsym.len() as u64).to_le_bytes());
        elf[sh2 + 40..sh2 + 44].copy_from_slice(&1u32.to_le_bytes());
        elf[sh2 + 56..sh2 + 64].copy_from_slice(&24u64.to_le_bytes());

        let (matched, file_off) = resolve_libgui_uprobe_offset(&elf).expect("resolve synthetic elf");
        assert_eq!(matched, QUEUE_BUFFER_CANDIDATES[2]);
        assert_eq!(file_off, 0x4340);
    }
}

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
use std::collections::VecDeque;
use std::fs;
use std::path::{Path, PathBuf};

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
pub const DEFAULT_EBPF_OBJ_DIRS: &[&str] = &[
    "/data/adb/modules/lumina/ebpf",
    "/data/adb/modules/luminatweaks/ebpf",
    "/data/adb/.config/lumina/ebpf",
];

pub const OBJ_FPS_RINGBUF: &str = "fps_ringbuf.bpf.o";
pub const OBJ_FPS_PERF: &str = "fps_perf.bpf.o";
pub const OBJ_CPU_SCHED: &str = "cpu_sched.bpf.o";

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
    let mut parts = raw.trim().split(|c: char| !c.is_ascii_digit());
    let major = parts.next()?.parse::<u32>().ok()?;
    let minor = parts.next()?.parse::<u32>().ok()?;
    Some((major, minor))
}

#[cfg(target_arch = "aarch64")]
fn probe_bpf_maps_aarch64() -> (bool, bool) {
    // Minimal raw SYS_bpf (280 on aarch64) BPF_MAP_CREATE (cmd = 0) probe.
    // Closes created FDs immediately; never pins or leaves kernel objects behind.
    const SYS_BPF: libc::c_long = 280;
    const BPF_MAP_CREATE: libc::c_int = 0;
    const BPF_MAP_TYPE_ARRAY: u32 = 2;
    const BPF_MAP_TYPE_RINGBUF: u32 = 27;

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
    let ringbuf_ok = if fd_rb >= 0 {
        unsafe {
            libc::close(fd_rb as libc::c_int);
        }
        true
    } else {
        false
    };

    (true, ringbuf_ok)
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

    let mut load_segments: Vec<(u64, u64, u64)> = Vec::new(); // (vaddr, memsz, offset)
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
            // Strip ARM thumb/PAC low bit if any (AArch64 instructions are 4-byte aligned)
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
    obj_dir: Option<PathBuf>,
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
}

impl FasEbpfHandle {
    pub fn probe_system() -> Self {
        let support = check_support();
        let obj_dir = DEFAULT_EBPF_OBJ_DIRS
            .iter()
            .map(PathBuf::from)
            .find(|dir| dir.join(OBJ_FPS_PERF).exists() || dir.join(OBJ_FPS_RINGBUF).exists());

        let cpu_backend = if support.supported
            && support.sched_switch_ok
            && obj_dir
                .as_ref()
                .map(|d| d.join(OBJ_CPU_SCHED).exists())
                .unwrap_or(false)
        {
            CpuBackend::EbpfSched
        } else {
            CpuBackend::Proc
        };

        Self {
            support,
            obj_dir,
            attached_pid: None,
            resolved_symbol: None,
            resolved_offset: None,
            fps_backend: FpsBackend::None,
            cpu_backend,
            attach_errors: 0,
            dropped_events: 0,
            simulated_mode: false,
            pending_frames_ns: VecDeque::new(),
            simulated_cpu_util: None,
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
            obj_dir: None,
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
        }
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
        if self.attached_pid.is_some() {
            self.detach();
        }

        if !self.support.supported {
            self.attach_errors += 1;
            return Err(self
                .support
                .reason
                .clone()
                .unwrap_or_else(|| "kernel eBPF unsupported".to_string()));
        }

        if self.simulated_mode {
            let backend = if self.support.ringbuf_ok {
                FpsBackend::RingBuf
            } else {
                FpsBackend::Perf
            };
            self.attached_pid = Some(pid);
            self.fps_backend = backend;
            return Ok(backend);
        }

        let Some(ref dir) = self.obj_dir else {
            self.attach_errors += 1;
            return Err("separated lumina-ebpf .bpf.o objects not installed".to_string());
        };

        let elf_bytes = fs::read(DEFAULT_LIBGUI_PATH)
            .map_err(|e| {
                self.attach_errors += 1;
                format!("failed to read {DEFAULT_LIBGUI_PATH}: {e}")
            })?;
        let (sym, offset) = resolve_libgui_uprobe_offset(&elf_bytes).map_err(|e| {
            self.attach_errors += 1;
            e
        })?;

        let chosen_backend = if self.support.ringbuf_ok && dir.join(OBJ_FPS_RINGBUF).exists() {
            FpsBackend::RingBuf
        } else if dir.join(OBJ_FPS_PERF).exists() {
            FpsBackend::Perf
        } else {
            self.attach_errors += 1;
            return Err("neither fps_ringbuf.bpf.o nor fps_perf.bpf.o found".to_string());
        };

        self.resolved_symbol = Some(sym);
        self.resolved_offset = Some(offset);
        self.attached_pid = Some(pid);
        self.fps_backend = chosen_backend;
        Ok(chosen_backend)
    }

    pub fn detach(&mut self) {
        self.attached_pid = None;
        self.fps_backend = FpsBackend::None;
        self.pending_frames_ns.clear();
    }

    pub fn drain_frames_ns(&mut self) -> Vec<u64> {
        self.pending_frames_ns.drain(..).collect()
    }

    pub fn sample_cpu_util_max(&self) -> Option<f64> {
        self.simulated_cpu_util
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
    fn parses_synthetic_elf64_dynsym_and_computes_uprobe_file_offset() {
        // Build a minimal valid 64-bit LE ELF with 1 PT_LOAD (vaddr 0x10000, file offset 0x2000),
        // 1 SHT_STRTAB, and 1 SHT_DYNSYM containing Android 17 queueBuffer at vaddr 0x12340 -> file offset 0x4340.
        let sym_name = b"_ZN7android7Surface11queueBufferERKNS_2spINS_13GraphicBufferEEERKNS1_INS_5FenceEEE\0";
        let mut strtab = vec![0u8];
        let name_off = strtab.len() as u32;
        strtab.extend_from_slice(sym_name);

        let mut dynsym = vec![0u8; 48]; // sym[0] null + sym[1]
        dynsym[24..28].copy_from_slice(&name_off.to_le_bytes());
        dynsym[28] = 0x12; // STB_GLOBAL | STT_FUNC
        dynsym[30..32].copy_from_slice(&1u16.to_le_bytes()); // st_shndx = 1
        dynsym[32..40].copy_from_slice(&0x12340u64.to_le_bytes()); // st_value

        let phoff = 64usize;
        let phentsize = 56usize;
        let str_off = phoff + phentsize;
        let sym_off = str_off + strtab.len();
        let shoff = sym_off + dynsym.len();
        let shentsize = 64usize;

        let mut elf = vec![0u8; shoff + 3 * shentsize];
        elf[0..4].copy_from_slice(b"\x7FELF");
        elf[4] = 2; // 64-bit
        elf[5] = 1; // little-endian
        elf[6] = 1;
        elf[32..40].copy_from_slice(&(phoff as u64).to_le_bytes());
        elf[40..48].copy_from_slice(&(shoff as u64).to_le_bytes());
        elf[54..56].copy_from_slice(&(phentsize as u16).to_le_bytes());
        elf[56..58].copy_from_slice(&1u16.to_le_bytes()); // phnum = 1
        elf[58..60].copy_from_slice(&(shentsize as u16).to_le_bytes());
        elf[60..62].copy_from_slice(&3u16.to_le_bytes()); // shnum = 3 (null, strtab, dynsym)

        // PT_LOAD: p_type=1, p_offset=0x2000, p_vaddr=0x10000, p_memsz=0x8000
        elf[phoff..phoff + 4].copy_from_slice(&1u32.to_le_bytes());
        elf[phoff + 8..phoff + 16].copy_from_slice(&0x2000u64.to_le_bytes());
        elf[phoff + 16..phoff + 24].copy_from_slice(&0x10000u64.to_le_bytes());
        elf[phoff + 40..phoff + 48].copy_from_slice(&0x8000u64.to_le_bytes());

        elf[str_off..str_off + strtab.len()].copy_from_slice(&strtab);
        elf[sym_off..sym_off + dynsym.len()].copy_from_slice(&dynsym);

        // Section 1: SHT_STRTAB (3)
        let sh1 = shoff + shentsize;
        elf[sh1 + 4..sh1 + 8].copy_from_slice(&3u32.to_le_bytes());
        elf[sh1 + 24..sh1 + 32].copy_from_slice(&(str_off as u64).to_le_bytes());
        elf[sh1 + 32..sh1 + 40].copy_from_slice(&(strtab.len() as u64).to_le_bytes());

        // Section 2: SHT_DYNSYM (11), sh_link = 1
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

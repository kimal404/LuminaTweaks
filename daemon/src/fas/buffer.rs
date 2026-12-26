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

use std::collections::VecDeque;

pub const MIN_VALID_FRAMETIME_NS: u64 = 1_000_000; // 1 ms
pub const MAX_VALID_FRAMETIME_NS: u64 = 500_000_000; // 500 ms
pub const WARMUP_MIN_FRAMES: usize = 60;

pub const DEFAULT_HEAVY_FRAME_MS: f64 = 150.0;
pub const DEFAULT_LOADING_CUMULATIVE_MS: f64 = 2500.0;
pub const DEFAULT_LOADING_NORMAL_TOLERANCE: u32 = 3;

#[derive(Debug, Clone)]
pub struct FrameBuffer {
    samples_ns: VecDeque<u64>,
    capacity: usize,
    sum_ns: u128,
}

impl FrameBuffer {
    pub fn new(capacity: usize) -> Self {
        let cap = capacity.max(WARMUP_MIN_FRAMES);
        Self {
            samples_ns: VecDeque::with_capacity(cap),
            capacity: cap,
            sum_ns: 0,
        }
    }

    pub fn clear(&mut self) {
        self.samples_ns.clear();
        self.sum_ns = 0;
    }

    pub fn len(&self) -> usize {
        self.samples_ns.len()
    }

    pub fn is_empty(&self) -> bool {
        self.samples_ns.is_empty()
    }

    pub fn is_warm(&self) -> bool {
        self.samples_ns.len() >= WARMUP_MIN_FRAMES
    }

    pub fn push(&mut self, frametime_ns: u64) -> bool {
        if !(MIN_VALID_FRAMETIME_NS..=MAX_VALID_FRAMETIME_NS).contains(&frametime_ns) {
            return false;
        }
        if self.samples_ns.len() == self.capacity {
            if let Some(evicted) = self.samples_ns.pop_front() {
                self.sum_ns = self.sum_ns.saturating_sub(evicted as u128);
            }
        }
        self.samples_ns.push_back(frametime_ns);
        self.sum_ns = self.sum_ns.saturating_add(frametime_ns as u128);
        true
    }

    pub fn avg_frametime_ms(&self) -> Option<f64> {
        let count = self.samples_ns.len();
        if count == 0 || self.sum_ns == 0 {
            return None;
        }
        Some((self.sum_ns as f64) / (count as f64 * 1_000_000.0))
    }

    pub fn short_avg_frametime_ms(&self, window: usize) -> Option<f64> {
        let n = window.max(1).min(self.samples_ns.len());
        if n == 0 {
            return None;
        }
        let sum: u128 = self
            .samples_ns
            .iter()
            .rev()
            .take(n)
            .map(|&v| v as u128)
            .sum();
        if sum == 0 {
            return None;
        }
        Some((sum as f64) / (n as f64 * 1_000_000.0))
    }

    pub fn avg_fps(&self) -> Option<f64> {
        let avg_ms = self.avg_frametime_ms()?;
        if avg_ms <= 0.0 || !avg_ms.is_finite() {
            return None;
        }
        Some(1000.0 / avg_ms)
    }

    pub fn last_frametime_ms(&self) -> Option<f64> {
        self.samples_ns
            .back()
            .map(|&ns| (ns as f64) / 1_000_000.0)
    }
}

pub fn match_target_fps_top_down(avg_fps: f64, gears: &[u32]) -> Option<u32> {
    if !avg_fps.is_finite() || avg_fps <= 0.0 || gears.is_empty() {
        return None;
    }
    let mut sorted: Vec<u32> = gears.iter().copied().filter(|&g| g > 0).collect();
    if sorted.is_empty() {
        return None;
    }
    sorted.sort_unstable();
    sorted.dedup();

    let min_gear = sorted[0];
    let min_floor = (min_gear.saturating_sub(10).max(10)) as f64;
    if avg_fps < min_floor {
        return None;
    }

    for idx in (1..sorted.len()).rev() {
        let lower_gear = sorted[idx - 1] as f64;
        if avg_fps > lower_gear + 3.0 {
            return Some(sorted[idx]);
        }
    }
    Some(min_gear)
}

#[derive(Debug, Clone)]
pub struct LoadingGuard {
    heavy_threshold_ms: f64,
    cumulative_threshold_ms: f64,
    normal_tolerance: u32,
    cumulative_heavy_ms: f64,
    normal_streak: u32,
    loading: bool,
}

impl Default for LoadingGuard {
    fn default() -> Self {
        Self::new(
            DEFAULT_HEAVY_FRAME_MS,
            DEFAULT_LOADING_CUMULATIVE_MS,
            DEFAULT_LOADING_NORMAL_TOLERANCE,
        )
    }
}

impl LoadingGuard {
    pub fn new(
        heavy_threshold_ms: f64,
        cumulative_threshold_ms: f64,
        normal_tolerance: u32,
    ) -> Self {
        Self {
            heavy_threshold_ms: heavy_threshold_ms.max(50.0),
            cumulative_threshold_ms: cumulative_threshold_ms.max(500.0),
            normal_tolerance: normal_tolerance.max(1),
            cumulative_heavy_ms: 0.0,
            normal_streak: 0,
            loading: false,
        }
    }

    pub fn reset(&mut self) {
        self.cumulative_heavy_ms = 0.0;
        self.normal_streak = 0;
        self.loading = false;
    }

    pub fn is_loading(&self) -> bool {
        self.loading
    }

    pub fn update(&mut self, frametime_ms: f64) -> bool {
        if !frametime_ms.is_finite() || frametime_ms <= 0.0 {
            return self.loading;
        }
        if frametime_ms > self.heavy_threshold_ms {
            self.normal_streak = 0;
            self.cumulative_heavy_ms += frametime_ms;
            if self.cumulative_heavy_ms >= self.cumulative_threshold_ms {
                self.loading = true;
            }
        } else {
            self.normal_streak = self.normal_streak.saturating_add(1);
            if self.normal_streak >= self.normal_tolerance {
                self.loading = false;
                self.cumulative_heavy_ms = 0.0;
            }
        }
        self.loading
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn rejects_anomalous_frametimes_without_corrupting_sum() {
        let mut buf = FrameBuffer::new(120);
        assert!(!buf.push(0));
        assert!(!buf.push(999_999)); // < 1 ms
        assert!(!buf.push(500_000_001)); // > 500 ms
        assert!(!buf.push(u64::MAX));
        assert_eq!(buf.len(), 0);
        assert_eq!(buf.avg_fps(), None);
        assert_eq!(buf.last_frametime_ms(), None);

        assert!(buf.push(16_666_667));
        assert!(!buf.push(0));
        assert!(!buf.push(600_000_000));
        assert_eq!(buf.len(), 1);
        let fps = buf.avg_fps().expect("fps");
        assert!((fps - 60.0).abs() < 0.1);
    }

    #[test]
    fn warmup_requires_sixty_frames_and_evicts_cleanly() {
        let mut buf = FrameBuffer::new(64);
        for _ in 0..59 {
            assert!(buf.push(16_666_667));
        }
        assert!(!buf.is_warm());
        assert!(buf.push(16_666_667));
        assert!(buf.is_warm());

        for _ in 0..64 {
            assert!(buf.push(8_333_333));
        }
        assert_eq!(buf.len(), 64);
        let fps = buf.avg_fps().expect("fps after eviction");
        assert!((fps - 120.0).abs() < 0.2);
        let last_ms = buf.last_frametime_ms().expect("last ms");
        assert!((last_ms - 8.333333).abs() < 0.01);
    }

    #[test]
    fn top_down_target_fps_matcher_handles_gears_and_floor() {
        let gears = [30, 60, 90, 120];
        assert_eq!(match_target_fps_top_down(119.4, &gears), Some(120));
        assert_eq!(match_target_fps_top_down(130.0, &gears), Some(120));
        assert_eq!(match_target_fps_top_down(91.5, &gears), Some(90));
        assert_eq!(match_target_fps_top_down(88.5, &gears), Some(90));
        assert_eq!(match_target_fps_top_down(58.0, &gears), Some(60));
        assert_eq!(match_target_fps_top_down(24.0, &gears), Some(30));
        assert_eq!(match_target_fps_top_down(18.0, &gears), None);
        assert_eq!(match_target_fps_top_down(f64::NAN, &gears), None);
        assert_eq!(match_target_fps_top_down(60.0, &[]), None);
    }

    #[test]
    fn loading_guard_enters_at_cumulative_threshold_and_exits_after_three_normal_frames() {
        let mut guard = LoadingGuard::default();
        for _ in 0..12 {
            assert!(!guard.update(200.0));
        }
        assert!(guard.update(200.0));
        assert!(guard.is_loading());

        assert!(guard.update(16.6));
        assert!(guard.update(16.6));
        assert!(guard.is_loading());

        assert!(!guard.update(16.6));
        assert!(!guard.is_loading());
    }
}

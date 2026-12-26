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

use crate::fas::types::{ClusterSpec, ClusterTarget};
use std::collections::BTreeMap;

pub const DEFAULT_FREQ_HYSTERESIS: f64 = 0.015;

#[derive(Debug, Clone)]
struct NormalizedCluster {
    policy: i32,
    freqs_khz: Vec<u64>,
    exponent: f64,
}

#[derive(Debug, Clone)]
pub struct ClusterMapper {
    clusters: Vec<NormalizedCluster>,
    hysteresis: f64,
    last_opp_idx: BTreeMap<i32, usize>,
}

impl ClusterMapper {
    pub fn new(specs: Vec<ClusterSpec>, hysteresis: f64) -> Self {
        let max_cap = specs
            .iter()
            .map(|c| c.capacity.max(1))
            .max()
            .unwrap_or(1024) as f64;

        let mut clusters = Vec::with_capacity(specs.len());
        for mut spec in specs {
            spec.freqs_khz.retain(|&f| f > 0);
            spec.freqs_khz.sort_unstable();
            spec.freqs_khz.dedup();
            if spec.freqs_khz.is_empty() {
                continue;
            }
            let cap_ratio = ((spec.capacity.max(1) as f64) / max_cap).clamp(0.20, 1.0);
            // Higher-capacity (prime/big) cores draw disproportionately more power per MHz,
            // so give them a steeper exponent so little/big cores absorb light load first.
            let exponent = 0.85 + 0.55 * cap_ratio;
            clusters.push(NormalizedCluster {
                policy: spec.policy,
                freqs_khz: spec.freqs_khz,
                exponent,
            });
        }
        clusters.sort_by_key(|c| c.policy);

        Self {
            clusters,
            hysteresis: if hysteresis.is_finite() {
                hysteresis.clamp(0.0, 0.15)
            } else {
                DEFAULT_FREQ_HYSTERESIS
            },
            last_opp_idx: BTreeMap::new(),
        }
    }

    pub fn is_empty(&self) -> bool {
        self.clusters.is_empty()
    }

    pub fn reset_hysteresis(&mut self) {
        self.last_opp_idx.clear();
    }

    /// Maps `perf_index` to cluster targets while keeping `scaling_min_freq` at each cluster's
    /// lowest OPP so `schedutil` can drop straight to idle between frames.
    pub fn map_perf_index_max_only(&mut self, perf_index: f64) -> Vec<ClusterTarget> {
        let mut targets = self.map_perf_index(perf_index, usize::MAX);
        for target in &mut targets {
            if let Some(cluster) = self.clusters.iter().find(|c| c.policy == target.policy) {
                target.min_freq_khz = cluster.freqs_khz[0];
            }
        }
        targets
    }

    pub fn map_perf_index(&mut self, perf_index: f64, steps_below: usize) -> Vec<ClusterTarget> {
        let clamped_perf = if perf_index.is_finite() {
            perf_index.clamp(0.0, 1.0)
        } else {
            0.5
        };

        let mut out = Vec::with_capacity(self.clusters.len());
        for cluster in &self.clusters {
            let n = cluster.freqs_khz.len();
            if n == 1 {
                let only = cluster.freqs_khz[0];
                out.push(ClusterTarget {
                    policy: cluster.policy,
                    min_freq_khz: only,
                    max_freq_khz: only,
                });
                continue;
            }

            let weighted = clamped_perf.powf(cluster.exponent).clamp(0.0, 1.0);
            let denom = (n - 1) as f64;

            let target_idx = match self.last_opp_idx.get(&cluster.policy).copied() {
                None => ((weighted * denom).round() as usize).min(n - 1),
                Some(prev) => {
                    let mut idx = prev.min(n - 1);
                    while idx + 1 < n {
                        let up_boundary = ((idx as f64 + 0.5) / denom) + self.hysteresis;
                        if weighted > up_boundary {
                            idx += 1;
                        } else {
                            break;
                        }
                    }
                    while idx > 0 {
                        let down_boundary = ((idx as f64 - 0.5) / denom) - self.hysteresis;
                        if weighted < down_boundary {
                            idx -= 1;
                        } else {
                            break;
                        }
                    }
                    idx
                }
            };

            self.last_opp_idx.insert(cluster.policy, target_idx);
            let min_idx = target_idx.saturating_sub(steps_below);
            out.push(ClusterTarget {
                policy: cluster.policy,
                min_freq_khz: cluster.freqs_khz[min_idx],
                max_freq_khz: cluster.freqs_khz[target_idx],
            });
        }
        out
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::fas::types::ClusterSpec;

    fn sample_clusters() -> Vec<ClusterSpec> {
        vec![
            ClusterSpec {
                policy: 0,
                freqs_khz: vec![300_000, 600_000, 1_000_000, 1_400_000, 1_800_000],
                capacity: 320,
            },
            ClusterSpec {
                policy: 4,
                freqs_khz: vec![700_000, 1_200_000, 1_800_000, 2_400_000, 2_800_000],
                capacity: 768,
            },
            ClusterSpec {
                policy: 7,
                freqs_khz: vec![800_000, 1_500_000, 2_200_000, 2_800_000, 3_200_000],
                capacity: 1024,
            },
        ]
    }

    #[test]
    fn maps_perf_index_monotonic_and_respects_steps_below_without_underflow() {
        let mut mapper = ClusterMapper::new(sample_clusters(), 0.015);
        let low = mapper.map_perf_index(0.0, 2);
        assert_eq!(low.len(), 3);
        assert_eq!(low[0].min_freq_khz, 300_000);
        assert_eq!(low[0].max_freq_khz, 300_000);

        let mid = mapper.map_perf_index(0.55, 1);
        let high = mapper.map_perf_index(1.0, 1);
        for i in 0..3 {
            assert!(high[i].max_freq_khz >= mid[i].max_freq_khz);
            assert!(high[i].min_freq_khz <= high[i].max_freq_khz);
        }
        assert_eq!(high[2].max_freq_khz, 3_200_000);
        assert_eq!(high[2].min_freq_khz, 2_800_000);
    }

    #[test]
    fn hysteresis_prevents_flip_at_opp_boundary() {
        let specs = vec![ClusterSpec {
            policy: 0,
            freqs_khz: vec![1_000_000, 2_000_000, 3_000_000],
            capacity: 1024,
        }];
        let mut mapper = ClusterMapper::new(specs, 0.02);
        // With exponent 1.40: 0.82^1.40 ~= 0.757 > 0.75 -> index 2 (3 GHz)
        let top = mapper.map_perf_index(0.82, 0);
        assert_eq!(top[0].max_freq_khz, 3_000_000);

        // 0.805^1.40 ~= 0.738 is inside down hysteresis band (0.75 - 0.02 = 0.73) -> held
        let held = mapper.map_perf_index(0.805, 0);
        assert_eq!(held[0].max_freq_khz, 3_000_000);

        let down = mapper.map_perf_index(0.60, 0);
        assert_eq!(down[0].max_freq_khz, 2_000_000);

        // Max-only mapping keeps scaling_min_freq at the lowest idle OPP.
        let max_only = mapper.map_perf_index_max_only(0.95);
        assert_eq!(max_only[0].min_freq_khz, 1_000_000);
        assert_eq!(max_only[0].max_freq_khz, 3_000_000);
    }
}

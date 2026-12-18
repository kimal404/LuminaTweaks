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

package com.luminatweaks.data

import com.luminatweaks.util.RootUtil
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class BenchmarkPoint(
    val fps: Float,
    val frametimeMs: Float,
    val tempC: Float
)

data class BenchmarkSession(
    val id: String,
    val packageName: String,
    val mode: String,
    val profile: String,
    val backend: String,
    val targetHz: Int,
    val startMs: Long,
    val endMs: Long,
    val durationS: Long,
    val frames: Long,
    val avgFps: Float,
    val onePercentLow: Float,
    val minFps: Float,
    val avgFrametimeMs: Float,
    val jankCount: Int,
    val tempAvg: Float,
    val tempMax: Float,
    val timeline: List<BenchmarkPoint>,
    val battStart: Int = -1,
    val battEnd: Int = -1,
    val powerAvgW: Float = 0f
)

object BenchmarkRepository {
    private const val BENCHMARK_DIR = "/data/adb/.config/lumina/benchmarks"

    suspend fun loadSessions(): List<BenchmarkSession> = withContext(Dispatchers.IO) {
        val directFiles = runCatching {
            File(BENCHMARK_DIR)
                .takeIf { it.isDirectory && it.canRead() }
                ?.listFiles { f -> f.isFile && f.name.endsWith(".json") && f.canRead() }
                ?.toList()
        }.getOrNull()

        val rawJsonList = if (!directFiles.isNullOrEmpty()) {
            directFiles.mapNotNull { file -> runCatching { file.readText() }.getOrNull() }
        } else {
            val (ok, output) = RootUtil.runAsRootWithOutput(
                "for f in $BENCHMARK_DIR/*.json; do [ -f \"\$f\" ] || continue; cat \"\$f\"; printf '\\n---LUMINA_BENCH_SEP---\\n'; done"
            )
            if (!ok || output.isBlank()) {
                emptyList()
            } else {
                output.split("---LUMINA_BENCH_SEP---")
                    .map { it.trim() }
                    .filter { it.startsWith("{") }
            }
        }

        rawJsonList
            .mapNotNull { parseSession(it) }
            .sortedByDescending { it.startMs }
    }

    suspend fun deleteSession(id: String): Boolean = withContext(Dispatchers.IO) {
        val safeId = id.replace(Regex("[^a-zA-Z0-9._-]"), "")
        if (safeId.isBlank()) return@withContext false
        val path = "$BENCHMARK_DIR/$safeId.json"
        val directDeleted = runCatching { File(path).delete() }.getOrDefault(false)
        if (directDeleted) return@withContext true
        RootUtil.runAsRoot("rm -f '$path'")
        true
    }

    suspend fun clearAll(): Boolean = withContext(Dispatchers.IO) {
        RootUtil.runAsRoot("rm -f $BENCHMARK_DIR/*.json")
        true
    }

    private fun inferTargetHz(avgFps: Float): Int = when {
        avgFps > 148f -> 165
        avgFps > 125f -> 144
        avgFps > 95f -> 120
        avgFps > 65f -> 90
        else -> 60
    }

    private fun parseSession(raw: String): BenchmarkSession? = runCatching {
        val obj = JSONObject(raw)
        val arr = obj.optJSONArray("timeline")
        val timeline = ArrayList<BenchmarkPoint>(arr?.length() ?: 0)
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val pt = arr.optJSONArray(i) ?: continue
                if (pt.length() < 3) continue
                timeline.add(
                    BenchmarkPoint(
                        fps = pt.optInt(0, 0) / 10f,
                        frametimeMs = pt.optInt(1, 0) / 10f,
                        tempC = pt.optInt(2, 0) / 10f
                    )
                )
            }
        }
        val avgFps = obj.optDouble("avg_fps", 0.0).toFloat()
        val rawTargetHz = obj.optInt("target_hz", 0)
        val resolvedTargetHz = if (rawTargetHz >= 30) rawTargetHz else inferTargetHz(avgFps)

        BenchmarkSession(
            id = obj.optString("id", ""),
            packageName = obj.optString("package", ""),
            mode = obj.optString("mode", "manual"),
            profile = obj.optString("profile", "Balanced"),
            backend = obj.optString("backend", "unknown"),
            targetHz = resolvedTargetHz,
            startMs = obj.optLong("start_ms", 0L),
            endMs = obj.optLong("end_ms", 0L),
            durationS = obj.optLong("duration_s", 0L),
            frames = obj.optLong("frames", 0L),
            avgFps = avgFps,
            onePercentLow = obj.optDouble("one_percent_low", 0.0).toFloat(),
            minFps = obj.optDouble("min_fps", 0.0).toFloat(),
            avgFrametimeMs = obj.optDouble("avg_frametime_ms", 0.0).toFloat(),
            jankCount = obj.optInt("jank_count", 0),
            tempAvg = obj.optDouble("temp_avg", 0.0).toFloat(),
            tempMax = obj.optDouble("temp_max", 0.0).toFloat(),
            timeline = timeline,
            battStart = obj.optInt("batt_start", -1),
            battEnd = obj.optInt("batt_end", -1),
            powerAvgW = obj.optDouble("power_avg_w", 0.0).toFloat()
        )
    }.getOrNull()?.takeIf { it.id.isNotBlank() && it.packageName.isNotBlank() }
}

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

import android.util.JsonReader
import android.util.JsonToken
import com.luminatweaks.util.RootUtil
import java.io.File
import java.io.StringReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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

    @Volatile
    private var cachedSessions: List<BenchmarkSession>? = null

    fun peekCachedSessions(): List<BenchmarkSession>? = cachedSessions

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
                    .asSequence()
                    .map { it.trim() }
                    .filter { it.startsWith("{") }
                    .toList()
            }
        }

        val parsed = rawJsonList
            .mapNotNull { parseSession(it) }
            .sortedByDescending { it.startMs }
        cachedSessions = parsed
        parsed
    }

    suspend fun deleteSession(id: String): Boolean = withContext(Dispatchers.IO) {
        val safeId = id.replace(Regex("[^a-zA-Z0-9._-]"), "")
        if (safeId.isBlank()) return@withContext false
        cachedSessions = cachedSessions?.filterNot { it.id == id }
        val path = "$BENCHMARK_DIR/$safeId.json"
        val directDeleted = runCatching { File(path).delete() }.getOrDefault(false)
        if (directDeleted) return@withContext true
        RootUtil.runAsRoot("rm -f '$path'")
        true
    }

    suspend fun clearAll(): Boolean = withContext(Dispatchers.IO) {
        cachedSessions = emptyList()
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
        var id = ""
        var packageName = ""
        var mode = "manual"
        var profile = "Balanced"
        var backend = "unknown"
        var rawTargetHz = 0
        var startMs = 0L
        var endMs = 0L
        var durationS = 0L
        var frames = 0L
        var avgFps = 0f
        var onePercentLow = 0f
        var minFps = 0f
        var avgFrametimeMs = 0f
        var jankCount = 0
        var tempAvg = 0f
        var tempMax = 0f
        var battStart = -1
        var battEnd = -1
        var powerAvgW = 0f
        val timeline = ArrayList<BenchmarkPoint>(256)

        JsonReader(StringReader(raw)).use { reader ->
            reader.beginObject()
            while (reader.hasNext()) {
                val key = reader.nextName()
                if (reader.peek() == JsonToken.NULL) {
                    reader.skipValue()
                    continue
                }
                when (key) {
                    "id" -> id = reader.nextString()
                    "package" -> packageName = reader.nextString()
                    "mode" -> mode = reader.nextString()
                    "profile" -> profile = reader.nextString()
                    "backend" -> backend = reader.nextString()
                    "target_hz" -> rawTargetHz = reader.nextInt()
                    "start_ms" -> startMs = reader.nextLong()
                    "end_ms" -> endMs = reader.nextLong()
                    "duration_s" -> durationS = reader.nextLong()
                    "frames" -> frames = reader.nextLong()
                    "avg_fps" -> avgFps = reader.nextDouble().toFloat()
                    "one_percent_low" -> onePercentLow = reader.nextDouble().toFloat()
                    "min_fps" -> minFps = reader.nextDouble().toFloat()
                    "avg_frametime_ms" -> avgFrametimeMs = reader.nextDouble().toFloat()
                    "jank_count" -> jankCount = reader.nextInt()
                    "temp_avg" -> tempAvg = reader.nextDouble().toFloat()
                    "temp_max" -> tempMax = reader.nextDouble().toFloat()
                    "batt_start" -> battStart = reader.nextInt()
                    "batt_end" -> battEnd = reader.nextInt()
                    "power_avg_w" -> powerAvgW = reader.nextDouble().toFloat()
                    "timeline" -> {
                        reader.beginArray()
                        while (reader.hasNext()) {
                            reader.beginArray()
                            val fpsVal = if (reader.hasNext()) reader.nextInt() / 10f else 0f
                            val ftVal = if (reader.hasNext()) reader.nextInt() / 10f else 0f
                            val tempVal = if (reader.hasNext()) reader.nextInt() / 10f else 0f
                            while (reader.hasNext()) reader.skipValue()
                            reader.endArray()
                            timeline.add(BenchmarkPoint(fps = fpsVal, frametimeMs = ftVal, tempC = tempVal))
                        }
                        reader.endArray()
                    }
                    else -> reader.skipValue()
                }
            }
            reader.endObject()
        }

        val resolvedTargetHz = if (rawTargetHz >= 30) rawTargetHz else inferTargetHz(avgFps)
        BenchmarkSession(
            id = id,
            packageName = packageName,
            mode = mode,
            profile = profile,
            backend = backend,
            targetHz = resolvedTargetHz,
            startMs = startMs,
            endMs = endMs,
            durationS = durationS,
            frames = frames,
            avgFps = avgFps,
            onePercentLow = onePercentLow,
            minFps = minFps,
            avgFrametimeMs = avgFrametimeMs,
            jankCount = jankCount,
            tempAvg = tempAvg,
            tempMax = tempMax,
            timeline = timeline,
            battStart = battStart,
            battEnd = battEnd,
            powerAvgW = powerAvgW
        )
    }.getOrNull()?.takeIf { it.id.isNotBlank() && it.packageName.isNotBlank() }
}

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

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

enum class FasSchedulerMode(val wire: String) {
    STATIC("static"),
    FAS("fas");

    companion object {
        fun from(raw: String?): FasSchedulerMode = when (raw?.trim()?.lowercase()) {
            "fas", "adaptive" -> FAS
            else -> STATIC
        }
    }
}

enum class FasStatus {
    DISABLED,
    WAITING_GAME,
    ACTIVE_EBPF,
    ACTIVE_FALLBACK,
    PAUSED_FREEFORM,
    PAUSED_LOADING,
    KERNEL_UNSUPPORTED,
    BLACKLISTED;

    companion object {
        fun from(raw: String?): FasStatus = when (raw?.trim()?.lowercase()) {
            "waiting_game" -> WAITING_GAME
            "active_ebpf" -> ACTIVE_EBPF
            "active_fallback" -> ACTIVE_FALLBACK
            "paused_freeform" -> PAUSED_FREEFORM
            "paused_loading" -> PAUSED_LOADING
            "kernel_unsupported" -> KERNEL_UNSUPPORTED
            "blacklisted" -> BLACKLISTED
            else -> DISABLED
        }
    }
}

data class FasDiagnostics(
    val status: FasStatus = FasStatus.DISABLED,
    val fpsBackend: String = "none",
    val cpuBackend: String = "none",
    val targetFps: Int? = null,
    val perfIndex: Double = 0.0,
    val attachErrors: Long = 0L,
    val droppedEvents: Long = 0L,
    val governorClobbers: Long = 0L,
    val zeroFrameWarning: Boolean = false,
    val activePackage: String? = null,
    val note: String? = null
)

data class FasSnapshot(
    val mode: FasSchedulerMode = FasSchedulerMode.STATIC,
    val riskAccepted: Boolean = false,
    val status: FasStatus = FasStatus.DISABLED,
    val diag: FasDiagnostics = FasDiagnostics()
)

data class FasGameOverride(
    val enabled: Boolean = true,
    val targetFpsGears: List<Int> = DEFAULT_FAS_GEARS,
    val marginFps: Double = DEFAULT_FAS_MARGIN
)

data class FasConfig(
    val mode: FasSchedulerMode = FasSchedulerMode.STATIC,
    val riskAccepted: Boolean = false,
    val whitelist: Set<String> = emptySet(),
    val blacklist: Set<String> = emptySet(),
    val defaultGears: List<Int> = DEFAULT_FAS_GEARS,
    val defaultMarginFps: Double = DEFAULT_FAS_MARGIN,
    val coreTempThreshMc: Long = DEFAULT_FAS_TEMP_THRESH_MC,
    val freqRangeStepsBelow: Int = 1,
    val pollIntervalMs: Long = DEFAULT_FAS_POLL_MS,
    val defaultCpuCeil: Double = 1.0,
    val fallbackTargetFps: Int = 0,
    val overrides: Map<String, FasGameOverride> = emptyMap()
)

data class FasAppEntry(
    val packageName: String,
    val label: String,
    val isSystem: Boolean
)

val DEFAULT_FAS_GEARS: List<Int> = listOf(30, 60, 90, 120, 144)
const val DEFAULT_FAS_MARGIN: Double = 3.0
const val DEFAULT_FAS_TEMP_THRESH_MC: Long = 78_000L
const val DEFAULT_FAS_POLL_MS: Long = 150L

object FasRepository {
    private const val FAS_CONFIG_FILE = "fas.json"

    suspend fun getStatus(): FasSnapshot? {
        val raw = DaemonManager.sendIpc("GET_FAS_STATUS", 4)
        return parseSnapshot(raw)
    }

    suspend fun getConfig(): FasConfig {
        val raw = DaemonManager.readConfigFile(FAS_CONFIG_FILE, 4)
        return parseConfig(raw) ?: FasConfig()
    }

    suspend fun setMode(mode: FasSchedulerMode): Boolean =
        DaemonManager.sendIpc("SET_SCHEDULER_MODE ${mode.wire}", 4).contains("OK")

    suspend fun setRiskAccepted(accepted: Boolean): Boolean =
        DaemonManager.sendIpc("SET_FAS_CONSENT $accepted", 4).contains("OK")

    suspend fun setWhitelist(packageName: String, enabled: Boolean): Boolean {
        val clean = packageName.trim()
        if (clean.isEmpty() || clean.any { it.isWhitespace() }) return false
        val op = if (enabled) "add" else "remove"
        return DaemonManager.sendIpc("SET_FAS_WHITELIST $op $clean", 4).contains("OK")
    }

    suspend fun setBlacklist(packageName: String, blocked: Boolean): Boolean {
        val clean = packageName.trim()
        if (clean.isEmpty() || clean.any { it.isWhitespace() }) return false
        val op = if (blocked) "add" else "remove"
        return DaemonManager.sendIpc("SET_FAS_BLACKLIST $op $clean", 4).contains("OK")
    }

    suspend fun setTuning(
        coreTempThreshMc: Long? = null,
        defaultMarginFps: Double? = null,
        pollIntervalMs: Long? = null,
        defaultCpuCeil: Double? = null,
        fallbackTargetFps: Int? = null
    ): Boolean {
        val payload = JSONObject().apply {
            coreTempThreshMc?.let { put("core_temp_thresh_mc", it) }
            defaultMarginFps?.let { put("default_margin_fps", it.coerceIn(0.0, 10.0)) }
            pollIntervalMs?.let { put("poll_interval_ms", it.coerceIn(80L, 1_000L)) }
            defaultCpuCeil?.let { put("default_cpu_ceil", it.coerceIn(0.45, 1.0)) }
            fallbackTargetFps?.let { put("fallback_target_fps", if (it <= 0) 0 else it.coerceIn(24, 165)) }
        }.toString()
        return DaemonManager.sendIpc("SET_FAS_TUNING $payload", 4).contains("OK")
    }

    suspend fun setOverride(packageName: String, override: FasGameOverride?): Boolean {
        val clean = packageName.trim()
        if (clean.isEmpty() || clean.any { it.isWhitespace() }) return false
        val cmd = if (override == null) {
            "SET_FAS_OVERRIDE CLEAR $clean"
        } else {
            val payload = JSONObject().apply {
                put("package", clean)
                put("enabled", override.enabled)
                put("target_fps_gears", JSONArray(override.targetFpsGears.distinct().sorted()))
                put("margin_fps", override.marginFps.coerceIn(0.0, 10.0))
            }.toString()
            "SET_FAS_OVERRIDE $payload"
        }
        return DaemonManager.sendIpc(cmd, 4).contains("OK")
    }

    suspend fun loadInstalledApps(context: Context): List<FasAppEntry> =
        withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val apps = runCatching {
                pm.getInstalledApplications(PackageManager.GET_META_DATA)
            }.getOrDefault(emptyList())
            val selfPkg = context.packageName
            apps.asSequence()
                .filter { it.packageName != selfPkg }
                .map { info ->
                    val label = runCatching { info.loadLabel(pm).toString() }
                        .getOrDefault(info.packageName)
                        .trim()
                        .ifEmpty { info.packageName }
                    val isSys = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                        (info.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
                    FasAppEntry(
                        packageName = info.packageName,
                        label = label,
                        isSystem = isSys
                    )
                }
                .sortedWith(compareBy<FasAppEntry> { it.isSystem }.thenBy { it.label.lowercase() })
                .toList()
        }

    internal fun parseSnapshot(raw: String?): FasSnapshot? {
        if (raw.isNullOrBlank()) return null
        val jsonLine = raw.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.startsWith("{") && it.endsWith("}") }
            ?: return null
        return try {
            val root = JSONObject(jsonLine)
            val diagObj = root.optJSONObject("fas_diag") ?: JSONObject()
            val targetFps = if (diagObj.isNull("target_fps") || !diagObj.has("target_fps")) {
                null
            } else {
                diagObj.optInt("target_fps").takeIf { it > 0 }
            }
            val activePkg = if (diagObj.isNull("active_package")) {
                null
            } else {
                diagObj.optString("active_package").takeIf { it.isNotBlank() }
            }
            val note = if (diagObj.isNull("note")) {
                null
            } else {
                diagObj.optString("note").takeIf { it.isNotBlank() }
            }
            val status = FasStatus.from(root.optString("fas_status", diagObj.optString("status")))
            FasSnapshot(
                mode = FasSchedulerMode.from(root.optString("scheduler_mode")),
                riskAccepted = root.optBoolean("fas_risk_accepted", false),
                status = status,
                diag = FasDiagnostics(
                    status = status,
                    fpsBackend = diagObj.optString("fps_backend", "none"),
                    cpuBackend = diagObj.optString("cpu_backend", "none"),
                    targetFps = targetFps,
                    perfIndex = diagObj.optDouble("perf_index", 0.0).takeIf { it.isFinite() } ?: 0.0,
                    attachErrors = diagObj.optLong("attach_errors", 0L),
                    droppedEvents = diagObj.optLong("dropped_events", 0L),
                    governorClobbers = diagObj.optLong("governor_clobbers", 0L),
                    zeroFrameWarning = diagObj.optBoolean("zero_frame_warning", false),
                    activePackage = activePkg,
                    note = note
                )
            )
        } catch (_: Exception) {
            null
        }
    }

    internal fun parseConfig(raw: String?): FasConfig? {
        if (raw.isNullOrBlank()) return null
        return try {
            val root = JSONObject(raw)
            val wl = buildSet {
                val arr = root.optJSONArray("whitelist")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        arr.optString(i).trim().takeIf { it.isNotEmpty() }?.let(::add)
                    }
                }
            }
            val bl = buildSet {
                val arr = root.optJSONArray("blacklist")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        arr.optString(i).trim().takeIf { it.isNotEmpty() }?.let(::add)
                    }
                }
            }
            val defaultGears = parseIntList(root.optJSONArray("default_gears"))
                .ifEmpty { DEFAULT_FAS_GEARS }
            val overridesObj = root.optJSONObject("overrides")
            val overrides = buildMap {
                if (overridesObj != null) {
                    val keys = overridesObj.keys()
                    while (keys.hasNext()) {
                        val pkg = keys.next()
                        val item = overridesObj.optJSONObject(pkg) ?: continue
                        val gears = parseIntList(item.optJSONArray("target_fps_gears"))
                            .ifEmpty { defaultGears }
                        put(
                            pkg,
                            FasGameOverride(
                                enabled = item.optBoolean("enabled", true),
                                targetFpsGears = gears,
                                marginFps = item.optDouble("margin_fps", DEFAULT_FAS_MARGIN)
                                    .takeIf { it.isFinite() } ?: DEFAULT_FAS_MARGIN
                            )
                        )
                    }
                }
            }
            FasConfig(
                mode = FasSchedulerMode.from(root.optString("mode")),
                riskAccepted = root.optBoolean("risk_accepted", false),
                whitelist = wl,
                blacklist = bl,
                defaultGears = defaultGears,
                defaultMarginFps = root.optDouble("default_margin_fps", DEFAULT_FAS_MARGIN)
                    .takeIf { it.isFinite() } ?: DEFAULT_FAS_MARGIN,
                coreTempThreshMc = root.optLong("core_temp_thresh_mc", DEFAULT_FAS_TEMP_THRESH_MC),
                freqRangeStepsBelow = root.optInt("freq_range_steps_below", 1),
                pollIntervalMs = root.optLong("poll_interval_ms", DEFAULT_FAS_POLL_MS)
                    .coerceIn(80L, 1_000L),
                defaultCpuCeil = root.optDouble("default_cpu_ceil", 1.0)
                    .takeIf { it.isFinite() }?.coerceIn(0.45, 1.0) ?: 1.0,
                fallbackTargetFps = root.optInt("fallback_target_fps", 0).coerceAtLeast(0),
                overrides = overrides
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun parseIntList(arr: JSONArray?): List<Int> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val v = arr.optInt(i, 0)
                if (v > 0) add(v)
            }
        }.distinct().sorted()
    }
}

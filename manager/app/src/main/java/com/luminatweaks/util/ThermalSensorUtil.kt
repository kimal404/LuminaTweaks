package com.luminatweaks.util

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import java.io.File
import java.util.Locale
import kotlin.math.abs

enum class TempSensorSource(
    val key: String,
    val labelId: String,
    val labelEn: String,
    val shortLabel: String
) {
    OFF("off", "Mati", "Off", ""),
    BATTERY("battery", "Baterai", "Battery", "BAT"),
    CPU("cpu", "CPU", "CPU", "CPU"),
    GPU("gpu", "GPU", "GPU", "GPU"),
    SKIN("skin", "Body", "Skin", "SKIN");

    companion object {
        fun fromKey(key: String?): TempSensorSource =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: BATTERY
    }
}

/**
 * Compact sensor telemetry published by `luminad` to `sys.lumina.telemetry`:
 * `ts=<epoch_sec> clk=<mhz> bat=<c> cpu=<c> gpu=<c> skin=<c>`
 */
internal data class DaemonTelemetrySnapshot(
    val epochSec: Long,
    val cpuClockMhz: Int?,
    val temps: Map<TempSensorSource, Float>
)

internal fun parseDaemonTelemetry(raw: String?): DaemonTelemetrySnapshot? {
    if (raw.isNullOrBlank()) return null
    var epochSec = 0L
    var cpuClockMhz: Int? = null
    val temps = LinkedHashMap<TempSensorSource, Float>(4)

    for (token in raw.trim().split(Regex("\\s+"))) {
        val eq = token.indexOf('=')
        if (eq <= 0 || eq >= token.lastIndex) continue
        val key = token.substring(0, eq).lowercase(Locale.ROOT)
        val value = token.substring(eq + 1)
        when (key) {
            "ts" -> epochSec = value.toLongOrNull() ?: 0L
            "clk" -> cpuClockMhz = value.toIntOrNull()?.takeIf { it > 0 }
            "bat" -> value.toFloatOrNull()?.takeIf { it.isFinite() && it in 1f..125f }
                ?.let { temps[TempSensorSource.BATTERY] = it }
            "cpu" -> value.toFloatOrNull()?.takeIf { it.isFinite() && it in 1f..125f }
                ?.let { temps[TempSensorSource.CPU] = it }
            "gpu" -> value.toFloatOrNull()?.takeIf { it.isFinite() && it in 1f..125f }
                ?.let { temps[TempSensorSource.GPU] = it }
            "skin" -> value.toFloatOrNull()?.takeIf { it.isFinite() && it in 1f..125f }
                ?.let { temps[TempSensorSource.SKIN] = it }
        }
    }
    if (epochSec == 0L && cpuClockMhz == null && temps.isEmpty()) return null
    return DaemonTelemetrySnapshot(epochSec = epochSec, cpuClockMhz = cpuClockMhz, temps = temps)
}

/** Formats a daemon profile name into a concise overlay label (e.g. "Perf", "Balanced", "Saver"). */
internal fun formatOverlayProfileName(raw: String): String {
    val clean = raw.trim()
    if (clean.isEmpty()) return "Balanced"
    return when (clean.lowercase(Locale.ROOT)) {
        "performance", "perf" -> "Perf"
        "balanced", "balance" -> "Balanced"
        "powersave", "power_save", "battery", "saver", "eco" -> "Saver"
        "gaming", "game" -> "Game"
        else -> clean.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
    }
}

/**
 * Normalizes raw kernel thermal zone or battery temperature integers into degrees Celsius.
 * Returns null for invalid/sentinel values or readings outside a realistic device range.
 */
internal fun normalizeThermalTempC(raw: Int): Float? {
    if (raw == 0 || raw <= -40_000 || raw >= 150_000) return null
    val c = when {
        abs(raw) >= 1_000 -> raw / 1_000f
        abs(raw) >= 100 -> raw / 10f
        else -> raw.toFloat()
    }
    return if (c in 1f..125f) c else null
}

/**
 * Maps a Linux `/sys/class/thermal/thermal_zoneN/type` string to a sensor category and
 * selection priority (higher wins). Unrelated or ambiguous zones return null.
 */
internal fun thermalZonePriority(rawType: String): Pair<TempSensorSource, Int>? {
    val t = rawType.trim().lowercase(Locale.ROOT)
    if (t.isEmpty()) return null

    if (t.contains("modem") || t.contains("usb") || t.contains("flash") ||
        t.contains("cam") || t.contains("charger") || t.contains("chg") ||
        t.contains("wlan") || t.contains("wifi") || t.contains("pmic") ||
        t.contains("pm8") || t.contains("vbat") || t.contains("pa_therm") ||
        t.contains("pa-therm") || t.contains("xo_therm") || t.contains("xo-therm") ||
        t.contains("tsens_tz_sensor")
    ) {
        return null
    }

    return when {
        t.contains("mtktsbattery") || t.contains("battery") || t.contains("batt") ->
            TempSensorSource.BATTERY to 100
        t.contains("bms") ->
            TempSensorSource.BATTERY to 70

        t.contains("gpuss") || t.contains("gpu0") || t.contains("gpu-0") ||
            t.contains("gpu_therm") || t.contains("gpu-therm") || t.contains("mtktsgpu") ->
            TempSensorSource.GPU to 100
        t.contains("adreno") || t.contains("mali") || t.contains("kgsl") || t.contains("gpu") ->
            TempSensorSource.GPU to 75

        t.contains("skin") || t.contains("shell_front") || t.contains("shell_back") ||
            t.contains("shell_frame") || t.contains("shell") ->
            TempSensorSource.SKIN to 100
        t.contains("quiet-therm") || t.contains("quiet_therm") || t.contains("chassis") ||
            t.contains("surface") || t.contains("rear") || t.contains("front") ->
            TempSensorSource.SKIN to 85
        t.contains("board") ->
            TempSensorSource.SKIN to 50

        t.contains("mtktscpu") || t.contains("cpuss") || t.contains("cpu0") ||
            t.contains("cpu-0") || t.contains("cpu1") || t.contains("cpu-1") ||
            t.contains("cpu_therm") || t.contains("cpu-therm") ->
            TempSensorSource.CPU to 100
        t.contains("cluster") || t.contains("prime") || t.contains("little") ||
            t.contains("big") || t.contains("core") ->
            TempSensorSource.CPU to 85
        t.contains("mtktsap") || t.contains("ap_therm") || t.contains("ap-therm") ||
            t.contains("soc_therm") || t.contains("soc-therm") || t.contains("socd") ->
            TempSensorSource.CPU to 70
        t.contains("cpu") ->
            TempSensorSource.CPU to 60

        else -> null
    }
}

internal fun classifyThermalZoneType(rawType: String): TempSensorSource? =
    thermalZonePriority(rawType)?.first

object ThermalSensorReader {
    private const val TELEMETRY_PROP = "sys.lumina.telemetry"
    private const val TELEMETRY_FRESH_SEC = 35L
    private val batterySysfsPaths = listOf(
        "/sys/class/power_supply/battery/temp",
        "/sys/class/power_supply/bms/temp"
    )

    @Volatile
    private var cachedZones: Map<TempSensorSource, List<String>>? = null

    internal fun readDaemonSnapshot(): DaemonTelemetrySnapshot? =
        parseDaemonTelemetry(DeviceUtil.readSystemProperty(TELEMETRY_PROP))

    private fun isFresh(snapshot: DaemonTelemetrySnapshot): Boolean {
        if (snapshot.epochSec <= 0L) return true
        val nowSec = System.currentTimeMillis() / 1_000L
        return abs(nowSec - snapshot.epochSec) <= TELEMETRY_FRESH_SEC
    }

    private fun discoverZones(): Map<TempSensorSource, List<String>> {
        cachedZones?.let { return it }
        synchronized(this) {
            cachedZones?.let { return it }
            val candidates = linkedMapOf<TempSensorSource, MutableList<Triple<Int, Int, String>>>(
                TempSensorSource.BATTERY to mutableListOf(),
                TempSensorSource.CPU to mutableListOf(),
                TempSensorSource.GPU to mutableListOf(),
                TempSensorSource.SKIN to mutableListOf()
            )
            val base = File("/sys/class/thermal")
            val dirs = runCatching {
                base.listFiles { f -> f.isDirectory && f.name.startsWith("thermal_zone") }
            }.getOrNull().orEmpty()

            for (dir in dirs) {
                val zoneIdx = dir.name.removePrefix("thermal_zone").toIntOrNull() ?: Int.MAX_VALUE
                val typeFile = File(dir, "type")
                val tempFile = File(dir, "temp")
                if (!typeFile.canRead() || !tempFile.canRead()) continue
                val type = runCatching { typeFile.readText() }.getOrNull().orEmpty()
                val (source, priority) = thermalZonePriority(type) ?: continue
                val sample = readRawTemp(tempFile) ?: continue
                if (normalizeThermalTempC(sample) != null) {
                    candidates[source]?.add(Triple(priority, zoneIdx, tempFile.absolutePath))
                }
            }
            val result = candidates.mapValues { (_, list) ->
                list.sortedWith(compareByDescending<Triple<Int, Int, String>> { it.first }.thenBy { it.second })
                    .map { it.third }
            }
            cachedZones = result
            return result
        }
    }

    private fun readRawTemp(file: File): Int? = runCatching {
        if (!file.exists() || !file.canRead()) return@runCatching null
        file.readText().trim().toIntOrNull()
    }.getOrNull()

    fun isAvailable(source: TempSensorSource): Boolean = when (source) {
        TempSensorSource.OFF, TempSensorSource.BATTERY -> true
        TempSensorSource.CPU, TempSensorSource.GPU, TempSensorSource.SKIN -> {
            val daemon = readDaemonSnapshot()
            if (daemon != null && daemon.temps.containsKey(source)) {
                true
            } else {
                discoverZones()[source].orEmpty().isNotEmpty()
            }
        }
    }

    fun availableSources(): List<TempSensorSource> =
        TempSensorSource.entries.filter { isAvailable(it) }

    fun readCelsius(context: Context, source: TempSensorSource): Float? {
        if (source == TempSensorSource.OFF) return null
        val daemon = readDaemonSnapshot()
        if (daemon != null && isFresh(daemon)) {
            daemon.temps[source]?.let { return it }
        }
        return when (source) {
            TempSensorSource.OFF -> null
            TempSensorSource.BATTERY -> readBatteryCelsius(context)
            TempSensorSource.CPU, TempSensorSource.GPU, TempSensorSource.SKIN ->
                discoverZones()[source].orEmpty().firstNotNullOfOrNull { path ->
                    readRawTemp(File(path))?.let(::normalizeThermalTempC)
                }
        }
    }

    fun readLabel(context: Context, source: TempSensorSource): String {
        if (source == TempSensorSource.OFF) return ""
        val c = readCelsius(context, source) ?: return "--.-°C"
        return String.format(Locale.US, "%.1f°C", c)
    }

    /** Reads peak CPU frequency label (`3.3GHz`) from daemon telemetry first, then local sysfs. */
    fun readCpuClockLabel(): String {
        val daemon = readDaemonSnapshot()
        if (daemon != null && isFresh(daemon)) {
            val mhz = daemon.cpuClockMhz
            if (mhz != null && mhz > 0) {
                return String.format(Locale.US, "%.1fGHz", mhz / 1_000f)
            }
        }
        return try {
            val base = File("/sys/devices/system/cpu/cpufreq")
            val policies = base.listFiles { file ->
                file.isDirectory && file.name.startsWith("policy")
            }.orEmpty()
            val peakKhz = policies.mapNotNull { policyDir ->
                val raw = runCatching {
                    File(policyDir, "scaling_cur_freq").takeIf { it.canRead() }?.readText()?.trim()
                        ?: File(policyDir, "cpuinfo_cur_freq").takeIf { it.canRead() }?.readText()?.trim()
                }.getOrNull()
                raw?.toLongOrNull()?.takeIf { it > 0L }
            }.maxOrNull()
            if (peakKhz == null) "--GHz" else String.format(Locale.US, "%.1fGHz", peakKhz / 1_000_000f)
        } catch (_: Exception) {
            "--GHz"
        }
    }

    private fun readBatteryCelsius(context: Context): Float? {
        runCatching {
            val status = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val raw = status?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
            if (raw > 0) {
                val c = raw / 10f
                if (c in 1f..100f) return c
            }
        }
        for (path in batterySysfsPaths) {
            val raw = readRawTemp(File(path)) ?: continue
            normalizeThermalTempC(raw)?.let { return it }
        }
        return discoverZones()[TempSensorSource.BATTERY].orEmpty().firstNotNullOfOrNull { path ->
            readRawTemp(File(path))?.let(::normalizeThermalTempC)
        }
    }
}

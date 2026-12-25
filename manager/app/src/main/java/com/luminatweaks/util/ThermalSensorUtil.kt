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
    val labelEn: String
) {
    OFF("off", "Mati", "Off"),
    BATTERY("battery", "Baterai", "Battery"),
    CPU("cpu", "CPU", "CPU"),
    GPU("gpu", "GPU", "GPU"),
    SKIN("skin", "Body", "Skin");

    companion object {
        fun fromKey(key: String?): TempSensorSource =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: BATTERY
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
 * Classifies a Linux `/sys/class/thermal/thermal_zoneN/type` string into one of the
 * supported user-facing temperature sensor categories.
 */
internal fun classifyThermalZoneType(rawType: String): TempSensorSource? {
    val t = rawType.trim().lowercase(Locale.ROOT)
    if (t.isEmpty()) return null
    return when {
        t.contains("battery") || t.contains("batt") || t.contains("bms") -> TempSensorSource.BATTERY
        t.contains("gpu") || t.contains("adreno") || t.contains("mali") || t.contains("kgsl") -> TempSensorSource.GPU
        t.contains("skin") || t.contains("quiet") || t.contains("shell") || t.contains("chassis") ||
            t.contains("rear") || t.contains("surface") || t.contains("front") ||
            t.contains("xo-therm") || t.contains("xo_therm") || t.contains("pa_therm") ||
            t.contains("board") || t.contains("mtktsap") -> TempSensorSource.SKIN
        t.contains("cpu") || t.contains("cpuss") || t.contains("soc") || t.contains("cluster") ||
            t.contains("prime") || t.contains("little") || t.contains("big") ||
            t.contains("tsens_tz_sensor") || t.contains("mtktscpu") || t.contains("ap_therm") ||
            t.startsWith("ap") && t.contains("therm") -> TempSensorSource.CPU
        else -> null
    }
}

object ThermalSensorReader {
    private val batterySysfsPaths = listOf(
        "/sys/class/power_supply/battery/temp",
        "/sys/class/power_supply/bms/temp"
    )

    @Volatile
    private var cachedZones: Map<TempSensorSource, List<String>>? = null

    private fun discoverZones(): Map<TempSensorSource, List<String>> {
        cachedZones?.let { return it }
        synchronized(this) {
            cachedZones?.let { return it }
            val found = linkedMapOf<TempSensorSource, MutableList<String>>(
                TempSensorSource.BATTERY to mutableListOf(),
                TempSensorSource.CPU to mutableListOf(),
                TempSensorSource.GPU to mutableListOf(),
                TempSensorSource.SKIN to mutableListOf()
            )
            val base = File("/sys/class/thermal")
            val dirs = runCatching {
                base.listFiles { f -> f.isDirectory && f.name.startsWith("thermal_zone") }
            }.getOrNull().orEmpty()
                .sortedBy { it.name.removePrefix("thermal_zone").toIntOrNull() ?: Int.MAX_VALUE }

            for (dir in dirs) {
                val typeFile = File(dir, "type")
                val tempFile = File(dir, "temp")
                if (!typeFile.canRead() || !tempFile.canRead()) continue
                val type = runCatching { typeFile.readText() }.getOrNull().orEmpty()
                val source = classifyThermalZoneType(type) ?: continue
                val sample = readRawTemp(tempFile) ?: continue
                if (normalizeThermalTempC(sample) != null) {
                    found[source]?.add(tempFile.absolutePath)
                }
            }
            val result = found.mapValues { it.value.toList() }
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
        TempSensorSource.CPU, TempSensorSource.GPU, TempSensorSource.SKIN ->
            discoverZones()[source].orEmpty().isNotEmpty()
    }

    fun readCelsius(context: Context, source: TempSensorSource): Float? = when (source) {
        TempSensorSource.OFF -> null
        TempSensorSource.BATTERY -> readBatteryCelsius(context)
        TempSensorSource.CPU, TempSensorSource.GPU, TempSensorSource.SKIN ->
            discoverZones()[source].orEmpty().firstNotNullOfOrNull { path ->
                readRawTemp(File(path))?.let(::normalizeThermalTempC)
            }
    }

    fun readLabel(context: Context, source: TempSensorSource): String {
        if (source == TempSensorSource.OFF) return ""
        val c = readCelsius(context, source) ?: return "--.-°C"
        return String.format(Locale.US, "%.1f°C", c)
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

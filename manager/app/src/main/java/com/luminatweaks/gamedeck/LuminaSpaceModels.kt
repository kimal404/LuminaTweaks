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

package com.luminatweaks.gamedeck

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.drawable.Drawable
import android.os.BatteryManager
import android.os.Build
import android.os.SystemClock
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.luminatweaks.util.RootUtil
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private const val SPACE_PREFS = "lumina_space_prefs"
private const val KEY_SAVED_GAMES = "saved_game_packages"

internal sealed interface SpaceViewMode {
    data object Stage : SpaceViewMode
    data object Library : SpaceViewMode
    data object Settings : SpaceViewMode
    data class AppSettings(
        val app: SpaceGameItem,
        val returnToLibrary: Boolean
    ) : SpaceViewMode
}

internal data class SpacePreloadData(
    val allApps: List<SpaceGameItem>,
    val games: List<SpaceGameItem>,
    val appConfigs: Map<String, SpaceAppConfig>,
    val accentCache: Map<String, Color>
)

internal data class SpaceGameItem(
    val packageName: String,
    val label: String,
    val icon: Drawable?,
    val isGame: Boolean = false
)

internal data class SpaceTelemetry(
    val timeText: String = "--:--",
    val batteryPct: Int = 0,
    val batteryVoltageV: Float = 0f,
    val isCharging: Boolean = false,
    val tempC: Float = 0f,
    val ramUsedGb: Float = 0f,
    val ramTotalGb: Float = 0f,
    val ramPercent: Float = 0f
)

internal data class SpaceHomeModuleState(
    val isChecking: Boolean = true,
    val isRootGranted: Boolean = true,
    val isModuleInstalled: Boolean = true,
    val isRebootRequired: Boolean = false,
    val daemonPid: String? = null,
    val currentProfile: String = "",
    val batteryTempText: String = "--°C"
)

internal data class SpacePalette(
    val panel: Color,
    val panelHigh: Color,
    val panelHighest: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color
)

@Composable
internal fun rememberSpacePalette(): SpacePalette {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.background.luminance() < 0.5f
    return remember(scheme, isDark) {
        if (isDark) {
            SpacePalette(
                panel = scheme.surfaceContainerLow.copy(alpha = 0.66f),
                panelHigh = scheme.surfaceContainerHigh.copy(alpha = 0.84f),
                panelHighest = scheme.surfaceContainerHighest.copy(alpha = 0.96f),
                onSurface = scheme.onSurface,
                onSurfaceVariant = scheme.onSurfaceVariant,
                primary = scheme.primary,
                onPrimary = scheme.onPrimary,
                primaryContainer = scheme.primaryContainer,
                onPrimaryContainer = scheme.onPrimaryContainer
            )
        } else {
            SpacePalette(
                panel = Color(0x9E0E131D),
                panelHigh = Color(0xD6151C28),
                panelHighest = Color(0xF51F2736),
                onSurface = Color(0xFFF2F5FB),
                onSurfaceVariant = Color(0xFFB4BDCB),
                primary = scheme.primary,
                onPrimary = scheme.onPrimary,
                primaryContainer = scheme.primaryContainer,
                onPrimaryContainer = scheme.onPrimaryContainer
            )
        }
    }
}

internal object LuminaSpaceStore {
    fun loadPackages(context: Context): List<String> {
        val prefs = context.getSharedPreferences(SPACE_PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_SAVED_GAMES, null) ?: return emptyList()
        return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    }

    fun savePackages(context: Context, packages: List<String>) {
        context.getSharedPreferences(SPACE_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SAVED_GAMES, packages.distinct().joinToString(","))
            .apply()
    }

    fun hasInitialized(context: Context): Boolean {
        return context.getSharedPreferences(SPACE_PREFS, Context.MODE_PRIVATE)
            .contains(KEY_SAVED_GAMES)
    }
}

internal fun extractDominantAccent(drawable: Drawable?, fallback: Color): Color {
    if (drawable == null) return fallback
    return runCatching {
        val sampleSize = 24
        val bitmap = Bitmap.createBitmap(sampleSize, sampleSize, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(bitmap)
        drawable.setBounds(0, 0, sampleSize, sampleSize)
        drawable.draw(canvas)

        val pixels = IntArray(sampleSize * sampleSize)
        bitmap.getPixels(pixels, 0, sampleSize, 0, 0, sampleSize, sampleSize)
        bitmap.recycle()

        val hsv = FloatArray(3)
        val hueBuckets = FloatArray(36)
        val satSums = FloatArray(36)
        val valSums = FloatArray(36)
        val counts = IntArray(36)

        for (pixel in pixels) {
            val alpha = AndroidColor.alpha(pixel)
            if (alpha < 180) continue
            AndroidColor.colorToHSV(pixel, hsv)
            val s = hsv[1]
            val v = hsv[2]
            if (s < 0.22f || v < 0.20f) continue
            val bucket = ((hsv[0] / 10f).toInt()).coerceIn(0, 35)
            val weight = s * (0.4f + v * 0.6f)
            hueBuckets[bucket] += weight
            satSums[bucket] += s
            valSums[bucket] += v
            counts[bucket] += 1
        }

        var bestBucket = -1
        var bestWeight = 0f
        for (i in 0 until 36) {
            if (hueBuckets[i] > bestWeight) {
                bestWeight = hueBuckets[i]
                bestBucket = i
            }
        }

        if (bestBucket < 0 || counts[bestBucket] == 0) {
            fallback
        } else {
            val hue = bestBucket * 10f + 5f
            val avgSat = (satSums[bestBucket] / counts[bestBucket]).coerceIn(0.42f, 0.76f)
            val avgVal = (valSums[bestBucket] / counts[bestBucket]).coerceIn(0.76f, 0.94f)
            Color(AndroidColor.HSVToColor(floatArrayOf(hue, avgSat, avgVal)))
        }
    }.getOrDefault(fallback)
}

internal fun readSpaceTelemetry(context: Context): SpaceTelemetry {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val memInfo = ActivityManager.MemoryInfo()
    am?.getMemoryInfo(memInfo)
    val totalBytes = memInfo.totalMem.coerceAtLeast(1L)
    val availBytes = memInfo.availMem.coerceIn(0L, totalBytes)
    val usedBytes = totalBytes - availBytes
    val bytesPerGb = 1024f * 1024f * 1024f
    val ramTotalGb = totalBytes / bytesPerGb
    val ramUsedGb = usedBytes / bytesPerGb
    val ramPercent = (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)

    val intent = runCatching {
        context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }.getOrNull()
    val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val pct = if (level >= 0 && scale > 0) {
        ((level * 100f) / scale.toFloat()).roundToInt().coerceIn(0, 100)
    } else {
        0
    }
    val voltageMv = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
    val voltageV = if (voltageMv > 100) voltageMv / 1000f else voltageMv.toFloat()
    val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
        status == BatteryManager.BATTERY_STATUS_FULL
    val tempTenth = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
    val tempC = if (tempTenth > 0) tempTenth / 10f else 0f
    val timeText = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

    return SpaceTelemetry(
        timeText = timeText,
        batteryPct = pct,
        batteryVoltageV = voltageV,
        isCharging = isCharging,
        tempC = tempC,
        ramUsedGb = ramUsedGb,
        ramTotalGb = ramTotalGb,
        ramPercent = ramPercent
    )
}

internal suspend fun checkSpaceRootAccess(): Boolean {
    if (runCatching { RootUtil.checkRootAccess() }.getOrDefault(false)) {
        return true
    }
    return runCatching {
        val process = ProcessBuilder("su", "-c", "id")
            .redirectErrorStream(true)
            .start()
        val output = process.inputStream.bufferedReader().use { it.readText() }
        val exitCode = process.waitFor()
        exitCode == 0 && output.contains("uid=0")
    }.getOrDefault(false)
}

internal fun formatSpaceUptime(): String {
    val totalSec = (SystemClock.elapsedRealtime() / 1000L).coerceAtLeast(0L)
    val hours = totalSec / 3600L
    val minutes = (totalSec % 3600L) / 60L
    val seconds = totalSec % 60L
    return "${hours}h ${minutes}m ${seconds}s"
}

internal fun loadLaunchableApps(context: Context): List<SpaceGameItem> {
    val pm = context.packageManager
    val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
        addCategory(Intent.CATEGORY_LAUNCHER)
    }
    val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0))
    } else {
        @Suppress("DEPRECATION")
        pm.queryIntentActivities(launcherIntent, 0)
    }
    return resolved
        .mapNotNull { info ->
            val activityInfo = info.activityInfo ?: return@mapNotNull null
            val pkg = activityInfo.packageName ?: return@mapNotNull null
            if (pkg == context.packageName) return@mapNotNull null
            val appInfo = activityInfo.applicationInfo
            val isGameCategory = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                appInfo.category == ApplicationInfo.CATEGORY_GAME
            @Suppress("DEPRECATION")
            val isLegacyGame = (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0
            val label = info.loadLabel(pm)?.toString()?.trim().orEmpty().ifEmpty { pkg }
            val icon = runCatching { info.loadIcon(pm) }.getOrNull()
            SpaceGameItem(
                packageName = pkg,
                label = label,
                icon = icon,
                isGame = isGameCategory || isLegacyGame
            )
        }
        .distinctBy { it.packageName }
        .sortedBy { it.label.lowercase(Locale.ROOT) }
}

internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

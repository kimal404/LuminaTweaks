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
import android.app.ActivityOptions
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.media.AudioManager
import android.app.NotificationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.luminatweaks.data.AppProfileConfig
import com.luminatweaks.data.DisplayRrMode
import com.luminatweaks.model.AppItem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

internal data class RenderedIcon(
    val bitmap: ImageBitmap,
    val isFullBleed: Boolean
)

internal data class SpaceGameEntry(
    val app: AppItem,
    val config: AppProfileConfig?,
    val liteEnabled: Boolean,
    val refreshRateLabel: String?,
    val artwork: ImageBitmap?,
    val isFullBleed: Boolean,
    val accentColor: Color?
)

internal enum class SpaceNetworkType {
    UNKNOWN,
    NONE,
    WIFI,
    CELLULAR
}

internal data class SpaceStatusSnapshot(
    val timeText: String,
    val batteryPercent: Int,
    val isCharging: Boolean,
    val networkType: SpaceNetworkType = SpaceNetworkType.UNKNOWN,
    val volumePercent: Int = 50,
    val isMuted: Boolean = false,
    val isDndActive: Boolean = false
)

internal data class SpaceTelemetrySnapshot(
    val isReady: Boolean = false,
    val daemonPid: String? = null,
    val tempC: Float? = null,
    val activeProfile: String = "",
    val rootGranted: Boolean = false,
    val rootProvider: String = ""
)

internal data class WindowBarSnapshot(
    val statusBarColor: Int,
    val navBarColor: Int,
    val cutoutMode: Int,
    val statusContrast: Boolean,
    val navContrast: Boolean,
    val keepScreenOn: Boolean,
    val volumeStream: Int
)

internal enum class SpacePickerFilter {
    APPS,
    GAMES,
    SYSTEM
}

internal data class HeroTransitionState(
    val index: Int,
    val packageName: String,
    val name: String,
    val liteEnabled: Boolean,
    val refreshRateLabel: String?
)

@Suppress("DEPRECATION")
internal fun enterImmersiveSpace(activity: Activity, view: android.view.View): WindowBarSnapshot {
    val window = activity.window
    val snapshot = WindowBarSnapshot(
        statusBarColor = window.statusBarColor,
        navBarColor = window.navigationBarColor,
        cutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode
        } else {
            0
        },
        statusContrast = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced
        } else {
            false
        },
        navContrast = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced
        } else {
            false
        },
        keepScreenOn = (window.attributes.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) != 0,
        volumeStream = activity.volumeControlStream
    )

    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    activity.volumeControlStream = AudioManager.STREAM_MUSIC

    if (activity.requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE) {
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    }
    WindowCompat.setDecorFitsSystemWindows(window, false)
    window.statusBarColor = AndroidColor.TRANSPARENT
    window.navigationBarColor = AndroidColor.TRANSPARENT
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        window.isStatusBarContrastEnforced = false
        window.isNavigationBarContrastEnforced = false
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val attrs = window.attributes
        attrs.layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        } else {
            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        window.attributes = attrs
    }
    WindowCompat.getInsetsController(window, view).apply {
        systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        hide(WindowInsetsCompat.Type.systemBars())
    }
    return snapshot
}

@Suppress("DEPRECATION")
internal fun restoreImmersiveSpace(
    activity: Activity,
    view: android.view.View,
    orientation: Int,
    snapshot: WindowBarSnapshot?
) {
    val window = activity.window
    activity.requestedOrientation = orientation
    snapshot?.let {
        window.statusBarColor = it.statusBarColor
        window.navigationBarColor = it.navBarColor
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = it.statusContrast
            window.isNavigationBarContrastEnforced = it.navContrast
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val attrs = window.attributes
            attrs.layoutInDisplayCutoutMode = it.cutoutMode
            window.attributes = attrs
        }
        if (!it.keepScreenOn) {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        activity.volumeControlStream = it.volumeStream
    }
    WindowCompat.getInsetsController(window, view).show(WindowInsetsCompat.Type.systemBars())
}

internal fun buildGameEntry(
    pm: PackageManager,
    app: AppItem,
    cfg: AppProfileConfig?,
    globalLite: Boolean,
    rrModes: List<DisplayRrMode>
): SpaceGameEntry {
    val liteOn = when (cfg?.liteMode) {
        "on" -> true
        "off" -> false
        else -> globalLite
    }
    val drawable = runCatching { pm.getApplicationIcon(app.packageName) }.getOrNull()
    val rendered = drawable?.let { renderIconBitmap(it, 192) }
    val accent = rendered?.first?.let { extractDominantColor(it) }
    return SpaceGameEntry(
        app = app,
        config = cfg,
        liteEnabled = liteOn,
        refreshRateLabel = cfg?.let { resolveRefreshRateLabel(it.refreshRate, rrModes) },
        artwork = rendered?.first?.asImageBitmap(),
        isFullBleed = rendered?.second ?: false,
        accentColor = accent
    )
}

internal fun renderIconBitmap(drawable: Drawable, size: Int): Pair<Bitmap, Boolean> {
    val copy = drawable.constantState?.newDrawable()?.mutate() ?: drawable.mutate()
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && copy is AdaptiveIconDrawable) {
        val pad = (size * 0.25f).roundToInt()
        copy.background?.let { bg ->
            bg.setBounds(-pad, -pad, size + pad, size + pad)
            bg.draw(canvas)
        }
        copy.foreground?.let { fg ->
            fg.setBounds(-pad, -pad, size + pad, size + pad)
            fg.draw(canvas)
        }
        bitmap to true
    } else {
        copy.setBounds(0, 0, size, size)
        copy.draw(canvas)
        bitmap to false
    }
}

private fun extractDominantColor(bitmap: Bitmap): Color? {
    val scaled = Bitmap.createScaledBitmap(bitmap, 24, 24, true)
    val bucketCount = 18
    val weights = FloatArray(bucketCount)
    val redSum = FloatArray(bucketCount)
    val greenSum = FloatArray(bucketCount)
    val blueSum = FloatArray(bucketCount)
    val hsv = FloatArray(3)

    for (y in 0 until scaled.height) {
        for (x in 0 until scaled.width) {
            val pixel = scaled.getPixel(x, y)
            if (AndroidColor.alpha(pixel) < 180) continue
            AndroidColor.colorToHSV(pixel, hsv)
            val sat = hsv[1]
            val value = hsv[2]
            if (value < 0.22f || sat < 0.20f) continue
            val bucket = ((hsv[0] / 20f).toInt()).coerceIn(0, bucketCount - 1)
            val weight = sat * (0.4f + 0.6f * value)
            weights[bucket] += weight
            redSum[bucket] += AndroidColor.red(pixel) * weight
            greenSum[bucket] += AndroidColor.green(pixel) * weight
            blueSum[bucket] += AndroidColor.blue(pixel) * weight
        }
    }
    if (scaled !== bitmap) {
        scaled.recycle()
    }

    var best = -1
    var bestWeight = 0f
    for (i in 0 until bucketCount) {
        if (weights[i] > bestWeight) {
            bestWeight = weights[i]
            best = i
        }
    }
    if (best < 0 || bestWeight <= 0f) return null

    val r = (redSum[best] / bestWeight).roundToInt().coerceIn(0, 255)
    val g = (greenSum[best] / bestWeight).roundToInt().coerceIn(0, 255)
    val b = (blueSum[best] / bestWeight).roundToInt().coerceIn(0, 255)
    AndroidColor.RGBToHSV(r, g, b, hsv)
    hsv[1] = hsv[1].coerceIn(0.38f, 0.78f)
    hsv[2] = hsv[2].coerceIn(0.55f, 0.88f)
    return Color(AndroidColor.HSVToColor(hsv))
}

private fun resolveRefreshRateLabel(raw: String, rrModes: List<DisplayRrMode>): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty() || trimmed.equals("default", ignoreCase = true)) return null
    val matched = rrModes.find { it.id.toString() == trimmed || it.hz.toString() == trimmed }
    return matched?.let { "${it.hz} Hz" }
}

internal fun isAnimatorEnabled(context: Context): Boolean = runCatching {
    Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f
    ) > 0f
}.getOrDefault(true)

internal suspend fun launchGameSafely(context: Context, packageName: String): Boolean =
    withContext(NonCancellable) {
        val intent = runCatching {
            context.packageManager.getLaunchIntentForPackage(packageName)
        }.getOrNull()
        if (intent == null) {
            withContext(Dispatchers.Main) {
                Toast.makeText(
                    context,
                    spaceLabel("Aplikasi tidak dapat dibuka", "Unable to launch app"),
                    Toast.LENGTH_SHORT
                ).show()
            }
            return@withContext false
        }
        intent.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED or
                Intent.FLAG_ACTIVITY_NO_ANIMATION
        )
        withContext(Dispatchers.Main) {
            val launched = runCatching {
                val options = ActivityOptions.makeCustomAnimation(context, 0, 0).toBundle()
                context.startActivity(intent, options)
            }.isSuccess
            if (!launched) {
                Toast.makeText(
                    context,
                    spaceLabel("Aplikasi tidak dapat dibuka", "Unable to launch app"),
                    Toast.LENGTH_SHORT
                ).show()
            }
            launched
        }
    }

internal fun readSpaceStatus(
    context: Context,
    showSeconds: Boolean = false
): SpaceStatusSnapshot {
    val is24h = DateFormat.is24HourFormat(context)
    val pattern = when {
        is24h && showSeconds -> "HH:mm:ss"
        is24h -> "HH:mm"
        showSeconds -> "h:mm:ss a"
        else -> "h:mm a"
    }
    val timeText = SimpleDateFormat(pattern, Locale.getDefault()).format(Date())

    val intent = runCatching {
        context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }.getOrNull()

    val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val percent = if (level >= 0 && scale > 0) {
        ((level * 100f) / scale.toFloat()).roundToInt().coerceIn(0, 100)
    } else {
        0
    }
    val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
        status == BatteryManager.BATTERY_STATUS_FULL

    val networkType = runCatching {
        val cm = context.getSystemService(ConnectivityManager::class.java)
            ?: return@runCatching SpaceNetworkType.UNKNOWN
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val active = cm.activeNetwork ?: return@runCatching SpaceNetworkType.NONE
            val caps = cm.getNetworkCapabilities(active) ?: return@runCatching SpaceNetworkType.NONE
            when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> SpaceNetworkType.WIFI
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> SpaceNetworkType.CELLULAR
                else -> SpaceNetworkType.NONE
            }
        } else {
            SpaceNetworkType.UNKNOWN
        }
    }.getOrDefault(SpaceNetworkType.UNKNOWN)

    val (volPct, isMuted) = runCatching {
        val am = context.getSystemService(AudioManager::class.java) ?: return@runCatching (50 to false)
        val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val pct = ((cur * 100f) / max.toFloat()).roundToInt().coerceIn(0, 100)
        val muted = cur == 0 || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && am.isStreamMute(AudioManager.STREAM_MUSIC))
        pct to muted
    }.getOrDefault(50 to false)

    val isDnd = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val nm = context.getSystemService(NotificationManager::class.java)
            val filter = nm?.currentInterruptionFilter ?: NotificationManager.INTERRUPTION_FILTER_ALL
            filter != NotificationManager.INTERRUPTION_FILTER_ALL &&
                filter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN
        } else {
            false
        }
    }.getOrDefault(false)

    return SpaceStatusSnapshot(
        timeText = timeText,
        batteryPercent = percent,
        isCharging = isCharging,
        networkType = networkType,
        volumePercent = volPct,
        isMuted = isMuted,
        isDndActive = isDnd
    )
}

internal fun setSystemMediaVolumePercent(context: Context, percent: Int) {
    runCatching {
        val am = context.getSystemService(AudioManager::class.java) ?: return
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = ((percent.coerceIn(0, 100) / 100f) * max).roundToInt().coerceIn(0, max)
        am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
    }
}

internal fun spaceLabel(id: String, en: String): String {
    val lang = Locale.getDefault().language.lowercase(Locale.ROOT)
    return if (lang == "in" || lang == "id") id else en
}

internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

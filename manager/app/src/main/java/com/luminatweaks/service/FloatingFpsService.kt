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

package com.luminatweaks.service

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.Process
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.luminatweaks.MainActivity
import com.luminatweaks.R
import com.luminatweaks.data.ConfigRepository
import com.luminatweaks.data.DaemonManager
import com.luminatweaks.data.SysfsTelemetry
import com.luminatweaks.ui.screen.FloatingFpsConfig
import com.luminatweaks.ui.screen.FpsOverlayLayoutStyle
import com.luminatweaks.ui.screen.FloatingFpsPrefs
import com.luminatweaks.ui.theme.OverlayPalette
import com.luminatweaks.ui.theme.ThemeController
import com.luminatweaks.ui.theme.overlayPalette
import com.luminatweaks.util.DeviceUtil
import com.luminatweaks.util.TempSensorSource
import com.luminatweaks.util.ThermalSensorReader
import com.luminatweaks.util.formatOverlayProfileName
import com.luminatweaks.util.RootUtil
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

data class LiveFpsTelemetry(
    val fps: Int = 0,
    val targetHz: Int = 120,
    val frametimeMs: Float = 8.3f,
    val cpuLoadLabel: String = "--%",
    val cpuClusterLabel: String = "--GHz",
    val gpuLoadLabel: String = "--%",
    val tempLabel: String = "37.0°C",
    val ramLabel: String = "--%",
    val profileLabel: String = "Balanced",
    val gameActive: Boolean = false,
    val isRecording: Boolean = false
)

class FloatingFpsService : Service() {

    companion object {
        private const val TAG = "FloatingFpsService"
        private const val CHANNEL_ID = "lumina_floating_fps_channel"
        private const val NOTIFICATION_ID = 4041
        private const val PUBLIC_FPS_PATH = "/data/local/tmp/lumina.fps"
        private const val FEED_MAX_AGE_MS = 3_000L
        private const val GAME_STALE_GRACE_MS = 3_000L
        private const val NON_GAME_CONFIRM_TICKS = 3
        private const val HUD_LEASE_SECONDS = 1800
        private const val HUD_LEASE_RENEW_MS = 10 * 60 * 1000L

        private val sysPropGetMethod by lazy {
            runCatching {
                Class.forName("android.os.SystemProperties")
                    .getMethod("get", String::class.java, String::class.java)
            }.getOrNull()
        }

        const val ACTION_SYNC = "com.luminatweaks.action.FPS_OVERLAY_SYNC"
        const val ACTION_PREVIEW_BURST = "com.luminatweaks.action.FPS_OVERLAY_PREVIEW_BURST"
        const val ACTION_STOP = "com.luminatweaks.action.FPS_OVERLAY_STOP"

        suspend fun ensureOverlayPermission(context: Context): Boolean {
            val pkg = context.packageName
            RootUtil.runAsRoot(
                "appops set $pkg GET_USAGE_STATS allow 2>/dev/null || " +
                    "cmd appops set $pkg GET_USAGE_STATS allow 2>/dev/null"
            )
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)) {
                return true
            }
            RootUtil.runAsRoot(
                "appops set $pkg SYSTEM_ALERT_WINDOW allow 2>/dev/null || " +
                    "cmd appops set $pkg SYSTEM_ALERT_WINDOW allow 2>/dev/null"
            )
            delay(150L)
            if (Settings.canDrawOverlays(context)) return true

            withContext(Dispatchers.Main) {
                runCatching {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$pkg")
                    ).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }
            }
            return false
        }

        fun sync(context: Context, config: FloatingFpsConfig = FloatingFpsPrefs.load(context)) {
            if (!config.enabled) {
                runCatching {
                    context.stopService(Intent(context, FloatingFpsService::class.java))
                }
                return
            }
            val intent = Intent(context, FloatingFpsService::class.java).apply {
                action = ACTION_SYNC
            }
            startCompat(context, intent)
        }

        fun triggerPreviewBurst(context: Context) {
            val intent = Intent(context, FloatingFpsService::class.java).apply {
                action = ACTION_PREVIEW_BURST
            }
            startCompat(context, intent)
        }

        private fun startCompat(context: Context, intent: Intent) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var windowManager: WindowManager? = null
    private var overlayView: FpsOverlayView? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private var activeConfig = FloatingFpsConfig()
    private var liveTelemetry = LiveFpsTelemetry()

    private var telemetryJob: Job? = null
    private var previewBurstJob: Job? = null
    private var burstUntilMs = 0L
    private var isOverlayAttached = false
    private var isDraggingOverlay = false
    private var previewLease = false
    private var lastLeaseRequestMs = 0L

    private var lastForegroundPkg: String? = null
    private var lastForegroundTs = 0L
    private var lastFgRootFallbackMs = 0L
    private var usageAccessGranted = false
    private var trackedGamePackages: Set<String> = emptySet()
    private var disabledGamePackages: Set<String> = emptySet()
    private var trackedListStampMs = 0L
    private var lastNotifShownState: Boolean? = null

    @Volatile
    private var cachedHz = 60
    private var displayManager: DisplayManager? = null
    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
        override fun onDisplayChanged(displayId: Int) {
            if (displayId == Display.DEFAULT_DISPLAY) {
                cachedHz = readDisplayHz().coerceAtLeast(30)
            }
        }
    }
    private val sysfsTelemetry = SysfsTelemetry()
    private var cachedCpuLoad = "--%"
    private var cachedCpuCluster = "--GHz"
    private var cachedGpuLoad = "--%"
    private var cachedTemp = "37.0°C"
    private var cachedRam = "--%"
    private var cachedProfile = "Balanced"
    private var sensorStampMs = 0L
    private var cacheStampMs = 0L
    private enum class ForegroundGameState {
        GAME,
        NON_GAME,
        UNKNOWN
    }

    private var fgCheckStampMs = 0L
    private var cachedFgState = ForegroundGameState.UNKNOWN
    private var cachedLauncherPkg: String? = null
    private var launcherStampMs = 0L
    private var lastAppliedConfig: FloatingFpsConfig? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        displayManager = getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        cachedHz = readDisplayHz().coerceAtLeast(30)
        runCatching {
            displayManager?.registerDisplayListener(displayListener, Handler(Looper.getMainLooper()))
        }
        createNotificationChannel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                val updated = FloatingFpsPrefs.load(this).copy(enabled = false)
                FloatingFpsPrefs.save(this, updated)
                startForegroundCompat()
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_PREVIEW_BURST -> {
                activeConfig = FloatingFpsPrefs.load(this)
                burstUntilMs = System.currentTimeMillis() + 5_500L
                startForegroundCompat()
                startTelemetryLoop()
                previewBurstJob?.cancel()
                previewBurstJob = serviceScope.launch {
                    delay(5_600L)
                    burstUntilMs = 0L
                    if (!activeConfig.enabled) {
                        stopSelf()
                    }
                }
                return START_STICKY
            }
        }

        val loaded = FloatingFpsPrefs.load(this)
        activeConfig = loaded
        fgCheckStampMs = 0L

        if (!loaded.enabled && System.currentTimeMillis() >= burstUntilMs) {
            startForegroundCompat()
            stopSelf()
            return START_NOT_STICKY
        }

        startForegroundCompat()
        if (isOverlayAttached) {
            overlayView?.applyState(loaded, liveTelemetry, availableMaxWidthPx())
            lastAppliedConfig = loaded
            applyLayoutParamsUpdate()
        }
        startTelemetryLoop()
        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        overlayView?.setPalette(ThemeController.overlayPalette(this))
        overlayView?.post { applyLayoutParamsUpdate() }
    }

    override fun onDestroy() {
        runCatching { displayManager?.unregisterDisplayListener(displayListener) }
        previewBurstJob?.cancel()
        telemetryJob?.cancel()
        detachOverlay()
        if (previewLease || System.currentTimeMillis() < burstUntilMs) {
            previewLease = false
            Thread {
                runBlocking { runCatching { DaemonManager.stopFpsPreview() } }
            }.start()
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startForegroundCompat() {
        val notification = buildNotification(isShowing = isOverlayAttached)
        lastNotifShownState = isOverlayAttached
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun startTelemetryLoop() {
        if (telemetryJob?.isActive == true) return
        telemetryJob = serviceScope.launch {
            var lastGameSeenMs = 0L
            var nonGameStreak = 0
            var lastZeroFpsLogMs = 0L

            while (isActive) {
                val cfg = activeConfig
                val now = System.currentTimeMillis()
                val inBurst = now < burstUntilMs

                if (!cfg.enabled && !inBurst) {
                    stopSelf()
                    break
                }

                if (cfg.autoGame && now - trackedListStampMs >= 60_000L) {
                    trackedListStampMs = now
                    refreshTrackedGamesFromRepository()
                }

                val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
                val screenAwake = pm?.isInteractive ?: true

                val (feed, fgState) = withContext(Dispatchers.IO) {
                    val f = readFeed()
                    val feedFresh = f != null && now - f.epochMs <= FEED_MAX_AGE_MS
                    val daemonPkg = if (feedFresh) f?.packageName else null
                    val usableDaemonPkg = daemonPkg?.takeIf {
                        it.isNotBlank() &&
                            it != packageName &&
                            it != "android" &&
                            it != "com.android.systemui" &&
                            !it.contains("permissioncontroller", ignoreCase = true)
                    }
                    val state = if (!cfg.autoGame || !screenAwake) {
                        ForegroundGameState.UNKNOWN
                    } else if (usableDaemonPkg != null) {
                        cachedFgState = if (isGamePackage(usableDaemonPkg)) {
                            ForegroundGameState.GAME
                        } else {
                            ForegroundGameState.NON_GAME
                        }
                        cachedFgState
                    } else if (now - fgCheckStampMs >= 1_000L) {
                        fgCheckStampMs = now
                        cachedFgState = detectForegroundGameState(now, allowRootFallback = !feedFresh)
                        cachedFgState
                    } else {
                        cachedFgState
                    }
                    f to state
                }

                val fresh = feed != null && now - feed.epochMs <= FEED_MAX_AGE_MS
                val feedPkg = feed?.packageName
                val daemonGameActive = fresh && feed?.gameActive == true &&
                    !feedPkg.isNullOrBlank() &&
                    feedPkg != packageName &&
                    !isLauncherPackage(feedPkg) &&
                    !disabledGamePackages.contains(feedPkg)
                val detectedGame = when (fgState) {
                    ForegroundGameState.GAME -> true
                    ForegroundGameState.NON_GAME -> false
                    ForegroundGameState.UNKNOWN -> daemonGameActive
                }
                if (detectedGame) {
                    lastGameSeenMs = now
                    nonGameStreak = 0
                } else if (fgState == ForegroundGameState.NON_GAME) {
                    nonGameStreak++
                    if (nonGameStreak >= NON_GAME_CONFIRM_TICKS &&
                        lastGameSeenMs > 0L &&
                        now - lastGameSeenMs > GAME_STALE_GRACE_MS &&
                        !isDraggingOverlay
                    ) {
                        lastGameSeenMs = 0L
                    }
                }

                val show = screenAwake && (isDraggingOverlay || inBurst || (cfg.enabled && (
                    !cfg.autoGame ||
                        detectedGame ||
                        (lastGameSeenMs > 0L && now - lastGameSeenMs <= GAME_STALE_GRACE_MS)
                    )))

                val needLease = screenAwake && (inBurst || (cfg.enabled && (!cfg.autoGame || detectedGame || isDraggingOverlay)))
                setHudLease(needLease, now)

                if (!show) {
                    if (isOverlayAttached) {
                        Log.i(TAG, "Detaching overlay autoGame=${cfg.autoGame} fg=$fgState pkg=$feedPkg streak=$nonGameStreak")
                        detachOverlay()
                    }
                    if (lastNotifShownState != false) {
                        updateNotification(isShowing = false)
                    }
                    delay(if (screenAwake) 1_000L else 3_000L)
                    continue
                }

                val daemonReading = fresh && feed != null && feed.fps > 0f
                val fps: Float
                val frametime: Float
                if (daemonReading) {
                    fps = (feed?.fps ?: 0f).coerceAtLeast(0f)
                    frametime = (feed?.frametimeMs ?: 0f).takeIf { it > 0f }
                        ?: if (fps > 0f) 1000f / fps else 0f
                } else {
                    fps = 0f
                    frametime = 0f
                    if (cfg.showFps && now - lastZeroFpsLogMs >= 10_000L) {
                        lastZeroFpsLogMs = now
                        Log.w(
                            TAG,
                            "FPS unavailable fresh=$fresh feedFps=${feed?.fps} pkg=$feedPkg gameActive=${feed?.gameActive} fg=$fgState lease=$previewLease"
                        )
                    }
                }

                if (now - sensorStampMs >= 1_000L) {
                    sensorStampMs = now
                    withContext(Dispatchers.IO) {
                        if (cfg.showCpuLoad) {
                            val pct = (if (fresh) feed?.cpuPercent else null)
                                ?: (if (fresh) readSystemProperty("sys.lumina.cpu")?.toFloatOrNull()?.takeIf { it.isFinite() && it in 0f..100f } else null)
                                ?: sysfsTelemetry.cpuPercent()
                            cachedCpuLoad = if (pct != null) "${pct.roundToInt().coerceIn(0, 100)}%" else "--%"
                        }
                        if (cfg.showCpuCluster) cachedCpuCluster = ThermalSensorReader.readCpuClockLabel()
                        if (cfg.showGpuLoad) {
                            val pct = (if (fresh) feed?.gpuPercent else null)
                                ?: (if (fresh) readSystemProperty("sys.lumina.gpu")?.toFloatOrNull()?.takeIf { it.isFinite() && it in 0f..100f } else null)
                                ?: sysfsTelemetry.gpuPercent()
                            cachedGpuLoad = if (pct != null) "${pct.roundToInt().coerceIn(0, 100)}%" else "--%"
                        }
                        if (cfg.showTemp && cfg.tempSource != TempSensorSource.OFF) {
                            cachedTemp = ThermalSensorReader.readLabel(this@FloatingFpsService, cfg.tempSource)
                        }
                        if (cfg.showRam) cachedRam = readRamUsageLabel()
                        if (cfg.showProfile) {
                            cachedProfile = readSystemProperty("sys.lumina.profile") ?: "Balanced"
                        }
                    }
                }

                if (now - cacheStampMs >= 2_500L) {
                    cacheStampMs = now
                    cachedHz = readDisplayHz().coerceAtLeast(30)
                    overlayView?.setPalette(ThemeController.overlayPalette(this@FloatingFpsService))
                }

                val maxHz = cachedHz.coerceAtLeast(30)
                val cappedFps = if (fps > 0f) fps.roundToInt().coerceIn(1, maxHz) else 0
                val minFrameMs = 1000f / maxHz.toFloat()
                val rawFrameMs = if (frametime > 0f) frametime else if (cappedFps > 0) 1000f / cappedFps.toFloat() else 0f
                val cappedFrametime = if (cappedFps > 0) {
                    (if (fps > maxHz.toFloat()) maxOf(rawFrameMs, minFrameMs) else rawFrameMs).coerceIn(0f, 250f)
                } else {
                    0f
                }

                val benchProp = readSystemProperty("sys.lumina.bench")
                val recordingNow = benchProp?.startsWith("1") == true
                val nextTelemetry = LiveFpsTelemetry(
                    fps = cappedFps,
                    targetHz = maxHz,
                    frametimeMs = cappedFrametime,
                    cpuLoadLabel = cachedCpuLoad,
                    cpuClusterLabel = cachedCpuCluster,
                    gpuLoadLabel = cachedGpuLoad,
                    tempLabel = cachedTemp,
                    ramLabel = cachedRam,
                    profileLabel = cachedProfile,
                    gameActive = detectedGame || inBurst,
                    isRecording = recordingNow
                )
                val telemetryChanged = nextTelemetry != liveTelemetry || lastAppliedConfig != cfg
                liveTelemetry = nextTelemetry

                val justAttached = !isOverlayAttached
                if (justAttached) {
                    Log.i(TAG, "Attaching overlay autoGame=${cfg.autoGame} fg=$fgState pkg=$feedPkg burst=$inBurst")
                    attachOverlay()
                }
                if (lastNotifShownState != isOverlayAttached) {
                    updateNotification(isShowing = isOverlayAttached)
                }
                if (justAttached || telemetryChanged) {
                    lastAppliedConfig = cfg
                    overlayView?.applyState(cfg, liveTelemetry, availableMaxWidthPx())
                    if (!justAttached && !isDraggingOverlay) {
                        applyLayoutParamsUpdate()
                    }
                }

                delay(cfg.intervalMs.toLong().coerceIn(100L, 2_000L))
            }
        }
    }

    private suspend fun refreshTrackedGamesFromRepository() {
        runCatching {
            val configs = ConfigRepository.getAppConfigs(forceRefresh = true)
            val whitelist = ConfigRepository.detectInstalledGames(packageManager)
                .map { it.packageName }
                .toSet()

            val disabled = configs.values
                .filter { it.disabled }
                .map { it.pkg }
                .toSet()

            val enabledFromConfigs = configs.values
                .filter { !it.disabled && (it.saklarUtama || it.custom) }
                .map { it.pkg }
                .toSet()

            val enabledFromWhitelist = whitelist - disabled
            disabledGamePackages = disabled
            trackedGamePackages = enabledFromConfigs + enabledFromWhitelist
        }
    }

    private fun hasUsageStatsAccess(): Boolean = runCatching {
        val appOps = getSystemService(AppOpsManager::class.java) ?: return@runCatching false
        @Suppress("DEPRECATION")
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), packageName)
        } else {
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), packageName)
        }
        mode == AppOpsManager.MODE_ALLOWED
    }.getOrDefault(false)

    private suspend fun detectForegroundGameState(
        nowMs: Long,
        allowRootFallback: Boolean
    ): ForegroundGameState {
        if (!usageAccessGranted) {
            usageAccessGranted = true
            if (!hasUsageStatsAccess()) {
                val pkg = packageName
                RootUtil.runAsRoot(
                    "appops set $pkg GET_USAGE_STATS allow 2>/dev/null || " +
                        "cmd appops set $pkg GET_USAGE_STATS allow 2>/dev/null"
                )
            }
        }

        var sawResumed = false
        var currentPkgPaused = false
        val usm = getSystemService(UsageStatsManager::class.java)
        if (usm != null) {
            val lookback = if (lastForegroundPkg == null) 300_000L else 15_000L
            val events = runCatching { usm.queryEvents(nowMs - lookback, nowMs) }.getOrNull()
            if (events != null) {
                val ev = UsageEvents.Event()
                while (events.hasNextEvent()) {
                    events.getNextEvent(ev)
                    val pkg = ev.packageName
                    if (pkg.isNullOrBlank() ||
                        pkg == "android" ||
                        pkg == "com.android.systemui" ||
                        pkg.contains("permissioncontroller", ignoreCase = true)
                    ) {
                        continue
                    }
                    val isStopped = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                        ev.eventType == UsageEvents.Event.ACTIVITY_STOPPED
                    if (ev.eventType == UsageEvents.Event.ACTIVITY_RESUMED) {
                        if (ev.timeStamp >= lastForegroundTs) {
                            lastForegroundTs = ev.timeStamp
                            lastForegroundPkg = pkg
                            sawResumed = true
                            currentPkgPaused = false
                        }
                    } else if (ev.eventType == UsageEvents.Event.ACTIVITY_PAUSED || isStopped) {
                        if (pkg == lastForegroundPkg && ev.timeStamp > lastForegroundTs) {
                            currentPkgPaused = true
                        }
                    }
                }
            }
        }

        val needRootProbe = allowRootFallback && (
            lastForegroundPkg == null ||
                currentPkgPaused ||
                (!sawResumed && cachedFgState == ForegroundGameState.GAME && nowMs - lastFgRootFallbackMs >= 5_000L)
            )

        if (needRootProbe && (currentPkgPaused || nowMs - lastFgRootFallbackMs >= 5_000L)) {
            lastFgRootFallbackMs = nowMs
            val detected = probeForegroundPackageRoot()
            if (!detected.isNullOrBlank()) {
                lastForegroundPkg = detected
                lastForegroundTs = nowMs
                currentPkgPaused = false
            } else if (currentPkgPaused) {
                lastForegroundPkg = null
            }
        }

        val fg = lastForegroundPkg ?: return ForegroundGameState.UNKNOWN
        return if (isGamePackage(fg)) ForegroundGameState.GAME else ForegroundGameState.NON_GAME
    }

    private fun isGamePackage(fg: String): Boolean {
        if (fg == packageName || isLauncherPackage(fg)) return false
        if (disabledGamePackages.contains(fg)) return false
        if (trackedGamePackages.contains(fg)) return true

        val cached = ConfigRepository.cachedAppConfigs?.get(fg)
        if (cached != null && !cached.disabled && (cached.saklarUtama || cached.custom)) {
            return true
        }

        return runCatching {
            val info = packageManager.getApplicationInfo(fg, 0)
            @Suppress("DEPRECATION")
            val legacyGame = (info.flags and ApplicationInfo.FLAG_IS_GAME) != 0
            val modernGame = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                info.category == ApplicationInfo.CATEGORY_GAME
            legacyGame || modernGame
        }.getOrDefault(false)
    }

    private fun runSuOutput(cmd: String, timeoutSeconds: Long = 3): String {
        return try {
            val process = ProcessBuilder("su", "-c", cmd)
                .redirectErrorStream(true)
                .start()
            if (!process.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                return ""
            }
            process.inputStream.bufferedReader().use { it.readText() }.trim()
        } catch (_: Exception) {
            ""
        }
    }

    private fun probeForegroundPackageRoot(): String? {
        val raw = runSuOutput(
            "dumpsys activity activities 2>/dev/null | grep -E 'topResumedActivity=|mResumedActivity:|ResumedActivity:' | head -n 6; " +
                "dumpsys window displays 2>/dev/null | grep 'mCurrentFocus=' | head -n 3"
        )
        if (raw.isBlank()) return null
        val regex = Regex("([a-zA-Z0-9_]+(?:\\.[a-zA-Z0-9_]+)+)/")
        val lines = raw.lineSequence().toList()
        val ordered = lines.filter { it.contains("topResumedActivity") } +
            lines.filter { !it.contains("topResumedActivity") && it.contains("ResumedActivity") } +
            lines.filter { it.contains("mCurrentFocus") }
        for (line in ordered) {
            if (line.contains("=null")) continue
            val pkg = regex.find(line)?.groupValues?.getOrNull(1) ?: continue
            if (pkg == "android" ||
                pkg == "com.android.systemui" ||
                pkg.contains("permissioncontroller", ignoreCase = true)
            ) continue
            return pkg
        }
        return null
    }

    private fun isLauncherPackage(pkg: String): Boolean {
        val now = System.currentTimeMillis()
        if (cachedLauncherPkg == null || now - launcherStampMs >= 60_000L) {
            launcherStampMs = now
            cachedLauncherPkg = runCatching {
                val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                val resolved = packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
                resolved?.activityInfo?.packageName
            }.getOrNull()
        }
        return cachedLauncherPkg == pkg
    }

    private data class Feed(
        val fps: Float,
        val frametimeMs: Float,
        val epochMs: Long,
        val gameActive: Boolean,
        val packageName: String?,
        val cpuPercent: Float? = null,
        val gpuPercent: Float? = null
    )

    private fun readFeed(): Feed? {
        val now = System.currentTimeMillis()
        parseFeed(readSystemProperty("sys.lumina.fps"))?.let { feed ->
            if (now - feed.epochMs <= FEED_MAX_AGE_MS) return feed
        }
        val candidates = ArrayList<Feed>(3)
        val appFile = File(filesDir, "lumina.fps").absolutePath
        for (path in listOf(appFile, PUBLIC_FPS_PATH, "/data/adb/.config/lumina/fps.txt")) {
            try {
                val file = File(path)
                if (!file.exists() || !file.canRead()) continue
                parseFeed(file.readText())?.let { candidates.add(it) }
            } catch (_: Exception) {}
        }
        return candidates.maxByOrNull { it.epochMs }
    }

    private fun readCpuClusterLabel(): String {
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

    private fun readBatteryTempAndPowerLabel(): String {
        return ThermalSensorReader.readLabel(this, TempSensorSource.BATTERY)
    }

    private fun readRamUsageLabel(): String {
        return try {
            val am = getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return "--%"
            val info = ActivityManager.MemoryInfo()
            am.getMemoryInfo(info)
            if (info.totalMem <= 0L) return "--%"
            val usedPct = (((info.totalMem - info.availMem).toDouble() / info.totalMem.toDouble()) * 100.0)
                .roundToInt()
                .coerceIn(1, 99)
            "$usedPct%"
        } catch (_: Exception) {
            "--%"
        }
    }

    private fun parseFeed(raw: String?): Feed? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.trim().split(Regex("\\s+"))
        if (parts.size < 2) return null
        val fps = parts[0].toFloatOrNull() ?: return null
        val epochMs = parts[1].toLongOrNull()?.takeIf { it > 0L } ?: return null
        val frametime = parts.getOrNull(2)?.toFloatOrNull()
            ?: if (fps > 0f) 1000f / fps else 0f
        val gameActive = parts.getOrNull(3)?.let { it == "1" || it.equals("true", true) } ?: false
        val pkg = parts.getOrNull(4)?.substringBefore(':')?.trim()?.takeIf { it.isNotEmpty() && it != "-" }
        val cpu = parts.getOrNull(5)?.toFloatOrNull()?.takeIf { it.isFinite() && it in 0f..100f }
        val gpu = parts.getOrNull(6)?.toFloatOrNull()?.takeIf { it.isFinite() && it in 0f..100f }
        return Feed(fps, frametime, epochMs, gameActive, pkg, cpu, gpu)
    }

    @Suppress("DEPRECATION")
    private fun readDisplayHz(): Int {
        val dmDisplay = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
        val display = dmDisplay ?: if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { display }.getOrNull() ?: windowManager?.defaultDisplay
        } else {
            windowManager?.defaultDisplay
        }
        return display?.refreshRate?.roundToInt() ?: 60
    }

    @SuppressLint("PrivateApi")
    private fun readSystemProperty(key: String): String? {
        return try {
            val value = sysPropGetMethod?.invoke(null, key, "") as? String
            value?.trim()?.takeIf { it.isNotEmpty() }
        } catch (_: Exception) {
            null
        }
    }

    private fun requestDaemonPreview(seconds: Int) {
        serviceScope.launch(Dispatchers.IO) {
            runCatching { DaemonManager.requestFpsPreview(seconds) }
        }
    }

    private fun setHudLease(active: Boolean, now: Long) {
        if (!active) {
            if (!previewLease) return
            previewLease = false
            lastLeaseRequestMs = 0L
            serviceScope.launch(Dispatchers.IO) {
                runCatching { DaemonManager.stopFpsPreview() }
            }
            return
        }
        if (!previewLease || now - lastLeaseRequestMs >= HUD_LEASE_RENEW_MS) {
            previewLease = true
            lastLeaseRequestMs = now
            requestDaemonPreview(HUD_LEASE_SECONDS)
        }
    }

    private fun attachOverlay() {
        if (isOverlayAttached) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            return
        }
        val wm = windowManager ?: return
        val cfg = activeConfig
        val maxW = availableMaxWidthPx()
        val view = FpsOverlayView(this).apply {
            setPalette(ThemeController.overlayPalette(this@FloatingFpsService))
            applyState(cfg, liveTelemetry, maxW)
            var dragStartX = 0
            var dragStartY = 0
            onTapToggleBench = {
                serviceScope.launch(Dispatchers.IO) {
                    val rec = runCatching { DaemonManager.toggleBenchmark() }.getOrDefault(false)
                    withContext(Dispatchers.Main) {
                        liveTelemetry = liveTelemetry.copy(isRecording = rec)
                        overlayView?.applyState(activeConfig, liveTelemetry, availableMaxWidthPx())
                        applyLayoutParamsUpdate()
                    }
                }
            }
            onDragStart = {
                isDraggingOverlay = true
                val lp = this@FloatingFpsService.layoutParams
                if (lp != null) {
                    dragStartX = lp.x
                    dragStartY = lp.y
                }
            }
            onDragEnd = {
                isDraggingOverlay = false
                val lp = this@FloatingFpsService.layoutParams
                if (lp != null) {
                    FloatingFpsPrefs.savePosition(this@FloatingFpsService, lp.x, lp.y)
                }
            }
            onSizeChangedCallback = {
                if (!isDraggingOverlay) {
                    applyLayoutParamsUpdate()
                }
            }
            onDrag = drag@{ totalDx, totalDy ->
                val lp = this@FloatingFpsService.layoutParams ?: return@drag
                val (screenW, screenH) = screenBoundsPx()
                val curW = lp.width.takeIf { it > 0 } ?: width.coerceAtLeast(1)
                val curH = lp.height.takeIf { it > 0 } ?: height.coerceAtLeast(1)
                val maxX = (screenW - curW).coerceAtLeast(0)
                val maxY = (screenH - curH).coerceAtLeast(0)
                val targetX = (dragStartX + totalDx.roundToInt()).coerceIn(0, maxX)
                val targetY = (dragStartY + totalDy.roundToInt()).coerceIn(0, maxY)
                if (targetX != lp.x || targetY != lp.y) {
                    lp.x = targetX
                    lp.y = targetY
                    runCatching { wm.updateViewLayout(this, lp) }
                }
            }
        }
        val params = createLayoutParams(view.desiredWidthPx(), view.desiredHeightPx())

        runCatching {
            wm.addView(view, params)
            overlayView = view
            layoutParams = params
            isOverlayAttached = true
            view.post { applyLayoutParamsUpdate() }
        }
    }

    private fun detachOverlay() {
        if (!isOverlayAttached) return
        val wm = windowManager
        val view = overlayView
        if (wm != null && view != null) {
            runCatching { wm.removeViewImmediate(view) }
        }
        overlayView = null
        layoutParams = null
        isOverlayAttached = false
        isDraggingOverlay = false
    }

    private fun createLayoutParams(initW: Int, initH: Int): WindowManager.LayoutParams {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL

        val safeW = initW.coerceAtLeast(1)
        val safeH = initH.coerceAtLeast(1)
        val (initX, initY) = computeInitialCoordinates(safeW, safeH)
        return WindowManager.LayoutParams(
            safeW,
            safeH,
            type,
            flags,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = initX
            y = initY
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    private fun screenBoundsPx(): Pair<Int, Int> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager?.maximumWindowMetrics?.bounds
            if (bounds != null && bounds.width() > 0 && bounds.height() > 0) {
                return bounds.width() to bounds.height()
            }
        }
        val metrics = resources.displayMetrics
        return metrics.widthPixels to metrics.heightPixels
    }

    private fun availableMaxWidthPx(): Float {
        val (screenW, _) = screenBoundsPx()
        val marginPx = 8f * resources.displayMetrics.density
        return (screenW - marginPx).coerceAtLeast(120f * resources.displayMetrics.density)
    }

    private fun applyLayoutParamsUpdate() {
        val wm = windowManager ?: return
        val view = overlayView ?: return
        val lp = layoutParams ?: return
        val (screenW, screenH) = screenBoundsPx()
        view.updateMaxWidth(availableMaxWidthPx())
        val viewW = view.desiredWidthPx()
        val viewH = view.desiredHeightPx()
        val maxX = (screenW - viewW).coerceAtLeast(0)
        val maxY = (screenH - viewH).coerceAtLeast(0)
        val nextX = lp.x.coerceIn(0, maxX)
        val nextY = lp.y.coerceIn(0, maxY)
        if (lp.width != viewW || lp.height != viewH || lp.x != nextX || lp.y != nextY) {
            lp.width = viewW
            lp.height = viewH
            lp.x = nextX
            lp.y = nextY
            runCatching { wm.updateViewLayout(view, lp) }
        }
    }

    private fun computeInitialCoordinates(initW: Int, initH: Int): Pair<Int, Int> {
        val (screenW, screenH) = screenBoundsPx()
        val saved = FloatingFpsPrefs.loadPosition(this)
        if (saved != null) {
            val maxX = (screenW - initW).coerceAtLeast(0)
            val maxY = (screenH - initH).coerceAtLeast(0)
            return saved.first.coerceIn(0, maxX) to saved.second.coerceIn(0, maxY)
        }
        val density = resources.displayMetrics.density
        val marginX = (14f * density).roundToInt()
        val topMargin = (38f * density).roundToInt()
        return (screenW - initW - marginX).coerceAtLeast(marginX) to topMargin
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Lumina FPS Monitor",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = localizedText(
                    "Layanan overlay FPS real-time saat bermain game",
                    "Real-time FPS overlay service while gaming"
                )
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun updateNotification(isShowing: Boolean) {
        lastNotifShownState = isShowing
        val manager = getSystemService(NotificationManager::class.java) ?: return
        manager.notify(NOTIFICATION_ID, buildNotification(isShowing))
    }

    private fun buildNotification(isShowing: Boolean): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, FloatingFpsService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val statusLine = if (isShowing) {
            localizedText("Floating HUD aktif", "Floating HUD active")
        } else {
            localizedText("Menunggu sesi game", "Waiting for game session")
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_lumina_mono)
            .setContentTitle("Lumina FPS Monitor")
            .setContentText(statusLine)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, localizedText("Matikan", "Stop"), stopIntent)
            .build()
    }

    private fun localizedText(id: String, en: String): String {
        val lang = Locale.getDefault().language.lowercase(Locale.ROOT)
        return if (lang == "in" || lang == "id") id else en
    }
}

private class FpsOverlayView(context: Context) : View(context) {
    private val density = resources.displayMetrics.density
    private val scaledDensity = resources.displayMetrics.scaledDensity

    private var config = FloatingFpsConfig()
    private var telemetry = LiveFpsTelemetry()
    private var palette = OverlayPalette(
        background = 0xFF161C22.toInt(),
        onSurface = 0xFFFFFFFF.toInt(),
        onSurfaceVariant = 0xFFB8C0C8.toInt(),
        primary = 0xFF80D8A8.toInt(),
        tertiary = 0xFFFFD27F.toInt(),
        error = 0xFFFFB4AB.toInt()
    )

    private val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val itemPillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val recDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFF453A.toInt()
    }
    private val dotSepPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fpsPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        fontFeatureSettings = "tnum"
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val extraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        fontFeatureSettings = "tnum"
    }
    private val rect = RectF()
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

    private var dragging = false
    private var lastLayoutSignature = ""

    var onDragStart: (() -> Unit)? = null
    var onDrag: ((Float, Float) -> Unit)? = null
    var onDragEnd: (() -> Unit)? = null
    var onTapToggleBench: (() -> Unit)? = null
    var onSizeChangedCallback: (() -> Unit)? = null

    private data class PillItem(
        val width: Float,
        val isFps: Boolean = false,
        val isProfile: Boolean = false,
        val label: String = "",
        val shortLabel: String = "",
        val value: String = "",
        val showRec: Boolean = false
    )

    private data class HudLayout(
        val style: FpsOverlayLayoutStyle,
        val dp: Float,
        val padH: Float,
        val padV: Float,
        val pillGap: Float,
        val rowGap: Float,
        val labelGap: Float,
        val recDot: Float,
        val innerH: Float,
        val contentW: Float,
        val rows: List<List<PillItem>>,
        val headerItemFps: PillItem?,
        val headerItemProfile: PillItem?,
        val desiredW: Float,
        val desiredH: Float
    )

    private var maxAvailableWidthPx = 0f

    fun setPalette(next: OverlayPalette) {
        palette = next
        invalidate()
    }

    fun updateMaxWidth(maxWidthPx: Float) {
        if (maxWidthPx <= 0f || kotlin.math.abs(maxAvailableWidthPx - maxWidthPx) <= 0.5f) return
        maxAvailableWidthPx = maxWidthPx
        val layout = computeLayout(config.showFps, numericItems(), config.showProfile)
        lastLayoutSignature = buildSignature(layout)
        requestLayout()
        invalidate()
    }

    fun applyState(config: FloatingFpsConfig, telemetry: LiveFpsTelemetry, maxWidthPx: Float = maxAvailableWidthPx) {
        val relayout = this.config != config || kotlin.math.abs(maxAvailableWidthPx - maxWidthPx) > 0.5f
        this.config = config
        this.telemetry = telemetry
        if (maxWidthPx > 0f) {
            this.maxAvailableWidthPx = maxWidthPx
        }
        val scale = scale()
        when (config.layoutStyle) {
            FpsOverlayLayoutStyle.COMPACT -> {
                fpsPaint.textSize = 10.5f * scale * scaledDensity
                labelPaint.textSize = 7.8f * scale * scaledDensity
                extraPaint.textSize = 10.2f * scale * scaledDensity
            }
            FpsOverlayLayoutStyle.STACKED -> {
                fpsPaint.textSize = 14f * scale * scaledDensity
                labelPaint.textSize = 8.5f * scale * scaledDensity
                extraPaint.textSize = 11f * scale * scaledDensity
            }
            FpsOverlayLayoutStyle.PILLS -> {
                fpsPaint.textSize = 11f * scale * scaledDensity
                labelPaint.textSize = 8f * scale * scaledDensity
                extraPaint.textSize = 10.8f * scale * scaledDensity
            }
        }
        val numItems = numericItems()
        val layout = computeLayout(config.showFps, numItems, config.showProfile)
        val sig = buildSignature(layout)
        contentDescription = buildList {
            if (config.showFps) add("${fpsLabel()} FPS")
            addAll(numItems.map { if (it.label.isNotEmpty()) "${it.label} ${it.value}" else it.value })
            if (config.showProfile) add(formatOverlayProfileName(telemetry.profileLabel))
        }.joinToString(", ")
        if (relayout || sig != lastLayoutSignature) {
            lastLayoutSignature = sig
            requestLayout()
        }
        invalidate()
    }

    private fun computeFitScale(layout: HudLayout, availableW: Float): Float {
        if (availableW <= 0f || layout.desiredW <= availableW) return 1f
        val minScale = if (layout.style == FpsOverlayLayoutStyle.COMPACT) 0.35f else 0.45f
        return (availableW / layout.desiredW).coerceIn(minScale, 1f)
    }

    fun desiredWidthPx(): Int {
        val layout = computeLayout(config.showFps, numericItems(), config.showProfile)
        val fit = if (layout.style == FpsOverlayLayoutStyle.COMPACT) {
            computeFitScale(layout, maxAvailableWidthPx)
        } else {
            1f
        }
        return ceil((layout.desiredW * fit).toDouble()).toInt().coerceAtLeast(1)
    }

    fun desiredHeightPx(): Int {
        val layout = computeLayout(config.showFps, numericItems(), config.showProfile)
        val fit = if (layout.style == FpsOverlayLayoutStyle.COMPACT) {
            computeFitScale(layout, maxAvailableWidthPx)
        } else {
            1f
        }
        return ceil((layout.desiredH * fit).toDouble()).toInt().coerceAtLeast(1)
    }

    private fun buildSignature(layout: HudLayout): String =
        "${layout.style.key}|${scale()}|${maxAvailableWidthPx.roundToInt()}|${config.showFps}|${config.showProfile}|" +
            "${layout.rows.size}|${ceil(layout.desiredW.toDouble()).toInt()}|" +
            "${ceil(layout.desiredH.toDouble()).toInt()}|${telemetry.isRecording}"

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w != oldw || h != oldh) {
            post { onSizeChangedCallback?.invoke() }
        }
    }

    private fun scale(): Float = config.scale.coerceIn(0.8f, 1.3f)

    private data class LabeledMetric(
        val label: String,
        val shortLabel: String,
        val stackLabel: String,
        val value: String,
        val template: String
    )

    private fun shortTempTag(source: TempSensorSource): String {
        val raw = source.shortLabel.trim()
        return when {
            raw.isEmpty() -> "TMP"
            raw.equals("SKIN", ignoreCase = true) -> "BODY"
            raw.equals("CPU", ignoreCase = true) -> "CPU°"
            raw.equals("GPU", ignoreCase = true) -> "GPU°"
            else -> raw.uppercase(Locale.ROOT)
        }
    }

    private fun numericItems(): List<LabeledMetric> {
        val items = ArrayList<LabeledMetric>(5)
        if (config.showCpuLoad) {
            items.add(LabeledMetric("CPU", "C", "CPU", telemetry.cpuLoadLabel, "99%"))
        }
        if (config.showCpuCluster) {
            items.add(LabeledMetric("", "", "Clock", telemetry.cpuClusterLabel, "3.3GHz"))
        }
        if (config.showGpuLoad) {
            items.add(LabeledMetric("GPU", "G", "GPU", telemetry.gpuLoadLabel, "99%"))
        }
        if (config.showTemp && config.tempSource != TempSensorSource.OFF) {
            val tag = shortTempTag(config.tempSource)
            items.add(LabeledMetric(tag, tag, tag, telemetry.tempLabel, "42.0°C"))
        }
        if (config.showRam) {
            items.add(LabeledMetric("RAM", "R", "RAM", telemetry.ramLabel, "99%"))
        }
        return items
    }

    private fun textHeight(paint: Paint): Float {
        val metrics = paint.fontMetrics
        return metrics.descent - metrics.ascent
    }

    private fun rowWidth(items: List<PillItem>, pillGap: Float): Float {
        if (items.isEmpty()) return 0f
        var sum = 0f
        items.forEach { sum += it.width }
        return sum + pillGap * (items.size - 1)
    }

    private fun buildRows(pills: List<PillItem>, maxContentW: Float, pillGap: Float): List<List<PillItem>> {
        if (pills.isEmpty()) return emptyList()
        if (pills.size == 1 || maxContentW <= 0f || rowWidth(pills, pillGap) <= maxContentW) {
            return listOf(pills)
        }
        var bestSplit = 1
        var bestMaxW = Float.MAX_VALUE
        for (split in 1 until pills.size) {
            val w1 = rowWidth(pills.subList(0, split), pillGap)
            val w2 = rowWidth(pills.subList(split, pills.size), pillGap)
            val mw = max(w1, w2)
            if (mw < bestMaxW) {
                bestMaxW = mw
                bestSplit = split
            }
        }
        if (bestMaxW <= maxContentW) {
            return listOf(pills.subList(0, bestSplit), pills.subList(bestSplit, pills.size))
        }
        val wrapped = ArrayList<List<PillItem>>()
        var current = ArrayList<PillItem>()
        var currentW = 0f
        for (pill in pills) {
            val needed = if (current.isEmpty()) pill.width else pillGap + pill.width
            if (current.isNotEmpty() && currentW + needed > maxContentW) {
                wrapped.add(current)
                current = ArrayList()
                current.add(pill)
                currentW = pill.width
            } else {
                current.add(pill)
                currentW += needed
            }
        }
        if (current.isNotEmpty()) wrapped.add(current)
        return wrapped
    }

    private fun blendColor(base: Int, tint: Int, ratio: Float): Int {
        val r = ratio.coerceIn(0f, 1f)
        val inv = 1f - r
        val red = (Color.red(base) * inv + Color.red(tint) * r).roundToInt().coerceIn(0, 255)
        val green = (Color.green(base) * inv + Color.green(tint) * r).roundToInt().coerceIn(0, 255)
        val blue = (Color.blue(base) * inv + Color.blue(tint) * r).roundToInt().coerceIn(0, 255)
        return Color.rgb(red, green, blue)
    }

    private fun computeLayout(
        hasFps: Boolean,
        numItems: List<LabeledMetric>,
        hasProfile: Boolean
    ): HudLayout {
        val style = config.layoutStyle
        val s = scale()
        val dp = density * s
        val recDot = 5f * dp
        val labelGap = when (style) {
            FpsOverlayLayoutStyle.COMPACT -> 2.5f * dp
            else -> 3f * dp
        }

        val padH = when (style) {
            FpsOverlayLayoutStyle.COMPACT -> 9f * dp
            FpsOverlayLayoutStyle.STACKED -> 10f * dp
            FpsOverlayLayoutStyle.PILLS -> 0f
        }
        val padV = when (style) {
            FpsOverlayLayoutStyle.COMPACT -> 5f * dp
            FpsOverlayLayoutStyle.STACKED -> 9f * dp
            FpsOverlayLayoutStyle.PILLS -> 0f
        }
        val pillGap = when (style) {
            FpsOverlayLayoutStyle.COMPACT -> 7f * dp
            FpsOverlayLayoutStyle.STACKED -> 4f * dp
            FpsOverlayLayoutStyle.PILLS -> 4f * dp
        }
        val rowGap = when (style) {
            FpsOverlayLayoutStyle.STACKED -> 3.5f * dp
            else -> 4f * dp
        }
        val pillPadH = when (style) {
            FpsOverlayLayoutStyle.PILLS -> 7.5f * dp
            else -> 0f
        }

        var recAssigned = false
        fun makeFps(): PillItem {
            val showRec = telemetry.isRecording && !recAssigned
            if (showRec) recAssigned = true
            val recExtra = if (showRec) recDot + 4f * dp else 0f
            val fpsNumW = max(fpsPaint.measureText("120"), fpsPaint.measureText(fpsLabel()))
            val fpsUnitW = labelPaint.measureText("FPS")
            val w = pillPadH * 2f + recExtra + fpsNumW + 2.5f * dp + fpsUnitW
            return PillItem(width = w, isFps = true, showRec = showRec)
        }

        fun makeMetric(m: LabeledMetric): PillItem {
            val showRec = telemetry.isRecording && !recAssigned
            if (showRec) recAssigned = true
            val recExtra = if (showRec) recDot + 4f * dp else 0f
            val useTag = when (style) {
                FpsOverlayLayoutStyle.COMPACT -> m.shortLabel
                FpsOverlayLayoutStyle.STACKED -> m.stackLabel
                FpsOverlayLayoutStyle.PILLS -> m.label
            }
            val lblW = if (useTag.isNotEmpty()) labelPaint.measureText(useTag) + labelGap else 0f
            val valW = max(extraPaint.measureText(m.template), extraPaint.measureText(m.value))
            val w = when (style) {
                FpsOverlayLayoutStyle.STACKED -> recExtra + lblW + 14f * dp + valW
                else -> pillPadH * 2f + recExtra + lblW + valW
            }
            return PillItem(
                width = w,
                label = if (style == FpsOverlayLayoutStyle.STACKED) m.stackLabel else m.label,
                shortLabel = m.shortLabel,
                value = m.value,
                showRec = showRec
            )
        }

        fun makeProfile(): PillItem {
            val showRec = telemetry.isRecording && !recAssigned
            if (showRec) recAssigned = true
            val recExtra = if (showRec) recDot + 4f * dp else 0f
            val profVal = formatOverlayProfileName(telemetry.profileLabel)
            val badgePad = when (style) {
                FpsOverlayLayoutStyle.STACKED -> 14f * dp
                FpsOverlayLayoutStyle.PILLS -> pillPadH * 2f + 1.5f * dp
                FpsOverlayLayoutStyle.COMPACT -> 0f
            }
            val valW = max(extraPaint.measureText("Perf"), extraPaint.measureText(profVal))
            val w = badgePad + recExtra + valW
            return PillItem(width = w, isProfile = true, value = profVal, showRec = showRec)
        }

        if (style == FpsOverlayLayoutStyle.STACKED) {
            val fpsItem = if (hasFps) makeFps() else null
            val profileItem = if (hasProfile) makeProfile() else null
            val detailRows = numItems.map { listOf(makeMetric(it)) }
            val hasTop = fpsItem != null || profileItem != null
            val topW = when {
                fpsItem != null && profileItem != null -> fpsItem.width + 10f * dp + profileItem.width
                fpsItem != null -> fpsItem.width
                profileItem != null -> profileItem.width
                else -> 0f
            }
            val maxDetailW = detailRows.maxOfOrNull { it[0].width } ?: 0f
            val contentW = max(112f * dp, max(topW, maxDetailW))
            val headerH = if (hasTop) max(20f * dp, textHeight(fpsPaint) + 2f * dp) else 0f
            val rowH = max(14f * dp, max(textHeight(labelPaint), textHeight(extraPaint)) + 1f * dp)
            val dividerSection = if (hasTop && detailRows.isNotEmpty()) 10f * dp else 0f
            val detailH = if (detailRows.isNotEmpty()) {
                detailRows.size * rowH + (detailRows.size - 1) * rowGap
            } else {
                0f
            }
            val totalH = padV * 2f + headerH + dividerSection + detailH
            return HudLayout(
                style = style,
                dp = dp,
                padH = padH,
                padV = padV,
                pillGap = pillGap,
                rowGap = rowGap,
                labelGap = labelGap,
                recDot = recDot,
                innerH = rowH,
                contentW = contentW,
                rows = detailRows,
                headerItemFps = fpsItem,
                headerItemProfile = profileItem,
                desiredW = padH * 2f + contentW,
                desiredH = totalH.coerceAtLeast(32f * dp)
            )
        }

        val maxContentW = if (maxAvailableWidthPx > padH * 2f) {
            maxAvailableWidthPx - padH * 2f
        } else {
            0f
        }

        val pills = ArrayList<PillItem>(7)
        if (hasFps) pills.add(makeFps())
        numItems.forEach { pills.add(makeMetric(it)) }
        if (hasProfile) pills.add(makeProfile())

        val rows = if (style == FpsOverlayLayoutStyle.COMPACT) {
            if (pills.isEmpty()) emptyList() else listOf(pills)
        } else {
            buildRows(pills, maxContentW, pillGap)
        }

        val innerH = when (style) {
            FpsOverlayLayoutStyle.COMPACT -> max(15f * dp, max(textHeight(fpsPaint), textHeight(extraPaint)) + 1f * dp)
            FpsOverlayLayoutStyle.PILLS -> max(23f * dp, max(textHeight(fpsPaint), textHeight(extraPaint)) + 7f * dp)
            FpsOverlayLayoutStyle.STACKED -> max(14f * dp, textHeight(extraPaint))
        }
        val contentW = if (rows.isNotEmpty()) rows.maxOf { rowWidth(it, pillGap) } else 44f * dp
        val contentH = if (rows.isNotEmpty()) rows.size * innerH + (rows.size - 1) * rowGap else innerH
        return HudLayout(
            style = style,
            dp = dp,
            padH = padH,
            padV = padV,
            pillGap = pillGap,
            rowGap = rowGap,
            labelGap = labelGap,
            recDot = recDot,
            innerH = innerH,
            contentW = contentW,
            rows = rows,
            headerItemFps = null,
            headerItemProfile = null,
            desiredW = padH * 2f + contentW,
            desiredH = padV * 2f + contentH
        )
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val layout = computeLayout(config.showFps, numericItems(), config.showProfile)
        val specMode = MeasureSpec.getMode(widthMeasureSpec)
        val specWidth = MeasureSpec.getSize(widthMeasureSpec).toFloat()
        val fitScale = if (specMode != MeasureSpec.UNSPECIFIED && specWidth > 0f) {
            computeFitScale(layout, specWidth)
        } else {
            1f
        }
        val measuredW = ceil((layout.desiredW * fitScale).toDouble()).toInt().coerceAtLeast(1)
        val measuredH = ceil((layout.desiredH * fitScale).toDouble()).toInt().coerceAtLeast(1)
        setMeasuredDimension(
            resolveSize(measuredW, widthMeasureSpec),
            resolveSize(measuredH, heightMeasureSpec)
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val viewW = width.toFloat()
        val viewH = height.toFloat()
        if (viewW <= 0f || viewH <= 0f) return

        val layout = computeLayout(config.showFps, numericItems(), config.showProfile)
        val needsScale = layout.desiredW > viewW + 0.5f || layout.desiredH > viewH + 0.5f
        val minScale = if (layout.style == FpsOverlayLayoutStyle.COMPACT) 0.35f else 0.45f
        val fitScale = if (needsScale) {
            minOf(viewW / layout.desiredW, viewH / layout.desiredH).coerceIn(minScale, 1f)
        } else {
            1f
        }

        val w = if (needsScale) layout.desiredW else viewW
        val h = if (needsScale) layout.desiredH else viewH
        val savedCount = if (needsScale) {
            val count = canvas.save()
            val tx = ((viewW - w * fitScale) / 2f).coerceAtLeast(0f)
            val ty = ((viewH - h * fitScale) / 2f).coerceAtLeast(0f)
            canvas.translate(tx, ty)
            canvas.scale(fitScale, fitScale)
            count
        } else {
            -1
        }

        val dp = layout.dp
        val outerAlpha = config.bgAlpha.coerceIn(0.25f, 1f)
        val padH = layout.padH
        val padV = layout.padV
        val recDot = layout.recDot
        val labelGap = layout.labelGap
        val surfaceColor = blendColor(palette.background, palette.primary, 0.05f)

        when (layout.style) {
            FpsOverlayLayoutStyle.COMPACT -> {
                val radius = h / 2f
                backgroundPaint.color = surfaceColor
                backgroundPaint.alpha = (outerAlpha * 255f).roundToInt().coerceIn(0, 255)
                rect.set(0f, 0f, w, h)
                canvas.drawRoundRect(rect, radius, radius, backgroundPaint)

                val row = layout.rows.firstOrNull().orEmpty()
                val rw = rowWidth(row, layout.pillGap)
                val cy = h / 2f
                var cursorX = padH + ((w - padH * 2f) - rw) / 2f

                row.forEachIndexed { idx, pill ->
                    if (idx > 0) {
                        dotSepPaint.color = palette.onSurface
                        dotSepPaint.alpha = 96
                        canvas.drawCircle(cursorX + layout.pillGap / 2f, cy, 1.15f * dp, dotSepPaint)
                        cursorX += layout.pillGap
                    }
                    if (pill.isFps) {
                        val numText = fpsLabel()
                        val numW = fpsPaint.measureText(numText)
                        val baseline = baselineFor(fpsPaint, cy)
                        var x = cursorX
                        if (pill.showRec) {
                            canvas.drawCircle(x + recDot / 2f, cy, recDot / 2f, recDotPaint)
                            x += recDot + 4f * dp
                        }
                        fpsPaint.color = palette.primary
                        canvas.drawText(numText, x, baseline, fpsPaint)
                        x += numW + 2.5f * dp
                        labelPaint.color = palette.onSurface
                        labelPaint.alpha = 170
                        canvas.drawText("FPS", x, baseline, labelPaint)
                    } else {
                        val tag = pill.shortLabel
                        val lblW = if (tag.isNotEmpty()) labelPaint.measureText(tag) else 0f
                        val baseline = baselineFor(extraPaint, cy)
                        var x = cursorX
                        if (pill.showRec) {
                            canvas.drawCircle(x + recDot / 2f, cy, recDot / 2f, recDotPaint)
                            x += recDot + 4f * dp
                        }
                        if (tag.isNotEmpty()) {
                            labelPaint.color = palette.onSurface
                            labelPaint.alpha = 158
                            canvas.drawText(tag, x, baseline, labelPaint)
                            x += lblW + labelGap
                        }
                        extraPaint.color = if (pill.isProfile) palette.primary else palette.onSurface
                        canvas.drawText(pill.value, x, baseline, extraPaint)
                    }
                    cursorX += pill.width
                }
            }

            FpsOverlayLayoutStyle.PILLS -> {
                val innerH = layout.innerH
                val innerR = innerH / 2f
                val pillAlpha = (outerAlpha * 255f).roundToInt().coerceIn(0, 255)
                var cursorY = padV

                layout.rows.forEach { row ->
                    val rw = rowWidth(row, layout.pillGap)
                    val cy = cursorY + innerH / 2f
                    var cursorX = (w - rw) / 2f

                    row.forEachIndexed { idx, pill ->
                        if (idx > 0) cursorX += layout.pillGap
                        val tintRatio = when {
                            pill.isFps -> 0.30f
                            pill.isProfile -> 0.20f
                            else -> 0.08f
                        }
                        itemPillPaint.color = blendColor(palette.background, palette.primary, tintRatio)
                        itemPillPaint.alpha = pillAlpha
                        rect.set(cursorX, cursorY, cursorX + pill.width, cursorY + innerH)
                        canvas.drawRoundRect(rect, innerR, innerR, itemPillPaint)

                        val recExtra = if (pill.showRec) recDot + 4f * dp else 0f
                        if (pill.isFps) {
                            val numText = fpsLabel()
                            val numW = fpsPaint.measureText(numText)
                            val unitW = labelPaint.measureText("FPS")
                            val contentW = recExtra + numW + 2.5f * dp + unitW
                            val baseline = baselineFor(fpsPaint, cy)
                            var x = cursorX + (pill.width - contentW) / 2f
                            if (pill.showRec) {
                                canvas.drawCircle(x + recDot / 2f, cy, recDot / 2f, recDotPaint)
                                x += recDot + 4f * dp
                            }
                            fpsPaint.color = palette.onSurface
                            canvas.drawText(numText, x, baseline, fpsPaint)
                            x += numW + 2.5f * dp
                            labelPaint.color = palette.primary
                            labelPaint.alpha = 240
                            canvas.drawText("FPS", x, baseline, labelPaint)
                        } else {
                            val tag = pill.label
                            val lblW = if (tag.isNotEmpty()) labelPaint.measureText(tag) else 0f
                            val valW = extraPaint.measureText(pill.value)
                            val contentW = recExtra + (if (tag.isNotEmpty()) lblW + labelGap else 0f) + valW
                            val baseline = baselineFor(extraPaint, cy)
                            var x = cursorX + (pill.width - contentW) / 2f
                            if (pill.showRec) {
                                canvas.drawCircle(x + recDot / 2f, cy, recDot / 2f, recDotPaint)
                                x += recDot + 4f * dp
                            }
                            if (tag.isNotEmpty()) {
                                labelPaint.color = palette.onSurface
                                labelPaint.alpha = 162
                                canvas.drawText(tag, x, baseline, labelPaint)
                                x += lblW + labelGap
                            }
                            extraPaint.color = palette.onSurface
                            canvas.drawText(pill.value, x, baseline, extraPaint)
                        }
                        cursorX += pill.width
                    }
                    cursorY += innerH + layout.rowGap
                }
            }

            FpsOverlayLayoutStyle.STACKED -> {
                val radius = 14f * dp
                backgroundPaint.color = surfaceColor
                backgroundPaint.alpha = (outerAlpha * 255f).roundToInt().coerceIn(0, 255)
                rect.set(0f, 0f, w, h)
                canvas.drawRoundRect(rect, radius, radius, backgroundPaint)

                val fpsItem = layout.headerItemFps
                val profileItem = layout.headerItemProfile
                val hasTop = fpsItem != null || profileItem != null
                var cursorY = padV

                if (hasTop) {
                    val headerH = max(20f * dp, textHeight(fpsPaint) + 2f * dp)
                    val cy = cursorY + headerH / 2f

                    if (fpsItem != null) {
                        val numText = fpsLabel()
                        val numW = fpsPaint.measureText(numText)
                        val baseline = baselineFor(fpsPaint, cy)
                        var x = padH
                        if (fpsItem.showRec) {
                            canvas.drawCircle(x + recDot / 2f, cy, recDot / 2f, recDotPaint)
                            x += recDot + 4f * dp
                        }
                        fpsPaint.color = palette.onSurface
                        canvas.drawText(numText, x, baseline, fpsPaint)
                        x += numW + 3f * dp
                        labelPaint.color = palette.primary
                        labelPaint.alpha = 240
                        canvas.drawText("FPS", x, baseline, labelPaint)
                    }

                    if (profileItem != null) {
                        val badgeH = 17f * dp
                        val badgeR = badgeH / 2f
                        val badgeLeft = if (fpsItem != null) {
                            w - padH - profileItem.width
                        } else {
                            (w - profileItem.width) / 2f
                        }
                        itemPillPaint.color = blendColor(palette.background, palette.primary, 0.28f)
                        itemPillPaint.alpha = ((outerAlpha + 0.08f).coerceAtMost(1f) * 255f).roundToInt().coerceIn(0, 255)
                        rect.set(badgeLeft, cy - badgeH / 2f, badgeLeft + profileItem.width, cy + badgeH / 2f)
                        canvas.drawRoundRect(rect, badgeR, badgeR, itemPillPaint)

                        val valW = extraPaint.measureText(profileItem.value)
                        val recExtra = if (profileItem.showRec) recDot + 4f * dp else 0f
                        var x = badgeLeft + (profileItem.width - (recExtra + valW)) / 2f
                        if (profileItem.showRec) {
                            canvas.drawCircle(x + recDot / 2f, cy, recDot / 2f, recDotPaint)
                            x += recDot + 4f * dp
                        }
                        extraPaint.color = palette.onSurface
                        canvas.drawText(profileItem.value, x, baselineFor(extraPaint, cy), extraPaint)
                    }
                    cursorY += headerH
                }

                if (hasTop && layout.rows.isNotEmpty()) {
                    val divY = cursorY + 5f * dp
                    dividerPaint.strokeWidth = 0.75f * dp
                    dividerPaint.color = palette.onSurface
                    dividerPaint.alpha = 34
                    canvas.drawLine(padH, divY, w - padH, divY, dividerPaint)
                    cursorY += 10f * dp
                }

                val rowH = layout.innerH
                layout.rows.forEach { row ->
                    val pill = row.firstOrNull() ?: return@forEach
                    val cy = cursorY + rowH / 2f
                    val baseline = baselineFor(extraPaint, cy)
                    var leftX = padH
                    if (pill.showRec) {
                        canvas.drawCircle(leftX + recDot / 2f, cy, recDot / 2f, recDotPaint)
                        leftX += recDot + 4f * dp
                    }
                    labelPaint.color = palette.onSurface
                    labelPaint.alpha = 165
                    canvas.drawText(pill.label, leftX, baseline, labelPaint)

                    val valW = extraPaint.measureText(pill.value)
                    extraPaint.color = palette.onSurface
                    canvas.drawText(pill.value, w - padH - valW, baseline, extraPaint)

                    cursorY += rowH + layout.rowGap
                }
            }
        }

        if (savedCount != -1) {
            canvas.restoreToCount(savedCount)
        }
    }

    private fun fpsLabel(): String = if (telemetry.fps > 0) telemetry.fps.toString() else "--"

    private fun baselineFor(paint: Paint, centerY: Float): Float {
        val metrics = paint.fontMetrics
        return centerY - (metrics.ascent + metrics.descent) / 2f
    }

    private var downRawX = 0f
    private var downRawY = 0f

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downRawX = event.rawX
                downRawY = event.rawY
                dragging = false
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val totalDx = event.rawX - downRawX
                val totalDy = event.rawY - downRawY
                if (!dragging && hypot(totalDx, totalDy) > touchSlop) {
                    dragging = true
                    onDragStart?.invoke()
                }
                if (dragging) {
                    onDrag?.invoke(totalDx, totalDy)
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (dragging) {
                    dragging = false
                    onDragEnd?.invoke()
                } else {
                    performClick()
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                if (dragging) {
                    dragging = false
                    onDragEnd?.invoke()
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        super.performClick()
        onTapToggleBench?.invoke()
        return true
    }
}

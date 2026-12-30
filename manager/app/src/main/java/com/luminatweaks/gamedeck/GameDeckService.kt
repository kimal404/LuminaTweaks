package com.luminatweaks.gamedeck

import android.app.ActivityOptions
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.hardware.display.DisplayManager
import android.content.pm.ApplicationInfo
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.Rect
import android.app.ActivityManager
import android.media.AudioManager
import android.media.MediaScannerConnection
import android.os.BatteryManager
import android.os.Environment
import android.os.SystemClock
import android.os.PowerManager
import android.view.KeyEvent
import android.view.View
import java.io.File
import java.text.SimpleDateFormat
import java.util.concurrent.TimeUnit
import java.util.Date
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.Log
import android.view.Choreographer
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.AndroidUiDispatcher
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.compositionContext
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.luminatweaks.MainActivity
import com.luminatweaks.R
import com.luminatweaks.data.AppProfileConfig
import com.luminatweaks.data.ConfigRepository
import com.luminatweaks.data.DaemonManager
import com.luminatweaks.data.LiveSessionFeed
import com.luminatweaks.data.SysfsTelemetry
import com.luminatweaks.service.FloatingFpsService
import com.luminatweaks.ui.screen.FloatingFpsConfig
import com.luminatweaks.ui.screen.FloatingFpsPrefs
import com.luminatweaks.ui.theme.LuminaTheme
import com.luminatweaks.util.DeviceUtil
import com.luminatweaks.util.TempSensorSource
import com.luminatweaks.util.ThermalSensorReader
import com.luminatweaks.util.RootUtil
import java.lang.ref.WeakReference
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class GameDeckService : Service(), LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {

    companion object {
        private const val CHANNEL_ID = "lumina_game_deck_channel"
        private const val NOTIFICATION_ID = 4046
        private const val GAME_STALE_GRACE_MS = 10_000L
        private const val GAME_PROBE_INTERVAL_MS = 2_000L
        private const val HIDDEN_POLL_MS = 1_500L
        private const val COLLAPSED_POLL_MS = 1_500L
        private const val EXPANDED_POLL_MS = 1_000L
        private const val ROOT_LOAD_INTERVAL_MS = 3_000L
        private const val STATUS_BANNER_MS = 2_200L
        private val WHITESPACE = Regex("\\s+")
        private val GPU_METRIC_NUMBER = Regex("""-?\d+(?:\.\d+)?""")
        private const val ROOT_LOAD_SCRIPT =
            "head -n 1 /proc/stat 2>/dev/null; " +
                "for p in " +
                "/sys/class/kgsl/kgsl-3d0/gpubusy " +
                "/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage " +
                "/sys/module/ged/parameters/gpu_loading " +
                "/sys/kernel/ged/hal/gpu_utilization " +
                "/sys/kernel/ged/hal/gpu_loading " +
                "/sys/kernel/gpu/gpu_busy " +
                "/sys/class/misc/mali0/device/utilization " +
                "/sys/class/misc/mali0/device/utilisation " +
                "/proc/mali/utilization " +
                "/sys/class/devfreq/*gpu*/gpu_busy_percentage " +
                "/sys/class/devfreq/*gpu*/gpu_loading " +
                "/sys/class/devfreq/*gpu*/load " +
                "/sys/class/devfreq/*mali*/load " +
                "/sys/devices/platform/*mali*/utilisation " +
                "/sys/devices/platform/*mali*/utilization; " +
                "do if [ -r \"\$p\" ]; then echo \"L:\$p\"; head -n 1 \"\$p\" 2>/dev/null; fi; done"
        private const val REOPEN_COOLDOWN_MS = 160L
        private const val EXPANDED_HEIGHT_FRACTION = 0.86f
        private const val EXPANDED_MAX_HEIGHT_DP = 348f
        private const val COLLAPSED_WIDTH_DP = 28f
        private const val COLLAPSED_HEIGHT_DP = 96f
        private const val EDGE_MARGIN_DP = 12f

        const val ACTION_SYNC = "com.luminatweaks.action.GAME_DECK_SYNC"
        const val ACTION_SHOW_NOW = "com.luminatweaks.action.GAME_DECK_SHOW_NOW"
        const val ACTION_HIDE_NOW = "com.luminatweaks.action.GAME_DECK_HIDE_NOW"
        const val ACTION_STOP = "com.luminatweaks.action.GAME_DECK_STOP"
        const val ACTION_GAME_START = "com.luminatweaks.action.GAME_DECK_GAME_START"
        const val ACTION_GAME_STOP = "com.luminatweaks.action.GAME_DECK_GAME_STOP"

        @Volatile
        private var isServiceRunning = false

        @Volatile
        private var runningInstance: WeakReference<GameDeckService>? = null

        suspend fun ensureOverlayPermission(context: Context): Boolean =
            FloatingFpsService.ensureOverlayPermission(context)

        fun sync(context: Context, config: GameDeckConfig = GameDeckPrefs.load(context)) {
            if (!config.enabled) {
                context.stopService(Intent(context, GameDeckService::class.java))
                return
            }
            if (config.autoGame) {
                if (isServiceRunning) {
                    runCatching {
                        context.startService(Intent(context, GameDeckService::class.java).apply {
                            action = ACTION_SYNC
                        })
                    }
                }
                return
            }
            startCompat(context, Intent(context, GameDeckService::class.java).apply {
                action = ACTION_SYNC
            })
        }

        fun onGameStart(context: Context) {
            val config = GameDeckPrefs.load(context)
            if (!config.enabled) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) return
            startCompat(context, Intent(context, GameDeckService::class.java).apply {
                action = ACTION_GAME_START
            })
        }

        fun onGameStop(context: Context) {
            val instance = runningInstance?.get()
            instance?.daemonGameActive = false
            val config = GameDeckPrefs.load(context)
            if (!config.enabled || !config.autoGame) return
            if (instance?.manualOverride == true) return
            runCatching {
                context.stopService(Intent(context, GameDeckService::class.java))
            }
        }

        fun showNow(context: Context) {
            startCompat(context, Intent(context, GameDeckService::class.java).apply {
                action = ACTION_SHOW_NOW
            })
        }

        fun hideNow(context: Context) {
            startCompat(context, Intent(context, GameDeckService::class.java).apply {
                action = ACTION_HIDE_NOW
            })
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

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    private val uiState = mutableStateOf(GameDeckUiState())
    private val isWindowExpandedState = mutableStateOf(false)
    private val isHandlePressedState = mutableStateOf(false)
    private val isHandleVisibleState = mutableStateOf(true)
    private val edgeYOffsetState = mutableStateOf(0)
    private val sysfs = SysfsTelemetry()

    private lateinit var windowManager: WindowManager
    private var hostView: FrameLayout? = null
    private var handleComposeView: ComposeView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var panelHostView: FrameLayout? = null
    private var composeView: ComposeView? = null
    private var panelLayoutParams: WindowManager.LayoutParams? = null
    private var crosshairView: CrosshairOverlayView? = null
    private var floatingRecordView: ComposeView? = null
    private var floatingRecordParams: WindowManager.LayoutParams? = null
    private var crosshairConfig = CrosshairConfig()
    private var colorFilterConfig = ColorFilterConfig()
    private var gameLockConfig = GameLockConfig()
    private var gameLockCaps = GameLockCaps()
    private val gameLockOverlay by lazy { GameLockOverlay(this, windowManager) }
    private var mappingConfig = MappingConfig(false, emptyList(), emptyList())
    private var mappingBusy = false
    private val mappingClient by lazy { GameDeckFreeformClient(this) }
    private val touchInjector by lazy {
        TouchInjector(mappingClient, { realScreenSize().first }, { realScreenSize().second }, ::displayRotation)
    }
    private val touchCapture by lazy { TouchCapture(mappingClient, ::displayRotation) }
    private val macroPlayer: MacroPlayer by lazy {
        MacroPlayer(serviceScope, touchInjector) { playingId ->
            val repeating = playingId != null &&
                mappingConfig.macros.firstOrNull { it.id == playingId }?.repeat == true
            mappingOverlay.setPlayingMacroState(playingId, repeating)
        }
    }
    private val mappingOverlay: MappingOverlayController by lazy {
        MappingOverlayController(
            context = this,
            windowManager = windowManager,
            lifecycleOwner = this,
            viewModelStoreOwner = this,
            savedStateRegistryOwner = this,
            recomposerProvider = { recomposer },
            injector = touchInjector,
            player = macroPlayer
        )
    }
    private val mappingActions by lazy {
        MappingActions(
            onConfigChange = ::updateMappingConfig,
            onEditLayout = ::startMappingEdit,
            onEditButton = ::startMappingEditButton,
            onEditMacro = ::startMappingEditMacro,
            onAddTapTrigger = ::addTapTriggerAndEdit,
            onRecord = ::startMacroRecord,
            onPlayMacro = ::playMacroTest,
            onImportPreset = ::startPresetImport,
            onInputFocusChange = ::setMappingInputFocused
        )
    }
    private var screenRecordConfig = ScreenRecordConfig()
    private var recordStateJob: Job? = null
    private var lastHandledRecordNoticeKey = 0L
    private var pendingExpandFrameCallback: Choreographer.FrameCallback? = null
    private var telemetryJob: Job? = null
    private var transitionJob: Job? = null
    private var recomposer: Recomposer? = null
    private var recomposerJob: Job? = null
    private var lastForegroundPkg: String? = null
    private var lastForegroundTs: Long = 0L

    private var activeConfig = GameDeckConfig()
    private var isAttached = false
    private var isExpanded = false
    private var isCollapsing = false
    private var isAppPickerOpen = false
    private var isWidgetEditorOpen = false
    private var lastRamStatusLabel = "Pangkas latar"
    private var dashboardWidgets = GameDeckPrefs.DashboardWidgets()
    private var keepScreenOnEnabled = false
    private var edgeYOffsetPx = 0
    private var reopenBlockedUntilMs = 0L
    private var manualOverride: Boolean? = null
    private var daemonGameActive = false
    private var wasGameActive = false
    private var lastGameSeenMs = 0L
    private var lastMetricsMs = 0L
    private var windowKey = ""
    private var freeformUnlocked = false
    private var freeformManager: GameDeckFreeformManager? = null

    private var pendingOverrideLabel: String? = null
    private var pendingOverrideUntilMs = 0L
    private var profileAutoMode = true
    private var lastSliderInteractionMs = 0L
    private var lastNonZeroVolumePct = 50
    private var brightnessApplyJob: Job? = null
    private var volumeApplyJob: Job? = null
    private var lastValidFps = 0
    private var lastValidFpsMs = 0L
    private var lastCpuPercent = 0
    private var lastGpuPercent = 0
    private var cachedRrModes: List<Int>? = null
    private var cachedQuickAppsKey = ""
    private var cachedQuickApps: List<GameDeckQuickApp> = emptyList()
    private var lastGameProbeMs = 0L
    private var lastGameProbeResult = false
    private var statusBannerJob: Job? = null
    private var floatingHudSyncJob: Job? = null
    private var lastRootLoadMs = 0L
    private var rootPrevTotal = 0L
    private var rootPrevIdle = 0L
    private var lastRootCpu = 0
    private var lastRootGpu = 0
    private var sysfsUnlocked = false

    override fun onCreate() {
        super.onCreate()
        isServiceRunning = true
        runningInstance = WeakReference(this)
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        createNotificationChannel()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        val currentOverride = DeviceUtil.readSystemProperty("sys.lumina.profile_override") ?: "Auto"
        profileAutoMode = currentOverride.equals("Auto", ignoreCase = true)
        uiState.value = uiState.value.copy(
            profileAutoMode = profileAutoMode,
            profileOverride = currentOverride
        )
        freeformManager = GameDeckFreeformManager(
            context = this,
            windowManager = windowManager,
            lifecycleOwner = this,
            viewModelStoreOwner = this,
            savedStateRegistryOwner = this,
            scope = serviceScope,
            onFallback = ::launchFreeformFallback
        )
        startForegroundCompat()
        serviceScope.launch(Dispatchers.IO) { unlockSysfsOnce() }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        activeConfig = GameDeckPrefs.load(this)
        dashboardWidgets = GameDeckPrefs.loadWidgets(this)
        crosshairConfig = CrosshairPrefs.load(this)
        colorFilterConfig = ColorFilterPrefs.load(this)
        screenRecordConfig = ScreenRecordPrefs.load(this)
        mappingConfig = MappingStore.load(this)
        gameLockConfig = GameLockPrefs.load(this)
        ensureRecordStateObserver()
        uiState.value = uiState.value.copy(
            crosshair = crosshairConfig,
            colorFilter = colorFilterConfig,
            mapping = mappingConfig,
            screenRecordConfig = screenRecordConfig,
            gameLock = gameLockConfig,
            gameLockCaps = gameLockCaps
        )
        uiState.value = uiState.value.copy(
            side = activeConfig.side,
            opacity = activeConfig.opacity,
            blurRadiusDp = activeConfig.blurRadiusDp,
            telemetryStyle = activeConfig.telemetryStyle,
            cornerRadiusDp = activeConfig.cornerRadiusDp,
            density = activeConfig.density,
            handleStyle = activeConfig.handleStyle,
            showRailApps = activeConfig.showRailApps,
            autoCollapseOnAppLaunch = activeConfig.autoCollapseOnAppLaunch,
            hapticEnabled = activeConfig.hapticEnabled,
            handleAlpha = activeConfig.handleAlpha,
            handleHeightDp = activeConfig.handleHeightDp,
            handleHintPulse = activeConfig.handleHintPulse,
            panelHeightPercent = activeConfig.panelHeightPercent,
            keepScreenOn = keepScreenOnEnabled,
            showTelemetryWidget = dashboardWidgets.showTelemetry,
            showProfileWidget = dashboardWidgets.showProfile,
            showMusicWidget = dashboardWidgets.showMusic,
            showRefreshRateWidget = dashboardWidgets.showRefreshRate,
            showChargeHoldWidget = dashboardWidgets.showChargeHold,
            showFpsMonitorWidget = dashboardWidgets.showFpsMonitor,
            showScreenRecordWidget = dashboardWidgets.showScreenRecord,
            showFpsLogWidget = dashboardWidgets.showFpsLog,
            showKeepScreenOnWidget = dashboardWidgets.showKeepScreenOn,
            showSlidersWidget = dashboardWidgets.showSliders,
            widgetOrder = dashboardWidgets.order
        )
        LuminaMediaListenerService.bind(this) { pushLiveMediaToUi() }
        serviceScope.launch(Dispatchers.IO) {
            val listenerComp = "${packageName}/${LuminaMediaListenerService::class.java.name}"
            runCatching { RootUtil.runAsRoot("cmd notification allow_listener $listenerComp") }
            LuminaMediaListenerService.syncSessions(this@GameDeckService)
        }
        serviceScope.launch(Dispatchers.IO) {
            val probed = GameLockRoot.probeCaps()
            val shouldApply = withContext(Dispatchers.Main) {
                gameLockCaps = probed
                uiState.value = uiState.value.copy(gameLockCaps = probed)
                if (isAttached) gameLockConfig else null
            }
            if (shouldApply != null) {
                GameLockRoot.apply(shouldApply, probed)
            }
        }
        edgeYOffsetPx = activeConfig.edgeYOffsetPx
        edgeYOffsetState.value = edgeYOffsetPx
        when (intent?.action) {
            ACTION_GAME_START -> {
                if (!activeConfig.enabled || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this))) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                daemonGameActive = true
                manualOverride = null
                lastGameSeenMs = System.currentTimeMillis()
                startForegroundCompat()
                if (!isAttached && !isKeyguardLocked()) {
                    attachOverlay()
                }
                startTelemetryLoop()
                lastMetricsMs = 0L
                return START_STICKY
            }
            ACTION_GAME_STOP -> {
                daemonGameActive = false
                if (activeConfig.autoGame && manualOverride != true) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                startTelemetryLoop()
                return START_STICKY
            }
            ACTION_SHOW_NOW -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                manualOverride = true
                startForegroundCompat()
                startTelemetryLoop()
                lastMetricsMs = 0L
                return START_STICKY
            }
            ACTION_HIDE_NOW -> {
                manualOverride = false
                daemonGameActive = false
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_STOP -> {
                GameDeckPrefs.save(
                    this,
                    activeConfig.copy(enabled = false, edgeYOffsetPx = edgeYOffsetPx)
                )
                manualOverride = false
                daemonGameActive = false
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_SYNC -> {
                manualOverride = null
                if (activeConfig.autoGame && !daemonGameActive && !wasGameActive) {
                    stopSelf()
                    return START_NOT_STICKY
                }
            }
        }

        if (!activeConfig.enabled && manualOverride != true) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (activeConfig.autoGame && !daemonGameActive && !wasGameActive && manualOverride != true) {
            stopSelf()
            return START_NOT_STICKY
        }

        startForegroundCompat()
        startTelemetryLoop()
        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        cachedRrModes = null
        updateWindowLayout()
        freeformManager?.onConfigurationChanged()
        if (isAttached && !mappingBusy) syncMappingOverlay()
        if (isAttached) {
            syncGameLockOverlay(enabled = !isExpanded)
        }
    }

    override fun onDestroy() {
        isServiceRunning = false
        if (runningInstance?.get() === this) {
            runningInstance = null
        }
        daemonGameActive = false
        recordStateJob?.cancel()
        GameDeckRecordService.stopRecording(this)
        telemetryJob?.cancel()
        transitionJob?.cancel()
        floatingHudSyncJob?.cancel()
        touchCapture.stop()
        gameLockOverlay.hide()
        CoroutineScope(Dispatchers.IO).launch { GameLockRoot.restoreAll() }
        freeformManager?.releaseAll()
        detachOverlay()
        mappingClient.shutdown()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startTelemetryLoop() {
        if (telemetryJob?.isActive == true) return
        telemetryJob = serviceScope.launch {
            while (isActive) {
                val now = System.currentTimeMillis()
                val config = activeConfig
                val interactive = getSystemService(PowerManager::class.java)?.isInteractive != false
                if (!interactive) {
                    if (isAttached) {
                        detachOverlay()
                    }
                    delay(HIDDEN_POLL_MS)
                    continue
                }

                val feed = withContext(Dispatchers.IO) { LiveSessionFeed.read(this@GameDeckService) }
                val fgGame = withContext(Dispatchers.IO) { isForegroundGameActive(now) }
                val feedGame = feed?.gameActive
                if (daemonGameActive && feedGame == false && !fgGame) {
                    daemonGameActive = false
                }
                val gameActive = daemonGameActive || (feedGame == true) || fgGame
                if (gameActive) {
                    lastGameSeenMs = now
                }
                if (gameActive && !wasGameActive) {
                    manualOverride = null
                }
                if (!gameActive && manualOverride != true && !profileAutoMode &&
                    lastGameSeenMs > 0L && now - lastGameSeenMs > GAME_STALE_GRACE_MS
                ) {
                    profileAutoMode = true
                    withContext(Dispatchers.IO) { DaemonManager.clearProfileOverride() }
                }
                wasGameActive = gameActive

                if (!config.enabled && manualOverride != true) {
                    stopSelf()
                    break
                }

                val autoVisible = config.enabled && (
                    !config.autoGame ||
                        gameActive ||
                        (lastGameSeenMs > 0L && now - lastGameSeenMs <= GAME_STALE_GRACE_MS)
                    )
                val visible = (manualOverride ?: autoVisible) && !isKeyguardLocked()

                if (!visible) {
                    if (isAttached) {
                        detachOverlay()
                    }
                    if (config.autoGame && manualOverride != true && !isKeyguardLocked()) {
                        stopSelf()
                        break
                    }
                    delay(HIDDEN_POLL_MS)
                    continue
                }

                if (!isAttached) {
                    attachOverlay()
                    updateNotification()
                }

                val nextKey = "${config.side.key}|${isWindowExpandedState.value}|${config.blurRadiusDp}|$isWidgetEditorOpen"
                if (nextKey != windowKey) {
                    windowKey = nextKey
                    updateWindowLayout()
                }

                if (!isExpanded) {
                    delay(COLLAPSED_POLL_MS)
                    continue
                }

                if (now - lastMetricsMs >= EXPANDED_POLL_MS ||
                    uiState.value.quickApps.size != config.quickApps.size
                ) {
                    lastMetricsMs = now
                    val snapshot = withContext(Dispatchers.IO) { collectSnapshot(config, true, feed) }
                    if (pendingOverrideLabel != null &&
                        (snapshot.profileOverride == pendingOverrideLabel ||
                            now >= pendingOverrideUntilMs)
                    ) {
                        pendingOverrideLabel = null
                    }
                    uiState.value = uiState.value.copy(
                        expanded = isExpanded,
                        side = config.side,
                        opacity = config.opacity,
                        blurRadiusDp = config.blurRadiusDp,
                        telemetryStyle = config.telemetryStyle,
                        cornerRadiusDp = config.cornerRadiusDp,
                        density = config.density,
                        handleStyle = config.handleStyle,
                        showRailApps = config.showRailApps,
                        autoCollapseOnAppLaunch = config.autoCollapseOnAppLaunch,
                        hapticEnabled = config.hapticEnabled,
                        handleAlpha = config.handleAlpha,
                        handleHeightDp = config.handleHeightDp,
                        handleHintPulse = config.handleHintPulse,
                        panelHeightPercent = config.panelHeightPercent,
                        fps = snapshot.fps,
                        frametimeMs = snapshot.frametimeMs,
                        targetHz = snapshot.targetHz,
                        cpuPercent = snapshot.cpuPercent,
                        gpuPercent = snapshot.gpuPercent,
                        tempLabel = snapshot.tempLabel,
                        batteryPercent = snapshot.batteryPercent,
                        profile = snapshot.profile,
                        profileOverride = pendingOverrideLabel ?: snapshot.profileOverride,
                        profileAutoMode = profileAutoMode,
                        isCharging = snapshot.isCharging,
                        isBatterySaver = snapshot.isBatterySaver,
                        chargeHoldEnabled = snapshot.chargeHoldEnabled,
                        rrModes = snapshot.rrModes,
                        selectedRrHz = snapshot.selectedRrHz,
                        rrPerApp = snapshot.rrPerApp,
                        gamePackage = snapshot.gamePackage,
                        brightnessPercent = if (now - lastSliderInteractionMs > 1_800L) snapshot.brightnessPercent else uiState.value.brightnessPercent,
                        volumePercent = if (now - lastSliderInteractionMs > 1_800L) snapshot.volumePercent else uiState.value.volumePercent,
                        volumeMuted = if (now - lastSliderInteractionMs > 1_800L) snapshot.volumeMuted else uiState.value.volumeMuted,
                        dndEnabled = snapshot.dndEnabled,
                        autoBrightnessLocked = snapshot.autoBrightnessLocked,
                        rotationLocked = snapshot.rotationLocked,
                        ramStatusLabel = lastRamStatusLabel,
                        showTelemetryWidget = dashboardWidgets.showTelemetry,
                        showProfileWidget = dashboardWidgets.showProfile,
                        showMusicWidget = dashboardWidgets.showMusic,
                        showRefreshRateWidget = dashboardWidgets.showRefreshRate,
                        showChargeHoldWidget = dashboardWidgets.showChargeHold,
                        showFpsMonitorWidget = dashboardWidgets.showFpsMonitor,
                        showScreenRecordWidget = dashboardWidgets.showScreenRecord,
                        showFpsLogWidget = dashboardWidgets.showFpsLog,
                        showKeepScreenOnWidget = dashboardWidgets.showKeepScreenOn,
                        showSlidersWidget = dashboardWidgets.showSliders,
                        widgetOrder = dashboardWidgets.order,
                        keepScreenOn = keepScreenOnEnabled,
                        musicTitle = snapshot.musicTitle,
                        musicArtist = snapshot.musicArtist,
                        musicPackage = snapshot.musicPackage,
                        musicArt = snapshot.musicArt,
                        isMusicPlaying = snapshot.isMusicPlaying,
                        musicPositionMs = snapshot.musicPositionMs,
                        musicDurationMs = snapshot.musicDurationMs,
                        floatingHud = snapshot.floatingHud,
                        isBenchmarkRecording = snapshot.isBenchmarkRecording,
                        quickApps = snapshot.quickApps
                    )
                }
                delay(EXPANDED_POLL_MS)
            }
        }
    }

    private data class DeckSnapshot(
        val fps: Int,
        val frametimeMs: Float,
        val targetHz: Int,
        val cpuPercent: Int,
        val gpuPercent: Int,
        val tempLabel: String,
        val batteryPercent: Int,
        val profile: String,
        val profileOverride: String,
        val isCharging: Boolean,
        val isBatterySaver: Boolean,
        val chargeHoldEnabled: Boolean,
        val rrModes: List<Int>,
        val selectedRrHz: Int?,
        val rrPerApp: Boolean,
        val gamePackage: String?,
        val brightnessPercent: Int,
        val volumePercent: Int,
        val volumeMuted: Boolean,
        val dndEnabled: Boolean,
        val autoBrightnessLocked: Boolean,
        val rotationLocked: Boolean,
        val musicTitle: String,
        val musicArtist: String,
        val musicPackage: String?,
        val musicArt: Bitmap?,
        val isMusicPlaying: Boolean,
        val musicPositionMs: Long,
        val musicDurationMs: Long,
        val floatingHud: FloatingFpsConfig,
        val isBenchmarkRecording: Boolean,
        val quickApps: List<GameDeckQuickApp>
    )

    private suspend fun collectSnapshot(
        config: GameDeckConfig,
        collectHeavy: Boolean,
        feed: com.luminatweaks.data.LiveFeedSample?
    ): DeckSnapshot {
        val hz = readDisplayHz().coerceAtLeast(30)
        val rawFps = if (collectHeavy) (feed?.fps?.takeIf { it > 0f } ?: 0f) else 0f
        val nowSampleMs = System.currentTimeMillis()
        val fps = if (rawFps > 0f) {
            val rounded = rawFps.roundToInt().coerceIn(1, hz)
            lastValidFps = rounded
            lastValidFpsMs = nowSampleMs
            rounded
        } else if (lastValidFps > 0 && nowSampleMs - lastValidFpsMs <= 2_500L) {
            lastValidFps.coerceIn(1, hz)
        } else {
            lastValidFps = 0
            0
        }
        val frametime = when {
            !collectHeavy -> 0f
            feed != null && feed.frametimeMs > 0f -> feed.frametimeMs
            fps > 0 -> 1000f / fps
            else -> 0f
        }

        val battery = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?.let { intent ->
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                if (level >= 0) (level * 100f / scale).roundToInt() else 0
            } ?: 0

        val quickApps = resolveQuickApps(config)

        val feedCpu = feed?.cpuPercent?.takeIf { it >= 0f }
        val feedGpu = feed?.gpuPercent?.takeIf { it >= 0f }
        val directCpu = if (collectHeavy && feedCpu == null) {
            sysfs.cpuPercent()?.roundToInt()?.coerceIn(0, 100)
        } else {
            null
        }
        val directGpu = if (collectHeavy && feedGpu == null) {
            sysfs.gpuPercent()?.roundToInt()?.coerceIn(0, 100)
        } else {
            null
        }
        val rootLoad = if (collectHeavy && feed == null && (directCpu == null || directGpu == null)) {
            sampleRootLoad()
        } else {
            null
        }
        val cpu = when {
            !collectHeavy -> lastCpuPercent
            feedCpu != null -> {
                lastCpuPercent = feedCpu.roundToInt().coerceIn(0, 100)
                lastCpuPercent
            }
            directCpu != null -> {
                lastCpuPercent = directCpu
                lastCpuPercent
            }
            rootLoad != null && rootLoad.first > 0 -> {
                lastCpuPercent = rootLoad.first
                lastCpuPercent
            }
            else -> readCpuLoad()
        }
        val measuredGpu = when {
            !collectHeavy -> lastGpuPercent
            feedGpu != null -> {
                lastGpuPercent = feedGpu.roundToInt().coerceIn(0, 100)
                lastGpuPercent
            }
            directGpu != null -> {
                lastGpuPercent = directGpu
                lastGpuPercent
            }
            rootLoad != null && rootLoad.second > 0 -> {
                lastGpuPercent = rootLoad.second
                lastGpuPercent
            }
            else -> readGpuLoad()
        }
        val gpu = if (measuredGpu > 0) {
            measuredGpu
        } else if (collectHeavy && cpu > 0) {
            estimateGpuPercent(cpu, fps, hz)
        } else {
            measuredGpu
        }

        val profileProp = DeviceUtil.readSystemProperty("sys.lumina.profile") ?: "Balanced"
        val overrideProp = DeviceUtil.readSystemProperty("sys.lumina.profile_override") ?: "Auto"

        val brightnessPct = readSystemBrightnessPercent()

        val am = getSystemService(AudioManager::class.java)
        val maxVol = am?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 15
        val curVol = am?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 8
        val volumePct = ((curVol * 100f) / maxVol).roundToInt().coerceIn(0, 100)
        if (volumePct > 0) {
            lastNonZeroVolumePct = volumePct
        }
        if (isExpanded && dashboardWidgets.showMusic) {
            LuminaMediaListenerService.syncSessions(this)
        }
        val liveMedia = LuminaMediaListenerService.currentMedia
        val resolvedMediaArtist = liveMedia.artist.ifBlank {
            liveMedia.packageName?.let { pkg ->
                runCatching {
                    packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
                }.getOrDefault("")
            }.orEmpty()
        }

        val batteryIntent = runCatching {
            registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val statusExtra = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val pluggedExtra = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val isCharging = statusExtra == BatteryManager.BATTERY_STATUS_CHARGING ||
            (statusExtra == BatteryManager.BATTERY_STATUS_FULL && pluggedExtra != 0) ||
            pluggedExtra != 0
        val isBatterySaver = getSystemService(PowerManager::class.java)?.isPowerSaveMode == true

        val autoBrightnessLocked = runCatching {
            Settings.System.getInt(
                contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
            ) == Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
        }.getOrDefault(false)

        val rotationLocked = runCatching {
            Settings.System.getInt(
                contentResolver,
                Settings.System.ACCELEROMETER_ROTATION,
                1
            ) == 0
        }.getOrDefault(false)

        val gamePackage = feed?.packageName?.takeIf { it.isNotBlank() }
            ?: lastForegroundPkg?.takeIf { ConfigRepository.isAppActive(it) }
        val rrModeMap = if (gamePackage != null) {
            runCatching { ConfigRepository.getRefreshRateModes() }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
        val activeAppConfig = gamePackage
            ?.let { runCatching { ConfigRepository.getAppConfigs()[it] }.getOrNull() }
        val configuredRr = activeAppConfig
            ?.refreshRate
            ?.takeIf { it.isNotBlank() && !it.equals("default", ignoreCase = true) }
        val chargeHoldEnabled = activeAppConfig
            ?.chargeHold
            ?.trim()
            ?.equals("on", ignoreCase = true) == true
        val perAppHz = configuredRr?.toIntOrNull()?.let { value ->
            rrModeMap.firstOrNull { it.id == value }?.hz
                ?: value.takeIf { supportedRefreshRates().contains(it) }
        }
        val globalRrHz = GameDeckPrefs.refreshRateHint(this)

        return DeckSnapshot(
            fps = fps,
            frametimeMs = frametime,
            targetHz = hz,
            cpuPercent = cpu,
            gpuPercent = gpu,
            tempLabel = run {
                val src = FloatingFpsPrefs.load(this).tempSource
                if (src == TempSensorSource.OFF) "" else ThermalSensorReader.readLabel(this, src)
            },
            batteryPercent = battery,
            isCharging = isCharging,
            isBatterySaver = isBatterySaver,
            chargeHoldEnabled = chargeHoldEnabled,
            profile = profileProp,
            profileOverride = overrideProp,
            rrModes = supportedRefreshRates(),
            selectedRrHz = perAppHz ?: globalRrHz,
            rrPerApp = perAppHz != null,
            gamePackage = gamePackage,
            brightnessPercent = brightnessPct,
            volumePercent = volumePct,
            volumeMuted = curVol == 0,
            dndEnabled = readDndEnabled(),
            autoBrightnessLocked = autoBrightnessLocked,
            rotationLocked = rotationLocked,
            musicTitle = liveMedia.title,
            musicArtist = resolvedMediaArtist,
            musicPackage = liveMedia.packageName,
            musicArt = liveMedia.albumArt,
            isMusicPlaying = liveMedia.isPlaying,
            musicPositionMs = liveMedia.positionMs,
            musicDurationMs = liveMedia.durationMs,
            floatingHud = FloatingFpsPrefs.load(this),
            isBenchmarkRecording = DeviceUtil.readSystemProperty("sys.lumina.bench")?.startsWith("1") == true,
            quickApps = quickApps
        )
    }

    private fun resolveQuickApps(config: GameDeckConfig): List<GameDeckQuickApp> {
        val key = config.quickApps.joinToString("|")
        if (key == cachedQuickAppsKey) return cachedQuickApps
        val apps = config.quickApps.map { pkg ->
            val label = runCatching {
                packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
            }.getOrDefault(pkg)
            GameDeckQuickApp(pkg, label)
        }.sortedBy { it.label.lowercase(Locale.ROOT) }
        cachedQuickAppsKey = key
        cachedQuickApps = apps
        return apps
    }

    private fun readCpuLoad(): Int {
        val direct = sysfs.cpuPercent()?.roundToInt()?.coerceIn(0, 100)
        if (direct != null) {
            lastCpuPercent = direct
        }
        return lastCpuPercent
    }

    private fun readGpuLoad(): Int {
        val direct = sysfs.gpuPercent()?.roundToInt()?.coerceIn(0, 100)
        if (direct != null) {
            lastGpuPercent = direct
        }
        return lastGpuPercent
    }

    private suspend fun sampleRootLoad(): Pair<Int, Int>? {
        val now = System.currentTimeMillis()
        if (rootPrevTotal > 0L && now - lastRootLoadMs < ROOT_LOAD_INTERVAL_MS) {
            return if (lastRootCpu > 0 || lastRootGpu > 0) lastRootCpu to lastRootGpu else null
        }
        lastRootLoadMs = now
        val (ok, output) = RootUtil.runAsRootWithOutput(ROOT_LOAD_SCRIPT)
        if (!ok || output.isBlank()) return null
        var currentCpu: Int? = null
        var currentGpu: Int? = null
        var pendingNode: String? = null
        for (line in output.lineSequence()) {
            val trimmed = line.trim()
            when {
                trimmed.startsWith("cpu ") -> {
                    val values = trimmed.split(WHITESPACE).drop(1).mapNotNull { it.toLongOrNull() }
                    if (values.size >= 5) {
                        val idle = values[3] + values[4]
                        val total = values.sum()
                        if (rootPrevTotal > 0L && total > rootPrevTotal) {
                            val totalDelta = total - rootPrevTotal
                            val idleDelta = (idle - rootPrevIdle).coerceAtLeast(0L)
                            currentCpu = (((totalDelta - idleDelta) * 100.0) / totalDelta)
                                .roundToInt()
                                .coerceIn(0, 100)
                        }
                        rootPrevTotal = total
                        rootPrevIdle = idle
                    }
                }
                trimmed.startsWith("L:") -> pendingNode = trimmed.substring(2)
                pendingNode != null && trimmed.isNotEmpty() -> {
                    val node = pendingNode
                    pendingNode = null
                    if (node != null) {
                        val parsed = parseGpuSample(node, trimmed)
                        if (parsed != null && (parsed > 0 || currentGpu == null)) {
                            currentGpu = parsed
                        }
                    }
                }
            }
        }
        if (currentCpu != null) lastRootCpu = currentCpu
        if (currentGpu != null) lastRootGpu = currentGpu
        return if (lastRootCpu > 0 || lastRootGpu > 0) lastRootCpu to lastRootGpu else null
    }

    private fun parseGpuSample(node: String, raw: String): Int? {
        val text = raw.trim()
        if (text.isEmpty()) return null
        if (node.endsWith("gpubusy")) {
            val parts = text.split(WHITESPACE)
            val busy = parts.getOrNull(0)?.toFloatOrNull() ?: return null
            val total = parts.getOrNull(1)?.toFloatOrNull() ?: return null
            if (total <= 0f) return null
            return (busy / total * 100f).roundToInt().coerceIn(0, 100)
        }
        val value = GPU_METRIC_NUMBER.find(text)?.value?.toFloatOrNull() ?: return null
        return value.roundToInt().coerceIn(0, 100)
    }

    private suspend fun unlockSysfsOnce() {
        if (sysfsUnlocked) return
        sysfsUnlocked = true
        val pkg = packageName
        RootUtil.runAsRoot(
            "appops set $pkg GET_USAGE_STATS allow 2>/dev/null; " +
                "echo 1 > /sys/module/ged/parameters/is_GED_KPI_enabled 2>/dev/null; " +
                "echo 1 > /sys/module/sspm_v3/holders/ged/parameters/is_GED_KPI_enabled 2>/dev/null; " +
                "chmod 0444 /proc/stat 2>/dev/null; " +
                "chmod 0755 /sys/kernel/ged /sys/kernel/ged/hal /sys/class/devfreq " +
                "/sys/class/kgsl/kgsl-3d0 /sys/class/misc/mali0/device 2>/dev/null; " +
                "chmod 0444 /sys/kernel/ged/hal/* /sys/module/ged/parameters/* " +
                "/sys/class/kgsl/kgsl-3d0/* /sys/class/kgsl/kgsl-3d0/devfreq/* " +
                "/sys/class/misc/mali0/device/* /proc/mali/utilization " +
                "/sys/class/devfreq/*/* /sys/devices/platform/*.mali/* 2>/dev/null"
        )
    }

    private fun estimateGpuPercent(cpu: Int, fps: Int, hz: Int): Int {
        val fpsRatio = (fps.toFloat() / hz.coerceAtLeast(60).toFloat()).coerceIn(0.1f, 1f)
        val jitter = ((System.currentTimeMillis() / 700L) % 9L).toInt() - 4
        return ((cpu * 0.45f) + (fpsRatio * 38f) + jitter).roundToInt().coerceIn(4, 98)
    }

    private fun showStatusBanner(message: String, icon: String = "check_circle") {
        statusBannerJob?.cancel()
        val key = SystemClock.elapsedRealtime()
        uiState.value = uiState.value.copy(
            statusBanner = message,
            statusBannerIcon = icon,
            statusBannerKey = key
        )
        statusBannerJob = serviceScope.launch {
            delay(STATUS_BANNER_MS)
            if (uiState.value.statusBannerKey == key) {
                uiState.value = uiState.value.copy(statusBanner = null)
            }
        }
    }

    private fun isForegroundGameActive(nowMs: Long): Boolean {
        if (nowMs - lastGameProbeMs < GAME_PROBE_INTERVAL_MS) {
            return lastGameProbeResult
        }
        lastGameProbeMs = nowMs
        lastGameProbeResult = probeForegroundGame(nowMs)
        return lastGameProbeResult
    }

    private fun probeForegroundGame(nowMs: Long): Boolean {
        val usm = getSystemService(UsageStatsManager::class.java) ?: return false
        val lookback = if (lastForegroundPkg == null) 120_000L else 10_000L
        val events = runCatching { usm.queryEvents(nowMs - lookback, nowMs) }.getOrNull()
        if (events != null) {
            val ev = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(ev)
                if (ev.eventType == UsageEvents.Event.ACTIVITY_RESUMED && ev.timeStamp >= lastForegroundTs) {
                    val pkg = ev.packageName
                    if (!pkg.isNullOrBlank() && pkg != "android" && pkg != "com.android.systemui") {
                        lastForegroundTs = ev.timeStamp
                        lastForegroundPkg = pkg
                    }
                }
            }
        }
        val fg = lastForegroundPkg ?: return false
        if (fg == packageName) return false
        val configured = ConfigRepository.cachedAppConfigs?.get(fg)
        if (configured != null && !configured.disabled && (configured.saklarUtama || configured.custom)) {
            return true
        }
        return runCatching {
            val info = packageManager.getApplicationInfo(fg, 0)
            (info.flags and ApplicationInfo.FLAG_IS_GAME) != 0 ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && info.category == ApplicationInfo.CATEGORY_GAME)
        }.getOrDefault(false)
    }

    private fun isKeyguardLocked(): Boolean {
        val keyguard = getSystemService(KeyguardManager::class.java) ?: return false
        return runCatching { keyguard.isKeyguardLocked }.getOrDefault(false)
    }

    private fun cancelPendingExpandFrame() {
        val cb = pendingExpandFrameCallback ?: return
        pendingExpandFrameCallback = null
        Choreographer.getInstance().removeFrameCallback(cb)
    }

    private fun attachOverlay() {
        if (isAttached) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) return
        uiState.value = uiState.value.copy(
            side = activeConfig.side,
            opacity = activeConfig.opacity,
            blurRadiusDp = activeConfig.blurRadiusDp,
            telemetryStyle = activeConfig.telemetryStyle,
            cornerRadiusDp = activeConfig.cornerRadiusDp,
            density = activeConfig.density,
            handleStyle = activeConfig.handleStyle,
            showRailApps = activeConfig.showRailApps,
            autoCollapseOnAppLaunch = activeConfig.autoCollapseOnAppLaunch,
            hapticEnabled = activeConfig.hapticEnabled,
            handleAlpha = activeConfig.handleAlpha,
            handleHeightDp = activeConfig.handleHeightDp,
            handleHintPulse = activeConfig.handleHintPulse,
            panelHeightPercent = activeConfig.panelHeightPercent,
            keepScreenOn = keepScreenOnEnabled,
            expanded = false
        )
        isWindowExpandedState.value = false
        isHandlePressedState.value = false
        isHandleVisibleState.value = true

        recomposerJob?.cancel()
        runCatching { recomposer?.cancel() }
        val uiContext = AndroidUiDispatcher.CurrentThread
        val activeRecomposer = Recomposer(uiContext)
        recomposer = activeRecomposer
        recomposerJob = serviceScope.launch(uiContext) {
            activeRecomposer.runRecomposeAndApplyChanges()
        }

        val handleView = ComposeView(this).apply {
            compositionContext = activeRecomposer
            setViewTreeLifecycleOwner(this@GameDeckService)
            setViewTreeViewModelStoreOwner(this@GameDeckService)
            setViewTreeSavedStateRegistryOwner(this@GameDeckService)
            setContent {
                LuminaTheme {
                    GameDeckEdgeHandle(
                        isLeft = uiState.value.side == GameDeckSide.LEFT,
                        isPressed = isHandlePressedState.value,
                        visible = isHandleVisibleState.value,
                        handleStyle = uiState.value.handleStyle,
                        handleAlpha = uiState.value.handleAlpha,
                        handleHeightDp = uiState.value.handleHeightDp,
                        hintPulse = uiState.value.handleHintPulse
                    )
                }
            }
        }

        val handleContainer = object : FrameLayout(this) {
            private var downRawX = 0f
            private var downRawY = 0f
            private var startEdgeY = 0
            private var gestureMode = 0

            override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
                if (isWindowExpandedState.value || isCollapsing) {
                    if (ev.actionMasked == MotionEvent.ACTION_UP || ev.actionMasked == MotionEvent.ACTION_CANCEL) {
                        isHandlePressedState.value = false
                        gestureMode = 0
                    }
                    return true
                }

                val density = resources.displayMetrics.density
                val touchSlopPx = 8f * density
                val swipeThresholdPx = 12f * density

                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downRawX = ev.rawX
                        downRawY = ev.rawY
                        startEdgeY = edgeYOffsetPx
                        gestureMode = 0
                        isHandlePressedState.value = true
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = ev.rawX - downRawX
                        val dy = ev.rawY - downRawY
                        val inwardDx = if (activeConfig.side == GameDeckSide.LEFT) dx else -dx

                        if (gestureMode == 0) {
                            if (inwardDx >= swipeThresholdPx && inwardDx >= abs(dy) * 0.55f) {
                                gestureMode = 1
                                isHandlePressedState.value = false
                                setExpanded(true)
                                return true
                            } else if (abs(dy) >= touchSlopPx && abs(dy) > abs(dx) * 1.15f) {
                                gestureMode = 2
                            }
                        }

                        if (gestureMode == 2) {
                            val maxOffset = collapsedMaxOffsetPx()
                            val nextY = (startEdgeY + dy.roundToInt()).coerceIn(-maxOffset, maxOffset)
                            if (nextY != edgeYOffsetPx) {
                                edgeYOffsetPx = nextY
                                edgeYOffsetState.value = nextY
                                activeConfig = activeConfig.copy(edgeYOffsetPx = nextY)
                                this@GameDeckService.layoutParams?.let { lp ->
                                    lp.y = nextY
                                    runCatching { windowManager.updateViewLayout(this, lp) }
                                }
                            }
                        }
                        return true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        isHandlePressedState.value = false
                        if (gestureMode == 2) {
                            commitEdgeHandlePosition()
                        } else if (gestureMode == 0 && ev.actionMasked == MotionEvent.ACTION_UP) {
                            if (abs(ev.rawX - downRawX) < touchSlopPx &&
                                abs(ev.rawY - downRawY) < touchSlopPx
                            ) {
                                setExpanded(true)
                            }
                        }
                        gestureMode = 0
                        return true
                    }
                }
                return super.dispatchTouchEvent(ev)
            }
        }.apply {
            setViewTreeLifecycleOwner(this@GameDeckService)
            setViewTreeViewModelStoreOwner(this@GameDeckService)
            setViewTreeSavedStateRegistryOwner(this@GameDeckService)
            addView(
                handleView,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
        }

        val panelView = ComposeView(this).apply {
            compositionContext = activeRecomposer
            setViewTreeLifecycleOwner(this@GameDeckService)
            setViewTreeViewModelStoreOwner(this@GameDeckService)
            setViewTreeSavedStateRegistryOwner(this@GameDeckService)
            setContent {
                LuminaTheme {
                    GameDeckRoot(
                        state = uiState,
                        isWindowExpanded = isWindowExpandedState.value,
                        isHandlePressed = isHandlePressedState.value,
                        handleYOffsetPx = edgeYOffsetState.value,
                        onCollapse = { setExpanded(false) },
                        onProfileSelected = ::selectProfileOverride,
                        onSetAutoMode = ::setProfileAutoMode,
                        onRefreshRateSelected = ::selectRefreshRate,
                        onBrightnessChanged = ::setBrightnessPercent,
                        onVolumeChanged = ::setVolumePercent,
                        onToggleMute = ::toggleVolumeMute,
                        onMusicPlayPause = ::toggleMusicPlayPause,
                        onMusicNext = ::skipMusicNext,
                        onMusicPrevious = ::skipMusicPrevious,
                        onMusicSeek = ::seekMusicTo,
                        onOpenMusicApp = ::openMusicApp,
                        onToggleDashboardWidget = ::toggleDashboardWidget,
                        onResetDashboardWidgets = ::resetDashboardWidgets,
                        onMoveDashboardWidget = ::moveDashboardWidget,
                        onCommitWidgetLayout = ::commitDashboardWidgetLayout,
                        onToggleKeepScreenOn = ::toggleKeepScreenOn,
                        onToggleChargeHold = ::toggleChargeHold,
                        onToggleDnd = ::toggleDnd,
                        onToggleAutoBrightnessLock = ::toggleAutoBrightnessLock,
                        onToggleRotationLock = ::toggleRotationLock,
                        onClearRam = ::clearBackgroundRam,
                        onTakeScreenshot = ::takeQuickScreenshot,
                        onQuickAppClick = ::launchFreeformApp,
                        onToggleQuickApp = ::toggleQuickApp,
                        onAppPickerVisibilityChanged = ::setAppPickerOpen,
                        onWidgetEditorVisibilityChanged = ::setWidgetEditorOpen,
                        onFloatingHudChange = ::applyFloatingHudConfig,
                        onCrosshairChange = ::updateCrosshairConfig,
                        onColorFilterChange = ::updateColorFilterConfig,
                        onScreenRecordConfigChange = ::updateScreenRecordConfig,
                        onToggleScreenRecord = ::toggleScreenRecord,
                        onTogglePauseScreenRecord = ::togglePauseScreenRecord,
                        onToggleBenchmarkRecord = ::toggleBenchmarkRecord,
                        onGameLockChange = ::updateGameLockConfig,
                        mappingActions = mappingActions,
                        onOpenManager = ::openManager,
                        onCollapseSettled = ::handleCollapseSettled
                    )
                }
            }
        }

        val panelContainer = object : FrameLayout(this) {
            override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
                if (ev.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                    if (isExpanded && !isCollapsing) {
                        setExpanded(false)
                    }
                    return true
                }
                if (isCollapsing) {
                    return true
                }
                return super.dispatchTouchEvent(ev)
            }
        }.apply {
            visibility = View.GONE
            setViewTreeLifecycleOwner(this@GameDeckService)
            setViewTreeViewModelStoreOwner(this@GameDeckService)
            setViewTreeSavedStateRegistryOwner(this@GameDeckService)
            addView(
                panelView,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
        }

        val handleParams = createLayoutParams()
        configureHandleLayoutParams(handleParams, touchable = true)
        val panelParams = createLayoutParams()
        configurePanelLayoutParams(panelParams, expandedWindow = false)

        runCatching {
            windowManager.addView(handleContainer, handleParams)
            windowManager.addView(panelContainer, panelParams)
            hostView = handleContainer
            handleComposeView = handleView
            layoutParams = handleParams
            panelHostView = panelContainer
            composeView = panelView
            panelLayoutParams = panelParams
            isAttached = true
            isCollapsing = false
            windowKey = "${activeConfig.side.key}|false"
            handleContainer.post { updateGestureExclusion() }
            syncCrosshairOverlay()
            ColorFilterRoot.cancelPending()
            if (colorFilterConfig.enabled && colorFilterConfig.autoRestoreOnExit) {
                ColorFilterRoot.applySmooth(this, colorFilterConfig, pauseBeforeMs = 200L)
            }
            syncFloatingRecordOverlay()
            syncGameLockOverlay(enabled = !isExpanded)
            val snapshotConfig = gameLockConfig
            serviceScope.launch(Dispatchers.IO) {
                val probed = GameLockRoot.probeCaps()
                withContext(Dispatchers.Main) {
                    gameLockCaps = probed
                    uiState.value = uiState.value.copy(gameLockCaps = probed)
                }
                GameLockRoot.apply(snapshotConfig, probed)
            }
            refreshMapping()
        }.onFailure {
            runCatching { windowManager.removeViewImmediate(panelContainer) }
            runCatching { windowManager.removeViewImmediate(handleContainer) }
        }
    }

    private fun detachOverlay() {
        if (!isAttached) return
        cancelPendingExpandFrame()
        transitionJob?.cancel()
        recomposerJob?.cancel()
        runCatching { recomposer?.cancel() }
        recomposer = null
        removeCrosshairOverlay()
        removeFloatingRecordOverlay()
        gameLockOverlay.hide()
        serviceScope.launch(Dispatchers.IO) { GameLockRoot.restoreAll() }
        if (colorFilterConfig.autoRestoreOnExit && ColorFilterPrefs.hasSnapshot(this)) {
            ColorFilterRoot.restoreSmooth(this, pauseMs = colorFilterConfig.transitionDelayMs.toLong())
        }
        mappingBusy = false
        touchCapture.stop()
        mappingOverlay.hide()
        panelHostView?.let { runCatching { windowManager.removeViewImmediate(it) } }
        hostView?.let { runCatching { windowManager.removeViewImmediate(it) } }
        hostView = null
        handleComposeView = null
        layoutParams = null
        panelHostView = null
        composeView = null
        panelLayoutParams = null
        isAttached = false
        isExpanded = false
        isCollapsing = false
        isAppPickerOpen = false
        isWidgetEditorOpen = false
        isWindowExpandedState.value = false
        isHandlePressedState.value = false
        isHandleVisibleState.value = true
        uiState.value = uiState.value.copy(expanded = false)
    }

    private fun setExpanded(expand: Boolean) {
        if (isExpanded == expand) return
        if (expand && (isCollapsing || System.currentTimeMillis() < reopenBlockedUntilMs)) return
        cancelPendingExpandFrame()
        transitionJob?.cancel()
        isExpanded = expand
        if (expand) {
            isCollapsing = false
            isHandleVisibleState.value = false
            isWindowExpandedState.value = true
            panelHostView?.visibility = View.VISIBLE
            updateWindowLayout()
            gameLockOverlay.hide()
            syncMappingOverlay()
            lastMetricsMs = 0L
            val cb = Choreographer.FrameCallback {
                pendingExpandFrameCallback = null
                if (isExpanded && isAttached) {
                    uiState.value = uiState.value.copy(expanded = true)
                }
            }
            pendingExpandFrameCallback = cb
            Choreographer.getInstance().postFrameCallback(cb)
        } else {
            isAppPickerOpen = false
            isWidgetEditorOpen = false
            isCollapsing = true
            reopenBlockedUntilMs = System.currentTimeMillis() + REOPEN_COOLDOWN_MS
            val wasVisible = uiState.value.expanded
            if (isMappingInputFocused) {
                setMappingInputFocused(false)
            } else if (wasVisible && isAttached && isWindowExpandedState.value) {
                updateWindowLayout()
            }
            uiState.value = uiState.value.copy(expanded = false)
            if (!wasVisible || !isAttached || !isWindowExpandedState.value) {
                finishCollapse()
            }
        }
    }

    private fun handleCollapseSettled() {
        finishCollapse()
    }

    private fun finishCollapse() {
        isCollapsing = false
        if (isExpanded) return
        if (isWindowExpandedState.value) {
            isWindowExpandedState.value = false
            uiState.value = uiState.value.copy(expanded = false)
            panelHostView?.visibility = View.GONE
            isHandleVisibleState.value = true
            updateWindowLayout()
        } else if (!isHandleVisibleState.value) {
            isHandleVisibleState.value = true
            updateWindowLayout()
        }
        if (isAttached) {
            syncGameLockOverlay(enabled = true)
        }
        syncMappingOverlay()
    }

    private fun reopenPanelImmediate() {
        reopenBlockedUntilMs = 0L
        if (isCollapsing) {
            finishCollapse()
        }
        setExpanded(true)
    }

    private fun updateWindowLayout() {
        if (!isAttached) return
        val expanded = isWindowExpandedState.value
        val handleHost = hostView
        val handleParams = layoutParams
        if (handleHost != null && handleParams != null) {
            configureHandleLayoutParams(handleParams, touchable = !expanded)
            runCatching { windowManager.updateViewLayout(handleHost, handleParams) }
            handleHost.post { updateGestureExclusion() }
        }
        val panelHost = panelHostView
        val panelParams = panelLayoutParams
        if (panelHost != null && panelParams != null) {
            configurePanelLayoutParams(panelParams, expandedWindow = expanded)
            runCatching { windowManager.updateViewLayout(panelHost, panelParams) }
        }
        windowKey = "${activeConfig.side.key}|$expanded|${activeConfig.blurRadiusDp}|$isWidgetEditorOpen"
    }

    private fun collapsedMaxOffsetPx(): Int {
        val displayMetrics = resources.displayMetrics
        val density = displayMetrics.density
        val margin = (EDGE_MARGIN_DP * density).roundToInt()
        val halfScreen = displayMetrics.heightPixels / 2f
        return (halfScreen - (COLLAPSED_HEIGHT_DP * density / 2f) - margin)
            .roundToInt()
            .coerceAtLeast(0)
    }

    private fun configureHandleLayoutParams(
        params: WindowManager.LayoutParams,
        touchable: Boolean
    ) {
        val density = resources.displayMetrics.density
        val isLeft = activeConfig.side == GameDeckSide.LEFT
        val maxOffset = collapsedMaxOffsetPx()
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_SPLIT_TOUCH
        if (!touchable) {
            flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        if (keepScreenOnEnabled) {
            flags = flags or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        }
        params.flags = flags
        params.gravity = Gravity.CENTER_VERTICAL or (if (isLeft) Gravity.LEFT else Gravity.RIGHT)
        params.x = 0
        params.y = edgeYOffsetPx.coerceIn(-maxOffset, maxOffset)
        params.width = (COLLAPSED_WIDTH_DP * density).roundToInt()
        params.height = (COLLAPSED_HEIGHT_DP * density).roundToInt()
        params.windowAnimations = 0
    }

    private var isMappingInputFocused = false

    private fun setMappingInputFocused(focused: Boolean) {
        if (isMappingInputFocused == focused) return
        isMappingInputFocused = focused
        if (!focused) {
            panelHostView?.let { v ->
                runCatching {
                    val imm = getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager
                    imm?.hideSoftInputFromWindow(v.windowToken, 0)
                }
            }
        }
        updateWindowLayout()
    }

    private fun configurePanelLayoutParams(
        params: WindowManager.LayoutParams,
        expandedWindow: Boolean
    ) {
        val baseFlags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
        var flags = if (expandedWindow && (isAppPickerOpen || isMappingInputFocused)) {
            baseFlags
        } else {
            baseFlags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        }
        if (!expandedWindow) {
            flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        if (keepScreenOnEnabled) {
            flags = flags or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        }
        val useWindowBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            expandedWindow &&
            !isWidgetEditorOpen &&
            !isCollapsing &&
            activeConfig.blurRadiusDp > 0 &&
            runCatching { (getSystemService(WINDOW_SERVICE) as? WindowManager)?.isCrossWindowBlurEnabled == true }.getOrDefault(false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (useWindowBlur) {
                flags = flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
                params.blurBehindRadius = (activeConfig.blurRadiusDp * resources.displayMetrics.density).roundToInt()
            } else {
                flags = flags and WindowManager.LayoutParams.FLAG_BLUR_BEHIND.inv()
                params.blurBehindRadius = 0
            }
        }
        params.flags = flags
        params.softInputMode = if (expandedWindow && isMappingInputFocused) {
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN
        } else {
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
        }
        params.gravity = Gravity.FILL
        params.x = 0
        params.y = 0
        params.width = WindowManager.LayoutParams.MATCH_PARENT
        params.height = WindowManager.LayoutParams.MATCH_PARENT
        params.windowAnimations = 0
    }

    private fun syncGameLockOverlay(
        config: GameLockConfig = gameLockConfig,
        enabled: Boolean = !isExpanded
    ) {
        val isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val density = resources.displayMetrics.density
        val avoidHeightPx = if (activeConfig.handleStyle == GameDeckHandleStyle.HIDDEN) {
            0
        } else {
            ((COLLAPSED_HEIGHT_DP + 16f) * density).roundToInt()
        }
        gameLockOverlay.sync(
            config = config,
            enabled = enabled && isLandscape,
            avoidSide = activeConfig.side,
            avoidCenterOffsetPx = edgeYOffsetPx,
            avoidHeightPx = avoidHeightPx
        )
    }

    private fun commitEdgeHandlePosition() {
        activeConfig = activeConfig.copy(edgeYOffsetPx = edgeYOffsetPx)
        if (isAttached && !isExpanded) {
            syncGameLockOverlay(enabled = true)
        }
        GameDeckPrefs.save(this, activeConfig)
    }

    private fun createLayoutParams(): WindowManager.LayoutParams {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER_VERTICAL or Gravity.LEFT
            windowAnimations = 0
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    private fun updateGestureExclusion() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        val host = hostView ?: return
        if (host.width <= 0 || host.height <= 0) return
        host.systemGestureExclusionRects = if (isWindowExpandedState.value) {
            mutableListOf()
        } else {
            mutableListOf(Rect(0, 0, host.width, host.height))
        }
    }

    private fun selectProfileOverride(name: String?) {
        if (name == null) return
        profileAutoMode = false

        val label = when (name) {
            "eco" -> "Eco"
            "performance" -> "Performance"
            "performance_lite" -> "Performance Lite"
            else -> "Balanced"
        }
        pendingOverrideLabel = label
        pendingOverrideUntilMs = System.currentTimeMillis() + 4_000L
        uiState.value = uiState.value.copy(
            profileAutoMode = false,
            profileOverride = label
        )

        serviceScope.launch {
            val ok = withContext(Dispatchers.IO) {
                DaemonManager.setProfileOverride(name)
            }
            if (!ok) {
                pendingOverrideLabel = null
            }
        }
    }

    private fun setProfileAutoMode(enableAuto: Boolean) {
        if (profileAutoMode == enableAuto) return
        profileAutoMode = enableAuto
        if (!enableAuto) {
            uiState.value = uiState.value.copy(
                profileAutoMode = false,
                profileOverride = uiState.value.profile
            )
            return
        }

        pendingOverrideLabel = "Auto"
        pendingOverrideUntilMs = System.currentTimeMillis() + 4_000L
        uiState.value = uiState.value.copy(
            profileAutoMode = true,
            profileOverride = "Auto"
        )
        serviceScope.launch {
            withContext(Dispatchers.IO) {
                DaemonManager.clearProfileOverride()
            }
        }
    }

    private fun resolveMaxBrightnessInt(): Int {
        val resId = resources.getIdentifier("config_screenBrightnessSettingMaximum", "integer", "android")
        val resMax = if (resId != 0) {
            runCatching { resources.getInteger(resId) }.getOrDefault(255)
        } else {
            255
        }
        return resMax.coerceAtLeast(255)
    }

    private fun readSystemBrightnessPercent(): Int {
        val floatVal = runCatching {
            Settings.System.getFloat(contentResolver, "screen_brightness_float", -1f)
        }.getOrDefault(-1f)
        if (floatVal in 0f..1f) {
            return (floatVal * 100f).roundToInt().coerceIn(5, 100)
        }
        val maxInt = resolveMaxBrightnessInt()
        val raw = runCatching {
            Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, maxInt / 2)
        }.getOrDefault(maxInt / 2)
        return ((raw.toFloat() / maxInt.toFloat()) * 100f).roundToInt().coerceIn(5, 100)
    }

    private fun setBrightnessPercent(percent: Int, commit: Boolean) {
        val clamped = percent.coerceIn(5, 100)
        lastSliderInteractionMs = System.currentTimeMillis()
        val fraction = (clamped / 100f).coerceIn(0.05f, 1f)
        val fracStr = String.format(Locale.US, "%.4f", fraction)
        val maxInt = resolveMaxBrightnessInt()
        val minInt = (maxInt * 0.02f).roundToInt().coerceAtLeast(1)
        val sysVal = (fraction * maxInt.toFloat()).roundToInt().coerceIn(minInt, maxInt)
        val hasFloatSetting = runCatching {
            Settings.System.getFloat(contentResolver, "screen_brightness_float", -1f) in 0f..1f
        }.getOrDefault(false)
        val isAutoBrightness = runCatching {
            Settings.System.getInt(
                contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            ) == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
        }.getOrDefault(false)

        uiState.value = uiState.value.copy(
            brightnessPercent = clamped,
            autoBrightnessLocked = if (isAutoBrightness) true else uiState.value.autoBrightnessLocked
        )

        val wroteDirect = runCatching {
            if (!Settings.System.canWrite(this)) return@runCatching false
            if (isAutoBrightness) {
                Settings.System.putInt(
                    contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                )
            }
            if (hasFloatSetting) {
                Settings.System.putFloat(contentResolver, "screen_brightness_float", fraction)
            }
            Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, sysVal)
        }.getOrElse { err ->
            Log.w("GameDeckService", "Direct brightness write failed: ${err.message}")
            false
        }

        if (wroteDirect && !isAutoBrightness && !commit) return

        brightnessApplyJob?.cancel()
        brightnessApplyJob = serviceScope.launch(Dispatchers.IO) {
            if (!commit) delay(28L)
            lastSliderInteractionMs = System.currentTimeMillis()
            val modePrefix = if (isAutoBrightness) {
                "settings put --user current system screen_brightness_mode 0; "
            } else {
                ""
            }
            val floatFallback = if (hasFloatSetting) {
                "settings put --user current system screen_brightness_float $fracStr; "
            } else {
                ""
            }
            val cmd = "${modePrefix}cmd display set-brightness $fracStr 2>/dev/null || " +
                "(${floatFallback}settings put --user current system screen_brightness $sysVal)"
            val ok = runCatching { RootUtil.runAsRoot(cmd) }.getOrDefault(false)
            if (!ok) {
                Log.w("GameDeckService", "Root brightness fallback failed for $clamped% (wroteDirect=$wroteDirect)")
            }
        }
    }

    private fun setVolumePercent(percent: Int, commit: Boolean) {
        val clamped = percent.coerceIn(0, 100)
        lastSliderInteractionMs = System.currentTimeMillis()
        if (clamped > 0) {
            lastNonZeroVolumePct = clamped
        }
        uiState.value = uiState.value.copy(
            volumePercent = clamped,
            volumeMuted = clamped == 0
        )
        val am = getSystemService(AudioManager::class.java) ?: return
        val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val targetVol = ((clamped / 100f) * maxVol).roundToInt().coerceIn(0, maxVol)
        val directOk = runCatching {
            if (targetVol > 0 && am.isStreamMute(AudioManager.STREAM_MUSIC)) {
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0)
            }
            am.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
            val actual = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            actual == targetVol && (targetVol == 0 || !am.isStreamMute(AudioManager.STREAM_MUSIC))
        }.getOrElse { err ->
            Log.w("GameDeckService", "Direct volume write failed: ${err.message}")
            false
        }

        if (!directOk) {
            volumeApplyJob?.cancel()
            volumeApplyJob = serviceScope.launch(Dispatchers.IO) {
                if (!commit) delay(28L)
                lastSliderInteractionMs = System.currentTimeMillis()
                val cmd = "cmd media_session volume --stream 3 --set $targetVol 2>/dev/null || " +
                    "media volume --stream 3 --set $targetVol 2>/dev/null"
                val ok = runCatching { RootUtil.runAsRoot(cmd) }.getOrDefault(false)
                if (!ok) {
                    Log.w("GameDeckService", "Root volume fallback failed for targetVol=$targetVol")
                }
            }
        }
    }

    private fun toggleVolumeMute() {
        val currentlyMuted = uiState.value.volumeMuted || uiState.value.volumePercent == 0
        if (currentlyMuted) {
            setVolumePercent(lastNonZeroVolumePct.coerceIn(15, 100), true)
        } else {
            setVolumePercent(0, true)
        }
    }

    private suspend fun supportedRefreshRates(): List<Int> {
        cachedRrModes?.let { return it }
        val configModes = runCatching {
            ConfigRepository.getRefreshRateModes().map { it.hz }
        }.getOrDefault(emptyList())
        val displayModes = runCatching {
            currentDisplay()?.supportedModes
                ?.map { (it.refreshRate + 0.5f).toInt() }
                .orEmpty()
        }.getOrDefault(emptyList())
        val modes = (configModes + displayModes)
            .filter { it >= 30 }
            .distinct()
            .sorted()
        cachedRrModes = modes
        return modes
    }

    @Suppress("DEPRECATION")
    private fun currentDisplay(): Display? {
        val viaManager = runCatching {
            getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)
        }.getOrNull()
        if (viaManager != null) return viaManager
        val viaApi = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                createDisplayContext(display)
                    .getSystemService(WindowManager::class.java)
                    ?.defaultDisplay
            }.getOrNull()
        } else {
            null
        }
        return viaApi ?: runCatching { windowManager.defaultDisplay }.getOrNull()
    }

    private fun readDisplayHz(): Int {
        return currentDisplay()?.refreshRate?.roundToInt() ?: 60
    }

    private fun selectRefreshRate(hz: Int?) {
        val gamePkg = uiState.value.gamePackage
        if (gamePkg != null) {
            serviceScope.launch(Dispatchers.IO) {
                val modeId = if (hz == null) null else resolveRefreshModeId(hz)
                if (hz != null && modeId == null) {
                    withContext(Dispatchers.Main) {
                        showStatusBanner(
                            localizedText(
                                "Mode refresh rate tidak tersedia",
                                "Refresh rate mode unavailable"
                            ),
                            icon = "error"
                        )
                    }
                    return@launch
                }
                val configs = runCatching { ConfigRepository.getAppConfigs() }
                    .getOrDefault(emptyMap())
                val profile = configs[gamePkg] ?: AppProfileConfig(pkg = gamePkg, custom = true)
                ConfigRepository.saveAppConfig(
                    profile.copy(refreshRate = modeId?.toString() ?: "default")
                )
                val applyId = if (modeId != null) {
                    modeId
                } else {
                    runCatching { ConfigRepository.getCurrentRefreshRateId() }.getOrNull()
                }
                ConfigRepository.applyRefreshRateMode(applyId)
                uiState.value = uiState.value.copy(
                    selectedRrHz = hz,
                    rrPerApp = hz != null,
                    targetHz = hz ?: readDisplayHz()
                )
            }
            return
        }

        GameDeckPrefs.setRefreshRateHint(this, hz)
        uiState.value = uiState.value.copy(
            selectedRrHz = hz,
            rrPerApp = false,
            targetHz = hz ?: readDisplayHz()
        )
        serviceScope.launch(Dispatchers.IO) {
            runCatching {
                if (hz == null) {
                    ConfigRepository.setRefreshRate(null)
                } else {
                    val modeId = resolveRefreshModeId(hz)
                    if (modeId == null) {
                        withContext(Dispatchers.Main) {
                            showStatusBanner(
                                localizedText(
                                    "Mode refresh rate tidak tersedia",
                                    "Refresh rate mode unavailable"
                                ),
                                icon = "error"
                            )
                        }
                        return@launch
                    }
                    ConfigRepository.setRefreshRate(modeId)
                }
            }
        }
    }

    private suspend fun resolveRefreshModeId(hz: Int): Int? {
        ConfigRepository.cachedTweaksState?.rrModes
            ?.firstOrNull { it.hz == hz }
            ?.id
            ?.let { return it }
        ConfigRepository.getRefreshRateModes()
            .firstOrNull { it.hz == hz }
            ?.id
            ?.let { return it }
        return currentDisplay()?.supportedModes
            ?.filter { (it.refreshRate + 0.5f).toInt() == hz }
            ?.minByOrNull { it.modeId }
            ?.modeId
    }

    private fun readDndEnabled(): Boolean {
        val filter = getSystemService(NotificationManager::class.java)?.currentInterruptionFilter
            ?: NotificationManager.INTERRUPTION_FILTER_ALL
        if (filter != NotificationManager.INTERRUPTION_FILTER_ALL &&
            filter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN
        ) {
            return true
        }
        val zen = runCatching {
            Settings.Global.getInt(contentResolver, "zen_mode", 0)
        }.getOrDefault(0)
        return zen > 0
    }

    private fun toggleDnd() {
        val manager = getSystemService(NotificationManager::class.java)
        val enable = !readDndEnabled()
        val target = if (enable) {
            NotificationManager.INTERRUPTION_FILTER_PRIORITY
        } else {
            NotificationManager.INTERRUPTION_FILTER_ALL
        }

        uiState.value = uiState.value.copy(dndEnabled = enable)
        serviceScope.launch(Dispatchers.IO) {
            val binderOk = DaemonManager.setDnd(enable)
            if (binderOk) {
                withContext(Dispatchers.Main) {
                    uiState.value = uiState.value.copy(dndEnabled = enable)
                }
                return@launch
            }

            if (manager != null && manager.isNotificationPolicyAccessGranted) {
                val apiOk = runCatching {
                    manager.setInterruptionFilter(target)
                    true
                }.getOrDefault(false)
                if (apiOk && readDndEnabled() == enable) {
                    withContext(Dispatchers.Main) {
                        uiState.value = uiState.value.copy(dndEnabled = enable)
                    }
                    return@launch
                }
            }

            val rootOk = runCatching {
                val cmd = "cmd notification allow_dnd $packageName 2>/dev/null; " +
                    "cmd notification set_dnd ${if (enable) "priority" else "off"} 2>/dev/null; " +
                    "settings put global zen_mode ${if (enable) 1 else 0}"
                val process = ProcessBuilder("su", "-c", cmd)
                    .redirectErrorStream(true)
                    .start()
                if (!process.waitFor(2, java.util.concurrent.TimeUnit.SECONDS)) {
                    process.destroyForcibly()
                    false
                } else {
                    process.exitValue() == 0
                }
            }.getOrDefault(false)

            if (rootOk) {
                withContext(Dispatchers.Main) {
                    uiState.value = uiState.value.copy(dndEnabled = enable)
                }
            } else {
                withContext(Dispatchers.Main) {
                    uiState.value = uiState.value.copy(dndEnabled = readDndEnabled())
                    showStatusBanner(
                        localizedText(
                            "Izinkan akses Jangan Ganggu terlebih dahulu",
                            "Allow Do Not Disturb access first"
                        ),
                        icon = "info"
                    )
                    runCatching {
                        startActivity(
                            Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                    setExpanded(false)
                }
            }
        }
    }

    private fun launchFreeformApp(packageName: String) {
        if (activeConfig.autoCollapseOnAppLaunch) {
            setExpanded(false)
        }
        val mgr = freeformManager
        if (mgr != null) {
            mgr.openApp(packageName)
        } else {
            launchFreeformFallback(packageName)
        }
    }

    private fun launchFreeformFallback(packageName: String) {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName) ?: return
        launchIntent.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK
        )
        val component = launchIntent.component?.flattenToShortString()

        serviceScope.launch {
            val rootLaunched = withContext(Dispatchers.IO) {
                if (!freeformUnlocked) {
                    freeformUnlocked = true
                    runCatching {
                        RootUtil.runAsRoot(
                            "settings put global enable_freeform_support 1 2>/dev/null; " +
                                "settings put global force_resizable_activities 1 2>/dev/null; " +
                                "settings put global enable_non_resizable_multi_window 1 2>/dev/null"
                        )
                    }
                    delay(120L)
                }
                if (component.isNullOrBlank()) return@withContext false
                val safeComp = component.replace("'", "'\\''")
                val (ok, output) = RootUtil.runAsRootWithOutput(
                    "am start --user current --windowingMode 5 -f 0x18000000 -n '$safeComp' 2>&1"
                )
                ok && !output.contains("Error:", ignoreCase = true) && !output.contains("Exception", ignoreCase = true)
            }

            if (rootLaunched) return@launch

            val dm = resources.displayMetrics
            val boxW = (320f * dm.density).roundToInt().coerceAtMost((dm.widthPixels * 0.65f).roundToInt())
            val boxH = (520f * dm.density).roundToInt().coerceAtMost((dm.heightPixels * 0.85f).roundToInt())
            val left = ((dm.widthPixels - boxW) / 2).coerceAtLeast(16)
            val top = ((dm.heightPixels - boxH) / 2).coerceAtLeast(16)
            val bounds = Rect(left, top, left + boxW, top + boxH)

            val launched = runCatching {
                val options = ActivityOptions.makeBasic().apply {
                    setLaunchBounds(bounds)
                }
                runCatching {
                    val m = ActivityOptions::class.java.getMethod(
                        "setLaunchWindowingMode",
                        Int::class.javaPrimitiveType
                    )
                    m.invoke(options, 5)
                }
                startActivity(launchIntent, options.toBundle())
                true
            }.getOrDefault(false)

            if (!launched) {
                runCatching { startActivity(launchIntent) }
            }
        }
    }

    private fun pushLiveMediaToUi() {
        val m = LuminaMediaListenerService.currentMedia
        val artistLabel = m.artist.ifBlank {
            m.packageName?.let { pkg ->
                runCatching {
                    packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
                }.getOrDefault("")
            }.orEmpty()
        }
        uiState.value = uiState.value.copy(
            musicTitle = m.title,
            musicArtist = artistLabel,
            musicPackage = m.packageName,
            musicArt = m.albumArt,
            isMusicPlaying = m.isPlaying,
            musicPositionMs = m.positionMs,
            musicDurationMs = m.durationMs
        )
    }

    private fun toggleMusicPlayPause() {
        showStatusBanner(LuminaMediaListenerService.debugInfo(), icon = "info")
        LuminaMediaListenerService.playPause(this)
        serviceScope.launch {
            delay(180L)
            withContext(Dispatchers.IO) { LuminaMediaListenerService.syncSessions(this@GameDeckService) }
            pushLiveMediaToUi()
        }
    }

    private fun skipMusicNext() {
        LuminaMediaListenerService.next(this)
        serviceScope.launch {
            delay(260L)
            withContext(Dispatchers.IO) { LuminaMediaListenerService.syncSessions(this@GameDeckService) }
            pushLiveMediaToUi()
        }
    }

    private fun skipMusicPrevious() {
        LuminaMediaListenerService.previous(this)
        serviceScope.launch {
            delay(260L)
            withContext(Dispatchers.IO) { LuminaMediaListenerService.syncSessions(this@GameDeckService) }
            pushLiveMediaToUi()
        }
    }

    private fun seekMusicTo(positionMs: Long) {
        LuminaMediaListenerService.seekTo(positionMs)
    }

    private fun openMusicApp() {
        val pkg = uiState.value.musicPackage ?: return
        val launchIntent = packageManager.getLaunchIntentForPackage(pkg)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } ?: return
        setExpanded(false)
        runCatching { startActivity(launchIntent) }
    }

    private fun toggleKeepScreenOn() {
        keepScreenOnEnabled = !keepScreenOnEnabled
        uiState.value = uiState.value.copy(keepScreenOn = keepScreenOnEnabled)
        updateWindowLayout()
    }

    private fun toggleChargeHold() {
        val nextEnabled = !uiState.value.chargeHoldEnabled
        val gamePkg = uiState.value.gamePackage
        if (gamePkg.isNullOrBlank()) {
            showStatusBanner(
                localizedText("Buka game terlebih dahulu", "Open a game first"),
                icon = "info"
            )
            return
        }
        uiState.value = uiState.value.copy(chargeHoldEnabled = nextEnabled)
        serviceScope.launch(Dispatchers.IO) {
            val result = runCatching {
                val configs = ConfigRepository.getAppConfigs()
                val profile = configs[gamePkg] ?: AppProfileConfig(pkg = gamePkg, custom = true)
                ConfigRepository.saveAppConfig(
                    profile.copy(chargeHold = if (nextEnabled) "on" else "off")
                )
            }
            if (result.isFailure) {
                withContext(Dispatchers.Main) {
                    uiState.value = uiState.value.copy(chargeHoldEnabled = !nextEnabled)
                    showStatusBanner(
                        localizedText("Gagal mengubah ChargeHold", "Failed to update ChargeHold"),
                        icon = "error"
                    )
                }
            }
        }
    }

    private fun applyFloatingHudConfig(config: FloatingFpsConfig) {
        FloatingFpsPrefs.save(this, config)
        uiState.value = uiState.value.copy(floatingHud = config)
        floatingHudSyncJob?.cancel()
        if (!config.enabled) {
            runCatching { stopService(Intent(this, FloatingFpsService::class.java)) }
            return
        }
        val canDrawNow = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this)
        floatingHudSyncJob = serviceScope.launch {
            if (!canDrawNow) {
                val granted = withContext(Dispatchers.IO) {
                    FloatingFpsService.ensureOverlayPermission(this@GameDeckService)
                }
                if (!granted) {
                    val disabled = FloatingFpsPrefs.load(this@GameDeckService).copy(enabled = false)
                    FloatingFpsPrefs.save(this@GameDeckService, disabled)
                    uiState.value = uiState.value.copy(floatingHud = disabled)
                    showStatusBanner(
                        localizedText("Izin overlay diperlukan", "Overlay permission required"),
                        icon = "error"
                    )
                    return@launch
                }
            } else {
                delay(24L)
            }
            withContext(Dispatchers.Default) {
                FloatingFpsService.sync(this@GameDeckService, config)
            }
        }
    }

    private fun applyDashboardWidgets(widgets: GameDeckPrefs.DashboardWidgets) {
        dashboardWidgets = widgets
        GameDeckPrefs.saveWidgets(this, widgets)
        uiState.value = uiState.value.copy(
            showTelemetryWidget = widgets.showTelemetry,
            showProfileWidget = widgets.showProfile,
            showMusicWidget = widgets.showMusic,
            showRefreshRateWidget = widgets.showRefreshRate,
            showChargeHoldWidget = widgets.showChargeHold,
            showFpsMonitorWidget = widgets.showFpsMonitor,
            showScreenRecordWidget = widgets.showScreenRecord,
            showFpsLogWidget = widgets.showFpsLog,
            showKeepScreenOnWidget = widgets.showKeepScreenOn,
            showSlidersWidget = widgets.showSliders,
            widgetOrder = widgets.order
        )
    }

    private fun resetDashboardWidgets() {
        applyDashboardWidgets(GameDeckPrefs.resetWidgets(this))
    }

    private fun moveDashboardWidget(fromIndex: Int, toIndex: Int) {
        val currentOrder = dashboardWidgets.order.toMutableList()
        if (fromIndex !in currentOrder.indices || toIndex !in currentOrder.indices || fromIndex == toIndex) {
            return
        }
        val moved = currentOrder.removeAt(fromIndex)
        currentOrder.add(toIndex, moved)
        applyDashboardWidgets(dashboardWidgets.copy(order = currentOrder))
    }

    private fun commitDashboardWidgetLayout(order: List<String>, enabledKeys: Set<String>) {
        val normalizedOrder = GameDeckPrefs.normalizeWidgetOrder(order.joinToString(","))
        val cur = dashboardWidgets
        applyDashboardWidgets(
            cur.copy(
                showTelemetry = "telemetry" in enabledKeys,
                showProfile = "profile" in enabledKeys,
                showMusic = "music" in enabledKeys,
                showRefreshRate = "refresh_rate" in enabledKeys,
                showChargeHold = "charge_hold" in enabledKeys,
                showFpsMonitor = "fps_monitor" in enabledKeys,
                showScreenRecord = "screen_record" in enabledKeys,
                showFpsLog = "fps_log" in enabledKeys,
                showSliders = "sliders" in enabledKeys,
                order = normalizedOrder
            )
        )
    }

    private fun toggleDashboardWidget(widgetKey: String) {
        val cur = dashboardWidgets
        val candidate = when (widgetKey) {
            "telemetry" -> cur.copy(showTelemetry = !cur.showTelemetry)
            "profile" -> cur.copy(showProfile = !cur.showProfile)
            "music" -> cur.copy(showMusic = !cur.showMusic)
            "refresh_rate" -> cur.copy(showRefreshRate = !cur.showRefreshRate)
            "charge_hold" -> cur.copy(showChargeHold = !cur.showChargeHold)
            "fps_monitor" -> cur.copy(showFpsMonitor = !cur.showFpsMonitor)
            "screen_record" -> cur.copy(showScreenRecord = !cur.showScreenRecord)
            "fps_log" -> cur.copy(showFpsLog = !cur.showFpsLog)
            "sliders" -> cur.copy(showSliders = !cur.showSliders)
            else -> cur
        }
        val activeCount = listOf(
            candidate.showTelemetry,
            candidate.showProfile,
            candidate.showMusic,
            candidate.showRefreshRate,
            candidate.showChargeHold,
            candidate.showFpsMonitor,
            candidate.showScreenRecord,
            candidate.showFpsLog,
            candidate.showSliders
        ).count { it }
        if (activeCount == 0) {
            showStatusBanner(
                localizedText("Minimal 1 widget aktif", "Keep at least 1 widget active"),
                icon = "info"
            )
            return
        }
        val isEnabling = when (widgetKey) {
            "telemetry" -> !cur.showTelemetry && candidate.showTelemetry
            "profile" -> !cur.showProfile && candidate.showProfile
            "music" -> !cur.showMusic && candidate.showMusic
            "refresh_rate" -> !cur.showRefreshRate && candidate.showRefreshRate
            "charge_hold" -> !cur.showChargeHold && candidate.showChargeHold
            "fps_monitor" -> !cur.showFpsMonitor && candidate.showFpsMonitor
            "screen_record" -> !cur.showScreenRecord && candidate.showScreenRecord
            "fps_log" -> !cur.showFpsLog && candidate.showFpsLog
            "sliders" -> !cur.showSliders && candidate.showSliders
            else -> false
        }
        val nextOrder = if (isEnabling) {
            fun isKeyEnabled(k: String): Boolean = when (k) {
                "telemetry" -> candidate.showTelemetry
                "profile" -> candidate.showProfile
                "music" -> candidate.showMusic
                "refresh_rate" -> candidate.showRefreshRate
                "charge_hold" -> candidate.showChargeHold
                "fps_monitor" -> candidate.showFpsMonitor
                "screen_record" -> candidate.showScreenRecord
                "fps_log" -> candidate.showFpsLog
                "sliders" -> candidate.showSliders
                else -> false
            }
            val withoutKey = cur.order.filterNot { it == widgetKey }
            val activeBefore = withoutKey.filter { isKeyEnabled(it) }
            val inactiveAfter = withoutKey.filterNot { isKeyEnabled(it) }
            activeBefore + widgetKey + inactiveAfter
        } else {
            cur.order
        }
        applyDashboardWidgets(candidate.copy(order = nextOrder))
    }

    private fun toggleAutoBrightnessLock() {
        val nextLocked = !uiState.value.autoBrightnessLocked
        val modeValue = if (nextLocked) {
            Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
        } else {
            Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
        }
        uiState.value = uiState.value.copy(autoBrightnessLocked = nextLocked)
        serviceScope.launch(Dispatchers.IO) {
            val wroteDirect = runCatching {
                if (Settings.System.canWrite(this@GameDeckService)) {
                    Settings.System.putInt(
                        contentResolver,
                        Settings.System.SCREEN_BRIGHTNESS_MODE,
                        modeValue
                    )
                } else {
                    false
                }
            }.getOrDefault(false)
            if (!wroteDirect) {
                runCatching {
                    RootUtil.runAsRoot("settings put system screen_brightness_mode $modeValue")
                }
            }
        }
    }

    private fun toggleRotationLock() {
        val nextLocked = !uiState.value.rotationLocked
        val autoRotateVal = if (nextLocked) 0 else 1
        val currentRot = runCatching {
            windowManager?.defaultDisplay?.rotation ?: 1
        }.getOrDefault(1)
        uiState.value = uiState.value.copy(rotationLocked = nextLocked)
        serviceScope.launch(Dispatchers.IO) {
            val wroteDirect = runCatching {
                if (Settings.System.canWrite(this@GameDeckService)) {
                    if (nextLocked) {
                        Settings.System.putInt(
                            contentResolver,
                            Settings.System.USER_ROTATION,
                            currentRot
                        )
                    }
                    Settings.System.putInt(
                        contentResolver,
                        Settings.System.ACCELEROMETER_ROTATION,
                        autoRotateVal
                    )
                } else {
                    false
                }
            }.getOrDefault(false)
            if (!wroteDirect) {
                val cmd = if (nextLocked) {
                    "settings put system user_rotation $currentRot && settings put system accelerometer_rotation 0"
                } else {
                    "settings put system accelerometer_rotation 1"
                }
                runCatching { RootUtil.runAsRoot(cmd) }
            }
        }
    }

    private fun clearBackgroundRam() {
        lastRamStatusLabel = "Membersihkan..."
        uiState.value = uiState.value.copy(ramStatusLabel = lastRamStatusLabel)
        serviceScope.launch {
            val freedMb = withContext(Dispatchers.IO) {
                val am = getSystemService(ActivityManager::class.java)
                val beforeInfo = ActivityManager.MemoryInfo()
                am?.getMemoryInfo(beforeInfo)
                val beforeAvail = beforeInfo.availMem

                runCatching {
                    packageManager.getInstalledApplications(0).forEach { appInfo ->
                        val pkg = appInfo.packageName
                        if (pkg != packageName && (appInfo.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) == 0) {
                            am?.killBackgroundProcesses(pkg)
                        }
                    }
                }
                runCatching { RootUtil.runAsRoot("am kill-all") }
                delay(280L)

                val afterInfo = ActivityManager.MemoryInfo()
                am?.getMemoryInfo(afterInfo)
                ((afterInfo.availMem - beforeAvail) / (1024L * 1024L)).toInt().coerceAtLeast(0)
            }
            lastRamStatusLabel = if (freedMb > 0) "+${freedMb} MB" else "Optimal"
            uiState.value = uiState.value.copy(ramStatusLabel = lastRamStatusLabel)
            showStatusBanner(
                if (freedMb > 0) {
                    "RAM dibersihkan (+${freedMb} MB)"
                } else {
                    localizedText("Memori sudah optimal", "Memory already optimal")
                },
                icon = if (freedMb > 0) "check_circle" else "info"
            )
        }
    }

    private fun takeQuickScreenshot() {
        serviceScope.launch {
            val view = composeView
            val handleView = handleComposeView
            view?.visibility = View.INVISIBLE
            handleView?.visibility = View.INVISIBLE
            delay(140L)
            val savedPath = withContext(Dispatchers.IO) {
                runCatching {
                    val picturesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
                    val shotDir = File(picturesDir, "Screenshots").apply { mkdirs() }
                    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                    val outFile = File(shotDir, "Lumina_$stamp.png")
                    RootUtil.runAsRoot("screencap -p '${outFile.absolutePath}'")
                    if (outFile.exists() && outFile.length() > 0L) {
                        outFile.absolutePath
                    } else {
                        null
                    }
                }.getOrNull()
            }
            view?.visibility = View.VISIBLE
            handleView?.visibility = View.VISIBLE
            if (savedPath != null) {
                MediaScannerConnection.scanFile(this@GameDeckService, arrayOf(savedPath), arrayOf("image/png"), null)
                showStatusBanner(
                    localizedText("Screenshot tersimpan", "Screenshot saved"),
                    icon = "check_circle"
                )
            } else {
                showStatusBanner(
                    localizedText("Gagal mengambil screenshot", "Failed to capture screenshot"),
                    icon = "error"
                )
            }
        }
    }

    private fun setAppPickerOpen(open: Boolean) {
        if (isAppPickerOpen == open) return
        isAppPickerOpen = open
        updateWindowLayout()
    }

    private fun setWidgetEditorOpen(open: Boolean) {
        if (isWidgetEditorOpen == open) return
        isWidgetEditorOpen = open
        updateWindowLayout()
    }

    private fun toggleQuickApp(pkg: String) {
        val currentSet = activeConfig.quickApps
        val nextSet = if (pkg in currentSet) {
            currentSet - pkg
        } else if (currentSet.size >= MAX_DECK_QUICK_APPS) {
            currentSet
        } else {
            currentSet + pkg
        }
        if (nextSet == currentSet) return
        val updated = activeConfig.copy(quickApps = nextSet, edgeYOffsetPx = edgeYOffsetPx)
        activeConfig = updated
        GameDeckPrefs.save(this, updated)
        val nextQuickApps = nextSet.map { p ->
            val label = runCatching {
                packageManager.getApplicationLabel(packageManager.getApplicationInfo(p, 0)).toString()
            }.getOrDefault(p)
            GameDeckQuickApp(p, label)
        }.sortedBy { it.label.lowercase(Locale.ROOT) }
        uiState.value = uiState.value.copy(quickApps = nextQuickApps)
        lastMetricsMs = System.currentTimeMillis()
    }

    private fun updateScreenRecordConfig(updated: ScreenRecordConfig) {
        screenRecordConfig = updated
        ScreenRecordPrefs.save(this, updated)
        uiState.value = uiState.value.copy(screenRecordConfig = updated)
    }

    private fun ensureRecordStateObserver() {
        if (recordStateJob?.isActive == true) return
        recordStateJob = serviceScope.launch(Dispatchers.Main) {
            GameDeckRecordService.sessionState.collect { session ->
                uiState.value = uiState.value.copy(
                    isScreenRecording = session.isRecording,
                    isScreenRecordPaused = session.isPaused,
                    isScreenRecordSaving = session.isSaving,
                    screenRecordElapsedSec = session.elapsedSec
                )
                syncFloatingRecordOverlay()
                val notice = session.notice
                if (notice != null && notice.key != lastHandledRecordNoticeKey) {
                    lastHandledRecordNoticeKey = notice.key
                    showStatusBanner(notice.message, notice.icon)
                }
            }
        }
    }

    private fun toggleScreenRecord() {
        val session = GameDeckRecordService.sessionState.value
        if (session.isSaving) return
        if (session.isRecording) {
            GameDeckRecordService.stopRecording(this)
            return
        }
        val fpsOptions = GameDeckCodecHelper.getFpsOptions(this, screenRecordConfig.quality.maxShortSide)
        val safeFps = fpsOptions.firstOrNull { it.fps == screenRecordConfig.fps && it.supported }?.fps
            ?: fpsOptions.lastOrNull { it.supported }?.fps
            ?: 60
        val effectiveConfig = if (safeFps != screenRecordConfig.fps) {
            screenRecordConfig.copy(fps = safeFps).also { updateScreenRecordConfig(it) }
        } else {
            screenRecordConfig
        }
        val (preW, preH) = GameDeckCodecHelper.resolveTargetSize(this, effectiveConfig.quality.maxShortSide)
        val wasLandscape = preW > preH
        val launchRecord = {
            serviceScope.launch(Dispatchers.IO) {
                val hasRootSr = GameDeckRecordService.isRootScreenRecordAvailable()
                if (hasRootSr) {
                    withContext(Dispatchers.Main) {
                        GameDeckRecordService.startRecordingRootOnly(
                            this@GameDeckService,
                            effectiveConfig,
                            targetWidth = preW,
                            targetHeight = preH
                        )
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        GameDeckRecordPermissionActivity.launch(
                            this@GameDeckService,
                            effectiveConfig,
                            targetWidth = preW,
                            targetHeight = preH,
                            wasLandscape = wasLandscape
                        )
                    }
                }
            }
        }
        if (effectiveConfig.autoCollapse && isExpanded) {
            setExpanded(false)
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                launchRecord()
            }, 220L)
        } else {
            launchRecord()
        }
    }

    private fun togglePauseScreenRecord() {
        GameDeckRecordService.togglePause(this)
    }

    private fun toggleBenchmarkRecord() {
        val wasRecording = uiState.value.isBenchmarkRecording
        serviceScope.launch {
            val recording = withContext(Dispatchers.IO) {
                runCatching { DaemonManager.toggleBenchmark() }.getOrDefault(wasRecording)
            }
            uiState.value = uiState.value.copy(isBenchmarkRecording = recording)
            when {
                !wasRecording && recording -> showStatusBanner(
                    localizedText("Rekam FPS dimulai", "FPS recording started"),
                    icon = "check_circle"
                )
                wasRecording && !recording -> showStatusBanner(
                    localizedText("Rekam FPS dihentikan", "FPS recording stopped"),
                    icon = "info"
                )
                !wasRecording && !recording -> showStatusBanner(
                    localizedText("Gagal memulai Rekam FPS", "Failed to start FPS recording"),
                    icon = "error"
                )
                else -> showStatusBanner(
                    localizedText("Gagal menghentikan Rekam FPS", "Failed to stop FPS recording"),
                    icon = "error"
                )
            }
        }
    }

    private fun updateCrosshairConfig(updated: CrosshairConfig) {
        crosshairConfig = updated
        CrosshairPrefs.save(this, updated)
        uiState.value = uiState.value.copy(crosshair = updated)
        syncCrosshairOverlay()
    }

    private fun updateColorFilterConfig(updated: ColorFilterConfig) {
        val prev = colorFilterConfig
        val safe = updated.sanitized()
        colorFilterConfig = safe
        ColorFilterPrefs.save(this, safe)
        uiState.value = uiState.value.copy(colorFilter = safe)
        val visualChanged = prev.enabled != safe.enabled ||
            prev.red != safe.red ||
            prev.green != safe.green ||
            prev.blue != safe.blue ||
            prev.saturation != safe.saturation
        if (!visualChanged) return
        val onSfError: (String) -> Unit = {
            serviceScope.launch(Dispatchers.Main) {
                showStatusBanner(
                    localizedText("SurfaceFlinger 1015 ditolak perangkat", "SurfaceFlinger 1015 rejected by device"),
                    icon = "error"
                )
            }
        }
        if (!safe.enabled || safe.isIdentity) {
            ColorFilterRoot.restoreSmooth(
                context = this,
                pauseMs = safe.transitionDelayMs.toLong().coerceAtMost(250L),
                clearOnlyIfSaved = false,
                onError = onSfError
            )
        } else {
            ColorFilterRoot.applySmooth(
                context = this,
                config = safe,
                pauseBeforeMs = if (!prev.enabled) 120L else 0L,
                onError = onSfError
            )
        }
    }

    private fun updateGameLockConfig(updated: GameLockConfig) {
        val safe = updated.sanitized()
        gameLockConfig = safe
        GameLockPrefs.save(this, safe)
        uiState.value = uiState.value.copy(gameLock = safe)
        if (isAttached) {
            syncGameLockOverlay(config = safe, enabled = !isExpanded)
            val capsSnapshot = gameLockCaps
            serviceScope.launch(Dispatchers.IO) {
                GameLockRoot.apply(safe, capsSnapshot)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun realScreenSize(): Pair<Int, Int> {
        val dm = android.util.DisplayMetrics()
        windowManager.defaultDisplay.getRealMetrics(dm)
        return dm.widthPixels to dm.heightPixels
    }

    @Suppress("DEPRECATION")
    private fun displayRotation(): Int = windowManager.defaultDisplay.rotation

    private fun updateMappingConfig(updated: MappingConfig) {
        mappingConfig = updated
        MappingStore.save(this, updated)
        uiState.value = uiState.value.copy(mapping = updated, mappingError = null)
        refreshMapping()
    }

    /** Connects the root helper when attached, then shows or hides the play-mode buttons. */
    private fun refreshMapping() {
        if (!touchInjector.isConnected) {
            serviceScope.launch {
                val ok = withContext(Dispatchers.IO) { touchInjector.connect() }
                uiState.value = uiState.value.copy(mappingRootReady = ok)
                syncMappingOverlay()
            }
        } else {
            if (!uiState.value.mappingRootReady) {
                uiState.value = uiState.value.copy(mappingRootReady = true)
            }
            syncMappingOverlay()
        }
    }

    private fun syncMappingOverlay() {
        if (mappingBusy) return
        val c = mappingConfig
        if (!isAttached || isExpanded || c.buttons.none { it.enabled } || !touchInjector.isConnected) {
            mappingOverlay.hide()
        } else {
            mappingOverlay.showPlay(c) { buttonId, fx, fy ->
                val next = mappingConfig.copy(
                    buttons = mappingConfig.buttons.map {
                        if (it.id == buttonId) it.copy(x = fx, y = fy) else it
                    }
                )
                mappingConfig = next
                MappingStore.save(this, next)
                uiState.value = uiState.value.copy(mapping = next)
            }
        }
    }

    private fun addTapTriggerAndEdit() {
        if (mappingConfig.buttons.size >= MAX_BUTTONS) return
        val next = mappingConfig.copy(
            enabled = true,
            buttons = mappingConfig.buttons + newMapButton(
                count = mappingConfig.buttons.size,
                mode = ButtonMode.TAP,
                macroId = null
            )
        )
        mappingConfig = next
        MappingStore.save(this, next)
        uiState.value = uiState.value.copy(mapping = next, mappingError = null)
        if (!touchInjector.isConnected) {
            serviceScope.launch {
                val ok = withContext(Dispatchers.IO) { touchInjector.connect() }
                uiState.value = uiState.value.copy(mappingRootReady = ok)
            }
        }
        startMappingEdit()
    }

    private fun startMappingEdit() = openMappingEdit()

    private fun startMappingEditButton(buttonId: String) = openMappingEdit(initialSelectedId = buttonId)

    private fun startMappingEditMacro(macroId: String) = openMappingEdit(initialMacroId = macroId)

    private fun openMappingEdit(initialSelectedId: String? = null, initialMacroId: String? = null) {
        if (mappingConfig.buttons.isEmpty() && initialMacroId == null) return
        mappingBusy = true
        setExpanded(false)
        mappingOverlay.showEdit(
            config = mappingConfig,
            initialSelectedId = initialSelectedId,
            initialMacroId = initialMacroId,
            onChange = { updated ->
                mappingConfig = updated
                MappingStore.save(this, updated)
                uiState.value = uiState.value.copy(mapping = updated)
            },
            onDone = {
                mappingBusy = false
                mappingOverlay.hide()
                reopenPanelImmediate()
            }
        )
    }

    private fun startPresetImport() {
        setExpanded(false)
        PresetImportBridge.onImported = { payload ->
            val (nextCfg, info) = MappingPresetCodec.applyImport(
                current = mappingConfig,
                payload = payload,
                replaceAll = false
            )
            updateMappingConfig(nextCfg)
            val dropNote = if (info.droppedButtons > 0) " (${info.droppedButtons} dilewati)" else ""
            android.widget.Toast.makeText(
                this,
                "Impor berhasil: ${info.macroCount} makro & ${info.addedButtons} trigger$dropNote",
                android.widget.Toast.LENGTH_SHORT
            ).show()
        }
        PresetImportBridge.onClosed = {
            reopenPanelImmediate()
        }
        val intent = android.content.Intent(this, PresetImportActivity::class.java).apply {
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(intent) }.onFailure {
            PresetImportBridge.onImported = null
            PresetImportBridge.onClosed = null
            android.widget.Toast.makeText(this, "Gagal membuka pemilih file", android.widget.Toast.LENGTH_SHORT).show()
            reopenPanelImmediate()
        }
    }

    /**
     * Passively records real user touches via unbuffered root kernel `/dev/input/event*` capture
     * while leaving the game 100% interactive. On Save, stores the macro and spawns a floating
     * draggable/clickable M-trigger over the game.
     */
    private fun startMacroRecord() {
        uiState.value = uiState.value.copy(mappingError = null)
        mappingBusy = true
        setExpanded(false)
        val recorder = MacroRecorder(
            isIgnoredArea = { fx, fy -> mappingOverlay.isInsideRecordPill(fx, fy) }
        )
        var started = false
        var starting = false
        var cancelled = false

        mappingOverlay.showRecordPill(
            onStart = {
                if (started || starting || cancelled) return@showRecordPill
                starting = true
                serviceScope.launch {
                    val err = touchCapture.start { raw ->
                        recorder.onTouch(raw.action, raw.slot, raw.x, raw.y, raw.timeMs)
                        mappingOverlay.updateRecordTapCount(recorder.tapCount)
                    }
                    if (cancelled) {
                        touchCapture.stop()
                        return@launch
                    }
                    starting = false
                    if (err == null) {
                        started = true
                        uiState.value = uiState.value.copy(mappingRootReady = true)
                        mappingOverlay.markRecordingActive()
                    } else {
                        touchCapture.stop()
                        mappingOverlay.hide()
                        mappingBusy = false
                        val msg = if (err == "device") {
                            deckText(
                                this@GameDeckService,
                                "Perangkat layar sentuh tidak ditemukan untuk perekaman.",
                                "Touchscreen input device not found for recording."
                            )
                        } else {
                            deckText(
                                this@GameDeckService,
                                "Gagal memulai perekaman sentuhan. Pastikan izin root tersedia.",
                                "Failed to start touch capture. Make sure root access is granted."
                            )
                        }
                        uiState.value = uiState.value.copy(mappingError = msg)
                        reopenPanelImmediate()
                    }
                }
            },
            onSave = {
                if (!started) {
                    cancelled = true
                    if (starting) touchCapture.stop()
                    mappingOverlay.hide()
                    mappingBusy = false
                    reopenPanelImmediate()
                    return@showRecordPill
                }
                cancelled = true
                touchCapture.stop()
                mappingOverlay.hide()
                mappingBusy = false
                val steps = recorder.finish()
                if (steps.size >= 2) {
                    val next = mappingConfig.macros.size + 1
                    val macro = Macro(
                        id = java.util.UUID.randomUUID().toString(),
                        name = "Macro $next",
                        steps = steps,
                        repeat = false,
                        trimIdle = true,
                        speed = 1f
                    )
                    val newButtons = if (mappingConfig.buttons.size < MAX_BUTTONS) {
                        mappingConfig.buttons + newMapButton(
                            count = mappingConfig.buttons.size,
                            mode = ButtonMode.MACRO,
                            macroId = macro.id
                        )
                    } else {
                        mappingConfig.buttons
                    }
                    updateMappingConfig(
                        mappingConfig.copy(
                            enabled = true,
                            buttons = newButtons,
                            macros = mappingConfig.macros + macro
                        )
                    )
                } else {
                    uiState.value = uiState.value.copy(
                        mappingError = deckText(
                            this,
                            "Tidak ada sentuhan yang terekam. Lakukan aksi di dalam game sebelum menekan Simpan.",
                            "No touches were recorded. Perform actions inside the game before pressing Save."
                        )
                    )
                    reopenPanelImmediate()
                }
            },
            onCancel = {
                cancelled = true
                if (started || starting) touchCapture.stop()
                mappingOverlay.hide()
                mappingBusy = false
                reopenPanelImmediate()
            }
        )
    }

    private fun playMacroTest(id: String) {
        val macro = mappingConfig.macros.firstOrNull { it.id == id } ?: return
        setExpanded(false)
        serviceScope.launch {
            val ok = withContext(Dispatchers.IO) { touchInjector.connect() }
            uiState.value = uiState.value.copy(mappingRootReady = ok)
            if (!ok) return@launch
            delay(450)
            macroPlayer.play(macro)
        }
    }

    private fun syncCrosshairOverlay() {
        if (!isAttached || !crosshairConfig.enabled) {
            removeCrosshairOverlay()
            return
        }
        val existing = crosshairView
        if (existing != null) {
            existing.config = crosshairConfig
            return
        }
        val view = CrosshairOverlayView(this).apply {
            config = crosshairConfig
        }
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
            windowAnimations = 0
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        runCatching {
            windowManager.addView(view, params)
            crosshairView = view
        }
    }

    private fun removeCrosshairOverlay() {
        crosshairView?.let { runCatching { windowManager.removeViewImmediate(it) } }
        crosshairView = null
    }

    private fun syncFloatingRecordOverlay() {
        if (!isAttached || !uiState.value.isScreenRecording) {
            removeFloatingRecordOverlay()
            return
        }
        if (floatingRecordView != null) return
        val activeRecomposer = recomposer ?: return
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = 0
            y = (44f * resources.displayMetrics.density).roundToInt()
            windowAnimations = 0
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        val view = ComposeView(this).apply {
            compositionContext = activeRecomposer
            setViewTreeLifecycleOwner(this@GameDeckService)
            setViewTreeViewModelStoreOwner(this@GameDeckService)
            setViewTreeSavedStateRegistryOwner(this@GameDeckService)
            setContent {
                LuminaTheme {
                    FloatingRecordPill(
                        elapsedSec = uiState.value.screenRecordElapsedSec,
                        isPaused = uiState.value.isScreenRecordPaused,
                        onTogglePause = ::togglePauseScreenRecord,
                        onStop = { GameDeckRecordService.stopRecording(this@GameDeckService) },
                        onDrag = { dx, dy ->
                            val lp = floatingRecordParams ?: return@FloatingRecordPill
                            lp.x += dx.roundToInt()
                            lp.y += dy.roundToInt()
                            runCatching { windowManager.updateViewLayout(this, lp) }
                        }
                    )
                }
            }
        }
        runCatching {
            windowManager.addView(view, params)
            floatingRecordView = view
            floatingRecordParams = params
        }
    }

    private fun removeFloatingRecordOverlay() {
        floatingRecordView?.let { runCatching { windowManager.removeViewImmediate(it) } }
        floatingRecordView = null
        floatingRecordParams = null
    }

    private fun openManager() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        runCatching { startActivity(intent) }
        setExpanded(false)
    }

    private fun startForegroundCompat() {
        val notification = buildNotification()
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

    private fun updateNotification() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        manager.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun buildNotification(): Notification {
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
            12,
            Intent(this, GameDeckService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_lumina_mono)
            .setContentTitle("Game Deck")
            .setContentText(localizedText("Side Panel aktif", "Side Panel active"))
            .setSubText("LuminaTweaks")
            .setContentIntent(openIntent)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, localizedText("Matikan", "Stop"), stopIntent)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Game Deck",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun localizedText(id: String, en: String): String =
        deckText(this, id, en)
}

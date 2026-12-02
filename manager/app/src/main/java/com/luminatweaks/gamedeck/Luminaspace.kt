package com.luminatweaks.gamedeck

import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.luminatweaks.BuildConfig
import com.luminatweaks.R
import com.luminatweaks.data.DaemonManager
import com.luminatweaks.util.DeviceUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LuminaSpaceScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val palette = rememberSpacePalette()
    val soundEngine = remember(context) { LuminaSpaceSoundEngine(context) }

    val unknownLabel = stringResource(R.string.status_unknown)
    val kernelVersion = remember(unknownLabel) { System.getProperty("os.version") ?: unknownLabel }
    val deviceModel = remember { DeviceUtil.getMarketDeviceName(context) }
    val socModel = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MODEL.takeIf { it.isNotBlank() && it != Build.UNKNOWN }
        } else {
            null
        } ?: Build.HARDWARE
    }
    val managerVersion = stringResource(
        R.string.home_version_release_format,
        BuildConfig.VERSION_NAME.removeSuffix(".0")
    )

    var soundEnabled by remember { mutableStateOf(soundEngine.enabled) }
    var allApps: List<SpaceGameItem> by remember { mutableStateOf(emptyList()) }
    var games: List<SpaceGameItem> by remember { mutableStateOf(emptyList()) }
    var appConfigs: Map<String, SpaceAppConfig> by remember { mutableStateOf(emptyMap()) }
    var accentCache: Map<String, Color> by remember { mutableStateOf(emptyMap()) }
    var selectedIndex by remember { mutableIntStateOf(0) }
    var telemetry by remember { mutableStateOf(readSpaceTelemetry(context)) }
    var moduleState by remember {
        mutableStateOf(
            SpaceHomeModuleState(
                currentProfile = DaemonManager.readCurrentProfile() ?: unknownLabel,
                batteryTempText = DeviceUtil.getBatteryTemperature(context)
            )
        )
    }
    var isRestartingDaemon by remember { mutableStateOf(false) }
    var mediaInfo by remember { mutableStateOf(LuminaMediaListenerService.currentMedia) }
    var viewMode by remember { mutableStateOf<SpaceViewMode>(SpaceViewMode.Stage) }
    var isLaunching by remember { mutableStateOf(false) }

    val warpAnim = remember { Animatable(0f) }

    DisposableEffect(Unit) {
        val activity = context.findActivity()
        val previousOrientation = activity?.requestedOrientation
            ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

        val window = activity?.window
        val insetsController = window?.let { WindowCompat.getInsetsController(it, view) }
        insetsController?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insetsController?.hide(WindowInsetsCompat.Type.systemBars())

        LuminaMediaListenerService.bind(context) {
            scope.launch(Dispatchers.Main) {
                mediaInfo = LuminaMediaListenerService.currentMedia
            }
        }

        onDispose {
            LuminaMediaListenerService.unbind()
            soundEngine.release()
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
            activity?.requestedOrientation = previousOrientation
        }
    }

    BackHandler {
        when (val mode = viewMode) {
            is SpaceViewMode.AppSettings -> {
                soundEngine.play(SpaceSfx.PANEL_CLOSE)
                viewMode = if (mode.returnToLibrary) SpaceViewMode.Library else SpaceViewMode.Stage
            }
            SpaceViewMode.Library -> {
                soundEngine.play(SpaceSfx.PANEL_CLOSE)
                viewMode = SpaceViewMode.Stage
            }
            SpaceViewMode.Stage -> onBack()
        }
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val installed = loadLaunchableApps(context)
            val savedPackages = if (LuminaSpaceStore.hasInitialized(context)) {
                LuminaSpaceStore.loadPackages(context)
            } else {
                val detected = installed.filter { it.isGame }.map { it.packageName }
                LuminaSpaceStore.savePackages(context, detected)
                detected
            }
            val installedMap = installed.associateBy { it.packageName }
            val resolvedGames = savedPackages.mapNotNull { installedMap[it] }
            val resolvedConfigs = resolvedGames.associate {
                it.packageName to SpaceAppConfigStore.load(context, it.packageName)
            }
            val resolvedAccents = resolvedGames.associate { app ->
                app.packageName to extractDominantAccent(app.icon, palette.primary)
            }
            withContext(Dispatchers.Main) {
                allApps = installed
                games = resolvedGames
                appConfigs = resolvedConfigs
                accentCache = resolvedAccents
                selectedIndex = 0
            }
        }
    }

    LaunchedEffect(games) {
        val missing = games.filter { !accentCache.containsKey(it.packageName) }
        if (missing.isNotEmpty()) {
            val extracted = withContext(Dispatchers.IO) {
                missing.associate { app ->
                    app.packageName to extractDominantAccent(app.icon, palette.primary)
                }
            }
            accentCache = accentCache + extracted
        }
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            var checks = 0
            while (isActive) {
                val snap = readSpaceTelemetry(context)
                val tempStr = DeviceUtil.getBatteryTemperature(context)
                val rootOk = checkSpaceRootAccess()
                val status = if (rootOk) DaemonManager.getStatus() else null
                val profileStr = DaemonManager.readCurrentProfile() ?: status?.profile ?: unknownLabel
                val checkFallback = rootOk && status?.pid == null && checks % 3 == 0
                checks++
                val rebootNeeded = when {
                    !rootOk -> false
                    checkFallback -> DaemonManager.isRebootRequired()
                    status?.pid == null -> moduleState.isRebootRequired
                    else -> false
                }
                val installed = when {
                    !rootOk -> true
                    checkFallback -> DaemonManager.isModuleInstalled()
                    status?.pid == null -> moduleState.isModuleInstalled
                    else -> true
                }
                withContext(Dispatchers.Main) {
                    telemetry = snap
                    moduleState = SpaceHomeModuleState(
                        isChecking = false,
                        isRootGranted = rootOk,
                        isModuleInstalled = installed,
                        isRebootRequired = rebootNeeded,
                        daemonPid = status?.pid,
                        currentProfile = profileStr,
                        batteryTempText = tempStr
                    )
                }
                delay(2500L)
            }
        }
    }

    val safeIndex = if (games.isEmpty()) 0 else selectedIndex.coerceIn(0, games.lastIndex)
    val activeGame = games.getOrNull(safeIndex)

    val focusedApp = when (val mode = viewMode) {
        is SpaceViewMode.AppSettings -> mode.app
        else -> activeGame
    }

    LaunchedEffect(focusedApp?.packageName) {
        val target = focusedApp ?: return@LaunchedEffect
        if (!accentCache.containsKey(target.packageName)) {
            val extracted = withContext(Dispatchers.IO) {
                extractDominantAccent(target.icon, palette.primary)
            }
            accentCache = accentCache + (target.packageName to extracted)
        }
    }

    val rawAccent = focusedApp?.let { accentCache[it.packageName] } ?: palette.primary
    val stageAccent by animateColorAsState(
        targetValue = rawAccent,
        animationSpec = tween(360),
        label = "spaceAdaptiveAccent"
    )

    val smoothParallaxState = animateFloatAsState(
        targetValue = safeIndex.toFloat() * 0.72f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "spaceShelfParallax"
    )

    fun setAppTweaksEnabled(app: SpaceGameItem, enable: Boolean) {
        val currentList = games.map { it.packageName }.toMutableList()
        if (enable) {
            if (!currentList.contains(app.packageName)) {
                currentList.add(app.packageName)
            }
        } else {
            currentList.remove(app.packageName)
        }
        LuminaSpaceStore.savePackages(context, currentList)
        val appMap = allApps.associateBy { it.packageName }
        val updatedGames = currentList.mapNotNull { appMap[it] }
        games = updatedGames
        if (enable) {
            val idx = updatedGames.indexOfFirst { it.packageName == app.packageName }
            if (idx >= 0) selectedIndex = idx
        } else if (selectedIndex >= updatedGames.size) {
            selectedIndex = (updatedGames.size - 1).coerceAtLeast(0)
        }
        if (!appConfigs.containsKey(app.packageName)) {
            appConfigs = appConfigs + (app.packageName to SpaceAppConfigStore.load(context, app.packageName))
        }
    }

    fun openAppSettings(app: SpaceGameItem, returnToLibrary: Boolean) {
        if (!appConfigs.containsKey(app.packageName)) {
            appConfigs = appConfigs + (app.packageName to SpaceAppConfigStore.load(context, app.packageName))
        }
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        soundEngine.play(SpaceSfx.PANEL_OPEN)
        viewMode = SpaceViewMode.AppSettings(app = app, returnToLibrary = returnToLibrary)
    }

    fun launchWithWarp(game: SpaceGameItem) {
        if (isLaunching) return
        isLaunching = true
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        soundEngine.play(SpaceSfx.LAUNCH)
        scope.launch {
            warpAnim.snapTo(0f)
            warpAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 320, easing = FastOutLinearInEasing)
            )
            val intent = context.packageManager.getLaunchIntentForPackage(game.packageName)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(intent) }
            }
            delay(260L)
            warpAnim.snapTo(0f)
            isLaunching = false
        }
    }

    fun triggerDaemonAction() {
        if (moduleState.isChecking || isRestartingDaemon) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        soundEngine.play(SpaceSfx.NAV)
        if (moduleState.isRebootRequired) {
            Toast.makeText(
                context,
                context.getString(R.string.dialog_reboot_required_desc),
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        isRestartingDaemon = true
        Toast.makeText(
            context,
            context.getString(R.string.toast_restarting_service),
            Toast.LENGTH_SHORT
        ).show()
        scope.launch {
            withContext(Dispatchers.IO) {
                DaemonManager.restartDaemon(context)
            }
            val updated = withContext(Dispatchers.IO) { DaemonManager.getStatus() }
            moduleState = moduleState.copy(
                daemonPid = updated.pid,
                currentProfile = updated.profile
            )
            isRestartingDaemon = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF04060C))
    ) {
        LuminaSpaceBackdrop(
            parallaxProvider = { smoothParallaxState.value },
            warpProvider = { warpAnim.value },
            accentColor = rawAccent
        )

        AnimatedContent(
            targetState = viewMode,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = (1f - warpAnim.value * 2.2f).coerceIn(0f, 1f)
                },
            transitionSpec = {
                val enter = fadeIn(tween(200)) + scaleIn(
                    initialScale = 0.975f,
                    animationSpec = spring(dampingRatio = 0.84f, stiffness = 460f)
                )
                val exit = fadeOut(tween(90))
                (enter togetherWith exit).using(SizeTransform(clip = false))
            },
            contentKey = { mode ->
                when (mode) {
                    SpaceViewMode.Stage -> "stage"
                    SpaceViewMode.Library -> "library"
                    is SpaceViewMode.AppSettings -> "settings_${mode.app.packageName}"
                }
            },
            label = "spaceScreenRoute"
        ) { mode ->
            when (mode) {
                SpaceViewMode.Stage -> {
                    SpaceConsoleStage(
                        games = games,
                        totalAppsCount = allApps.size,
                        selectedIndex = safeIndex,
                        activeGame = activeGame,
                        stageAccent = stageAccent,
                        deviceModel = deviceModel,
                        socModel = socModel,
                        kernelVersion = kernelVersion,
                        managerVersion = managerVersion,
                        telemetry = telemetry,
                        moduleState = moduleState,
                        isRestartingDaemon = isRestartingDaemon,
                        mediaInfo = mediaInfo,
                        soundEnabled = soundEnabled,
                        isLaunching = isLaunching,
                        palette = palette,
                        onSelectIndex = { idx ->
                            if (idx != safeIndex) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                soundEngine.play(SpaceSfx.NAV)
                                selectedIndex = idx
                            }
                        },
                        onLaunchGame = { game -> launchWithWarp(game) },
                        onOpenSettings = { game -> openAppSettings(game, returnToLibrary = false) },
                        onRemoveGame = { game ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            soundEngine.play(SpaceSfx.TOGGLE_OFF)
                            setAppTweaksEnabled(game, false)
                        },
                        onOpenLibrary = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            soundEngine.play(SpaceSfx.PANEL_OPEN)
                            viewMode = SpaceViewMode.Library
                        },
                        onDaemonClick = { triggerDaemonAction() },
                        onSheetFeedback = { expanded ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            soundEngine.play(if (expanded) SpaceSfx.PANEL_OPEN else SpaceSfx.PANEL_CLOSE)
                        },
                        onToggleSound = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val next = !soundEnabled
                            soundEnabled = next
                            soundEngine.setSoundEnabled(next)
                        },
                        onMediaPlayPause = {
                            soundEngine.play(SpaceSfx.NAV)
                            LuminaMediaListenerService.playPause(context)
                        },
                        onMediaNext = {
                            soundEngine.play(SpaceSfx.NAV)
                            LuminaMediaListenerService.next(context)
                        },
                        onExit = onBack
                    )
                }

                SpaceViewMode.Library -> {
                    SpaceFullScreenLibrary(
                        allApps = allApps,
                        activePackages = games.map { it.packageName }.toSet(),
                        appConfigs = appConfigs,
                        accentColor = stageAccent,
                        palette = palette,
                        onSelectApp = { app -> openAppSettings(app, returnToLibrary = true) },
                        onBack = {
                            soundEngine.play(SpaceSfx.PANEL_CLOSE)
                            viewMode = SpaceViewMode.Stage
                        }
                    )
                }

                is SpaceViewMode.AppSettings -> {
                    val isEnabled = games.any { it.packageName == mode.app.packageName }
                    val currentCfg = appConfigs[mode.app.packageName] ?: SpaceAppConfig()
                    LuminaSpaceAppSettingsScreen(
                        app = mode.app,
                        tweaksEnabled = isEnabled,
                        config = currentCfg,
                        accentColor = stageAccent,
                        isLaunching = isLaunching,
                        palette = palette,
                        onToggleTweaks = { enable ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            soundEngine.play(if (enable) SpaceSfx.TOGGLE_ON else SpaceSfx.TOGGLE_OFF)
                            setAppTweaksEnabled(mode.app, enable)
                        },
                        onUpdateConfig = { updated ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (updated.isManualProfile != currentCfg.isManualProfile) {
                                soundEngine.play(
                                    if (updated.isManualProfile) SpaceSfx.TOGGLE_ON else SpaceSfx.TOGGLE_OFF
                                )
                            } else {
                                soundEngine.play(SpaceSfx.NAV)
                            }
                            SpaceAppConfigStore.save(context, mode.app.packageName, updated)
                            appConfigs = appConfigs + (mode.app.packageName to updated)
                        },
                        onLaunchApp = { launchWithWarp(mode.app) },
                        onBack = {
                            soundEngine.play(SpaceSfx.PANEL_CLOSE)
                            viewMode = if (mode.returnToLibrary) SpaceViewMode.Library else SpaceViewMode.Stage
                        }
                    )
                }
            }
        }
    }
}

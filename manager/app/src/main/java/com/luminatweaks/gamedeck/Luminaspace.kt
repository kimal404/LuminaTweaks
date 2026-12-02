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
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.drawable.Drawable
import android.os.BatteryManager
import android.os.Build
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil.compose.AsyncImage
import com.luminatweaks.BuildConfig
import com.luminatweaks.R
import com.luminatweaks.data.DaemonManager
import com.luminatweaks.ui.component.OdometerNumber
import com.luminatweaks.ui.component.pressScale
import com.luminatweaks.util.DeviceUtil
import com.luminatweaks.util.RootUtil
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val SPACE_PREFS = "lumina_space_prefs"
private const val KEY_SAVED_GAMES = "saved_game_packages"

private enum class SpaceLibraryFilter(val label: String) {
    ALL("Semua"),
    ACTIVE("Aktif"),
    GAMES("Game")
}

private sealed interface SpaceViewMode {
    data object Home : SpaceViewMode
    data class Stage(val packageName: String) : SpaceViewMode
    data object Library : SpaceViewMode
    data class AppSettings(
        val app: SpaceGameItem,
        val returnToLibrary: Boolean
    ) : SpaceViewMode
}

internal data class SpaceGameItem(
    val packageName: String,
    val label: String,
    val icon: Drawable?,
    val isGame: Boolean = false
)

private data class SpaceTelemetry(
    val timeText: String = "--:--",
    val batteryPct: Int = 0,
    val batteryVoltageV: Float = 0f,
    val isCharging: Boolean = false,
    val tempC: Float = 0f,
    val ramUsedGb: Float = 0f,
    val ramTotalGb: Float = 0f,
    val ramPercent: Float = 0f
)

private data class SpaceHomeModuleState(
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
private fun rememberSpacePalette(): SpacePalette {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.background.luminance() < 0.5f
    return remember(scheme, isDark) {
        if (isDark) {
            SpacePalette(
                panel = scheme.surfaceContainerLow.copy(alpha = 0.72f),
                panelHigh = scheme.surfaceContainerHigh.copy(alpha = 0.84f),
                panelHighest = scheme.surfaceContainerHighest.copy(alpha = 0.95f),
                onSurface = scheme.onSurface,
                onSurfaceVariant = scheme.onSurfaceVariant,
                primary = scheme.primary,
                onPrimary = scheme.onPrimary,
                primaryContainer = scheme.primaryContainer,
                onPrimaryContainer = scheme.onPrimaryContainer
            )
        } else {
            SpacePalette(
                panel = Color(0xB3111620),
                panelHigh = Color(0xCC181E2A),
                panelHighest = Color(0xEB222A39),
                onSurface = Color(0xFFF1F4FA),
                onSurfaceVariant = Color(0xFFB4BDCB),
                primary = scheme.primary,
                onPrimary = scheme.onPrimary,
                primaryContainer = scheme.primaryContainer,
                onPrimaryContainer = scheme.onPrimaryContainer
            )
        }
    }
}

private object LuminaSpaceStore {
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
    var viewMode by remember { mutableStateOf<SpaceViewMode>(SpaceViewMode.Home) }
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
                viewMode = when {
                    mode.returnToLibrary -> SpaceViewMode.Library
                    games.any { it.packageName == mode.app.packageName } -> SpaceViewMode.Stage(mode.app.packageName)
                    else -> SpaceViewMode.Home
                }
            }
            SpaceViewMode.Library -> {
                soundEngine.play(SpaceSfx.PANEL_CLOSE)
                viewMode = SpaceViewMode.Home
            }
            is SpaceViewMode.Stage -> {
                soundEngine.play(SpaceSfx.NAV)
                viewMode = SpaceViewMode.Home
            }
            SpaceViewMode.Home -> onBack()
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
            withContext(Dispatchers.Main) {
                allApps = installed
                games = resolvedGames
                appConfigs = resolvedConfigs
            }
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

    val activeStagePkg = (viewMode as? SpaceViewMode.Stage)?.packageName
    val activeStageIndex = if (activeStagePkg != null) {
        games.indexOfFirst { it.packageName == activeStagePkg }
    } else {
        -1
    }
    val activeGame = if (activeStageIndex >= 0) games[activeStageIndex] else null
    val activeConfig = activeGame?.let { appConfigs[it.packageName] } ?: SpaceAppConfig()

    val focusedApp = when (val mode = viewMode) {
        is SpaceViewMode.AppSettings -> mode.app
        is SpaceViewMode.Stage -> activeGame
        else -> null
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
        animationSpec = tween(420),
        label = "spaceAdaptiveAccent"
    )

    val parallaxTarget = if (activeStageIndex >= 0) (activeStageIndex + 1).toFloat() * 0.65f else 0f
    val smoothParallax by animateFloatAsState(
        targetValue = parallaxTarget,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "spaceShelfParallax"
    )

    val warpProgress = warpAnim.value
    val hudAlpha = (1f - warpProgress * 2.2f).coerceIn(0f, 1f)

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
        if (!appConfigs.containsKey(app.packageName)) {
            appConfigs = appConfigs + (app.packageName to SpaceAppConfigStore.load(context, app.packageName))
        }
        if (!enable && (viewMode as? SpaceViewMode.Stage)?.packageName == app.packageName) {
            val fallback = updatedGames.firstOrNull()
            viewMode = if (fallback != null) SpaceViewMode.Stage(fallback.packageName) else SpaceViewMode.Home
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
            parallaxOffset = smoothParallax,
            warpProgress = warpProgress,
            accentColor = stageAccent
        )

        AnimatedContent(
            targetState = viewMode,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = hudAlpha },
            transitionSpec = {
                (fadeIn(tween(220)) + scaleIn(initialScale = 0.985f, animationSpec = tween(220))) togetherWith
                    (fadeOut(tween(150)) + scaleOut(targetScale = 1.01f, animationSpec = tween(150)))
            },
            contentKey = { mode ->
                when (mode) {
                    SpaceViewMode.Home -> "home"
                    is SpaceViewMode.Stage -> "stage_${mode.packageName}"
                    SpaceViewMode.Library -> "library"
                    is SpaceViewMode.AppSettings -> "settings_${mode.app.packageName}"
                }
            },
            label = "spaceScreenRoute"
        ) { mode ->
            when (mode) {
                SpaceViewMode.Home, is SpaceViewMode.Stage -> {
                    val isHomeSelected = mode is SpaceViewMode.Home
                    SpaceConsoleMainShell(
                        isHomeSelected = isHomeSelected,
                        games = games,
                        selectedAppPackage = activeStagePkg,
                        activeGame = activeGame,
                        activeConfig = activeConfig,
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
                        onSelectHome = {
                            if (!isHomeSelected) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                soundEngine.play(SpaceSfx.NAV)
                                viewMode = SpaceViewMode.Home
                            }
                        },
                        onSelectGame = { game ->
                            if (activeStagePkg != game.packageName) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                soundEngine.play(SpaceSfx.NAV)
                                viewMode = SpaceViewMode.Stage(game.packageName)
                            }
                        },
                        onOpenLibrary = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            soundEngine.play(SpaceSfx.PANEL_OPEN)
                            viewMode = SpaceViewMode.Library
                        },
                        onDaemonTileClick = { triggerDaemonAction() },
                        onOpenSettings = {
                            if (activeGame != null) {
                                openAppSettings(activeGame, returnToLibrary = false)
                            }
                        },
                        onRemoveActive = {
                            if (activeGame != null) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                soundEngine.play(SpaceSfx.TOGGLE_OFF)
                                setAppTweaksEnabled(activeGame, false)
                            }
                        },
                        onStartActive = {
                            if (activeGame != null) {
                                launchWithWarp(activeGame)
                            }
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
                            viewMode = SpaceViewMode.Home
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
                            viewMode = when {
                                mode.returnToLibrary -> SpaceViewMode.Library
                                games.any { it.packageName == mode.app.packageName } -> {
                                    SpaceViewMode.Stage(mode.app.packageName)
                                }
                                else -> SpaceViewMode.Home
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SpaceConsoleMainShell(
    isHomeSelected: Boolean,
    games: List<SpaceGameItem>,
    selectedAppPackage: String?,
    activeGame: SpaceGameItem?,
    activeConfig: SpaceAppConfig,
    stageAccent: Color,
    deviceModel: String,
    socModel: String,
    kernelVersion: String,
    managerVersion: String,
    telemetry: SpaceTelemetry,
    moduleState: SpaceHomeModuleState,
    isRestartingDaemon: Boolean,
    mediaInfo: LiveMediaInfo,
    soundEnabled: Boolean,
    isLaunching: Boolean,
    palette: SpacePalette,
    onSelectHome: () -> Unit,
    onSelectGame: (SpaceGameItem) -> Unit,
    onOpenLibrary: () -> Unit,
    onDaemonTileClick: () -> Unit,
    onOpenSettings: () -> Unit,
    onRemoveActive: () -> Unit,
    onStartActive: () -> Unit,
    onToggleSound: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onExit: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        if (!isHomeSelected && activeGame != null) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val glowCenterX = constraints.maxWidth * 0.72f
                val glowCenterY = constraints.maxHeight * 0.44f
                val glowRadius = constraints.maxWidth * 0.56f

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    stageAccent.copy(alpha = 0.24f),
                                    stageAccent.copy(alpha = 0.07f),
                                    Color.Transparent
                                ),
                                center = Offset(glowCenterX, glowCenterY),
                                radius = glowRadius
                            )
                        )
                )

                AsyncImage(
                    model = activeGame.icon,
                    contentDescription = null,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .size(maxHeight * 0.90f)
                        .graphicsLayer {
                            translationX = size.width * 0.14f
                            alpha = 0.08f
                        },
                    contentScale = ContentScale.Crop
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 12.dp, end = 18.dp, top = 12.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            SpaceWideAppRail(
                modifier = Modifier
                    .width(76.dp)
                    .fillMaxHeight(),
                isHomeSelected = isHomeSelected,
                games = games,
                selectedPackage = selectedAppPackage,
                accentColor = stageAccent,
                palette = palette,
                onSelectHome = onSelectHome,
                onSelectGame = onSelectGame,
                onOpenLibrary = onOpenLibrary
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                SpaceStageTopBar(
                    isHomeSelected = isHomeSelected,
                    gameCount = games.size,
                    selectedIndex = games.indexOfFirst { it.packageName == selectedAppPackage },
                    telemetry = telemetry,
                    mediaInfo = mediaInfo,
                    accentColor = stageAccent,
                    soundEnabled = soundEnabled,
                    palette = palette,
                    onMediaPlayPause = onMediaPlayPause,
                    onMediaNext = onMediaNext,
                    onToggleSound = onToggleSound,
                    onExit = onExit
                )

                Spacer(modifier = Modifier.height(10.dp))

                if (isHomeSelected) {
                    SpaceHomeDashboard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        moduleState = moduleState,
                        isRestartingDaemon = isRestartingDaemon,
                        telemetry = telemetry,
                        deviceModel = deviceModel,
                        socModel = socModel,
                        kernelVersion = kernelVersion,
                        managerVersion = managerVersion,
                        activeAppsCount = games.size,
                        palette = palette,
                        onDaemonClick = onDaemonTileClick,
                        onOpenLibrary = onOpenLibrary
                    )
                } else {
                    SpaceAppStageContent(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        activeGame = activeGame,
                        activeConfig = activeConfig,
                        stageAccent = stageAccent,
                        deviceModel = deviceModel,
                        isLaunching = isLaunching,
                        palette = palette,
                        onStartActive = onStartActive,
                        onOpenSettings = onOpenSettings,
                        onRemoveActive = onRemoveActive
                    )
                }
            }
        }
    }
}

@Composable
private fun SpaceHomeDashboard(
    modifier: Modifier,
    moduleState: SpaceHomeModuleState,
    isRestartingDaemon: Boolean,
    telemetry: SpaceTelemetry,
    deviceModel: String,
    socModel: String,
    kernelVersion: String,
    managerVersion: String,
    activeAppsCount: Int,
    palette: SpacePalette,
    onDaemonClick: () -> Unit,
    onOpenLibrary: () -> Unit
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1.06f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SpaceHomeDaemonTile(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    state = moduleState,
                    isRestarting = isRestartingDaemon,
                    palette = palette,
                    onClick = onDaemonClick
                )

                SpaceHomeThermalTile(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    batteryTempText = moduleState.batteryTempText,
                    tempC = telemetry.tempC,
                    palette = palette
                )
            }

            SpaceHomeActiveProfileTile(
                profileName = moduleState.currentProfile,
                palette = palette
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SpaceHomeMemoryTile(
                    modifier = Modifier.weight(1f),
                    telemetry = telemetry,
                    palette = palette
                )

                SpaceHomeBatteryTile(
                    modifier = Modifier.weight(1f),
                    telemetry = telemetry,
                    palette = palette
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(0.94f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SpaceHomeDeviceSpecsCard(
                deviceModel = deviceModel,
                socModel = socModel,
                kernelVersion = kernelVersion,
                managerVersion = managerVersion,
                palette = palette
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SpaceHomeUptimeTile(
                    modifier = Modifier.weight(1f),
                    palette = palette
                )

                SpaceHomeDeckSummaryTile(
                    modifier = Modifier.weight(0.85f),
                    activeAppsCount = activeAppsCount,
                    palette = palette,
                    onClick = onOpenLibrary
                )
            }
        }
    }
}

@Composable
private fun SpaceHomeDaemonTile(
    modifier: Modifier,
    state: SpaceHomeModuleState,
    isRestarting: Boolean,
    palette: SpacePalette,
    onClick: () -> Unit
) {
    val isAlive = state.daemonPid != null && !isRestarting && state.isRootGranted
    val interactionSource = remember { MutableInteractionSource() }
    val scaleMod = pressScale(interactionSource, 0.965f)
    val scheme = MaterialTheme.colorScheme

    val containerColor by animateColorAsState(
        targetValue = when {
            state.isChecking || isRestarting -> palette.panelHigh
            !state.isRootGranted -> scheme.errorContainer.copy(alpha = 0.85f)
            isAlive -> palette.primaryContainer.copy(alpha = 0.85f)
            state.isRebootRequired -> scheme.tertiaryContainer.copy(alpha = 0.85f)
            else -> scheme.errorContainer.copy(alpha = 0.85f)
        },
        animationSpec = tween(220),
        label = "spaceDaemonContainer"
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            state.isChecking || isRestarting -> palette.onSurfaceVariant
            !state.isRootGranted -> scheme.onErrorContainer
            isAlive -> palette.onPrimaryContainer
            state.isRebootRequired -> scheme.onTertiaryContainer
            else -> scheme.onErrorContainer
        },
        animationSpec = tween(220),
        label = "spaceDaemonContent"
    )
    val statusText = when {
        state.isChecking -> "CHECKING"
        isRestarting -> "STARTING"
        !state.isRootGranted -> "NO ROOT"
        isAlive -> "ALIVE"
        state.isRebootRequired -> stringResource(R.string.dialog_reboot_required_title)
        !state.isModuleInstalled -> stringResource(R.string.home_core_module_inactive)
        else -> "SLEEP"
    }
    val cleanPid = state.daemonPid?.takeIf { it.all(Char::isDigit) }

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(22.dp),
        color = containerColor,
        contentColor = contentColor,
        modifier = modifier
            .then(scaleMod)
            .animateContentSize(animationSpec = spring())
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            when {
                state.isChecking || isRestarting -> CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = contentColor,
                    strokeWidth = 2.4.dp
                )
                isAlive -> Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(24.dp)
                )
                state.isRebootRequired -> Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(24.dp)
                )
                !state.isRootGranted || !state.isModuleInstalled -> Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(24.dp)
                )
                else -> Icon(
                    imageVector = Icons.Rounded.HourglassEmpty,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Black,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isAlive && cleanPid != null) "PID: $cleanPid" else "Ketuk untuk kelola",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Medium,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = contentColor.copy(alpha = 0.82f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SpaceHomeThermalTile(
    modifier: Modifier,
    batteryTempText: String,
    tempC: Float,
    palette: SpacePalette
) {
    val resolvedCelsius = remember(batteryTempText, tempC) {
        val normalized = batteryTempText.replace(',', '.')
        Regex("""-?\d+(\.\d+)?""").find(normalized)?.value?.toFloatOrNull()
            ?: if (tempC > 0f) tempC else 35f
    }
    val progressTarget = ((resolvedCelsius - 25f) / 25f).coerceIn(0.08f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = progressTarget,
        animationSpec = spring(stiffness = 300f),
        label = "spaceThermalProgress"
    )
    val scheme = MaterialTheme.colorScheme
    val thermalAccent by animateColorAsState(
        targetValue = when {
            resolvedCelsius >= 44f -> scheme.error
            resolvedCelsius >= 40f -> scheme.tertiary
            else -> palette.primary
        },
        label = "spaceThermalAccent"
    )
    val stateLabel = when {
        resolvedCelsius >= 44f -> "Tinggi"
        resolvedCelsius >= 40f -> "Hangat"
        else -> "Normal"
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(palette.panelHigh)
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(22.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Thermal",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = palette.onSurfaceVariant,
                maxLines = 1
            )
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(thermalAccent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Thermostat,
                    contentDescription = null,
                    tint = thermalAccent,
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            OdometerNumber(
                value = batteryTempText,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 24.sp,
                    lineHeight = 28.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.6).sp
                ),
                color = palette.onSurface
            )
            Text(
                text = stateLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = thermalAccent,
                maxLines = 1
            )
        }

        SpaceWavyThermalBar(
            progress = animatedProgress,
            activeColor = thermalAccent,
            trackColor = thermalAccent.copy(alpha = 0.22f),
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
        )
    }
}

@Composable
private fun SpaceHomeActiveProfileTile(
    profileName: String,
    palette: SpacePalette
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(palette.panelHigh)
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(20.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(palette.primary.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Speed,
                contentDescription = null,
                tint = palette.primary,
                modifier = Modifier.size(18.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = "Profil aktif",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Medium,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = palette.primary,
                maxLines = 1
            )
            AnimatedContent(
                targetState = profileName,
                transitionSpec = {
                    (fadeIn(tween(180)) + slideInVertically { it / 3 }) togetherWith
                        (fadeOut(tween(140)) + slideOutVertically { -it / 3 })
                },
                label = "spaceHomeProfileTransition"
            ) { target ->
                Text(
                    text = target,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = palette.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SpaceHomeMemoryTile(
    modifier: Modifier,
    telemetry: SpaceTelemetry,
    palette: SpacePalette
) {
    val animatedRam by animateFloatAsState(
        targetValue = telemetry.ramPercent.coerceIn(0.05f, 1f),
        animationSpec = spring(stiffness = 320f),
        label = "spaceRamProgress"
    )
    val ramValueText = remember(telemetry.ramUsedGb, telemetry.ramTotalGb) {
        String.format(Locale.US, "%.1f / %.1f GB", telemetry.ramUsedGb, telemetry.ramTotalGb)
    }
    val usedPct = (telemetry.ramPercent * 100f).toInt().coerceIn(0, 100)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(palette.panelHigh)
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(22.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Memori RAM",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = palette.primary,
                maxLines = 1
            )
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(palette.primary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Memory,
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        OdometerNumber(
            value = ramValueText,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = palette.onSurface
        )

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(palette.primary.copy(alpha = 0.18f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedRam)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(palette.primary)
                )
            }
            Text(
                text = "$usedPct% terpakai",
                style = MaterialTheme.typography.labelSmall.copy(
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = palette.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SpaceHomeBatteryTile(
    modifier: Modifier,
    telemetry: SpaceTelemetry,
    palette: SpacePalette
) {
    val scheme = MaterialTheme.colorScheme
    val animatedLevel by animateFloatAsState(
        targetValue = (telemetry.batteryPct / 100f).coerceIn(0.05f, 1f),
        animationSpec = spring(stiffness = 320f),
        label = "spaceBatteryProgress"
    )
    val accent = when {
        telemetry.isCharging -> scheme.tertiary
        telemetry.batteryPct <= 20 -> scheme.error
        else -> palette.primary
    }
    val subText = remember(telemetry.isCharging, telemetry.batteryVoltageV) {
        val stateLabel = if (telemetry.isCharging) "Charging" else "Discharging"
        if (telemetry.batteryVoltageV > 0f) {
            String.format(Locale.US, "%s • %.2f V", stateLabel, telemetry.batteryVoltageV)
        } else {
            stateLabel
        }
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(palette.panelHigh)
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(22.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Baterai",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = accent,
                maxLines = 1
            )
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (telemetry.isCharging) {
                        Icons.Rounded.BatteryChargingFull
                    } else {
                        Icons.Rounded.BatteryStd
                    },
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        OdometerNumber(
            value = "${telemetry.batteryPct}%",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = palette.onSurface
        )

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.18f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedLevel)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(accent)
                )
            }
            Text(
                text = subText,
                style = MaterialTheme.typography.labelSmall.copy(
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = palette.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SpaceHomeDeviceSpecsCard(
    deviceModel: String,
    socModel: String,
    kernelVersion: String,
    managerVersion: String,
    palette: SpacePalette
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(palette.panelHigh)
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(22.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SpaceHomeSpecRow(
            label = "Model perangkat",
            value = deviceModel,
            icon = Icons.Rounded.Devices,
            palette = palette
        )
        SpaceHomeSpecRow(
            label = "SoC",
            value = socModel,
            icon = Icons.Rounded.Hub,
            palette = palette
        )
        SpaceHomeSpecRow(
            label = "Versi kernel",
            value = kernelVersion,
            icon = Icons.Rounded.Layers,
            palette = palette
        )
        SpaceHomeSpecRow(
            label = "Versi manajer",
            value = managerVersion,
            icon = Icons.Rounded.Verified,
            palette = palette
        )
    }
}

@Composable
private fun SpaceHomeSpecRow(
    label: String,
    value: String,
    icon: ImageVector,
    palette: SpacePalette
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(palette.primary.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.primary,
                modifier = Modifier.size(17.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Medium,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = palette.primary,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = palette.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SpaceHomeUptimeTile(
    modifier: Modifier,
    palette: SpacePalette
) {
    var uptimeText by remember { mutableStateOf(formatSpaceUptime()) }

    LaunchedEffect(Unit) {
        while (isActive) {
            uptimeText = formatSpaceUptime()
            delay(1000L)
        }
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(palette.panelHigh)
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(22.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(palette.primary.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Schedule,
                contentDescription = null,
                tint = palette.primary,
                modifier = Modifier.size(18.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "Waktu aktif",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Medium,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = palette.primary,
                maxLines = 1
            )
            OdometerNumber(
                value = uptimeText,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = palette.onSurface
            )
        }
    }
}

@Composable
private fun SpaceHomeDeckSummaryTile(
    modifier: Modifier,
    activeAppsCount: Int,
    palette: SpacePalette,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .then(pressScale(source, 0.96f))
            .clip(RoundedCornerShape(22.dp))
            .background(palette.panelHigh)
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(22.dp))
            .clickable(
                interactionSource = source,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(palette.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Apps,
                contentDescription = null,
                tint = palette.onPrimaryContainer,
                modifier = Modifier.size(18.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "Game Deck",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Medium,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = palette.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = "$activeAppsCount App",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = palette.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SpaceWavyThermalBar(
    progress: Float,
    activeColor: Color,
    trackColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val strokeWidth = 2.8.dp.toPx()
        val halfStroke = strokeWidth / 2f
        val centerY = size.height / 2f
        val usableWidth = (size.width - strokeWidth).coerceAtLeast(1f)
        val clamped = progress.coerceIn(0f, 1f)
        val activeEnd = halfStroke + usableWidth * clamped
        val waveLength = 13.dp.toPx()
        val amplitude = 2.1.dp.toPx()

        if (activeEnd < size.width - halfStroke) {
            val trackStart = (activeEnd + 4.dp.toPx()).coerceAtMost(size.width - halfStroke)
            drawLine(
                color = trackColor,
                start = Offset(trackStart, centerY),
                end = Offset(size.width - halfStroke, centerY),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
        }

        if (clamped > 0f) {
            val wavePath = Path()
            var x = halfStroke
            var isFirst = true
            while (x <= activeEnd) {
                val angle = ((x - halfStroke) / waveLength) * 2f * PI.toFloat()
                val y = centerY + sin(angle) * amplitude
                if (isFirst) {
                    wavePath.moveTo(x, y)
                    isFirst = false
                } else {
                    wavePath.lineTo(x, y)
                }
                x += 2f
            }
            val endAngle = ((activeEnd - halfStroke) / waveLength) * 2f * PI.toFloat()
            wavePath.lineTo(activeEnd, centerY + sin(endAngle) * amplitude)

            drawPath(
                path = wavePath,
                color = activeColor,
                style = Stroke(
                    width = strokeWidth,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
    }
}

@Composable
private fun SpaceAppStageContent(
    modifier: Modifier,
    activeGame: SpaceGameItem?,
    activeConfig: SpaceAppConfig,
    stageAccent: Color,
    deviceModel: String,
    isLaunching: Boolean,
    palette: SpacePalette,
    onStartActive: () -> Unit,
    onOpenSettings: () -> Unit,
    onRemoveActive: () -> Unit
) {
    BoxWithConstraints(modifier = modifier) {
        val stageHeight = maxHeight
        val stageWidth = maxWidth
        val showcaseSize = minOf(stageHeight * 0.52f, stageWidth * 0.25f)
            .coerceIn(108.dp, 178.dp)

        AnimatedContent(
            targetState = activeGame,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                val enter = fadeIn(tween(240)) +
                    slideInHorizontally(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ) { width -> width / 12 } +
                    scaleIn(
                        initialScale = 0.96f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                val exit = fadeOut(tween(140)) +
                    slideOutHorizontally(tween(180)) { width -> -width / 16 } +
                    scaleOut(targetScale = 0.97f, animationSpec = tween(150))
                enter togetherWith exit
            },
            contentKey = { it?.packageName },
            label = "spaceStageSwap"
        ) { game ->
            if (game != null) {
                val onAccent = if (stageAccent.luminance() > 0.48f) {
                    Color(0xFF0A0F18)
                } else {
                    Color(0xFFF7F9FC)
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    SpaceHeroShowcaseCard(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 22.dp, bottom = 52.dp),
                        game = game,
                        size = showcaseSize,
                        accentColor = stageAccent,
                        palette = palette
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomStart)
                            .padding(start = 2.dp, end = 4.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SpaceStatusChip(
                                    text = if (activeConfig.isManualProfile) {
                                        "Manual • ${activeConfig.profileSummary}"
                                    } else {
                                        "Profile: Otomatis"
                                    },
                                    accentColor = stageAccent,
                                    highlighted = activeConfig.isManualProfile,
                                    palette = palette
                                )
                                SpaceStatusChip(
                                    text = activeConfig.rrSummary,
                                    accentColor = stageAccent,
                                    highlighted = activeConfig.refreshRate != SpaceRefreshRate.AUTO,
                                    palette = palette
                                )
                            }

                            Text(
                                text = game.label,
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontSize = 30.sp,
                                    lineHeight = 34.sp,
                                    letterSpacing = (-0.5).sp
                                ),
                                fontWeight = FontWeight.Black,
                                color = palette.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Text(
                                text = "$deviceModel • ${game.packageName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val startSource = remember { MutableInteractionSource() }
                            Surface(
                                modifier = Modifier
                                    .height(46.dp)
                                    .then(pressScale(startSource, 0.95f, !isLaunching))
                                    .clip(RoundedCornerShape(15.dp))
                                    .clickable(
                                        interactionSource = startSource,
                                        indication = null,
                                        enabled = !isLaunching,
                                        onClick = onStartActive
                                    ),
                                shape = RoundedCornerShape(15.dp),
                                color = stageAccent
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 20.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.RocketLaunch,
                                        contentDescription = null,
                                        tint = onAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Mulai",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = onAccent,
                                        maxLines = 1
                                    )
                                }
                            }

                            val settingsSource = remember { MutableInteractionSource() }
                            Surface(
                                modifier = Modifier
                                    .height(46.dp)
                                    .then(pressScale(settingsSource, 0.95f))
                                    .clip(RoundedCornerShape(15.dp))
                                    .border(
                                        width = 1.dp,
                                        color = Color.White.copy(alpha = 0.08f),
                                        shape = RoundedCornerShape(15.dp)
                                    )
                                    .clickable(
                                        interactionSource = settingsSource,
                                        indication = null,
                                        onClick = onOpenSettings
                                    ),
                                shape = RoundedCornerShape(15.dp),
                                color = palette.panelHigh
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 15.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Settings,
                                        contentDescription = null,
                                        tint = palette.onSurface,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Pengaturan",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.onSurface,
                                        maxLines = 1
                                    )
                                }
                            }

                            SpaceTonalIconButton(
                                icon = Icons.Rounded.DeleteOutline,
                                contentDescription = "Hapus dari Deck",
                                containerColor = palette.panelHigh,
                                contentColor = palette.onSurfaceVariant,
                                size = 46.dp,
                                iconSize = 19.dp,
                                onClick = onRemoveActive
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpaceHeroShowcaseCard(
    modifier: Modifier,
    game: SpaceGameItem,
    size: Dp,
    accentColor: Color,
    palette: SpacePalette
) {
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .graphicsLayer { rotationZ = -6f }
                .clip(RoundedCornerShape(size * 0.28f))
                .background(accentColor.copy(alpha = 0.14f))
                .border(
                    width = 1.dp,
                    color = accentColor.copy(alpha = 0.28f),
                    shape = RoundedCornerShape(size * 0.28f)
                )
        )

        Box(
            modifier = Modifier
                .size(size * 0.90f)
                .clip(RoundedCornerShape(size * 0.24f))
                .background(palette.panelHighest)
                .border(
                    width = 1.2.dp,
                    color = Color.White.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(size * 0.24f)
                ),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = game.icon,
                contentDescription = game.label,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(size * 0.06f)
                    .clip(RoundedCornerShape(size * 0.20f)),
                contentScale = ContentScale.Crop
            )
        }
    }
}

@Composable
private fun SpaceWideAppRail(
    modifier: Modifier,
    isHomeSelected: Boolean,
    games: List<SpaceGameItem>,
    selectedPackage: String?,
    accentColor: Color,
    palette: SpacePalette,
    onSelectHome: () -> Unit,
    onSelectGame: (SpaceGameItem) -> Unit,
    onOpenLibrary: () -> Unit
) {
    Surface(
        modifier = modifier.border(
            width = 1.dp,
            color = Color.White.copy(alpha = 0.06f),
            shape = RoundedCornerShape(24.dp)
        ),
        shape = RoundedCornerShape(24.dp),
        color = palette.panel
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            SpaceRailSystemItem(
                icon = Icons.Rounded.Home,
                contentDescription = "Home",
                selected = isHomeSelected,
                accentColor = palette.primary,
                palette = palette,
                onClick = onSelectHome
            )

            Spacer(modifier = Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .width(30.dp)
                    .height(1.dp)
                    .background(Color.White.copy(alpha = 0.10f))
            )

            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                itemsIndexed(games, key = { _, item -> item.packageName }) { _, game ->
                    SpaceWideRailAppIcon(
                        game = game,
                        selected = !isHomeSelected && selectedPackage == game.packageName,
                        accentColor = accentColor,
                        onClick = { onSelectGame(game) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            SpaceTonalIconButton(
                icon = Icons.Rounded.Apps,
                contentDescription = "Library",
                containerColor = palette.panelHigh,
                contentColor = palette.primary,
                size = 46.dp,
                iconSize = 21.dp,
                onClick = onOpenLibrary
            )
        }
    }
}

@Composable
private fun SpaceRailSystemItem(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    accentColor: Color,
    palette: SpacePalette,
    onClick: () -> Unit
) {
    val indicatorHeight by animateDpAsState(
        targetValue = if (selected) 22.dp else 0.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "railHomeIndicator"
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) accentColor.copy(alpha = 0.24f) else palette.panelHigh,
        animationSpec = tween(180),
        label = "railHomeBg"
    )
    val iconColor by animateColorAsState(
        targetValue = if (selected) accentColor else palette.onSurfaceVariant,
        animationSpec = tween(180),
        label = "railHomeTint"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) accentColor.copy(alpha = 0.65f) else Color.Transparent,
        animationSpec = tween(180),
        label = "railHomeBorder"
    )
    val source = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .then(pressScale(source, 0.92f))
            .clickable(
                interactionSource = source,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        if (indicatorHeight > 1.dp) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(3.5.dp)
                    .height(indicatorHeight)
                    .clip(CircleShape)
                    .background(accentColor)
            )
        }

        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(bgColor)
                .border(1.dp, borderColor, RoundedCornerShape(15.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconColor,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun SpaceWideRailAppIcon(
    game: SpaceGameItem,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    val indicatorHeight by animateDpAsState(
        targetValue = if (selected) 22.dp else 0.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "railIndicatorHeight"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.05f else 0.95f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "railIconScale"
    )
    val plateColor by animateColorAsState(
        targetValue = if (selected) accentColor.copy(alpha = 0.22f) else Color.Transparent,
        animationSpec = tween(180),
        label = "railIconPlate"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) accentColor.copy(alpha = 0.65f) else Color.Transparent,
        animationSpec = tween(180),
        label = "railIconBorder"
    )
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .then(pressScale(interactionSource, 0.92f))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        if (indicatorHeight > 1.dp) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(3.5.dp)
                    .height(indicatorHeight)
                    .clip(CircleShape)
                    .background(accentColor)
            )
        }

        Box(
            modifier = Modifier
                .size(48.dp)
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                }
                .clip(RoundedCornerShape(15.dp))
                .background(plateColor)
                .border(1.dp, borderColor, RoundedCornerShape(15.dp)),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = game.icon,
                contentDescription = game.label,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp)),
                contentScale = ContentScale.Crop
            )
        }
    }
}

@Composable
private fun SpaceStageTopBar(
    isHomeSelected: Boolean,
    gameCount: Int,
    selectedIndex: Int,
    telemetry: SpaceTelemetry,
    mediaInfo: LiveMediaInfo,
    accentColor: Color,
    soundEnabled: Boolean,
    palette: SpacePalette,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onToggleSound: () -> Unit,
    onExit: () -> Unit
) {
    val hasMedia = mediaInfo.title.isNotEmpty() || mediaInfo.isPlaying

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Lumina Space",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 24.sp,
                    lineHeight = 28.sp,
                    letterSpacing = (-0.5).sp
                ),
                fontWeight = FontWeight.Black,
                color = palette.onSurface,
                maxLines = 1
            )
            if (!isHomeSelected && gameCount > 0 && selectedIndex >= 0) {
                Surface(
                    shape = CircleShape,
                    color = palette.panelHigh
                ) {
                    Text(
                        text = "${selectedIndex + 1}/$gameCount",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AnimatedVisibility(
                visible = hasMedia,
                enter = fadeIn(tween(200)) + scaleIn(initialScale = 0.92f),
                exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.92f)
            ) {
                SpaceFloatingMediaPill(
                    media = mediaInfo,
                    accentColor = accentColor,
                    palette = palette,
                    onPlayPause = onMediaPlayPause,
                    onNext = onMediaNext
                )
            }

            Surface(
                shape = CircleShape,
                color = palette.panel
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = telemetry.timeText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.onSurface,
                        maxLines = 1
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BatteryStd,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "${telemetry.batteryPct}%",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = palette.onSurface,
                            maxLines = 1
                        )
                    }
                    if (telemetry.tempC > 0f) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeviceThermostat,
                                contentDescription = null,
                                tint = palette.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = String.format(Locale.US, "%.0f°C", telemetry.tempC),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = palette.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            SpaceTonalIconButton(
                icon = if (soundEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                contentDescription = "Suara UI",
                containerColor = palette.panel,
                contentColor = if (soundEnabled) accentColor else palette.onSurfaceVariant,
                size = 34.dp,
                iconSize = 17.dp,
                onClick = onToggleSound
            )

            SpaceTonalIconButton(
                icon = Icons.Rounded.PowerSettingsNew,
                contentDescription = "Keluar",
                containerColor = palette.panel,
                contentColor = palette.onSurfaceVariant,
                size = 34.dp,
                iconSize = 17.dp,
                onClick = onExit
            )
        }
    }
}

@Composable
private fun SpaceFloatingMediaPill(
    media: LiveMediaInfo,
    accentColor: Color,
    palette: SpacePalette,
    onPlayPause: () -> Unit,
    onNext: () -> Unit
) {
    var displayedPosMs by remember(media.positionMs, media.title) {
        mutableLongStateOf(media.positionMs)
    }

    LaunchedEffect(media.isPlaying, media.positionMs, media.durationMs) {
        displayedPosMs = media.positionMs
        if (media.isPlaying && media.durationMs > 0L) {
            while (isActive && displayedPosMs < media.durationMs) {
                delay(1000L)
                displayedPosMs = (displayedPosMs + 1000L).coerceAtMost(media.durationMs)
            }
        }
    }

    val progress = if (media.durationMs > 0L) {
        (displayedPosMs.toFloat() / media.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val artBitmap = remember(media.albumArt) {
        media.albumArt?.takeIf { !it.isRecycled }?.asImageBitmap()
    }

    Surface(
        modifier = Modifier.widthIn(min = 160.dp, max = 236.dp),
        shape = RoundedCornerShape(17.dp),
        color = palette.panelHigh
    ) {
        Column {
            Row(
                modifier = Modifier.padding(start = 6.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(palette.panel),
                    contentAlignment = Alignment.Center
                ) {
                    if (artBitmap != null) {
                        Image(
                            bitmap = artBitmap,
                            contentDescription = media.title,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                Text(
                    text = media.title.ifEmpty { "Media" },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                SpaceTonalIconButton(
                    icon = if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Putar atau Jeda",
                    containerColor = accentColor.copy(alpha = 0.22f),
                    contentColor = accentColor,
                    size = 26.dp,
                    iconSize = 15.dp,
                    onClick = onPlayPause
                )

                SpaceTonalIconButton(
                    icon = Icons.Rounded.SkipNext,
                    contentDescription = "Berikutnya",
                    containerColor = Color.Transparent,
                    contentColor = palette.onSurfaceVariant,
                    size = 24.dp,
                    iconSize = 15.dp,
                    onClick = onNext
                )
            }

            if (media.durationMs > 0L) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(palette.panel)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .fillMaxHeight()
                            .background(accentColor)
                    )
                }
            }
        }
    }
}

@Composable
private fun SpaceStatusChip(
    text: String,
    accentColor: Color,
    highlighted: Boolean,
    palette: SpacePalette
) {
    Surface(
        shape = CircleShape,
        color = if (highlighted) accentColor.copy(alpha = 0.20f) else palette.panelHigh
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (highlighted) accentColor else palette.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun SpaceFullScreenLibrary(
    allApps: List<SpaceGameItem>,
    activePackages: Set<String>,
    appConfigs: Map<String, SpaceAppConfig>,
    accentColor: Color,
    palette: SpacePalette,
    onSelectApp: (SpaceGameItem) -> Unit,
    onBack: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(SpaceLibraryFilter.ALL) }

    val filtered = remember(allApps, activePackages, query, filter) {
        allApps.filter { app ->
            val matchFilter = when (filter) {
                SpaceLibraryFilter.ALL -> true
                SpaceLibraryFilter.ACTIVE -> activePackages.contains(app.packageName)
                SpaceLibraryFilter.GAMES -> app.isGame
            }
            val matchQuery = query.isBlank() ||
                app.label.contains(query, ignoreCase = true) ||
                app.packageName.contains(query, ignoreCase = true)
            matchFilter && matchQuery
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD605070E))
            .padding(horizontal = 18.dp, vertical = 12.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SpaceTonalIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Kembali",
                    containerColor = palette.panelHigh,
                    contentColor = palette.onSurface,
                    size = 36.dp,
                    iconSize = 19.dp,
                    onClick = onBack
                )

                Column {
                    Text(
                        text = "Library",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.onSurface,
                        maxLines = 1
                    )
                    Text(
                        text = "${filtered.size} aplikasi • ${activePackages.size} aktif",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.onSurfaceVariant,
                        maxLines = 1
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(palette.panelHigh)
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    SpaceLibraryFilter.entries.forEach { tab ->
                        val selected = tab == filter
                        val bg by animateColorAsState(
                            targetValue = if (selected) accentColor.copy(alpha = 0.24f) else Color.Transparent,
                            animationSpec = tween(180),
                            label = "libFilterBg"
                        )
                        val fg by animateColorAsState(
                            targetValue = if (selected) accentColor else palette.onSurfaceVariant,
                            animationSpec = tween(180),
                            label = "libFilterFg"
                        )
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(bg)
                                .clickable { filter = tab }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = fg,
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                Surface(
                    modifier = Modifier.widthIn(min = 175.dp, max = 240.dp),
                    shape = CircleShape,
                    color = palette.panelHigh
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = palette.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            if (query.isEmpty()) {
                                Text(
                                    text = "Cari aplikasi...",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            BasicTextField(
                                value = query,
                                onValueChange = { query = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = palette.onSurface,
                                    fontSize = 13.sp
                                ),
                                cursorBrush = SolidColor(accentColor),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (query.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Hapus pencarian",
                                tint = palette.onSurfaceVariant,
                                modifier = Modifier
                                    .size(15.dp)
                                    .clickable { query = "" }
                            )
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Tidak ada aplikasi yang cocok",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onSurfaceVariant
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 188.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 8.dp)
                ) {
                    items(filtered, key = { it.packageName }) { app ->
                        val inDeck = activePackages.contains(app.packageName)
                        val cfg = appConfigs[app.packageName]
                        SpaceLibraryGridCard(
                            app = app,
                            inDeck = inDeck,
                            config = cfg,
                            accentColor = accentColor,
                            palette = palette,
                            onClick = { onSelectApp(app) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpaceLibraryGridCard(
    app: SpaceGameItem,
    inDeck: Boolean,
    config: SpaceAppConfig?,
    accentColor: Color,
    palette: SpacePalette,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val bgColor = if (inDeck) accentColor.copy(alpha = 0.14f) else palette.panelHigh
    val borderColor = if (inDeck) accentColor.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.05f)
    val subtitle = if (inDeck) {
        val prof = config?.profileSummary ?: "Otomatis"
        val rr = config?.rrSummary ?: "RR Default"
        "$prof • $rr"
    } else {
        app.packageName
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .then(pressScale(interactionSource, 0.96f))
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, borderColor, RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        shape = RoundedCornerShape(18.dp),
        color = bgColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AsyncImage(
                model = app.icon,
                contentDescription = app.label,
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp)),
                contentScale = ContentScale.Crop
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (inDeck) accentColor else palette.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (inDeck) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.24f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun SpaceTonalIconButton(
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color,
    contentColor: Color,
    size: Dp,
    iconSize: Dp = 19.dp,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val buttonScale = pressScale(interactionSource, 0.9f)

    Surface(
        modifier = Modifier
            .size(size)
            .then(buttonScale)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        shape = CircleShape,
        color = containerColor
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = contentColor,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

internal fun spaceConnectedShape(
    index: Int,
    count: Int,
    outerRadius: Dp,
    innerRadius: Dp
): Shape {
    return when {
        count <= 1 -> RoundedCornerShape(outerRadius)
        index <= 0 -> RoundedCornerShape(
            topStart = outerRadius,
            bottomStart = outerRadius,
            topEnd = innerRadius,
            bottomEnd = innerRadius
        )
        index >= count - 1 -> RoundedCornerShape(
            topStart = innerRadius,
            bottomStart = innerRadius,
            topEnd = outerRadius,
            bottomEnd = outerRadius
        )
        else -> RoundedCornerShape(innerRadius)
    }
}

private fun extractDominantAccent(drawable: Drawable?, fallback: Color): Color {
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

private fun readSpaceTelemetry(context: Context): SpaceTelemetry {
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

private suspend fun checkSpaceRootAccess(): Boolean {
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

private fun formatSpaceUptime(): String {
    val totalSec = (SystemClock.elapsedRealtime() / 1000L).coerceAtLeast(0L)
    val hours = totalSec / 3600L
    val minutes = (totalSec % 3600L) / 60L
    val seconds = totalSec % 60L
    return "${hours}h ${minutes}m ${seconds}s"
}

private fun loadLaunchableApps(context: Context): List<SpaceGameItem> {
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

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

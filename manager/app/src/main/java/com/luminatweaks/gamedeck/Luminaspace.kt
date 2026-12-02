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
import androidx.compose.animation.slideInVertically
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HourglassEmpty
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
import androidx.compose.ui.text.style.TextAlign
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
    data object UnifiedHome : SpaceViewMode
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
    var viewMode by remember { mutableStateOf<SpaceViewMode>(SpaceViewMode.UnifiedHome) }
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
                viewMode = if (mode.returnToLibrary) SpaceViewMode.Library else SpaceViewMode.UnifiedHome
            }
            SpaceViewMode.Library -> {
                soundEngine.play(SpaceSfx.PANEL_CLOSE)
                viewMode = SpaceViewMode.UnifiedHome
            }
            SpaceViewMode.UnifiedHome -> onBack()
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
        animationSpec = tween(420),
        label = "spaceAdaptiveAccent"
    )

    val smoothParallax by animateFloatAsState(
        targetValue = safeIndex.toFloat() * 0.65f,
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
                    SpaceViewMode.UnifiedHome -> "unified_home"
                    SpaceViewMode.Library -> "library"
                    is SpaceViewMode.AppSettings -> "settings_${mode.app.packageName}"
                }
            },
            label = "spaceScreenRoute"
        ) { mode ->
            when (mode) {
                SpaceViewMode.UnifiedHome -> {
                    SpaceUnifiedConsoleHome(
                        games = games,
                        selectedIndex = safeIndex,
                        appConfigs = appConfigs,
                        accentCache = accentCache,
                        stageAccent = stageAccent,
                        deviceModel = deviceModel,
                        socModel = socModel,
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
                            viewMode = SpaceViewMode.UnifiedHome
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
                            viewMode = if (mode.returnToLibrary) SpaceViewMode.Library else SpaceViewMode.UnifiedHome
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SpaceUnifiedConsoleHome(
    games: List<SpaceGameItem>,
    selectedIndex: Int,
    appConfigs: Map<String, SpaceAppConfig>,
    accentCache: Map<String, Color>,
    stageAccent: Color,
    deviceModel: String,
    socModel: String,
    managerVersion: String,
    telemetry: SpaceTelemetry,
    moduleState: SpaceHomeModuleState,
    isRestartingDaemon: Boolean,
    mediaInfo: LiveMediaInfo,
    soundEnabled: Boolean,
    isLaunching: Boolean,
    palette: SpacePalette,
    onSelectIndex: (Int) -> Unit,
    onLaunchGame: (SpaceGameItem) -> Unit,
    onOpenSettings: (SpaceGameItem) -> Unit,
    onRemoveGame: (SpaceGameItem) -> Unit,
    onOpenLibrary: () -> Unit,
    onDaemonClick: () -> Unit,
    onToggleSound: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onExit: () -> Unit
) {
    val shelfListState = rememberLazyListState()

    LaunchedEffect(selectedIndex, games.size) {
        if (games.isNotEmpty() && selectedIndex in games.indices) {
            shelfListState.animateScrollToItem(selectedIndex)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val glowCenterX = constraints.maxWidth * 0.36f
            val glowCenterY = constraints.maxHeight * 0.28f
            val glowRadius = constraints.maxWidth * 0.62f

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                stageAccent.copy(alpha = 0.22f),
                                stageAccent.copy(alpha = 0.06f),
                                Color.Transparent
                            ),
                            center = Offset(glowCenterX, glowCenterY),
                            radius = glowRadius
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SpaceUnifiedTopBar(
                gameCount = games.size,
                telemetry = telemetry,
                mediaInfo = mediaInfo,
                accentColor = stageAccent,
                soundEnabled = soundEnabled,
                palette = palette,
                onOpenLibrary = onOpenLibrary,
                onMediaPlayPause = onMediaPlayPause,
                onMediaNext = onMediaNext,
                onToggleSound = onToggleSound,
                onExit = onExit
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.57f)
            ) {
                if (games.isEmpty()) {
                    SpaceEmptyShelfCard(
                        accentColor = stageAccent,
                        palette = palette,
                        onOpenLibrary = onOpenLibrary
                    )
                } else {
                    LazyRow(
                        state = shelfListState,
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(end = 6.dp)
                    ) {
                        itemsIndexed(games, key = { _, item -> item.packageName }) { index, game ->
                            val isSelected = index == selectedIndex
                            val cardAccent = accentCache[game.packageName] ?: palette.primary
                            val config = appConfigs[game.packageName] ?: SpaceAppConfig()

                            SpaceConsoleAppCard(
                                game = game,
                                config = config,
                                selected = isSelected,
                                accentColor = cardAccent,
                                isLaunching = isLaunching,
                                palette = palette,
                                onSelect = { onSelectIndex(index) },
                                onStart = { onLaunchGame(game) },
                                onSettings = { onOpenSettings(game) },
                                onRemove = { onRemoveGame(game) }
                            )
                        }

                        item(key = "shelf_add_library") {
                            SpaceShelfLibraryCard(
                                accentColor = stageAccent,
                                palette = palette,
                                onClick = onOpenLibrary
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.43f),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SpaceBentoDaemonCard(
                    modifier = Modifier
                        .weight(0.92f)
                        .fillMaxHeight(),
                    state = moduleState,
                    isRestarting = isRestartingDaemon,
                    palette = palette,
                    onClick = onDaemonClick
                )

                SpaceBentoThermalCard(
                    modifier = Modifier
                        .weight(1.04f)
                        .fillMaxHeight(),
                    batteryTempText = moduleState.batteryTempText,
                    tempC = telemetry.tempC,
                    palette = palette
                )

                SpaceBentoProfileSystemCard(
                    modifier = Modifier
                        .weight(1.18f)
                        .fillMaxHeight(),
                    profileName = moduleState.currentProfile,
                    deviceModel = deviceModel,
                    socModel = socModel,
                    managerVersion = managerVersion,
                    accentColor = stageAccent,
                    palette = palette
                )

                SpaceBentoMemoryCard(
                    modifier = Modifier
                        .weight(0.96f)
                        .fillMaxHeight(),
                    telemetry = telemetry,
                    palette = palette
                )

                SpaceBentoBatteryCard(
                    modifier = Modifier
                        .weight(0.96f)
                        .fillMaxHeight(),
                    telemetry = telemetry,
                    palette = palette
                )
            }
        }
    }
}

@Composable
private fun SpaceConsoleAppCard(
    game: SpaceGameItem,
    config: SpaceAppConfig,
    selected: Boolean,
    accentColor: Color,
    isLaunching: Boolean,
    palette: SpacePalette,
    onSelect: () -> Unit,
    onStart: () -> Unit,
    onSettings: () -> Unit,
    onRemove: () -> Unit
) {
    val cardWidth by animateDpAsState(
        targetValue = if (selected) 364.dp else 132.dp,
        animationSpec = spring(
            dampingRatio = 0.84f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "consoleCardWidth"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) accentColor.copy(alpha = 0.58f) else Color.White.copy(alpha = 0.07f),
        animationSpec = tween(220),
        label = "consoleCardBorder"
    )
    val containerColor by animateColorAsState(
        targetValue = if (selected) palette.panelHighest else palette.panelHigh,
        animationSpec = tween(220),
        label = "consoleCardContainer"
    )
    val onAccent = if (accentColor.luminance() > 0.48f) Color(0xFF0A0F18) else Color(0xFFF7F9FC)
    val cardSource = remember { MutableInteractionSource() }

    Surface(
        modifier = Modifier
            .width(cardWidth)
            .fillMaxHeight()
            .then(if (!selected) pressScale(cardSource, 0.96f) else Modifier)
            .clip(RoundedCornerShape(24.dp))
            .border(
                width = if (selected) 1.3.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(24.dp)
            )
            .clickable(
                interactionSource = cardSource,
                indication = null,
                enabled = !selected,
                onClick = onSelect
            ),
        shape = RoundedCornerShape(24.dp),
        color = containerColor
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    accentColor.copy(alpha = 0.22f),
                                    accentColor.copy(alpha = 0.05f),
                                    Color.Transparent
                                ),
                                start = Offset(0f, 0f),
                                end = Offset(620f, 420f)
                            )
                        )
                )

                AsyncImage(
                    model = game.icon,
                    contentDescription = null,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(134.dp)
                        .graphicsLayer {
                            translationX = 24f
                            translationY = -18f
                            alpha = 0.11f
                        },
                    contentScale = ContentScale.Crop
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(13.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(palette.panel)
                                .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(18.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            AsyncImage(
                                model = game.icon,
                                contentDescription = game.label,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(4.dp)
                                    .clip(RoundedCornerShape(14.dp)),
                                contentScale = ContentScale.Crop
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = game.label,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = (-0.4).sp,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                                ),
                                color = palette.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Text(
                                text = game.packageName,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SpaceStatusChip(
                                    text = if (config.isManualProfile) {
                                        "Manual • ${config.profileSummary}"
                                    } else {
                                        "Profile: Otomatis"
                                    },
                                    accentColor = accentColor,
                                    highlighted = config.isManualProfile,
                                    palette = palette
                                )
                                SpaceStatusChip(
                                    text = config.rrSummary,
                                    accentColor = accentColor,
                                    highlighted = config.refreshRate != SpaceRefreshRate.AUTO,
                                    palette = palette
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val startSource = remember { MutableInteractionSource() }
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .then(pressScale(startSource, 0.96f, !isLaunching))
                                .clip(RoundedCornerShape(13.dp))
                                .clickable(
                                    interactionSource = startSource,
                                    indication = null,
                                    enabled = !isLaunching,
                                    onClick = onStart
                                ),
                            shape = RoundedCornerShape(13.dp),
                            color = accentColor
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RocketLaunch,
                                    contentDescription = null,
                                    tint = onAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(7.dp))
                                Text(
                                    text = "Mulai",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = onAccent,
                                    maxLines = 1
                                )
                            }
                        }

                        val settingsSource = remember { MutableInteractionSource() }
                        Surface(
                            modifier = Modifier
                                .height(40.dp)
                                .then(pressScale(settingsSource, 0.96f))
                                .clip(RoundedCornerShape(13.dp))
                                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(13.dp))
                                .clickable(
                                    interactionSource = settingsSource,
                                    indication = null,
                                    onClick = onSettings
                                ),
                            shape = RoundedCornerShape(13.dp),
                            color = palette.panel
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 13.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = null,
                                    tint = palette.onSurface,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Pengaturan",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.onSurface,
                                    maxLines = 1
                                )
                            }
                        }

                        SpaceTonalIconButton(
                            icon = Icons.Rounded.DeleteOutline,
                            contentDescription = "Hapus dari Deck",
                            containerColor = palette.panel,
                            contentColor = palette.onSurfaceVariant,
                            size = 40.dp,
                            iconSize = 18.dp,
                            onClick = onRemove
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(17.dp))
                            .background(palette.panel),
                        contentAlignment = Alignment.Center
                    ) {
                        AsyncImage(
                            model = game.icon,
                            contentDescription = game.label,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(4.dp)
                                .clip(RoundedCornerShape(13.dp)),
                            contentScale = ContentScale.Crop
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = game.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )

                        Surface(
                            shape = CircleShape,
                            color = accentColor.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = if (config.isManualProfile) config.profileSummary else config.rrSummary,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                fontWeight = FontWeight.SemiBold,
                                color = accentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpaceShelfLibraryCard(
    accentColor: Color,
    palette: SpacePalette,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    Surface(
        modifier = Modifier
            .width(118.dp)
            .fillMaxHeight()
            .then(pressScale(source, 0.95f))
            .clip(RoundedCornerShape(24.dp))
            .border(1.dp, accentColor.copy(alpha = 0.24f), RoundedCornerShape(24.dp))
            .clickable(
                interactionSource = source,
                indication = null,
                onClick = onClick
            ),
        shape = RoundedCornerShape(24.dp),
        color = palette.panel
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(accentColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Tambah App",
                    tint = accentColor,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Tambah",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = palette.onSurface,
                maxLines = 1
            )
            Text(
                text = "Library",
                style = MaterialTheme.typography.labelSmall,
                color = palette.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SpaceEmptyShelfCard(
    accentColor: Color,
    palette: SpacePalette,
    onOpenLibrary: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .then(pressScale(source, 0.98f))
            .clip(RoundedCornerShape(24.dp))
            .border(1.dp, accentColor.copy(alpha = 0.28f), RoundedCornerShape(24.dp))
            .clickable(
                interactionSource = source,
                indication = null,
                onClick = onOpenLibrary
            ),
        shape = RoundedCornerShape(24.dp),
        color = palette.panel
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(17.dp))
                    .background(accentColor.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Apps,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "Game Deck masih kosong",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.onSurface
                )
                Text(
                    text = "Ketuk untuk membuka Library & mengaktifkan tweaks per-app",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SpaceUnifiedTopBar(
    gameCount: Int,
    telemetry: SpaceTelemetry,
    mediaInfo: LiveMediaInfo,
    accentColor: Color,
    soundEnabled: Boolean,
    palette: SpacePalette,
    onOpenLibrary: () -> Unit,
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
                    fontSize = 23.sp,
                    lineHeight = 27.sp,
                    letterSpacing = (-0.5).sp
                ),
                fontWeight = FontWeight.Black,
                color = palette.onSurface,
                maxLines = 1
            )

            val libSource = remember { MutableInteractionSource() }
            Surface(
                modifier = Modifier
                    .then(pressScale(libSource, 0.94f))
                    .clip(CircleShape)
                    .border(1.dp, Color.White.copy(alpha = 0.08f), CircleShape)
                    .clickable(
                        interactionSource = libSource,
                        indication = null,
                        onClick = onOpenLibrary
                    ),
                shape = CircleShape,
                color = palette.panelHigh
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Apps,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Library • $gameCount",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = palette.onSurface,
                        maxLines = 1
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
private fun SpaceBentoDaemonCard(
    modifier: Modifier,
    state: SpaceHomeModuleState,
    isRestarting: Boolean,
    palette: SpacePalette,
    onClick: () -> Unit
) {
    val isAlive = state.daemonPid != null && !isRestarting && state.isRootGranted
    val interactionSource = remember { MutableInteractionSource() }
    val scaleMod = pressScale(interactionSource, 0.96f)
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
        state.isRebootRequired -> "REBOOT"
        !state.isModuleInstalled -> "INACTIVE"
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
                .padding(horizontal = 13.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Daemon",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = contentColor.copy(alpha = 0.82f),
                    maxLines = 1
                )
                when {
                    state.isChecking || isRestarting -> CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = contentColor,
                        strokeWidth = 2.dp
                    )
                    isAlive -> Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(20.dp)
                    )
                    state.isRebootRequired -> Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(20.dp)
                    )
                    !state.isRootGranted || !state.isModuleInstalled -> Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(20.dp)
                    )
                    else -> Icon(
                        imageVector = Icons.Rounded.HourglassEmpty,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 20.sp,
                        lineHeight = 23.sp,
                        fontWeight = FontWeight.Black,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isAlive && cleanPid != null) "PID: $cleanPid" else "Ketuk restart",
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
private fun SpaceBentoThermalCard(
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
            .padding(horizontal = 13.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Thermal",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = palette.onSurfaceVariant,
                maxLines = 1
            )
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(thermalAccent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Thermostat,
                    contentDescription = null,
                    tint = thermalAccent,
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            OdometerNumber(
                value = batteryTempText,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 21.sp,
                    lineHeight = 24.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.5).sp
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
                .height(9.dp)
        )
    }
}

@Composable
private fun SpaceBentoProfileSystemCard(
    modifier: Modifier,
    profileName: String,
    deviceModel: String,
    socModel: String,
    managerVersion: String,
    accentColor: Color,
    palette: SpacePalette
) {
    var uptimeText by remember { mutableStateOf(formatSpaceUptime()) }

    LaunchedEffect(Unit) {
        while (isActive) {
            uptimeText = formatSpaceUptime()
            delay(1000L)
        }
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(palette.panelHigh)
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(22.dp))
            .padding(horizontal = 13.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Profil aktif",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = accentColor,
                maxLines = 1
            )
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(accentColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Speed,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        AnimatedContent(
            targetState = profileName,
            transitionSpec = {
                (fadeIn(tween(180)) + slideInVertically { it / 3 }) togetherWith
                    (fadeOut(tween(140)) + slideOutVertically { -it / 3 })
            },
            label = "unifiedProfileTransition"
        ) { target ->
            Text(
                text = target,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Black,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = palette.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "$deviceModel • $socModel",
                style = MaterialTheme.typography.labelSmall.copy(
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = palette.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = palette.onSurfaceVariant,
                    modifier = Modifier.size(11.dp)
                )
                Text(
                    text = "$uptimeText • $managerVersion",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum",
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = palette.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SpaceBentoMemoryCard(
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
            .padding(horizontal = 13.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "RAM",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = palette.primary,
                maxLines = 1
            )
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(8.dp))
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
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.3).sp
            ),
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
private fun SpaceBentoBatteryCard(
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
            .padding(horizontal = 13.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.SpaceBetween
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
                    .size(24.dp)
                    .clip(RoundedCornerShape(8.dp))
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
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = 20.sp,
                lineHeight = 23.sp,
                fontWeight = FontWeight.Black
            ),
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
private fun SpaceWavyThermalBar(
    progress: Float,
    activeColor: Color,
    trackColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val strokeWidth = 2.6.dp.toPx()
        val halfStroke = strokeWidth / 2f
        val centerY = size.height / 2f
        val usableWidth = (size.width - strokeWidth).coerceAtLeast(1f)
        val clamped = progress.coerceIn(0f, 1f)
        val activeEnd = halfStroke + usableWidth * clamped
        val waveLength = 12.dp.toPx()
        val amplitude = 2.dp.toPx()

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
        modifier = Modifier.widthIn(min = 152.dp, max = 224.dp),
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
        color = if (highlighted) accentColor.copy(alpha = 0.20f) else palette.panel
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            fontWeight = FontWeight.SemiBold,
            color = if (highlighted) accentColor else palette.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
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

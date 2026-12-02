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
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil.compose.AsyncImage
import com.luminatweaks.ui.component.pressScale
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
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
    data object Stage : SpaceViewMode
    data object Library : SpaceViewMode
    data class AppSettings(
        val app: SpaceGameItem,
        val fromLibrary: Boolean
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
    val tempC: Float = 0f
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
                panel = scheme.surfaceContainerLow.copy(alpha = 0.68f),
                panelHigh = scheme.surfaceContainerHigh.copy(alpha = 0.80f),
                panelHighest = scheme.surfaceContainerHighest.copy(alpha = 0.94f),
                onSurface = scheme.onSurface,
                onSurfaceVariant = scheme.onSurfaceVariant,
                primary = scheme.primary,
                onPrimary = scheme.onPrimary,
                primaryContainer = scheme.primaryContainer,
                onPrimaryContainer = scheme.onPrimaryContainer
            )
        } else {
            SpacePalette(
                panel = Color(0xA6111620),
                panelHigh = Color(0xC2181E2A),
                panelHighest = Color(0xE8222A39),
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

    var soundEnabled by remember { mutableStateOf(soundEngine.enabled) }
    var allApps: List<SpaceGameItem> by remember { mutableStateOf(emptyList()) }
    var games: List<SpaceGameItem> by remember { mutableStateOf(emptyList()) }
    var appConfigs: Map<String, SpaceAppConfig> by remember { mutableStateOf(emptyMap()) }
    var accentCache: Map<String, Color> by remember { mutableStateOf(emptyMap()) }
    var selectedIndex by remember { mutableIntStateOf(0) }
    var telemetry by remember { mutableStateOf(readSpaceTelemetry(context)) }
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
                viewMode = if (mode.fromLibrary) SpaceViewMode.Library else SpaceViewMode.Stage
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
            withContext(Dispatchers.Main) {
                allApps = installed
                games = resolvedGames
                appConfigs = resolvedConfigs
                selectedIndex = 0
            }
        }
    }

    LaunchedEffect(Unit) {
        while (isActive) {
            telemetry = withContext(Dispatchers.IO) { readSpaceTelemetry(context) }
            delay(4000L)
        }
    }

    val safeIndex = if (games.isEmpty()) 0 else selectedIndex.coerceIn(0, games.lastIndex)
    val activeGame = games.getOrNull(safeIndex)
    val activeConfig = activeGame?.let { appConfigs[it.packageName] } ?: SpaceAppConfig()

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

    fun openAppSettings(app: SpaceGameItem, fromLibrary: Boolean) {
        if (!appConfigs.containsKey(app.packageName)) {
            appConfigs = appConfigs + (app.packageName to SpaceAppConfigStore.load(context, app.packageName))
        }
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        soundEngine.play(SpaceSfx.PANEL_OPEN)
        viewMode = SpaceViewMode.AppSettings(app = app, fromLibrary = fromLibrary)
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

    val deviceLabel = remember {
        val brand = Build.MANUFACTURER.replaceFirstChar { it.uppercase(Locale.ROOT) }
        val model = Build.MODEL
        if (model.startsWith(brand, ignoreCase = true)) model else "$brand $model"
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
                    SpaceViewMode.Stage -> "stage"
                    SpaceViewMode.Library -> "library"
                    is SpaceViewMode.AppSettings -> "settings_${mode.app.packageName}"
                }
            },
            label = "spaceScreenRoute"
        ) { mode ->
            when (mode) {
                SpaceViewMode.Stage -> {
                    SpaceDynamicStageScreen(
                        games = games,
                        selectedIndex = safeIndex,
                        activeGame = activeGame,
                        activeConfig = activeConfig,
                        stageAccent = stageAccent,
                        deviceLabel = deviceLabel,
                        telemetry = telemetry,
                        mediaInfo = mediaInfo,
                        soundEnabled = soundEnabled,
                        isLaunching = isLaunching,
                        palette = palette,
                        onSelectGame = { idx ->
                            if (idx != safeIndex) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                soundEngine.play(SpaceSfx.NAV)
                                selectedIndex = idx
                            }
                        },
                        onOpenLibrary = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            soundEngine.play(SpaceSfx.PANEL_OPEN)
                            viewMode = SpaceViewMode.Library
                        },
                        onOpenSettings = {
                            if (activeGame != null) {
                                openAppSettings(activeGame, fromLibrary = false)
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
                            } else {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                soundEngine.play(SpaceSfx.PANEL_OPEN)
                                viewMode = SpaceViewMode.Library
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
                        onSelectApp = { app -> openAppSettings(app, fromLibrary = true) },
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
                            viewMode = if (mode.fromLibrary) SpaceViewMode.Library else SpaceViewMode.Stage
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SpaceDynamicStageScreen(
    games: List<SpaceGameItem>,
    selectedIndex: Int,
    activeGame: SpaceGameItem?,
    activeConfig: SpaceAppConfig,
    stageAccent: Color,
    deviceLabel: String,
    telemetry: SpaceTelemetry,
    mediaInfo: LiveMediaInfo,
    soundEnabled: Boolean,
    isLaunching: Boolean,
    palette: SpacePalette,
    onSelectGame: (Int) -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenSettings: () -> Unit,
    onRemoveActive: () -> Unit,
    onStartActive: () -> Unit,
    onToggleSound: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onExit: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        if (activeGame != null) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val glowCenterX = constraints.maxWidth * 0.72f
                val glowCenterY = constraints.maxHeight * 0.42f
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
                        .size(maxHeight * 0.92f)
                        .graphicsLayer {
                            translationX = size.width * 0.14f
                            alpha = 0.08f
                        },
                    contentScale = ContentScale.Crop
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0x8A04060C), Color.Transparent)
                    )
                )
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.46f)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0x9904060C),
                            Color(0xE604060C)
                        )
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 10.dp, end = 18.dp, top = 12.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SpaceCompactAppRail(
                modifier = Modifier
                    .width(58.dp)
                    .fillMaxHeight(),
                games = games,
                selectedIndex = selectedIndex,
                accentColor = stageAccent,
                palette = palette,
                onSelectGame = onSelectGame,
                onOpenLibrary = onOpenLibrary
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                SpaceStageTopBar(
                    gameCount = games.size,
                    selectedIndex = selectedIndex,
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

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    val stageHeight = maxHeight
                    val stageWidth = maxWidth
                    val showcaseSize = minOf(stageHeight * 0.50f, stageWidth * 0.24f)
                        .coerceIn(106.dp, 174.dp)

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
                        if (game == null) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    val source = remember { MutableInteractionSource() }
                                    Surface(
                                        modifier = Modifier
                                            .size(76.dp)
                                            .then(pressScale(source, 0.94f))
                                            .clip(RoundedCornerShape(24.dp))
                                            .border(
                                                width = 1.dp,
                                                color = stageAccent.copy(alpha = 0.35f),
                                                shape = RoundedCornerShape(24.dp)
                                            )
                                            .clickable(
                                                interactionSource = source,
                                                indication = null,
                                                onClick = onOpenLibrary
                                            ),
                                        shape = RoundedCornerShape(24.dp),
                                        color = palette.panelHigh
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Apps,
                                                contentDescription = "Buka Library",
                                                tint = stageAccent,
                                                modifier = Modifier.size(30.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Game Deck masih kosong",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.onSurface
                                    )
                                    Text(
                                        text = "Buka Library untuk mengaktifkan tweaks per-app",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            val onAccent = if (stageAccent.luminance() > 0.48f) {
                                Color(0xFF0A0F18)
                            } else {
                                Color(0xFFF7F9FC)
                            }

                            Box(modifier = Modifier.fillMaxSize()) {
                                SpaceHeroShowcaseCard(
                                    modifier = Modifier
                                        .align(Alignment.CenterEnd)
                                        .padding(end = 22.dp, bottom = 54.dp),
                                    game = game,
                                    size = showcaseSize,
                                    accentColor = stageAccent,
                                    palette = palette
                                )

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .align(Alignment.BottomStart)
                                        .padding(start = 4.dp, end = 4.dp, bottom = 2.dp),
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
                                            text = "$deviceLabel • ${game.packageName}",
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
private fun SpaceCompactAppRail(
    modifier: Modifier,
    games: List<SpaceGameItem>,
    selectedIndex: Int,
    accentColor: Color,
    palette: SpacePalette,
    onSelectGame: (Int) -> Unit,
    onOpenLibrary: () -> Unit
) {
    Surface(
        modifier = modifier.border(
            width = 1.dp,
            color = Color.White.copy(alpha = 0.06f),
            shape = RoundedCornerShape(20.dp)
        ),
        shape = RoundedCornerShape(20.dp),
        color = palette.panel
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 8.dp, horizontal = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                itemsIndexed(games, key = { _, item -> item.packageName }) { index, game ->
                    SpaceCompactRailIcon(
                        game = game,
                        selected = index == selectedIndex,
                        accentColor = accentColor,
                        onClick = { onSelectGame(index) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            SpaceTonalIconButton(
                icon = Icons.Rounded.Apps,
                contentDescription = "Library",
                containerColor = palette.panelHigh,
                contentColor = accentColor,
                size = 40.dp,
                iconSize = 19.dp,
                onClick = onOpenLibrary
            )
        }
    }
}

@Composable
private fun SpaceCompactRailIcon(
    game: SpaceGameItem,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    val indicatorHeight by animateDpAsState(
        targetValue = if (selected) 20.dp else 0.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "railIndicatorHeight"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.05f else 0.94f,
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
            .height(44.dp)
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
                    .width(3.dp)
                    .height(indicatorHeight)
                    .clip(CircleShape)
                    .background(accentColor)
            )
        }

        Box(
            modifier = Modifier
                .size(42.dp)
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                }
                .clip(RoundedCornerShape(13.dp))
                .background(plateColor)
                .border(1.dp, borderColor, RoundedCornerShape(13.dp)),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = game.icon,
                contentDescription = game.label,
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp)),
                contentScale = ContentScale.Crop
            )
        }
    }
}

@Composable
private fun SpaceStageTopBar(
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
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(accentColor.copy(alpha = 0.20f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.SportsEsports,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = "Lumina Space",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = palette.onSurface,
                maxLines = 1
            )
            if (gameCount > 0) {
                Surface(
                    shape = CircleShape,
                    color = palette.panel
                ) {
                    Text(
                        text = "${selectedIndex + 1}/$gameCount",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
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
    val tempTenth = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
    val tempC = if (tempTenth > 0) tempTenth / 10f else 0f
    val timeText = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    return SpaceTelemetry(timeText = timeText, batteryPct = pct, tempC = tempC)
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

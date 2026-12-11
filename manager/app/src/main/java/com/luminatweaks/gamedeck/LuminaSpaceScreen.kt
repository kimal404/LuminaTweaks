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

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.luminatweaks.gamedeck

import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.SystemClock
import android.util.LruCache
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.luminatweaks.data.AppProfileConfig
import com.luminatweaks.data.ConfigRepository
import com.luminatweaks.data.DisplayRrMode
import com.luminatweaks.model.AppItem
import com.luminatweaks.ui.theme.LocalHapticConfig
import com.luminatweaks.ui.theme.LuminaHapticEngine
import com.luminatweaks.ui.theme.LuminaHapticPulse
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LuminaSpaceScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val hapticConfig = LocalHapticConfig.current
    val focusManager = LocalFocusManager.current
    val activity = remember(context) { context.findActivity() }
    var barSnapshot by remember {
        val initial: WindowBarSnapshot? = null
        mutableStateOf(initial)
    }

    val previousOrientation = rememberSaveable {
        val current = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        if (current == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE ||
            current == ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE ||
            current == ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
        ) {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        } else {
            current
        }
    }

    var games by remember {
        val initial: List<SpaceGameEntry> = emptyList()
        mutableStateOf(initial)
    }
    var launchableApps by remember {
        val initial: List<AppItem> = emptyList()
        mutableStateOf(initial)
    }
    var allConfigs by remember {
        val initial: Map<String, AppProfileConfig> = emptyMap()
        mutableStateOf(initial)
    }
    var defaultGames by remember {
        val initial: Set<String> = emptySet()
        mutableStateOf(initial)
    }
    var rrModes by remember {
        val initial: List<DisplayRrMode> = emptyList()
        mutableStateOf(initial)
    }
    var globalLiteMode by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(true) }
    var selectedIndex by rememberSaveable { mutableIntStateOf(0) }
    var status by remember { mutableStateOf(readSpaceStatus(context)) }
    var telemetry by remember { mutableStateOf(SpaceTelemetrySnapshot()) }
    var uptimeSeconds by remember { mutableLongStateOf(SystemClock.elapsedRealtime() / 1000L) }
    var mediaInfo by remember { mutableStateOf(LuminaMediaListenerService.currentMedia) }

    var controlConfig by remember { mutableStateOf(SpaceControlPrefs.load(context)) }
    val latestControlConfig by rememberUpdatedState(controlConfig)
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showQuickControls by rememberSaveable { mutableStateOf(false) }
    var settingsCategory by rememberSaveable { mutableStateOf(SpaceSettingsCategory.AUDIO) }
    var backsoundPlaying by remember { mutableStateOf(false) }
    var backsoundUserPaused by remember { mutableStateOf(false) }

    val backsoundEngine = remember(context) { LuminaBacksoundEngine(context.applicationContext) }
    val uiSoundEngine = remember(context) { SpaceUiSoundEngine(context.applicationContext) }

    fun feedback(event: SpaceSfxEvent) {
        val pulse = when (event) {
            SpaceSfxEvent.NAV, SpaceSfxEvent.BACK -> LuminaHapticPulse.Tick
            SpaceSfxEvent.CLICK, SpaceSfxEvent.PAGE, SpaceSfxEvent.LAUNCH -> LuminaHapticPulse.Click
        }
        LuminaHapticEngine.perform(context, hapticConfig, pulse)
        uiSoundEngine.play(event, latestControlConfig)
    }

    fun updateControlConfig(next: SpaceControlConfig) {
        controlConfig = next
        SpaceControlPrefs.save(context, next)
        backsoundEngine.updateVolume(next.backsoundVolume)
    }

    fun startBacksoundNow(cfg: SpaceControlConfig = controlConfig) {
        backsoundUserPaused = false
        backsoundEngine.start(cfg.backsoundTrackIndex, cfg.customBacksoundUri, cfg.backsoundVolume)
        backsoundPlaying = backsoundEngine.isPlaying
    }

    fun stopBacksoundNow(byUser: Boolean = false) {
        if (byUser) backsoundUserPaused = true
        backsoundEngine.stop()
        backsoundPlaying = false
    }

    fun openSettings(category: SpaceSettingsCategory? = null) {
        feedback(SpaceSfxEvent.PAGE)
        showQuickControls = false
        if (category != null) {
            settingsCategory = category
        }
        showSettings = true
    }

    val customAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val title = resolveAudioDisplayName(context, uri)
                ?: spaceLabel("Audio Lokal", "Local Audio")
            val updated = controlConfig.copy(
                customBacksoundUri = uri.toString(),
                customBacksoundTitle = title
            )
            updateControlConfig(updated)
            startBacksoundNow(updated)
        }
    }

    var isExiting by remember { mutableStateOf(false) }
    val exitFade = remember { Animatable(0f) }
    var isLaunching by remember { mutableStateOf(false) }
    val launchProgress = remember { Animatable(0f) }
    var launchJob by remember {
        val initial: Job? = null
        mutableStateOf(initial)
    }
    var watchdogJob by remember {
        val initial: Job? = null
        mutableStateOf(initial)
    }

    var showAppPicker by rememberSaveable { mutableStateOf(false) }
    var pickerSearch by remember { mutableStateOf("") }
    var pickerFilter by remember { mutableStateOf(SpacePickerFilter.APPS) }
    var pinnedActivePackages by remember {
        val initial: Set<String> = emptySet()
        mutableStateOf(initial)
    }
    var savingPackages by remember {
        val initial: Set<String> = emptySet()
        mutableStateOf(initial)
    }
    val pickerIconCache = remember { LruCache<String, RenderedIcon>(96) }

    fun openAppPicker() {
        feedback(SpaceSfxEvent.PAGE)
        showQuickControls = false
        pinnedActivePackages = games.mapTo(HashSet()) { it.app.packageName }
        pickerSearch = ""
        pickerFilter = SpacePickerFilter.APPS
        showAppPicker = true
    }

    fun closeAppPicker() {
        focusManager.clearFocus()
        showAppPicker = false
    }

    fun requestExit() {
        if (isExiting || isLaunching) return
        feedback(SpaceSfxEvent.BACK)
        isExiting = true
    }

    LaunchedEffect(isExiting) {
        if (!isExiting) return@LaunchedEffect
        if (isAnimatorEnabled(context)) {
            exitFade.animateTo(1f, motion.defaultEffectsSpec<Float>())
        }
        activity?.let { restoreImmersiveSpace(it, view, previousOrientation, barSnapshot) }
        onBack()
    }

    BackHandler {
        requestExit()
    }

    BackHandler(enabled = showSettings) {
        feedback(SpaceSfxEvent.BACK)
        showSettings = false
    }

    BackHandler(enabled = showAppPicker) {
        feedback(SpaceSfxEvent.BACK)
        closeAppPicker()
    }

    BackHandler(enabled = showQuickControls) {
        feedback(SpaceSfxEvent.BACK)
        showQuickControls = false
    }

    BackHandler(enabled = isLaunching || isExiting) {}

    DisposableEffect(Unit) {
        onDispose {
            backsoundEngine.release()
            uiSoundEngine.release()
        }
    }

    LaunchedEffect(activity, controlConfig.keepScreenOn) {
        val window = activity?.window ?: return@LaunchedEffect
        if (controlConfig.keepScreenOn) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    DisposableEffect(activity, view) {
        val act = activity
        val saved = act?.let { enterImmersiveSpace(it, view) }
        barSnapshot = saved
        onDispose {
            if (act != null && !act.isChangingConfigurations) {
                restoreImmersiveSpace(act, view, previousOrientation, saved)
            }
        }
    }

    val lifecycleOwner = activity as? LifecycleOwner
    var isResumed by remember(lifecycleOwner) {
        mutableStateOf(
            lifecycleOwner?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED) ?: true
        )
    }

    DisposableEffect(lifecycleOwner) {
        val lifecycle = lifecycleOwner?.lifecycle ?: return@DisposableEffect onDispose {}
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isResumed = true
                    if (isLaunching || launchProgress.value > 0.001f) {
                        launchJob?.cancel()
                        launchJob = null
                        watchdogJob?.cancel()
                        watchdogJob = null
                        isLaunching = false
                        scope.launch {
                            launchProgress.animateTo(0f, tween(durationMillis = 180))
                        }
                    }
                }
                Lifecycle.Event.ON_PAUSE -> {
                    isResumed = false
                    watchdogJob?.cancel()
                    watchdogJob = null
                }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            launchJob?.cancel()
            watchdogJob?.cancel()
        }
    }

    fun requestLaunch(packageName: String) {
        if (isLaunching || isExiting) return
        feedback(SpaceSfxEvent.LAUNCH)
        isLaunching = true
        launchJob?.cancel()
        watchdogJob?.cancel()
        launchJob = scope.launch {
            if (isAnimatorEnabled(context)) {
                launchProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 220, easing = FastOutLinearInEasing)
                )
            }
            val launched = launchGameSafely(context, packageName)
            if (!launched) {
                isLaunching = false
                launchProgress.animateTo(0f, tween(durationMillis = 180))
            } else {
                watchdogJob = scope.launch {
                    delay(3000L)
                    if (isLaunching && isResumed) {
                        isLaunching = false
                        launchProgress.animateTo(0f, tween(durationMillis = 180))
                    }
                }
            }
        }
    }

    LaunchedEffect(showAppPicker, showSettings) {
        if (!showAppPicker) {
            activity?.window?.let { window ->
                WindowCompat.getInsetsController(window, view)
                    .hide(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    LaunchedEffect(Unit) {
        val selfPkg = context.packageName
        withContext(Dispatchers.Default) {
            val pm = context.packageManager
            val installed = ConfigRepository.loadInstalledApps(pm)
            val configs = ConfigRepository.syncInstalledGameWhitelist(installed.map { it.packageName })
            val tweaksState = ConfigRepository.getTweaksState()
            val modes = ConfigRepository.getRefreshRateModes()
            val globalLite = tweaksState.isGlobalLiteMode
            val defaults = ConfigRepository.defaultGames.toSet()

            val launchable = installed.asSequence()
                .filter { it.packageName != selfPkg }
                .filter { pm.getLaunchIntentForPackage(it.packageName) != null }
                .sortedBy { it.name.lowercase(Locale.getDefault()) }
                .toList()

            val activeEntries = launchable.asSequence()
                .filter { ConfigRepository.isAppActive(it.packageName) }
                .map { app ->
                    buildGameEntry(pm, app, configs[app.packageName], globalLite, modes)
                }
                .toList()

            withContext(Dispatchers.Main) {
                launchableApps = launchable
                allConfigs = configs
                defaultGames = defaults
                rrModes = modes
                globalLiteMode = globalLite
                games = activeEntries
                if (selectedIndex >= activeEntries.size) {
                    selectedIndex = 0
                }
                isLoading = false
            }
        }
    }

    DisposableEffect(isResumed) {
        if (!isResumed) return@DisposableEffect onDispose {}
        val listener: () -> Unit = {
            mediaInfo = LuminaMediaListenerService.currentMedia
        }
        LuminaMediaListenerService.addListener(context, listener)
        mediaInfo = LuminaMediaListenerService.currentMedia
        onDispose {
            LuminaMediaListenerService.removeListener(listener)
        }
    }

    LaunchedEffect(
        isResumed,
        isLaunching,
        isExiting,
        controlConfig.mediaSource,
        controlConfig.autoPlayBacksound,
        controlConfig.autoPauseOnExternal,
        mediaInfo.isPlaying
    ) {
        val externalPlaying = mediaInfo.title.isNotBlank() && mediaInfo.isPlaying
        if (!isResumed || isLaunching || isExiting || controlConfig.mediaSource == SpaceMediaSource.EXTERNAL) {
            if (backsoundPlaying) {
                stopBacksoundNow(byUser = false)
            }
            return@LaunchedEffect
        }
        if (externalPlaying && controlConfig.autoPauseOnExternal && controlConfig.mediaSource == SpaceMediaSource.AUTO) {
            if (backsoundPlaying) {
                stopBacksoundNow(byUser = false)
            }
            return@LaunchedEffect
        }
        if (controlConfig.autoPlayBacksound && !backsoundUserPaused && !backsoundPlaying) {
            startBacksoundNow(controlConfig)
        }
    }

    LaunchedEffect(isResumed, controlConfig.showSeconds) {
        if (!isResumed) return@LaunchedEffect
        val intervalMs = if (controlConfig.showSeconds) 1000L else 5000L
        while (isActive) {
            status = readSpaceStatus(context, showSeconds = controlConfig.showSeconds)
            delay(intervalMs)
        }
    }

    LaunchedEffect(isResumed, controlConfig.showTelemetryStrip, showSettings, settingsCategory) {
        val needTelemetry = isResumed && (
            (!showSettings && controlConfig.showTelemetryStrip) ||
                (showSettings && settingsCategory == SpaceSettingsCategory.PERFORMANCE)
            )
        if (!needTelemetry) return@LaunchedEffect
        while (isActive) {
            telemetry = withContext(Dispatchers.IO) { readSpaceTelemetry(context) }
            delay(3000L)
        }
    }

    LaunchedEffect(isResumed, controlConfig.showTelemetryStrip, showSettings) {
        if (!isResumed || !controlConfig.showTelemetryStrip || showSettings) return@LaunchedEffect
        while (isActive) {
            uptimeSeconds = SystemClock.elapsedRealtime() / 1000L
            delay(1000L)
        }
    }

    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 56.dp.toPx() }
    val minFlickPx = with(density) { 20.dp.toPx() }
    val flickVelocityPx = with(density) { 320.dp.toPx() }
    val maxDragOffsetPx = with(density) { 36.dp.toPx() }
    val maxEdgeOffsetPx = with(density) { 14.dp.toPx() }

    val safeIndex = if (games.isEmpty()) 0 else selectedIndex.coerceIn(0, games.lastIndex)
    val selectedGame = games.getOrNull(safeIndex)
    val activePackages = remember(games) { games.mapTo(HashSet()) { it.app.packageName } }

    var rawDragPx by remember { mutableFloatStateOf(0f) }
    val swipeShiftPx by animateFloatAsState(
        targetValue = rawDragPx,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 900f),
        label = "spaceSwipeShift"
    )
    val latestSafeIndex by rememberUpdatedState(safeIndex)
    val latestCount by rememberUpdatedState(games.size)
    val latestPickerOpen by rememberUpdatedState(showAppPicker)

    val baseFocusShift = if (games.size <= 1) {
        0f
    } else {
        ((safeIndex.toFloat() / (games.size - 1).toFloat()) * 2f - 1f).coerceIn(-1f, 1f)
    }
    val dragFocusDelta = if (games.size <= 1 || maxDragOffsetPx <= 0f) {
        0f
    } else {
        (-swipeShiftPx / maxDragOffsetPx) * (0.45f / (games.size - 1).toFloat())
    }
    val focusShift = (baseFocusShift + dragFocusDelta).coerceIn(-1f, 1f)

    val dockState = rememberLazyListState()
    val canFadeTop by remember { derivedStateOf { dockState.canScrollBackward } }
    val canFadeBottom by remember { derivedStateOf { dockState.canScrollForward } }
    val dockScrollable by remember { derivedStateOf { canFadeTop || canFadeBottom } }

    LaunchedEffect(safeIndex, games.size) {
        if (games.isNotEmpty()) {
            dockState.animateScrollToItem(safeIndex, scrollOffset = -48)
        }
    }

    fun toggleAppInSpace(app: AppItem) {
        val pkg = app.packageName
        if (pkg in savingPackages) return
        val currentlyActive = pkg in activePackages
        val nextEnabled = !currentlyActive
        val existingConfig = allConfigs[pkg]
        val isDefault = defaultGames.contains(pkg)
        val updatedConfig = existingConfig?.copy(
            saklarUtama = nextEnabled,
            disabled = !nextEnabled,
            custom = if (nextEnabled) !isDefault else false
        ) ?: AppProfileConfig(
            pkg = pkg,
            saklarUtama = nextEnabled,
            disabled = !nextEnabled,
            custom = if (nextEnabled) !isDefault else false,
            liteMode = "default",
            dnd = "default"
        )

        feedback(SpaceSfxEvent.CLICK)
        savingPackages = savingPackages + pkg

        if (nextEnabled) {
            scope.launch {
                val builtEntry = withContext(Dispatchers.Default) {
                    buildGameEntry(context.packageManager, app, updatedConfig, globalLiteMode, rrModes)
                }
                val currentSelectedPkg = games.getOrNull(selectedIndex)?.app?.packageName
                val wasEmpty = games.isEmpty()
                val nextGames = (games.filterNot { it.app.packageName == pkg } + builtEntry)
                    .sortedBy { it.app.name.lowercase(Locale.getDefault()) }
                games = nextGames
                allConfigs = allConfigs + (pkg to updatedConfig)
                selectedIndex = when {
                    wasEmpty -> 0
                    currentSelectedPkg != null -> nextGames.indexOfFirst {
                        it.app.packageName == currentSelectedPkg
                    }.coerceAtLeast(0)
                    else -> selectedIndex.coerceIn(0, (nextGames.size - 1).coerceAtLeast(0))
                }

                val saved = runCatching { ConfigRepository.saveAppConfig(updatedConfig) }
                if (saved.isFailure) {
                    val keepPkg = games.getOrNull(selectedIndex)?.app?.packageName
                    val reverted = games.filterNot { it.app.packageName == pkg }
                    games = reverted
                    allConfigs = if (existingConfig != null) {
                        allConfigs + (pkg to existingConfig)
                    } else {
                        allConfigs - pkg
                    }
                    selectedIndex = if (reverted.isEmpty()) {
                        0
                    } else {
                        reverted.indexOfFirst { it.app.packageName == keepPkg }
                            .takeIf { it >= 0 }
                            ?: selectedIndex.coerceIn(0, reverted.lastIndex)
                    }
                    Toast.makeText(
                        context,
                        spaceLabel("Gagal menambahkan aplikasi", "Failed to add app"),
                        Toast.LENGTH_SHORT
                    ).show()
                }
                savingPackages = savingPackages - pkg
            }
        } else {
            val removedEntry = games.firstOrNull { it.app.packageName == pkg }
            val currentSelectedPkg = games.getOrNull(selectedIndex)?.app?.packageName
            val nextGames = games.filterNot { it.app.packageName == pkg }
            games = nextGames
            allConfigs = allConfigs + (pkg to updatedConfig)
            selectedIndex = when {
                nextGames.isEmpty() -> 0
                currentSelectedPkg != null && currentSelectedPkg != pkg -> nextGames.indexOfFirst {
                    it.app.packageName == currentSelectedPkg
                }.coerceAtLeast(0)
                else -> selectedIndex.coerceIn(0, nextGames.lastIndex)
            }

            scope.launch {
                val saved = runCatching { ConfigRepository.saveAppConfig(updatedConfig) }
                if (saved.isFailure) {
                    if (removedEntry != null) {
                        val keepPkg = games.getOrNull(selectedIndex)?.app?.packageName
                        val reverted = (games.filterNot { it.app.packageName == pkg } + removedEntry)
                            .sortedBy { it.app.name.lowercase(Locale.getDefault()) }
                        games = reverted
                        selectedIndex = reverted.indexOfFirst { it.app.packageName == keepPkg }
                            .takeIf { it >= 0 }
                            ?: 0
                    }
                    allConfigs = if (existingConfig != null) {
                        allConfigs + (pkg to existingConfig)
                    } else {
                        allConfigs - pkg
                    }
                    Toast.makeText(
                        context,
                        spaceLabel("Gagal menghapus aplikasi", "Failed to remove app"),
                        Toast.LENGTH_SHORT
                    ).show()
                }
                savingPackages = savingPackages - pkg
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LuminaSpaceBackground(
            modifier = Modifier.fillMaxSize(),
            focusShift = focusShift,
            accentColor = if (controlConfig.useGameAccentGlow) selectedGame?.accentColor else null,
            showDecor = controlConfig.showBackgroundDecor,
            running = isResumed && !showAppPicker && !isLaunching && !isExiting
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            event.changes.forEach { it.consume() }
                        }
                    }
                }
        )

        val scaledDensity = remember(density, controlConfig.uiScalePreset) {
            Density(
                density = density.density * controlConfig.uiScalePreset.scale,
                fontScale = density.fontScale
            )
        }

        val hasExternalMedia = mediaInfo.title.isNotBlank()
        val useExternalMedia = when (controlConfig.mediaSource) {
            SpaceMediaSource.EXTERNAL -> true
            SpaceMediaSource.LUMINA -> false
            SpaceMediaSource.AUTO -> when {
                hasExternalMedia && mediaInfo.isPlaying -> true
                backsoundPlaying -> false
                hasExternalMedia -> true
                else -> false
            }
        }
        val activeBacksoundTrack = LuminaBacksoundTracks.all[
            controlConfig.backsoundTrackIndex.coerceIn(0, LuminaBacksoundTracks.all.lastIndex)
        ]
        val hasCustomAudio = !controlConfig.customBacksoundUri.isNullOrBlank()
        val activePillState = if (useExternalMedia) {
            SpacePillMediaState(
                visible = controlConfig.showMediaPill && hasExternalMedia,
                title = mediaInfo.title,
                subtitle = mediaInfo.artist,
                albumArt = mediaInfo.albumArt,
                isPlaying = mediaInfo.isPlaying,
                isLuminaSource = false
            )
        } else {
            SpacePillMediaState(
                visible = controlConfig.showMediaPill,
                title = if (hasCustomAudio) {
                    controlConfig.customBacksoundTitle ?: spaceLabel("Audio Lokal", "Local Audio")
                } else {
                    activeBacksoundTrack.title
                },
                subtitle = if (hasCustomAudio) {
                    spaceLabel("Audio Lokal · Lumina", "Local Audio · Lumina")
                } else {
                    spaceLabel(activeBacksoundTrack.subtitleId, activeBacksoundTrack.subtitleEn)
                },
                albumArt = null,
                isPlaying = backsoundPlaying,
                isLuminaSource = true
            )
        }

        fun toggleActiveMediaPlayback() {
            feedback(SpaceSfxEvent.CLICK)
            if (useExternalMedia) {
                LuminaMediaListenerService.playPause(context)
            } else if (backsoundPlaying) {
                stopBacksoundNow(byUser = true)
            } else {
                startBacksoundNow(controlConfig)
            }
        }

        fun stepBacksoundTrack(delta: Int) {
            feedback(SpaceSfxEvent.NAV)
            val count = LuminaBacksoundTracks.all.size
            val nextIdx = (controlConfig.backsoundTrackIndex + delta + count) % count
            val updated = controlConfig.copy(
                backsoundTrackIndex = nextIdx,
                customBacksoundUri = null,
                customBacksoundTitle = null
            )
            updateControlConfig(updated)
            if (backsoundPlaying) {
                backsoundEngine.switchTrack(nextIdx, null, updated.backsoundVolume)
            }
        }

        fun stepActiveMediaTrack(delta: Int) {
            if (useExternalMedia) {
                feedback(SpaceSfxEvent.NAV)
                if (delta < 0) LuminaMediaListenerService.previous(context)
                else LuminaMediaListenerService.next(context)
            } else {
                stepBacksoundTrack(delta)
            }
        }

        CompositionLocalProvider(LocalDensity provides scaledDensity) {
            val layoutDirection = LocalLayoutDirection.current
            val cutoutPadding = WindowInsets.displayCutout.asPaddingValues()
            val cutoutStart = cutoutPadding.calculateStartPadding(layoutDirection)
            val cutoutEnd = cutoutPadding.calculateEndPadding(layoutDirection)
            val cutoutTop = cutoutPadding.calculateTopPadding()
            val cutoutBottom = cutoutPadding.calculateBottomPadding()

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = launchProgress.value.coerceIn(0f, 1f)
                        alpha = 1f - p
                        val s = 1f + 0.05f * p
                        scaleX = s
                        scaleY = s
                    }
            ) {
                val compactHeight = maxHeight < 370.dp
                val compactWidth = maxWidth < 720.dp
                val startPad = if (cutoutStart > 0.dp) (cutoutStart - 8.dp).coerceAtLeast(10.dp) else 16.dp
                val endPad = cutoutEnd.coerceAtLeast(24.dp)
                val topPad = cutoutTop.coerceAtLeast(if (compactHeight) 12.dp else 16.dp)
                val bottomPad = cutoutBottom.coerceAtLeast(if (compactHeight) 14.dp else 20.dp)
                val selectedTileSize = if (compactHeight) 56.dp else 64.dp
                val unselectedTileSize = if (compactHeight) 48.dp else 52.dp
                val indicatorWidth = 4.dp
                val indicatorGap = 8.dp
                val dockSlotWidth = indicatorWidth + indicatorGap + selectedTileSize
                val stripHeight = if (compactHeight) 74.dp else 82.dp
                val playHeight = if (compactHeight) 48.dp else 52.dp

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            start = startPad,
                            end = endPad,
                            top = topPad,
                            bottom = bottomPad
                        ),
                    verticalArrangement = Arrangement.spacedBy(if (compactHeight) 10.dp else 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val settingsSectionLabel = when (settingsCategory) {
                            SpaceSettingsCategory.AUDIO -> spaceLabel("Audio", "Audio")
                            SpaceSettingsCategory.DISPLAY -> spaceLabel("Layar", "Display")
                            SpaceSettingsCategory.PERFORMANCE -> spaceLabel("Performa", "Performance")
                            SpaceSettingsCategory.DECK -> spaceLabel("Deck", "Deck")
                            SpaceSettingsCategory.SYSTEM -> spaceLabel("Sistem", "System")
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SpaceBrandHeader(
                                inSettings = showSettings,
                                sectionLabel = settingsSectionLabel,
                                activeIndex = if (games.isEmpty()) 0 else safeIndex + 1,
                                totalGames = games.size,
                                accentColor = if (controlConfig.useGameAccentGlow) selectedGame?.accentColor else null,
                                onClick = {
                                    if (showSettings) {
                                        feedback(SpaceSfxEvent.BACK)
                                        showSettings = false
                                    } else {
                                        feedback(SpaceSfxEvent.CLICK)
                                    }
                                }
                            )

                            if (!showSettings && !compactWidth) {
                                SpaceTopSearchPill(
                                    onClick = { openAppPicker() }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SpaceMediaPill(
                                state = activePillState,
                                showSkipButtons = controlConfig.showMediaSkipButtons,
                                compact = compactWidth,
                                forceCollapse = showAppPicker || showQuickControls || !isResumed,
                                onInteractionTick = { feedback(SpaceSfxEvent.CLICK) },
                                onOpenAudioSettings = { openSettings(SpaceSettingsCategory.AUDIO) },
                                onPrevious = { stepActiveMediaTrack(-1) },
                                onPlayPause = { toggleActiveMediaPlayback() },
                                onNext = { stepActiveMediaTrack(1) }
                            )

                            SpaceStatusReadout(
                                status = status,
                                config = controlConfig,
                                onClick = {
                                    if (showQuickControls) {
                                        feedback(SpaceSfxEvent.BACK)
                                        showQuickControls = false
                                    } else {
                                        feedback(SpaceSfxEvent.PAGE)
                                        showQuickControls = true
                                    }
                                }
                            )

                            SpaceSettingsButton(
                                active = showSettings,
                                onClick = {
                                    if (showSettings) {
                                        feedback(SpaceSfxEvent.BACK)
                                        showSettings = false
                                    } else {
                                        openSettings()
                                    }
                                }
                            )
                        }
                    }

                    AnimatedContent(
                        targetState = showSettings,
                        transitionSpec = {
                            (fadeIn(motion.defaultEffectsSpec<Float>()) togetherWith
                                fadeOut(motion.fastEffectsSpec<Float>()))
                                .using(SizeTransform(clip = false))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        label = "spaceRootPage"
                    ) { inSettings ->
                        if (inSettings) {
                            SpaceSettingsView(
                                selectedCategory = settingsCategory,
                                config = controlConfig,
                                pillState = activePillState,
                                status = status,
                                telemetry = telemetry,
                                backsoundPlaying = backsoundPlaying,
                                systemVolumePercent = status.volumePercent,
                                compactWidth = compactWidth,
                                compactHeight = compactHeight,
                                onSelectCategory = { nextCat ->
                                    if (nextCat != settingsCategory) {
                                        feedback(SpaceSfxEvent.PAGE)
                                        settingsCategory = nextCat
                                    }
                                },
                                onConfigChange = { updated ->
                                    val prevShowSec = controlConfig.showSeconds
                                    val prevSfxOn = controlConfig.soundEffectsEnabled
                                    val volChangedOnly = updated.soundEffectsVolume != controlConfig.soundEffectsVolume ||
                                        updated.backsoundVolume != controlConfig.backsoundVolume
                                    updateControlConfig(updated)
                                    if (!volChangedOnly && (prevSfxOn == updated.soundEffectsEnabled)) {
                                        feedback(SpaceSfxEvent.CLICK)
                                    }
                                    if (prevShowSec != updated.showSeconds) {
                                        status = readSpaceStatus(context, showSeconds = updated.showSeconds)
                                    }
                                },
                                onPreviewSfx = { event, cfg ->
                                    LuminaHapticEngine.perform(context, hapticConfig, LuminaHapticPulse.Tick)
                                    uiSoundEngine.play(event, cfg, force = true)
                                },
                                onSubTabSwitch = {
                                    feedback(SpaceSfxEvent.PAGE)
                                },
                                onToggleBacksound = {
                                    feedback(SpaceSfxEvent.CLICK)
                                    if (backsoundPlaying) {
                                        stopBacksoundNow(byUser = true)
                                    } else {
                                        startBacksoundNow(controlConfig)
                                    }
                                },
                                onNextBacksound = { stepBacksoundTrack(1) },
                                onSelectBuiltInTrack = { idx ->
                                    feedback(SpaceSfxEvent.CLICK)
                                    val updated = controlConfig.copy(
                                        backsoundTrackIndex = idx,
                                        customBacksoundUri = null,
                                        customBacksoundTitle = null
                                    )
                                    updateControlConfig(updated)
                                    if (backsoundPlaying) {
                                        backsoundEngine.switchTrack(idx, null, updated.backsoundVolume)
                                    } else {
                                        startBacksoundNow(updated)
                                    }
                                },
                                onPickCustomAudio = {
                                    feedback(SpaceSfxEvent.CLICK)
                                    runCatching { customAudioLauncher.launch(arrayOf("audio/*")) }
                                },
                                onClearCustomAudio = {
                                    feedback(SpaceSfxEvent.BACK)
                                    val updated = controlConfig.copy(
                                        customBacksoundUri = null,
                                        customBacksoundTitle = null
                                    )
                                    updateControlConfig(updated)
                                    if (backsoundPlaying) {
                                        backsoundEngine.switchTrack(
                                            updated.backsoundTrackIndex,
                                            null,
                                            updated.backsoundVolume
                                        )
                                    }
                                },
                                onSystemVolumeChange = { pct ->
                                    setSystemMediaVolumePercent(context, pct)
                                    status = status.copy(volumePercent = pct, isMuted = pct == 0)
                                },
                                onCloseSettings = {
                                    feedback(SpaceSfxEvent.BACK)
                                    showSettings = false
                                },
                                onExitSpace = {
                                    requestExit()
                                }
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.spacedBy(24.dp)
                            ) {
                                if (games.isNotEmpty()) {
                                    Column(
                                        modifier = Modifier
                                            .width(dockSlotWidth)
                                            .fillMaxHeight(),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                        horizontalAlignment = Alignment.Start
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxWidth()
                                                .graphicsLayer {
                                                    compositingStrategy = if (canFadeTop || canFadeBottom) {
                                                        CompositingStrategy.Offscreen
                                                    } else {
                                                        CompositingStrategy.Auto
                                                    }
                                                }
                                                .drawWithContent {
                                                    drawContent()
                                                    val fadePx = 24.dp.toPx()
                                                    if (canFadeTop && size.height > fadePx) {
                                                        drawRect(
                                                            brush = Brush.verticalGradient(
                                                                colors = listOf(Color.Transparent, Color.Black),
                                                                startY = 0f,
                                                                endY = fadePx
                                                            ),
                                                            size = size.copy(height = fadePx),
                                                            blendMode = BlendMode.DstIn
                                                        )
                                                    }
                                                    if (canFadeBottom && size.height > fadePx) {
                                                        drawRect(
                                                            brush = Brush.verticalGradient(
                                                                colors = listOf(Color.Black, Color.Transparent),
                                                                startY = size.height - fadePx,
                                                                endY = size.height
                                                            ),
                                                            topLeft = Offset(0f, size.height - fadePx),
                                                            size = size.copy(height = fadePx),
                                                            blendMode = BlendMode.DstIn
                                                        )
                                                    }
                                                }
                                        ) {
                                            LazyColumn(
                                                state = dockState,
                                                userScrollEnabled = dockScrollable && !showAppPicker,
                                                modifier = Modifier.fillMaxSize(),
                                                contentPadding = PaddingValues(vertical = 4.dp),
                                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                                horizontalAlignment = Alignment.Start
                                            ) {
                                                itemsIndexed(
                                                    items = games,
                                                    key = { _, item -> item.app.packageName }
                                                ) { index, item ->
                                                    SpaceDockTile(
                                                        entry = item,
                                                        selected = index == safeIndex,
                                                        selectedSize = selectedTileSize,
                                                        unselectedSize = unselectedTileSize,
                                                        indicatorWidth = indicatorWidth,
                                                        indicatorGap = indicatorGap,
                                                        onClick = {
                                                            if (index == safeIndex) {
                                                                requestLaunch(item.app.packageName)
                                                            } else {
                                                                feedback(SpaceSfxEvent.NAV)
                                                                selectedIndex = index
                                                            }
                                                        },
                                                        modifier = Modifier.animateItem()
                                                    )
                                                }
                                            }
                                        }

                                        Box(
                                            modifier = Modifier
                                                .padding(start = indicatorWidth + indicatorGap)
                                                .width(selectedTileSize),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            SpaceDockAddTile(
                                                active = showAppPicker,
                                                size = unselectedTileSize,
                                                onClick = { openAppPicker() }
                                            )
                                        }
                                    }
                                }

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .pointerInput(context, hapticConfig, density) {
                                            val velocityTracker = VelocityTracker()
                                            var totalDrag = 0f
                                            detectHorizontalDragGestures(
                                                onDragStart = {
                                                    totalDrag = 0f
                                                    velocityTracker.resetTracking()
                                                },
                                                onHorizontalDrag = { change, dragAmount ->
                                                    if (!latestPickerOpen && latestCount > 1) {
                                                        change.consume()
                                                        totalDrag += dragAmount
                                                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                                                        val atStart = latestSafeIndex == 0 && totalDrag > 0f
                                                        val atEnd = latestSafeIndex == latestCount - 1 && totalDrag < 0f
                                                        rawDragPx = if (atStart || atEnd) {
                                                            (totalDrag * 0.14f).coerceIn(-maxEdgeOffsetPx, maxEdgeOffsetPx)
                                                        } else {
                                                            (totalDrag * 0.32f).coerceIn(-maxDragOffsetPx, maxDragOffsetPx)
                                                        }
                                                    }
                                                },
                                                onDragEnd = {
                                                    val velocityX = velocityTracker.calculateVelocity().x
                                                    val movedEnough = abs(totalDrag) >= swipeThresholdPx
                                                    val flicked = abs(totalDrag) >= minFlickPx && abs(velocityX) >= flickVelocityPx
                                                    if (!latestPickerOpen && latestCount > 1 && (movedEnough || flicked)) {
                                                        val gestureAxis = if (movedEnough) totalDrag else velocityX
                                                        val delta = if (gestureAxis < 0f) 1 else -1
                                                        val nextIndex = (latestSafeIndex + delta).coerceIn(0, latestCount - 1)
                                                        if (nextIndex != latestSafeIndex) {
                                                            feedback(SpaceSfxEvent.NAV)
                                                            selectedIndex = nextIndex
                                                        }
                                                    }
                                                    rawDragPx = 0f
                                                    totalDrag = 0f
                                                },
                                                onDragCancel = {
                                                    rawDragPx = 0f
                                                    totalDrag = 0f
                                                }
                                            )
                                        }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                        contentAlignment = if (isLoading) Alignment.Center else Alignment.BottomStart
                                    ) {
                                        when {
                                            isLoading -> {
                                                CircularWavyProgressIndicator(color = scheme.primary)
                                            }

                                            selectedGame == null -> {
                                                SpaceEmptyState(onAddClick = { openAppPicker() })
                                            }

                                            else -> {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                                                    verticalAlignment = Alignment.Bottom
                                                ) {
                                                    SpaceHeroTitleBlock(
                                                        entry = selectedGame,
                                                        index = safeIndex,
                                                        dragOffsetPx = swipeShiftPx,
                                                        compactHeight = compactHeight,
                                                        accentColor = if (controlConfig.useGameAccentGlow) {
                                                            selectedGame.accentColor
                                                        } else {
                                                            null
                                                        },
                                                        modifier = Modifier.weight(1f)
                                                    )

                                                    SpacePlayButton(
                                                        height = playHeight,
                                                        selectionKey = selectedGame.app.packageName,
                                                        onPlay = { requestLaunch(selectedGame.app.packageName) }
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    AnimatedVisibility(
                                        visible = controlConfig.showTelemetryStrip,
                                        enter = expandVertically(
                                            animationSpec = motion.defaultSpatialSpec<IntSize>(),
                                            expandFrom = Alignment.Bottom
                                        ) + fadeIn(motion.defaultEffectsSpec<Float>()),
                                        exit = shrinkVertically(
                                            animationSpec = motion.fastSpatialSpec<IntSize>(),
                                            shrinkTowards = Alignment.Bottom
                                        ) + fadeOut(motion.defaultEffectsSpec<Float>())
                                    ) {
                                        Column {
                                            Spacer(modifier = Modifier.height(if (compactHeight) 12.dp else 16.dp))

                                            SpaceTelemetryStrip(
                                                telemetry = telemetry,
                                                uptimeSeconds = uptimeSeconds,
                                                compactHeight = compactHeight,
                                                compactWidth = compactWidth,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(stripHeight)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            SpaceAppPickerSheet(
                visible = showAppPicker,
                allApps = launchableApps,
                defaultGames = defaultGames,
                activePackages = activePackages,
                pinnedActivePackages = pinnedActivePackages,
                savingPackages = savingPackages,
                query = pickerSearch,
                filter = pickerFilter,
                iconCache = pickerIconCache,
                onQueryChange = { pickerSearch = it },
                onFilterChange = { next ->
                    if (next != pickerFilter) {
                        feedback(SpaceSfxEvent.PAGE)
                        pickerFilter = next
                    }
                },
                onToggleApp = { toggleAppInSpace(it) },
                onDismiss = {
                    feedback(SpaceSfxEvent.BACK)
                    closeAppPicker()
                }
            )

            SpaceQuickControlsOverlay(
                visible = showQuickControls,
                activity = activity,
                volumePercent = status.volumePercent,
                isMuted = status.isMuted,
                onVolumeChange = { pct ->
                    setSystemMediaVolumePercent(context, pct)
                    status = status.copy(volumePercent = pct, isMuted = pct == 0)
                },
                onStateMutated = {
                    status = readSpaceStatus(context, showSeconds = controlConfig.showSeconds)
                },
                onFeedbackClick = { feedback(SpaceSfxEvent.CLICK) },
                onOpenDisplaySettings = { openSettings(SpaceSettingsCategory.DISPLAY) },
                onDismiss = {
                    feedback(SpaceSfxEvent.BACK)
                    showQuickControls = false
                }
            )
        }

        val overlayAlpha = maxOf(exitFade.value, launchProgress.value * 0.88f).coerceIn(0f, 1f)
        if (overlayAlpha > 0.001f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = overlayAlpha }
                    .background(scheme.surface)
            )
        }

        if (isLaunching || isExiting) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                event.changes.forEach { it.consume() }
                            }
                        }
                    }
            )
        }
    }
}

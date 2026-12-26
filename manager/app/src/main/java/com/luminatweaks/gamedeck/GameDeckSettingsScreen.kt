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

@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class
)

package com.luminatweaks.gamedeck

import android.hardware.display.DisplayManager
import android.os.Build
import android.provider.Settings
import android.view.Display
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerticalAlignCenter
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.ViewQuilt
import androidx.compose.material.icons.rounded.ViewSidebar
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.luminatweaks.service.FloatingFpsService
import com.luminatweaks.ui.component.LuminaBackButton
import com.luminatweaks.ui.component.luminaHazeHeader
import com.luminatweaks.ui.component.pressScale
import com.luminatweaks.ui.screen.FloatingFpsPrefs
import com.luminatweaks.ui.screen.TelemetryOverlayScreen
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private enum class DeckSettingsPage {
    MAIN,
    WIDGETS,
    SCREEN_RECORD,
    FPS_METER,
    COLOR_FILTER,
    CROSSHAIR,
    MAPPING,
    GAME_LOCK,
    SPACE
}

@Composable
fun GameDeckSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme

    var config by remember { mutableStateOf(GameDeckPrefs.load(context)) }
    var widgets by remember { mutableStateOf(GameDeckPrefs.loadWidgets(context)) }
    var screenRecord by remember { mutableStateOf(ScreenRecordPrefs.load(context)) }
    var fpsConfig by remember { mutableStateOf(FloatingFpsPrefs.load(context)) }
    var colorFilter by remember { mutableStateOf(ColorFilterPrefs.load(context)) }
    var crosshair by remember { mutableStateOf(CrosshairPrefs.load(context)) }
    var mapping by remember { mutableStateOf(MappingStore.load(context)) }
    var gameLock by remember { mutableStateOf(GameLockPrefs.load(context)) }
    val recordSession by GameDeckRecordService.sessionState.collectAsState()

    var busy by remember { mutableStateOf(false) }
    var page by rememberSaveable { mutableStateOf(DeckSettingsPage.MAIN) }
    var showResetPanelDialog by remember { mutableStateOf(false) }
    var showResetWidgetsDialog by remember { mutableStateOf(false) }

    LaunchedEffect(page) {
        when (page) {
            DeckSettingsPage.MAIN -> {
                config = GameDeckPrefs.load(context)
                widgets = GameDeckPrefs.loadWidgets(context)
                screenRecord = ScreenRecordPrefs.load(context)
                fpsConfig = FloatingFpsPrefs.load(context)
                colorFilter = ColorFilterPrefs.load(context)
                crosshair = CrosshairPrefs.load(context)
                mapping = MappingStore.load(context)
                gameLock = GameLockPrefs.load(context)
            }
            DeckSettingsPage.WIDGETS -> widgets = GameDeckPrefs.loadWidgets(context)
            DeckSettingsPage.SCREEN_RECORD -> screenRecord = ScreenRecordPrefs.load(context)
            DeckSettingsPage.FPS_METER -> fpsConfig = FloatingFpsPrefs.load(context)
            DeckSettingsPage.COLOR_FILTER -> colorFilter = ColorFilterPrefs.load(context)
            DeckSettingsPage.CROSSHAIR -> crosshair = CrosshairPrefs.load(context)
            DeckSettingsPage.MAPPING -> mapping = MappingStore.load(context)
            DeckSettingsPage.GAME_LOCK -> gameLock = GameLockPrefs.load(context)
            DeckSettingsPage.SPACE -> Unit
        }
    }

    BackHandler(enabled = page != DeckSettingsPage.MAIN) {
        page = DeckSettingsPage.MAIN
    }

    fun tick() {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    fun syncIfEnabled() {
        if (config.enabled) {
            GameDeckService.sync(context, config)
        }
    }

    fun save(updated: GameDeckConfig) {
        val safe = updated.copy(
            autoGame = true,
            telemetryStyle = GameDeckTelemetryStyle.RING,
            density = GameDeckDensity.COMFORTABLE,
            blurRadiusDp = 24,
            cornerRadiusDp = 24,
            panelHeightPercent = 86,
            showRailApps = true,
            autoCollapseOnAppLaunch = true,
            handleHeightDp = 48
        )
        config = safe
        GameDeckPrefs.save(context, safe)
        if (safe.enabled) {
            GameDeckService.sync(context, safe)
        }
    }

    fun saveWidgets(updated: GameDeckPrefs.DashboardWidgets) {
        widgets = updated
        GameDeckPrefs.saveWidgets(context, updated)
        syncIfEnabled()
    }

    fun saveColorFilter(updated: ColorFilterConfig) {
        val prev = colorFilter
        val safe = updated.sanitized()
        colorFilter = safe
        ColorFilterPrefs.save(context, safe)
        val visualChanged = prev.enabled != safe.enabled || prev.saturation != safe.saturation
        if (visualChanged) {
            if (!safe.enabled || safe.isIdentity) {
                ColorFilterRoot.restoreSmooth(context, pauseMs = 150L, clearOnlyIfSaved = false)
            } else {
                ColorFilterRoot.applySmooth(context, safe, pauseBeforeMs = if (!prev.enabled) 120L else 0L)
            }
        }
        syncIfEnabled()
    }

    fun setEnabled(enabled: Boolean) {
        tick()
        if (enabled) {
            busy = true
            scope.launch {
                val granted = GameDeckService.ensureOverlayPermission(context)
                busy = false
                if (granted) {
                    save(config.copy(enabled = true))
                }
            }
        } else {
            val updated = config.copy(enabled = false, autoGame = true)
            config = updated
            GameDeckPrefs.save(context, updated)
            GameDeckService.sync(context, updated)
        }
    }

    val activeWidgetCount = remember(widgets) {
        orderedWidgetsList(widgets).count { isWidgetEnabledInPrefs(widgets, it) }
    }
    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val handleDisabled = config.handleStyle == GameDeckHandleStyle.HIDDEN

    AnimatedContent(
        targetState = page,
        transitionSpec = {
            val forward = targetState != DeckSettingsPage.MAIN
            if (forward) {
                (slideInHorizontally(tween(240, easing = DeckMotion.EmphasizedDecelerate)) { it / 5 } +
                    fadeIn(tween(200, easing = DeckMotion.EmphasizedDecelerate))) togetherWith
                    (slideOutHorizontally(tween(200, easing = DeckMotion.EmphasizedAccelerate)) { -it / 8 } +
                        fadeOut(tween(140, easing = DeckMotion.EmphasizedAccelerate)))
            } else {
                (slideInHorizontally(tween(240, easing = DeckMotion.EmphasizedDecelerate)) { -it / 8 } +
                    fadeIn(tween(200, easing = DeckMotion.EmphasizedDecelerate))) togetherWith
                    (slideOutHorizontally(tween(200, easing = DeckMotion.EmphasizedAccelerate)) { it / 5 } +
                        fadeOut(tween(140, easing = DeckMotion.EmphasizedAccelerate)))
            }
        },
        label = "gameDeckSettingsPageTransition"
    ) { currentPage ->
        when (currentPage) {
            DeckSettingsPage.SPACE -> {
                LuminaSpaceScreen(onBack = { page = DeckSettingsPage.MAIN })
            }

            DeckSettingsPage.WIDGETS -> {
                DashboardWidgetsSubpage(
                    widgets = widgets,
                    navBottomInset = navBottomInset,
                    onTick = ::tick,
                    onChangeWidgets = ::saveWidgets,
                    onRequestReset = {
                        tick()
                        showResetWidgetsDialog = true
                    },
                    onBack = { page = DeckSettingsPage.MAIN }
                )
            }

            DeckSettingsPage.SCREEN_RECORD -> {
                ScreenRecordSettingsSubpage(
                    config = screenRecord,
                    navBottomInset = navBottomInset,
                    onTick = ::tick,
                    onChange = { updated ->
                        screenRecord = updated
                        ScreenRecordPrefs.save(context, updated)
                        syncIfEnabled()
                    },
                    onBack = { page = DeckSettingsPage.MAIN }
                )
            }

            DeckSettingsPage.FPS_METER -> {
                val displayHz = remember(context) {
                    runCatching {
                        context.getSystemService(DisplayManager::class.java)
                            ?.getDisplay(Display.DEFAULT_DISPLAY)
                            ?.refreshRate
                            ?.roundToInt()
                            ?.coerceAtLeast(60)
                    }.getOrNull() ?: 60
                }
                TelemetryOverlayScreen(
                    config = fpsConfig,
                    targetHz = displayHz,
                    onConfigChange = { updated ->
                        fpsConfig = updated
                        FloatingFpsPrefs.save(context, updated)
                        if (updated.enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
                            scope.launch {
                                val granted = FloatingFpsService.ensureOverlayPermission(context)
                                if (granted) FloatingFpsService.sync(context, updated)
                            }
                        } else {
                            FloatingFpsService.sync(context, updated)
                        }
                        syncIfEnabled()
                    },
                    onBack = { page = DeckSettingsPage.MAIN }
                )
            }

            DeckSettingsPage.COLOR_FILTER -> {
                ColorFilterSettingsSubpage(
                    config = colorFilter,
                    navBottomInset = navBottomInset,
                    onTick = ::tick,
                    onChange = ::saveColorFilter,
                    onBack = { page = DeckSettingsPage.MAIN }
                )
            }

            DeckSettingsPage.CROSSHAIR -> {
                CrosshairSettingsSubpage(
                    config = crosshair,
                    navBottomInset = navBottomInset,
                    onTick = ::tick,
                    onChange = { updated ->
                        crosshair = updated
                        CrosshairPrefs.save(context, updated)
                        syncIfEnabled()
                    },
                    onBack = { page = DeckSettingsPage.MAIN }
                )
            }

            DeckSettingsPage.MAPPING -> {
                MappingSettingsSubpage(
                    config = mapping,
                    navBottomInset = navBottomInset,
                    onTick = ::tick,
                    onChange = { updated ->
                        mapping = updated
                        MappingStore.save(context, updated)
                        syncIfEnabled()
                    },
                    onBack = { page = DeckSettingsPage.MAIN }
                )
            }

            DeckSettingsPage.GAME_LOCK -> {
                GameLockSettingsSubpage(
                    config = gameLock,
                    panelSide = config.side,
                    handleStyle = config.handleStyle,
                    navBottomInset = navBottomInset,
                    onTick = ::tick,
                    onChange = { updated ->
                        val safe = updated.sanitized()
                        gameLock = safe
                        GameLockPrefs.save(context, safe)
                        syncIfEnabled()
                    },
                    onBack = { page = DeckSettingsPage.MAIN }
                )
            }

            DeckSettingsPage.MAIN -> {
                val listState = rememberLazyListState()
                val hazeState = remember { HazeState() }
                val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())

                Scaffold(
                    modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
                    contentWindowInsets = WindowInsets(0.dp),
                    containerColor = scheme.background,
                    topBar = {
                        Box(
                            modifier = Modifier.luminaHazeHeader(
                                hazeState = hazeState,
                                surfaceColor = scheme.background,
                                overlappedFraction = scrollBehavior.state.overlappedFraction
                            )
                        ) {
                            LargeFlexibleTopAppBar(
                                title = {
                                    Text(
                                        text = "Side Panel",
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                navigationIcon = {
                                    LuminaBackButton(
                                        onBack = onBack,
                                        contentDescription = deckLabel("Kembali", "Back")
                                    )
                                },
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = Color.Transparent,
                                    scrolledContainerColor = Color.Transparent
                                ),
                                scrollBehavior = scrollBehavior,
                                windowInsets = WindowInsets(0, 0, 0, 0)
                            )
                        }
                    }
                ) { innerPadding ->
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .hazeSource(state = hazeState),
                        contentPadding = PaddingValues(
                            top = innerPadding.calculateTopPadding() + 6.dp,
                            bottom = navBottomInset + 28.dp,
                            start = 16.dp,
                            end = 16.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        item(key = "hero_stage") {
                            GameDeckHeroStage(
                                enabled = config.enabled,
                                busy = busy,
                                onToggleEnabled = { setEnabled(it) }
                            )
                        }

                        item(key = "preview_stage") {
                            GameDeckPreviewCard(config = config)
                        }

                        if (LUMINA_SPACE_ENABLED) {
                            item(key = "lumina_space_entry") {
                                LuminaSpaceEntryCard(
                                    onClick = {
                                        tick()
                                        page = DeckSettingsPage.SPACE
                                    }
                                )
                            }
                        }

                        item(key = "appearance_group") {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                DeckGroupHeader(
                                    icon = Icons.Rounded.Tune,
                                    title = deckLabel("Tampilan", "Appearance")
                                )
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    DeckConnectedSideSelectorRow(
                                        index = 0,
                                        count = 2,
                                        side = config.side,
                                        onSelectSide = { newSide ->
                                            if (newSide != config.side) {
                                                tick()
                                                save(config.copy(side = newSide))
                                            }
                                        }
                                    )

                                    DeckConnectedOpacityRow(
                                        index = 1,
                                        count = 2,
                                        icon = Icons.Rounded.Opacity,
                                        title = deckLabel("Transparansi panel", "Panel opacity"),
                                        opacity = config.opacity,
                                        minOpacity = 0.45f,
                                        onOpacityChange = { newOpacity ->
                                            save(config.copy(opacity = newOpacity))
                                        }
                                    )
                                }
                            }
                        }

                        item(key = "panel_custom_group") {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                DeckGroupHeader(
                                    icon = Icons.Rounded.ViewQuilt,
                                    title = deckLabel("Panel & layout", "Panel & layout")
                                )
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    DeckConnectedActionRow(
                                        index = 0,
                                        count = 1,
                                        icon = Icons.Rounded.Widgets,
                                        title = deckLabel("Widget dashboard", "Dashboard widgets"),
                                        subtitle = deckLabel(
                                            "Atur urutan dan visibilitas (%1\$d/%2\$d aktif)",
                                            "Manage order and visibility (%1\$d/%2\$d active)"
                                        ).format(activeWidgetCount, DEFAULT_DASHBOARD_WIDGET_ORDER.size),
                                        onClick = {
                                            tick()
                                            page = DeckSettingsPage.WIDGETS
                                        }
                                    )
                                }
                            }
                        }

                        item(key = "features_group") {
                            val recLive = recordSession.isRecording && !recordSession.isPaused
                            val recPaused = recordSession.isRecording && recordSession.isPaused
                            Column(modifier = Modifier.fillMaxWidth()) {
                                DeckGroupHeader(
                                    icon = Icons.Rounded.SportsEsports,
                                    title = deckLabel("Utilitas", "Utilities")
                                )
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    DeckConnectedActionRow(
                                        index = 0,
                                        count = 6,
                                        icon = Icons.Rounded.Videocam,
                                        title = deckLabel("Rekam layar", "Screen record"),
                                        subtitle = when {
                                            recordSession.isSaving -> deckLabel("Menyimpan rekaman...", "Saving recording...")
                                            recPaused -> "${deckLabel("Dijeda", "Paused")} · ${formatRecordDuration(recordSession.elapsedSec)}"
                                            recLive -> "${deckLabel("Merekam", "Recording")} · ${formatRecordDuration(recordSession.elapsedSec)}"
                                            else -> "${screenRecord.quality.localizedLabel()} · ${screenRecord.fps} FPS · ${screenRecord.audioMode.localizedLabel()}"
                                        },
                                        trailingLabel = when {
                                            recordSession.isSaving -> deckLabel("SIMPAN", "SAVING")
                                            recPaused -> deckLabel("JEDA", "PAUSED")
                                            recLive -> "LIVE"
                                            else -> null
                                        },
                                        trailingIsError = recLive,
                                        iconActive = recLive || recPaused || recordSession.isSaving,
                                        onClick = {
                                            tick()
                                            page = DeckSettingsPage.SCREEN_RECORD
                                        }
                                    )

                                    DeckConnectedActionRow(
                                        index = 1,
                                        count = 6,
                                        icon = Icons.Rounded.Speed,
                                        title = "FPS Meter",
                                        subtitle = if (fpsConfig.enabled) {
                                            deckLabel(
                                                "Aktif · %1\$d metrik tampil",
                                                "On · %1\$d metrics visible"
                                            ).format(fpsConfig.activeModuleCount)
                                        } else {
                                            deckLabel("Overlay FPS & telemetri langsung", "Live FPS & telemetry overlay")
                                        },
                                        trailingLabel = if (fpsConfig.enabled) "ON" else null,
                                        iconActive = fpsConfig.enabled,
                                        onClick = {
                                            tick()
                                            page = DeckSettingsPage.FPS_METER
                                        }
                                    )

                                    DeckConnectedActionRow(
                                        index = 2,
                                        count = 6,
                                        icon = Icons.Rounded.Palette,
                                        title = deckLabel("Skema warna", "Color filter"),
                                        subtitle = if (colorFilter.enabled) {
                                            deckLabel("Saturasi %1\$d%%", "Saturation %1\$d%%")
                                                .format((colorFilter.saturation + 5) / 10)
                                        } else {
                                            deckLabel("Atur saturasi warna layar", "Adjust display saturation")
                                        },
                                        trailingLabel = if (colorFilter.enabled) "ON" else null,
                                        iconActive = colorFilter.enabled,
                                        onClick = {
                                            tick()
                                            page = DeckSettingsPage.COLOR_FILTER
                                        }
                                    )

                                    DeckConnectedActionRow(
                                        index = 3,
                                        count = 6,
                                        icon = Icons.Rounded.GpsFixed,
                                        title = "Crosshair",
                                        subtitle = if (crosshair.enabled) {
                                            "${deckLabel("Aktif", "On")} · ${crosshair.style.localizedLabel()}"
                                        } else {
                                            deckLabel("Bidik kustom di tengah layar", "Custom center screen reticle")
                                        },
                                        trailingLabel = if (crosshair.enabled) "ON" else null,
                                        iconActive = crosshair.enabled,
                                        onClick = {
                                            tick()
                                            page = DeckSettingsPage.CROSSHAIR
                                        }
                                    )

                                    DeckConnectedActionRow(
                                        index = 4,
                                        count = 6,
                                        icon = Icons.Rounded.Gesture,
                                        title = deckLabel("Mapping & makro", "Mapping & macro"),
                                        subtitle = when {
                                            mapping.enabled -> deckLabel(
                                                "Aktif · %1\$d trigger · %2\$d makro",
                                                "On · %1\$d triggers · %2\$d macros"
                                            ).format(mapping.buttons.size, mapping.macros.size)
                                            mapping.macros.isNotEmpty() || mapping.buttons.isNotEmpty() -> deckLabel(
                                                "%1\$d trigger · %2\$d makro tersimpan",
                                                "%1\$d triggers · %2\$d macros saved"
                                            ).format(mapping.buttons.size, mapping.macros.size)
                                            else -> deckLabel("Kelola & impor preset makro", "Manage & import macro presets")
                                        },
                                        trailingLabel = if (mapping.enabled) "ON" else null,
                                        iconActive = mapping.enabled,
                                        onClick = {
                                            tick()
                                            page = DeckSettingsPage.MAPPING
                                        }
                                    )

                                    DeckConnectedActionRow(
                                        index = 5,
                                        count = 6,
                                        icon = Icons.Rounded.Shield,
                                        title = deckLabel("Anti sentuh tepi", "Edge touch guard"),
                                        subtitle = if (gameLock.edgeAntiTouchDp > 0) {
                                            deckLabel(
                                                "Aktif · %1\$d dp di keempat sisi",
                                                "On · %1\$d dp on all sides"
                                            ).format(gameLock.edgeAntiTouchDp)
                                        } else {
                                            deckLabel("Cegah sentuhan tepi layar", "Prevent edge touches")
                                        },
                                        trailingLabel = if (gameLock.edgeAntiTouchDp > 0) "${gameLock.edgeAntiTouchDp}dp" else null,
                                        iconActive = gameLock.edgeAntiTouchDp > 0,
                                        onClick = {
                                            tick()
                                            page = DeckSettingsPage.GAME_LOCK
                                        }
                                    )
                                }
                            }
                        }

                        item(key = "handle_group") {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                DeckGroupHeader(
                                    icon = Icons.Rounded.TouchApp,
                                    title = deckLabel("Handle tepi", "Edge handle")
                                )
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    DeckConnectedOptionChipsRow(
                                        index = 0,
                                        count = 4,
                                        icon = Icons.Rounded.Visibility,
                                        title = deckLabel("Gaya handle", "Handle style"),
                                        options = listOf(
                                            GameDeckHandleStyle.PILL to "Pill",
                                            GameDeckHandleStyle.LINE to deckLabel("Garis", "Line"),
                                            GameDeckHandleStyle.HIDDEN to deckLabel("Sembunyi", "Hidden")
                                        ),
                                        selected = config.handleStyle,
                                        onSelect = { hs ->
                                            tick()
                                            save(config.copy(handleStyle = hs))
                                        }
                                    )

                                    DeckConnectedOpacityRow(
                                        index = 1,
                                        count = 4,
                                        icon = Icons.Rounded.Opacity,
                                        title = deckLabel("Opasitas handle", "Handle opacity"),
                                        opacity = config.handleAlpha,
                                        minOpacity = 0.25f,
                                        enabled = !handleDisabled,
                                        onOpacityChange = { a ->
                                            save(config.copy(handleAlpha = a))
                                        }
                                    )

                                    DeckConnectedSwitchRow(
                                        index = 2,
                                        count = 4,
                                        icon = Icons.Rounded.AutoAwesome,
                                        title = deckLabel("Animasi petunjuk handle", "Handle hint glow"),
                                        subtitle = deckLabel(
                                            "Tonjolkan handle sesaat setelah overlay pertama muncul",
                                            "Briefly emphasize the handle when the overlay first appears"
                                        ),
                                        checked = config.handleHintPulse,
                                        enabled = !handleDisabled,
                                        onCheckedChange = { next ->
                                            tick()
                                            save(config.copy(handleHintPulse = next))
                                        }
                                    )

                                    DeckConnectedActionRow(
                                        index = 3,
                                        count = 4,
                                        icon = Icons.Rounded.VerticalAlignCenter,
                                        title = deckLabel("Posisi vertikal handle", "Handle vertical position"),
                                        subtitle = if (config.edgeYOffsetPx == 0) {
                                            deckLabel("Posisi sudah berada di tengah tepi layar", "Centered along the screen edge")
                                        } else {
                                            deckLabel(
                                                "Geseran tersimpan: %1\$d px dari tengah",
                                                "Saved offset: %1\$d px from center"
                                            ).format(config.edgeYOffsetPx)
                                        },
                                        enabled = config.edgeYOffsetPx != 0,
                                        trailingLabel = if (config.edgeYOffsetPx != 0) deckLabel("Tengahkan", "Center") else null,
                                        showChevron = false,
                                        onClick = {
                                            if (config.edgeYOffsetPx != 0) {
                                                tick()
                                                save(config.copy(edgeYOffsetPx = 0))
                                            }
                                        }
                                    )
                                }
                            }
                        }

                        item(key = "behavior_group") {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                DeckGroupHeader(
                                    icon = Icons.Rounded.AutoAwesome,
                                    title = deckLabel("Perilaku", "Behavior")
                                )
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    DeckConnectedSwitchRow(
                                        index = 0,
                                        count = 1,
                                        icon = Icons.Rounded.Vibration,
                                        title = deckLabel("Umpan balik getar", "Haptic feedback"),
                                        subtitle = deckLabel(
                                            "Berikan getaran ringan saat mengetuk tab dan tombol rail",
                                            "Play a subtle tick when tapping rail tabs and shortcuts"
                                        ),
                                        checked = config.hapticEnabled,
                                        onCheckedChange = { next ->
                                            tick()
                                            save(config.copy(hapticEnabled = next))
                                        }
                                    )
                                }
                            }
                        }

                        item(key = "maintenance_group") {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                DeckGroupHeader(
                                    icon = Icons.Rounded.RestartAlt,
                                    title = deckLabel("Pemeliharaan", "Maintenance")
                                )
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    DeckConnectedActionRow(
                                        index = 0,
                                        count = 2,
                                        icon = Icons.Rounded.Widgets,
                                        title = deckLabel("Reset urutan widget", "Reset widget layout"),
                                        subtitle = deckLabel(
                                            "Aktifkan ulang dan urutkan semua widget ke bawaan",
                                            "Re-enable and reorder every dashboard widget to default"
                                        ),
                                        onClick = {
                                            tick()
                                            showResetWidgetsDialog = true
                                        }
                                    )

                                    DeckConnectedActionRow(
                                        index = 1,
                                        count = 2,
                                        icon = Icons.Rounded.RestartAlt,
                                        title = deckLabel("Pulihkan pengaturan panel", "Restore panel defaults"),
                                        subtitle = deckLabel(
                                            "Kembalikan tampilan, handle, dan perilaku tanpa menghapus pintasan",
                                            "Reset appearance, handle, and behavior without clearing apps"
                                        ),
                                        onClick = {
                                            tick()
                                            showResetPanelDialog = true
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showResetWidgetsDialog) {
        DeckConfirmDialog(
            icon = Icons.Rounded.Widgets,
            title = deckLabel("Reset urutan widget?", "Reset widget layout?"),
            body = deckLabel(
                "Semua 9 widget tab Mode akan diaktifkan kembali dan dikembalikan ke urutan bawaan.",
                "All 9 Mode tab widgets will be re-enabled and returned to the default order."
            ),
            confirmLabel = "Reset",
            onDismiss = { showResetWidgetsDialog = false },
            onConfirm = {
                tick()
                showResetWidgetsDialog = false
                val defaults = GameDeckPrefs.resetWidgets(context)
                widgets = defaults
                syncIfEnabled()
            }
        )
    }

    if (showResetPanelDialog) {
        DeckConfirmDialog(
            icon = Icons.Rounded.RestartAlt,
            title = deckLabel("Pulihkan pengaturan panel?", "Restore panel defaults?"),
            body = deckLabel(
                "Tampilan, handle, dan perilaku kembali ke bawaan. Daftar pintasan aplikasi tetap disimpan.",
                "Appearance, handle, and behavior return to defaults. Your quick app shortcuts stay saved."
            ),
            confirmLabel = deckLabel("Pulihkan", "Restore"),
            onDismiss = { showResetPanelDialog = false },
            onConfirm = {
                tick()
                showResetPanelDialog = false
                save(config.restoredDefaults())
            }
        )
    }
}

@Composable
private fun DashboardWidgetsSubpage(
    widgets: GameDeckPrefs.DashboardWidgets,
    navBottomInset: Dp,
    onTick: () -> Unit,
    onChangeWidgets: (GameDeckPrefs.DashboardWidgets) -> Unit,
    onRequestReset: () -> Unit,
    onBack: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val listState = rememberLazyListState()
    val hazeState = remember { HazeState() }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())

    val ordered = remember(widgets) { orderedWidgetsList(widgets) }
    val activeKeys = remember(ordered, widgets) { ordered.filter { isWidgetEnabledInPrefs(widgets, it) } }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0.dp),
        containerColor = scheme.background,
        topBar = {
            Box(
                modifier = Modifier.luminaHazeHeader(
                    hazeState = hazeState,
                    surfaceColor = scheme.background,
                    overlappedFraction = scrollBehavior.state.overlappedFraction
                )
            ) {
                LargeFlexibleTopAppBar(
                    title = {
                        Text(
                            text = deckLabel("Widget dashboard", "Dashboard widgets"),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    navigationIcon = {
                        LuminaBackButton(
                            onBack = onBack,
                            contentDescription = deckLabel("Kembali", "Back")
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = Color.Transparent
                    ),
                    scrollBehavior = scrollBehavior,
                    windowInsets = WindowInsets(0, 0, 0, 0)
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = hazeState),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 6.dp,
                bottom = navBottomInset + 28.dp,
                start = 16.dp,
                end = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            item(key = "widgets_list_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Widgets,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = deckLabel("Urutan & visibilitas", "Order & visibility"),
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = deckLabel(
                            "%1\$d/%2\$d aktif",
                            "%1\$d/%2\$d active"
                        ).format(activeKeys.size, DEFAULT_DASHBOARD_WIDGET_ORDER.size),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = scheme.onSurfaceVariant
                    )
                }
            }

            itemsIndexed(
                items = ordered,
                key = { _, key -> key }
            ) { idx, key ->
                val enabled = isWidgetEnabledInPrefs(widgets, key)
                val activeIndex = activeKeys.indexOf(key)
                val canMoveUp = enabled && activeIndex > 0
                val canMoveDown = enabled && activeIndex in 0 until activeKeys.lastIndex
                val canDisable = !enabled || activeKeys.size > 1

                DashboardWidgetItemRow(
                    modifier = Modifier.animateItem(),
                    index = idx,
                    count = ordered.size,
                    orderNumber = if (enabled) activeIndex + 1 else null,
                    widgetKey = key,
                    enabled = enabled,
                    canMoveUp = canMoveUp,
                    canMoveDown = canMoveDown,
                    canToggle = canDisable,
                    onMoveUp = {
                        moveActiveWidget(widgets, key, -1)?.let { next ->
                            onTick()
                            onChangeWidgets(next)
                        }
                    },
                    onMoveDown = {
                        moveActiveWidget(widgets, key, 1)?.let { next ->
                            onTick()
                            onChangeWidgets(next)
                        }
                    },
                    onToggle = {
                        toggleWidgetInPrefs(widgets, key)?.let { next ->
                            onTick()
                            onChangeWidgets(next)
                        }
                    }
                )
            }

            item(key = "widgets_reset_footer") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    DeckConnectedActionRow(
                        index = 0,
                        count = 1,
                        icon = Icons.Rounded.RestartAlt,
                        title = deckLabel("Reset urutan widget", "Reset widget layout"),
                        subtitle = deckLabel(
                            "Aktifkan ulang dan kembalikan susunan ke bawaan",
                            "Re-enable and restore the default widget arrangement"
                        ),
                        onClick = onRequestReset
                    )
                }
            }
        }
    }
}

@Composable
private fun DashboardWidgetItemRow(
    index: Int,
    count: Int,
    orderNumber: Int?,
    widgetKey: String,
    enabled: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    canToggle: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val shape = deckGroupedShape(index = index, count = count, outer = 26.dp, inner = 4.dp)
    val bg by animateColorAsState(
        targetValue = if (enabled) scheme.surfaceContainerHigh else scheme.surfaceContainerLow,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "widgetRowBg"
    )
    val noPad = remember { PlatformTextStyle(includeFontPadding = false) }
    val src = remember { MutableInteractionSource() }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(pressScale(src, 0.99f, canToggle))
            .clip(shape)
            .background(bg)
            .semantics {
                role = Role.Switch
                toggleableState = if (enabled) ToggleableState.On else ToggleableState.Off
            }
            .clickable(
                enabled = canToggle,
                interactionSource = src,
                indication = null,
                onClick = onToggle
            )
            .padding(start = 14.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    if (enabled) scheme.primary.copy(alpha = 0.14f)
                    else scheme.surfaceContainerHighest
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = widgetIcon(widgetKey),
                contentDescription = null,
                tint = if (enabled) scheme.primary else scheme.onSurfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.size(19.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (orderNumber != null) {
                    Text(
                        text = "$orderNumber",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                            platformStyle = noPad
                        ),
                        color = scheme.primary
                    )
                }
                Text(
                    text = widgetTitle(widgetKey),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (enabled) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (enabled) scheme.onSurface else scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = widgetSubtitle(widgetKey),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.7f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (enabled) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onMoveUp,
                    enabled = canMoveUp,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowUp,
                        contentDescription = deckLabel("Geser ke atas", "Move up"),
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onMoveDown,
                    enabled = canMoveDown,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = deckLabel("Geser ke bawah", "Move down"),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Switch(
            checked = enabled,
            enabled = canToggle,
            onCheckedChange = null,
            thumbContent = {
                if (enabled) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = null,
                        tint = scheme.surfaceContainerHighest,
                        modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                }
            }
        )
    }
}

private fun orderedWidgetsList(widgets: GameDeckPrefs.DashboardWidgets): List<String> {
    val base = GameDeckPrefs.normalizeWidgetOrder(widgets.order.joinToString(","))
    val active = base.filter { isWidgetEnabledInPrefs(widgets, it) }
    val inactive = base.filterNot { isWidgetEnabledInPrefs(widgets, it) }
    return (active + inactive).distinct()
}

private fun moveActiveWidget(
    cur: GameDeckPrefs.DashboardWidgets,
    key: String,
    delta: Int
): GameDeckPrefs.DashboardWidgets? {
    val ordered = orderedWidgetsList(cur)
    val active = ordered.filter { isWidgetEnabledInPrefs(cur, it) }.toMutableList()
    val inactive = ordered.filterNot { isWidgetEnabledInPrefs(cur, it) }
    val from = active.indexOf(key)
    val to = from + delta
    if (from == -1 || to !in active.indices) return null
    val moved = active.removeAt(from)
    active.add(to, moved)
    return cur.copy(order = active + inactive)
}

private fun toggleWidgetInPrefs(
    cur: GameDeckPrefs.DashboardWidgets,
    key: String
): GameDeckPrefs.DashboardWidgets? {
    val ordered = orderedWidgetsList(cur)
    val currentlyEnabled = isWidgetEnabledInPrefs(cur, key)
    val active = ordered.filter { isWidgetEnabledInPrefs(cur, it) }.toMutableList()
    val inactive = ordered.filterNot { isWidgetEnabledInPrefs(cur, it) }.toMutableList()
    if (currentlyEnabled) {
        if (active.size <= 1) return null
        active.remove(key)
        inactive.add(0, key)
    } else {
        inactive.remove(key)
        active.add(key)
    }
    val enabledSet = active.toSet()
    return cur.copy(
        showTelemetry = "telemetry" in enabledSet,
        showProfile = "profile" in enabledSet,
        showMusic = "music" in enabledSet,
        showRefreshRate = "refresh_rate" in enabledSet,
        showChargeHold = "charge_hold" in enabledSet,
        showFpsMonitor = "fps_monitor" in enabledSet,
        showScreenRecord = "screen_record" in enabledSet,
        showFpsLog = "fps_log" in enabledSet,
        showSliders = "sliders" in enabledSet,
        order = active + inactive
    )
}

private fun isWidgetEnabledInPrefs(widgets: GameDeckPrefs.DashboardWidgets, key: String): Boolean = when (key) {
    "telemetry" -> widgets.showTelemetry
    "profile" -> widgets.showProfile
    "music" -> widgets.showMusic
    "refresh_rate" -> widgets.showRefreshRate
    "charge_hold" -> widgets.showChargeHold
    "fps_monitor" -> widgets.showFpsMonitor
    "screen_record" -> widgets.showScreenRecord
    "fps_log" -> widgets.showFpsLog
    "sliders" -> widgets.showSliders
    else -> false
}

private fun widgetIcon(key: String): ImageVector = when (key) {
    "telemetry" -> Icons.Rounded.Memory
    "profile" -> Icons.Rounded.Bolt
    "music" -> Icons.Rounded.MusicNote
    "refresh_rate" -> Icons.Rounded.Speed
    "charge_hold" -> Icons.Rounded.BatteryChargingFull
    "fps_monitor" -> Icons.Rounded.Insights
    "screen_record" -> Icons.Rounded.Videocam
    "fps_log" -> Icons.Rounded.Analytics
    "sliders" -> Icons.Rounded.Tune
    else -> Icons.Rounded.Widgets
}

@Composable
private fun widgetTitle(key: String): String = when (key) {
    "telemetry" -> "CPU & GPU"
    "profile" -> deckLabel("Performa", "Performance")
    "music" -> deckLabel("Musik", "Music")
    "refresh_rate" -> "Refresh rate"
    "charge_hold" -> "ChargeHold"
    "fps_monitor" -> "FPS Monitor"
    "screen_record" -> deckLabel("Rekam layar", "Screen record")
    "fps_log" -> deckLabel("Rekam FPS", "Record FPS")
    "sliders" -> deckLabel("Kecerahan & volume", "Brightness & volume")
    else -> key
}

@Composable
private fun widgetSubtitle(key: String): String = when (key) {
    "telemetry" -> deckLabel("Beban CPU/GPU & suhu", "CPU/GPU load & temp")
    "profile" -> deckLabel("Eco, Balanced, Perf", "Eco, Balanced, Perf")
    "music" -> deckLabel("Kontrol media aktif", "Active media control")
    "refresh_rate" -> deckLabel("Pilih Hz per game", "Pick Hz per game")
    "charge_hold" -> deckLabel("Tahan cas saat main", "Hold charge in game")
    "fps_monitor" -> deckLabel("Toggle overlay FPS", "Toggle FPS overlay")
    "screen_record" -> deckLabel("Rekam layar sesi", "Record session video")
    "fps_log" -> deckLabel("Log benchmark FPS", "FPS benchmark log")
    "sliders" -> deckLabel("Kecerahan & volume", "Brightness & volume")
    else -> ""
}

@Composable
internal fun DeckGroupHeader(
    icon: ImageVector,
    title: String
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = scheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = scheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun GameDeckHeroStage(
    enabled: Boolean,
    busy: Boolean,
    onToggleEnabled: (Boolean) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val heroContainer by animateColorAsState(
        targetValue = if (enabled) scheme.primaryContainer else scheme.surfaceContainerHigh,
        animationSpec = motion.defaultEffectsSpec<Color>(),
        label = "deckHeroContainer"
    )
    val heroContent by animateColorAsState(
        targetValue = if (enabled) scheme.onPrimaryContainer else scheme.onSurface,
        animationSpec = motion.defaultEffectsSpec<Color>(),
        label = "deckHeroContent"
    )
    val subContent = if (enabled) {
        scheme.onPrimaryContainer.copy(alpha = 0.78f)
    } else {
        scheme.onSurfaceVariant
    }

    val toggleSource = remember { MutableInteractionSource() }
    val toggleScale = pressScale(toggleSource, 0.985f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(toggleScale)
            .clip(RoundedCornerShape(28.dp))
            .background(heroContainer)
            .semantics {
                role = Role.Switch
                toggleableState = if (enabled) ToggleableState.On else ToggleableState.Off
            }
            .clickable(
                interactionSource = toggleSource,
                indication = null,
                enabled = !busy
            ) { onToggleEnabled(!enabled) }
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    if (enabled) scheme.primary else scheme.primary.copy(alpha = 0.14f)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.SportsEsports,
                contentDescription = null,
                tint = if (enabled) scheme.onPrimary else scheme.primary,
                modifier = Modifier.size(24.dp)
            )
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Side Panel",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = heroContent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (enabled) {
                    deckLabel("Muncul otomatis saat bermain game", "Shows automatically while gaming")
                } else {
                    deckLabel("Nonaktif di semua layar", "Turned off everywhere")
                },
                style = MaterialTheme.typography.bodySmall,
                color = subContent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Switch(
            checked = enabled,
            enabled = !busy,
            onCheckedChange = onToggleEnabled,
            thumbContent = {
                if (enabled) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = null,
                        tint = scheme.surfaceContainerHighest,
                        modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                }
            }
        )
    }
}

@Composable
private fun GameDeckPreviewCard(config: GameDeckConfig) {
    val scheme = MaterialTheme.colorScheme
    val isLeft = config.side == GameDeckSide.LEFT
    val blurCue = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && config.blurRadiusDp > 0
    val panelBase = if (blurCue) lerp(scheme.surfaceContainerHigh, scheme.primary, 0.14f) else scheme.surfaceContainerHigh
    val panelColor = panelBase.copy(alpha = config.opacity.coerceIn(0.45f, 1f))
    val previewRadius = (config.cornerRadiusDp * 0.42f).coerceIn(6f, 14f)
    val panelHeightFrac = (config.panelHeightPercent.coerceIn(65, 95) / 100f)
    val dotColor = scheme.outlineVariant.copy(alpha = 0.38f)
    val primary = scheme.primary
    val onPrimary = scheme.onPrimary
    val secondary = scheme.secondaryContainer
    val outline = scheme.outlineVariant
    val sideLabel = if (isLeft) deckLabel("Kiri", "Left") else deckLabel("Kanan", "Right")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(scheme.surfaceContainerLow)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = deckLabel("Pratinjau langsung", "Live preview"),
                style = MaterialTheme.typography.labelLarge,
                color = scheme.onSurfaceVariant
            )
            Text(
                text = sideLabel,
                style = MaterialTheme.typography.labelSmall,
                color = scheme.primary
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(scheme.surfaceContainer)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val step = 14.dp.toPx()
                val r = 1.dp.toPx()
                var y = step / 2f
                while (y < size.height) {
                    var x = step / 2f
                    while (x < size.width) {
                        drawCircle(dotColor, r, Offset(x, y))
                        x += step
                    }
                    y += step
                }

                val padX = 10.dp.toPx()
                val pH = (size.height * panelHeightFrac).coerceAtLeast(48.dp.toPx())
                val pTop = (size.height - pH) / 2f
                val railW = 24.dp.toPx()
                val gap = 4.dp.toPx()
                val cardW = 108.dp.toPx()
                val corner = CornerRadius(previewRadius.dp.toPx(), previewRadius.dp.toPx())

                val railX = if (isLeft) padX else size.width - padX - railW
                val cardX = if (isLeft) railX + railW + gap else railX - gap - cardW

                drawRoundRect(panelColor, Offset(railX, pTop), Size(railW, pH), corner)
                drawRoundRect(panelColor, Offset(cardX, pTop), Size(cardW, pH), corner)

                val itemPad = 6.dp.toPx()
                drawRoundRect(
                    color = secondary,
                    topLeft = Offset(railX + 4.dp.toPx(), pTop + itemPad),
                    size = Size(railW - 8.dp.toPx(), 10.dp.toPx()),
                    cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                )
                drawRoundRect(
                    color = outline.copy(alpha = 0.45f),
                    topLeft = Offset(railX + 5.dp.toPx(), pTop + itemPad + 14.dp.toPx()),
                    size = Size(railW - 10.dp.toPx(), 8.dp.toPx()),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )

                val dotSize = 8.dp.toPx()
                var appY = pTop + itemPad + 30.dp.toPx()
                repeat(3) {
                    if (appY + dotSize < pTop + pH - itemPad) {
                        drawRoundRect(
                            color = primary.copy(alpha = 0.35f),
                            topLeft = Offset(railX + (railW - dotSize) / 2f, appY),
                            size = Size(dotSize, dotSize),
                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                        )
                        appY += dotSize + 5.dp.toPx()
                    }
                }

                val teleTop = pTop + 10.dp.toPx()
                val teleLeft = cardX + 10.dp.toPx()
                val teleW = cardW - 20.dp.toPx()
                val rad = 11.dp.toPx()
                val cy = teleTop + rad + 2.dp.toPx()
                val c1 = Offset(teleLeft + teleW * 0.28f, cy)
                val c2 = Offset(teleLeft + teleW * 0.72f, cy)
                val sw = 3.dp.toPx()
                drawCircle(outline.copy(alpha = 0.35f), rad, c1, style = Stroke(sw))
                drawArc(primary, -90f, 220f, false, Offset(c1.x - rad, c1.y - rad), Size(rad * 2, rad * 2), style = Stroke(sw, cap = StrokeCap.Round))
                drawCircle(outline.copy(alpha = 0.35f), rad, c2, style = Stroke(sw))
                drawArc(primary.copy(alpha = 0.78f), -90f, 160f, false, Offset(c2.x - rad, c2.y - rad), Size(rad * 2, rad * 2), style = Stroke(sw, cap = StrokeCap.Round))

                val pillY = teleTop + 34.dp.toPx()
                if (pillY + 12.dp.toPx() < pTop + pH - 8.dp.toPx()) {
                    drawRoundRect(secondary, Offset(teleLeft, pillY), Size(teleW, 11.dp.toPx()), CornerRadius(6.dp.toPx()))
                }
                val barY = pillY + 16.dp.toPx()
                if (barY + 10.dp.toPx() < pTop + pH - 6.dp.toPx()) {
                    val halfW = (teleW - 5.dp.toPx()) / 2f
                    drawRoundRect(outline.copy(alpha = 0.28f), Offset(teleLeft, barY), Size(halfW, 10.dp.toPx()), CornerRadius(5.dp.toPx()))
                    drawRoundRect(outline.copy(alpha = 0.28f), Offset(teleLeft + halfW + 5.dp.toPx(), barY), Size(halfW, 10.dp.toPx()), CornerRadius(5.dp.toPx()))
                }

                if (config.handleStyle != GameDeckHandleStyle.HIDDEN) {
                    val isLine = config.handleStyle == GameDeckHandleStyle.LINE
                    val hw = (if (isLine) 2.5f else 5f).dp.toPx()
                    val hh = (config.handleHeightDp * 0.62f).coerceIn(20f, 48f).dp.toPx()
                    val hx = if (isLeft) 2.dp.toPx() else size.width - 2.dp.toPx() - hw
                    val hy = (size.height - hh) / 2f
                    drawRoundRect(
                        color = primary.copy(alpha = config.handleAlpha.coerceIn(0.25f, 1f)),
                        topLeft = Offset(hx, hy),
                        size = Size(hw, hh),
                        cornerRadius = CornerRadius(hw / 2f, hw / 2f)
                    )
                    if (!isLine) {
                        val cx = hx + hw / 2f
                        val hcy = hy + hh / 2f
                        val dir = if (isLeft) 1f else -1f
                        drawLine(
                            color = onPrimary.copy(alpha = config.handleAlpha.coerceIn(0.4f, 1f)),
                            start = Offset(cx - dir * 1.dp.toPx(), hcy - 2.dp.toPx()),
                            end = Offset(cx + dir * 1.dp.toPx(), hcy),
                            strokeWidth = 1.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = onPrimary.copy(alpha = config.handleAlpha.coerceIn(0.4f, 1f)),
                            start = Offset(cx + dir * 1.dp.toPx(), hcy),
                            end = Offset(cx - dir * 1.dp.toPx(), hcy + 2.dp.toPx()),
                            strokeWidth = 1.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LuminaSpaceEntryCard(onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val scaleModifier = pressScale(interactionSource, 0.985f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(scaleModifier)
            .clip(RoundedCornerShape(26.dp))
            .background(scheme.surfaceContainerHigh)
            .semantics { role = Role.Button }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DeckSquircleIcon(icon = Icons.Rounded.Apps)
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Lumina Space",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = deckLabel("Masuk ke Game Space & pustaka game", "Open Game Space & game library"),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
internal fun DeckSquircleIcon(
    icon: ImageVector,
    enabled: Boolean = true,
    active: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    val containerColor = when {
        !enabled -> scheme.surfaceContainerHighest.copy(alpha = 0.65f)
        active -> scheme.primaryContainer
        else -> scheme.secondaryContainer.copy(alpha = 0.68f)
    }
    val tintColor = when {
        !enabled -> scheme.onSurfaceVariant.copy(alpha = 0.5f)
        active -> scheme.onPrimaryContainer
        else -> scheme.onSecondaryContainer
    }
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tintColor,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun DeckConnectedSideSelectorRow(
    index: Int,
    count: Int,
    side: GameDeckSide,
    onSelectSide: (GameDeckSide) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val shape = deckGroupedShape(index = index, count = count, outer = 26.dp, inner = 4.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceContainerHigh)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DeckSquircleIcon(icon = Icons.Rounded.ViewSidebar)
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = deckLabel("Posisi dock rail", "Dock rail position"),
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (side == GameDeckSide.LEFT) {
                    deckLabel("Tepi layar kiri", "Left screen edge")
                } else {
                    deckLabel("Tepi layar kanan", "Right screen edge")
                },
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(scheme.surfaceContainerHighest)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            DeckCompactSidePill(
                label = deckLabel("Kiri", "Left"),
                selected = side == GameDeckSide.LEFT,
                onClick = { onSelectSide(GameDeckSide.LEFT) }
            )
            DeckCompactSidePill(
                label = deckLabel("Kanan", "Right"),
                selected = side == GameDeckSide.RIGHT,
                onClick = { onSelectSide(GameDeckSide.RIGHT) }
            )
        }
    }
}

@Composable
private fun DeckCompactSidePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val bg by animateColorAsState(
        targetValue = if (selected) scheme.primary else Color.Transparent,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "compactSidePillBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) scheme.onPrimary else scheme.onSurfaceVariant,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "compactSidePillFg"
    )

    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .semantics { role = Role.RadioButton }
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = fg
        )
    }
}

@Composable
internal fun DeckConnectedOpacityRow(
    index: Int,
    count: Int,
    icon: ImageVector,
    title: String,
    opacity: Float,
    minOpacity: Float,
    enabled: Boolean = true,
    onOpacityChange: (Float) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val shape = deckGroupedShape(index = index, count = count, outer = 26.dp, inner = 4.dp)
    var sliderVal by remember { mutableFloatStateOf(opacity.coerceIn(minOpacity, 1f)) }
    LaunchedEffect(opacity, minOpacity) { sliderVal = opacity.coerceIn(minOpacity, 1f) }
    val pct = (sliderVal * 100f).roundToInt()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceContainerHigh)
            .graphicsLayer { alpha = if (enabled) 1f else 0.55f }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DeckSquircleIcon(icon = icon, enabled = enabled)
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "$pct%",
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = if (enabled) scheme.primary else scheme.onSurfaceVariant
            )
        }

        DeckExpressiveSlider(
            value = sliderVal,
            valueRange = minOpacity..1f,
            enabled = enabled,
            hapticDetentStep = 0.05f,
            onValueChange = { raw ->
                sliderVal = raw.coerceIn(minOpacity, 1f)
            },
            onValueChangeFinished = {
                onOpacityChange(sliderVal.coerceIn(minOpacity, 1f))
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
internal fun <T> DeckConnectedOptionChipsRow(
    index: Int,
    count: Int,
    icon: ImageVector,
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    enabled: Boolean = true,
    enabledOptions: List<Boolean>? = null,
    trailingLabel: String? = null,
    caption: String? = null,
    onSelect: (T) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val shape = deckGroupedShape(index = index, count = count, outer = 26.dp, inner = 4.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceContainerHigh)
            .graphicsLayer { alpha = if (enabled) 1f else 0.55f }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DeckSquircleIcon(icon = icon, enabled = enabled)
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (!trailingLabel.isNullOrBlank()) {
                Text(
                    text = trailingLabel,
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = if (enabled) scheme.primary else scheme.onSurfaceVariant
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .background(scheme.surfaceContainerHighest)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            val motion = MaterialTheme.motionScheme
            options.forEachIndexed { idx, (value, label) ->
                val isSelected = value == selected
                val optEnabled = enabled && (enabledOptions?.getOrNull(idx) != false)
                val bg by animateColorAsState(
                    targetValue = if (isSelected) scheme.primary else Color.Transparent,
                    animationSpec = motion.fastEffectsSpec<Color>(),
                    label = "optChipBg"
                )
                val fg by animateColorAsState(
                    targetValue = if (isSelected) scheme.onPrimary else scheme.onSurfaceVariant,
                    animationSpec = motion.fastEffectsSpec<Color>(),
                    label = "optChipFg"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer { alpha = if (optEnabled) 1f else 0.42f }
                        .clip(CircleShape)
                        .background(bg)
                        .semantics { role = Role.RadioButton }
                        .clickable(enabled = optEnabled) { if (!isSelected) onSelect(value) }
                        .padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (!caption.isNullOrBlank()) {
            Text(
                text = caption,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun DeckConnectedSwitchRow(
    index: Int,
    count: Int,
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val shape = deckGroupedShape(index = index, count = count, outer = 26.dp, inner = 4.dp)
    val src = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(pressScale(src, 0.99f, enabled))
            .clip(shape)
            .background(scheme.surfaceContainerHigh)
            .graphicsLayer { alpha = if (enabled) 1f else 0.55f }
            .semantics {
                role = Role.Switch
                toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
            }
            .clickable(
                enabled = enabled,
                interactionSource = src,
                indication = null
            ) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DeckSquircleIcon(icon = icon, enabled = enabled)
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = null,
            thumbContent = {
                if (checked) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = null,
                        tint = scheme.surfaceContainerHighest,
                        modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                }
            }
        )
    }
}

@Composable
internal fun DeckConnectedActionRow(
    index: Int,
    count: Int,
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean = true,
    trailingLabel: String? = null,
    trailingIsError: Boolean = false,
    iconActive: Boolean = false,
    showChevron: Boolean = true,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val shape = deckGroupedShape(index = index, count = count, outer = 26.dp, inner = 4.dp)
    val src = remember { MutableInteractionSource() }
    val noPad = remember { PlatformTextStyle(includeFontPadding = false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(pressScale(src, 0.99f, enabled))
            .clip(shape)
            .background(scheme.surfaceContainerHigh)
            .graphicsLayer { alpha = if (enabled) 1f else 0.55f }
            .semantics { role = Role.Button }
            .clickable(
                enabled = enabled,
                interactionSource = src,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DeckSquircleIcon(icon = icon, enabled = enabled, active = iconActive)
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (!trailingLabel.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(10.dp))
            Surface(
                shape = CircleShape,
                color = if (trailingIsError) scheme.errorContainer else scheme.primaryContainer
            ) {
                Text(
                    text = trailingLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                        platformStyle = noPad
                    ),
                    color = if (trailingIsError) scheme.onErrorContainer else scheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
        if (showChevron) {
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
internal fun DeckConfirmDialog(
    icon: ImageVector,
    title: String,
    body: String,
    confirmLabel: String,
    destructive: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val isAmoled = scheme.surfaceContainerLowest == Color.Black
    val scrimColor = if (isAmoled) Color.Black.copy(alpha = 0.5f) else scheme.scrim.copy(alpha = 0.32f)
    val iconContainer = if (destructive) scheme.errorContainer else scheme.primaryContainer
    val iconTint = if (destructive) scheme.onErrorContainer else scheme.onPrimaryContainer

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrimColor)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(min = 280.dp, max = 340.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                shape = RoundedCornerShape(28.dp),
                color = scheme.surfaceContainerHigh
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(iconContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = scheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text(deckLabel("Batal", "Cancel"))
                        }
                        Button(
                            onClick = onConfirm,
                            colors = if (destructive) {
                                ButtonDefaults.buttonColors(
                                    containerColor = scheme.error,
                                    contentColor = scheme.onError
                                )
                            } else {
                                ButtonDefaults.buttonColors()
                            }
                        ) {
                            Text(confirmLabel)
                        }
                    }
                }
            }
        }
    }
}

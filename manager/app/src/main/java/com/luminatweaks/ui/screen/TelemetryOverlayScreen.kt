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

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.luminatweaks.ui.screen

import android.content.Context
import com.luminatweaks.util.TempSensorSource
import com.luminatweaks.util.ThermalSensorReader
import com.luminatweaks.util.formatOverlayProfileName
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luminatweaks.R
import com.luminatweaks.ui.component.LuminaBackButton
import com.luminatweaks.ui.component.luminaHazeHeader
import com.luminatweaks.ui.component.pressScale
import com.luminatweaks.ui.component.rememberSliderHaptics
import com.luminatweaks.ui.theme.LocalHapticConfig
import com.luminatweaks.ui.theme.LuminaHapticEngine
import com.luminatweaks.ui.theme.LuminaHapticPulse
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.isActive

data class FloatingFpsConfig(
    val enabled: Boolean = false,
    val autoGame: Boolean = true,
    val showFps: Boolean = true,
    val showCpuCluster: Boolean = false,
    val showTemp: Boolean = false,
    val tempSource: TempSensorSource = TempSensorSource.OFF,
    val showRam: Boolean = false,
    val showProfile: Boolean = false,
    val scale: Float = 1.0f,
    val bgAlpha: Float = 0.88f,
    val intervalMs: Int = 150
) {
    val activeModuleCount: Int
        get() = listOf(
            showFps,
            showCpuCluster,
            showTemp,
            showRam,
            showProfile
        ).count { it }
}

object FloatingFpsPrefs {
    private const val PREF_NAME = "floating_fps_prefs"

    fun load(context: Context): FloatingFpsConfig {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val rawShowTemp = sp.getBoolean("show_temp", false)
        val rawSource = sp.getString("temp_source", null)
        val tempSource = if (rawSource != null) {
            TempSensorSource.fromKey(rawSource)
        } else if (rawShowTemp) {
            TempSensorSource.BATTERY
        } else {
            TempSensorSource.OFF
        }
        val rawShowFps = sp.getBoolean("show_fps", true)
        val rawShowCpu = sp.getBoolean("show_cpu_cluster", false)
        val rawShowTempActive = tempSource != TempSensorSource.OFF
        val rawShowRam = sp.getBoolean("show_ram", false)
        val rawShowProfile = sp.getBoolean("show_profile", false)
        val ensureFps = rawShowFps || !(rawShowCpu || rawShowTempActive || rawShowRam || rawShowProfile)
        return FloatingFpsConfig(
            enabled = sp.getBoolean("enabled", false),
            autoGame = sp.getBoolean("auto_game", true),
            showFps = ensureFps,
            showCpuCluster = rawShowCpu,
            showTemp = rawShowTempActive,
            tempSource = tempSource,
            showRam = rawShowRam,
            showProfile = rawShowProfile,
            scale = sp.getFloat("scale", 1.0f).coerceIn(0.8f, 1.3f),
            bgAlpha = sp.getFloat("bg_alpha", 0.88f).coerceIn(0.25f, 1.0f),
            intervalMs = sp.getInt("interval_ms", 150).takeIf { it in listOf(150, 250, 500, 1000) } ?: 150
        )
    }

    fun save(context: Context, config: FloatingFpsConfig) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean("enabled", config.enabled)
            .putBoolean("auto_game", config.autoGame)
            .putBoolean("show_fps", config.showFps)
            .putBoolean("show_cpu_cluster", config.showCpuCluster)
            .putBoolean("show_temp", config.tempSource != TempSensorSource.OFF)
            .putString("temp_source", config.tempSource.key)
            .putBoolean("show_ram", config.showRam)
            .putBoolean("show_profile", config.showProfile)
            .putFloat("scale", config.scale)
            .putFloat("bg_alpha", config.bgAlpha)
            .putInt("interval_ms", config.intervalMs)
            .apply()
    }

    fun loadPosition(context: Context): Pair<Int, Int>? {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        if (!sp.contains("pos_x") || !sp.contains("pos_y")) return null
        return sp.getInt("pos_x", 0) to sp.getInt("pos_y", 0)
    }

    fun savePosition(context: Context, x: Int, y: Int) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putInt("pos_x", x)
            .putInt("pos_y", y)
            .apply()
    }
}

private data class SimulatedFpsTelemetry(
    val fps: Int = 120,
    val targetHz: Int = 120,
    val frametimeMs: Float = 8.3f,
    val cpuClusterLabel: String = "3.3GHz",
    val tempLabel: String = "38.1°C",
    val ramLabel: String = "54%",
    val profileLabel: String = "Balanced"
)

@Composable
private fun rememberSimulatedFpsTelemetry(
    targetHz: Int,
    intervalMs: Int,
    active: Boolean = true
): SimulatedFpsTelemetry {
    val safeTarget = targetHz.coerceAtLeast(60)
    var tick by remember { mutableIntStateOf(0) }

    LaunchedEffect(active, intervalMs, safeTarget) {
        if (!active) return@LaunchedEffect
        while (isActive) {
            delay(intervalMs.toLong())
            tick += 1
        }
    }

    val pattern = intArrayOf(0, 0, -1, 0, 0, -2, 0, 0, -1, 0, 0, 0)
    val delta = pattern[tick % pattern.size]
    val currentFps = (safeTarget + delta).coerceIn(1, safeTarget)
    val currentMs = 1000f / currentFps.toFloat()

    return SimulatedFpsTelemetry(
        fps = currentFps,
        targetHz = safeTarget,
        frametimeMs = currentMs
    )
}

@Composable
private fun FpsViewportStage(
    config: FloatingFpsConfig,
    telemetry: SimulatedFpsTelemetry
) {
    val scheme = MaterialTheme.colorScheme
    val dotColor = scheme.outlineVariant.copy(alpha = 0.45f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(104.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(scheme.surfaceContainerLow)
            .border(1.dp, scheme.outlineVariant.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
            .clipToBounds(),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 14.dp.toPx()
            val radius = 1.dp.toPx()
            var y = step / 2f
            while (y < size.height) {
                var x = step / 2f
                while (x < size.width) {
                    drawCircle(color = dotColor, radius = radius, center = Offset(x, y))
                    x += step
                }
                y += step
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier.graphicsLayer {
                    scaleX = config.scale
                    scaleY = config.scale
                }
            ) {
                FpsOverlayPreviewBadge(
                    config = config,
                    telemetry = telemetry
                )
            }
        }
    }
}

@Composable
private fun UniformPillRow(
    spacing: Dp,
    pillHeight: Dp,
    minPillWidth: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Layout(
        content = content,
        modifier = modifier
    ) { measurables, constraints ->
        if (measurables.isEmpty()) {
            return@Layout layout(0, 0) {}
        }
        val spacingPx = spacing.roundToPx()
        val heightPx = pillHeight.roundToPx()
        val minWidthPx = minPillWidth.roundToPx()
        val uniformWidth = measurables.fold(minWidthPx) { acc, measurable ->
            maxOf(acc, measurable.maxIntrinsicWidth(heightPx))
        }
        val childConstraints = Constraints.fixed(uniformWidth, heightPx)
        val placeables = measurables.map { it.measure(childConstraints) }
        val totalWidth = uniformWidth * placeables.size + spacingPx * (placeables.size - 1)
        layout(
            width = totalWidth.coerceIn(constraints.minWidth, constraints.maxWidth),
            height = heightPx.coerceIn(constraints.minHeight, constraints.maxHeight)
        ) {
            var x = 0
            placeables.forEach { placeable ->
                placeable.placeRelative(x, 0)
                x += uniformWidth + spacingPx
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FpsOverlayPreviewBadge(
    config: FloatingFpsConfig,
    telemetry: SimulatedFpsTelemetry
) {
    val scheme = MaterialTheme.colorScheme
    val outerAlpha = config.bgAlpha.coerceIn(0.25f, 1.0f)
    val pillBg = scheme.secondaryContainer.copy(alpha = (outerAlpha + 0.08f).coerceAtMost(1.0f))
    val pillFg = scheme.onSecondaryContainer

    val items = remember(config, telemetry) {
        buildList<Pair<String, String>> {
            if (config.showCpuCluster) add("CPU" to telemetry.cpuClusterLabel)
            if (config.showTemp && config.tempSource != TempSensorSource.OFF) {
                add(config.tempSource.shortLabel.ifEmpty { "TEMP" } to telemetry.tempLabel)
            }
            if (config.showRam) add("RAM" to telemetry.ramLabel)
            if (config.showProfile) add("Profile" to formatOverlayProfileName(telemetry.profileLabel))
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = scheme.surfaceContainerHigh.copy(alpha = outerAlpha),
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.60f)),
        shadowElevation = 2.dp
    ) {
        FlowRow(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (config.showFps) {
                Row(
                    modifier = Modifier
                        .height(24.dp)
                        .clip(CircleShape)
                        .background(pillBg)
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${telemetry.fps}",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = pillFg,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFeatureSettings = "tnum",
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = "FPS",
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = pillFg.copy(alpha = 0.72f),
                        style = MaterialTheme.typography.labelSmall.copy(
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            items.forEach { (label, value) ->
                Row(
                    modifier = Modifier
                        .height(24.dp)
                        .clip(CircleShape)
                        .background(pillBg)
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = label,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = pillFg.copy(alpha = 0.72f),
                        style = MaterialTheme.typography.labelSmall.copy(
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = value,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = pillFg,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFeatureSettings = "tnum",
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TelemetryOverlayScreen(
    config: FloatingFpsConfig,
    targetHz: Int,
    onConfigChange: (FloatingFpsConfig) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val hapticConfig = LocalHapticConfig.current
    val telemetry = rememberSimulatedFpsTelemetry(
        targetHz = targetHz,
        intervalMs = config.intervalMs,
        active = true
    )
    var scaleDraft by remember(config.scale) { mutableFloatStateOf(config.scale) }
    var alphaDraft by remember(config.bgAlpha) { mutableFloatStateOf(config.bgAlpha) }
    var lastTempSource by remember {
        mutableStateOf(
            if (config.tempSource != TempSensorSource.OFF) config.tempSource else TempSensorSource.BATTERY
        )
    }
    var sensorPickerExpanded by remember { mutableStateOf(false) }
    val availableSensors = remember { ThermalSensorReader.availableSources() }
    var sensorReadings by remember { mutableStateOf<Map<TempSensorSource, String>>(emptyMap()) }
    LaunchedEffect(config.tempSource) {
        if (config.tempSource != TempSensorSource.OFF) {
            lastTempSource = config.tempSource
        }
    }
    LaunchedEffect(sensorPickerExpanded, config.tempSource) {
        sensorReadings = withContext(Dispatchers.IO) {
            availableSensors
                .filter { it != TempSensorSource.OFF }
                .associateWith { ThermalSensorReader.readLabel(context, it) }
        }
    }
    val previewConfig = remember(config, scaleDraft, alphaDraft) {
        config.copy(scale = scaleDraft, bgAlpha = alphaDraft)
    }

    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val listState = rememberLazyListState()
    val hazeState = remember { HazeState() }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0.dp),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Box(
                modifier = Modifier.luminaHazeHeader(
                    hazeState = hazeState,
                    surfaceColor = MaterialTheme.colorScheme.background,
                    overlappedFraction = scrollBehavior.state.overlappedFraction
                )
            ) {
                LargeFlexibleTopAppBar(
                    navigationIcon = {
                        LuminaBackButton(
                            onBack = onBack,
                            contentDescription = stringResource(R.string.setup_back)
                        )
                    },
                    title = {
                        Text(
                            text = "FPS Meter",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = Color.Transparent
                    ),
                    scrollBehavior = scrollBehavior,
                    windowInsets = TopAppBarDefaults.windowInsets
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
                top = innerPadding.calculateTopPadding() + 4.dp,
                bottom = 28.dp + navInset,
                start = 16.dp,
                end = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "preview_stage") {
                FpsViewportStage(
                    config = previewConfig,
                    telemetry = telemetry
                )
            }

            item(key = "group_controls") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    ConnectedTweakSwitchRow(
                        index = 0,
                        count = 2,
                        icon = Icons.Rounded.Speed,
                        title = localizedLabel("Aktifkan FPS Meter", "Enable FPS Meter"),
                        subtitle = if (config.enabled) {
                            localizedLabel("Overlay aktif", "Active")
                        } else {
                            localizedLabel("Nonaktif", "Off")
                        },
                        checked = config.enabled,
                        highlightSubtitle = config.enabled,
                        onCheckedChange = { enabled ->
                            onConfigChange(config.copy(enabled = enabled))
                        }
                    )

                    ConnectedTweakSwitchRow(
                        index = 1,
                        count = 2,
                        icon = Icons.Rounded.SportsEsports,
                        title = localizedLabel("Hanya di Game", "Games Only"),
                        subtitle = if (config.autoGame) {
                            localizedLabel("Tampil otomatis saat bermain", "Auto-show during gameplay")
                        } else {
                            localizedLabel("Tampil terus di semua layar", "Always visible on screen")
                        },
                        checked = config.autoGame,
                        onCheckedChange = { autoGame ->
                            onConfigChange(config.copy(autoGame = autoGame))
                        }
                    )
                }
            }

            item(key = "group_metrics") {
                val toggleMetric: (Boolean, () -> FloatingFpsConfig) -> Unit = { current, updater ->
                    if (!current || config.activeModuleCount > 1) {
                        LuminaHapticEngine.perform(context, hapticConfig, LuminaHapticPulse.Tick)
                        onConfigChange(updater())
                    }
                }
                ConnectedSectionGroup(
                    title = localizedLabel("Metrik overlay", "Overlay metrics")
                ) {
                    HudMetricSwitchRow(
                        index = 0,
                        count = 5,
                        icon = Icons.Rounded.Speed,
                        title = "FPS",
                        subtitle = localizedLabel("Frame rate per detik", "Frames per second"),
                        previewValue = "${telemetry.fps} FPS",
                        checked = config.showFps,
                        onCheckedChange = {
                            toggleMetric(config.showFps) { config.copy(showFps = !config.showFps) }
                        }
                    )
                    HudMetricSwitchRow(
                        index = 1,
                        count = 5,
                        icon = Icons.Rounded.Memory,
                        title = "CPU",
                        subtitle = localizedLabel("Frekuensi clock tertinggi", "Peak CPU clock frequency"),
                        previewValue = telemetry.cpuClusterLabel,
                        checked = config.showCpuCluster,
                        onCheckedChange = {
                            toggleMetric(config.showCpuCluster) { config.copy(showCpuCluster = !config.showCpuCluster) }
                        }
                    )
                    TempSensorSelectorRow(
                        index = 2,
                        count = 5,
                        checked = config.showTemp && config.tempSource != TempSensorSource.OFF,
                        selectedSource = config.tempSource,
                        availableSources = availableSensors,
                        readings = sensorReadings,
                        expanded = sensorPickerExpanded,
                        onToggleExpand = {
                            LuminaHapticEngine.perform(context, hapticConfig, LuminaHapticPulse.Tick)
                            sensorPickerExpanded = !sensorPickerExpanded
                        },
                        onToggleEnabled = { enabled ->
                            toggleMetric(config.showTemp) {
                                val nextSource = if (!enabled) {
                                    TempSensorSource.OFF
                                } else {
                                    lastTempSource.takeIf { it in availableSensors } ?: TempSensorSource.BATTERY
                                }
                                config.copy(
                                    showTemp = nextSource != TempSensorSource.OFF,
                                    tempSource = nextSource
                                )
                            }
                        },
                        onSelect = { source ->
                            if (source == TempSensorSource.OFF && config.showTemp && config.activeModuleCount <= 1) {
                                return@TempSensorSelectorRow
                            }
                            LuminaHapticEngine.perform(context, hapticConfig, LuminaHapticPulse.Tick)
                            if (source != TempSensorSource.OFF) {
                                lastTempSource = source
                            }
                            onConfigChange(
                                config.copy(
                                    showTemp = source != TempSensorSource.OFF,
                                    tempSource = source
                                )
                            )
                            sensorPickerExpanded = false
                        }
                    )
                    HudMetricSwitchRow(
                        index = 3,
                        count = 5,
                        icon = Icons.Rounded.DeveloperBoard,
                        title = "RAM",
                        subtitle = localizedLabel("Pemakaian memori aktif", "Active memory usage"),
                        previewValue = telemetry.ramLabel,
                        checked = config.showRam,
                        onCheckedChange = {
                            toggleMetric(config.showRam) { config.copy(showRam = !config.showRam) }
                        }
                    )
                    HudMetricSwitchRow(
                        index = 4,
                        count = 5,
                        icon = Icons.Rounded.Bolt,
                        title = localizedLabel("Profil", "Profile"),
                        subtitle = localizedLabel("Mode performa aktif", "Active performance mode"),
                        previewValue = formatOverlayProfileName(telemetry.profileLabel),
                        checked = config.showProfile,
                        onCheckedChange = {
                            toggleMetric(config.showProfile) { config.copy(showProfile = !config.showProfile) }
                        }
                    )
                }
            }

            item(key = "group_appearance") {
                ConnectedSectionGroup(
                    title = localizedLabel("Tampilan", "Appearance")
                ) {
                    HudSliderRow(
                        index = 0,
                        count = 3,
                        label = localizedLabel("Ukuran", "Scale"),
                        valueText = "${(scaleDraft * 100).roundToInt()}%",
                        value = scaleDraft,
                        valueRange = 0.8f..1.3f,
                        onValueChange = { scaleDraft = it },
                        onValueChangeFinished = {
                            onConfigChange(config.copy(scale = scaleDraft))
                        }
                    )

                    HudSliderRow(
                        index = 1,
                        count = 3,
                        label = localizedLabel("Opasitas", "Opacity"),
                        valueText = "${(alphaDraft * 100).roundToInt()}%",
                        value = alphaDraft,
                        valueRange = 0.25f..1.0f,
                        onValueChange = { alphaDraft = it },
                        onValueChangeFinished = {
                            onConfigChange(config.copy(bgAlpha = alphaDraft))
                        }
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(connectedContainerShape(index = 2, count = 3))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = localizedLabel("Interval Update", "Refresh Interval"),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val intervals = listOf(
                            150 to "150ms",
                            250 to "250ms",
                            500 to "500ms",
                            1000 to "1s"
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            intervals.forEachIndexed { index, (ms, label) ->
                                val shapes = when (index) {
                                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                    intervals.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                                }
                                ToggleButton(
                                    checked = config.intervalMs == ms,
                                    onCheckedChange = {
                                        LuminaHapticEngine.perform(context, hapticConfig, LuminaHapticPulse.Tick)
                                        onConfigChange(config.copy(intervalMs = ms))
                                    },
                                    shapes = shapes,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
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

@Composable
private fun HudMetricSwitchRow(
    index: Int,
    count: Int,
    icon: ImageVector,
    title: String,
    subtitle: String,
    previewValue: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val iconBg by animateColorAsState(
        targetValue = if (checked) scheme.secondaryContainer else scheme.surfaceContainerHigh,
        animationSpec = tween(180),
        label = "hudRowIconBg"
    )
    val iconTint by animateColorAsState(
        targetValue = if (checked) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
        animationSpec = tween(180),
        label = "hudRowIconTint"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(connectedContainerShape(index = index, count = count))
            .background(scheme.surfaceContainerLow)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (checked) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(scheme.primaryContainer)
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = previewValue,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum",
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            ),
                            color = scheme.onPrimaryContainer,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            thumbContent = {
                Icon(
                    imageVector = if (checked) Icons.Rounded.Check else Icons.Rounded.Close,
                    contentDescription = null,
                    tint = if (checked) scheme.primary else scheme.surfaceContainerHighest,
                    modifier = Modifier.size(SwitchDefaults.IconSize)
                )
            }
        )
    }
}

@Composable
private fun HudSliderRow(
    index: Int,
    count: Int,
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val shape = connectedContainerShape(index = index, count = count)
    val sliderHaptics = rememberSliderHaptics()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceContainerLow)
            .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.onSurface
            )
            Surface(
                shape = CircleShape,
                color = scheme.primaryContainer
            ) {
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = scheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
        Slider(
            value = value,
            onValueChange = { raw ->
                sliderHaptics(raw, valueRange, 0)
                onValueChange(raw)
            },
            onValueChangeFinished = onValueChangeFinished,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = scheme.primary,
                activeTrackColor = scheme.primary
            )
        )
    }
}

@Composable
private fun TempSensorSelectorRow(
    index: Int,
    count: Int,
    checked: Boolean,
    selectedSource: TempSensorSource,
    availableSources: List<TempSensorSource>,
    readings: Map<TempSensorSource, String>,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onSelect: (TempSensorSource) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val iconBg by animateColorAsState(
        targetValue = if (checked) scheme.secondaryContainer else scheme.surfaceContainerHigh,
        animationSpec = tween(180),
        label = "hudTempIconBg"
    )
    val iconTint by animateColorAsState(
        targetValue = if (checked) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
        animationSpec = tween(180),
        label = "hudTempIconTint"
    )
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(180),
        label = "hudTempChevron"
    )
    val selectedLabel = localizedLabel(selectedSource.labelId, selectedSource.labelEn)
    val selectedReading = readings[selectedSource].orEmpty()
    val summary = if (!checked) {
        localizedLabel("Ketuk untuk memilih sensor", "Tap to choose sensor")
    } else if (selectedReading.isNotBlank()) {
        "$selectedLabel · $selectedReading"
    } else {
        selectedLabel
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(connectedContainerShape(index = index, count = count))
            .background(scheme.surfaceContainerLow)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpand)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Thermostat,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = localizedLabel("Suhu", "Temperature"),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = localizedLabel("Pilih sensor suhu", "Choose temperature sensor"),
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(18.dp)
                            .graphicsLayer { rotationZ = chevronRotation }
                    )
                }
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFeatureSettings = "tnum",
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = if (checked) scheme.primary else scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onToggleEnabled,
                thumbContent = {
                    Icon(
                        imageVector = if (checked) Icons.Rounded.Check else Icons.Rounded.Close,
                        contentDescription = null,
                        tint = if (checked) scheme.primary else scheme.surfaceContainerHighest,
                        modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                }
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(150)) + expandVertically(tween(200)),
            exit = fadeOut(tween(120)) + shrinkVertically(tween(180))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 14.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                availableSources.forEach { source ->
                    val active = source == selectedSource
                    val reading = readings[source].orEmpty()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (active) scheme.secondaryContainer.copy(alpha = 0.45f)
                                else Color.Transparent
                            )
                            .clickable { onSelect(source) }
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = active,
                            onClick = { onSelect(source) }
                        )
                        Text(
                            text = localizedLabel(source.labelId, source.labelEn),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            ),
                            color = if (active) scheme.onSurface else scheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (source != TempSensorSource.OFF && reading.isNotBlank()) {
                            Text(
                                text = reading,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFeatureSettings = "tnum",
                                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                                ),
                                color = if (active) scheme.primary else scheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

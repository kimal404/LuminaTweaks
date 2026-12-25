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
import androidx.compose.material.icons.rounded.ExpandMore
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
    val showFrametime: Boolean = true,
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
            showFrametime,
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
        return FloatingFpsConfig(
            enabled = sp.getBoolean("enabled", false),
            autoGame = sp.getBoolean("auto_game", true),
            showFps = sp.getBoolean("show_fps", true),
            showFrametime = sp.getBoolean("show_frametime", true),
            showCpuCluster = sp.getBoolean("show_cpu_cluster", false),
            showTemp = tempSource != TempSensorSource.OFF,
            tempSource = tempSource,
            showRam = sp.getBoolean("show_ram", false),
            showProfile = sp.getBoolean("show_profile", false),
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
            .putBoolean("show_frametime", config.showFrametime)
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
    val cpuClusterLabel: String = "3.2GHz",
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
        buildList {
            if (config.showFrametime) add(String.format(Locale.US, "%.1fms", telemetry.frametimeMs))
            if (config.showCpuCluster) add(telemetry.cpuClusterLabel)
            if (config.showTemp) add(telemetry.tempLabel)
            if (config.showRam) add(telemetry.ramLabel)
            if (config.showProfile) add(telemetry.profileLabel)
        }
    }

    Surface(
        shape = CircleShape,
        color = scheme.surfaceContainerHigh.copy(alpha = outerAlpha),
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.60f)),
        shadowElevation = 2.dp
    ) {
        UniformPillRow(
            spacing = 4.dp,
            pillHeight = 24.dp,
            minPillWidth = 60.dp,
            modifier = Modifier.padding(4.dp)
        ) {
            if (config.showFps) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(pillBg)
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.Center,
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
                    Spacer(modifier = Modifier.width(3.dp))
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

            items.forEach { itemText ->
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(pillBg)
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = itemText,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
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
                ConnectedSectionGroup(
                    title = localizedLabel("Metrik", "Metrics")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(connectedContainerShape(index = 0, count = 2))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(horizontal = 14.dp, vertical = 14.dp)
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val toggleMetric: (Boolean, () -> FloatingFpsConfig) -> Unit = { current, updater ->
                                if (!current || config.activeModuleCount > 1) {
                                    LuminaHapticEngine.perform(context, hapticConfig, LuminaHapticPulse.Tick)
                                    onConfigChange(updater())
                                }
                            }
                            HudMetricPill(
                                label = "FPS",
                                selected = config.showFps,
                                onClick = { toggleMetric(config.showFps) { config.copy(showFps = !config.showFps) } }
                            )
                            HudMetricPill(
                                label = "Frametime",
                                selected = config.showFrametime,
                                onClick = { toggleMetric(config.showFrametime) { config.copy(showFrametime = !config.showFrametime) } }
                            )
                            HudMetricPill(
                                label = "CPU",
                                selected = config.showCpuCluster,
                                onClick = { toggleMetric(config.showCpuCluster) { config.copy(showCpuCluster = !config.showCpuCluster) } }
                            )
                            HudMetricPill(
                                label = localizedLabel("Suhu", "Temp"),
                                selected = config.showTemp,
                                onClick = {
                                    toggleMetric(config.showTemp) {
                                        val nextSource = if (config.showTemp) {
                                            TempSensorSource.OFF
                                        } else {
                                            lastTempSource.takeIf { it in availableSensors } ?: TempSensorSource.BATTERY
                                        }
                                        config.copy(
                                            showTemp = nextSource != TempSensorSource.OFF,
                                            tempSource = nextSource
                                        )
                                    }
                                }
                            )
                            HudMetricPill(
                                label = "RAM",
                                selected = config.showRam,
                                onClick = { toggleMetric(config.showRam) { config.copy(showRam = !config.showRam) } }
                            )
                            HudMetricPill(
                                label = localizedLabel("Profil", "Profile"),
                                selected = config.showProfile,
                                onClick = { toggleMetric(config.showProfile) { config.copy(showProfile = !config.showProfile) } }
                            )
                        }
                    }

                    TempSensorSelectorRow(
                        index = 1,
                        count = 2,
                        selectedSource = config.tempSource,
                        availableSources = availableSensors,
                        readings = sensorReadings,
                        expanded = sensorPickerExpanded,
                        onToggleExpand = {
                            LuminaHapticEngine.perform(context, hapticConfig, LuminaHapticPulse.Tick)
                            sensorPickerExpanded = !sensorPickerExpanded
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
private fun HudMetricPill(
    label: String,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val containerColor by animateColorAsState(
        targetValue = if (selected) scheme.secondaryContainer else scheme.surfaceContainerHigh,
        animationSpec = tween(180),
        label = "hudMetricPillBg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
        animationSpec = tween(180),
        label = "hudMetricPillFg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) Color.Transparent else scheme.outlineVariant.copy(alpha = 0.6f),
        animationSpec = tween(180),
        label = "hudMetricPillBorder"
    )
    val interactionSource = remember { MutableInteractionSource() }
    val pressScaleMod = pressScale(interactionSource, 0.95f)

    Row(
        modifier = Modifier
            .then(pressScaleMod)
            .clip(CircleShape)
            .background(containerColor)
            .border(1.dp, borderColor, CircleShape)
            .graphicsLayer { alpha = if (enabled) 1f else 0.42f }
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(
                start = if (selected) 10.dp else 14.dp,
                end = 14.dp,
                top = 8.dp,
                bottom = 8.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AnimatedVisibility(
            visible = selected,
            enter = fadeIn(tween(150)) + expandHorizontally(tween(180)),
            exit = fadeOut(tween(120)) + shrinkHorizontally(tween(150))
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = contentColor,
            maxLines = 1,
            softWrap = false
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
    selectedSource: TempSensorSource,
    availableSources: List<TempSensorSource>,
    readings: Map<TempSensorSource, String>,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onSelect: (TempSensorSource) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(180),
        label = "hudTempChevron"
    )
    val selectedLabel = localizedLabel(selectedSource.labelId, selectedSource.labelEn)
    val selectedReading = readings[selectedSource].orEmpty()
    val summary = if (selectedSource == TempSensorSource.OFF) {
        selectedLabel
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
                    .background(
                        if (selectedSource != TempSensorSource.OFF) scheme.secondaryContainer
                        else scheme.surfaceContainerHigh
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Thermostat,
                    contentDescription = null,
                    tint = if (selectedSource != TempSensorSource.OFF) scheme.onSecondaryContainer
                    else scheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = localizedLabel("Sensor suhu", "Temperature sensor"),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFeatureSettings = "tnum",
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = if (selectedSource != TempSensorSource.OFF) scheme.primary else scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Rounded.ExpandMore,
                contentDescription = localizedLabel("Pilih sensor suhu", "Choose temperature sensor"),
                tint = scheme.onSurfaceVariant,
                modifier = Modifier
                    .size(22.dp)
                    .graphicsLayer { rotationZ = chevronRotation }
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

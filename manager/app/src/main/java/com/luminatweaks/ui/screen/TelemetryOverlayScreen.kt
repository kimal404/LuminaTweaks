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

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.luminatweaks.ui.screen

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewQuilt
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.luminatweaks.R
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luminatweaks.ui.component.LuminaBackButton
import com.luminatweaks.ui.component.luminaHazeHeader
import com.luminatweaks.ui.component.pressScale
import com.luminatweaks.ui.component.rememberSliderHaptics
import com.luminatweaks.ui.theme.LocalHapticConfig
import com.luminatweaks.ui.theme.LuminaHapticEngine
import com.luminatweaks.ui.theme.LuminaHapticPulse
import com.luminatweaks.util.TempSensorSource
import com.luminatweaks.util.ThermalSensorReader
import com.luminatweaks.util.formatOverlayProfileName
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

enum class FpsOverlayLayoutStyle(
    val key: String,
    val labelId: String,
    val labelEn: String
) {
    PILLS("pills", "Baris", "Row"),
    COMPACT("compact", "Ringkas", "Minimal"),
    STACKED("stacked", "Tumpuk", "Stacked");

    companion object {
        fun fromKey(key: String?): FpsOverlayLayoutStyle =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: PILLS
    }
}

data class FloatingFpsConfig(
    val enabled: Boolean = false,
    val autoGame: Boolean = true,
    val showFps: Boolean = true,
    val showCpuLoad: Boolean = false,
    val showCpuCluster: Boolean = false,
    val showGpuLoad: Boolean = false,
    val showGpuTemp: Boolean = false,
    val showTemp: Boolean = false,
    val tempSource: TempSensorSource = TempSensorSource.OFF,
    val showRam: Boolean = false,
    val showProfile: Boolean = false,
    val layoutStyle: FpsOverlayLayoutStyle = FpsOverlayLayoutStyle.PILLS,
    val scale: Float = 1.0f,
    val bgAlpha: Float = 0.88f,
    val intervalMs: Int = 250
) {
    val activeModuleCount: Int
        get() = listOf(
            showFps,
            showCpuLoad,
            showCpuCluster,
            showGpuLoad,
            showGpuTemp,
            showTemp && tempSource != TempSensorSource.OFF,
            showRam,
            showProfile
        ).count { it }

    fun restoredDefaults(): FloatingFpsConfig = copy(
        showFps = true,
        showCpuLoad = false,
        showCpuCluster = false,
        showGpuLoad = false,
        showGpuTemp = false,
        showTemp = false,
        tempSource = TempSensorSource.OFF,
        showRam = false,
        showProfile = false,
        layoutStyle = FpsOverlayLayoutStyle.PILLS,
        scale = 1.0f,
        bgAlpha = 0.88f,
        intervalMs = 250
    )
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
        val rawCpuLoad = sp.getBoolean("show_cpu_load", false)
        val rawCpuClock = sp.getBoolean("show_cpu_cluster", false)
        val rawGpuLoad = sp.getBoolean("show_gpu_load", false)
        val rawGpuTemp = sp.getBoolean("show_gpu_temp", false)
        val rawTempActive = tempSource != TempSensorSource.OFF
        val rawRam = sp.getBoolean("show_ram", false)
        val rawProfile = sp.getBoolean("show_profile", false)
        val hasAny = rawShowFps || rawCpuLoad || rawCpuClock || rawGpuLoad || rawGpuTemp || rawTempActive || rawRam || rawProfile
        return FloatingFpsConfig(
            enabled = sp.getBoolean("enabled", false),
            autoGame = sp.getBoolean("auto_game", true),
            showFps = rawShowFps || !hasAny,
            showCpuLoad = rawCpuLoad,
            showCpuCluster = rawCpuClock,
            showGpuLoad = rawGpuLoad,
            showGpuTemp = rawGpuTemp,
            showTemp = rawTempActive,
            tempSource = tempSource,
            showRam = rawRam,
            showProfile = rawProfile,
            layoutStyle = FpsOverlayLayoutStyle.fromKey(sp.getString("layout_style", null)),
            scale = sp.getFloat("scale", 1.0f).coerceIn(0.8f, 1.3f),
            bgAlpha = sp.getFloat("bg_alpha", 0.88f).coerceIn(0.25f, 1.0f),
            intervalMs = 250
        )
    }

    fun save(context: Context, config: FloatingFpsConfig) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean("enabled", config.enabled)
            .putBoolean("auto_game", config.autoGame)
            .putBoolean("show_fps", config.showFps)
            .putBoolean("show_cpu_load", config.showCpuLoad)
            .putBoolean("show_cpu_cluster", config.showCpuCluster)
            .putBoolean("show_gpu_load", config.showGpuLoad)
            .putBoolean("show_gpu_temp", config.showGpuTemp)
            .putBoolean("show_temp", config.tempSource != TempSensorSource.OFF)
            .putString("temp_source", config.tempSource.key)
            .putBoolean("show_ram", config.showRam)
            .putBoolean("show_profile", config.showProfile)
            .putString("layout_style", config.layoutStyle.key)
            .putFloat("scale", config.scale)
            .putFloat("bg_alpha", config.bgAlpha)
            .putInt("interval_ms", 250)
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
    val cpuLoadLabel: String = "42%",
    val cpuClusterLabel: String = "3.3GHz",
    val gpuLoadLabel: String = "58%",
    val gpuTempLabel: String = "45.1°C",
    val tempLabel: String = "38.1°C",
    val ramLabel: String = "54%",
    val profileLabel: String = "Perf"
)

@Composable
private fun rememberSimulatedFpsTelemetry(
    targetHz: Int,
    active: Boolean = true
): SimulatedFpsTelemetry {
    val safeTarget = targetHz.coerceAtLeast(60)
    var tick by remember { mutableIntStateOf(0) }

    LaunchedEffect(active, safeTarget) {
        if (!active) return@LaunchedEffect
        while (isActive) {
            delay(320L)
            tick += 1
        }
    }

    val pattern = intArrayOf(0, 0, -1, 0, 0, -2, 0, 0, -1, 0, 0, 0)
    val delta = pattern[tick % pattern.size]
    val currentFps = (safeTarget + delta).coerceIn(1, safeTarget)
    return SimulatedFpsTelemetry(
        fps = currentFps,
        targetHz = safeTarget,
        cpuLoadLabel = "${40 + (tick % 6)}%",
        gpuLoadLabel = "${55 + (tick % 7)}%"
    )
}

@Composable
internal fun FpsOverlayStyledPreview(
    config: FloatingFpsConfig,
    fpsValue: Int,
    cpuLoadLabel: String,
    cpuClockLabel: String,
    gpuLoadLabel: String,
    gpuTempLabel: String,
    tempLabel: String,
    ramLabel: String,
    profileLabel: String
) {
    val scheme = MaterialTheme.colorScheme
    val outerAlpha = config.bgAlpha.coerceIn(0.25f, 1.0f)
    val pillBg = scheme.secondaryContainer.copy(alpha = (outerAlpha + 0.08f).coerceAtMost(1.0f))
    val pillFg = scheme.onSecondaryContainer
    val mutedFg = pillFg.copy(alpha = 0.68f)
    val noPad = PlatformTextStyle(includeFontPadding = false)
    val formattedProfile = formatOverlayProfileName(profileLabel)

    val secondaryItems = remember(config, cpuLoadLabel, cpuClockLabel, gpuLoadLabel, gpuTempLabel, tempLabel, ramLabel, formattedProfile) {
        buildList<Triple<String, String, String>> {
            if (config.showCpuLoad) add(Triple("CPU", "C", cpuLoadLabel))
            if (config.showCpuCluster) add(Triple("CLK", "Hz", cpuClockLabel))
            if (config.showGpuLoad) add(Triple("GPU", "G", gpuLoadLabel))
            if (config.showGpuTemp) add(Triple("G°", "G°", gpuTempLabel))
            if (config.showTemp && config.tempSource != TempSensorSource.OFF) {
                val tag = config.tempSource.shortLabel.ifEmpty { "TEMP" }
                add(Triple(tag, tag, tempLabel))
            }
            if (config.showRam) add(Triple("RAM", "R", ramLabel))
        }
    }

    when (config.layoutStyle) {
        FpsOverlayLayoutStyle.PILLS -> {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = scheme.surfaceContainerHighest.copy(alpha = outerAlpha),
                border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.45f))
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
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text("$fpsValue", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = pillFg, style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum", platformStyle = noPad), maxLines = 1, softWrap = false)
                            Text("FPS", fontSize = 8.5.sp, fontWeight = FontWeight.SemiBold, color = mutedFg, style = MaterialTheme.typography.labelSmall.copy(platformStyle = noPad), maxLines = 1, softWrap = false)
                        }
                    }
                    secondaryItems.forEach { (label, _, value) ->
                        Row(
                            modifier = Modifier
                                .height(24.dp)
                                .clip(CircleShape)
                                .background(pillBg)
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(label, fontSize = 8.5.sp, fontWeight = FontWeight.SemiBold, color = mutedFg, style = MaterialTheme.typography.labelSmall.copy(platformStyle = noPad), maxLines = 1, softWrap = false)
                            Text(value, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = pillFg, style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum", platformStyle = noPad), maxLines = 1, softWrap = false)
                        }
                    }
                    if (config.showProfile) {
                        Row(
                            modifier = Modifier
                                .height(24.dp)
                                .clip(CircleShape)
                                .background(scheme.primaryContainer.copy(alpha = (outerAlpha + 0.08f).coerceAtMost(1.0f)))
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text("Profile", fontSize = 8.5.sp, fontWeight = FontWeight.SemiBold, color = scheme.onPrimaryContainer.copy(alpha = 0.72f), style = MaterialTheme.typography.labelSmall.copy(platformStyle = noPad), maxLines = 1, softWrap = false)
                            Text(formattedProfile, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = scheme.onPrimaryContainer, style = MaterialTheme.typography.labelMedium.copy(platformStyle = noPad), maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }

        FpsOverlayLayoutStyle.COMPACT -> {
            Surface(
                shape = CircleShape,
                color = scheme.surfaceContainerHighest.copy(alpha = outerAlpha),
                border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.45f))
            ) {
                FlowRow(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    val parts = buildList<Pair<String, String>> {
                        if (config.showFps) add("$fpsValue" to "FPS")
                        secondaryItems.forEach { (_, shortTag, value) ->
                            add(shortTag to value)
                        }
                        if (config.showProfile) add("" to formattedProfile)
                    }
                    parts.forEachIndexed { idx, (a, b) ->
                        if (idx > 0) {
                            Text("·", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = scheme.onSurfaceVariant.copy(alpha = 0.55f), style = MaterialTheme.typography.labelSmall.copy(platformStyle = noPad))
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (idx == 0 && config.showFps) {
                                Text(a, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = scheme.primary, style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum", platformStyle = noPad), maxLines = 1, softWrap = false)
                                Text(b, fontSize = 8.5.sp, fontWeight = FontWeight.SemiBold, color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall.copy(platformStyle = noPad), maxLines = 1, softWrap = false)
                            } else {
                                if (a.isNotEmpty()) {
                                    Text(a, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall.copy(platformStyle = noPad), maxLines = 1, softWrap = false)
                                }
                                Text(b, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = scheme.onSurface, style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum", platformStyle = noPad), maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }

        FpsOverlayLayoutStyle.STACKED -> {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = scheme.surfaceContainerHighest.copy(alpha = outerAlpha),
                border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.50f))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (config.showFps || config.showProfile) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (config.showFps) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text("$fpsValue", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = scheme.onSurface, style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum", platformStyle = noPad), maxLines = 1, softWrap = false)
                                    Text("FPS", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = scheme.primary, style = MaterialTheme.typography.labelSmall.copy(platformStyle = noPad), maxLines = 1, softWrap = false)
                                }
                            }
                            if (config.showProfile) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(scheme.primaryContainer)
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(formattedProfile, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = scheme.onPrimaryContainer, style = MaterialTheme.typography.labelSmall.copy(platformStyle = noPad), maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                    if (secondaryItems.isNotEmpty()) {
                        if (config.showFps || config.showProfile) {
                            HorizontalDivider(
                                modifier = Modifier.width(120.dp),
                                thickness = 0.75.dp,
                                color = scheme.outlineVariant.copy(alpha = 0.45f)
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            secondaryItems.forEach { (label, _, value) ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.5.dp)
                                ) {
                                    Text(label, fontSize = 8.5.sp, fontWeight = FontWeight.SemiBold, color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall.copy(platformStyle = noPad), maxLines = 1, softWrap = false)
                                    Text(value, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = scheme.onSurface, style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum", platformStyle = noPad), maxLines = 1, softWrap = false)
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
internal fun FpsLayoutStyleGallery(
    selectedStyle: FpsOverlayLayoutStyle,
    onSelect: (FpsOverlayLayoutStyle) -> Unit,
    compact: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
    ) {
        FpsOverlayLayoutStyle.entries.forEach { style ->
            val selected = style == selectedStyle
            val container by animateColorAsState(
                targetValue = if (selected) scheme.primaryContainer.copy(alpha = 0.55f) else scheme.surfaceContainerLow,
                animationSpec = tween(180),
                label = "layoutCardBg"
            )
            val borderColor by animateColorAsState(
                targetValue = if (selected) scheme.primary else scheme.outlineVariant.copy(alpha = 0.35f),
                animationSpec = tween(180),
                label = "layoutCardBorder"
            )
            val barColor = if (selected) scheme.primary else scheme.onSurfaceVariant.copy(alpha = 0.55f)
            val subBar = if (selected) scheme.primary.copy(alpha = 0.42f) else scheme.onSurfaceVariant.copy(alpha = 0.25f)
            val src = remember { MutableInteractionSource() }

            Surface(
                modifier = Modifier
                    .weight(1f)
                    .then(pressScale(src, 0.96f))
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(interactionSource = src, indication = null) { onSelect(style) },
                shape = RoundedCornerShape(18.dp),
                color = container,
                border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor)
            ) {
                Column(
                    modifier = Modifier.padding(
                        horizontal = if (compact) 8.dp else 10.dp,
                        vertical = if (compact) 10.dp else 12.dp
                    ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Miniature wireframe showing the actual difference of each layout
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (compact) 36.dp else 42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(scheme.surfaceContainerHighest.copy(alpha = 0.65f)),
                        contentAlignment = Alignment.Center
                    ) {
                        when (style) {
                            FpsOverlayLayoutStyle.PILLS -> {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(Modifier.size(width = 16.dp, height = 10.dp).clip(CircleShape).background(barColor))
                                    Box(Modifier.size(width = 18.dp, height = 10.dp).clip(CircleShape).background(subBar))
                                    Box(Modifier.size(width = 14.dp, height = 10.dp).clip(CircleShape).background(subBar))
                                }
                            }
                            FpsOverlayLayoutStyle.COMPACT -> {
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(scheme.surfaceContainer)
                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(Modifier.size(width = 12.dp, height = 4.dp).clip(CircleShape).background(barColor))
                                    Box(Modifier.size(3.dp).clip(CircleShape).background(subBar))
                                    Box(Modifier.size(width = 12.dp, height = 4.dp).clip(CircleShape).background(subBar))
                                    Box(Modifier.size(3.dp).clip(CircleShape).background(subBar))
                                    Box(Modifier.size(width = 10.dp, height = 4.dp).clip(CircleShape).background(subBar))
                                }
                            }
                            FpsOverlayLayoutStyle.STACKED -> {
                                Column(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(scheme.surfaceContainer)
                                        .padding(horizontal = 7.dp, vertical = 5.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Box(Modifier.size(width = 18.dp, height = 5.dp).clip(CircleShape).background(barColor))
                                        Box(Modifier.size(width = 14.dp, height = 5.dp).clip(CircleShape).background(subBar))
                                    }
                                    Box(Modifier.size(width = 34.dp, height = 1.dp).background(scheme.outlineVariant.copy(alpha = 0.5f)))
                                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Box(Modifier.size(width = 10.dp, height = 4.dp).clip(CircleShape).background(subBar))
                                        Box(Modifier.size(width = 10.dp, height = 4.dp).clip(CircleShape).background(subBar))
                                        Box(Modifier.size(width = 10.dp, height = 4.dp).clip(CircleShape).background(subBar))
                                    }
                                }
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Text(
                            text = localizedLabel(style.labelId, style.labelEn),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            ),
                            color = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun FpsMetricBentoTile(
    icon: ImageVector,
    title: String,
    valueText: String,
    checked: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    val container by animateColorAsState(
        targetValue = if (checked) scheme.secondaryContainer else scheme.surfaceContainerLow,
        animationSpec = tween(180),
        label = "bentoTileBg"
    )
    val content by animateColorAsState(
        targetValue = if (checked) scheme.onSecondaryContainer else scheme.onSurface,
        animationSpec = tween(180),
        label = "bentoTileFg"
    )
    val border by animateColorAsState(
        targetValue = if (checked) scheme.primary.copy(alpha = 0.35f) else scheme.outlineVariant.copy(alpha = 0.25f),
        animationSpec = tween(180),
        label = "bentoTileBorder"
    )
    val src = remember { MutableInteractionSource() }

    Surface(
        modifier = modifier
            .then(pressScale(src, 0.96f))
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .clip(RoundedCornerShape(if (compact) 16.dp else 20.dp))
            .clickable(enabled = enabled, interactionSource = src, indication = null, onClick = onClick),
        shape = RoundedCornerShape(if (compact) 16.dp else 20.dp),
        color = container,
        border = BorderStroke(1.dp, border)
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = if (compact) 11.dp else 14.dp,
                vertical = if (compact) 10.dp else 12.dp
            ),
            verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(if (compact) 30.dp else 34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (checked) scheme.primary.copy(alpha = 0.16f)
                            else scheme.surfaceContainerHigh
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (checked) scheme.primary else scheme.onSurfaceVariant,
                        modifier = Modifier.size(if (compact) 16.dp else 18.dp)
                    )
                }
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = if (checked) scheme.primary else scheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Medium,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Box(
                    modifier = Modifier
                        .size(if (compact) 18.dp else 20.dp)
                        .clip(CircleShape)
                        .background(
                            if (checked) scheme.primary else scheme.surfaceContainerHighest
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (checked) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = scheme.onPrimary,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun FpsQuickActionPill(
    icon: ImageVector,
    title: String,
    subtitle: String,
    active: Boolean,
    accent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    val container by animateColorAsState(
        targetValue = when {
            active && accent -> scheme.primaryContainer
            active -> scheme.secondaryContainer
            else -> scheme.surfaceContainerHigh
        },
        animationSpec = tween(180),
        label = "quickActionBg"
    )
    val fg by animateColorAsState(
        targetValue = when {
            active && accent -> scheme.onPrimaryContainer
            active -> scheme.onSecondaryContainer
            else -> scheme.onSurfaceVariant
        },
        animationSpec = tween(180),
        label = "quickActionFg"
    )
    val src = remember { MutableInteractionSource() }

    Row(
        modifier = modifier
            .then(pressScale(src, 0.96f))
            .clip(RoundedCornerShape(if (compact) 14.dp else 18.dp))
            .background(container)
            .clickable(interactionSource = src, indication = null, onClick = onClick)
            .padding(
                horizontal = if (compact) 10.dp else 14.dp,
                vertical = if (compact) 9.dp else 11.dp
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(if (compact) 18.dp else 20.dp)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = fg.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun TelemetryOverlayScreen(
    config: FloatingFpsConfig,
    targetHz: Int,
    onConfigChange: (FloatingFpsConfig) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val hapticConfig = LocalHapticConfig.current
    val telemetry = rememberSimulatedFpsTelemetry(targetHz = targetHz, active = true)
    var scaleDraft by remember(config.scale) { mutableFloatStateOf(config.scale) }
    var alphaDraft by remember(config.bgAlpha) { mutableFloatStateOf(config.bgAlpha) }
    var lastTempSource by remember {
        mutableStateOf(
            if (config.tempSource != TempSensorSource.OFF) config.tempSource else TempSensorSource.BATTERY
        )
    }
    var sensorPickerExpanded by remember { mutableStateOf(false) }
    val availableSensors = remember { ThermalSensorReader.availableSources() }
    val gpuTempAvailable = remember { ThermalSensorReader.isAvailable(TempSensorSource.GPU) }
    var sensorReadings by remember { mutableStateOf<Map<TempSensorSource, String>>(emptyMap()) }
    LaunchedEffect(config.tempSource) {
        if (config.tempSource != TempSensorSource.OFF) {
            lastTempSource = config.tempSource
        }
    }
    LaunchedEffect(sensorPickerExpanded, config.tempSource, config.showGpuTemp) {
        sensorReadings = withContext(Dispatchers.IO) {
            availableSensors
                .filter { it != TempSensorSource.OFF }
                .associateWith { ThermalSensorReader.readLabel(context, it) }
        }
    }

    val previewConfig = remember(config, scaleDraft, alphaDraft) {
        config.copy(scale = scaleDraft, bgAlpha = alphaDraft)
    }

    val toggleMetric: (Boolean, () -> FloatingFpsConfig) -> Unit = { current, updater ->
        if (!current || config.activeModuleCount > 1) {
            LuminaHapticEngine.perform(context, hapticConfig, LuminaHapticPulse.Tick)
            onConfigChange(updater())
        }
    }

    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val listState = rememberLazyListState()
    val hazeState = remember { HazeState() }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val dotColor = scheme.outlineVariant.copy(alpha = 0.35f)
    val liveGpuTemp = sensorReadings[TempSensorSource.GPU].takeIf { !it.isNullOrBlank() } ?: telemetry.gpuTempLabel
    val liveSelectedTemp = sensorReadings[config.tempSource].takeIf { !it.isNullOrBlank() } ?: telemetry.tempLabel

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = scheme.background,
        contentWindowInsets = WindowInsets(0.dp),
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
                            text = localizedLabel("FPS Meter", "FPS Meter"),
                            fontWeight = FontWeight.Bold
                        )
                    },
                    navigationIcon = {
                        LuminaBackButton(
                            onBack = onBack,
                            contentDescription = stringResource(R.string.setup_back)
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Hero live viewport fused with quick primary toggles
            item(key = "hero_stage") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    color = scheme.surfaceContainer
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(124.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            scheme.surfaceContainerLow,
                                            scheme.primaryContainer.copy(alpha = if (config.enabled) 0.24f else 0.08f)
                                        )
                                    )
                                )
                                .border(
                                    1.dp,
                                    if (config.enabled) scheme.primary.copy(alpha = 0.28f)
                                    else scheme.outlineVariant.copy(alpha = 0.3f),
                                    RoundedCornerShape(20.dp)
                                )
                                .clipToBounds()
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val step = 16.dp.toPx()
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
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(scheme.surfaceContainerHighest.copy(alpha = 0.85f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(
                                        Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(if (config.enabled) scheme.primary else scheme.onSurfaceVariant)
                                    )
                                    Text(
                                        text = if (config.enabled) "LIVE" else "STANDBY",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                                        ),
                                        color = if (config.enabled) scheme.primary else scheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = localizedLabel(config.layoutStyle.labelId, config.layoutStyle.labelEn),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                                    ),
                                    color = scheme.onSurfaceVariant
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(top = 18.dp, start = 12.dp, end = 12.dp)
                                    .graphicsLayer {
                                        scaleX = previewConfig.scale
                                        scaleY = previewConfig.scale
                                    }
                            ) {
                                FpsOverlayStyledPreview(
                                    config = previewConfig,
                                    fpsValue = telemetry.fps,
                                    cpuLoadLabel = telemetry.cpuLoadLabel,
                                    cpuClockLabel = telemetry.cpuClusterLabel,
                                    gpuLoadLabel = telemetry.gpuLoadLabel,
                                    gpuTempLabel = liveGpuTemp,
                                    tempLabel = liveSelectedTemp,
                                    ramLabel = telemetry.ramLabel,
                                    profileLabel = telemetry.profileLabel
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FpsQuickActionPill(
                                icon = Icons.Rounded.Visibility,
                                title = localizedLabel("Overlay", "Overlay"),
                                subtitle = if (config.enabled) localizedLabel("Aktif", "Active") else localizedLabel("Nonaktif", "Off"),
                                active = config.enabled,
                                accent = true,
                                onClick = {
                                    LuminaHapticEngine.perform(context, hapticConfig, LuminaHapticPulse.Tick)
                                    onConfigChange(config.copy(enabled = !config.enabled))
                                },
                                modifier = Modifier.weight(1f)
                            )
                            FpsQuickActionPill(
                                icon = Icons.Rounded.SportsEsports,
                                title = localizedLabel("Game saja", "Games only"),
                                subtitle = if (config.autoGame) localizedLabel("Otomatis", "Auto") else localizedLabel("Semua layar", "Always on"),
                                active = config.autoGame,
                                accent = false,
                                onClick = {
                                    LuminaHapticEngine.perform(context, hapticConfig, LuminaHapticPulse.Tick)
                                    onConfigChange(config.copy(autoGame = !config.autoGame))
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // 2. Visual Layout Style Gallery (previews actual layout difference!)
            item(key = "group_layout") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioSectionHeader(
                        icon = Icons.Rounded.ViewQuilt,
                        title = localizedLabel("Gaya layout", "Layout style")
                    )
                    FpsLayoutStyleGallery(
                        selectedStyle = config.layoutStyle,
                        onSelect = { style ->
                            LuminaHapticEngine.perform(context, hapticConfig, LuminaHapticPulse.Tick)
                            onConfigChange(config.copy(layoutStyle = style))
                        }
                    )
                }
            }

            // 3. Expressive 2-column Bento Metrics Grid
            item(key = "group_metrics") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioSectionHeader(
                        icon = Icons.Rounded.Insights,
                        title = localizedLabel("Metrik overlay", "Overlay metrics"),
                        trailing = "${config.activeModuleCount} " + localizedLabel("aktif", "on")
                    )

                    // Row 1: Hero FPS toggle
                    FpsHeroMetricTile(
                        icon = Icons.Rounded.Speed,
                        title = "FPS",
                        subtitle = localizedLabel("Frame rate layar secara real-time", "Real-time display frame rate"),
                        valueText = "${telemetry.fps} FPS",
                        checked = config.showFps,
                        onClick = { toggleMetric(config.showFps) { config.copy(showFps = !config.showFps) } }
                    )

                    // Row 2: CPU pair
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FpsMetricBentoTile(
                            icon = Icons.Rounded.Memory,
                            title = localizedLabel("Load CPU", "CPU Load"),
                            valueText = telemetry.cpuLoadLabel,
                            checked = config.showCpuLoad,
                            onClick = { toggleMetric(config.showCpuLoad) { config.copy(showCpuLoad = !config.showCpuLoad) } },
                            modifier = Modifier.weight(1f)
                        )
                        FpsMetricBentoTile(
                            icon = Icons.Rounded.Bolt,
                            title = localizedLabel("Clock CPU", "CPU Clock"),
                            valueText = telemetry.cpuClusterLabel,
                            checked = config.showCpuCluster,
                            onClick = { toggleMetric(config.showCpuCluster) { config.copy(showCpuCluster = !config.showCpuCluster) } },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Row 3: GPU pair
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FpsMetricBentoTile(
                            icon = Icons.Rounded.GraphicEq,
                            title = localizedLabel("Load GPU", "GPU Load"),
                            valueText = telemetry.gpuLoadLabel,
                            checked = config.showGpuLoad,
                            onClick = { toggleMetric(config.showGpuLoad) { config.copy(showGpuLoad = !config.showGpuLoad) } },
                            modifier = Modifier.weight(1f)
                        )
                        FpsMetricBentoTile(
                            icon = Icons.Rounded.DeviceThermostat,
                            title = localizedLabel("Suhu GPU", "GPU Temp"),
                            valueText = if (gpuTempAvailable) liveGpuTemp else "N/A",
                            checked = config.showGpuTemp && gpuTempAvailable,
                            enabled = gpuTempAvailable,
                            onClick = { toggleMetric(config.showGpuTemp) { config.copy(showGpuTemp = !config.showGpuTemp) } },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Row 4: System pair
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FpsMetricBentoTile(
                            icon = Icons.Rounded.DeveloperBoard,
                            title = "RAM",
                            valueText = telemetry.ramLabel,
                            checked = config.showRam,
                            onClick = { toggleMetric(config.showRam) { config.copy(showRam = !config.showRam) } },
                            modifier = Modifier.weight(1f)
                        )
                        FpsMetricBentoTile(
                            icon = Icons.Rounded.Tune,
                            title = localizedLabel("Profil", "Profile"),
                            valueText = formatOverlayProfileName(telemetry.profileLabel),
                            checked = config.showProfile,
                            onClick = { toggleMetric(config.showProfile) { config.copy(showProfile = !config.showProfile) } },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Row 5: Featured expandable Thermal Sensor picker
                    TempSensorPickerCard(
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
                                return@TempSensorPickerCard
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

            // 4. Appearance sliders + Restore defaults (replaces Interval Update)
            item(key = "group_appearance") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioSectionHeader(
                        icon = Icons.Rounded.Tune,
                        title = localizedLabel("Tampilan", "Appearance")
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        HudSliderRow(
                            index = 0,
                            count = 2,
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
                            count = 2,
                            label = localizedLabel("Opasitas", "Opacity"),
                            valueText = "${(alphaDraft * 100).roundToInt()}%",
                            value = alphaDraft,
                            valueRange = 0.25f..1.0f,
                            onValueChange = { alphaDraft = it },
                            onValueChangeFinished = {
                                onConfigChange(config.copy(bgAlpha = alphaDraft))
                            }
                        )
                    }
                }
            }

            item(key = "group_restore") {
                val src = remember { MutableInteractionSource() }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(pressScale(src, 0.98f))
                        .clip(RoundedCornerShape(24.dp))
                        .clickable(interactionSource = src, indication = null) {
                            LuminaHapticEngine.perform(context, hapticConfig, LuminaHapticPulse.Tick)
                            scaleDraft = 1.0f
                            alphaDraft = 0.88f
                            sensorPickerExpanded = false
                            onConfigChange(config.restoredDefaults())
                        },
                    shape = RoundedCornerShape(24.dp),
                    color = scheme.surfaceContainerLow
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(scheme.errorContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = null,
                                tint = scheme.onErrorContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = localizedLabel("Pulihkan default", "Restore defaults"),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                                ),
                                color = scheme.error
                            )
                            Text(
                                text = localizedLabel(
                                    "Kembalikan metrik, layout, dan tampilan ke bawaan",
                                    "Reset metrics, layout style, and appearance"
                                ),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                                ),
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioSectionHeader(
    icon: ImageVector,
    title: String,
    trailing: String? = null
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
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
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.SemiBold,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = scheme.primary,
            modifier = Modifier.weight(1f)
        )
        if (!trailing.isNullOrBlank()) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun FpsHeroMetricTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    valueText: String,
    checked: Boolean,
    onClick: () -> Unit,
    compact: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    val container by animateColorAsState(
        targetValue = if (checked) scheme.secondaryContainer else scheme.surfaceContainerLow,
        animationSpec = tween(180),
        label = "heroMetricBg"
    )
    val border by animateColorAsState(
        targetValue = if (checked) scheme.primary.copy(alpha = 0.35f) else scheme.outlineVariant.copy(alpha = 0.25f),
        animationSpec = tween(180),
        label = "heroMetricBorder"
    )
    val src = remember { MutableInteractionSource() }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .then(pressScale(src, 0.98f))
            .clip(RoundedCornerShape(if (compact) 16.dp else 20.dp))
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        shape = RoundedCornerShape(if (compact) 16.dp else 20.dp),
        color = container,
        border = BorderStroke(1.dp, border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = if (compact) 12.dp else 14.dp,
                    vertical = if (compact) 10.dp else 12.dp
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 34.dp else 38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (checked) scheme.primary.copy(alpha = 0.16f)
                        else scheme.surfaceContainerHigh
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (checked) scheme.primary else scheme.onSurfaceVariant,
                    modifier = Modifier.size(if (compact) 18.dp else 20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = if (checked) scheme.onSecondaryContainer else scheme.onSurface
                )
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
            Text(
                text = valueText,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum",
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = if (checked) scheme.primary else scheme.onSurfaceVariant
            )
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(if (checked) scheme.primary else scheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center
            ) {
                if (checked) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = scheme.onPrimary,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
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
internal fun TempSensorPickerCard(
    selectedSource: TempSensorSource,
    availableSources: List<TempSensorSource>,
    readings: Map<TempSensorSource, String>,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onSelect: (TempSensorSource) -> Unit,
    compact: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    val active = selectedSource != TempSensorSource.OFF
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(180),
        label = "tempPickerChevron"
    )
    val selectedLabel = localizedLabel(selectedSource.labelId, selectedSource.labelEn)
    val selectedReading = readings[selectedSource].orEmpty()
    val valueText = when {
        !active -> localizedLabel("Mati", "Off")
        selectedReading.isNotBlank() -> selectedReading
        else -> "--°C"
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(if (compact) 16.dp else 20.dp),
        color = if (active) scheme.secondaryContainer else scheme.surfaceContainerLow,
        border = BorderStroke(
            1.dp,
            if (active) scheme.primary.copy(alpha = 0.35f) else scheme.outlineVariant.copy(alpha = 0.25f)
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(
                        horizontal = if (compact) 12.dp else 14.dp,
                        vertical = if (compact) 10.dp else 12.dp
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(if (compact) 34.dp else 38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (active) scheme.primary.copy(alpha = 0.16f)
                            else scheme.surfaceContainerHigh
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Thermostat,
                        contentDescription = null,
                        tint = if (active) scheme.primary else scheme.onSurfaceVariant,
                        modifier = Modifier.size(if (compact) 18.dp else 20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = localizedLabel("Sensor suhu", "Temperature sensor"),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        color = if (active) scheme.onSecondaryContainer else scheme.onSurface
                    )
                    Text(
                        text = if (active) {
                            "$selectedLabel · ${localizedLabel("ketuk untuk ganti", "tap to change")}"
                        } else {
                            localizedLabel("Ketuk untuk memilih sensor", "Tap to choose a sensor")
                        },
                        style = MaterialTheme.typography.bodySmall.copy(
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = if (active) scheme.primary else scheme.onSurfaceVariant
                )
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = localizedLabel("Pilih sensor suhu", "Choose temperature sensor"),
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(20.dp)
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
                        .padding(start = 8.dp, end = 12.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    availableSources.forEach { source ->
                        val isSelected = source == selectedSource
                        val reading = readings[source].orEmpty()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) scheme.primary.copy(alpha = 0.14f)
                                    else Color.Transparent
                                )
                                .clickable { onSelect(source) }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = { onSelect(source) }
                            )
                            Text(
                                text = localizedLabel(source.labelId, source.labelEn),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                                ),
                                color = if (isSelected) scheme.onSurface else scheme.onSurfaceVariant,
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
                                    color = if (isSelected) scheme.primary else scheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

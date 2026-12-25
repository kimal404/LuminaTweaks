@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.luminatweaks.gamedeck

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewQuilt
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luminatweaks.ui.component.pressScale
import com.luminatweaks.ui.screen.FloatingFpsConfig
import com.luminatweaks.ui.screen.FpsHeroMetricTile
import com.luminatweaks.ui.screen.FpsLayoutStyleGallery
import com.luminatweaks.ui.screen.FpsMetricBentoTile
import com.luminatweaks.ui.screen.FpsOverlayStyledPreview
import com.luminatweaks.ui.screen.FpsQuickActionPill
import com.luminatweaks.ui.screen.TempSensorPickerCard
import com.luminatweaks.util.TempSensorSource
import com.luminatweaks.util.ThermalSensorReader
import com.luminatweaks.util.formatOverlayProfileName
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val fpsNoFontPadding = PlatformTextStyle(includeFontPadding = false)

private fun snapPercent(raw: Float, range: ClosedFloatingPointRange<Float>): Float {
    val clamped = raw.coerceIn(range.start, range.endInclusive)
    return ((clamped * 100f).roundToInt() / 100f).coerceIn(range.start, range.endInclusive)
}

@Composable
internal fun DeckFpsMeterPanel(
    state: GameDeckUiState,
    config: FloatingFpsConfig,
    cornerRadiusDp: Int,
    compact: Boolean,
    onChange: (FloatingFpsConfig) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val pad = if (compact) 10.dp else 14.dp
    val gap = if (compact) 8.dp else 10.dp
    val outerCorner = cornerRadiusDp.coerceIn(12, 28).dp
    val innerCorner = (outerCorner * (4f / 26f)).coerceIn(2.dp, 6.dp)
    val resetSrc = remember { MutableInteractionSource() }
    val latestConfig by rememberUpdatedState(config)
    val scaleRange = 0.8f..1.3f
    val alphaRange = 0.25f..1.0f

    var scaleDraft by remember { mutableFloatStateOf(config.scale.coerceIn(scaleRange)) }
    var lastSentScale by remember { mutableFloatStateOf(config.scale.coerceIn(scaleRange)) }
    var alphaDraft by remember { mutableFloatStateOf(config.bgAlpha.coerceIn(alphaRange)) }
    var lastSentAlpha by remember { mutableFloatStateOf(config.bgAlpha.coerceIn(alphaRange)) }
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

    LaunchedEffect(config.scale) {
        val incoming = config.scale.coerceIn(scaleRange)
        if (abs(incoming - lastSentScale) > 0.005f) {
            scaleDraft = incoming
            lastSentScale = incoming
        }
    }
    LaunchedEffect(config.bgAlpha) {
        val incoming = config.bgAlpha.coerceIn(alphaRange)
        if (abs(incoming - lastSentAlpha) > 0.005f) {
            alphaDraft = incoming
            lastSentAlpha = incoming
        }
    }

    val previewConfig = remember(config, scaleDraft, alphaDraft) {
        config.copy(scale = scaleDraft, bgAlpha = alphaDraft)
    }

    val toggleMetric: (Boolean, () -> FloatingFpsConfig) -> Unit = { current, updater ->
        if (!current || config.activeModuleCount > 1) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onChange(updater())
        }
    }

    val pushScale: (Float) -> Unit = { raw ->
        val next = snapPercent(raw, scaleRange)
        scaleDraft = next
        if (abs(next - lastSentScale) >= 0.01f) {
            lastSentScale = next
            onChange(latestConfig.copy(scale = next, bgAlpha = alphaDraft))
        }
    }

    val pushAlpha: (Float) -> Unit = { raw ->
        val next = snapPercent(raw, alphaRange)
        alphaDraft = next
        if (abs(next - lastSentAlpha) >= 0.01f) {
            lastSentAlpha = next
            onChange(latestConfig.copy(scale = scaleDraft, bgAlpha = next))
        }
    }

    val displayFps = if (state.fps > 0) state.fps else state.targetHz.coerceAtLeast(60)
    val displayCpuLoad = if (state.cpuPercent > 0) "${state.cpuPercent}%" else "42%"
    val displayGpuLoad = if (state.gpuPercent > 0) "${state.gpuPercent}%" else "58%"
    val rawProfile = if (state.profileAutoMode) state.profile else state.profileOverride
    val displayProfile = formatOverlayProfileName(rawProfile)
    val liveGpuTemp = sensorReadings[TempSensorSource.GPU].takeIf { !it.isNullOrBlank() } ?: "45.1°C"
    val liveSelectedTemp = sensorReadings[config.tempSource].takeIf { !it.isNullOrBlank() }
        ?: state.tempLabel.takeIf { it.isNotBlank() && it != "--" }
        ?: "38.1°C"
    val dotColor = scheme.outlineVariant.copy(alpha = 0.35f)
    val resetDesc = deckLabel("Pulihkan pengaturan default", "Restore default settings")

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(pad),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        DeckSubpageHeader(
            title = "FPS Meter",
            onBack = onBack,
            trailing = {
                Row(
                    modifier = Modifier
                        .height(30.dp)
                        .then(pressScale(resetSrc, 0.94f))
                        .clip(CircleShape)
                        .background(scheme.errorContainer)
                        .semantics {
                            role = Role.Button
                            contentDescription = resetDesc
                        }
                        .clickable(interactionSource = resetSrc, indication = null) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            scaleDraft = 1.0f
                            lastSentScale = 1.0f
                            alphaDraft = 0.88f
                            lastSentAlpha = 0.88f
                            sensorPickerExpanded = false
                            onChange(latestConfig.restoredDefaults())
                        }
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        tint = scheme.onErrorContainer,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = deckLabel("Pulihkan", "Restore"),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            platformStyle = fpsNoFontPadding
                        ),
                        color = scheme.onErrorContainer,
                        maxLines = 1
                    )
                }
            }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .deckFadingScroll(),
            verticalArrangement = Arrangement.spacedBy(gap)
        ) {
            // 1. Hero viewport + fused quick toggles
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(outerCorner),
                color = scheme.surfaceContainer
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (compact) 86.dp else 100.dp)
                            .clip(RoundedCornerShape((outerCorner - 6.dp).coerceAtLeast(12.dp)))
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        scheme.surfaceContainerLow,
                                        scheme.primaryContainer.copy(alpha = if (config.enabled) 0.24f else 0.08f)
                                    )
                                )
                            )
                            .clipToBounds()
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
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 9.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(scheme.surfaceContainerHighest.copy(alpha = 0.85f))
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(if (config.enabled) scheme.primary else scheme.onSurfaceVariant)
                                )
                                Text(
                                    text = if (config.enabled) "LIVE" else "STANDBY",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        platformStyle = fpsNoFontPadding
                                    ),
                                    color = if (config.enabled) scheme.primary else scheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = deckLabel(config.layoutStyle.labelId, config.layoutStyle.labelEn),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    platformStyle = fpsNoFontPadding
                                ),
                                color = scheme.onSurfaceVariant
                            )
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(top = 16.dp, start = 8.dp, end = 8.dp)
                                .graphicsLayer {
                                    scaleX = previewConfig.scale
                                    scaleY = previewConfig.scale
                                }
                        ) {
                            FpsOverlayStyledPreview(
                                config = previewConfig,
                                fpsValue = displayFps,
                                cpuLoadLabel = displayCpuLoad,
                                cpuClockLabel = "3.3GHz",
                                gpuLoadLabel = displayGpuLoad,
                                gpuTempLabel = liveGpuTemp,
                                tempLabel = liveSelectedTemp,
                                ramLabel = "54%",
                                profileLabel = displayProfile
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FpsQuickActionPill(
                            icon = Icons.Rounded.Visibility,
                            title = deckLabel("Overlay", "Overlay"),
                            subtitle = if (config.enabled) deckLabel("Aktif", "Active") else deckLabel("Mati", "Off"),
                            active = config.enabled,
                            accent = true,
                            compact = true,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onChange(latestConfig.copy(enabled = !latestConfig.enabled, scale = scaleDraft, bgAlpha = alphaDraft))
                            },
                            modifier = Modifier.weight(1f)
                        )
                        FpsQuickActionPill(
                            icon = Icons.Rounded.SportsEsports,
                            title = deckLabel("Game saja", "Games only"),
                            subtitle = if (config.autoGame) deckLabel("Otomatis", "Auto") else deckLabel("Semua", "Always"),
                            active = config.autoGame,
                            accent = false,
                            compact = true,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onChange(latestConfig.copy(autoGame = !latestConfig.autoGame))
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 2. Layout Style visual gallery
            FpsMeterGroupHeader(
                icon = Icons.Rounded.ViewQuilt,
                title = deckLabel("Gaya layout", "Layout style")
            )
            FpsLayoutStyleGallery(
                selectedStyle = config.layoutStyle,
                compact = true,
                onSelect = { style ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onChange(latestConfig.copy(layoutStyle = style))
                }
            )

            // 3. Bento Metrics Grid
            FpsMeterGroupHeader(
                icon = Icons.Rounded.Insights,
                title = deckLabel("Metrik overlay", "Overlay metrics"),
                trailing = "${config.activeModuleCount} " + deckLabel("aktif", "on")
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FpsHeroMetricTile(
                    icon = Icons.Rounded.Speed,
                    title = "FPS",
                    subtitle = deckLabel("Frame rate layar real-time", "Real-time frame rate"),
                    valueText = "$displayFps FPS",
                    checked = config.showFps,
                    compact = true,
                    onClick = { toggleMetric(config.showFps) { latestConfig.copy(showFps = !latestConfig.showFps) } }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FpsMetricBentoTile(
                        icon = Icons.Rounded.Memory,
                        title = deckLabel("Load CPU", "CPU Load"),
                        valueText = displayCpuLoad,
                        checked = config.showCpuLoad,
                        compact = true,
                        onClick = { toggleMetric(config.showCpuLoad) { latestConfig.copy(showCpuLoad = !latestConfig.showCpuLoad) } },
                        modifier = Modifier.weight(1f)
                    )
                    FpsMetricBentoTile(
                        icon = Icons.Rounded.Bolt,
                        title = deckLabel("Clock CPU", "CPU Clock"),
                        valueText = "3.3GHz",
                        checked = config.showCpuCluster,
                        compact = true,
                        onClick = { toggleMetric(config.showCpuCluster) { latestConfig.copy(showCpuCluster = !latestConfig.showCpuCluster) } },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FpsMetricBentoTile(
                        icon = Icons.Rounded.GraphicEq,
                        title = deckLabel("Load GPU", "GPU Load"),
                        valueText = displayGpuLoad,
                        checked = config.showGpuLoad,
                        compact = true,
                        onClick = { toggleMetric(config.showGpuLoad) { latestConfig.copy(showGpuLoad = !latestConfig.showGpuLoad) } },
                        modifier = Modifier.weight(1f)
                    )
                    FpsMetricBentoTile(
                        icon = Icons.Rounded.DeviceThermostat,
                        title = deckLabel("Suhu GPU", "GPU Temp"),
                        valueText = if (gpuTempAvailable) liveGpuTemp else "N/A",
                        checked = config.showGpuTemp && gpuTempAvailable,
                        enabled = gpuTempAvailable,
                        compact = true,
                        onClick = { toggleMetric(config.showGpuTemp) { latestConfig.copy(showGpuTemp = !latestConfig.showGpuTemp) } },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FpsMetricBentoTile(
                        icon = Icons.Rounded.DeveloperBoard,
                        title = "RAM",
                        valueText = "54%",
                        checked = config.showRam,
                        compact = true,
                        onClick = { toggleMetric(config.showRam) { latestConfig.copy(showRam = !latestConfig.showRam) } },
                        modifier = Modifier.weight(1f)
                    )
                    FpsMetricBentoTile(
                        icon = Icons.Rounded.Tune,
                        title = deckLabel("Profil", "Profile"),
                        valueText = displayProfile,
                        checked = config.showProfile,
                        compact = true,
                        onClick = { toggleMetric(config.showProfile) { latestConfig.copy(showProfile = !latestConfig.showProfile) } },
                        modifier = Modifier.weight(1f)
                    )
                }
                TempSensorPickerCard(
                    selectedSource = config.tempSource,
                    availableSources = availableSensors,
                    readings = sensorReadings,
                    expanded = sensorPickerExpanded,
                    compact = true,
                    onToggleExpand = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        sensorPickerExpanded = !sensorPickerExpanded
                    },
                    onSelect = { source ->
                        if (source == TempSensorSource.OFF && latestConfig.showTemp && latestConfig.activeModuleCount <= 1) {
                            return@TempSensorPickerCard
                        }
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (source != TempSensorSource.OFF) {
                            lastTempSource = source
                        }
                        onChange(
                            latestConfig.copy(
                                showTemp = source != TempSensorSource.OFF,
                                tempSource = source
                            )
                        )
                        sensorPickerExpanded = false
                    }
                )
            }

            // 4. Appearance sliders
            FpsMeterGroupHeader(
                icon = Icons.Rounded.Tune,
                title = deckLabel("Tampilan", "Appearance")
            )
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = deckGroupedShape(0, 1, outerCorner, innerCorner),
                color = scheme.surfaceContainer
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DeckContinuousSlider(
                        label = deckLabel("Ukuran", "Scale"),
                        valueText = "${(scaleDraft * 100f).roundToInt()}%",
                        value = scaleDraft,
                        valueRange = scaleRange,
                        onValueChange = pushScale,
                        onValueChangeFinished = { raw ->
                            val committed = snapPercent(raw, scaleRange)
                            scaleDraft = committed
                            lastSentScale = committed
                            onChange(latestConfig.copy(scale = committed, bgAlpha = alphaDraft))
                        }
                    )
                    DeckContinuousSlider(
                        label = deckLabel("Opasitas", "Opacity"),
                        valueText = "${(alphaDraft * 100f).roundToInt()}%",
                        value = alphaDraft,
                        valueRange = alphaRange,
                        onValueChange = pushAlpha,
                        onValueChangeFinished = { raw ->
                            val committed = snapPercent(raw, alphaRange)
                            alphaDraft = committed
                            lastSentAlpha = committed
                            onChange(latestConfig.copy(scale = scaleDraft, bgAlpha = committed))
                        }
                    )
                }
            }

            Spacer(Modifier.height(2.dp))
        }
    }
}

@Composable
private fun FpsMeterGroupHeader(
    icon: ImageVector,
    title: String,
    trailing: String? = null
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 10.dp, end = 6.dp, top = 2.dp),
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
                platformStyle = fpsNoFontPadding
            ),
            color = scheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (!trailing.isNullOrBlank()) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                    platformStyle = fpsNoFontPadding
                ),
                color = scheme.onSurfaceVariant
            )
        }
    }
}

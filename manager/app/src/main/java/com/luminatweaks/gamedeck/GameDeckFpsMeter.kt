@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.luminatweaks.gamedeck

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.luminatweaks.ui.component.pressScale
import com.luminatweaks.ui.screen.FloatingFpsConfig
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

    val resetDesc = deckLabel("Reset pengaturan FPS meter", "Reset FPS meter settings")
    val displayFps = if (state.fps > 0) "${state.fps} FPS" else "${state.targetHz.coerceAtLeast(60)} FPS"
    val rawProfile = if (state.profileAutoMode) state.profile else state.profileOverride
    val displayProfile = formatOverlayProfileName(rawProfile)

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
                        .background(scheme.surfaceContainerHigh)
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
                            onChange(
                                latestConfig.copy(
                                    showFps = true,
                                    showCpuCluster = false,
                                    showTemp = false,
                                    tempSource = TempSensorSource.OFF,
                                    showRam = false,
                                    showProfile = false,
                                    scale = 1.0f,
                                    bgAlpha = 0.88f
                                )
                            )
                        }
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Reset",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            platformStyle = fpsNoFontPadding
                        ),
                        color = scheme.onSurfaceVariant,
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
            FpsMeterPreviewCard(
                state = state,
                config = previewConfig,
                outerCorner = outerCorner,
                compact = compact,
                onToggleEnabled = { next ->
                    onChange(latestConfig.copy(enabled = next, scale = scaleDraft, bgAlpha = alphaDraft))
                }
            )

            FpsMeterGroupHeader(
                icon = Icons.Rounded.Insights,
                title = deckLabel("Metrik overlay", "Overlay metrics")
            )

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                FpsMetricSwitchRow(
                    shape = deckGroupedShape(0, 5, outerCorner, innerCorner),
                    icon = Icons.Rounded.Speed,
                    title = "FPS",
                    subtitle = deckLabel("Frame rate per detik", "Frames per second"),
                    previewValue = displayFps,
                    checked = config.showFps,
                    onCheckedChange = {
                        toggleMetric(config.showFps) { latestConfig.copy(showFps = !latestConfig.showFps) }
                    }
                )

                FpsMetricSwitchRow(
                    shape = deckGroupedShape(1, 5, outerCorner, innerCorner),
                    icon = Icons.Rounded.Memory,
                    title = "CPU",
                    subtitle = deckLabel("Frekuensi clock tertinggi", "Peak CPU clock frequency"),
                    previewValue = "3.3GHz",
                    checked = config.showCpuCluster,
                    onCheckedChange = {
                        toggleMetric(config.showCpuCluster) { latestConfig.copy(showCpuCluster = !latestConfig.showCpuCluster) }
                    }
                )

                FpsTempMetricRow(
                    shape = deckGroupedShape(2, 5, outerCorner, innerCorner),
                    checked = config.showTemp && config.tempSource != TempSensorSource.OFF,
                    selectedSource = config.tempSource,
                    availableSources = availableSensors,
                    readings = sensorReadings,
                    expanded = sensorPickerExpanded,
                    onToggleExpand = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        sensorPickerExpanded = !sensorPickerExpanded
                    },
                    onToggleEnabled = { enabled ->
                        toggleMetric(config.showTemp) {
                            val nextSource = if (!enabled) {
                                TempSensorSource.OFF
                            } else {
                                lastTempSource.takeIf { it in availableSensors } ?: TempSensorSource.BATTERY
                            }
                            latestConfig.copy(
                                showTemp = nextSource != TempSensorSource.OFF,
                                tempSource = nextSource
                            )
                        }
                    },
                    onSelect = { source ->
                        if (source == TempSensorSource.OFF && latestConfig.showTemp && latestConfig.activeModuleCount <= 1) {
                            return@FpsTempMetricRow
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

                FpsMetricSwitchRow(
                    shape = deckGroupedShape(3, 5, outerCorner, innerCorner),
                    icon = Icons.Rounded.DeveloperBoard,
                    title = "RAM",
                    subtitle = deckLabel("Pemakaian memori aktif", "Active memory usage"),
                    previewValue = "54%",
                    checked = config.showRam,
                    onCheckedChange = {
                        toggleMetric(config.showRam) { latestConfig.copy(showRam = !latestConfig.showRam) }
                    }
                )

                FpsMetricSwitchRow(
                    shape = deckGroupedShape(4, 5, outerCorner, innerCorner),
                    icon = Icons.Rounded.Bolt,
                    title = deckLabel("Profil", "Profile"),
                    subtitle = deckLabel("Mode performa aktif", "Active performance mode"),
                    previewValue = displayProfile,
                    checked = config.showProfile,
                    onCheckedChange = {
                        toggleMetric(config.showProfile) { latestConfig.copy(showProfile = !latestConfig.showProfile) }
                    }
                )
            }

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
    title: String
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 6.dp, top = 2.dp),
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
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FpsMetricSwitchRow(
    shape: Shape,
    icon: ImageVector,
    title: String,
    subtitle: String,
    previewValue: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val iconBg by animateColorAsState(
        targetValue = if (checked) scheme.secondaryContainer else scheme.surfaceContainerHigh,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "fpsRowIconBg"
    )
    val iconTint by animateColorAsState(
        targetValue = if (checked) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "fpsRowIconTint"
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = scheme.surfaceContainer
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onCheckedChange(!checked) }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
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
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            platformStyle = fpsNoFontPadding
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
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = previewValue,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum",
                                    platformStyle = fpsNoFontPadding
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
                        platformStyle = fpsNoFontPadding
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
                        imageVector = if (checked) Icons.Filled.Check else Icons.Filled.Close,
                        contentDescription = null,
                        tint = if (checked) scheme.primary else scheme.surfaceContainerHighest,
                        modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                }
            )
        }
    }
}

@Composable
private fun FpsTempMetricRow(
    shape: Shape,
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
    val motion = MaterialTheme.motionScheme
    val iconBg by animateColorAsState(
        targetValue = if (checked) scheme.secondaryContainer else scheme.surfaceContainerHigh,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "fpsTempIconBg"
    )
    val iconTint by animateColorAsState(
        targetValue = if (checked) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "fpsTempIconTint"
    )
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = motion.fastEffectsSpec<Float>(),
        label = "fpsTempChevron"
    )
    val selectedLabel = deckLabel(selectedSource.labelId, selectedSource.labelEn)
    val selectedReading = readings[selectedSource].orEmpty()
    val subtitleText = if (!checked) {
        deckLabel("Ketuk untuk memilih sensor", "Tap to choose sensor")
    } else if (selectedReading.isNotBlank()) {
        "$selectedLabel · $selectedReading"
    } else {
        selectedLabel
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = scheme.surfaceContainer
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Thermostat,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = deckLabel("Suhu", "Temperature"),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                platformStyle = fpsNoFontPadding
                            ),
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = deckLabel("Pilih sensor suhu", "Choose temperature sensor"),
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(16.dp)
                                .graphicsLayer { rotationZ = chevronRotation }
                        )
                    }
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFeatureSettings = "tnum",
                            platformStyle = fpsNoFontPadding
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
                            imageVector = if (checked) Icons.Filled.Check else Icons.Filled.Close,
                            contentDescription = null,
                            tint = if (checked) scheme.primary else scheme.surfaceContainerHighest,
                            modifier = Modifier.size(SwitchDefaults.IconSize)
                        )
                    }
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn(motion.fastEffectsSpec<Float>()) +
                    expandVertically(motion.defaultSpatialSpec<IntSize>()),
                exit = fadeOut(motion.fastEffectsSpec<Float>()) +
                    shrinkVertically(motion.defaultSpatialSpec<IntSize>())
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, end = 12.dp, bottom = 10.dp),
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
                                    if (active) scheme.secondaryContainer.copy(alpha = 0.55f)
                                    else Color.Transparent
                                )
                                .clickable { onSelect(source) }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = active,
                                onClick = { onSelect(source) }
                            )
                            Text(
                                text = deckLabel(source.labelId, source.labelEn),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                    platformStyle = fpsNoFontPadding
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
                                        platformStyle = fpsNoFontPadding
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
}

@Composable
private fun FpsMeterPreviewCard(
    state: GameDeckUiState,
    config: FloatingFpsConfig,
    outerCorner: Dp,
    compact: Boolean,
    onToggleEnabled: (Boolean) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val innerRadius = (outerCorner - 6.dp).coerceAtLeast(12.dp)
    val dotColor = scheme.outlineVariant.copy(alpha = 0.35f)
    val toggleDesc = deckLabel("Aktifkan FPS meter", "Enable FPS meter")

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(outerCorner),
        color = scheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = deckLabel("Pratinjau overlay", "Overlay preview"),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            platformStyle = fpsNoFontPadding
                        ),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (config.enabled) {
                            deckLabel("Aktif di layar", "Active on screen")
                        } else {
                            deckLabel("Nonaktif", "Off")
                        },
                        style = MaterialTheme.typography.bodySmall.copy(
                            platformStyle = fpsNoFontPadding
                        ),
                        color = if (config.enabled) scheme.primary else scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Switch(
                    checked = config.enabled,
                    modifier = Modifier.semantics { contentDescription = toggleDesc },
                    onCheckedChange = { next ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleEnabled(next)
                    },
                    thumbContent = {
                        Icon(
                            imageVector = if (config.enabled) Icons.Filled.Check else Icons.Filled.Close,
                            contentDescription = null,
                            tint = if (config.enabled) scheme.primary else scheme.surfaceContainerHighest,
                            modifier = Modifier.size(SwitchDefaults.IconSize)
                        )
                    }
                )
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (compact) 76.dp else 88.dp),
                shape = RoundedCornerShape(innerRadius),
                color = scheme.surfaceContainerLow,
                border = BorderStroke(
                    1.dp,
                    if (config.enabled) scheme.primary.copy(alpha = 0.25f)
                    else scheme.outlineVariant.copy(alpha = 0.35f)
                )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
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
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .graphicsLayer {
                                scaleX = config.scale
                                scaleY = config.scale
                            }
                    ) {
                        FpsMeterPreviewBadge(state = state, config = config)
                    }
                }
            }
        }
    }
}

@Composable
private fun FpsMeterPreviewBadge(
    state: GameDeckUiState,
    config: FloatingFpsConfig
) {
    val scheme = MaterialTheme.colorScheme
    val outerAlpha = config.bgAlpha.coerceIn(0.25f, 1.0f)
    val pillBg = scheme.secondaryContainer.copy(alpha = (outerAlpha + 0.08f).coerceAtMost(1.0f))
    val pillFg = scheme.onSecondaryContainer

    val displayFps = if (state.fps > 0) state.fps else state.targetHz.coerceAtLeast(60)
    val displayTemp = if (state.tempLabel.isNotBlank() && state.tempLabel != "--") state.tempLabel else "38.1°C"
    val rawProfile = if (state.profileAutoMode) state.profile else state.profileOverride
    val displayProfile = formatOverlayProfileName(rawProfile)

    val labeledItems = remember(config, displayTemp, displayProfile) {
        buildList<Pair<String, String>> {
            if (config.showCpuCluster) add("CPU" to "3.3GHz")
            if (config.showTemp && config.tempSource != TempSensorSource.OFF) {
                add(config.tempSource.shortLabel.ifEmpty { "TEMP" } to displayTemp)
            }
            if (config.showRam) add("RAM" to "54%")
            if (config.showProfile) add("Profile" to displayProfile)
        }
    }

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
                    Text(
                        text = "$displayFps",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                            platformStyle = fpsNoFontPadding
                        ),
                        color = pillFg,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = "FPS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            platformStyle = fpsNoFontPadding
                        ),
                        color = pillFg.copy(alpha = 0.72f),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            labeledItems.forEach { (label, value) ->
                Row(
                    modifier = Modifier
                        .height(24.dp)
                        .clip(CircleShape)
                        .background(pillBg)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            platformStyle = fpsNoFontPadding
                        ),
                        color = pillFg.copy(alpha = 0.72f),
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = value,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                            platformStyle = fpsNoFontPadding
                        ),
                        color = pillFg,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

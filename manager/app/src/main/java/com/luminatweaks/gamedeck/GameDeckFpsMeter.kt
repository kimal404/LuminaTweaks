@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.luminatweaks.gamedeck

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.RestartAlt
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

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
                            onChange(
                                latestConfig.copy(
                                    showFps = true,
                                    showFrametime = true,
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
                title = deckLabel("Metrik", "Metrics")
            )

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = deckGroupedShape(0, 2, outerCorner, innerCorner),
                    color = scheme.surfaceContainer
                ) {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FpsMetricChip(
                            label = "FPS",
                            selected = config.showFps,
                            onClick = { toggleMetric(config.showFps) { latestConfig.copy(showFps = !latestConfig.showFps) } }
                        )
                        FpsMetricChip(
                            label = "Frametime",
                            selected = config.showFrametime,
                            onClick = { toggleMetric(config.showFrametime) { latestConfig.copy(showFrametime = !latestConfig.showFrametime) } }
                        )
                        FpsMetricChip(
                            label = "CPU",
                            selected = config.showCpuCluster,
                            onClick = { toggleMetric(config.showCpuCluster) { latestConfig.copy(showCpuCluster = !latestConfig.showCpuCluster) } }
                        )
                        FpsMetricChip(
                            label = deckLabel("Suhu", "Temp"),
                            selected = config.showTemp,
                            onClick = {
                                toggleMetric(config.showTemp) {
                                    val nextSource = if (latestConfig.showTemp) {
                                        TempSensorSource.OFF
                                    } else {
                                        lastTempSource.takeIf { it in availableSensors } ?: TempSensorSource.BATTERY
                                    }
                                    latestConfig.copy(
                                        showTemp = nextSource != TempSensorSource.OFF,
                                        tempSource = nextSource
                                    )
                                }
                            }
                        )
                        FpsMetricChip(
                            label = "RAM",
                            selected = config.showRam,
                            onClick = { toggleMetric(config.showRam) { latestConfig.copy(showRam = !latestConfig.showRam) } }
                        )
                        FpsMetricChip(
                            label = deckLabel("Profil", "Profile"),
                            selected = config.showProfile,
                            onClick = { toggleMetric(config.showProfile) { latestConfig.copy(showProfile = !latestConfig.showProfile) } }
                        )
                    }
                }

                FpsTempSensorCard(
                    shape = deckGroupedShape(1, 2, outerCorner, innerCorner),
                    selectedSource = config.tempSource,
                    availableSources = availableSensors,
                    readings = sensorReadings,
                    expanded = sensorPickerExpanded,
                    onToggleExpand = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        sensorPickerExpanded = !sensorPickerExpanded
                    },
                    onSelect = { source ->
                        if (source == TempSensorSource.OFF && latestConfig.showTemp && latestConfig.activeModuleCount <= 1) {
                            return@FpsTempSensorCard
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
                            deckLabel("Overlay aktif di layar", "Overlay active on screen")
                        } else {
                            deckLabel("Overlay nonaktif", "Overlay off")
                        },
                        style = MaterialTheme.typography.bodySmall.copy(platformStyle = fpsNoFontPadding),
                        color = scheme.onSurfaceVariant,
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

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (compact) 70.dp else 78.dp)
                    .clip(RoundedCornerShape(innerRadius))
                    .background(scheme.surfaceContainerLow)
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
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier.graphicsLayer {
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
    val displayFrametime = if (state.frametimeMs > 0f) state.frametimeMs else 1000f / displayFps.toFloat()
    val displayCpu = if (state.cpuPercent > 0) "${state.cpuPercent}%" else "32%"
    val displayTemp = if (state.tempLabel.isNotBlank() && state.tempLabel != "--") state.tempLabel else "38.1°C"
    val rawProfile = if (state.profileAutoMode) state.profile else state.profileOverride
    val displayProfile = rawProfile.ifBlank { "Balanced" }

    val metricTexts = remember(config, displayFrametime, displayCpu, displayTemp, displayProfile) {
        buildList {
            if (config.showFrametime) add(String.format(Locale.US, "%.1fms", displayFrametime))
            if (config.showCpuCluster) add(displayCpu)
            if (config.showTemp) add(displayTemp)
            if (config.showRam) add("54%")
            if (config.showProfile) add(displayProfile)
        }
    }

    Surface(
        shape = CircleShape,
        color = scheme.surfaceContainerHighest.copy(alpha = outerAlpha)
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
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

            metricTexts.forEach { text ->
                Box(
                    modifier = Modifier
                        .height(24.dp)
                        .clip(CircleShape)
                        .background(pillBg)
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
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

@Composable
private fun FpsMetricChip(
    label: String,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val bg by animateColorAsState(
        targetValue = if (selected) scheme.secondaryContainer else scheme.surfaceContainerHigh,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "fpsMetricBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "fpsMetricFg"
    )
    val src = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .then(pressScale(src, 0.94f))
            .clip(CircleShape)
            .background(bg)
            .graphicsLayer { alpha = if (enabled) 1f else 0.42f }
            .semantics {
                role = Role.Checkbox
                toggleableState = if (selected) ToggleableState.On else ToggleableState.Off
            }
            .clickable(enabled = enabled, interactionSource = src, indication = null, onClick = onClick)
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
            enter = fadeIn(motion.fastEffectsSpec<Float>()) +
                expandHorizontally(motion.defaultSpatialSpec<IntSize>()),
            exit = fadeOut(motion.fastEffectsSpec<Float>()) +
                shrinkHorizontally(motion.defaultSpatialSpec<IntSize>())
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(5.dp))
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                platformStyle = fpsNoFontPadding
            ),
            color = fg,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun FpsTempSensorCard(
    shape: androidx.compose.ui.graphics.Shape,
    selectedSource: TempSensorSource,
    availableSources: List<TempSensorSource>,
    readings: Map<TempSensorSource, String>,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onSelect: (TempSensorSource) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = motion.fastEffectsSpec<Float>(),
        label = "fpsTempChevron"
    )
    val selectedLabel = deckLabel(selectedSource.labelId, selectedSource.labelEn)
    val selectedReading = readings[selectedSource].orEmpty()
    val summary = if (selectedSource == TempSensorSource.OFF) {
        selectedLabel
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
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = deckLabel("Sensor suhu", "Temperature sensor"),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            platformStyle = fpsNoFontPadding
                        ),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFeatureSettings = "tnum",
                            platformStyle = fpsNoFontPadding
                        ),
                        color = if (selectedSource != TempSensorSource.OFF) scheme.primary else scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = deckLabel("Pilih sensor suhu", "Choose temperature sensor"),
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer { rotationZ = chevronRotation }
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
                        .padding(start = 6.dp, end = 12.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    availableSources.forEach { source ->
                        val active = source == selectedSource
                        val reading = readings[source].orEmpty()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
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

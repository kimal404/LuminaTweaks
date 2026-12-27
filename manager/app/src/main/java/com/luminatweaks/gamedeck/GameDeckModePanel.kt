@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.luminatweaks.gamedeck

import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.compose.ui.unit.sp
import com.luminatweaks.ui.component.pressScale
import com.luminatweaks.ui.screen.FloatingFpsConfig
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private data class ModeOption(val key: String, val labelId: String, val labelEn: String, val icon: ImageVector)

private val MODE_OPTIONS = listOf(
    ModeOption("eco", "Eco", "Eco", Icons.Rounded.Eco),
    ModeOption("balanced", "Balance", "Balanced", Icons.Rounded.Tune),
    ModeOption("performance", "Performa", "Perf", Icons.Rounded.Bolt)
)

private val TEMP_NUMBER_REGEX = Regex("""\d+(?:\.\d+)?""")
private val mdNoFontPadding = PlatformTextStyle(includeFontPadding = false)

private fun resolveProfileKey(raw: String): String {
    val norm = raw.trim().lowercase(Locale.ROOT)
    return when {
        norm.contains("frame aware") || norm == "fas" -> "fas"
        norm.contains("eco") || norm.contains("save") -> "eco"
        norm.contains("perf") -> "performance"
        else -> "balanced"
    }
}

private fun resolveRefreshRateModes(state: GameDeckUiState): List<Int> =
    (state.rrModes + listOfNotNull(state.targetHz.takeIf { it >= 30 }, state.selectedRrHz))
        .filter { it >= 30 }
        .distinct()
        .sorted()

@Composable
internal fun DeckModePanel(
    state: GameDeckUiState,
    onProfileSelected: (String?) -> Unit,
    onSetAutoMode: (Boolean) -> Unit,
    onRefreshRateSelected: (Int?) -> Unit,
    onToggleChargeHold: () -> Unit,
    onFloatingHudChange: (FloatingFpsConfig) -> Unit,
    onOpenWidgetEditor: () -> Unit,
    onMusicPrevious: () -> Unit = {},
    onMusicPlayPause: () -> Unit = {},
    onMusicNext: () -> Unit = {},
    onMusicSeek: (Long) -> Unit = {},
    onOpenMusicApp: () -> Unit = {},
    onBrightnessChanged: (Int, Boolean) -> Unit = { _, _ -> },
    onVolumeChanged: (Int) -> Unit = {},
    onToggleMute: () -> Unit = {},
    onToggleScreenRecord: () -> Unit = {},
    onTogglePauseScreenRecord: () -> Unit = {},
    onToggleBenchmarkRecord: () -> Unit = {}
) {
    val haptic = LocalHapticFeedback.current
    val isCompact = state.density == GameDeckDensity.COMPACT
    val outerPad = if (isCompact) 10.dp else 14.dp
    val gap = if (isCompact) 7.dp else 10.dp
    val cardRadius = state.cornerRadiusDp.coerceIn(12, 28).dp

    val order = remember(state.widgetOrder) {
        if (state.widgetOrder.isEmpty()) DEFAULT_DASHBOARD_WIDGET_ORDER else state.widgetOrder
    }
    val rrModes = remember(state.rrModes, state.targetHz, state.selectedRrHz) {
        resolveRefreshRateModes(state)
    }
    val activeKey = remember(state.profileAutoMode, state.profile, state.profileOverride) {
        resolveProfileKey(if (state.profileAutoMode) state.profile else state.profileOverride)
    }
    val appContext = LocalContext.current
    LaunchedEffect(Unit) { DeckMusic.start(appContext) }
    val musicInfo by DeckMusic.state.collectAsState()
    val hasMusic = musicInfo.title.isNotBlank() || musicInfo.playing

    var lastBanner by remember { mutableStateOf("") }
    var lastBannerIcon by remember { mutableStateOf("check_circle") }
    if (!state.statusBanner.isNullOrBlank()) {
        lastBanner = state.statusBanner
        lastBannerIcon = state.statusBannerIcon
    }

    val motion = MaterialTheme.motionScheme

    val feedBlocks = remember(
        order,
        state.showTelemetryWidget,
        state.showProfileWidget,
        state.showRefreshRateWidget,
        state.showChargeHoldWidget,
        state.showFpsMonitorWidget,
        state.showScreenRecordWidget,
        state.showFpsLogWidget,
        state.showMusicWidget,
        state.showSlidersWidget,
        hasMusic,
        rrModes.isNotEmpty()
    ) {
        buildDeckFeedBlocks(
            order.filter { key ->
                when (key) {
                    "sliders" -> state.showSlidersWidget
                    else -> isDeckWidgetEnabled(state, key) && when (key) {
                        "telemetry", "profile", "charge_hold", "fps_monitor", "screen_record", "fps_log" -> true
                        "refresh_rate" -> rrModes.isNotEmpty()
                        "music" -> hasMusic
                        else -> false
                    }
                }
            }
        )
    }

    val renderCoreSection: @Composable (String, Boolean) -> Unit = { key, embedded ->
        when (key) {
            "telemetry" -> CoreCard(state = state, embedded = embedded)
            "profile" -> ModeTiles(
                activeKey = activeKey,
                auto = state.profileAutoMode,
                cornerRadius = cardRadius,
                compact = isCompact,
                embedded = embedded,
                onSelect = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onProfileSelected(it)
                },
                onToggleAuto = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSetAutoMode(!state.profileAutoMode)
                }
            )
            "refresh_rate" -> RefreshTile(
                modes = rrModes,
                activeHz = state.selectedRrHz ?: state.targetHz,
                cornerRadius = cardRadius,
                compact = isCompact,
                embedded = embedded,
                onSelect = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onRefreshRateSelected(it)
                }
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(outerPad),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        AnimatedVisibility(
            visible = !state.statusBanner.isNullOrBlank(),
            enter = fadeIn(animationSpec = motion.fastEffectsSpec<Float>()) +
                expandVertically(animationSpec = motion.defaultSpatialSpec<IntSize>()),
            exit = fadeOut(animationSpec = motion.fastEffectsSpec<Float>()) +
                shrinkVertically(animationSpec = motion.defaultSpatialSpec<IntSize>())
        ) {
            StatusBannerPill(
                message = lastBanner,
                iconName = lastBannerIcon
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(gap)
        ) {
            feedBlocks.forEach { block ->
                when (block) {
                    is DeckFeedBlock.Merged -> {
                        if (block.mergeGroup == "core") {
                            block.keys.forEach { key ->
                                renderCoreSection(key, false)
                            }
                        } else {
                            BentoGroup(
                                keys = block.keys,
                                state = state,
                                rrModes = rrModes,
                                cornerRadius = cardRadius,
                                compact = isCompact,
                                onRefreshRateSelected = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onRefreshRateSelected(it)
                                },
                                onToggleChargeHold = onToggleChargeHold,
                                onToggleFpsMonitor = {
                                    onFloatingHudChange(state.floatingHud.copy(enabled = !state.floatingHud.enabled))
                                },
                                onToggleScreenRecord = onToggleScreenRecord,
                                onTogglePauseScreenRecord = onTogglePauseScreenRecord,
                                onToggleBenchmarkRecord = onToggleBenchmarkRecord
                            )
                        }
                    }
                    is DeckFeedBlock.Single -> when (block.key) {
                        "telemetry", "profile", "refresh_rate" -> renderCoreSection(block.key, false)
                        "music" -> DeckMusicCard(
                            cornerRadiusDp = state.cornerRadiusDp,
                            compact = isCompact
                        )
                        "sliders" -> DeckSlidersCard(
                            brightnessPercent = state.brightnessPercent,
                            volumePercent = state.volumePercent,
                            volumeMuted = state.volumeMuted,
                            cornerRadiusDp = state.cornerRadiusDp,
                            compact = isCompact,
                            onBrightnessChanged = onBrightnessChanged,
                            onVolumeChanged = onVolumeChanged,
                            onToggleMute = onToggleMute
                        )
                        else -> BentoGroup(
                            keys = listOf(block.key),
                            state = state,
                            rrModes = rrModes,
                            cornerRadius = cardRadius,
                            compact = isCompact,
                            onRefreshRateSelected = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onRefreshRateSelected(it)
                            },
                            onToggleChargeHold = onToggleChargeHold,
                            onToggleFpsMonitor = {
                                onFloatingHudChange(state.floatingHud.copy(enabled = !state.floatingHud.enabled))
                            },
                            onToggleScreenRecord = onToggleScreenRecord,
                            onTogglePauseScreenRecord = onTogglePauseScreenRecord,
                            onToggleBenchmarkRecord = onToggleBenchmarkRecord
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                WidgetEditorButton(
                    compact = isCompact,
                    onClick = onOpenWidgetEditor
                )
            }
        }
    }
}

@Composable
private fun WidgetEditorButton(
    compact: Boolean,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val src = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .height(if (compact) 32.dp else 34.dp)
            .then(pressScale(src, 0.92f))
            .clip(CircleShape)
            .background(scheme.surfaceContainerHighest)
            .semantics { role = Role.Button }
            .clickable(interactionSource = src, indication = null, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Widgets,
            contentDescription = null,
            tint = scheme.primary,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = deckLabel("Atur widget", "Edit widgets"),
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.SemiBold,
                platformStyle = mdNoFontPadding
            ),
            color = scheme.onSurface,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun StatusBannerPill(
    message: String,
    iconName: String
) {
    val scheme = MaterialTheme.colorScheme
    val (bg, fg, icon) = when (iconName) {
        "error" -> Triple(scheme.errorContainer, scheme.onErrorContainer, Icons.Rounded.ErrorOutline)
        "info" -> Triple(scheme.secondaryContainer, scheme.onSecondaryContainer, Icons.Rounded.Info)
        else -> Triple(scheme.primaryContainer, scheme.onPrimaryContainer, Icons.Rounded.CheckCircle)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = message,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.SemiBold,
                platformStyle = mdNoFontPadding
            ),
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ConnectedSegmentRow(
    count: Int,
    selectedIndex: Int,
    activeBg: Color,
    height: Dp,
    outerCorner: Dp,
    modifier: Modifier = Modifier,
    onSelect: (Int) -> Unit,
    segment: @Composable (index: Int, selected: Boolean) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val pillRadius = height / 2
    val innerCorner = (outerCorner * (4f / 26f)).coerceIn(2.dp, 6.dp)
    val outerIdle = (outerCorner * (14f / 26f)).coerceIn(8.dp, 16.dp)

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 0 until count) {
            val selected = i == selectedIndex
            val src = remember { MutableInteractionSource() }
            val startR by animateDpAsState(
                targetValue = when {
                    selected -> pillRadius
                    i == 0 -> outerIdle
                    else -> innerCorner
                },
                animationSpec = motion.fastSpatialSpec<Dp>(),
                label = "segStartR"
            )
            val endR by animateDpAsState(
                targetValue = when {
                    selected -> pillRadius
                    i == count - 1 -> outerIdle
                    else -> innerCorner
                },
                animationSpec = motion.fastSpatialSpec<Dp>(),
                label = "segEndR"
            )
            val bg by animateColorAsState(
                targetValue = if (selected) activeBg else scheme.surfaceContainerHigh,
                animationSpec = motion.fastEffectsSpec<Color>(),
                label = "segBg"
            )
            val shape = RoundedCornerShape(
                topStart = startR,
                bottomStart = startR,
                topEnd = endR,
                bottomEnd = endR
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(height)
                    .then(pressScale(src, 0.95f))
                    .clip(shape)
                    .background(bg)
                    .semantics { role = Role.RadioButton }
                    .clickable(interactionSource = src, indication = null) { onSelect(i) }
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                segment(i, selected)
            }
        }
    }
}

private object GameSessionClock {
    private var pkg: String? = null
    private var startMs = 0L

    fun elapsed(p: String): Long {
        val now = SystemClock.elapsedRealtime()
        if (p != pkg) {
            pkg = p
            startMs = now
        }
        return now - startMs
    }
}

@Composable
private fun rememberGameElapsed(pkg: String?): Long? {
    val v by produceState<Long?>(null, pkg) {
        if (pkg == null) {
            value = null
            return@produceState
        }
        while (true) {
            value = GameSessionClock.elapsed(pkg)
            delay(1000)
        }
    }
    return v
}

@Composable
private fun rememberPowerWattLabel(): String {
    val context = LocalContext.current
    val label by produceState("--") {
        val bm = context.getSystemService(BatteryManager::class.java)
        var detectedMicroAmp: Boolean? = null

        while (true) {
            value = withContext(Dispatchers.IO) {
                try {
                    val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                    val rawVolt = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1) ?: -1
                    val volts = when {
                        rawVolt <= 0 -> 0f
                        rawVolt > 100_000 -> rawVolt / 1_000_000f
                        rawVolt > 100 -> rawVolt / 1_000f
                        else -> rawVolt.toFloat()
                    }
                    val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
                    val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING
                    val isDischarging = status == BatteryManager.BATTERY_STATUS_DISCHARGING

                    val rawNow = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: Int.MIN_VALUE
                    val rawCurrent = if (rawNow != Int.MIN_VALUE) {
                        rawNow
                    } else {
                        bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE) ?: Int.MIN_VALUE
                    }

                    if (volts <= 0f || rawCurrent == Int.MIN_VALUE) {
                        "--"
                    } else {
                        val absRaw = abs(rawCurrent.toFloat())
                        if (absRaw >= 50_000f) {
                            detectedMicroAmp = true
                        } else if (!isCharging && absRaw in 50f..20_000f && detectedMicroAmp == null) {
                            detectedMicroAmp = false
                        }
                        val amps = if (detectedMicroAmp != false) absRaw / 1_000_000f else absRaw / 1_000f
                        val watts = volts * amps
                        when {
                            watts < 0.05f -> "0.0 W"
                            isCharging -> String.format(Locale.US, "+%.1f W", watts)
                            isDischarging -> String.format(Locale.US, "-%.1f W", watts)
                            else -> String.format(Locale.US, "%.1f W", watts)
                        }
                    }
                } catch (_: Exception) {
                    "--"
                }
            }
            delay(1500)
        }
    }
    return label
}

private fun formatElapsed(ms: Long): String {
    val t = ms / 1000
    val h = t / 3600
    val m = (t % 3600) / 60
    val sec = t % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, sec)
    else String.format(Locale.US, "%02d:%02d", m, sec)
}

@Composable
private fun CoreCard(state: GameDeckUiState, preview: Boolean = false, embedded: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val haptic = LocalHapticFeedback.current
    val isCompact = state.density == GameDeckDensity.COMPACT
    val cardRadius = state.cornerRadiusDp.coerceIn(12, 28).dp
    val pad = if (isCompact) 10.dp else 14.dp

    val cpu by animateFloatAsState(
        targetValue = (state.cpuPercent.coerceIn(0, 100)) / 100f,
        animationSpec = motion.defaultSpatialSpec<Float>(),
        label = "coreCpu"
    )
    val gpu by animateFloatAsState(
        targetValue = (state.gpuPercent.coerceIn(0, 100)) / 100f,
        animationSpec = motion.defaultSpatialSpec<Float>(),
        label = "coreGpu"
    )
    val cpuColor = scheme.primary
    val gpuColor = scheme.tertiary
    val track = scheme.onSurface.copy(alpha = 0.10f)

    var showGraph by remember { mutableStateOf(false) }
    val fpsHistory = remember { mutableStateListOf<Int>() }
    val latestFps by rememberUpdatedState(state.fps)
    LaunchedEffect(preview) {
        if (preview) return@LaunchedEffect
        while (true) {
            if (latestFps > 0) {
                fpsHistory.add(latestFps)
                if (fpsHistory.size > 30) fpsHistory.removeAt(0)
            }
            delay(1000L)
        }
    }

    val isHot = remember(state.tempLabel) {
        val c = TEMP_NUMBER_REGEX.find(state.tempLabel)?.value?.toFloatOrNull()
        c != null && c >= 43f
    }
    val elapsed = rememberGameElapsed(state.gamePackage)
    val powerWatt = rememberPowerWattLabel()
    val toggleGraph: () -> Unit = {
        if (!preview) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            showGraph = !showGraph
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = if (embedded) RoundedCornerShape(0.dp) else RoundedCornerShape(cardRadius),
        color = if (embedded) Color.Transparent else scheme.surfaceContainer
    ) {
        when (state.telemetryStyle) {
            GameDeckTelemetryStyle.BAR -> CoreBarContent(
                state = state,
                cpu = cpu,
                gpu = gpu,
                cpuColor = cpuColor,
                gpuColor = gpuColor,
                track = track,
                isHot = isHot,
                powerWatt = powerWatt,
                elapsed = elapsed,
                showGraph = showGraph,
                fpsHistory = fpsHistory,
                pad = pad,
                preview = preview,
                onToggleGraph = toggleGraph
            )
            GameDeckTelemetryStyle.GAUGE -> CoreGaugeContent(
                state = state,
                cpu = cpu,
                gpu = gpu,
                cpuColor = cpuColor,
                gpuColor = gpuColor,
                track = track,
                isHot = isHot,
                powerWatt = powerWatt,
                elapsed = elapsed,
                showGraph = showGraph,
                fpsHistory = fpsHistory,
                pad = pad,
                compact = isCompact,
                preview = preview,
                onToggleGraph = toggleGraph
            )
            GameDeckTelemetryStyle.RING -> CoreRingContent(
                state = state,
                cpu = cpu,
                gpu = gpu,
                cpuColor = cpuColor,
                gpuColor = gpuColor,
                track = track,
                isHot = isHot,
                powerWatt = powerWatt,
                elapsed = elapsed,
                showGraph = showGraph,
                fpsHistory = fpsHistory,
                pad = pad,
                compact = isCompact,
                preview = preview,
                onToggleGraph = toggleGraph
            )
        }
    }
}

@Composable
private fun CoreRingContent(
    state: GameDeckUiState,
    cpu: Float,
    gpu: Float,
    cpuColor: Color,
    gpuColor: Color,
    track: Color,
    isHot: Boolean,
    powerWatt: String,
    elapsed: Long?,
    showGraph: Boolean,
    fpsHistory: List<Int>,
    pad: Dp,
    compact: Boolean,
    preview: Boolean,
    onToggleGraph: () -> Unit
) {
    val motion = MaterialTheme.motionScheme
    val ringSrc = remember { MutableInteractionSource() }
    val dialSize = if (compact) 94.dp else 106.dp

    Row(
        modifier = Modifier.padding(pad),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(dialSize)
                .clip(RoundedCornerShape(18.dp))
                .then(
                    if (!preview) {
                        Modifier
                            .then(pressScale(ringSrc, 0.94f))
                            .semantics { role = Role.Button }
                            .clickable(interactionSource = ringSrc, indication = null, onClick = onToggleGraph)
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Crossfade(
                targetState = showGraph,
                animationSpec = motion.fastEffectsSpec<Float>(),
                label = "coreRingMode"
            ) { graphMode ->
                if (!graphMode) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val stroke = 8.dp.toPx()
                            val gap = 4.dp.toPx()
                            fun ring(inset: Float, frac: Float, color: Color) {
                                val r = size.minDimension / 2f - inset - stroke / 2f
                                val tl = Offset(size.width / 2f - r, size.height / 2f - r)
                                val sz = Size(r * 2f, r * 2f)
                                drawArc(
                                    color = track,
                                    startAngle = 135f,
                                    sweepAngle = 270f,
                                    useCenter = false,
                                    topLeft = tl,
                                    size = sz,
                                    style = Stroke(stroke, cap = StrokeCap.Round)
                                )
                                if (frac > 0.005f) {
                                    drawArc(
                                        color = color,
                                        startAngle = 135f,
                                        sweepAngle = 270f * frac,
                                        useCenter = false,
                                        topLeft = tl,
                                        size = sz,
                                        style = Stroke(stroke, cap = StrokeCap.Round)
                                    )
                                }
                            }
                            ring(0f, cpu, cpuColor)
                            ring(stroke + gap, gpu, gpuColor)
                        }
                        FpsCenterReadout(state.fps, state.frametimeMs)
                    }
                } else {
                    FpsSparklineBox(fpsHistory, state.fps, state.targetHz)
                }
            }
        }

        CoreStatsSideColumn(
            state = state,
            cpuColor = cpuColor,
            gpuColor = gpuColor,
            isHot = isHot,
            powerWatt = powerWatt,
            elapsed = elapsed,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun CoreGaugeContent(
    state: GameDeckUiState,
    cpu: Float,
    gpu: Float,
    cpuColor: Color,
    gpuColor: Color,
    track: Color,
    isHot: Boolean,
    powerWatt: String,
    elapsed: Long?,
    showGraph: Boolean,
    fpsHistory: List<Int>,
    pad: Dp,
    compact: Boolean,
    preview: Boolean,
    onToggleGraph: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val gaugeSrc = remember { MutableInteractionSource() }
    val dialSize = if (compact) 94.dp else 106.dp
    val maxHz = maxOf(state.targetHz, 60).toFloat()
    val fpsFrac by animateFloatAsState(
        targetValue = if (state.fps > 0) (state.fps / maxHz).coerceIn(0f, 1f) else cpu,
        animationSpec = motion.defaultSpatialSpec<Float>(),
        label = "speedoFrac"
    )
    val tickColor = scheme.onSurfaceVariant.copy(alpha = 0.35f)
    val activeColor = if (state.fps > 0) scheme.primary else scheme.secondary

    Row(
        modifier = Modifier.padding(pad),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(dialSize)
                .clip(RoundedCornerShape(18.dp))
                .then(
                    if (!preview) {
                        Modifier
                            .then(pressScale(gaugeSrc, 0.94f))
                            .semantics { role = Role.Button }
                            .clickable(interactionSource = gaugeSrc, indication = null, onClick = onToggleGraph)
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Crossfade(
                targetState = showGraph,
                animationSpec = motion.fastEffectsSpec<Float>(),
                label = "coreGaugeMode"
            ) { graphMode ->
                if (!graphMode) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val stroke = 7.dp.toPx()
                            val r = size.minDimension / 2f - stroke
                            val cx = size.width / 2f
                            val cy = size.height / 2f + 4.dp.toPx()
                            val tl = Offset(cx - r, cy - r)
                            val sz = Size(r * 2f, r * 2f)
                            val startDeg = 165f
                            val sweepDeg = 210f

                            drawArc(
                                color = track,
                                startAngle = startDeg,
                                sweepAngle = sweepDeg,
                                useCenter = false,
                                topLeft = tl,
                                size = sz,
                                style = Stroke(stroke, cap = StrokeCap.Round)
                            )
                            if (fpsFrac > 0.005f) {
                                drawArc(
                                    color = activeColor,
                                    startAngle = startDeg,
                                    sweepAngle = sweepDeg * fpsFrac,
                                    useCenter = false,
                                    topLeft = tl,
                                    size = sz,
                                    style = Stroke(stroke, cap = StrokeCap.Round)
                                )
                            }
                            for (step in 0..6) {
                                val deg = startDeg + (sweepDeg / 6f) * step
                                val rad = deg * PI.toFloat() / 180f
                                val inner = r - stroke * 0.9f
                                val outer = r - stroke * 1.45f
                                drawLine(
                                    color = tickColor,
                                    start = Offset(cx + cos(rad) * inner, cy + sin(rad) * inner),
                                    end = Offset(cx + cos(rad) * outer, cy + sin(rad) * outer),
                                    strokeWidth = 1.6.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                            }
                            val needleRad = (startDeg + sweepDeg * fpsFrac) * PI.toFloat() / 180f
                            val tipX = cx + cos(needleRad) * r
                            val tipY = cy + sin(needleRad) * r
                            drawCircle(
                                color = scheme.onPrimary,
                                radius = 4.5.dp.toPx(),
                                center = Offset(tipX, tipY)
                            )
                            drawCircle(
                                color = activeColor,
                                radius = 3.dp.toPx(),
                                center = Offset(tipX, tipY)
                            )
                        }
                        Box(modifier = Modifier.padding(top = 6.dp)) {
                            FpsCenterReadout(state.fps, state.frametimeMs)
                        }
                    }
                } else {
                    FpsSparklineBox(fpsHistory, state.fps, state.targetHz)
                }
            }
        }

        CoreStatsSideColumn(
            state = state,
            cpuColor = cpuColor,
            gpuColor = gpuColor,
            isHot = isHot,
            powerWatt = powerWatt,
            elapsed = elapsed,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun CoreBarContent(
    state: GameDeckUiState,
    cpu: Float,
    gpu: Float,
    cpuColor: Color,
    gpuColor: Color,
    track: Color,
    isHot: Boolean,
    powerWatt: String,
    elapsed: Long?,
    showGraph: Boolean,
    fpsHistory: List<Int>,
    pad: Dp,
    preview: Boolean,
    onToggleGraph: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val fpsSrc = remember { MutableInteractionSource() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(pad),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Crossfade(
            targetState = showGraph,
            animationSpec = motion.fastEffectsSpec<Float>(),
            label = "coreBarMode"
        ) { graphMode ->
            if (!graphMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .width(74.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(scheme.surfaceContainerHigh)
                            .then(
                                if (!preview) {
                                    Modifier
                                        .then(pressScale(fpsSrc, 0.94f))
                                        .semantics { role = Role.Button }
                                        .clickable(interactionSource = fpsSrc, indication = null, onClick = onToggleGraph)
                                } else {
                                    Modifier
                                }
                            )
                            .padding(vertical = 8.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        FpsCenterReadout(state.fps, state.frametimeMs)
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HorizontalMetricBar("CPU", state.cpuPercent, cpu, cpuColor, track)
                        HorizontalMetricBar("GPU", state.gpuPercent, gpu, gpuColor, track)
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(68.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .semantics { role = Role.Button }
                        .clickable(enabled = !preview, onClick = onToggleGraph)
                ) {
                    FpsSparklineBox(fpsHistory, state.fps, state.targetHz)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (state.tempLabel.isNotBlank()) {
                StatChip(Icons.Rounded.Thermostat, state.tempLabel, Modifier.weight(1f), alert = isHot)
            }
            StatChip(
                if (state.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                "${state.batteryPercent}%",
                Modifier.weight(1f)
            )
            StatChip(Icons.Rounded.Bolt, powerWatt, Modifier.weight(1f))
            if (elapsed != null) {
                StatChip(Icons.Rounded.Schedule, formatElapsed(elapsed), Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun HorizontalMetricBar(
    label: String,
    percent: Int,
    fraction: Float,
    color: Color,
    track: Color
) {
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    platformStyle = mdNoFontPadding
                ),
                color = scheme.onSurfaceVariant
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = "${percent.coerceIn(0, 100)}%",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum",
                    platformStyle = mdNoFontPadding
                ),
                color = scheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
        ) {
            val r = size.height / 2f
            drawRoundRect(
                color = track,
                size = size,
                cornerRadius = CornerRadius(r, r)
            )
            val fillW = (size.width * fraction.coerceIn(0f, 1f)).coerceAtLeast(if (fraction > 0.01f) size.height else 0f)
            if (fillW > 0f) {
                drawRoundRect(
                    color = color,
                    size = Size(fillW, size.height),
                    cornerRadius = CornerRadius(r, r)
                )
            }
        }
    }
}

@Composable
private fun FpsCenterReadout(fps: Int, frametimeMs: Float) {
    val scheme = MaterialTheme.colorScheme
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = if (fps > 0) "$fps" else "--",
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.5).sp,
                fontFeatureSettings = "tnum",
                platformStyle = mdNoFontPadding
            ),
            color = scheme.onSurface,
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = "FPS",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 8.5.sp,
                letterSpacing = 0.8.sp,
                platformStyle = mdNoFontPadding
            ),
            color = scheme.onSurfaceVariant
        )
        if (frametimeMs > 0f) {
            Text(
                text = String.format(Locale.US, "%.1f ms", frametimeMs),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 8.sp,
                    fontFeatureSettings = "tnum",
                    platformStyle = mdNoFontPadding
                ),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun CoreStatsSideColumn(
    state: GameDeckUiState,
    cpuColor: Color,
    gpuColor: Color,
    isHot: Boolean,
    powerWatt: String,
    elapsed: Long?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            LegendRow("CPU", state.cpuPercent, cpuColor)
            LegendRow("GPU", state.gpuPercent, gpuColor)
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (state.tempLabel.isNotBlank()) {
                    StatChip(
                        icon = Icons.Rounded.Thermostat,
                        value = state.tempLabel,
                        alert = isHot,
                        modifier = Modifier.weight(1f)
                    )
                }
                StatChip(
                    icon = if (state.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                    value = "${state.batteryPercent}%",
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                StatChip(
                    icon = Icons.Rounded.Bolt,
                    value = powerWatt,
                    modifier = Modifier.weight(1f)
                )
                if (elapsed != null) {
                    StatChip(
                        icon = Icons.Rounded.Schedule,
                        value = formatElapsed(elapsed),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun FpsSparklineBox(
    samples: List<Int>,
    currentFps: Int,
    targetHz: Int
) {
    val scheme = MaterialTheme.colorScheme
    val lineColor = scheme.primary
    val fillStart = scheme.primary.copy(alpha = 0.28f)
    val guideColor = scheme.outlineVariant.copy(alpha = 0.35f)
    val maxScale = maxOf(targetHz, 60, samples.maxOrNull() ?: 60).toFloat()
    val minFps = samples.minOrNull()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.surfaceContainerHigh)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (currentFps > 0) "$currentFps" else "--",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum",
                    platformStyle = mdNoFontPadding
                ),
                color = scheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = if (minFps != null) "min $minFps" else "FPS",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 8.5.sp,
                    fontFeatureSettings = "tnum",
                    platformStyle = mdNoFontPadding
                ),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(vertical = 3.dp)
        ) {
            val w = size.width
            val h = size.height
            drawLine(
                color = guideColor,
                start = Offset(0f, h * 0.5f),
                end = Offset(w, h * 0.5f),
                strokeWidth = 1.dp.toPx()
            )
            if (samples.isEmpty()) return@Canvas
            val stroke = 2.dp.toPx()
            if (samples.size == 1) {
                val y = h - (samples[0].coerceIn(0, maxScale.toInt()) / maxScale) * h
                drawCircle(color = lineColor, radius = 2.5.dp.toPx(), center = Offset(w, y))
                return@Canvas
            }
            val stepX = w / (samples.size - 1).coerceAtLeast(1)
            val linePath = Path()
            val fillPath = Path()
            samples.forEachIndexed { idx, fps ->
                val x = idx * stepX
                val y = h - (fps.coerceIn(0, maxScale.toInt()) / maxScale) * h
                if (idx == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, h)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            fillPath.lineTo(w, h)
            fillPath.close()
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(listOf(fillStart, Color.Transparent))
            )
            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        Text(
            text = "30s · tap",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Medium,
                fontSize = 8.sp,
                platformStyle = mdNoFontPadding
            ),
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun LegendRow(label: String, percent: Int, color: Color) {
    val scheme = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
                platformStyle = mdNoFontPadding
            ),
            color = scheme.onSurfaceVariant
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = "${percent.coerceIn(0, 100)}%",
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.ExtraBold,
                fontFeatureSettings = "tnum",
                platformStyle = mdNoFontPadding
            ),
            color = scheme.onSurface,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun StatChip(
    icon: ImageVector,
    value: String,
    modifier: Modifier = Modifier,
    alert: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val bg by animateColorAsState(
        targetValue = if (alert) scheme.errorContainer else scheme.surfaceContainerHighest,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "statChipBg"
    )
    val iconFg by animateColorAsState(
        targetValue = if (alert) scheme.onErrorContainer else scheme.onSurfaceVariant,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "statChipIconFg"
    )
    val textFg by animateColorAsState(
        targetValue = if (alert) scheme.onErrorContainer else scheme.onSurface,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "statChipTextFg"
    )

    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(bg)
            .padding(horizontal = 5.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(icon, contentDescription = null, tint = iconFg, modifier = Modifier.size(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
                platformStyle = mdNoFontPadding
            ),
            color = textFg,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip
        )
    }
}

@Composable
private fun ModeTiles(
    activeKey: String,
    auto: Boolean,
    cornerRadius: Dp = 24.dp,
    compact: Boolean = true,
    embedded: Boolean = false,
    onSelect: (String) -> Unit,
    onToggleAuto: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val pad = if (compact) 10.dp else 12.dp
    val btnH = if (compact) 38.dp else 42.dp

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = if (embedded) RoundedCornerShape(0.dp) else RoundedCornerShape(cornerRadius),
        color = if (embedded) Color.Transparent else scheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(pad),
            verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = deckLabel("Performa", "Performance"),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        platformStyle = mdNoFontPadding
                    ),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.weight(1f))
                AutoChip(enabled = auto, onClick = onToggleAuto)
            }

            if (activeKey == "fas") {
                Surface(
                    shape = CircleShape,
                    color = scheme.primaryContainer
                ) {
                    Text(
                        text = "Frame Aware Scheduling",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            platformStyle = mdNoFontPadding
                        ),
                        color = scheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            ConnectedSegmentRow(
                count = MODE_OPTIONS.size,
                selectedIndex = MODE_OPTIONS.indexOfFirst { it.key == activeKey },
                activeBg = if (auto) scheme.secondaryContainer else scheme.primary,
                height = btnH,
                outerCorner = cornerRadius,
                onSelect = { onSelect(MODE_OPTIONS[it].key) }
            ) { i, selected ->
                val opt = MODE_OPTIONS[i]
                val fg by animateColorAsState(
                    targetValue = when {
                        selected && auto -> scheme.onSecondaryContainer
                        selected -> scheme.onPrimary
                        else -> scheme.onSurfaceVariant
                    },
                    animationSpec = motion.fastEffectsSpec<Color>(),
                    label = "segFg"
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = opt.icon,
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = deckLabel(opt.labelId, opt.labelEn),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                            platformStyle = mdNoFontPadding
                        ),
                        color = fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun AutoChip(enabled: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val src = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = if (enabled) scheme.primaryContainer else scheme.surfaceContainerHigh,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "autoBg"
    )
    val fg by animateColorAsState(
        targetValue = if (enabled) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "autoFg"
    )
    Row(
        modifier = Modifier
            .height(26.dp)
            .then(pressScale(src, 0.92f))
            .clip(CircleShape)
            .background(bg)
            .semantics { role = Role.Switch }
            .clickable(interactionSource = src, indication = null, onClick = onClick)
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = fg, modifier = Modifier.size(13.dp))
        Text(
            text = "Auto",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                platformStyle = mdNoFontPadding
            ),
            color = fg,
            maxLines = 1,
            softWrap = false
        )
    }
}

private object BenchmarkSessionClock {
    private var startMs = -1L

    fun elapsedSec(recording: Boolean): Int {
        if (!recording) {
            startMs = -1L
            return 0
        }
        val now = SystemClock.elapsedRealtime()
        if (startMs < 0L) {
            startMs = now
        }
        return ((now - startMs) / 1000L).toInt().coerceAtLeast(0)
    }
}

@Composable
private fun rememberBenchmarkElapsedSec(recording: Boolean): Int {
    val sec by produceState(initialValue = BenchmarkSessionClock.elapsedSec(recording), key1 = recording) {
        if (!recording) {
            BenchmarkSessionClock.elapsedSec(false)
            value = 0
            return@produceState
        }
        while (true) {
            value = BenchmarkSessionClock.elapsedSec(true)
            delay(1000L)
        }
    }
    return sec
}

@Composable
private fun BentoGroup(
    keys: List<String>,
    state: GameDeckUiState,
    rrModes: List<Int>,
    cornerRadius: Dp,
    compact: Boolean,
    onRefreshRateSelected: (Int?) -> Unit,
    onToggleChargeHold: () -> Unit,
    onToggleFpsMonitor: () -> Unit,
    onToggleScreenRecord: () -> Unit,
    onTogglePauseScreenRecord: () -> Unit,
    onToggleBenchmarkRecord: () -> Unit
) {
    val cardShape = RoundedCornerShape(cornerRadius)
    Column(verticalArrangement = Arrangement.spacedBy(if (compact) 7.dp else 10.dp)) {
        keys.forEach { key ->
            when (key) {
                "refresh_rate" -> RefreshTile(
                    modes = rrModes,
                    activeHz = state.selectedRrHz ?: state.targetHz,
                    cornerRadius = cornerRadius,
                    compact = compact,
                    onSelect = onRefreshRateSelected
                )
                "charge_hold" -> ToggleTile(
                    icon = Icons.Rounded.BatteryChargingFull,
                    title = "ChargeHold",
                    description = deckLabel("Tahan pengisian daya saat bermain", "Hold charging while gaming"),
                    checked = state.chargeHoldEnabled,
                    shape = cardShape,
                    compact = compact,
                    onClick = onToggleChargeHold
                )
                "fps_monitor" -> ToggleTile(
                    icon = Icons.Rounded.Insights,
                    title = "FPS Monitor",
                    description = deckLabel("Tampilkan overlay FPS di layar", "Show live FPS overlay on screen"),
                    checked = state.floatingHud.enabled,
                    shape = cardShape,
                    compact = compact,
                    onClick = onToggleFpsMonitor
                )
                "screen_record" -> ScreenRecordCard(
                    config = state.screenRecordConfig,
                    isRecording = state.isScreenRecording,
                    isPaused = state.isScreenRecordPaused,
                    isSaving = state.isScreenRecordSaving,
                    elapsedSec = state.screenRecordElapsedSec,
                    shape = cardShape,
                    compact = compact,
                    onToggleRecord = onToggleScreenRecord,
                    onTogglePause = onTogglePauseScreenRecord
                )
                "fps_log" -> RecordFpsCard(
                    isRecording = state.isBenchmarkRecording,
                    currentFps = state.fps,
                    shape = cardShape,
                    compact = compact,
                    onToggleRecord = onToggleBenchmarkRecord
                )
            }
        }
    }
}

@Composable
private fun PulsingRecDot(
    color: Color,
    sizeDp: Dp
) {
    val pulse by rememberInfiniteTransition(label = "cardRecPulse").animateFloat(
        initialValue = 1f,
        targetValue = 0.30f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "cardRecPulseAlpha"
    )
    Canvas(modifier = Modifier.size(sizeDp)) {
        drawCircle(color = color.copy(alpha = pulse))
    }
}

@Composable
private fun RecordActionPill(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val src = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .height(34.dp)
            .then(pressScale(src, 0.93f, enabled))
            .clip(CircleShape)
            .background(containerColor)
            .semantics { role = Role.Button }
            .clickable(
                enabled = enabled,
                interactionSource = src,
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            )
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
                platformStyle = mdNoFontPadding
            ),
            color = contentColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun ScreenRecordCard(
    config: ScreenRecordConfig,
    isRecording: Boolean,
    isPaused: Boolean,
    isSaving: Boolean,
    elapsedSec: Int,
    shape: Shape,
    compact: Boolean,
    onToggleRecord: () -> Unit,
    onTogglePause: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val haptic = LocalHapticFeedback.current
    val live = isRecording && !isPaused
    val paused = isRecording && isPaused
    val minHeight = if (compact) 62.dp else 68.dp

    val targetBg = when {
        isSaving -> scheme.secondaryContainer
        paused -> scheme.tertiaryContainer
        live -> scheme.errorContainer
        else -> scheme.surfaceContainer
    }
    val targetFg = when {
        isSaving -> scheme.onSecondaryContainer
        paused -> scheme.onTertiaryContainer
        live -> scheme.onErrorContainer
        else -> scheme.onSurface
    }
    val targetBadgeBg = when {
        isSaving -> scheme.secondary
        paused -> scheme.tertiary
        live -> scheme.error
        else -> scheme.surfaceContainerHighest
    }
    val targetBadgeFg = when {
        isSaving -> scheme.onSecondary
        paused -> scheme.onTertiary
        live -> scheme.onError
        else -> scheme.primary
    }

    val bg by animateColorAsState(targetBg, motion.fastEffectsSpec<Color>(), label = "srCardBg")
    val fg by animateColorAsState(targetFg, motion.fastEffectsSpec<Color>(), label = "srCardFg")
    val badgeBg by animateColorAsState(targetBadgeBg, motion.fastEffectsSpec<Color>(), label = "srBadgeBg")
    val badgeFg by animateColorAsState(targetBadgeFg, motion.fastEffectsSpec<Color>(), label = "srBadgeFg")

    val subtitle = when {
        isSaving -> deckLabel("Menyimpan video...", "Saving video...")
        paused -> "${deckLabel("Dijeda", "Paused")} · ${formatRecordDuration(elapsedSec)}"
        live -> formatRecordDuration(elapsedSec)
        else -> "${config.quality.localizedLabel()} · ${config.fps} FPS"
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = motion.fastSpatialSpec<IntSize>()),
        shape = shape,
        color = bg
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = minHeight)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 36.dp else 40.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                when {
                    isSaving -> CircularProgressIndicator(
                        color = badgeFg,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    live -> PulsingRecDot(color = badgeFg, sizeDp = 12.dp)
                    paused -> Icon(
                        imageVector = Icons.Rounded.Pause,
                        contentDescription = null,
                        tint = badgeFg,
                        modifier = Modifier.size(18.dp)
                    )
                    else -> Icon(
                        imageVector = Icons.Rounded.Videocam,
                        contentDescription = null,
                        tint = badgeFg,
                        modifier = Modifier.size(if (compact) 18.dp else 20.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = deckLabel("Rekam layar", "Screen record"),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        platformStyle = mdNoFontPadding
                    ),
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFeatureSettings = "tnum",
                        platformStyle = mdNoFontPadding
                    ),
                    color = if (isRecording || isSaving) fg.copy(alpha = 0.80f) else scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            when {
                isSaving -> Surface(
                    shape = CircleShape,
                    color = scheme.secondary.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = deckLabel("Simpan...", "Saving..."),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            platformStyle = mdNoFontPadding
                        ),
                        color = scheme.onSecondaryContainer,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
                isRecording -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val pauseSrc = remember { MutableInteractionSource() }
                    val pauseBg = if (paused) {
                        scheme.tertiary.copy(alpha = 0.22f)
                    } else {
                        scheme.error.copy(alpha = 0.16f)
                    }
                    val pauseFg = if (paused) scheme.onTertiaryContainer else scheme.onErrorContainer
                    val pauseDesc = if (paused) {
                        deckLabel("Lanjutkan rekaman", "Resume recording")
                    } else {
                        deckLabel("Jeda rekaman", "Pause recording")
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .then(pressScale(pauseSrc, 0.90f))
                            .clip(CircleShape)
                            .background(pauseBg)
                            .semantics {
                                role = Role.Button
                                contentDescription = pauseDesc
                            }
                            .clickable(
                                interactionSource = pauseSrc,
                                indication = null,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onTogglePause()
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = null,
                            tint = pauseFg,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    RecordActionPill(
                        label = "Stop",
                        icon = Icons.Rounded.Stop,
                        containerColor = scheme.error,
                        contentColor = scheme.onError,
                        onClick = onToggleRecord
                    )
                }
                else -> RecordActionPill(
                    label = deckLabel("Rekam", "Record"),
                    icon = Icons.Rounded.FiberManualRecord,
                    containerColor = scheme.primary,
                    contentColor = scheme.onPrimary,
                    onClick = onToggleRecord
                )
            }
        }
    }
}

@Composable
private fun RecordFpsCard(
    isRecording: Boolean,
    currentFps: Int,
    shape: Shape,
    compact: Boolean,
    onToggleRecord: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val elapsedSec = rememberBenchmarkElapsedSec(isRecording)
    val minHeight = if (compact) 62.dp else 68.dp

    val bg by animateColorAsState(
        targetValue = if (isRecording) scheme.errorContainer else scheme.surfaceContainer,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "fpsRecBg"
    )
    val fg by animateColorAsState(
        targetValue = if (isRecording) scheme.onErrorContainer else scheme.onSurface,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "fpsRecFg"
    )
    val badgeBg by animateColorAsState(
        targetValue = if (isRecording) scheme.error else scheme.surfaceContainerHighest,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "fpsRecBadgeBg"
    )
    val badgeFg by animateColorAsState(
        targetValue = if (isRecording) scheme.onError else scheme.primary,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "fpsRecBadgeFg"
    )

    val subtitle = when {
        isRecording && currentFps > 0 -> "${formatRecordDuration(elapsedSec)} · $currentFps FPS"
        isRecording -> formatRecordDuration(elapsedSec)
        else -> deckLabel("Catat performa FPS saat bermain", "Record FPS data while gaming")
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = motion.fastSpatialSpec<IntSize>()),
        shape = shape,
        color = bg
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = minHeight)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 36.dp else 40.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                val iconAlpha = if (isRecording) {
                    val pulse by rememberInfiniteTransition(label = "fpsIconPulse").animateFloat(
                        initialValue = 1f,
                        targetValue = 0.45f,
                        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
                        label = "fpsIconPulseAlpha"
                    )
                    pulse
                } else {
                    1f
                }
                Icon(
                    imageVector = Icons.Rounded.Analytics,
                    contentDescription = null,
                    tint = badgeFg.copy(alpha = iconAlpha),
                    modifier = Modifier.size(if (compact) 18.dp else 20.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = deckLabel("Rekam FPS", "Record FPS"),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        platformStyle = mdNoFontPadding
                    ),
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFeatureSettings = "tnum",
                        platformStyle = mdNoFontPadding
                    ),
                    color = if (isRecording) fg.copy(alpha = 0.80f) else scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isRecording) {
                RecordActionPill(
                    label = "Stop",
                    icon = Icons.Rounded.Stop,
                    containerColor = scheme.error,
                    contentColor = scheme.onError,
                    onClick = onToggleRecord
                )
            } else {
                RecordActionPill(
                    label = deckLabel("Mulai", "Start"),
                    icon = Icons.Rounded.PlayArrow,
                    containerColor = scheme.primaryContainer,
                    contentColor = scheme.onPrimaryContainer,
                    onClick = onToggleRecord
                )
            }
        }
    }
}

@Composable
private fun ToggleTile(
    icon: ImageVector,
    title: String,
    description: String,
    checked: Boolean,
    shape: Shape = RoundedCornerShape(24.dp),
    compact: Boolean = true,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val haptic = LocalHapticFeedback.current
    val src = remember { MutableInteractionSource() }
    val minHeight = if (compact) 62.dp else 68.dp

    val bg by animateColorAsState(
        targetValue = if (checked) scheme.primaryContainer else scheme.surfaceContainer,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "toggleBg"
    )
    val fg by animateColorAsState(
        targetValue = if (checked) scheme.onPrimaryContainer else scheme.onSurface,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "toggleFg"
    )
    val badgeBg by animateColorAsState(
        targetValue = if (checked) scheme.primary else scheme.surfaceContainerHighest,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "toggleBadgeBg"
    )
    val badgeFg by animateColorAsState(
        targetValue = if (checked) scheme.onPrimary else scheme.onSurfaceVariant,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "toggleBadgeFg"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(pressScale(src, 0.98f, enabled)),
        shape = shape,
        color = bg
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = minHeight)
                .semantics {
                    role = Role.Switch
                    toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
                    contentDescription = title
                }
                .clickable(
                    interactionSource = src,
                    indication = null,
                    enabled = enabled,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClick()
                    }
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 36.dp else 40.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = badgeFg,
                    modifier = Modifier.size(if (compact) 18.dp else 20.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        platformStyle = mdNoFontPadding
                    ),
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall.copy(
                        platformStyle = mdNoFontPadding
                    ),
                    color = if (checked) fg.copy(alpha = 0.80f) else scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun RefreshTile(
    modes: List<Int>,
    activeHz: Int,
    cornerRadius: Dp = 24.dp,
    compact: Boolean = true,
    embedded: Boolean = false,
    onSelect: (Int?) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val pad = if (compact) 10.dp else 12.dp
    val btnH = if (compact) 36.dp else 40.dp
    val showUnit = modes.size <= 3

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = if (embedded) RoundedCornerShape(0.dp) else RoundedCornerShape(cornerRadius),
        color = if (embedded) Color.Transparent else scheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(pad),
            verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Refresh rate",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        platformStyle = mdNoFontPadding
                    ),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.weight(1f))
                Surface(
                    shape = CircleShape,
                    color = scheme.primaryContainer
                ) {
                    Text(
                        text = "$activeHz Hz",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                            platformStyle = mdNoFontPadding
                        ),
                        color = scheme.onPrimaryContainer,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }

            ConnectedSegmentRow(
                count = modes.size,
                selectedIndex = modes.indexOf(activeHz),
                activeBg = scheme.primary,
                height = btnH,
                outerCorner = cornerRadius,
                onSelect = { onSelect(modes[it]) }
            ) { i, selected ->
                val fg by animateColorAsState(
                    targetValue = if (selected) scheme.onPrimary else scheme.onSurfaceVariant,
                    animationSpec = motion.fastEffectsSpec<Color>(),
                    label = "hzFg"
                )
                Text(
                    text = if (showUnit) "${modes[i]} Hz" else "${modes[i]}",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                        platformStyle = mdNoFontPadding
                    ),
                    color = fg,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun PreviewShield(content: @Composable () -> Unit) {
    Box {
        content()
        Box(Modifier.matchParentSize().pointerInput(Unit) {})
    }
}

@Composable
internal fun DeckCorePreview(state: GameDeckUiState) {
    PreviewShield { CoreCard(state, preview = true) }
}

@Composable
internal fun DeckProfilePreview(state: GameDeckUiState) {
    val key = resolveProfileKey(if (state.profileAutoMode) state.profile else state.profileOverride)
    PreviewShield {
        ModeTiles(
            activeKey = key,
            auto = state.profileAutoMode,
            cornerRadius = state.cornerRadiusDp.coerceIn(12, 28).dp,
            compact = state.density == GameDeckDensity.COMPACT,
            onSelect = {},
            onToggleAuto = {}
        )
    }
}

@Composable
internal fun DeckRefreshPreview(state: GameDeckUiState) {
    val modes = resolveRefreshRateModes(state)
    if (modes.isEmpty()) return
    PreviewShield {
        RefreshTile(
            modes = modes,
            activeHz = state.selectedRrHz ?: state.targetHz,
            cornerRadius = state.cornerRadiusDp.coerceIn(12, 28).dp,
            compact = state.density == GameDeckDensity.COMPACT,
            onSelect = {}
        )
    }
}

@Composable
internal fun DeckTogglePreview(key: String, state: GameDeckUiState, modifier: Modifier = Modifier) {
    val previewShape = RoundedCornerShape(state.cornerRadiusDp.coerceIn(12, 28).dp)
    val compact = state.density == GameDeckDensity.COMPACT
    PreviewShield {
        when (key) {
            "charge_hold" -> ToggleTile(
                icon = Icons.Rounded.BatteryChargingFull,
                title = "ChargeHold",
                description = deckLabel("Tahan pengisian daya saat bermain", "Hold charging while gaming"),
                checked = state.chargeHoldEnabled,
                shape = previewShape,
                compact = compact,
                onClick = {},
                modifier = modifier
            )
            "fps_monitor" -> ToggleTile(
                icon = Icons.Rounded.Insights,
                title = "FPS Monitor",
                description = deckLabel("Tampilkan overlay FPS di layar", "Show live FPS overlay on screen"),
                checked = state.floatingHud.enabled,
                shape = previewShape,
                compact = compact,
                onClick = {},
                modifier = modifier
            )
            "screen_record" -> ScreenRecordCard(
                config = state.screenRecordConfig,
                isRecording = state.isScreenRecording,
                isPaused = state.isScreenRecordPaused,
                isSaving = state.isScreenRecordSaving,
                elapsedSec = state.screenRecordElapsedSec,
                shape = previewShape,
                compact = compact,
                onToggleRecord = {},
                onTogglePause = {},
                modifier = modifier
            )
            "fps_log" -> RecordFpsCard(
                isRecording = state.isBenchmarkRecording,
                currentFps = state.fps,
                shape = previewShape,
                compact = compact,
                onToggleRecord = {},
                modifier = modifier
            )
        }
    }
}

@Composable
internal fun DeckMusicPreview(state: GameDeckUiState) {
    PreviewShield {
        DeckMusicCard(
            preview = true,
            cornerRadiusDp = state.cornerRadiusDp,
            compact = state.density == GameDeckDensity.COMPACT
        )
    }
}

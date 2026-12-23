package com.luminatweaks.gamedeck

import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import java.text.SimpleDateFormat
import java.util.Date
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luminatweaks.ui.component.pressScale
import com.luminatweaks.ui.screen.FloatingFpsConfig
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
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

private val BENTO_KEYS = setOf("refresh_rate", "charge_hold", "fps_monitor")
private val TEMP_NUMBER_REGEX = Regex("""\d+(?:\.\d+)?""")

private fun resolveProfileKey(raw: String): String {
    val norm = raw.trim().lowercase(Locale.ROOT)
    return when {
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

private fun groupKeys(keys: List<String>): List<List<String>> {
    val out = mutableListOf<List<String>>()
    val buf = mutableListOf<String>()
    fun flush() {
        if (buf.isNotEmpty()) {
            out.add(buf.toList())
            buf.clear()
        }
    }
    for (k in keys) {
        if (k in BENTO_KEYS) buf.add(k) else {
            flush()
            out.add(listOf(k))
        }
    }
    flush()
    return out
}

private fun txt(
    size: TextUnit,
    weight: FontWeight = FontWeight.SemiBold,
    tnum: Boolean = false,
    spacing: TextUnit = TextUnit.Unspecified
) = TextStyle(
    fontSize = size,
    fontWeight = weight,
    letterSpacing = spacing,
    fontFeatureSettings = if (tnum) "tnum" else null,
    platformStyle = PlatformTextStyle(includeFontPadding = false)
)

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
    onToggleScreenRecord: () -> Unit = {}
) {
    val haptic = LocalHapticFeedback.current
    val isCompact = state.density == GameDeckDensity.COMPACT
    val outerPad = if (isCompact) 10.dp else 14.dp
    val gap = if (isCompact) 7.dp else 11.dp
    val cardRadius = state.cornerRadiusDp.dp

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

    val groups = remember(
        order,
        state.showTelemetryWidget,
        state.showProfileWidget,
        state.showRefreshRateWidget,
        state.showChargeHoldWidget,
        state.showFpsMonitorWidget,
        state.showMusicWidget,
        state.showSlidersWidget,
        hasMusic,
        rrModes.isNotEmpty()
    ) {
        groupKeys(
            order.filter { key ->
                when (key) {
                    "sliders" -> state.showSlidersWidget
                    else -> isDeckWidgetEnabled(state, key) && when (key) {
                        "telemetry", "profile", "charge_hold", "fps_monitor" -> true
                        "refresh_rate" -> rrModes.isNotEmpty()
                        "music" -> hasMusic
                        else -> false
                    }
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(outerPad),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {

        AnimatedVisibility(
            visible = !state.statusBanner.isNullOrBlank(),
            enter = fadeIn(tween(150)) + expandVertically(tween(180)),
            exit = fadeOut(tween(140)) + shrinkVertically(tween(160))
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
            groups.forEach { group ->
                when (group.first()) {
                    "telemetry" -> CoreCard(state)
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
                    "profile" -> ModeTiles(
                        activeKey = activeKey,
                        auto = state.profileAutoMode,
                        elapsed = rememberGameElapsed(state.gamePackage),
                        cornerRadius = cardRadius,
                        compact = isCompact,
                        onSelect = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onProfileSelected(it)
                        },
                        onToggleAuto = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSetAutoMode(!state.profileAutoMode)
                        }
                    )
                    else -> BentoGroup(
                        keys = group,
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
                        }
                    )
                }
            }
            QuickScreenRecordCard(
                state = state,
                cornerRadius = cardRadius,
                compact = isCompact,
                onToggleRecord = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleScreenRecord()
                }
            )
            Spacer(modifier = Modifier.height(2.dp))
        }
    }
}

@Composable
private fun QuickScreenRecordCard(
    state: GameDeckUiState,
    cornerRadius: Dp,
    compact: Boolean,
    onToggleRecord: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val src = remember { MutableInteractionSource() }
    val recording = state.isScreenRecording
    val saving = state.isScreenRecordSaving
    val paused = state.isScreenRecording && state.isScreenRecordPaused

    val bg by animateColorAsState(
        targetValue = if (recording) scheme.errorContainer else scheme.surfaceContainer,
        animationSpec = tween(200),
        label = "quickRecBg"
    )
    val fg by animateColorAsState(
        targetValue = if (recording) scheme.onErrorContainer else scheme.onSurface,
        animationSpec = tween(200),
        label = "quickRecFg"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .then(pressScale(src, 0.98f, enabled = !saving)),
        shape = RoundedCornerShape(cornerRadius),
        color = bg,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = if (recording) 0.25f else 0.14f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (compact) 11.dp else 13.dp, vertical = if (compact) 9.dp else 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(
                        when {
                            recording -> scheme.error
                            saving -> scheme.secondaryContainer
                            else -> scheme.primaryContainer
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Videocam,
                    contentDescription = null,
                    tint = when {
                        recording -> scheme.onError
                        saving -> scheme.onSecondaryContainer
                        else -> scheme.onPrimaryContainer
                    },
                    modifier = Modifier.size(19.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = deckLabel("Rekam Layar", "Screen Record"),
                    style = txt(12.5.sp, FontWeight.Bold),
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when {
                        saving -> deckLabel("Menyimpan video...", "Saving MP4...")
                        paused -> "${deckLabel("Dijeda", "Paused")} · ${formatRecordDuration(state.screenRecordElapsedSec)}"
                        recording -> "${deckLabel("Merekam", "Recording")} · ${formatRecordDuration(state.screenRecordElapsedSec)}"
                        else -> "${state.screenRecordConfig.quality.localizedLabel()} · ${state.screenRecordConfig.fps} FPS · ${state.screenRecordConfig.bitrateMbps}M"
                    },
                    style = txt(10.5.sp, FontWeight.Medium, tnum = true),
                    color = fg.copy(alpha = 0.74f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier
                    .height(34.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            recording -> scheme.error
                            saving -> scheme.surfaceContainerHighest
                            else -> scheme.primaryContainer
                        }
                    )
                    .clickable(
                        interactionSource = src,
                        indication = null,
                        enabled = !saving,
                        onClick = onToggleRecord
                    )
                    .padding(horizontal = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = if (recording) Icons.Rounded.Stop else Icons.Rounded.FiberManualRecord,
                    contentDescription = null,
                    tint = when {
                        recording -> scheme.onError
                        saving -> scheme.onSurfaceVariant
                        else -> scheme.error
                    },
                    modifier = Modifier.size(if (recording) 14.dp else 10.dp)
                )
                Text(
                    text = when {
                        saving -> deckLabel("Simpan", "Saving")
                        recording -> "Stop"
                        else -> deckLabel("Mulai", "Start")
                    },
                    style = txt(11.sp, FontWeight.Bold),
                    color = when {
                        recording -> scheme.onError
                        saving -> scheme.onSurfaceVariant
                        else -> scheme.onPrimaryContainer
                    },
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun WidgetEditorButton(onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val src = remember { MutableInteractionSource() }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Row(
            modifier = Modifier
                .height(34.dp)
                .then(pressScale(src, 0.92f))
                .clip(CircleShape)
                .background(scheme.surfaceContainerHighest)
                .clickable(interactionSource = src, indication = null, onClick = onClick)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Widgets,
                contentDescription = deckLabel("Atur widget", "Edit widgets"),
                tint = scheme.primary,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = deckLabel("Atur widget", "Edit widgets"),
                style = txt(11.5.sp),
                color = scheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
        }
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
            style = txt(11.sp, FontWeight.SemiBold),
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
    modifier: Modifier = Modifier,
    onSelect: (Int) -> Unit,
    segment: @Composable (index: Int, selected: Boolean) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val pillRadius = height / 2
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
                    i == 0 -> 14.dp
                    else -> 5.dp
                },
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f),
                label = "segStartR"
            )
            val endR by animateDpAsState(
                targetValue = when {
                    selected -> pillRadius
                    i == count - 1 -> 14.dp
                    else -> 5.dp
                },
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f),
                label = "segEndR"
            )
            val bg by animateColorAsState(
                targetValue = if (selected) activeBg else scheme.surfaceContainerHigh,
                animationSpec = tween(180),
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
private fun CoreCard(state: GameDeckUiState, preview: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val isCompact = state.density == GameDeckDensity.COMPACT
    val cardRadius = state.cornerRadiusDp.dp
    val pad = if (isCompact) 10.dp else 14.dp

    val cpu by animateFloatAsState(
        targetValue = (state.cpuPercent.coerceIn(0, 100)) / 100f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 300f),
        label = "coreCpu"
    )
    val gpu by animateFloatAsState(
        targetValue = (state.gpuPercent.coerceIn(0, 100)) / 100f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 300f),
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

    val clockText by produceState(initialValue = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())) {
        while (true) {
            value = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            delay(15_000L)
        }
    }
    val heroShape = RoundedCornerShape(cardRadius + 2.dp)
    val auraPrimary = scheme.primary.copy(alpha = 0.16f)
    val auraTertiary = scheme.tertiary.copy(alpha = 0.10f)
    val dotColor = scheme.onSurface.copy(alpha = 0.06f)
    val heroSrc = remember { MutableInteractionSource() }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (!preview) {
                    Modifier
                        .then(pressScale(heroSrc, 0.985f))
                        .clip(heroShape)
                        .clickable(interactionSource = heroSrc, indication = null, onClick = toggleGraph)
                } else {
                    Modifier
                }
            ),
        shape = heroShape,
        color = scheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.28f))
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Atmospheric Material You gradient wash + subtle tactical dot-matrix texture
            Canvas(modifier = Modifier.matchParentSize()) {
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(auraTertiary, Color.Transparent, auraPrimary),
                        start = Offset(0f, size.height),
                        end = Offset(size.width, 0f)
                    )
                )
                val step = 12.dp.toPx()
                val r = 1.dp.toPx()
                var x = step / 2f
                while (x < size.width) {
                    var y = step / 2f
                    while (y < size.height) {
                        drawCircle(color = dotColor, radius = r, center = Offset(x, y))
                        y += step
                    }
                    x += step
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (isCompact) 13.dp else 15.dp, vertical = if (isCompact) 12.dp else 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Hero header row: live clock + hardware pills left, giant editorial FPS right
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isHot) scheme.errorContainer else scheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isHot) Icons.Rounded.Thermostat else Icons.Rounded.Speed,
                            contentDescription = null,
                            tint = if (isHot) scheme.onErrorContainer else scheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = clockText,
                                style = txt(18.sp, FontWeight.ExtraBold, tnum = true, spacing = (-0.4).sp),
                                color = scheme.onSurface,
                                maxLines = 1,
                                softWrap = false
                            )
                            Surface(
                                shape = CircleShape,
                                color = if (isHot) scheme.errorContainer else scheme.secondaryContainer
                            ) {
                                Text(
                                    text = if (isHot) state.tempLabel else "${state.targetHz} Hz",
                                    style = txt(9.5.sp, FontWeight.Bold, tnum = true),
                                    color = if (isHot) scheme.onErrorContainer else scheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                        Text(
                            text = "${deckLabel("Baterai", "Battery")} ${state.batteryPercent}% · $powerWatt · ${state.tempLabel}",
                            style = txt(10.sp, FontWeight.Medium, tnum = true),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = if (state.fps > 0) "${state.fps}" else "--",
                                style = txt(32.sp, FontWeight.ExtraBold, tnum = true, spacing = (-1.2).sp),
                                color = if (state.fps > 0) scheme.primary else scheme.onSurface,
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                text = "FPS",
                                style = txt(9.5.sp, FontWeight.Bold, spacing = 0.5.sp),
                                color = scheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 5.dp)
                            )
                        }
                        if (state.frametimeMs > 0f) {
                            Text(
                                text = String.format(Locale.US, "%.1f ms", state.frametimeMs),
                                style = txt(9.sp, FontWeight.SemiBold, tnum = true),
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(scheme.outlineVariant.copy(alpha = 0.30f))
                )

                Crossfade(
                    targetState = showGraph,
                    animationSpec = tween(160),
                    label = "coreHeroBodyMode"
                ) { graphMode ->
                    if (graphMode) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(68.dp)
                                .clip(RoundedCornerShape(14.dp))
                        ) {
                            FpsSparklineBox(fpsHistory, state.fps, state.targetHz)
                        }
                    } else if (state.telemetryStyle == GameDeckTelemetryStyle.BAR) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                HorizontalMetricBar("CPU", state.cpuPercent, cpu, cpuColor, track)
                            }
                            Box(modifier = Modifier.weight(1f)) {
                                HorizontalMetricBar("GPU", state.gpuPercent, gpu, gpuColor, track)
                            }
                        }
                    } else if (state.telemetryStyle == GameDeckTelemetryStyle.GAUGE) {
                        CoreHeroGaugeStrip(
                            fps = state.fps,
                            targetHz = state.targetHz,
                            cpuPercent = state.cpuPercent,
                            gpuPercent = state.gpuPercent,
                            cpu = cpu,
                            gpu = gpu,
                            cpuColor = cpuColor,
                            gpuColor = gpuColor,
                            track = track
                        )
                    } else {
                        CoreHeroRingStrip(
                            cpuPercent = state.cpuPercent,
                            gpuPercent = state.gpuPercent,
                            cpu = cpu,
                            gpu = gpu,
                            cpuColor = cpuColor,
                            gpuColor = gpuColor,
                            track = track
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CoreHeroRingStrip(
    cpuPercent: Int,
    gpuPercent: Int,
    cpu: Float,
    gpu: Float,
    cpuColor: Color,
    gpuColor: Color,
    track: Color
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier.size(54.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 5.5.dp.toPx()
                val gap = 3.dp.toPx()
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
            Text(
                text = "LOAD",
                style = txt(7.5.sp, FontWeight.ExtraBold, spacing = 0.4.sp),
                color = scheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            HorizontalMetricBar("CPU", cpuPercent, cpu, cpuColor, track)
            HorizontalMetricBar("GPU", gpuPercent, gpu, gpuColor, track)
        }
    }
}

@Composable
private fun CoreHeroGaugeStrip(
    fps: Int,
    targetHz: Int,
    cpuPercent: Int,
    gpuPercent: Int,
    cpu: Float,
    gpu: Float,
    cpuColor: Color,
    gpuColor: Color,
    track: Color
) {
    val scheme = MaterialTheme.colorScheme
    val maxHz = maxOf(targetHz, 60).toFloat()
    val fpsFrac by animateFloatAsState(
        targetValue = if (fps > 0) (fps / maxHz).coerceIn(0f, 1f) else cpu,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 320f),
        label = "heroGaugeFrac"
    )
    val activeColor = if (fps > 0) scheme.primary else scheme.secondary
    val tickColor = scheme.onSurfaceVariant.copy(alpha = 0.35f)
    val pctLabel = "${(fpsFrac * 100f).roundToInt()}%"

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier.size(56.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 5.dp.toPx()
                val r = size.minDimension / 2f - stroke
                val cx = size.width / 2f
                val cy = size.height / 2f + 2.dp.toPx()
                val tl = Offset(cx - r, cy - r)
                val sz = Size(r * 2f, r * 2f)
                val startDeg = 160f
                val sweepDeg = 220f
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
                for (step in 0..4) {
                    val deg = startDeg + (sweepDeg / 4f) * step
                    val rad = deg * PI.toFloat() / 180f
                    val inner = r - stroke * 0.9f
                    val outer = r - stroke * 1.45f
                    drawLine(
                        color = tickColor,
                        start = Offset(cx + cos(rad) * inner, cy + sin(rad) * inner),
                        end = Offset(cx + cos(rad) * outer, cy + sin(rad) * outer),
                        strokeWidth = 1.4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
                val needleRad = (startDeg + sweepDeg * fpsFrac) * PI.toFloat() / 180f
                val tipX = cx + cos(needleRad) * r
                val tipY = cy + sin(needleRad) * r
                drawCircle(color = scheme.onPrimary, radius = 3.5.dp.toPx(), center = Offset(tipX, tipY))
                drawCircle(color = activeColor, radius = 2.2.dp.toPx(), center = Offset(tipX, tipY))
            }
            Text(
                text = pctLabel,
                style = txt(9.5.sp, FontWeight.ExtraBold, tnum = true),
                color = scheme.onSurface,
                maxLines = 1,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            HorizontalMetricBar("CPU", cpuPercent, cpu, cpuColor, track)
            HorizontalMetricBar("GPU", gpuPercent, gpu, gpuColor, track)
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
    val scheme = MaterialTheme.colorScheme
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
                            .clickable(interactionSource = ringSrc, indication = null, onClick = onToggleGraph)
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Crossfade(
                targetState = showGraph,
                animationSpec = tween(160),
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
    val gaugeSrc = remember { MutableInteractionSource() }
    val dialSize = if (compact) 94.dp else 106.dp
    val maxHz = maxOf(state.targetHz, 60).toFloat()
    val fpsFrac by animateFloatAsState(
        targetValue = if (state.fps > 0) (state.fps / maxHz).coerceIn(0f, 1f) else cpu,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 320f),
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
                            .clickable(interactionSource = gaugeSrc, indication = null, onClick = onToggleGraph)
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Crossfade(
                targetState = showGraph,
                animationSpec = tween(160),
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
    val fpsSrc = remember { MutableInteractionSource() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(pad),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Crossfade(
            targetState = showGraph,
            animationSpec = tween(160),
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
                            .clip(RoundedCornerShape(14.dp))
                            .background(scheme.surfaceContainer)
                            .then(
                                if (!preview) {
                                    Modifier
                                        .then(pressScale(fpsSrc, 0.94f))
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
                        .clip(RoundedCornerShape(14.dp))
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
            StatChip(Icons.Rounded.Thermostat, state.tempLabel, Modifier.weight(1f), alert = isHot)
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
            Text(label, style = txt(10.5.sp, FontWeight.Bold, spacing = 0.4.sp), color = scheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            Text(
                text = "${percent.coerceIn(0, 100)}%",
                style = txt(12.sp, FontWeight.ExtraBold, tnum = true),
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
            style = txt(23.sp, FontWeight.ExtraBold, tnum = true, spacing = (-1).sp),
            color = scheme.onSurface,
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = "FPS",
            style = txt(8.5.sp, FontWeight.Bold, spacing = 0.8.sp),
            color = scheme.onSurfaceVariant
        )
        if (frametimeMs > 0f) {
            Text(
                text = String.format(Locale.US, "%.1f ms", frametimeMs),
                style = txt(8.sp, FontWeight.SemiBold, tnum = true),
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
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        LegendRow("CPU", state.cpuPercent, cpuColor)
        LegendRow("GPU", state.gpuPercent, gpuColor)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(scheme.outlineVariant.copy(alpha = 0.5f))
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                StatChip(
                    icon = Icons.Rounded.Thermostat,
                    value = state.tempLabel,
                    alert = isHot,
                    modifier = Modifier.weight(1f)
                )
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
    val guideColor = scheme.outlineVariant.copy(alpha = 0.45f)
    val maxScale = maxOf(targetHz, 60, samples.maxOrNull() ?: 60).toFloat()
    val minFps = samples.minOrNull()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.surfaceContainer)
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
                style = txt(12.sp, FontWeight.ExtraBold, tnum = true),
                color = scheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = if (minFps != null) "min $minFps" else "FPS",
                style = txt(8.5.sp, FontWeight.SemiBold, tnum = true),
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
            style = txt(8.sp, FontWeight.Medium),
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
        Text(label, style = txt(11.5.sp, FontWeight.Bold, spacing = 0.4.sp), color = scheme.onSurfaceVariant)
        Spacer(Modifier.weight(1f))
        Text(
            text = "${percent.coerceIn(0, 100)}%",
            style = txt(15.sp, FontWeight.ExtraBold, tnum = true),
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
    val bg by animateColorAsState(
        targetValue = if (alert) scheme.errorContainer else scheme.surfaceContainerHighest,
        animationSpec = tween(200),
        label = "statChipBg"
    )
    val iconFg by animateColorAsState(
        targetValue = if (alert) scheme.onErrorContainer else scheme.onSurfaceVariant,
        animationSpec = tween(200),
        label = "statChipIconFg"
    )
    val textFg by animateColorAsState(
        targetValue = if (alert) scheme.onErrorContainer else scheme.onSurface,
        animationSpec = tween(200),
        label = "statChipTextFg"
    )

    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(bg)
            .padding(horizontal = 6.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(icon, contentDescription = null, tint = iconFg, modifier = Modifier.size(12.dp))
        Text(
            text = value,
            style = txt(10.sp, FontWeight.Bold, tnum = true),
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
    elapsed: Long? = null,
    cornerRadius: Dp = 22.dp,
    compact: Boolean = true,
    onSelect: (String) -> Unit,
    onToggleAuto: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val pad = if (compact) 11.dp else 13.dp
    val btnH = if (compact) 40.dp else 44.dp

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cornerRadius),
        color = scheme.surfaceContainer,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.14f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(pad),
            verticalArrangement = Arrangement.spacedBy(if (compact) 9.dp else 11.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AutoChip(enabled = auto, onClick = onToggleAuto)
                Spacer(Modifier.weight(1f))
                if (elapsed != null) {
                    Surface(
                        shape = CircleShape,
                        color = scheme.surfaceContainerHigh
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = formatElapsed(elapsed),
                                style = txt(10.sp, FontWeight.Bold, tnum = true),
                                color = scheme.onSurface,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            ConnectedSegmentRow(
                count = MODE_OPTIONS.size,
                selectedIndex = MODE_OPTIONS.indexOfFirst { it.key == activeKey },
                activeBg = if (auto) scheme.secondaryContainer else scheme.primary,
                height = btnH,
                onSelect = { onSelect(MODE_OPTIONS[it].key) }
            ) { i, selected ->
                val opt = MODE_OPTIONS[i]
                val fg by animateColorAsState(
                    targetValue = when {
                        selected && auto -> scheme.onSecondaryContainer
                        selected -> scheme.onPrimary
                        else -> scheme.onSurfaceVariant
                    },
                    animationSpec = tween(180),
                    label = "segFg"
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = opt.icon,
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = deckLabel(opt.labelId, opt.labelEn),
                        style = txt(11.5.sp, if (selected) FontWeight.Bold else FontWeight.SemiBold),
                        color = fg,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun AutoChip(enabled: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val src = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        if (enabled) scheme.primaryContainer else scheme.surfaceContainerHigh,
        tween(180),
        label = "autoBg"
    )
    val fg by animateColorAsState(
        if (enabled) scheme.onPrimaryContainer else scheme.onSurface,
        tween(180),
        label = "autoFg"
    )
    Row(
        modifier = Modifier
            .height(28.dp)
            .then(pressScale(src, 0.93f))
            .clip(CircleShape)
            .background(bg)
            .clickable(interactionSource = src, indication = null, onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = if (enabled) Icons.Rounded.AutoAwesome else Icons.Rounded.Tune,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = if (enabled) deckLabel("Mode Auto", "Auto Mode") else deckLabel("Mode Manual", "Manual Mode"),
            style = txt(10.5.sp, FontWeight.Bold),
            color = fg,
            maxLines = 1,
            softWrap = false
        )
    }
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
    onToggleFpsMonitor: () -> Unit
) {
    val rows = remember(keys) {
        val out = mutableListOf<List<String>>()
        val buf = mutableListOf<String>()
        for (k in keys) {
            if (k == "refresh_rate") {
                if (buf.isNotEmpty()) {
                    out.add(buf.toList())
                    buf.clear()
                }
                out.add(listOf(k))
            } else {
                buf.add(k)
                if (buf.size == 2) {
                    out.add(buf.toList())
                    buf.clear()
                }
            }
        }
        if (buf.isNotEmpty()) out.add(buf.toList())
        out
    }

    Column(verticalArrangement = Arrangement.spacedBy(if (compact) 7.dp else 10.dp)) {
        rows.forEach { row ->
            if (row.singleOrNull() == "refresh_rate") {
                RefreshTile(
                    modes = rrModes,
                    activeHz = state.selectedRrHz ?: state.targetHz,
                    cornerRadius = cornerRadius,
                    compact = compact,
                    onSelect = onRefreshRateSelected
                )
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { key ->
                        when (key) {
                            "charge_hold" -> ToggleTile(
                                icon = Icons.Rounded.BatteryChargingFull,
                                title = "ChargeHold",
                                checked = state.chargeHoldEnabled,
                                cornerRadius = cornerRadius,
                                compact = compact,
                                onClick = onToggleChargeHold,
                                modifier = Modifier.weight(1f)
                            )
                            "fps_monitor" -> ToggleTile(
                                icon = Icons.Rounded.Insights,
                                title = "FPS Monitor",
                                checked = state.floatingHud.enabled,
                                cornerRadius = cornerRadius,
                                compact = compact,
                                onClick = onToggleFpsMonitor,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleTile(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    cornerRadius: Dp = 22.dp,
    compact: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val src = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        if (checked) scheme.primaryContainer else scheme.surfaceContainer,
        tween(180),
        label = "toggleBg"
    )
    val fg by animateColorAsState(
        if (checked) scheme.onPrimaryContainer else scheme.onSurface,
        tween(180),
        label = "toggleFg"
    )
    val badgeBg by animateColorAsState(
        if (checked) scheme.primary else scheme.surfaceContainerHighest,
        tween(180),
        label = "toggleBadgeBg"
    )
    val badgeFg by animateColorAsState(
        if (checked) scheme.onPrimary else scheme.onSurfaceVariant,
        tween(180),
        label = "toggleBadgeFg"
    )

    Row(
        modifier = modifier
            .height(if (compact) 50.dp else 58.dp)
            .then(pressScale(src, 0.95f))
            .clip(RoundedCornerShape(cornerRadius))
            .background(bg)
            .clickable(interactionSource = src, indication = null, onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 32.dp else 36.dp)
                .clip(CircleShape)
                .background(badgeBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = badgeFg, modifier = Modifier.size(18.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = title,
                style = txt(12.sp, FontWeight.Bold),
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (checked) deckLabel("Aktif", "On") else deckLabel("Mati", "Off"),
                style = txt(10.sp, FontWeight.Medium),
                color = fg.copy(alpha = 0.72f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun RefreshTile(
    modes: List<Int>,
    activeHz: Int,
    cornerRadius: Dp = 22.dp,
    compact: Boolean = true,
    onSelect: (Int?) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val pad = if (compact) 11.dp else 13.dp
    val btnH = if (compact) 38.dp else 42.dp
    val showUnit = modes.size <= 3

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cornerRadius),
        color = scheme.surfaceContainer,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.14f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(pad),
            verticalArrangement = Arrangement.spacedBy(if (compact) 9.dp else 11.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .height(26.dp)
                        .clip(CircleShape)
                        .background(scheme.surfaceContainerHigh)
                        .padding(horizontal = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Speed,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Refresh Rate",
                        style = txt(10.5.sp, FontWeight.Bold),
                        color = scheme.onSurface,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Spacer(Modifier.weight(1f))
                Surface(
                    shape = CircleShape,
                    color = scheme.primaryContainer
                ) {
                    Text(
                        text = "$activeHz Hz",
                        style = txt(10.5.sp, FontWeight.Bold, tnum = true),
                        color = scheme.onPrimaryContainer,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            ConnectedSegmentRow(
                count = modes.size,
                selectedIndex = modes.indexOf(activeHz),
                activeBg = scheme.primary,
                height = btnH,
                onSelect = { onSelect(modes[it]) }
            ) { i, selected ->
                val fg by animateColorAsState(
                    if (selected) scheme.onPrimary else scheme.onSurfaceVariant,
                    tween(180),
                    label = "hzFg"
                )
                Text(
                    text = if (showUnit) "${modes[i]} Hz" else "${modes[i]}",
                    style = txt(
                        if (showUnit) 12.sp else 11.5.sp,
                        if (selected) FontWeight.Bold else FontWeight.SemiBold,
                        tnum = true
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
            cornerRadius = state.cornerRadiusDp.dp,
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
            cornerRadius = state.cornerRadiusDp.dp,
            compact = state.density == GameDeckDensity.COMPACT,
            onSelect = {}
        )
    }
}

@Composable
internal fun DeckTogglePreview(key: String, state: GameDeckUiState, modifier: Modifier = Modifier) {
    PreviewShield {
        when (key) {
            "charge_hold" -> ToggleTile(
                icon = Icons.Rounded.BatteryChargingFull,
                title = "ChargeHold",
                checked = state.chargeHoldEnabled,
                cornerRadius = state.cornerRadiusDp.dp,
                compact = state.density == GameDeckDensity.COMPACT,
                onClick = {},
                modifier = modifier
            )
            "fps_monitor" -> ToggleTile(
                icon = Icons.Rounded.Insights,
                title = "FPS Monitor",
                checked = state.floatingHud.enabled,
                cornerRadius = state.cornerRadiusDp.dp,
                compact = state.density == GameDeckDensity.COMPACT,
                onClick = {},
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

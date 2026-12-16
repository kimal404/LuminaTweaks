@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.luminatweaks.ui.screen

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luminatweaks.R
import com.luminatweaks.ui.component.LuminaBackButton
import com.luminatweaks.ui.component.OdometerNumber
import com.luminatweaks.ui.component.luminaHazeHeader
import com.luminatweaks.ui.component.rememberSliderHaptics
import com.luminatweaks.ui.theme.LocalCornerRadius
import com.luminatweaks.ui.theme.LocalFloatingNavBar
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

private const val LUMINA_CONFIG_DIR = "/data/adb/.config/lumina"
private const val CHARGE_LIMIT_ENABLED_FILE = "$LUMINA_CONFIG_DIR/charge_limit_enabled"
private const val CHARGE_LIMIT_TARGET_FILE = "$LUMINA_CONFIG_DIR/charge_limit_target"
private const val CHARGE_SWITCH_FILE = "$LUMINA_CONFIG_DIR/charge_switch"
private const val CHARGE_RUNTIME_STATE_FILE = "$LUMINA_CONFIG_DIR/charge_runtime_state"
private const val FAST_CHARGE_ENABLED_FILE = "$LUMINA_CONFIG_DIR/fast_charge_enabled"
private const val FAST_CHARGE_RUNTIME_FILE = "$LUMINA_CONFIG_DIR/fast_charge_runtime_state"
private const val CHARGE_CALIBRATE_CMD_FILE = "$LUMINA_CONFIG_DIR/charge_calibrate_cmd"
private const val CHARGE_CALIBRATE_STATUS_FILE = "$LUMINA_CONFIG_DIR/charge_calibrate.json"
private const val DAEMON_DISABLED_FILE = "$LUMINA_CONFIG_DIR/daemon.disabled"

private const val SLIDER_MIN_PERCENT = 20f
private const val SLIDER_MAX_PERCENT = 100f
private const val SLIDER_STEP_COUNT = 7
private const val WATT_HISTORY_CAPACITY = 28

private data class ChargeNodeCandidate(
    val path: String,
    val stopVal: String,
    val resumeVal: String,
    val label: String,
    val mode: String
)

private val XIAOMI_CHARGE_NODE_CANDIDATES = listOf(
    ChargeNodeCandidate(
        "/sys/class/power_supply/battery/input_suspend",
        "1",
        "0",
        "Input Suspend",
        "cut"
    ),
    ChargeNodeCandidate(
        "/sys/class/qcom-battery/input_suspend",
        "1",
        "0",
        "Qcom Input Suspend",
        "cut"
    ),
    ChargeNodeCandidate(
        "/sys/class/power_supply/battery/constant_charge_current",
        "0",
        "auto",
        "Constant Charge Current",
        "bypass"
    ),
    ChargeNodeCandidate(
        "/sys/class/power_supply/mtk-master-charger/constant_charge_current_max",
        "0",
        "auto",
        "MTK Master FCC",
        "bypass"
    ),
    ChargeNodeCandidate(
        "/sys/class/power_supply/battery/charging_enabled",
        "0",
        "1",
        "Charging Enabled",
        "cut"
    ),
    ChargeNodeCandidate(
        "/sys/class/power_supply/usb/input_suspend",
        "1",
        "0",
        "USB Input Suspend",
        "cut"
    )
)

private enum class ChargeSupportState {
    CHECKING,
    SUPPORTED,
    UNSUPPORTED_DEVICE,
    MISSING_NODE
}

private enum class DaemonRunState {
    CHECKING,
    RUNNING,
    DISABLED,
    STOPPED
}

private data class BatteryLiveSnapshot(
    val percent: Int = 0,
    val isPlugged: Boolean = false,
    val isCharging: Boolean = false,
    val isFull: Boolean = false,
    val isSuspended: Boolean = false,
    val runtimePaused: Boolean = false,
    val runtimeNodePath: String? = null,
    val runtimeMode: String = "cut",
    val switchFilePath: String? = null,
    val voltageV: Float = 0f,
    val tempC: Float = 0f,
    val currentMa: Int = 0,
    val fastChargeState: String = "off",
    val daemonState: DaemonRunState = DaemonRunState.CHECKING
)

private data class CalibrationResultItem(
    val node: String,
    val label: String,
    val mode: String,
    val outcome: String,
    val reason: String,
    val elapsedSec: Int
)

private data class CalibrationSnapshot(
    val state: String = "idle",
    val phase: String = "idle",
    val step: Int = 0,
    val total: Int = 0,
    val node: String? = null,
    val label: String? = null,
    val baselineMa: Int = 0,
    val liveMa: Int = 0,
    val elapsedSec: Int = 0,
    val maxSec: Int = 15,
    val winnerNode: String? = null,
    val winnerLabel: String? = null,
    val winnerMode: String? = null,
    val error: String? = null,
    val results: List<CalibrationResultItem> = emptyList()
) {
    val isRunning: Boolean
        get() = state == "precheck" || state == "testing" || state == "recovering"
}

private object BatteryUiCache {
    @Volatile var targetPercent: Int? = null
    @Volatile var supportState: ChargeSupportState? = null
    @Volatile var nodePath: String? = null
    @Volatile var switchMode: String? = null
    @Volatile var lastSavedTarget: Int? = null
    @Volatile var daemonState: DaemonRunState? = null
    @Volatile var fastChargeEnabled: Boolean? = null

    private val writerDispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val writerScope = CoroutineScope(SupervisorJob() + writerDispatcher)
    private var limitDebounceJob: Job? = null

    fun scheduleSaveLimit(target: Int, immediate: Boolean) {
        val snapped = snapChargeTarget(target.toFloat())
        targetPercent = snapped
        limitDebounceJob?.cancel()
        limitDebounceJob = writerScope.launch {
            if (!immediate) {
                delay(280L)
            }
            if (lastSavedTarget == snapped && !immediate) return@launch
            val enabledFlag = if (snapped < 100) "1" else "0"
            val cmd = buildString {
                append("mkdir -p ").append(LUMINA_CONFIG_DIR)
                append(" && printf '%s\\n' '").append(snapped).append("' > ").append(CHARGE_LIMIT_TARGET_FILE).append(".tmp")
                append(" && mv -f ").append(CHARGE_LIMIT_TARGET_FILE).append(".tmp ").append(CHARGE_LIMIT_TARGET_FILE)
                append(" && printf '%s\\n' '").append(enabledFlag).append("' > ").append(CHARGE_LIMIT_ENABLED_FILE).append(".tmp")
                append(" && mv -f ").append(CHARGE_LIMIT_ENABLED_FILE).append(".tmp ").append(CHARGE_LIMIT_ENABLED_FILE)
                append(" && sync")
            }
            runSuCommand(cmd)
            lastSavedTarget = snapped
        }
    }

    fun saveFastCharge(enabled: Boolean) {
        fastChargeEnabled = enabled
        writerScope.launch {
            val flag = if (enabled) "1" else "0"
            val cmd = buildString {
                append("mkdir -p ").append(LUMINA_CONFIG_DIR)
                append(" && printf '%s\n' '").append(flag).append("' > ").append(FAST_CHARGE_ENABLED_FILE).append(".tmp")
                append(" && mv -f ").append(FAST_CHARGE_ENABLED_FILE).append(".tmp ").append(FAST_CHARGE_ENABLED_FILE)
                append(" && sync")
            }
            runSuCommand(cmd)
        }
    }
}

private fun snapChargeTarget(raw: Float): Int {
    return ((raw / 10f).roundToInt() * 10).coerceIn(20, 100)
}

private fun inferModeForPath(path: String?): String {
    if (path.isNullOrBlank()) return "cut"
    return if (path.endsWith("/constant_charge_current") ||
        path.endsWith("/constant_charge_current_max") ||
        path.contains("bypass")
    ) {
        "bypass"
    } else {
        "cut"
    }
}

private fun friendlyNodeName(path: String?, fallbackLabel: String? = null): String {
    if (!fallbackLabel.isNullOrBlank()) return fallbackLabel
    if (path.isNullOrBlank()) return "-"
    val known = XIAOMI_CHARGE_NODE_CANDIDATES.firstOrNull { it.path == path }
    if (known != null) return known.label
    return path.substringAfterLast('/')
        .split('_')
        .filter { it.isNotBlank() }
        .joinToString(" ") { part ->
            part.replaceFirstChar { ch ->
                if (ch.isLowerCase()) ch.titlecase(Locale.ROOT) else ch.toString()
            }
        }
}

private fun modeBadgeLabel(mode: String): String {
    return if (mode == "bypass") "Bypass" else "Cut"
}

private fun computeChargingWatts(snapshot: BatteryLiveSnapshot, isPausedAtLimit: Boolean): Float {
    if (!snapshot.isCharging || isPausedAtLimit) return 0f
    if (snapshot.voltageV <= 0f || snapshot.currentMa <= 0) return 0f
    return ((snapshot.voltageV * snapshot.currentMa) / 1000f).coerceAtLeast(0f)
}

@Composable
fun BatteryScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    var targetPercent by remember { mutableFloatStateOf((BatteryUiCache.targetPercent ?: 100).toFloat()) }
    var fastChargeEnabled by remember { mutableStateOf(BatteryUiCache.fastChargeEnabled ?: false) }
    var supportState by remember { mutableStateOf(BatteryUiCache.supportState ?: ChargeSupportState.CHECKING) }
    var nodePath by remember { mutableStateOf(BatteryUiCache.nodePath) }
    var switchMode by remember { mutableStateOf(BatteryUiCache.switchMode ?: inferModeForPath(BatteryUiCache.nodePath)) }
    var showGuideSheet by remember { mutableStateOf(false) }
    var showCalibrateSheet by remember { mutableStateOf(false) }
    var calibrationSnapshot by remember { mutableStateOf(CalibrationSnapshot()) }

    var liveSnapshot by remember {
        mutableStateOf(
            readBatterySnapshot(
                context = context,
                suspendNodePath = BatteryUiCache.nodePath,
                fallbackDaemonState = BatteryUiCache.daemonState ?: DaemonRunState.CHECKING
            )
        )
    }
    val wattHistory = remember {
        mutableStateListOf<Float>().apply {
            repeat(WATT_HISTORY_CAPACITY) { add(0f) }
        }
    }

    BackHandler(onBack = onBack)

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val xiaomi = isXiaomiDevice()
            if (!xiaomi) {
                runSuCommand("mkdir -p $LUMINA_CONFIG_DIR && echo 0 > $CHARGE_LIMIT_ENABLED_FILE")
                BatteryUiCache.supportState = ChargeSupportState.UNSUPPORTED_DEVICE
                BatteryUiCache.nodePath = null
                BatteryUiCache.switchMode = null
                BatteryUiCache.targetPercent = 100
                BatteryUiCache.lastSavedTarget = 100
                withContext(Dispatchers.Main) {
                    supportState = ChargeSupportState.UNSUPPORTED_DEVICE
                    nodePath = null
                    switchMode = "cut"
                    targetPercent = 100f
                }
                return@withContext
            }

            val resolvedNode = resolveOrInitXiaomiSwitch()
            if (resolvedNode == null) {
                runSuCommand("mkdir -p $LUMINA_CONFIG_DIR && echo 0 > $CHARGE_LIMIT_ENABLED_FILE && rm -f $CHARGE_SWITCH_FILE")
                BatteryUiCache.supportState = ChargeSupportState.MISSING_NODE
                BatteryUiCache.nodePath = null
                BatteryUiCache.switchMode = null
                BatteryUiCache.targetPercent = 100
                BatteryUiCache.lastSavedTarget = 100
                withContext(Dispatchers.Main) {
                    supportState = ChargeSupportState.MISSING_NODE
                    nodePath = null
                    switchMode = "cut"
                    targetPercent = 100f
                }
                return@withContext
            }

            val initOut = runSuCommand(
                "echo \"LIM_EN=$(cat $CHARGE_LIMIT_ENABLED_FILE 2>/dev/null)\"; " +
                    "echo \"LIM_TG=$(cat $CHARGE_LIMIT_TARGET_FILE 2>/dev/null)\"; " +
                    "echo \"FC_EN=$(cat $FAST_CHARGE_ENABLED_FILE 2>/dev/null)\""
            )

            var enabledRaw = ""
            var targetRaw = ""
            var fcEnabledRaw = ""
            initOut.lineSequence().forEach { line ->
                when {
                    line.startsWith("LIM_EN=") -> enabledRaw = line.removePrefix("LIM_EN=").trim()
                    line.startsWith("LIM_TG=") -> targetRaw = line.removePrefix("LIM_TG=").trim()
                    line.startsWith("FC_EN=") -> fcEnabledRaw = line.removePrefix("FC_EN=").trim()
                }
            }

            val resolvedTarget = if (enabledRaw == "1") {
                snapChargeTarget((targetRaw.toIntOrNull() ?: 80).toFloat())
            } else {
                100
            }
            val resolvedFastCharge = fcEnabledRaw == "1"
            val resolvedMode = inferModeForPath(resolvedNode)

            BatteryUiCache.supportState = ChargeSupportState.SUPPORTED
            BatteryUiCache.nodePath = resolvedNode
            BatteryUiCache.switchMode = resolvedMode
            BatteryUiCache.targetPercent = resolvedTarget
            BatteryUiCache.lastSavedTarget = resolvedTarget
            BatteryUiCache.fastChargeEnabled = resolvedFastCharge

            val existingCal = readCalibrationSnapshot()

            withContext(Dispatchers.Main) {
                supportState = ChargeSupportState.SUPPORTED
                nodePath = resolvedNode
                switchMode = resolvedMode
                targetPercent = resolvedTarget.toFloat()
                fastChargeEnabled = resolvedFastCharge
                if (existingCal != null) {
                    calibrationSnapshot = existingCal
                }
            }
        }
    }

    LaunchedEffect(nodePath) {
        while (isActive) {
            val latest = withContext(Dispatchers.IO) {
                readBatterySnapshot(
                    context = context,
                    suspendNodePath = nodePath,
                    fallbackDaemonState = BatteryUiCache.daemonState ?: DaemonRunState.CHECKING
                )
            }
            BatteryUiCache.daemonState = latest.daemonState
            liveSnapshot = latest

            val activeNode = latest.runtimeNodePath?.takeIf { it.isNotBlank() }
                ?: latest.switchFilePath?.takeIf { it.isNotBlank() }
            if (activeNode != null && activeNode != nodePath) {
                nodePath = activeNode
                BatteryUiCache.nodePath = activeNode
            }
            val effectiveMode = if (!latest.runtimeNodePath.isNullOrBlank()) {
                latest.runtimeMode
            } else {
                inferModeForPath(activeNode ?: nodePath)
            }
            if (effectiveMode != switchMode) {
                switchMode = effectiveMode
                BatteryUiCache.switchMode = effectiveMode
            }

            val currentTarget = snapChargeTarget(targetPercent)
            val limitOn = supportState == ChargeSupportState.SUPPORTED && currentTarget < 100
            val pausedNow = limitOn && (
                latest.runtimePaused ||
                    (!latest.isCharging && (latest.isSuspended || (latest.percent >= currentTarget && latest.isPlugged)))
                )
            val watts = computeChargingWatts(latest, pausedNow)
            if (wattHistory.size >= WATT_HISTORY_CAPACITY) {
                wattHistory.removeAt(0)
            }
            wattHistory.add(watts)
            delay(1000L)
        }
    }

    LaunchedEffect(showCalibrateSheet, calibrationSnapshot.isRunning) {
        if (!showCalibrateSheet && !calibrationSnapshot.isRunning) return@LaunchedEffect
        while (isActive) {
            val latestCal = withContext(Dispatchers.IO) { readCalibrationSnapshot() }
            if (latestCal != null) {
                calibrationSnapshot = latestCal
                if (latestCal.state == "done" && !latestCal.winnerNode.isNullOrBlank()) {
                    nodePath = latestCal.winnerNode
                    switchMode = latestCal.winnerMode ?: inferModeForPath(latestCal.winnerNode)
                    BatteryUiCache.nodePath = nodePath
                    BatteryUiCache.switchMode = switchMode
                }
            }
            if (!showCalibrateSheet && !calibrationSnapshot.isRunning) break
            delay(800L)
        }
    }

    val scheme = MaterialTheme.colorScheme
    val isFloating = LocalFloatingNavBar.current
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomPadding = if (isFloating) 112.dp + navInset else 28.dp + navInset
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val hazeState = remember { HazeState() }
    val listState = rememberLazyListState()
    val sliderHaptics = rememberSliderHaptics()
    val targetInt = snapChargeTarget(targetPercent)
    val isSupported = supportState == ChargeSupportState.SUPPORTED
    val isUnsupported = supportState == ChargeSupportState.UNSUPPORTED_DEVICE ||
        supportState == ChargeSupportState.MISSING_NODE
    val isDaemonOffline = isSupported &&
        (liveSnapshot.daemonState == DaemonRunState.DISABLED || liveSnapshot.daemonState == DaemonRunState.STOPPED)
    val isLimitActive = isSupported && targetInt < 100
    val isPausedAtLimit = isLimitActive && (
        liveSnapshot.runtimePaused ||
            (!liveSnapshot.isCharging &&
                (liveSnapshot.isSuspended || (liveSnapshot.percent >= targetInt && liveSnapshot.isPlugged)))
        )
    val liveWatts = computeChargingWatts(liveSnapshot, isPausedAtLimit)

    var pillPulse by remember { mutableStateOf(false) }
    LaunchedEffect(targetInt) {
        pillPulse = true
        delay(110L)
        pillPulse = false
    }
    val pillScale by animateFloatAsState(
        targetValue = if (pillPulse) 1.08f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "limitPillScale"
    )
    val controlCardBg by animateColorAsState(
        targetValue = if (isUnsupported) {
            scheme.surfaceContainer
        } else {
            scheme.surfaceContainerLow
        },
        animationSpec = tween(220),
        label = "controlCardBg"
    )
    val controlContentAlpha by animateFloatAsState(
        targetValue = if (isUnsupported) 0.38f else 1f,
        animationSpec = tween(220),
        label = "controlContentAlpha"
    )
    val pillContainerColor by animateColorAsState(
        targetValue = if (isLimitActive) {
            scheme.primaryContainer
        } else {
            scheme.surfaceContainerHighest
        },
        animationSpec = tween(220),
        label = "limitPillBg"
    )
    val pillContentColor by animateColorAsState(
        targetValue = if (isLimitActive) {
            scheme.onPrimaryContainer
        } else {
            scheme.onSurfaceVariant
        },
        animationSpec = tween(220),
        label = "limitPillText"
    )
    val limitIconBg by animateColorAsState(
        targetValue = if (isLimitActive) {
            scheme.primary.copy(alpha = 0.16f)
        } else {
            scheme.surfaceContainerHighest
        },
        animationSpec = tween(220),
        label = "limitIconBg"
    )
    val limitIconTint by animateColorAsState(
        targetValue = if (isLimitActive) {
            scheme.primary
        } else {
            scheme.onSurfaceVariant
        },
        animationSpec = tween(220),
        label = "limitIconTint"
    )

    if (showGuideSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
        ModalBottomSheet(
            onDismissRequest = { showGuideSheet = false },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = scheme.surfaceContainerLow,
            dragHandle = { BottomSheetDefaults.DragHandle() }
        ) {
            BatteryGuideSheetContent()
        }
    }

    if (showCalibrateSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showCalibrateSheet = false },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = scheme.surfaceContainerLow,
            dragHandle = { BottomSheetDefaults.DragHandle() }
        ) {
            ChargeCalibrationSheetContent(
                liveSnapshot = liveSnapshot,
                calibration = calibrationSnapshot,
                activeNodePath = nodePath,
                activeMode = switchMode,
                isDaemonOffline = isDaemonOffline,
                onStart = {
                    calibrationSnapshot = CalibrationSnapshot(
                        state = "precheck",
                        phase = "sampling_baseline",
                        maxSec = 5
                    )
                    scope.launch(Dispatchers.IO) {
                        sendCalibrationCommand("start")
                    }
                },
                onCancel = {
                    scope.launch(Dispatchers.IO) {
                        sendCalibrationCommand("cancel")
                    }
                }
            )
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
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
                    navigationIcon = {
                        LuminaBackButton(
                            onBack = onBack,
                            contentDescription = stringResource(R.string.setup_back)
                        )
                    },
                    title = {
                        Text(
                            text = localizedLabel("Baterai", "Battery"),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    actions = {
                        IconButton(onClick = { showGuideSheet = true }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                                contentDescription = localizedLabel("Panduan fitur", "Feature guide"),
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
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
                bottom = bottomPadding,
                start = 16.dp,
                end = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "battery_reactive_visual") {
                ReactiveChargeVisual(
                    snapshot = liveSnapshot,
                    isPausedAtLimit = isPausedAtLimit
                )
            }

            if (isUnsupported) {
                item(key = "unsupported_callout") {
                    val titleText = if (supportState == ChargeSupportState.UNSUPPORTED_DEVICE) {
                        localizedLabel("Khusus perangkat Xiaomi", "Xiaomi devices only")
                    } else {
                        localizedLabel("Node kontrol pengisian tidak ditemukan", "Charge control node not found")
                    }
                    val descText = if (supportState == ChargeSupportState.UNSUPPORTED_DEVICE) {
                        localizedLabel(
                            "Batas pengisian otomatis hanya didukung pada perangkat Xiaomi, Redmi, dan POCO.",
                            "Automatic charge cut-off is exclusively supported on Xiaomi, Redmi, and POCO devices."
                        )
                    } else {
                        localizedLabel(
                            "Kernel perangkat ini tidak menyediakan jalur sysfs kontrol pengisian yang didukung.",
                            "This device kernel does not expose a supported charge control sysfs node."
                        )
                    }

                    BatteryWarningBanner(
                        title = titleText,
                        description = descText
                    )
                }
            }

            if (isDaemonOffline) {
                item(key = "daemon_status_callout") {
                    val isDisabled = liveSnapshot.daemonState == DaemonRunState.DISABLED
                    val titleText = if (isDisabled) {
                        localizedLabel("Daemon luminad dinonaktifkan", "luminad daemon disabled")
                    } else {
                        localizedLabel("Daemon luminad tidak berjalan", "luminad daemon not running")
                    }
                    val descText = if (isDisabled) {
                        localizedLabel(
                            "Flag daemon.disabled aktif sehingga batas pengisian tidak memutus arus. Aktifkan lagi daemon dari Beranda.",
                            "daemon.disabled is active so charge cut-off will not trigger. Re-enable the daemon from Home."
                        )
                    } else {
                        localizedLabel(
                            "Proses luminad tidak aktif di latar belakang. Cut charging tidak bekerja sebelum daemon berjalan lagi.",
                            "luminad is not running in the background. Charge cut-off stays inactive until the daemon restarts."
                        )
                    }

                    BatteryWarningBanner(
                        title = titleText,
                        description = descText
                    )
                }
            }

            item(key = "smart_charge_controls") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    BatterySectionHeader(
                        title = localizedLabel("Kontrol Pengisian", "Charge Control")
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (isUnsupported) {
                                    Modifier.semantics(mergeDescendants = true) { disabled() }
                                } else {
                                    Modifier
                                }
                            ),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = connectedContainerShape(index = 0, count = 2),
                            color = controlCardBg
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer { alpha = controlContentAlpha }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(limitIconBg),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Bolt,
                                                contentDescription = null,
                                                tint = limitIconTint,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }

                                        Text(
                                            text = localizedLabel("Batas Pengisian", "Charge Limit"),
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                                            ),
                                            color = scheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(10.dp))

                                    Box(
                                        modifier = Modifier
                                            .graphicsLayer {
                                                scaleX = pillScale
                                                scaleY = pillScale
                                            }
                                            .clip(CircleShape)
                                            .background(pillContainerColor)
                                            .padding(horizontal = 12.dp, vertical = 5.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        OdometerNumber(
                                            value = "$targetInt%",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = pillContentColor
                                        )
                                    }
                                }

                                Slider(
                                    value = targetPercent,
                                    onValueChange = { raw ->
                                        if (!isSupported) return@Slider
                                        val snappedInt = snapChargeTarget(raw)
                                        val snapped = snappedInt.toFloat()
                                        sliderHaptics(snapped, SLIDER_MIN_PERCENT..SLIDER_MAX_PERCENT, SLIDER_STEP_COUNT)
                                        if (targetPercent != snapped) {
                                            targetPercent = snapped
                                            BatteryUiCache.scheduleSaveLimit(snappedInt, immediate = false)
                                        }
                                    },
                                    onValueChangeFinished = {
                                        if (!isSupported) return@Slider
                                        val snapped = snapChargeTarget(targetPercent)
                                        targetPercent = snapped.toFloat()
                                        BatteryUiCache.scheduleSaveLimit(snapped, immediate = true)
                                    },
                                    valueRange = SLIDER_MIN_PERCENT..SLIDER_MAX_PERCENT,
                                    steps = SLIDER_STEP_COUNT,
                                    enabled = isSupported,
                                    colors = SliderDefaults.colors(
                                        disabledThumbColor = scheme.onSurface.copy(alpha = 0.28f),
                                        disabledActiveTrackColor = scheme.onSurface.copy(alpha = 0.22f),
                                        disabledInactiveTrackColor = scheme.onSurface.copy(alpha = 0.12f),
                                        disabledActiveTickColor = Color.Transparent,
                                        disabledInactiveTickColor = Color.Transparent
                                    )
                                )
                            }
                        }

                        val methodName = friendlyNodeName(nodePath)
                        val modeTag = modeBadgeLabel(switchMode)
                        val nodeSubtitle = when {
                            calibrationSnapshot.isRunning -> localizedLabel(
                                "Mengkalibrasi (${calibrationSnapshot.step}/${calibrationSnapshot.total.coerceAtLeast(1)})...",
                                "Calibrating (${calibrationSnapshot.step}/${calibrationSnapshot.total.coerceAtLeast(1)})..."
                            )
                            supportState == ChargeSupportState.CHECKING -> localizedLabel(
                                "Memeriksa perangkat & node pengisian...",
                                "Checking device & charge node..."
                            )
                            supportState == ChargeSupportState.SUPPORTED -> "$methodName • $modeTag"
                            supportState == ChargeSupportState.UNSUPPORTED_DEVICE -> localizedLabel(
                                "Tidak tersedia (Bukan perangkat Xiaomi)",
                                "Unavailable (Non-Xiaomi device)"
                            )
                            else -> localizedLabel(
                                "Jalur kontrol pengisian tidak ada di kernel",
                                "Charge control path missing in kernel"
                            )
                        }

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (isSupported) {
                                        Modifier.clickable { showCalibrateSheet = true }
                                    } else {
                                        Modifier
                                    }
                                ),
                            shape = connectedContainerShape(index = 1, count = 2),
                            color = controlCardBg
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer { alpha = controlContentAlpha }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (isSupported) {
                                                scheme.primary.copy(alpha = 0.14f)
                                            } else {
                                                scheme.onSurface.copy(alpha = 0.08f)
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isSupported) {
                                            Icons.Rounded.Verified
                                        } else {
                                            Icons.Rounded.ErrorOutline
                                        },
                                        contentDescription = null,
                                        tint = if (isSupported) scheme.primary else scheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = localizedLabel("Metode Pemutus Arus", "Charge Cut-off Method"),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                                        ),
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = nodeSubtitle,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontWeight = if (isSupported) FontWeight.SemiBold else FontWeight.Normal,
                                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                                        ),
                                        color = if (isSupported) scheme.primary else scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isSupported) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (calibrationSnapshot.isRunning) {
                                                    scheme.tertiaryContainer
                                                } else {
                                                    scheme.surfaceContainerHighest
                                                }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Tune,
                                            contentDescription = localizedLabel("Kalibrasi", "Calibrate"),
                                            tint = if (calibrationSnapshot.isRunning) {
                                                scheme.onTertiaryContainer
                                            } else {
                                                scheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "battery_fast_charging_card") {
                val fcActiveNow = fastChargeEnabled && liveSnapshot.fastChargeState == "active"
                val fcHeldNow = fastChargeEnabled && liveSnapshot.fastChargeState == "paused"
                val fcIconBg by animateColorAsState(
                    targetValue = if (fastChargeEnabled) {
                        scheme.primary.copy(alpha = 0.16f)
                    } else {
                        scheme.surfaceContainerHighest
                    },
                    animationSpec = tween(220),
                    label = "fcIconBg"
                )
                val fcIconTint by animateColorAsState(
                    targetValue = if (fastChargeEnabled) {
                        scheme.primary
                    } else {
                        scheme.onSurfaceVariant
                    },
                    animationSpec = tween(220),
                    label = "fcIconTint"
                )

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (isUnsupported) {
                                Modifier.semantics(mergeDescendants = true) { disabled() }
                            } else {
                                Modifier
                            }
                        )
                        .then(
                            if (isSupported) {
                                Modifier.clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    val next = !fastChargeEnabled
                                    fastChargeEnabled = next
                                    BatteryUiCache.saveFastCharge(next)
                                }
                            } else {
                                Modifier
                            }
                        ),
                    shape = RoundedCornerShape(LocalCornerRadius.current),
                    color = controlCardBg
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { alpha = controlContentAlpha }
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(fcIconBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Speed,
                                    contentDescription = null,
                                    tint = fcIconTint,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Fast Charging",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                                    ),
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                if (fcActiveNow || fcHeldNow) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(
                                                if (fcActiveNow) {
                                                    scheme.primary.copy(alpha = 0.16f)
                                                } else {
                                                    scheme.tertiary.copy(alpha = 0.16f)
                                                }
                                            )
                                            .padding(horizontal = 8.dp, vertical = 2.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (fcActiveNow) {
                                                localizedLabel("Aktif", "Active")
                                            } else {
                                                localizedLabel("Ditahan", "Held")
                                            },
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                                            ),
                                            color = if (fcActiveNow) scheme.primary else scheme.tertiary,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }

                            Switch(
                                checked = fastChargeEnabled,
                                onCheckedChange = { checked ->
                                    if (!isSupported) return@Switch
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    fastChargeEnabled = checked
                                    BatteryUiCache.saveFastCharge(checked)
                                },
                                enabled = isSupported,
                                thumbContent = {
                                    Icon(
                                        imageVector = if (fastChargeEnabled) {
                                            Icons.Rounded.Check
                                        } else {
                                            Icons.Rounded.Close
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(SwitchDefaults.IconSize)
                                    )
                                }
                            )
                        }

                        Text(
                            text = localizedLabel(
                                "Memaksimalkan kecepatan pengisian sesuai kemampuan perangkat, bukan melebihi kapasitas bawaannya. Perangkat akan lebih panas saat mengisi daya.",
                                "Maximizes charging speed up to your device's rated hardware capability, not beyond it. The device will run hotter while charging."
                            ),
                            style = MaterialTheme.typography.bodySmall.copy(
                                lineHeight = 18.sp
                            ),
                            color = scheme.onSurfaceVariant
                        )
                    }
                }
            }

            item(key = "battery_live_wattage_sparkline") {
                LiveWattageSparklineCard(
                    snapshot = liveSnapshot,
                    liveWatts = liveWatts,
                    wattHistory = wattHistory,
                    isPausedAtLimit = isPausedAtLimit
                )
            }
        }
    }
}

@Composable
private fun ChargeCalibrationSheetContent(
    liveSnapshot: BatteryLiveSnapshot,
    calibration: CalibrationSnapshot,
    activeNodePath: String?,
    activeMode: String,
    isDaemonOffline: Boolean,
    onStart: () -> Unit,
    onCancel: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val canStart = liveSnapshot.isPlugged && liveSnapshot.percent < 95 && !isDaemonOffline
    var showDetails by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = localizedLabel("Kalibrasi Pemutus Arus", "Charge Switch Calibration"),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = scheme.onSurface
            )
            Text(
                text = localizedLabel(
                    "Mencari metode paling stabil untuk menahan arus pada charger yang sedang terpasang.",
                    "Finds the most reliable cut-off method for the currently connected charger."
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant
            )
        }

        if (calibration.isRunning) {
            val phaseLabel = when (calibration.phase) {
                "sampling_baseline" -> localizedLabel("Mengukur arus dasar...", "Measuring baseline current...")
                "fast_fail" -> localizedLabel("Memeriksa respons kernel...", "Checking kernel response...")
                "trend_check" -> localizedLabel("Memantau penurunan arus...", "Monitoring current drop...")
                "settling" -> localizedLabel("Menunggu arus mencapai 0 mA...", "Waiting for current to settle...")
                "recovering" -> localizedLabel("Memulihkan arus...", "Recovering current...")
                else -> localizedLabel("Mengkalibrasi...", "Calibrating...")
            }
            val currentName = if (!calibration.node.isNullOrBlank()) {
                friendlyNodeName(calibration.node, calibration.label)
            } else {
                localizedLabel("Persiapan", "Pre-check")
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = scheme.surfaceContainerHigh
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = currentName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        val stepText = if (calibration.step > 0 && calibration.total > 0) {
                            "${calibration.step}/${calibration.total} • ${calibration.elapsedSec}s"
                        } else {
                            "${calibration.elapsedSec}s"
                        }
                        Text(
                            text = stepText,
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = scheme.primary
                        )
                    }

                    if (calibration.state == "testing" && calibration.maxSec > 0) {
                        val frac = (calibration.elapsedSec.toFloat() / calibration.maxSec.toFloat()).coerceIn(0f, 1f)
                        LinearProgressIndicator(
                            progress = { frac },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = phaseLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        val flowText = if (calibration.baselineMa > 0) {
                            "${calibration.baselineMa} → ${calibration.liveMa.coerceAtLeast(0)} mA"
                        } else {
                            "${calibration.liveMa.coerceAtLeast(0)} mA"
                        }
                        Text(
                            text = flowText,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = scheme.onSurface
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = CircleShape
            ) {
                Text(localizedLabel("Batalkan", "Cancel"))
            }
        } else {
            if (!canStart) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    color = scheme.surfaceContainerHigh
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CalibrationCheckRow(
                            label = localizedLabel("Charger terhubung", "Charger connected"),
                            ok = liveSnapshot.isPlugged
                        )
                        CalibrationCheckRow(
                            label = localizedLabel(
                                "Baterai di bawah 95% (${liveSnapshot.percent}%)",
                                "Battery below 95% (${liveSnapshot.percent}%)"
                            ),
                            ok = liveSnapshot.percent < 95
                        )
                        CalibrationCheckRow(
                            label = localizedLabel("Daemon luminad aktif", "luminad daemon active"),
                            ok = !isDaemonOffline
                        )
                    }
                }
            }

            if (calibration.state == "failed" && !calibration.error.isNullOrBlank()) {
                BatteryWarningBanner(
                    title = localizedLabel("Kalibrasi gagal", "Calibration failed"),
                    description = localizeCalibrationError(calibration.error)
                )
            } else {
                val heroPath = if (calibration.state == "done" && !calibration.winnerNode.isNullOrBlank()) {
                    calibration.winnerNode
                } else {
                    activeNodePath
                }
                val heroMode = if (calibration.state == "done" && !calibration.winnerMode.isNullOrBlank()) {
                    calibration.winnerMode
                } else {
                    activeMode
                }
                val heroName = friendlyNodeName(heroPath, calibration.winnerLabel)
                val isVerifiedDone = calibration.state == "done" && !calibration.winnerNode.isNullOrBlank()

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    color = if (isVerifiedDone) {
                        scheme.primaryContainer.copy(alpha = 0.55f)
                    } else {
                        scheme.surfaceContainerHigh
                    }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(scheme.primary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = heroName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isVerifiedDone) scheme.onPrimaryContainer else scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (heroMode == "bypass") {
                                    localizedLabel(
                                        "Mode Bypass • Arus baterai 0 mA",
                                        "Bypass Mode • 0 mA battery draw"
                                    )
                                } else {
                                    localizedLabel(
                                        "Mode Cut • Memutus daya USB",
                                        "Cut Mode • Suspends USB input"
                                    )
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isVerifiedDone) {
                                    scheme.onPrimaryContainer.copy(alpha = 0.82f)
                                } else {
                                    scheme.onSurfaceVariant
                                }
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (isVerifiedDone) {
                                        scheme.primary.copy(alpha = 0.16f)
                                    } else {
                                        scheme.surfaceContainerHighest
                                    }
                                )
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = modeBadgeLabel(heroMode),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isVerifiedDone) scheme.primary else scheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (calibration.results.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (showDetails) {
                            localizedLabel("Sembunyikan detail uji", "Hide test details")
                        } else {
                            localizedLabel(
                                "Lihat detail uji (${calibration.results.size})",
                                "View test details (${calibration.results.size})"
                            )
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showDetails = !showDetails }
                            .padding(vertical = 2.dp, horizontal = 4.dp)
                    )

                    if (showDetails) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            color = scheme.surfaceContainerHigh
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                calibration.results.forEachIndexed { index, item ->
                                    val passed = item.outcome == "passed"
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = friendlyNodeName(item.node, item.label),
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = scheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${localizeCalibrationReason(item.reason)} • ${item.elapsedSec}s",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = scheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = if (passed) {
                                                localizedLabel("Lolos", "Passed")
                                            } else {
                                                localizedLabel("Gagal", "Failed")
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (passed) scheme.primary else scheme.error
                                        )
                                    }
                                    if (index < calibration.results.lastIndex) {
                                        HorizontalDivider(
                                            thickness = 1.dp,
                                            color = scheme.outlineVariant.copy(alpha = 0.25f),
                                            modifier = Modifier.padding(horizontal = 16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = onStart,
                enabled = canStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = CircleShape
            ) {
                Text(
                    text = if (calibration.state == "done") {
                        localizedLabel("Kalibrasi Ulang", "Recalibrate")
                    } else {
                        localizedLabel("Mulai Kalibrasi", "Start Calibration")
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun CalibrationCheckRow(
    label: String,
    ok: Boolean
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
            contentDescription = null,
            tint = if (ok) scheme.primary else scheme.error,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (ok) scheme.onSurface else scheme.onSurfaceVariant
        )
    }
}

private fun localizeCalibrationReason(reason: String): String {
    return when (reason) {
        "current_stopped" -> localizedLabel("Arus berhenti", "Current stopped")
        "write_rejected" -> localizedLabel("Ditolak kernel", "Rejected by kernel")
        "kernel_reverted" -> localizedLabel("Direset ulang kernel", "Reverted by kernel")
        "no_current_drop" -> localizedLabel("Arus tidak turun", "Current did not drop")
        "timeout_leak" -> localizedLabel("Arus masih bocor (15s)", "Current still flowing (15s)")
        else -> reason
    }
}

private fun localizeCalibrationError(error: String): String {
    return when (error) {
        "UNPLUGGED" -> localizedLabel(
            "Colokkan charger terlebih dahulu sebelum memulai kalibrasi.",
            "Plug in a charger before starting calibration."
        )
        "UNPLUGGED_MID_TEST" -> localizedLabel(
            "Kabel charger terlepas di tengah pengujian.",
            "Charger cable was unplugged during calibration."
        )
        "SOC_TOO_HIGH" -> localizedLabel(
            "Kapasitas baterai terlalu penuh (>= 95%). Uji saat baterai di bawah 95%.",
            "Battery level is too high (>= 95%). Run calibration below 95%."
        )
        "NOT_CHARGING" -> localizedLabel(
            "Status baterai tidak sedang mengisi daya.",
            "Battery is not actively charging."
        )
        "LOW_BASELINE_CURRENT" -> localizedLabel(
            "Arus masuk awal terlalu kecil (< 300 mA) untuk diukur secara akurat.",
            "Initial charging current is too low (< 300 mA) for reliable measurement."
        )
        "NO_CANDIDATES", "NO_EFFECTIVE_SWITCH" -> localizedLabel(
            "Tidak ditemukan node pemutus arus yang efektif pada kernel dan charger saat ini.",
            "No effective charge cut-off node was found for this kernel and charger."
        )
        else -> error
    }
}

@Composable
private fun BatteryGuideSheetContent() {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(bottom = 32.dp)
    ) {
        Text(
            text = localizedLabel("Panduan Baterai", "Battery Guide"),
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Bold
            ),
            color = scheme.onSurface
        )

        Spacer(modifier = Modifier.height(14.dp))

        HorizontalDivider(
            thickness = 1.dp,
            color = scheme.outlineVariant.copy(alpha = 0.28f)
        )

        Spacer(modifier = Modifier.height(20.dp))

        Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
            BatteryGuideSection(
                title = localizedLabel("Batas Pengisian", "Charge Limit"),
                subtitle = localizedLabel("Cara kerja", "How it works"),
                items = listOf(
                    localizedLabel(
                        "Geser antara 20%–90% untuk mengatur batas pengisian, atau ke 100% untuk menonaktifkannya.",
                        "Slide between 20%–90% to set a charge limit, or to 100% to disable it."
                    ),
                    localizedLabel(
                        "Saat mencapai target, luminad menahan arus melalui input_suspend atau constant_charge_current (mode Bypass pada HyperCharge/PD).",
                        "At your target, luminad halts charging via input_suspend or constant_charge_current (Bypass mode on HyperCharge/PD)."
                    ),
                    localizedLabel(
                        "Pengisian berlanjut saat baterai turun 5% di bawah target (misalnya 90% ke 85%) agar tidak terus terputus dan tersambung.",
                        "Charging resumes after a 5% drop below target (e.g. 90% to 85%) to avoid repeated on/off cycling."
                    )
                )
            )

            BatteryGuideSection(
                title = "Fast Charging",
                subtitle = localizedLabel("Cara kerja", "How it works"),
                items = listOf(
                    localizedLabel(
                        "Hanya aktif ketika charger terhubung dan status baterai sedang mengisi daya, sehingga thermal tetap normal saat perangkat tidak dicas.",
                        "Only activates while a charger is connected and actively charging, keeping thermal management normal during regular use."
                    ),
                    localizedLabel(
                        "Melepas batasan thermal pengisian (charge_control_limit, charger-cooler, dan service thermal aktif) agar arus masuk maksimal sesuai kemampuan charger.",
                        "Lifts charging thermal throttling (charge_control_limit, charger-cooler, and active thermal services) to maximize power delivery."
                    ),
                    localizedLabel(
                        "Otomatis berhenti dan memulihkan layanan thermal saat kabel dicabut, baterai penuh, batas pengisian tercapai, atau saat kalibrasi berjalan.",
                        "Automatically stops and restores thermal services when unplugged, full, at the charge limit, or during calibration."
                    )
                )
            )

            BatteryGuideSection(
                title = localizedLabel("Kalibrasi Otomatis", "Auto Calibration"),
                subtitle = localizedLabel("Rekomendasi", "Recommendation"),
                items = listOf(
                    localizedLabel(
                        "Jalankan Kalibrasi saat charger harian terpasang dan baterai di bawah 95% agar daemon mengunci node tercepat yang memutus arus hingga 0 mA.",
                        "Run Calibration with your regular charger plugged in below 95% so the daemon locks the fastest node that brings current to 0 mA."
                    ),
                    localizedLabel(
                        "Pada mode Bypass (constant_charge_current), ikon petir sistem tetap menyala karena VBUS aktif menyuplai daya perangkat, tetapi arus masuk ke sel baterai berhenti di 0 mA.",
                        "In Bypass mode (constant_charge_current), the system charging icon stays on because VBUS powers the device, while battery cell current drops to 0 mA."
                    )
                )
            )

            BatteryGuideSection(
                title = localizedLabel("Daya Pengisian", "Charging Power"),
                subtitle = localizedLabel("Status", "Status"),
                items = listOf(
                    localizedLabel(
                        "Aktif: daya sedang mengalir masuk ke baterai.",
                        "Active: power is flowing into the battery."
                    ),
                    localizedLabel(
                        "Terputus / Bypass: arus ke sel baterai ditahan pada batas target.",
                        "Cut-off / Bypass: current into the battery cell is held at your target limit."
                    ),
                    localizedLabel(
                        "Siaga / Baterai: kabel terpasang tanpa arus masuk, atau perangkat sedang menggunakan daya baterai.",
                        "Standby / Idle: cable attached with no draw, or running on battery power."
                    )
                )
            )
        }
    }
}

@Composable
private fun BatteryGuideSection(
    title: String,
    subtitle: String,
    items: List<String>
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.SemiBold
            ),
            color = scheme.onSurface
        )
        Text(
            text = "• $subtitle",
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.Medium
            ),
            color = scheme.onSurfaceVariant
        )
        Column(
            modifier = Modifier.padding(start = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items.forEach { bullet ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant.copy(alpha = 0.85f)
                    )
                    Text(
                        text = bullet,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Normal,
                            lineHeight = 20.sp
                        ),
                        color = scheme.onSurfaceVariant.copy(alpha = 0.88f),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun BatteryWarningBanner(
    title: String,
    description: String
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(LocalCornerRadius.current),
        color = scheme.errorContainer.copy(alpha = 0.82f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(scheme.onErrorContainer.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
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
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onErrorContainer
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onErrorContainer.copy(alpha = 0.88f)
                )
            }
        }
    }
}

@Composable
private fun LiveWattageSparklineCard(
    snapshot: BatteryLiveSnapshot,
    liveWatts: Float,
    wattHistory: List<Float>,
    isPausedAtLimit: Boolean
) {
    val scheme = MaterialTheme.colorScheme
    val isFlowing = snapshot.isCharging && !isPausedAtLimit && liveWatts > 0.05f

    val waveAccent by animateColorAsState(
        targetValue = when {
            isPausedAtLimit -> scheme.tertiary
            isFlowing -> scheme.primary
            snapshot.isPlugged -> scheme.secondary
            else -> scheme.outline
        },
        animationSpec = tween(260),
        label = "wattSparklineAccent"
    )

    val statusText = when {
        isPausedAtLimit && snapshot.runtimeMode == "bypass" -> localizedLabel("Bypass", "Bypass")
        isPausedAtLimit -> localizedLabel("Terputus", "Cut-off")
        isFlowing -> localizedLabel("Aktif", "Active")
        snapshot.isPlugged -> localizedLabel("Siaga", "Standby")
        else -> localizedLabel("Baterai", "Idle")
    }

    val badgeBg by animateColorAsState(
        targetValue = when {
            isPausedAtLimit -> scheme.tertiary.copy(alpha = 0.16f)
            isFlowing -> scheme.primary.copy(alpha = 0.16f)
            else -> scheme.surfaceContainerHighest
        },
        animationSpec = tween(220),
        label = "wattBadgeBg"
    )

    val badgeFg by animateColorAsState(
        targetValue = when {
            isPausedAtLimit -> scheme.tertiary
            isFlowing -> scheme.primary
            else -> scheme.onSurfaceVariant
        },
        animationSpec = tween(220),
        label = "wattBadgeFg"
    )

    val displayedWattsText = String.format(Locale.US, "%.1f W", liveWatts)
    val displayedMa = if (snapshot.isCharging && !isPausedAtLimit) snapshot.currentMa else 0

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LocalCornerRadius.current))
            .background(scheme.surfaceContainerLow)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(waveAccent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ShowChart,
                        contentDescription = null,
                        tint = waveAccent,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = localizedLabel("Daya Pengisian", "Charging Power"),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        color = scheme.onSurface
                    )
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(badgeBg)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            ),
                            color = badgeFg,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            OdometerNumber(
                value = displayedWattsText,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = if (isFlowing || isPausedAtLimit) waveAccent else scheme.onSurface
            )
        }

        val gridColor = scheme.outlineVariant.copy(alpha = 0.35f)
        val samples = wattHistory.toList()
        val peakSample = (samples.maxOrNull() ?: 0f).coerceAtLeast(10f)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(88.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(scheme.surfaceContainer)
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val topPad = 4.dp.toPx()
                val bottomPad = 4.dp.toPx()
                val usableH = (h - topPad - bottomPad).coerceAtLeast(1f)

                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()), 0f)
                for (row in 0..2) {
                    val gy = topPad + (usableH * row / 2f)
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, gy),
                        end = Offset(w, gy),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = if (row == 2) null else dashEffect
                    )
                }

                if (samples.size >= 2) {
                    val stepX = w / (samples.size - 1).toFloat()
                    val points = samples.mapIndexed { idx, value ->
                        val norm = (value / peakSample).coerceIn(0f, 1f)
                        val px = idx * stepX
                        val py = topPad + usableH * (1f - norm)
                        Offset(px, py)
                    }

                    val linePath = Path().apply {
                        moveTo(points.first().x, points.first().y)
                        for (i in 0 until points.lastIndex) {
                            val p0 = points[i]
                            val p1 = points[i + 1]
                            val midX = (p0.x + p1.x) * 0.5f
                            cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                        }
                    }

                    val fillPath = Path().apply {
                        addPath(linePath)
                        lineTo(points.last().x, topPad + usableH)
                        lineTo(points.first().x, topPad + usableH)
                        close()
                    }

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                waveAccent.copy(alpha = if (isFlowing) 0.26f else 0.14f),
                                waveAccent.copy(alpha = 0.0f)
                            ),
                            startY = topPad,
                            endY = topPad + usableH
                        )
                    )

                    drawPath(
                        path = linePath,
                        color = waveAccent,
                        style = Stroke(
                            width = 2.4.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )

                    val tip = points.last()
                    drawCircle(
                        color = waveAccent.copy(alpha = 0.24f),
                        radius = 6.5.dp.toPx(),
                        center = tip
                    )
                    drawCircle(
                        color = waveAccent,
                        radius = 3.2.dp.toPx(),
                        center = tip
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TelemetryMetricPill(
                label = localizedLabel("Tegangan", "Voltage"),
                value = if (snapshot.voltageV > 0f) {
                    String.format(Locale.US, "%.2f V", snapshot.voltageV)
                } else {
                    "—"
                },
                modifier = Modifier.weight(1f)
            )
            TelemetryMetricPill(
                label = localizedLabel("Arus Masuk", "Input"),
                value = "$displayedMa mA",
                modifier = Modifier.weight(1f)
            )
            TelemetryMetricPill(
                label = localizedLabel("Suhu", "Temp"),
                value = if (snapshot.tempC > 0f) {
                    String.format(Locale.US, "%.1f°C", snapshot.tempC)
                } else {
                    "—"
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun TelemetryMetricPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(scheme.surfaceContainer)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = scheme.onSurface,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun ReactiveChargeVisual(
    snapshot: BatteryLiveSnapshot,
    isPausedAtLimit: Boolean
) {
    val scheme = MaterialTheme.colorScheme
    val isFlowing = snapshot.isCharging && !isPausedAtLimit
    val isConnected = snapshot.isPlugged || isPausedAtLimit

    val plugEngage by animateFloatAsState(
        targetValue = if (isConnected) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.74f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "usbPlugEngage"
    )

    val switchOpen by animateFloatAsState(
        targetValue = if (isPausedAtLimit) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "inputSuspendSwitch"
    )

    val animatedCellRatio by animateFloatAsState(
        targetValue = (snapshot.percent / 100f).coerceIn(0.06f, 1f),
        animationSpec = spring(
            dampingRatio = 0.82f,
            stiffness = Spring.StiffnessLow
        ),
        label = "reactiveCellFill"
    )

    val sourceAccent by animateColorAsState(
        targetValue = when {
            isPausedAtLimit -> scheme.tertiary
            isFlowing -> scheme.primary
            isConnected -> scheme.secondary
            else -> scheme.outlineVariant
        },
        animationSpec = tween(260),
        label = "sourceAccent"
    )

    val loadCableColor by animateColorAsState(
        targetValue = when {
            isPausedAtLimit -> scheme.outlineVariant.copy(alpha = 0.52f)
            isFlowing -> scheme.primary
            isConnected -> scheme.secondary
            else -> scheme.outlineVariant.copy(alpha = 0.65f)
        },
        animationSpec = tween(260),
        label = "loadCableColor"
    )

    val phoneFrameColor by animateColorAsState(
        targetValue = when {
            isPausedAtLimit -> scheme.tertiary
            isFlowing -> scheme.primary
            isConnected -> scheme.secondary
            else -> scheme.onSurfaceVariant.copy(alpha = 0.72f)
        },
        animationSpec = tween(260),
        label = "phoneFrameColor"
    )

    val chargeFlowPhase = if (isFlowing) {
        val infiniteTransition = rememberInfiniteTransition(label = "cableEnergyTransition")
        val phase by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1550, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "cableEnergyPhase"
        )
        phase
    } else {
        0f
    }

    val cutoffBreath = if (isPausedAtLimit) {
        val infiniteTransition = rememberInfiniteTransition(label = "cutoffSwitchBreath")
        val breath by infiniteTransition.animateFloat(
            initialValue = 0.16f,
            targetValue = 0.48f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1150, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "cutoffBreathAlpha"
        )
        breath
    } else {
        0f
    }

    val bgColor = scheme.background
    val outlineSubtle = scheme.outlineVariant

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(232.dp)
            .padding(vertical = 4.dp)
    ) {
        val virtualW = 340f
        val virtualH = 226f
        val u = minOf(size.width / virtualW, size.height / virtualH)
        val ox = (size.width - virtualW * u) * 0.5f
        val oy = (size.height - virtualH * u) * 0.5f

        fun vx(x: Float) = ox + x * u
        fun vy(y: Float) = oy + y * u
        fun vs(v: Float) = v * u
        fun pt(x: Float, y: Float) = Offset(vx(x), vy(y))

        val phoneLeft = 18f
        val phoneTop = 10f
        val phoneW = 84f
        val phoneH = 142f
        val phoneCx = phoneLeft + phoneW * 0.5f
        val phoneBottom = phoneTop + phoneH

        val detachGap = (1f - plugEngage) * 12f
        val plugTop = phoneBottom + detachGap
        val plugW = 20f
        val plugH = 18f
        val plugLeft = phoneCx - plugW * 0.5f

        val collarW = 12f
        val collarH = 6f
        val collarLeft = phoneCx - collarW * 0.5f
        val collarTop = plugTop + plugH
        val cablePlugY = collarTop + collarH

        val switchLeft = 136f
        val switchTop = 40f
        val switchW = 68f
        val switchH = 50f
        val switchRight = switchLeft + switchW
        val switchCy = 68f
        val leftTermX = 153f
        val rightTermX = 187f

        val chargerLeft = 248f
        val chargerTop = 114f
        val chargerW = 54f
        val chargerH = 48f
        val chargerRight = chargerLeft + chargerW
        val chargerCy = chargerTop + chargerH * 0.5f
        val bootLeft = chargerLeft - 10f

        val sourcePoints = listOf(
            pt(bootLeft, chargerCy),
            pt(222f, chargerCy),
            pt(222f, switchCy),
            pt(switchRight, switchCy)
        )
        val loadPoints = listOf(
            pt(switchLeft, switchCy),
            pt(120f, switchCy),
            pt(120f, 212f),
            pt(phoneCx, 212f),
            pt(phoneCx, cablePlugY)
        )
        val fullFlowPoints = listOf(
            pt(bootLeft, chargerCy),
            pt(222f, chargerCy),
            pt(222f, switchCy),
            pt(120f, switchCy),
            pt(120f, 212f),
            pt(phoneCx, 212f),
            pt(phoneCx, cablePlugY)
        )

        val cornerRadiusPx = vs(10f)
        val sourceCablePath = buildRoundedPolyline(sourcePoints, cornerRadiusPx)
        val loadCablePath = buildRoundedPolyline(loadPoints, cornerRadiusPx)
        val cableStroke = vs(3.8f)

        drawPath(
            path = sourceCablePath,
            color = if (isFlowing) {
                sourceAccent.copy(alpha = 0.28f)
            } else if (isPausedAtLimit) {
                sourceAccent.copy(alpha = 0.58f)
            } else {
                sourceAccent.copy(alpha = if (isConnected) 0.72f else 0.52f)
            },
            style = Stroke(width = cableStroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        drawPath(
            path = loadCablePath,
            color = if (isFlowing) {
                loadCableColor.copy(alpha = 0.28f)
            } else {
                loadCableColor.copy(alpha = if (isConnected && !isPausedAtLimit) 0.72f else 0.45f)
            },
            style = Stroke(width = cableStroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        if (isFlowing) {
            val fullFlowPath = buildRoundedPolyline(fullFlowPoints, cornerRadiusPx)
            val pathMeasure = PathMeasure()
            pathMeasure.setPath(fullFlowPath, false)
            val totalLen = pathMeasure.length
            if (totalLen > 1f) {
                val pulseSpan = totalLen * 0.22f
                for (idx in 0..2) {
                    val t = (chargeFlowPhase + idx / 3f) % 1f
                    val headDist = t * (totalLen + pulseSpan)
                    val tailDist = (headDist - pulseSpan).coerceAtLeast(0f)
                    val clampedHead = headDist.coerceAtMost(totalLen)
                    if (clampedHead > tailDist + 1f) {
                        val streakPath = Path()
                        if (pathMeasure.getSegment(tailDist, clampedHead, streakPath, true)) {
                            drawPath(
                                path = streakPath,
                                color = sourceAccent.copy(alpha = 0.24f),
                                style = Stroke(width = vs(9f), cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                            drawPath(
                                path = streakPath,
                                color = sourceAccent,
                                style = Stroke(width = cableStroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
                        if (headDist <= totalLen) {
                            drawCircle(
                                color = sourceAccent,
                                radius = vs(3.2f),
                                center = pathMeasure.getPosition(clampedHead)
                            )
                        }
                    }
                }
            }

            drawCircle(
                color = sourceAccent.copy(alpha = (1f - chargeFlowPhase) * 0.34f),
                radius = vs(8f + chargeFlowPhase * 15f),
                center = pt(phoneCx, phoneBottom)
            )
        }

        val prongW = vs(20f)
        val prongH = vs(5.8f)
        val prongColor = if (isConnected) sourceAccent.copy(alpha = 0.88f) else outlineSubtle.copy(alpha = 0.65f)
        drawRoundRect(
            color = prongColor,
            topLeft = pt(chargerRight - 1f, chargerTop + 9.5f),
            size = Size(prongW, prongH),
            cornerRadius = CornerRadius(vs(3f), vs(3f))
        )
        drawRoundRect(
            color = prongColor,
            topLeft = pt(chargerRight - 1f, chargerTop + chargerH - 15.3f),
            size = Size(prongW, prongH),
            cornerRadius = CornerRadius(vs(3f), vs(3f))
        )

        drawRoundRect(
            color = bgColor,
            topLeft = pt(bootLeft, chargerCy - 7f),
            size = Size(vs(11f), vs(14f)),
            cornerRadius = CornerRadius(vs(3.5f), vs(3.5f))
        )
        drawRoundRect(
            color = sourceAccent,
            topLeft = pt(bootLeft, chargerCy - 7f),
            size = Size(vs(11f), vs(14f)),
            cornerRadius = CornerRadius(vs(3.5f), vs(3.5f)),
            style = Stroke(width = vs(2f))
        )

        drawRoundRect(
            color = bgColor,
            topLeft = pt(chargerLeft, chargerTop),
            size = Size(vs(chargerW), vs(chargerH)),
            cornerRadius = CornerRadius(vs(12f), vs(12f))
        )
        drawRoundRect(
            color = sourceAccent.copy(alpha = if (isFlowing) 0.11f else 0.05f),
            topLeft = pt(chargerLeft, chargerTop),
            size = Size(vs(chargerW), vs(chargerH)),
            cornerRadius = CornerRadius(vs(12f), vs(12f))
        )
        drawRoundRect(
            color = sourceAccent,
            topLeft = pt(chargerLeft, chargerTop),
            size = Size(vs(chargerW), vs(chargerH)),
            cornerRadius = CornerRadius(vs(12f), vs(12f)),
            style = Stroke(width = vs(2.6f))
        )

        for (bar in 0..2) {
            val gx = chargerLeft + 12f + bar * 6.5f
            drawLine(
                color = sourceAccent.copy(alpha = 0.45f),
                start = pt(gx, chargerTop + 14f),
                end = pt(gx, chargerTop + chargerH - 14f),
                strokeWidth = vs(2f),
                cap = StrokeCap.Round
            )
        }

        if (isFlowing) {
            drawCircle(
                color = sourceAccent.copy(alpha = 0.28f),
                radius = vs(7.5f),
                center = pt(chargerRight - 13f, chargerCy)
            )
        }
        drawCircle(
            color = if (isFlowing || isPausedAtLimit) sourceAccent else outlineSubtle.copy(alpha = 0.65f),
            radius = vs(3.4f),
            center = pt(chargerRight - 13f, chargerCy)
        )

        val switchOutlineColor = if (isPausedAtLimit || isFlowing || isConnected) sourceAccent else outlineSubtle
        drawRoundRect(
            color = bgColor,
            topLeft = pt(switchLeft, switchTop),
            size = Size(vs(switchW), vs(switchH)),
            cornerRadius = CornerRadius(vs(13f), vs(13f))
        )
        drawRoundRect(
            color = switchOutlineColor.copy(alpha = if (isPausedAtLimit) 0.12f else 0.06f),
            topLeft = pt(switchLeft, switchTop),
            size = Size(vs(switchW), vs(switchH)),
            cornerRadius = CornerRadius(vs(13f), vs(13f))
        )
        drawRoundRect(
            color = switchOutlineColor,
            topLeft = pt(switchLeft, switchTop),
            size = Size(vs(switchW), vs(switchH)),
            cornerRadius = CornerRadius(vs(13f), vs(13f)),
            style = Stroke(width = vs(2.4f))
        )

        val sliderKnobW = 18f
        val sliderKnobX = switchLeft + 14f + switchOpen * (switchW - 28f - sliderKnobW)
        drawRoundRect(
            color = switchOutlineColor,
            topLeft = pt(sliderKnobX, switchTop - 4.5f),
            size = Size(vs(sliderKnobW), vs(5.5f)),
            cornerRadius = CornerRadius(vs(3f), vs(3f))
        )

        drawLine(
            color = sourceAccent,
            start = pt(switchRight, switchCy),
            end = pt(rightTermX, switchCy),
            strokeWidth = vs(2.6f),
            cap = StrokeCap.Round
        )
        drawLine(
            color = loadCableColor,
            start = pt(switchLeft, switchCy),
            end = pt(leftTermX, switchCy),
            strokeWidth = vs(2.6f),
            cap = StrokeCap.Round
        )

        val leverLen = rightTermX - leftTermX
        val openRad = (switchOpen * 34.0) * (PI / 180.0)
        val leverTipX = rightTermX - (cos(openRad) * leverLen).toFloat()
        val leverTipY = switchCy - (sin(openRad) * leverLen).toFloat()

        if (switchOpen > 0.05f) {
            drawCircle(
                color = sourceAccent.copy(alpha = cutoffBreath * switchOpen),
                radius = vs(16f * switchOpen),
                center = pt((leftTermX + rightTermX) * 0.5f, switchCy - 5f)
            )
        }

        drawLine(
            color = if (isPausedAtLimit) sourceAccent else if (isFlowing) sourceAccent else switchOutlineColor,
            start = pt(rightTermX, switchCy),
            end = pt(leverTipX, leverTipY),
            strokeWidth = vs(3.2f),
            cap = StrokeCap.Round
        )

        drawCircle(
            color = bgColor,
            radius = vs(4.2f),
            center = pt(rightTermX, switchCy)
        )
        drawCircle(
            color = sourceAccent,
            radius = vs(4.2f),
            center = pt(rightTermX, switchCy),
            style = Stroke(width = vs(2.2f))
        )

        drawCircle(
            color = bgColor,
            radius = vs(4.2f),
            center = pt(leftTermX, switchCy)
        )
        drawCircle(
            color = if (isPausedAtLimit) loadCableColor else sourceAccent,
            radius = vs(4.2f),
            center = pt(leftTermX, switchCy),
            style = Stroke(width = vs(2.2f))
        )

        val tongueW = 11f
        val tongueH = 6.5f
        drawRoundRect(
            color = loadCableColor.copy(alpha = 0.85f),
            topLeft = pt(phoneCx - tongueW * 0.5f, plugTop - tongueH + 1.5f),
            size = Size(vs(tongueW), vs(tongueH)),
            cornerRadius = CornerRadius(vs(2f), vs(2f))
        )

        drawRoundRect(
            color = bgColor,
            topLeft = pt(collarLeft, collarTop - 1f),
            size = Size(vs(collarW), vs(collarH + 1f)),
            cornerRadius = CornerRadius(vs(3f), vs(3f))
        )
        drawRoundRect(
            color = loadCableColor,
            topLeft = pt(collarLeft, collarTop - 1f),
            size = Size(vs(collarW), vs(collarH + 1f)),
            cornerRadius = CornerRadius(vs(3f), vs(3f)),
            style = Stroke(width = vs(2f))
        )

        drawRoundRect(
            color = bgColor,
            topLeft = pt(plugLeft, plugTop),
            size = Size(vs(plugW), vs(plugH)),
            cornerRadius = CornerRadius(vs(4.5f), vs(4.5f))
        )
        drawRoundRect(
            color = loadCableColor,
            topLeft = pt(plugLeft, plugTop),
            size = Size(vs(plugW), vs(plugH)),
            cornerRadius = CornerRadius(vs(4.5f), vs(4.5f)),
            style = Stroke(width = vs(2.2f))
        )
        for (grip in 1..2) {
            val gy = plugTop + plugH * grip / 3f
            drawLine(
                color = loadCableColor.copy(alpha = 0.65f),
                start = pt(plugLeft + 4.5f, gy),
                end = pt(plugLeft + plugW - 4.5f, gy),
                strokeWidth = vs(1.5f),
                cap = StrokeCap.Round
            )
        }

        drawRoundRect(
            color = bgColor,
            topLeft = pt(phoneLeft, phoneTop),
            size = Size(vs(phoneW), vs(phoneH)),
            cornerRadius = CornerRadius(vs(18f), vs(18f))
        )
        drawRoundRect(
            color = phoneFrameColor,
            topLeft = pt(phoneLeft, phoneTop),
            size = Size(vs(phoneW), vs(phoneH)),
            cornerRadius = CornerRadius(vs(18f), vs(18f)),
            style = Stroke(width = vs(2.8f))
        )

        drawLine(
            color = outlineSubtle.copy(alpha = 0.8f),
            start = pt(phoneCx - 10f, phoneTop + 9f),
            end = pt(phoneCx + 10f, phoneTop + 9f),
            strokeWidth = vs(2.6f),
            cap = StrokeCap.Round
        )

        val screenLeft = phoneLeft + 7f
        val screenTop = phoneTop + 18f
        val screenW = phoneW - 14f
        val screenH = phoneH - 26f
        val screenRadius = vs(11f)

        val screenClipPath = Path().apply {
            addRoundRect(
                RoundRect(
                    rect = Rect(
                        offset = pt(screenLeft, screenTop),
                        size = Size(vs(screenW), vs(screenH))
                    ),
                    cornerRadius = CornerRadius(screenRadius, screenRadius)
                )
            )
        }

        drawPath(
            path = screenClipPath,
            color = phoneFrameColor.copy(alpha = 0.08f)
        )

        clipPath(screenClipPath) {
            val fillH = screenH * animatedCellRatio
            val fillTop = screenTop + (screenH - fillH)
            drawRect(
                color = phoneFrameColor.copy(alpha = if (isFlowing) 0.25f else 0.16f),
                topLeft = pt(screenLeft, fillTop),
                size = Size(vs(screenW), vs(fillH))
            )
            drawLine(
                color = phoneFrameColor.copy(alpha = if (isFlowing) 0.55f else 0.32f),
                start = pt(screenLeft, fillTop),
                end = pt(screenLeft + screenW, fillTop),
                strokeWidth = vs(1.8f)
            )
        }

        val iconCy = screenTop + screenH * 0.5f
        if (isPausedAtLimit) {
            val barW = 4.5f
            val barH = 20f
            val barGap = 4.5f
            drawRoundRect(
                color = phoneFrameColor,
                topLeft = pt(phoneCx - barGap - barW, iconCy - barH * 0.5f),
                size = Size(vs(barW), vs(barH)),
                cornerRadius = CornerRadius(vs(2.5f), vs(2.5f))
            )
            drawRoundRect(
                color = phoneFrameColor,
                topLeft = pt(phoneCx + barGap, iconCy - barH * 0.5f),
                size = Size(vs(barW), vs(barH)),
                cornerRadius = CornerRadius(vs(2.5f), vs(2.5f))
            )
        } else {
            val boltPath = Path().apply {
                moveTo(vx(phoneCx + 3f), vy(iconCy - 17f))
                lineTo(vx(phoneCx - 9.5f), vy(iconCy + 1.5f))
                lineTo(vx(phoneCx - 1.5f), vy(iconCy + 1.5f))
                lineTo(vx(phoneCx - 3.5f), vy(iconCy + 17f))
                lineTo(vx(phoneCx + 9.5f), vy(iconCy - 1.5f))
                lineTo(vx(phoneCx + 1.5f), vy(iconCy - 1.5f))
                close()
            }
            drawPath(
                path = boltPath,
                color = if (isFlowing) phoneFrameColor else phoneFrameColor.copy(alpha = 0.52f)
            )
        }

        val portSlotHalf = 9.5f
        drawLine(
            color = if (isConnected && !isPausedAtLimit) loadCableColor else if (isPausedAtLimit) phoneFrameColor else outlineSubtle,
            start = pt(phoneCx - portSlotHalf, phoneBottom),
            end = pt(phoneCx + portSlotHalf, phoneBottom),
            strokeWidth = vs(3.4f),
            cap = StrokeCap.Round
        )
    }
}

private fun buildRoundedPolyline(points: List<Offset>, radius: Float): Path {
    val path = Path()
    if (points.isEmpty()) return path
    path.moveTo(points.first().x, points.first().y)
    if (points.size == 2) {
        path.lineTo(points[1].x, points[1].y)
        return path
    }
    for (i in 1 until points.lastIndex) {
        val prev = points[i - 1]
        val curr = points[i]
        val next = points[i + 1]
        val dx1 = prev.x - curr.x
        val dy1 = prev.y - curr.y
        val dx2 = next.x - curr.x
        val dy2 = next.y - curr.y
        val len1 = hypot(dx1, dy1)
        val len2 = hypot(dx2, dy2)
        if (len1 < 0.001f || len2 < 0.001f) {
            path.lineTo(curr.x, curr.y)
            continue
        }
        val r = minOf(radius, len1 * 0.45f, len2 * 0.45f)
        val startX = curr.x + (dx1 / len1) * r
        val startY = curr.y + (dy1 / len1) * r
        val endX = curr.x + (dx2 / len2) * r
        val endY = curr.y + (dy2 / len2) * r
        path.lineTo(startX, startY)
        val cp1x = startX + (curr.x - startX) * (2f / 3f)
        val cp1y = startY + (curr.y - startY) * (2f / 3f)
        val cp2x = endX + (curr.x - endX) * (2f / 3f)
        val cp2y = endY + (curr.y - endY) * (2f / 3f)
        path.cubicTo(cp1x, cp1y, cp2x, cp2y, endX, endY)
    }
    path.lineTo(points.last().x, points.last().y)
    return path
}

@Composable
private fun BatterySectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(
            fontWeight = FontWeight.SemiBold,
            platformStyle = PlatformTextStyle(includeFontPadding = false)
        ),
        color = MaterialTheme.colorScheme.primary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(
            start = 12.dp,
            end = 12.dp,
            top = 4.dp,
            bottom = 6.dp
        )
    )
}

private fun isXiaomiDevice(): Boolean {
    val buildFields = listOf(Build.BRAND, Build.MANUFACTURER, Build.PRODUCT, Build.DEVICE)
        .joinToString(" ")
        .lowercase(Locale.ROOT)
    if (buildFields.contains("xiaomi") || buildFields.contains("redmi") || buildFields.contains("poco")) {
        return true
    }
    val props = runSuCommand(
        "getprop ro.product.manufacturer; getprop ro.product.vendor.manufacturer"
    ).trim().lowercase(Locale.ROOT)
    if (props.contains("xiaomi") || props.contains("redmi") || props.contains("poco")) {
        return true
    }
    return runSuCommand("getprop ro.miui.ui.version.name").trim().isNotEmpty()
}

private fun resolveOrInitXiaomiSwitch(): String? {
    val existingRaw = runSuCommand("cat $CHARGE_SWITCH_FILE 2>/dev/null").trim()
    val existingPath = existingRaw.substringBefore('|').trim()
    if (existingPath.isNotEmpty()) {
        val valid = runSuCommand("[ -f ${shellSingleQuote(existingPath)} ] && echo 1").trim()
        if (valid == "1") {
            return existingPath
        }
    }

    for (cand in XIAOMI_CHARGE_NODE_CANDIDATES) {
        val exists = runSuCommand("[ -f ${shellSingleQuote(cand.path)} ] && echo 1").trim()
        if (exists == "1") {
            val payload = "${cand.path}|${cand.stopVal}|${cand.resumeVal}|${cand.label}".replace("'", "")
            runSuCommand(
                "mkdir -p $LUMINA_CONFIG_DIR && printf '%s\\n' '$payload' > $CHARGE_SWITCH_FILE.tmp && " +
                    "mv -f $CHARGE_SWITCH_FILE.tmp $CHARGE_SWITCH_FILE"
            )
            return cand.path
        }
    }
    return null
}

private fun sendCalibrationCommand(command: String) {
    val safeCmd = command.trim().lowercase(Locale.ROOT)
    val shell = buildString {
        append("mkdir -p ").append(LUMINA_CONFIG_DIR)
        append(" && printf '%s\\n' '").append(safeCmd).append("' > ").append(CHARGE_CALIBRATE_CMD_FILE).append(".tmp")
        append(" && chmod 644 ").append(CHARGE_CALIBRATE_CMD_FILE).append(".tmp")
        append(" && mv -f ").append(CHARGE_CALIBRATE_CMD_FILE).append(".tmp ").append(CHARGE_CALIBRATE_CMD_FILE)
        append(" && EN=$(cat ").append(CHARGE_LIMIT_ENABLED_FILE).append(" 2>/dev/null || echo 0)")
        append(" && printf '%s\\n' \"\$EN\" > ").append(CHARGE_LIMIT_ENABLED_FILE).append(".tmp")
        append(" && mv -f ").append(CHARGE_LIMIT_ENABLED_FILE).append(".tmp ").append(CHARGE_LIMIT_ENABLED_FILE)
    }
    runSuCommand(shell)
}

private fun readCalibrationSnapshot(): CalibrationSnapshot? {
    val raw = runSuCommand("cat $CHARGE_CALIBRATE_STATUS_FILE 2>/dev/null").trim()
    if (raw.isEmpty()) return null
    return runCatching {
        val obj = JSONObject(raw)
        val winnerObj = obj.optJSONObject("winner")
        val resultsArr = obj.optJSONArray("results")
        val results = buildList {
            if (resultsArr != null) {
                for (i in 0 until resultsArr.length()) {
                    val item = resultsArr.optJSONObject(i) ?: continue
                    add(
                        CalibrationResultItem(
                            node = item.optString("node"),
                            label = item.optString("label"),
                            mode = item.optString("mode", "cut"),
                            outcome = item.optString("outcome", "failed"),
                            reason = item.optString("reason", ""),
                            elapsedSec = item.optInt("elapsed_sec", 0)
                        )
                    )
                }
            }
        }
        CalibrationSnapshot(
            state = obj.optString("state", "idle"),
            phase = obj.optString("phase", "idle"),
            step = obj.optInt("step", 0),
            total = obj.optInt("total", 0),
            node = obj.optString("node").takeIf { it.isNotBlank() && !obj.isNull("node") },
            label = obj.optString("label").takeIf { it.isNotBlank() && !obj.isNull("label") },
            baselineMa = obj.optInt("baseline_ma", 0),
            liveMa = obj.optInt("live_ma", 0).coerceAtLeast(0),
            elapsedSec = obj.optInt("elapsed_sec", 0),
            maxSec = obj.optInt("max_sec", 15).coerceAtLeast(1),
            winnerNode = winnerObj?.optString("node")?.takeIf { it.isNotBlank() },
            winnerLabel = winnerObj?.optString("label")?.takeIf { it.isNotBlank() },
            winnerMode = winnerObj?.optString("mode")?.takeIf { it.isNotBlank() },
            error = obj.optString("error").takeIf { it.isNotBlank() && !obj.isNull("error") },
            results = results
        )
    }.getOrNull()
}

private fun readBatterySnapshot(
    context: Context,
    suspendNodePath: String?,
    fallbackDaemonState: DaemonRunState
): BatteryLiveSnapshot {
    val intent = runCatching {
        context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }.getOrNull()

    val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val percent = if (level >= 0 && scale > 0) {
        ((level * 100f) / scale.toFloat()).roundToInt().coerceIn(0, 100)
    } else {
        0
    }
    val plugged = (intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
    val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING
    val isFull = status == BatteryManager.BATTERY_STATUS_FULL

    val voltageMv = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
    val voltageV = if (voltageMv > 100) voltageMv / 1000f else voltageMv.toFloat()
    val tempTenth = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
    val tempC = if (tempTenth > 0) tempTenth / 10f else 0f

    val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    val rawCurrent = runCatching {
        bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: 0
    }.getOrDefault(0)
    val needSysCurrent = rawCurrent == Int.MIN_VALUE || rawCurrent == 0

    val probeCmd = buildString {
        append("echo \"RSTATE=$(cat ").append(CHARGE_RUNTIME_STATE_FILE).append(" 2>/dev/null)\"; ")
        append("echo \"FSTATE=$(cat ").append(FAST_CHARGE_RUNTIME_FILE).append(" 2>/dev/null)\"; ")
        append("echo \"CSW=$(cat ").append(CHARGE_SWITCH_FILE).append(" 2>/dev/null)\"; ")
        if (suspendNodePath != null && inferModeForPath(suspendNodePath) == "cut") {
            append("echo \"SUSP=$(cat ").append(shellSingleQuote(suspendNodePath)).append(" 2>/dev/null)\"; ")
        }
        if (needSysCurrent) {
            append("echo \"CURR=$(cat /sys/class/power_supply/battery/current_now 2>/dev/null)\"; ")
        }
        append("echo \"PID=$(pidof luminad 2>/dev/null || pgrep -x luminad 2>/dev/null)\"; ")
        append("if [ -f ").append(DAEMON_DISABLED_FILE).append(" ]; then echo 'DIS=1'; else echo 'DIS=0'; fi")
    }

    val probeOut = runSuCommand(probeCmd)
    var isSuspended = false
    var runtimePaused = false
    var runtimeNodePath: String? = null
    var runtimeMode = inferModeForPath(suspendNodePath)
    var switchFilePath: String? = null
    var sysCurrentRaw = 0L
    var fastChargeState = "off"
    var pidRaw = ""
    var disabledFlag = false
    var hasProbe = false

    probeOut.lineSequence().forEach { line ->
        when {
            line.startsWith("RSTATE=") -> {
                hasProbe = true
                val raw = line.removePrefix("RSTATE=").trim()
                if (raw.isNotEmpty()) {
                    val parts = raw.split('|')
                    runtimePaused = parts.getOrNull(0)?.trim() == "1"
                    runtimeNodePath = parts.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
                    runtimeMode = parts.getOrNull(2)?.trim()?.takeIf { it.isNotEmpty() }
                        ?: inferModeForPath(runtimeNodePath ?: suspendNodePath)
                }
            }
            line.startsWith("FSTATE=") -> {
                hasProbe = true
                val raw = line.removePrefix("FSTATE=").trim()
                if (raw.isNotEmpty()) {
                    fastChargeState = raw.substringBefore('|').trim().ifEmpty { "off" }
                }
            }
            line.startsWith("CSW=") -> {
                val raw = line.removePrefix("CSW=").trim()
                val p = raw.substringBefore('|').trim()
                if (p.isNotEmpty()) {
                    switchFilePath = p
                }
            }
            line.startsWith("SUSP=") -> {
                hasProbe = true
                isSuspended = line.removePrefix("SUSP=").trim() == "1"
            }
            line.startsWith("CURR=") -> {
                hasProbe = true
                sysCurrentRaw = line.removePrefix("CURR=").trim().toLongOrNull() ?: 0L
            }
            line.startsWith("PID=") -> {
                hasProbe = true
                pidRaw = line.removePrefix("PID=").trim()
            }
            line.startsWith("DIS=") -> {
                hasProbe = true
                disabledFlag = line.removePrefix("DIS=").trim() == "1"
            }
        }
    }

    val currentMa = if (needSysCurrent) {
        val mag = abs(sysCurrentRaw)
        if (mag > 20_000L) (mag / 1000L).toInt() else mag.toInt()
    } else {
        val magnitude = abs(rawCurrent)
        if (magnitude > 20_000) magnitude / 1000 else magnitude
    }

    val daemonState = if (!hasProbe) {
        fallbackDaemonState
    } else if (pidRaw.isNotEmpty()) {
        DaemonRunState.RUNNING
    } else if (disabledFlag) {
        DaemonRunState.DISABLED
    } else {
        DaemonRunState.STOPPED
    }

    return BatteryLiveSnapshot(
        percent = percent,
        isPlugged = plugged || isCharging || isFull || isSuspended || runtimePaused,
        isCharging = isCharging,
        isFull = isFull,
        isSuspended = isSuspended,
        runtimePaused = runtimePaused,
        runtimeNodePath = runtimeNodePath,
        runtimeMode = runtimeMode,
        switchFilePath = switchFilePath,
        voltageV = voltageV,
        tempC = tempC,
        currentMa = currentMa,
        fastChargeState = fastChargeState,
        daemonState = daemonState
    )
}

private fun shellSingleQuote(value: String): String =
    "'" + value.replace("'", "'\\''") + "'"

private fun runSuCommand(cmd: String): String {
    return runCatching {
        val proc = Runtime.getRuntime().exec(arrayOf("su", "-c", cmd))
        val output = proc.inputStream.bufferedReader().use { it.readText() }
        if (!proc.waitFor(5, TimeUnit.SECONDS)) {
            proc.destroyForcibly()
        }
        output
    }.getOrDefault("")
}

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
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luminatweaks.R
import com.luminatweaks.ui.component.LuminaBackButton
import com.luminatweaks.ui.component.OdometerNumber
import com.luminatweaks.ui.component.luminaHazeHeader
import com.luminatweaks.ui.component.rememberSliderHaptics
import com.luminatweaks.ui.theme.LocalFloatingNavBar
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val LUMINA_CONFIG_DIR = "/data/adb/.config/lumina"
private const val CHARGE_LIMIT_ENABLED_FILE = "$LUMINA_CONFIG_DIR/charge_limit_enabled"
private const val CHARGE_LIMIT_TARGET_FILE = "$LUMINA_CONFIG_DIR/charge_limit_target"
private const val CHARGE_SWITCH_FILE = "$LUMINA_CONFIG_DIR/charge_switch"

private const val SLIDER_MIN_PERCENT = 20f
private const val SLIDER_MAX_PERCENT = 100f
private const val SLIDER_STEP_COUNT = 7

private val ExpressiveDecelerateEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)

private val INPUT_SUSPEND_PATHS = listOf(
    "/sys/class/power_supply/battery/input_suspend",
    "/sys/class/power_supply/usb/input_suspend",
    "/sys/class/qcom-battery/input_suspend"
)

private enum class ChargeSupportState {
    CHECKING,
    SUPPORTED,
    UNSUPPORTED_DEVICE,
    MISSING_NODE
}

private data class BatteryLiveSnapshot(
    val percent: Int = 0,
    val isPlugged: Boolean = false,
    val isCharging: Boolean = false,
    val isFull: Boolean = false,
    val isSuspended: Boolean = false,
    val voltageV: Float = 0f,
    val tempC: Float = 0f,
    val currentMa: Int = 0
)

private object BatteryUiCache {
    @Volatile var targetPercent: Int? = null
    @Volatile var supportState: ChargeSupportState? = null
    @Volatile var nodePath: String? = null
}

private fun snapChargeTarget(raw: Float): Int {
    return ((raw / 10f).roundToInt() * 10).coerceIn(20, 100)
}

@Composable
fun BatteryScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var targetPercent by remember { mutableFloatStateOf((BatteryUiCache.targetPercent ?: 100).toFloat()) }
    var supportState by remember { mutableStateOf(BatteryUiCache.supportState ?: ChargeSupportState.CHECKING) }
    var nodePath by remember { mutableStateOf(BatteryUiCache.nodePath) }
    var liveSnapshot by remember { mutableStateOf(readBatterySnapshot(context, BatteryUiCache.nodePath)) }

    BackHandler(onBack = onBack)

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val xiaomi = isXiaomiDevice()
            if (!xiaomi) {
                runSuCommand("mkdir -p $LUMINA_CONFIG_DIR && echo 0 > $CHARGE_LIMIT_ENABLED_FILE")
                BatteryUiCache.supportState = ChargeSupportState.UNSUPPORTED_DEVICE
                BatteryUiCache.nodePath = null
                BatteryUiCache.targetPercent = 100
                withContext(Dispatchers.Main) {
                    supportState = ChargeSupportState.UNSUPPORTED_DEVICE
                    nodePath = null
                    targetPercent = 100f
                }
                return@withContext
            }

            val detectedPath = detectInputSuspendNode()
            if (detectedPath == null) {
                runSuCommand("mkdir -p $LUMINA_CONFIG_DIR && echo 0 > $CHARGE_LIMIT_ENABLED_FILE && rm -f $CHARGE_SWITCH_FILE")
                BatteryUiCache.supportState = ChargeSupportState.MISSING_NODE
                BatteryUiCache.nodePath = null
                BatteryUiCache.targetPercent = 100
                withContext(Dispatchers.Main) {
                    supportState = ChargeSupportState.MISSING_NODE
                    nodePath = null
                    targetPercent = 100f
                }
                return@withContext
            }

            val payload = "$detectedPath|1|0|Input Suspend".replace("'", "")
            runSuCommand("mkdir -p $LUMINA_CONFIG_DIR && printf '%s\n' '$payload' > $CHARGE_SWITCH_FILE")

            val enabledRaw = runSuCommand("cat $CHARGE_LIMIT_ENABLED_FILE 2>/dev/null").trim()
            val targetRaw = runSuCommand("cat $CHARGE_LIMIT_TARGET_FILE 2>/dev/null").trim()
            val resolvedTarget = if (enabledRaw == "1") {
                snapChargeTarget((targetRaw.toIntOrNull() ?: 80).toFloat())
            } else {
                100
            }

            BatteryUiCache.supportState = ChargeSupportState.SUPPORTED
            BatteryUiCache.nodePath = detectedPath
            BatteryUiCache.targetPercent = resolvedTarget

            withContext(Dispatchers.Main) {
                supportState = ChargeSupportState.SUPPORTED
                nodePath = detectedPath
                targetPercent = resolvedTarget.toFloat()
            }
        }
    }

    LaunchedEffect(nodePath) {
        while (isActive) {
            liveSnapshot = withContext(Dispatchers.IO) {
                readBatterySnapshot(context, nodePath)
            }
            delay(1500L)
        }
    }

    val scheme = MaterialTheme.colorScheme
    val isFloating = LocalFloatingNavBar.current
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomPadding = if (isFloating) 100.dp + navInset else 28.dp + navInset
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val hazeState = remember { HazeState() }
    val listState = rememberLazyListState()
    val sliderHaptics = rememberSliderHaptics()
    val targetInt = snapChargeTarget(targetPercent)
    val isSupported = supportState == ChargeSupportState.SUPPORTED
    val isLimitActive = isSupported && targetInt < 100
    val isPausedAtLimit = isLimitActive &&
        liveSnapshot.percent >= targetInt &&
        !liveSnapshot.isCharging &&
        (liveSnapshot.isSuspended || liveSnapshot.isPlugged)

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
                top = innerPadding.calculateTopPadding() + 6.dp,
                bottom = bottomPadding,
                start = 16.dp,
                end = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "battery_hero_telemetry") {
                ExpressiveStaggerBlock(index = 0) {
                    BatteryTelemetryHeroCard(
                        snapshot = liveSnapshot,
                        targetPercent = targetInt,
                        supportState = supportState,
                        isLimitActive = isLimitActive,
                        isPausedAtLimit = isPausedAtLimit
                    )
                }
            }

            if (supportState == ChargeSupportState.UNSUPPORTED_DEVICE ||
                supportState == ChargeSupportState.MISSING_NODE
            ) {
                item(key = "unsupported_callout") {
                    ExpressiveStaggerBlock(index = 1) {
                        val titleText = if (supportState == ChargeSupportState.UNSUPPORTED_DEVICE) {
                            localizedLabel("Khusus perangkat Xiaomi", "Xiaomi devices only")
                        } else {
                            localizedLabel("Node input_suspend tidak ditemukan", "input_suspend node not found")
                        }
                        val descText = if (supportState == ChargeSupportState.UNSUPPORTED_DEVICE) {
                            localizedLabel(
                                "Batas pengisian otomatis hanya didukung pada perangkat Xiaomi, Redmi, dan POCO.",
                                "Automatic charge cut-off is exclusively supported on Xiaomi, Redmi, and POCO devices."
                            )
                        } else {
                            localizedLabel(
                                "Kernel perangkat ini tidak menyediakan jalur sysfs input_suspend.",
                                "This device kernel does not expose an input_suspend sysfs node."
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                                .background(scheme.errorContainer.copy(alpha = 0.78f))
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(scheme.onErrorContainer.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = scheme.onErrorContainer,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = titleText,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = scheme.onErrorContainer
                                )
                                Text(
                                    text = descText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onErrorContainer.copy(alpha = 0.88f)
                                )
                            }
                        }
                    }
                }
            }

            item(key = "smart_charge_controls") {
                ExpressiveStaggerBlock(index = 1) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        BatterySectionHeader(
                            title = localizedLabel("Kontrol Pengisian", "Charge Control")
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(connectedContainerShape(index = 0, count = 2))
                                    .background(scheme.surfaceContainerHigh)
                                    .alpha(if (isSupported) 1f else 0.52f)
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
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
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = scheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(12.dp))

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
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = pillContentColor
                                        )
                                    }
                                }

                                Slider(
                                    value = targetPercent,
                                    onValueChange = { raw ->
                                        val snapped = snapChargeTarget(raw).toFloat()
                                        sliderHaptics(snapped, SLIDER_MIN_PERCENT..SLIDER_MAX_PERCENT, SLIDER_STEP_COUNT)
                                        targetPercent = snapped
                                    },
                                    onValueChangeFinished = {
                                        val snapped = snapChargeTarget(targetPercent)
                                        targetPercent = snapped.toFloat()
                                        BatteryUiCache.targetPercent = snapped
                                        val enabledFlag = if (snapped < 100 && isSupported) "1" else "0"
                                        coroutineScope.launch(Dispatchers.IO) {
                                            runSuCommand(
                                                "mkdir -p $LUMINA_CONFIG_DIR && echo $snapped > $CHARGE_LIMIT_TARGET_FILE && echo $enabledFlag > $CHARGE_LIMIT_ENABLED_FILE"
                                            )
                                        }
                                    },
                                    valueRange = SLIDER_MIN_PERCENT..SLIDER_MAX_PERCENT,
                                    steps = SLIDER_STEP_COUNT,
                                    enabled = isSupported
                                )
                            }

                            val shortNode = nodePath
                                ?.removePrefix("/sys/class/power_supply/")
                                ?.removePrefix("/sys/class/")
                            val nodeSubtitle = when (supportState) {
                                ChargeSupportState.CHECKING -> localizedLabel(
                                    "Memeriksa perangkat & node input_suspend...",
                                    "Checking device & input_suspend node..."
                                )
                                ChargeSupportState.SUPPORTED -> localizedLabel(
                                    "Xiaomi • $shortNode",
                                    "Xiaomi • $shortNode"
                                )
                                ChargeSupportState.UNSUPPORTED_DEVICE -> localizedLabel(
                                    "Tidak tersedia (Bukan perangkat Xiaomi)",
                                    "Unavailable (Non-Xiaomi device)"
                                )
                                ChargeSupportState.MISSING_NODE -> localizedLabel(
                                    "Jalur input_suspend tidak ada di kernel",
                                    "input_suspend path missing in kernel"
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(connectedContainerShape(index = 1, count = 2))
                                    .background(scheme.surfaceContainerHigh)
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(end = 14.dp)
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (isSupported) {
                                                scheme.primary.copy(alpha = 0.14f)
                                            } else {
                                                scheme.error.copy(alpha = 0.14f)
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
                                        tint = if (isSupported) scheme.primary else scheme.error,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = localizedLabel("Node Input Suspend", "Input Suspend Node"),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = scheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = nodeSubtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isSupported) scheme.primary else scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "battery_plug_visual_card") {
                ExpressiveStaggerBlock(index = 2) {
                    PhonePlugChargeCard(
                        snapshot = liveSnapshot,
                        isPausedAtLimit = isPausedAtLimit,
                        isLimitActive = isLimitActive
                    )
                }
            }
        }
    }
}

@Composable
private fun PhonePlugChargeCard(
    snapshot: BatteryLiveSnapshot,
    isPausedAtLimit: Boolean,
    isLimitActive: Boolean
) {
    val scheme = MaterialTheme.colorScheme
    val isFlowing = snapshot.isCharging && !isPausedAtLimit
    val isConnected = snapshot.isPlugged || isPausedAtLimit

    val plugEngage by animateFloatAsState(
        targetValue = if (isConnected) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.76f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "usbPlugEngage"
    )

    val gateProgress by animateFloatAsState(
        targetValue = if (isPausedAtLimit) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.75f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "inputSuspendGate"
    )

    val cableActiveColor by animateColorAsState(
        targetValue = when {
            isPausedAtLimit -> scheme.tertiary
            isFlowing -> scheme.primary
            isConnected -> scheme.secondary
            else -> scheme.outlineVariant
        },
        animationSpec = tween(260),
        label = "cableActiveColor"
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
                animation = tween(durationMillis = 1350, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "cableEnergyPhase"
        )
        phase
    } else {
        0f
    }

    val gateBreath = if (isPausedAtLimit) {
        val infiniteTransition = rememberInfiniteTransition(label = "cutoffGateBreath")
        val breath by infiniteTransition.animateFloat(
            initialValue = 0.2f,
            targetValue = 0.55f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "cutoffBreathAlpha"
        )
        breath
    } else {
        0f
    }

    val statusPillText = when {
        isPausedAtLimit -> localizedLabel("Daya Diputus", "Power Cut-off")
        isFlowing -> localizedLabel("Mengisi Daya", "Charging Active")
        isConnected -> localizedLabel("Tercolok • Siaga", "Plugged • Standby")
        else -> localizedLabel("Tidak Tercolok", "Unplugged")
    }

    val statusPillBg by animateColorAsState(
        targetValue = when {
            isPausedAtLimit -> scheme.tertiary.copy(alpha = 0.16f)
            isFlowing -> scheme.primary.copy(alpha = 0.16f)
            else -> scheme.surfaceContainerHighest
        },
        animationSpec = tween(240),
        label = "visualPillBg"
    )

    val statusPillFg by animateColorAsState(
        targetValue = when {
            isPausedAtLimit -> scheme.tertiary
            isFlowing -> scheme.primary
            else -> scheme.onSurfaceVariant
        },
        animationSpec = tween(240),
        label = "visualPillFg"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(scheme.surfaceContainerHigh)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(scheme.surfaceContainerLow)
                .border(
                    width = 1.dp,
                    color = scheme.outlineVariant.copy(alpha = 0.32f),
                    shape = RoundedCornerShape(20.dp)
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "USB-C • input_suspend",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = scheme.onSurfaceVariant.copy(alpha = 0.72f)
                )

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(statusPillBg)
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = statusPillText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = statusPillFg,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            val surfaceLow = scheme.surfaceContainerLow
            val outlineSubtle = scheme.outlineVariant
            val cellRatio = (snapshot.percent / 100f).coerceIn(0.08f, 1f)

            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val cx = w * 0.5f

                val phoneW = 64.dp.toPx()
                val phoneH = 104.dp.toPx()
                val phoneLeft = cx - phoneW / 2f
                val phoneTop = 22.dp.toPx()
                val phoneBottom = phoneTop + phoneH

                val detachGap = (1f - plugEngage) * 14.dp.toPx()
                val plugTop = phoneBottom + detachGap
                val plugW = 20.dp.toPx()
                val plugH = 18.dp.toPx()
                val plugLeft = cx - plugW / 2f

                val collarTop = plugTop + plugH
                val collarW = 12.dp.toPx()
                val collarH = 6.dp.toPx()
                val collarLeft = cx - collarW / 2f
                val cableStartY = collarTop + collarH

                val cablePath = Path().apply {
                    moveTo(cx, h + 4.dp.toPx())
                    cubicTo(
                        cx - 22.dp.toPx(),
                        h - 8.dp.toPx(),
                        cx + 16.dp.toPx(),
                        cableStartY + 12.dp.toPx(),
                        cx,
                        cableStartY
                    )
                }

                val cableStroke = 4.2.dp.toPx()
                drawPath(
                    path = cablePath,
                    color = if (isFlowing) {
                        cableActiveColor.copy(alpha = 0.28f)
                    } else if (isPausedAtLimit) {
                        cableActiveColor.copy(alpha = 0.36f)
                    } else {
                        outlineSubtle.copy(alpha = 0.65f)
                    },
                    style = Stroke(width = cableStroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                if (isFlowing) {
                    val pathMeasure = PathMeasure()
                    pathMeasure.setPath(cablePath, false)
                    val totalLen = pathMeasure.length
                    if (totalLen > 1f) {
                        val pulseSpan = totalLen * 0.34f
                        for (index in 0..1) {
                            val t = (chargeFlowPhase + index * 0.5f) % 1f
                            val headDist = t * (totalLen + pulseSpan)
                            val tailDist = (headDist - pulseSpan).coerceAtLeast(0f)
                            val clampedHead = headDist.coerceAtMost(totalLen)
                            if (clampedHead > tailDist + 1f) {
                                val streakPath = Path()
                                if (pathMeasure.getSegment(tailDist, clampedHead, streakPath, true)) {
                                    drawPath(
                                        path = streakPath,
                                        color = cableActiveColor.copy(alpha = 0.26f),
                                        style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round)
                                    )
                                    drawPath(
                                        path = streakPath,
                                        color = cableActiveColor,
                                        style = Stroke(width = cableStroke, cap = StrokeCap.Round)
                                    )
                                }
                                if (headDist <= totalLen) {
                                    val headPos = pathMeasure.getPosition(clampedHead)
                                    drawCircle(
                                        color = cableActiveColor,
                                        radius = 3.2.dp.toPx(),
                                        center = headPos
                                    )
                                }
                            }
                        }
                    }

                    val portPulseRadius = (8.dp.toPx() + chargeFlowPhase * 12.dp.toPx())
                    val portPulseAlpha = (1f - chargeFlowPhase) * 0.34f
                    drawCircle(
                        color = cableActiveColor.copy(alpha = portPulseAlpha),
                        radius = portPulseRadius,
                        center = Offset(cx, phoneBottom)
                    )
                }

                if (plugEngage > 0.05f) {
                    val tongueW = 11.dp.toPx()
                    val tongueH = 5.dp.toPx()
                    drawRoundRect(
                        color = cableActiveColor.copy(alpha = 0.85f),
                        topLeft = Offset(cx - tongueW / 2f, plugTop - tongueH + 1.dp.toPx()),
                        size = Size(tongueW, tongueH),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                }

                drawRoundRect(
                    color = surfaceLow,
                    topLeft = Offset(collarLeft, collarTop - 1.dp.toPx()),
                    size = Size(collarW, collarH + 1.dp.toPx()),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                )
                drawRoundRect(
                    color = cableActiveColor,
                    topLeft = Offset(collarLeft, collarTop - 1.dp.toPx()),
                    size = Size(collarW, collarH + 1.dp.toPx()),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                    style = Stroke(width = 1.8.dp.toPx())
                )

                drawRoundRect(
                    color = surfaceLow,
                    topLeft = Offset(plugLeft, plugTop),
                    size = Size(plugW, plugH),
                    cornerRadius = CornerRadius(4.5.dp.toPx(), 4.5.dp.toPx())
                )
                drawRoundRect(
                    color = cableActiveColor,
                    topLeft = Offset(plugLeft, plugTop),
                    size = Size(plugW, plugH),
                    cornerRadius = CornerRadius(4.5.dp.toPx(), 4.5.dp.toPx()),
                    style = Stroke(width = 2.dp.toPx())
                )

                for (grip in 1..2) {
                    val gy = plugTop + (plugH * grip / 3f)
                    drawLine(
                        color = cableActiveColor.copy(alpha = 0.65f),
                        start = Offset(plugLeft + 4.dp.toPx(), gy),
                        end = Offset(plugLeft + plugW - 4.dp.toPx(), gy),
                        strokeWidth = 1.4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                drawRoundRect(
                    color = surfaceLow,
                    topLeft = Offset(phoneLeft, phoneTop),
                    size = Size(phoneW, phoneH),
                    cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx())
                )
                drawRoundRect(
                    color = phoneFrameColor,
                    topLeft = Offset(phoneLeft, phoneTop),
                    size = Size(phoneW, phoneH),
                    cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                    style = Stroke(width = 2.2.dp.toPx())
                )

                drawLine(
                    color = outlineSubtle,
                    start = Offset(cx - 8.dp.toPx(), phoneTop + 7.dp.toPx()),
                    end = Offset(cx + 8.dp.toPx(), phoneTop + 7.dp.toPx()),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )

                val screenInset = 6.dp.toPx()
                val screenLeft = phoneLeft + screenInset
                val screenTop = phoneTop + 14.dp.toPx()
                val screenW = phoneW - screenInset * 2f
                val screenH = phoneH - 21.dp.toPx()

                drawRoundRect(
                    color = phoneFrameColor.copy(alpha = 0.1f),
                    topLeft = Offset(screenLeft, screenTop),
                    size = Size(screenW, screenH),
                    cornerRadius = CornerRadius(9.dp.toPx(), 9.dp.toPx())
                )

                val fillH = screenH * cellRatio
                val fillTop = screenTop + (screenH - fillH)
                drawRoundRect(
                    color = phoneFrameColor.copy(alpha = if (isFlowing) 0.24f else 0.18f),
                    topLeft = Offset(screenLeft, fillTop),
                    size = Size(screenW, fillH),
                    cornerRadius = CornerRadius(9.dp.toPx(), 9.dp.toPx())
                )

                val iconCenterY = screenTop + screenH * 0.5f
                if (isPausedAtLimit) {
                    val barW = 3.2.dp.toPx()
                    val barH = 14.dp.toPx()
                    val barGap = 3.5.dp.toPx()
                    drawRoundRect(
                        color = phoneFrameColor,
                        topLeft = Offset(cx - barGap - barW, iconCenterY - barH / 2f),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                    drawRoundRect(
                        color = phoneFrameColor,
                        topLeft = Offset(cx + barGap, iconCenterY - barH / 2f),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                } else {
                    val boltPath = Path().apply {
                        moveTo(cx + 2.dp.toPx(), iconCenterY - 12.dp.toPx())
                        lineTo(cx - 6.5.dp.toPx(), iconCenterY + 1.dp.toPx())
                        lineTo(cx - 1.dp.toPx(), iconCenterY + 1.dp.toPx())
                        lineTo(cx - 2.5.dp.toPx(), iconCenterY + 12.dp.toPx())
                        lineTo(cx + 6.5.dp.toPx(), iconCenterY - 1.dp.toPx())
                        lineTo(cx + 1.dp.toPx(), iconCenterY - 1.dp.toPx())
                        close()
                    }
                    drawPath(
                        path = boltPath,
                        color = if (isFlowing) phoneFrameColor else phoneFrameColor.copy(alpha = 0.55f)
                    )
                }

                val portSlotW = 15.dp.toPx()
                drawLine(
                    color = if (isConnected) cableActiveColor else outlineSubtle,
                    start = Offset(cx - portSlotW / 2f, phoneBottom),
                    end = Offset(cx + portSlotW / 2f, phoneBottom),
                    strokeWidth = 3.2.dp.toPx(),
                    cap = StrokeCap.Round
                )

                if (gateProgress > 0.02f) {
                    val gateSpan = 16.dp.toPx() * gateProgress
                    drawCircle(
                        color = cableActiveColor.copy(alpha = gateBreath * gateProgress),
                        radius = 13.dp.toPx() * gateProgress,
                        center = Offset(cx, phoneBottom)
                    )
                    drawLine(
                        color = surfaceLow,
                        start = Offset(cx - gateSpan, phoneBottom),
                        end = Offset(cx + gateSpan, phoneBottom),
                        strokeWidth = 6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = cableActiveColor,
                        start = Offset(cx - gateSpan, phoneBottom),
                        end = Offset(cx + gateSpan, phoneBottom),
                        strokeWidth = 3.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = if (isLimitActive) scheme.primary else scheme.onSurfaceVariant,
                    modifier = Modifier.size(17.dp)
                )
                Text(
                    text = localizedLabel("Perlindungan Sel Baterai", "Battery Cell Protection"),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface
                )
            }

            Text(
                text = localizedLabel(
                    "Saat kapasitas menyentuh batas target (20%–90%), jalur input_suspend memutus arus masuk di port USB meski kabel tetap terpasang. Pengisian otomatis pulih saat baterai turun 5% di bawah batas, kabel dicabut, atau perangkat restart.",
                    "When battery reaches the target limit (20%–90%), input_suspend cuts incoming power at the USB port while the cable stays connected. Charging automatically resumes when capacity drops 5% below target, the cable is unplugged, or on reboot."
                ),
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                color = scheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ExpressiveStaggerBlock(
    index: Int,
    content: @Composable () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(index * 32L)
        visible = true
    }
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(
            durationMillis = 360,
            easing = ExpressiveDecelerateEasing
        ),
        label = "batteryStagger_$index"
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = progress
                translationY = (1f - progress) * 20.dp.toPx()
            }
    ) {
        content()
    }
}

@Composable
private fun BatteryTelemetryHeroCard(
    snapshot: BatteryLiveSnapshot,
    targetPercent: Int,
    supportState: ChargeSupportState,
    isLimitActive: Boolean,
    isPausedAtLimit: Boolean
) {
    val scheme = MaterialTheme.colorScheme
    val animatedFill by animateFloatAsState(
        targetValue = (snapshot.percent / 100f).coerceIn(0.04f, 1f),
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 260f),
        label = "batteryHeroProgress"
    )
    val accent by animateColorAsState(
        targetValue = when {
            isPausedAtLimit -> scheme.tertiary
            snapshot.isCharging -> scheme.primary
            snapshot.percent <= 20 -> scheme.error
            else -> scheme.secondary
        },
        animationSpec = tween(260),
        label = "batteryHeroAccent"
    )
    val statusText = when {
        isPausedAtLimit -> localizedLabel("Dijeda di batas", "Paused at limit")
        snapshot.isFull -> localizedLabel("Terisi penuh", "Full")
        snapshot.isCharging -> localizedLabel("Mengisi daya", "Charging")
        snapshot.isPlugged -> localizedLabel("Terhubung • Tidak mengisi", "Plugged • Not charging")
        else -> localizedLabel("Menggunakan baterai", "Discharging")
    }
    val badgeText = when (supportState) {
        ChargeSupportState.CHECKING -> localizedLabel("Memeriksa...", "Checking...")
        ChargeSupportState.UNSUPPORTED_DEVICE -> localizedLabel("Khusus Xiaomi", "Xiaomi Only")
        ChargeSupportState.MISSING_NODE -> localizedLabel("Node Tidak Ada", "Node Missing")
        ChargeSupportState.SUPPORTED -> if (isLimitActive) {
            localizedLabel("Batas $targetPercent%", "Limit $targetPercent%")
        } else {
            localizedLabel("Batas Nonaktif", "Limit Off")
        }
    }
    val badgeBg by animateColorAsState(
        targetValue = when {
            supportState != ChargeSupportState.SUPPORTED -> scheme.errorContainer.copy(alpha = 0.7f)
            isLimitActive -> scheme.primary.copy(alpha = 0.15f)
            else -> scheme.surfaceContainerHighest
        },
        animationSpec = tween(240),
        label = "heroBadgeBg"
    )
    val badgeFg by animateColorAsState(
        targetValue = when {
            supportState != ChargeSupportState.SUPPORTED -> scheme.onErrorContainer
            isLimitActive -> scheme.primary
            else -> scheme.onSurfaceVariant
        },
        animationSpec = tween(240),
        label = "heroBadgeFg"
    )
    val telemetryLine = remember(snapshot) {
        buildList {
            if (snapshot.tempC > 0f) {
                add(String.format(Locale.US, "%.1f°C", snapshot.tempC))
            }
            if (snapshot.voltageV > 0f) {
                add(String.format(Locale.US, "%.2f V", snapshot.voltageV))
            }
            val displayedMa = if (isPausedAtLimit) 0 else snapshot.currentMa
            if (displayedMa > 0 || isPausedAtLimit) {
                add("$displayedMa mA")
            }
        }.joinToString(" • ")
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(scheme.surfaceContainerHigh)
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = if (snapshot.isCharging || snapshot.isPlugged) {
                        Icons.Rounded.BatteryChargingFull
                    } else {
                        Icons.Rounded.BatteryStd
                    },
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(14.dp)
                )
                AnimatedContent(
                    targetState = statusText,
                    transitionSpec = {
                        (slideInVertically { it / 2 } + fadeIn(tween(180))) togetherWith
                            (slideOutVertically { -it / 2 } + fadeOut(tween(140)))
                    },
                    label = "heroStatusText"
                ) { text ->
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(badgeBg)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = badgeFg,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            OdometerNumber(
                value = "${snapshot.percent}%",
                style = MaterialTheme.typography.displaySmall.copy(
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 42.sp,
                    lineHeight = 46.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-1.2).sp
                ),
                color = scheme.onSurface
            )

            if (telemetryLine.isNotEmpty()) {
                Text(
                    text = telemetryLine,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.16f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedFill)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(accent)
            )
            if (isLimitActive) {
                val markerX = (maxWidth * (targetPercent / 100f)).coerceIn(4.dp, maxWidth - 6.dp)
                Box(
                    modifier = Modifier
                        .offset(x = markerX)
                        .width(2.5.dp)
                        .fillMaxHeight()
                        .background(scheme.onSurface.copy(alpha = 0.55f))
                )
            }
        }
    }
}

@Composable
private fun BatterySectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(
            start = 12.dp,
            end = 12.dp,
            top = 4.dp,
            bottom = 8.dp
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

private fun detectInputSuspendNode(): String? {
    for (path in INPUT_SUSPEND_PATHS) {
        val exists = runSuCommand("[ -f ${shellSingleQuote(path)} ] && echo 1").trim()
        if (exists == "1") return path
    }
    return null
}

private fun readBatterySnapshot(context: Context, suspendNodePath: String?): BatteryLiveSnapshot {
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
    val currentMa = if (rawCurrent == Int.MIN_VALUE || rawCurrent == 0) {
        0
    } else {
        val magnitude = abs(rawCurrent)
        if (magnitude > 20_000) magnitude / 1000 else magnitude
    }

    val isSuspended = if (suspendNodePath != null) {
        runSuCommand("cat ${shellSingleQuote(suspendNodePath)} 2>/dev/null").trim() == "1"
    } else {
        false
    }

    return BatteryLiveSnapshot(
        percent = percent,
        isPlugged = plugged || isCharging || isFull || isSuspended,
        isCharging = isCharging,
        isFull = isFull,
        isSuspended = isSuspended,
        voltageV = voltageV,
        tempC = tempC,
        currentMa = currentMa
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

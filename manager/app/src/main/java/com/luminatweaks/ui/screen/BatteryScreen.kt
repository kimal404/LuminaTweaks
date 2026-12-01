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
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Color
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

            item(key = "battery_borderless_footer") {
                ExpressiveStaggerBlock(index = 2) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = localizedLabel("Perlindungan Sel Baterai", "Battery Cell Protection"),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onSurfaceVariant
                        )
                        Text(
                            text = localizedLabel(
                                "Saat kapasitas mencapai batas yang dipilih (20%–90%), suplai daya USB dihentikan melalui input_suspend sehingga baterai berhenti mengisi hingga kapasitas turun 5% di bawah batas atau kabel dicabut. Kembalikan slider ke 100% untuk menonaktifkan batas, dan pengisian selalu kembali normal saat perangkat restart.",
                                "When battery level reaches the selected limit (20%–90%), USB charging input is suspended via input_suspend until capacity drops 5% below the limit or the cable is unplugged. Slide back to 100% to disable the limit, and charging always resets to normal on reboot."
                            ),
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                            color = scheme.onSurfaceVariant.copy(alpha = 0.85f)
                        )
                    }
                }
            }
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

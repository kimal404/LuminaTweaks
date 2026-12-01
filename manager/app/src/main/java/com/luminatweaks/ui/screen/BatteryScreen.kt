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
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.luminatweaks.R
import com.luminatweaks.ui.component.LuminaBackButton
import com.luminatweaks.ui.component.OdometerNumber
import com.luminatweaks.ui.component.luminaHazeHeader
import com.luminatweaks.ui.component.pressScale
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
private const val CHARGE_PROBE_LOCK_FILE = "$LUMINA_CONFIG_DIR/charge_probe_lock"

private const val SLIDER_MIN_PERCENT = 20f
private const val SLIDER_MAX_PERCENT = 100f
private const val SLIDER_STEP_COUNT = 7

private const val PROBE_MIN_CURRENT_UA = 100_000L
private const val PROBE_STOPPED_CURRENT_UA = 300_000L
private const val PROBE_RESUME_CURRENT_UA = 250_000L
private const val PROBE_SAMPLE_INTERVAL_MS = 350L
private const val PROBE_PERSIST_DELAY_MS = 700L
private const val PROBE_BASELINE_DELAY_MS = 900L
private const val PROBE_STOP_TIMEOUT_MS = 5_000L
private const val PROBE_RESUME_TIMEOUT_MS = 6_000L
private const val PROBE_STABLE_SAMPLES = 3

private val BatterySlideDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
private val BatterySlideAccelerate = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)

private data class ChargeSwitchNode(
    val path: String,
    val stopVal: String,
    val resumeVal: String,
    val mode: String,
    val dynamicResume: Boolean = false
) {
    val shortName: String
        get() = path
            .removePrefix("/sys/class/power_supply/")
            .removePrefix("/proc/")

    fun serialize(): String = "$path|$stopVal|$resumeVal|$mode"

    companion object {
        fun parse(raw: String): ChargeSwitchNode? {
            val parts = raw.trim().split("|")
            if (parts.size < 3 || parts[0].isBlank()) return null
            return ChargeSwitchNode(
                path = parts[0].trim(),
                stopVal = parts[1].trim(),
                resumeVal = parts[2].trim(),
                mode = parts.getOrNull(3)?.trim().takeUnless { it.isNullOrBlank() } ?: "Cut-off"
            )
        }
    }
}

private enum class ProbeEntryStatus {
    TESTING,
    PASSED,
    IGNORED,
    UNSAFE
}

private data class ProbeLogEntry(
    val node: ChargeSwitchNode,
    val status: ProbeEntryStatus,
    val detail: String
)

private data class ProbeOutcome(
    val startedCharging: Boolean,
    val persistent: Boolean,
    val stopped: Boolean,
    val resumed: Boolean,
    val weakCurrent: Boolean
) {
    val passed: Boolean
        get() = startedCharging && persistent && stopped && resumed
}

private data class ChargeTelemetry(
    val status: String,
    val currentUa: Long,
    val voltageUv: Long
)

private data class BatteryLiveSnapshot(
    val percent: Int = 0,
    val isPlugged: Boolean = false,
    val isCharging: Boolean = false,
    val isFull: Boolean = false,
    val voltageV: Float = 0f,
    val tempC: Float = 0f,
    val currentMa: Int = 0
) {
    val powerWatts: Float
        get() = (abs(currentMa) / 1000f) * voltageV
}

private object BatteryUiCache {
    @Volatile var targetPercent: Int? = null
    @Volatile var activeNode: ChargeSwitchNode? = null
    @Volatile var compatibleNodes: List<ChargeSwitchNode> = emptyList()
}

private val CHARGE_SWITCH_CANDIDATES = listOf(
    ChargeSwitchNode("/sys/class/power_supply/battery/charging_enabled", "0", "1", "Bypass"),
    ChargeSwitchNode("/sys/class/power_supply/battery/battery_charging_enabled", "0", "1", "Bypass"),
    ChargeSwitchNode("/sys/class/power_supply/battery/charging_enable", "0", "1", "Bypass"),
    ChargeSwitchNode("/sys/class/power_supply/battery/batt_charging_enabled", "0", "1", "Bypass"),
    ChargeSwitchNode("/sys/class/power_supply/battery/mmi_charging_enable", "0", "1", "Bypass"),
    ChargeSwitchNode("/sys/class/power_supply/battery/chg_enable", "0", "1", "Bypass"),
    ChargeSwitchNode("/sys/class/power_supply/mtk-master-charger/charging_enabled", "0", "1", "Bypass"),
    ChargeSwitchNode("/sys/class/power_supply/battery/batt_slate_mode", "1", "0", "Bypass"),
    ChargeSwitchNode("/sys/class/power_supply/battery/charge_disable", "1", "0", "Cut-off"),
    ChargeSwitchNode("/sys/class/power_supply/battery/stop_charging_enable", "1", "0", "Cut-off"),
    ChargeSwitchNode("/sys/class/power_supply/battery/input_suspend", "1", "0", "Cut-off"),
    ChargeSwitchNode("/sys/class/power_supply/usb/input_suspend", "1", "0", "Cut-off"),
    ChargeSwitchNode("/sys/class/power_supply/battery/constant_charge_current", "0", "0", "Current Limit", dynamicResume = true),
    ChargeSwitchNode("/sys/class/power_supply/battery/input_current_limit", "0", "0", "Input Limit", dynamicResume = true),
    ChargeSwitchNode("/sys/class/power_supply/usb/input_current_limit", "0", "0", "USB Input Limit", dynamicResume = true),
    ChargeSwitchNode("/proc/mtk_battery_cmd/current_cmd", "0 1", "0 0", "MTK Cut-off")
)

private fun snapChargeTarget(raw: Float): Int {
    return ((raw / 10f).roundToInt() * 10).coerceIn(20, 100)
}

private fun computeResumePercent(target: Int): Int {
    return if (target <= 20) 18 else (target - 5).coerceAtLeast(15)
}

@Composable
fun BatteryScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()

    var showCompatibilityPage by remember { mutableStateOf(false) }
    var targetPercent by remember { mutableFloatStateOf((BatteryUiCache.targetPercent ?: 100).toFloat()) }
    var activeNode by remember { mutableStateOf(BatteryUiCache.activeNode) }
    var compatibleNodes by remember { mutableStateOf(BatteryUiCache.compatibleNodes) }
    var liveSnapshot by remember { mutableStateOf(readBatterySnapshot(context)) }

    BackHandler {
        if (showCompatibilityPage) {
            showCompatibilityPage = false
        } else {
            onBack()
        }
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val enabledRaw = runSuCommand("cat $CHARGE_LIMIT_ENABLED_FILE 2>/dev/null").trim()
            val targetRaw = runSuCommand("cat $CHARGE_LIMIT_TARGET_FILE 2>/dev/null").trim()
            val switchRaw = runSuCommand("cat $CHARGE_SWITCH_FILE 2>/dev/null").trim()

            val parsedNode = ChargeSwitchNode.parse(switchRaw)
            val resolvedTarget = if (enabledRaw == "1" && parsedNode != null) {
                snapChargeTarget((targetRaw.toIntOrNull() ?: 80).toFloat())
            } else {
                100
            }

            BatteryUiCache.activeNode = parsedNode
            BatteryUiCache.targetPercent = resolvedTarget
            if (parsedNode != null && BatteryUiCache.compatibleNodes.none { it.path == parsedNode.path }) {
                BatteryUiCache.compatibleNodes = listOf(parsedNode) + BatteryUiCache.compatibleNodes
            }

            withContext(Dispatchers.Main) {
                activeNode = parsedNode
                targetPercent = resolvedTarget.toFloat()
                compatibleNodes = BatteryUiCache.compatibleNodes
            }
        }
    }

    LaunchedEffect(Unit) {
        while (isActive) {
            liveSnapshot = readBatterySnapshot(context)
            delay(1500L)
        }
    }

    val depthProgress by animateFloatAsState(
        targetValue = if (showCompatibilityPage) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (showCompatibilityPage) 340 else 250,
            easing = if (showCompatibilityPage) BatterySlideDecelerate else BatterySlideAccelerate
        ),
        label = "batteryCompatDepth"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        BatteryMainContent(
            snapshot = liveSnapshot,
            activeNode = activeNode,
            targetPercent = targetPercent,
            onTargetPercentChange = { draft ->
                targetPercent = snapChargeTarget(draft).toFloat()
            },
            onTargetPercentFinished = {
                val snapped = snapChargeTarget(targetPercent)
                targetPercent = snapped.toFloat()
                BatteryUiCache.targetPercent = snapped
                val enabledFlag = if (snapped < 100 && activeNode != null) "1" else "0"
                coroutineScope.launch(Dispatchers.IO) {
                    runSuCommand(
                        "mkdir -p $LUMINA_CONFIG_DIR && echo $snapped > $CHARGE_LIMIT_TARGET_FILE && echo $enabledFlag > $CHARGE_LIMIT_ENABLED_FILE"
                    )
                }
            },
            onOpenCompatibility = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                showCompatibilityPage = true
            },
            onBack = onBack,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val s = 1f - 0.04f * depthProgress
                    scaleX = s
                    scaleY = s
                }
        )

        if (depthProgress > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(1f)
                    .background(Color.Black.copy(alpha = 0.28f * depthProgress))
            )
        }

        AnimatedContent(
            targetState = showCompatibilityPage,
            modifier = Modifier
                .fillMaxSize()
                .zIndex(2f),
            transitionSpec = {
                if (targetState) {
                    val enter = slideInHorizontally(
                        animationSpec = tween(360, easing = BatterySlideDecelerate)
                    ) { (it * 0.24f).toInt() } +
                        fadeIn(tween(220, easing = BatterySlideDecelerate)) +
                        scaleIn(initialScale = 0.965f, animationSpec = tween(360, easing = BatterySlideDecelerate))
                    (enter togetherWith ExitTransition.None).using(SizeTransform(clip = false))
                } else {
                    val exit = slideOutHorizontally(
                        animationSpec = tween(250, easing = BatterySlideAccelerate)
                    ) { (it * 0.28f).toInt() } +
                        fadeOut(tween(180, easing = BatterySlideAccelerate)) +
                        scaleOut(targetScale = 0.965f, animationSpec = tween(250, easing = BatterySlideAccelerate))
                    (EnterTransition.None togetherWith exit).using(SizeTransform(clip = false))
                }
            },
            label = "batteryCompatibilitySlide"
        ) { openCompat ->
            if (openCompat) {
                BatteryCompatibilitySubpage(
                    snapshot = liveSnapshot,
                    activeNode = activeNode,
                    compatibleNodes = compatibleNodes,
                    onNodesDiscovered = { nodes ->
                        compatibleNodes = nodes
                        BatteryUiCache.compatibleNodes = nodes
                        val current = activeNode
                        val stillValid = current != null && nodes.any { it.path == current.path }
                        if (!stillValid) {
                            val replacement = nodes.firstOrNull()
                            activeNode = replacement
                            BatteryUiCache.activeNode = replacement
                            val snapped = snapChargeTarget(targetPercent)
                            val enabledFlag = if (replacement != null && snapped < 100) "1" else "0"
                            val newTarget = if (replacement != null) snapped else 100
                            targetPercent = newTarget.toFloat()
                            BatteryUiCache.targetPercent = newTarget
                            coroutineScope.launch(Dispatchers.IO) {
                                if (replacement != null) {
                                    saveChargeSwitchNode(replacement)
                                } else {
                                    runSuCommand("rm -f $CHARGE_SWITCH_FILE")
                                }
                                runSuCommand(
                                    "mkdir -p $LUMINA_CONFIG_DIR && echo $newTarget > $CHARGE_LIMIT_TARGET_FILE && echo $enabledFlag > $CHARGE_LIMIT_ENABLED_FILE"
                                )
                                if (current != null) {
                                    writeSwitchValue(current.path, current.resumeVal)
                                }
                            }
                        }
                    },
                    onSelectNode = { node ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        activeNode = node
                        BatteryUiCache.activeNode = node
                        val snapped = snapChargeTarget(targetPercent)
                        val enabledFlag = if (snapped < 100) "1" else "0"
                        coroutineScope.launch(Dispatchers.IO) {
                            saveChargeSwitchNode(node)
                            runSuCommand(
                                "mkdir -p $LUMINA_CONFIG_DIR && echo $snapped > $CHARGE_LIMIT_TARGET_FILE && echo $enabledFlag > $CHARGE_LIMIT_ENABLED_FILE"
                            )
                        }
                    },
                    onResetNode = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val prev = activeNode
                        activeNode = null
                        targetPercent = 100f
                        BatteryUiCache.activeNode = null
                        BatteryUiCache.targetPercent = 100
                        coroutineScope.launch(Dispatchers.IO) {
                            runSuCommand("echo 0 > $CHARGE_LIMIT_ENABLED_FILE && echo 100 > $CHARGE_LIMIT_TARGET_FILE && rm -f $CHARGE_SWITCH_FILE")
                            if (prev != null) {
                                writeSwitchValue(prev.path, prev.resumeVal)
                            }
                        }
                    },
                    onBack = { showCompatibilityPage = false }
                )
            }
        }
    }
}

@Composable
private fun BatteryMainContent(
    snapshot: BatteryLiveSnapshot,
    activeNode: ChargeSwitchNode?,
    targetPercent: Float,
    onTargetPercentChange: (Float) -> Unit,
    onTargetPercentFinished: () -> Unit,
    onOpenCompatibility: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val isFloating = LocalFloatingNavBar.current
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomPadding = if (isFloating) 100.dp + navInset else 28.dp + navInset
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val hazeState = remember { HazeState() }
    val listState = rememberLazyListState()
    val sliderHaptics = rememberSliderHaptics()
    val targetInt = snapChargeTarget(targetPercent)
    val resumeInt = computeResumePercent(targetInt)
    val isNodeReady = activeNode != null
    val isLimitActive = isNodeReady && targetInt < 100
    val isCurrentNearZero = snapshot.isPlugged && snapshot.currentMa <= 350
    val isPausedAtLimit =
        isLimitActive && snapshot.percent >= targetInt && (!snapshot.isCharging || isCurrentNearZero)

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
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
                BatteryTelemetryHeroCard(
                    snapshot = snapshot,
                    targetPercent = targetInt,
                    isLimitActive = isLimitActive,
                    isNodeReady = isNodeReady,
                    isPausedAtLimit = isPausedAtLimit
                )
            }

            if (!isNodeReady) {
                item(key = "setup_callout") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(scheme.tertiaryContainer.copy(alpha = 0.72f))
                            .clickable(onClick = onOpenCompatibility)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(scheme.onTertiaryContainer.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = scheme.onTertiaryContainer,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = localizedLabel("Node pengisian belum diatur", "Charge node not configured"),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = scheme.onTertiaryContainer
                            )
                            Text(
                                text = localizedLabel(
                                    "Ketuk untuk memindai node yang didukung kernel perangkat ini.",
                                    "Tap to scan compatible charging switches on this kernel."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onTertiaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = scheme.onTertiaryContainer
                        )
                    }
                }
            }

            item(key = "smart_charge_controls") {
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
                                .alpha(if (isNodeReady) 1f else 0.55f)
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = localizedLabel("Batas Pengisian", "Charge Limit"),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = scheme.onSurface
                                    )
                                    Text(
                                        text = when {
                                            !isNodeReady -> localizedLabel(
                                                "Selesaikan pemeriksaan node untuk mengaktifkan",
                                                "Complete node check to enable"
                                            )
                                            targetInt >= 100 -> localizedLabel(
                                                "Nonaktif • Mengisi normal hingga penuh",
                                                "Off • Charges normally to full"
                                            )
                                            else -> localizedLabel(
                                                "Jeda di $targetInt% • Lanjut otomatis di $resumeInt%",
                                                "Pause at $targetInt% • Resume at $resumeInt%"
                                            )
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Text(
                                    text = if (targetInt >= 100) {
                                        localizedLabel("100%", "100%")
                                    } else {
                                        "$targetInt%"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isLimitActive) scheme.primary else scheme.onSurfaceVariant
                                )
                            }

                            Slider(
                                value = targetPercent,
                                onValueChange = { raw ->
                                    val snapped = snapChargeTarget(raw).toFloat()
                                    sliderHaptics(snapped, SLIDER_MIN_PERCENT..SLIDER_MAX_PERCENT, SLIDER_STEP_COUNT)
                                    onTargetPercentChange(snapped)
                                },
                                onValueChangeFinished = onTargetPercentFinished,
                                valueRange = SLIDER_MIN_PERCENT..SLIDER_MAX_PERCENT,
                                steps = SLIDER_STEP_COUNT,
                                enabled = isNodeReady
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "20%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant
                                )
                                Text(
                                    text = localizedLabel("80% (Disarankan)", "80% (Recommended)"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (targetInt == 80 && isNodeReady) scheme.primary else scheme.onSurfaceVariant
                                )
                                Text(
                                    text = localizedLabel("100% (Off)", "100% (Off)"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (targetInt == 100) scheme.primary else scheme.onSurfaceVariant
                                )
                            }
                        }

                        BatteryActionRow(
                            index = 1,
                            count = 2,
                            icon = if (isNodeReady) Icons.Rounded.Verified else Icons.Rounded.Search,
                            title = localizedLabel("Kompatibilitas Node", "Node Compatibility"),
                            subtitle = if (activeNode != null) {
                                "${activeNode.mode} • ${activeNode.shortName}"
                            } else {
                                localizedLabel(
                                    "Pindai & verifikasi jalur kontrol pengisian",
                                    "Scan & verify kernel charge switch paths"
                                )
                            },
                            highlightSubtitle = isNodeReady,
                            onClick = onOpenCompatibility
                        )
                    }
                }
            }

            item(key = "battery_borderless_footer") {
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
                            "Geser slider antara 20% hingga 90% untuk membatasi pengisian secara otomatis, atau kembalikan ke 100% untuk menonaktifkan batas. Batas harian 80% membantu mengurangi tekanan tegangan tinggi pada sel Li-ion, dan pengisian selalu kembali normal saat perangkat restart.",
                            "Slide between 20% and 90% to automatically limit charging, or set back to 100% to turn the limit off. A daily 80% target reduces high-voltage stress on Li-ion cells, and charging always resets to normal on reboot."
                        ),
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                        color = scheme.onSurfaceVariant.copy(alpha = 0.85f)
                    )
                }
            }
        }
    }
}

@Composable
private fun BatteryTelemetryHeroCard(
    snapshot: BatteryLiveSnapshot,
    targetPercent: Int,
    isLimitActive: Boolean,
    isNodeReady: Boolean,
    isPausedAtLimit: Boolean
) {
    val scheme = MaterialTheme.colorScheme
    val animatedFill by animateFloatAsState(
        targetValue = (snapshot.percent / 100f).coerceIn(0.04f, 1f),
        animationSpec = spring(stiffness = 300f),
        label = "batteryHeroProgress"
    )
    val accent by animateColorAsState(
        targetValue = when {
            isPausedAtLimit -> scheme.tertiary
            snapshot.isCharging -> scheme.primary
            snapshot.percent <= 20 -> scheme.error
            else -> scheme.secondary
        },
        animationSpec = tween(220),
        label = "batteryHeroAccent"
    )
    val statusText = when {
        isPausedAtLimit -> localizedLabel("Dijeda di batas", "Paused at limit")
        snapshot.isFull -> localizedLabel("Terisi penuh", "Full")
        snapshot.isCharging -> localizedLabel("Mengisi daya", "Charging")
        snapshot.isPlugged -> localizedLabel("Terhubung • Tidak mengisi", "Plugged • Not charging")
        else -> localizedLabel("Menggunakan baterai", "Discharging")
    }
    val currentText = if (snapshot.currentMa > 0) {
        if (snapshot.powerWatts >= 1.0f) {
            String.format(Locale.US, "%.1f W", snapshot.powerWatts)
        } else {
            "${snapshot.currentMa} mA"
        }
    } else {
        "0 mA"
    }
    val voltageText = if (snapshot.voltageV > 0f) {
        String.format(Locale.US, "%.2f V", snapshot.voltageV)
    } else {
        "-- V"
    }
    val tempText = if (snapshot.tempC > 0f) {
        String.format(Locale.US, "%.1f°C", snapshot.tempC)
    } else {
        "--°C"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(scheme.surfaceContainerHigh)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                OdometerNumber(
                    value = "${snapshot.percent}%",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 36.sp,
                        lineHeight = 40.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-1.2).sp
                    ),
                    color = scheme.onSurface
                )
            }

            Surface(
                shape = CircleShape,
                color = if (isNodeReady) {
                    scheme.secondaryContainer
                } else {
                    scheme.surfaceContainerHighest
                }
            ) {
                Text(
                    text = if (isLimitActive) {
                        localizedLabel("Batas $targetPercent%", "Limit $targetPercent%")
                    } else if (isNodeReady) {
                        localizedLabel("Node Siap", "Node Ready")
                    } else {
                        localizedLabel("Perlu Setup", "Setup Needed")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isNodeReady) {
                        scheme.onSecondaryContainer
                    } else {
                        scheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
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
            }

            if (isLimitActive) {
                val targetFrac = (targetPercent / 100f).coerceIn(0.20f, 0.90f)
                val markerColor = scheme.onSurface
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val x = size.width * targetFrac
                    drawLine(
                        color = markerColor,
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = 2.5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BatteryMetricChip(
                label = localizedLabel("Daya / Arus", "Power / Flow"),
                value = currentText,
                modifier = Modifier.weight(1f)
            )
            BatteryMetricChip(
                label = localizedLabel("Tegangan", "Voltage"),
                value = voltageText,
                modifier = Modifier.weight(1f)
            )
            BatteryMetricChip(
                label = localizedLabel("Suhu", "Temp"),
                value = tempText,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun BatteryMetricChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(scheme.surfaceContainerLow)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.Bold,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = scheme.onSurface,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BatteryCompatibilitySubpage(
    snapshot: BatteryLiveSnapshot,
    activeNode: ChargeSwitchNode?,
    compatibleNodes: List<ChargeSwitchNode>,
    onNodesDiscovered: (List<ChargeSwitchNode>) -> Unit,
    onSelectNode: (ChargeSwitchNode) -> Unit,
    onResetNode: () -> Unit,
    onBack: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val isFloating = LocalFloatingNavBar.current
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomPadding = if (isFloating) 100.dp + navInset else 28.dp + navInset
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val hazeState = remember { HazeState() }
    val listState = rememberLazyListState()

    var detectedCandidateCount by remember { mutableIntStateOf(-1) }
    var isScanning by remember { mutableStateOf(false) }
    var hasScannedOnce by remember { mutableStateOf(false) }
    val probeEntries = remember { mutableStateListOf<ProbeLogEntry>() }

    LaunchedEffect(Unit) {
        detectedCandidateCount = withContext(Dispatchers.IO) {
            discoverWritableCandidates().size
        }
    }

    val canStartScan = snapshot.isPlugged && !snapshot.isFull && !isScanning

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
                            onBack = { if (!isScanning) onBack() },
                            contentDescription = stringResource(R.string.setup_back)
                        )
                    },
                    title = {
                        Text(
                            text = localizedLabel("Kompatibilitas Node", "Node Compatibility"),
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
            item(key = "compat_bento_summary") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val chargerAccent = if (snapshot.isPlugged) scheme.primary else scheme.error
                    val flowSubtitle = if (snapshot.isPlugged) {
                        if (snapshot.powerWatts >= 1.0f) {
                            String.format(Locale.US, "%d%% • %.1f W", snapshot.percent, snapshot.powerWatts)
                        } else {
                            "${snapshot.percent}% • ${snapshot.currentMa} mA"
                        }
                    } else {
                        localizedLabel("Colokkan pengisi daya", "Plug in charger")
                    }

                    CompatMiniBentoTile(
                        icon = if (snapshot.isPlugged) Icons.Rounded.BatteryChargingFull else Icons.Rounded.Bolt,
                        label = localizedLabel("Sumber Daya", "Power Link"),
                        value = if (snapshot.isPlugged) {
                            localizedLabel("Terhubung", "Connected")
                        } else {
                            localizedLabel("Terlepas", "Unplugged")
                        },
                        sub = flowSubtitle,
                        accent = chargerAccent,
                        modifier = Modifier.weight(1f)
                    )

                    CompatMiniBentoTile(
                        icon = Icons.Rounded.DeveloperBoard,
                        label = localizedLabel("Jalur Kernel", "Kernel Paths"),
                        value = when {
                            detectedCandidateCount < 0 -> "..."
                            detectedCandidateCount == 0 -> localizedLabel("0 jalur", "0 paths")
                            else -> localizedLabel("$detectedCandidateCount kandidat", "$detectedCandidateCount found")
                        },
                        sub = if (compatibleNodes.isNotEmpty()) {
                            localizedLabel("${compatibleNodes.size} terverifikasi", "${compatibleNodes.size} verified")
                        } else {
                            localizedLabel("Belum diuji", "Not tested yet")
                        },
                        accent = scheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item(key = "compat_unified_probe_card") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp))
                        .background(scheme.surfaceContainerHigh)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (activeNode != null) {
                                        scheme.primary.copy(alpha = 0.16f)
                                    } else {
                                        scheme.surfaceContainerHighest
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isScanning) {
                                CircularWavyProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    color = scheme.primary,
                                    trackColor = scheme.primary.copy(alpha = 0.22f)
                                )
                            } else {
                                Icon(
                                    imageVector = if (activeNode != null) Icons.Rounded.Verified else Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = if (activeNode != null) scheme.primary else scheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = when {
                                    isScanning -> localizedLabel("Menguji respons kernel...", "Probing kernel switches...")
                                    activeNode != null -> activeNode.mode
                                    else -> localizedLabel("Siap Memindai", "Ready to Probe")
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = when {
                                    activeNode != null -> activeNode.shortName
                                    snapshot.isFull -> localizedLabel(
                                        "Baterai penuh. Turunkan level sedikit agar uji jeda & pulih bisa dijalankan.",
                                        "Battery is full. Lower the level a bit so stop & resume verification can run."
                                    )
                                    snapshot.isPlugged -> localizedLabel(
                                        "Uji tiap jalur: nilai harus menetap, arus benar-benar berhenti, lalu pulih kembali.",
                                        "Each switch is tested: the value must persist, current must truly stop, then recover."
                                    )
                                    else -> localizedLabel(
                                        "Hubungkan pengisi daya agar pengujian henti & pulih arus dapat berjalan.",
                                        "Connect a charger so stop & resume verification can run."
                                    )
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if ((!snapshot.isPlugged || snapshot.isFull) && activeNode == null && !isScanning) {
                                    scheme.error
                                } else {
                                    scheme.onSurfaceVariant
                                },
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (probeEntries.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(scheme.surfaceContainerLow)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            probeEntries.forEach { entry ->
                                val dotColor = when (entry.status) {
                                    ProbeEntryStatus.TESTING -> scheme.tertiary
                                    ProbeEntryStatus.PASSED -> scheme.primary
                                    ProbeEntryStatus.UNSAFE -> scheme.error
                                    ProbeEntryStatus.IGNORED -> scheme.onSurfaceVariant.copy(alpha = 0.45f)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(dotColor)
                                    )
                                    Text(
                                        text = entry.node.shortName,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = entry.detail,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = dotColor,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                isScanning = true
                                hasScannedOnce = true
                                probeEntries.clear()
                                coroutineScope.launch {
                                    val found = runLiveCompatibilityProbe(
                                        activeNode = activeNode,
                                        onEntryUpdate = { updated ->
                                            val idx = probeEntries.indexOfFirst { it.node.path == updated.node.path }
                                            if (idx >= 0) {
                                                probeEntries[idx] = updated
                                            } else {
                                                probeEntries.add(updated)
                                            }
                                        }
                                    )
                                    detectedCandidateCount = probeEntries.size.coerceAtLeast(detectedCandidateCount)
                                    onNodesDiscovered(found)
                                    isScanning = false
                                }
                            },
                            enabled = canStartScan,
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = scheme.primary,
                                contentColor = scheme.onPrimary,
                                disabledContainerColor = scheme.surfaceContainerHighest,
                                disabledContentColor = scheme.onSurfaceVariant.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            Icon(
                                imageVector = if (hasScannedOnce) Icons.Rounded.Refresh else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = when {
                                    isScanning -> localizedLabel("Memindai...", "Probing...")
                                    hasScannedOnce -> localizedLabel("Uji Ulang", "Re-probe")
                                    else -> localizedLabel("Pindai & Uji Node", "Scan & Test")
                                },
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (activeNode != null && !isScanning) {
                            FilledTonalButton(
                                onClick = onResetNode,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.height(46.dp)
                            ) {
                                Text(
                                    text = localizedLabel("Reset", "Reset"),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            item(key = "compat_verified_list") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    BatterySectionHeader(
                        title = localizedLabel(
                            "Jalur Terverifikasi (${compatibleNodes.size})",
                            "Verified Switches (${compatibleNodes.size})"
                        )
                    )

                    if (compatibleNodes.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = null,
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = localizedLabel(
                                    "Belum ada jalur pengisian yang lolos uji.",
                                    "No verified charging switches yet."
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = scheme.onSurfaceVariant
                            )
                            Text(
                                text = localizedLabel(
                                    "Tekan Pindai & Uji Node saat charger terhubung. Jalur dianggap kompatibel hanya bila nilainya menetap, arus benar-benar berhenti (≥3 sampel), DAN pulih kembali. Jalur yang nilainya berubah sendiri atau gagal pulih ditandai merah dan tidak dipakai.",
                                    "Tap Scan & Test while plugged in. A switch is compatible only if its value persists, current truly stops (≥3 samples), AND recovers. A switch whose value auto-resets or fails to recover is flagged red and never used."
                                ),
                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                color = scheme.onSurfaceVariant.copy(alpha = 0.85f)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            compatibleNodes.forEachIndexed { idx, node ->
                                val selected = activeNode?.path == node.path
                                val shape = connectedContainerShape(index = idx, count = compatibleNodes.size)
                                val interactionSource = remember { MutableInteractionSource() }
                                val scaleMod = pressScale(interactionSource, 0.975f)
                                val rowBg by animateColorAsState(
                                    targetValue = if (selected) scheme.secondaryContainer else scheme.surfaceContainerHigh,
                                    animationSpec = tween(200),
                                    label = "compatNodeBg"
                                )
                                val titleColor = if (selected) scheme.onSecondaryContainer else scheme.onSurface
                                val subColor = if (selected) {
                                    scheme.onSecondaryContainer.copy(alpha = 0.82f)
                                } else {
                                    scheme.onSurfaceVariant
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(scaleMod)
                                        .clip(shape)
                                        .background(rowBg)
                                        .clickable(
                                            interactionSource = interactionSource,
                                            indication = null,
                                            enabled = !isScanning
                                        ) { onSelectNode(node) }
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                if (selected) {
                                                    scheme.onSecondaryContainer.copy(alpha = 0.14f)
                                                } else {
                                                    scheme.primary.copy(alpha = 0.14f)
                                                }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Bolt,
                                            contentDescription = null,
                                            tint = if (selected) scheme.onSecondaryContainer else scheme.primary,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = node.shortName,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = titleColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${node.mode} • stop=${node.stopVal} / resume=${node.resumeVal}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = subColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = scheme.onSecondaryContainer,
                                            modifier = Modifier.size(22.dp)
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
}

@Composable
private fun CompatMiniBentoTile(
    icon: ImageVector,
    label: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(scheme.surfaceContainerHigh)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall.copy(
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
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

@Composable
private fun BatteryActionRow(
    index: Int,
    count: Int,
    icon: ImageVector,
    title: String,
    subtitle: String,
    highlightSubtitle: Boolean,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val shape = connectedContainerShape(index = index, count = count)
    val interactionSource = remember { MutableInteractionSource() }
    val scaleMod = pressScale(interactionSource, 0.975f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(scaleMod)
            .clip(shape)
            .background(scheme.surfaceContainerHigh)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .padding(end = 14.dp)
                .size(36.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(scheme.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (highlightSubtitle) scheme.primary else scheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 12.dp)
        )
    }
}

private fun readBatterySnapshot(context: Context): BatteryLiveSnapshot {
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

    return BatteryLiveSnapshot(
        percent = percent,
        isPlugged = plugged || isCharging || isFull,
        isCharging = isCharging,
        isFull = isFull,
        voltageV = voltageV,
        tempC = tempC,
        currentMa = currentMa
    )
}

private fun shellSingleQuote(value: String): String =
    "'" + value.replace("'", "'\\''") + "'"

private fun discoverWritableCandidates(): List<ChargeSwitchNode> {
    if (CHARGE_SWITCH_CANDIDATES.isEmpty()) return emptyList()
    val script = buildString {
        append("for p in")
        CHARGE_SWITCH_CANDIDATES.forEach { append(' ').append(shellSingleQuote(it.path)) }
        append("; do [ -f \"\$p\" ] && echo \"\$p\"; done")
    }
    val present = runSuCommand(script)
        .lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .toSet()
    return CHARGE_SWITCH_CANDIDATES.filter { it.path in present }
}

private suspend fun runLiveCompatibilityProbe(
    activeNode: ChargeSwitchNode?,
    onEntryUpdate: (ProbeLogEntry) -> Unit
): List<ChargeSwitchNode> = withContext(Dispatchers.IO) {
    val compatible = mutableListOf<ChargeSwitchNode>()
    runSuCommand("mkdir -p $LUMINA_CONFIG_DIR && printf '1\\n' > $CHARGE_PROBE_LOCK_FILE")

    try {
        if (activeNode != null) {
            writeSwitchValue(activeNode.path, activeNode.resumeVal)
            delay(PROBE_BASELINE_DELAY_MS)
        }
        val existingCandidates = discoverWritableCandidates()

        existingCandidates.forEach { candidate ->
            val effective = if (candidate.dynamicResume) {
                val original = readNodeValue(candidate.path)
                if (original.isEmpty() ||
                    normalizeNodeValue(original) == normalizeNodeValue(candidate.stopVal)
                ) {
                    withContext(Dispatchers.Main) {
                        onEntryUpdate(
                            ProbeLogEntry(
                                node = candidate,
                                status = ProbeEntryStatus.IGNORED,
                                detail = localizedLabel("Nilai awal tak terbaca", "No baseline value")
                            )
                        )
                    }
                    delay(300L)
                    return@forEach
                }
                candidate.copy(resumeVal = original, dynamicResume = false)
            } else {
                candidate
            }

            withContext(Dispatchers.Main) {
                onEntryUpdate(
                    ProbeLogEntry(
                        node = effective,
                        status = ProbeEntryStatus.TESTING,
                        detail = localizedLabel("Menguji...", "Testing...")
                    )
                )
            }

            val outcome = probeChargeSwitch(effective)
            if (outcome.passed) {
                compatible.add(effective)
            }

            val status = when {
                outcome.passed -> ProbeEntryStatus.PASSED
                outcome.stopped && !outcome.resumed -> ProbeEntryStatus.UNSAFE
                else -> ProbeEntryStatus.IGNORED
            }
            val detail = when {
                outcome.passed -> localizedLabel("Lolos", "Passed")
                !outcome.startedCharging -> localizedLabel("Perlu charger", "Needs charger")
                !outcome.persistent -> localizedLabel("Nilai tidak menetap", "Value resets")
                outcome.weakCurrent -> localizedLabel("Arus terlalu rendah", "Current too low")
                outcome.stopped && !outcome.resumed -> localizedLabel("Gagal pulih", "No resume")
                else -> localizedLabel("Tidak merespons", "No response")
            }

            withContext(Dispatchers.Main) {
                onEntryUpdate(ProbeLogEntry(node = effective, status = status, detail = detail))
            }

            delay(600L)
        }
    } finally {
        runSuCommand("rm -f $CHARGE_PROBE_LOCK_FILE")
    }

    compatible
}

private suspend fun probeChargeSwitch(node: ChargeSwitchNode): ProbeOutcome {
    writeSwitchValue(node.path, node.resumeVal)
    delay(PROBE_BASELINE_DELAY_MS)

    val baseline = readChargeTelemetry()
    val startedCharging = isChargingStatus(baseline.status)
    val baselineMag = abs(baseline.currentUa)
    var persistent = false
    var stopped = false
    var resumed = true

    try {
        writeSwitchValue(node.path, node.stopVal)
        delay(PROBE_PERSIST_DELAY_MS)

        val readback = readNodeValue(node.path)
        persistent = if (readback.isEmpty()) {
            true
        } else {
            normalizeNodeValue(readback) == normalizeNodeValue(node.stopVal)
        }

        if (persistent) {
            stopped = awaitChargeStopped(baselineMag)
        }
    } finally {
        writeSwitchValue(node.path, node.resumeVal)
    }

    if (startedCharging && persistent && stopped) {
        resumed = awaitChargeResumed(baseline.currentUa)
    }

    return ProbeOutcome(
        startedCharging = startedCharging,
        persistent = persistent,
        stopped = stopped,
        resumed = resumed,
        weakCurrent = baselineMag < PROBE_MIN_CURRENT_UA
    )
}

private suspend fun awaitChargeStopped(baselineCurrentUa: Long): Boolean {
    val hasBaseline = baselineCurrentUa >= PROBE_MIN_CURRENT_UA
    val threshold = minOf(PROBE_STOPPED_CURRENT_UA, maxOf(50_000L, baselineCurrentUa * 20L / 100L))
    val deadline = System.currentTimeMillis() + PROBE_STOP_TIMEOUT_MS
    var lowStreak = 0
    while (System.currentTimeMillis() < deadline) {
        delay(PROBE_SAMPLE_INTERVAL_MS)
        val telemetry = readChargeTelemetry()
        val currentMag = abs(telemetry.currentUa)
        if (isStoppedStatus(telemetry.status)) {
            return true
        }
        val low = hasBaseline && currentMag <= threshold
        if (low) {
            lowStreak += 1
            if (lowStreak >= PROBE_STABLE_SAMPLES) {
                return true
            }
        } else {
            lowStreak = 0
        }
    }
    return false
}

private suspend fun awaitChargeResumed(baselineCurrentUa: Long): Boolean {
    val baselineMag = abs(baselineCurrentUa)
    val target = maxOf(PROBE_RESUME_CURRENT_UA, baselineMag * 40L / 100L)
    val deadline = System.currentTimeMillis() + PROBE_RESUME_TIMEOUT_MS
    var highStreak = 0
    while (System.currentTimeMillis() < deadline) {
        delay(PROBE_SAMPLE_INTERVAL_MS)
        val telemetry = readChargeTelemetry()
        val currentMag = abs(telemetry.currentUa)
        val signOk = baselineCurrentUa == 0L ||
            (telemetry.currentUa != 0L && (baselineCurrentUa > 0L) == (telemetry.currentUa > 0L))
        if (signOk && currentMag >= target) {
            highStreak += 1
            if (highStreak >= 2) {
                return true
            }
        } else {
            highStreak = 0
        }
    }
    return false
}

private fun readChargeTelemetry(): ChargeTelemetry {
    val out = runSuCommand(
        "cat /sys/class/power_supply/battery/status 2>/dev/null; printf '\\n--LUMINA--\\n'; " +
            "cat /sys/class/power_supply/battery/current_now 2>/dev/null || " +
            "cat /sys/class/power_supply/bms/current_now 2>/dev/null; printf '\\n--LUMINA--\\n'; " +
            "cat /sys/class/power_supply/battery/voltage_now 2>/dev/null || " +
            "cat /sys/class/power_supply/bms/voltage_now 2>/dev/null"
    )
    val parts = out.split("--LUMINA--")
    val status = parts.getOrNull(0)?.trim().orEmpty()
    val currentRaw = parts.getOrNull(1)?.trim()?.toLongOrNull() ?: 0L
    val voltageRaw = parts.getOrNull(2)?.trim()?.toLongOrNull() ?: 0L
    return ChargeTelemetry(
        status = status,
        currentUa = normalizeCurrentUa(currentRaw),
        voltageUv = normalizeVoltageUv(voltageRaw)
    )
}

private fun readNodeValue(path: String): String =
    runSuCommand("cat ${shellSingleQuote(path)} 2>/dev/null").trim()

private fun normalizeNodeValue(value: String): String =
    value.trim().replace(Regex("\\s+"), " ")

private fun normalizeCurrentUa(raw: Long): Long =
    if (abs(raw) in 1L..20_000L) raw * 1000L else raw

private fun normalizeVoltageUv(raw: Long): Long =
    if (abs(raw) in 1L..100_000L) raw * 1000L else raw

private fun isChargingStatus(status: String): Boolean =
    status.equals("Charging", ignoreCase = true) || status.equals("Full", ignoreCase = true)

private fun isStoppedStatus(status: String): Boolean =
    status.equals("Not charging", ignoreCase = true) || status.equals("Discharging", ignoreCase = true)

private fun saveChargeSwitchNode(node: ChargeSwitchNode) {
    val payload = node.serialize().replace("'", "")
    runSuCommand("mkdir -p $LUMINA_CONFIG_DIR && printf '%s\\n' '$payload' > $CHARGE_SWITCH_FILE")
}

private fun writeSwitchValue(path: String, value: String) {
    val safePath = shellSingleQuote(path)
    val safeVal = shellSingleQuote(value.replace("'", ""))
    runSuCommand("printf '%s\\n' $safeVal > $safePath 2>/dev/null")
}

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

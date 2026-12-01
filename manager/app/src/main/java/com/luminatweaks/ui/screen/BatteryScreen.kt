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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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

private val BatterySlideDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
private val BatterySlideAccelerate = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)

private data class ChargeSwitchNode(
    val path: String,
    val stopVal: String,
    val resumeVal: String,
    val mode: String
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
    @Volatile var enabled: Boolean? = null
    @Volatile var targetPercent: Int? = null
    @Volatile var activeNode: ChargeSwitchNode? = null
    @Volatile var compatibleNodes: List<ChargeSwitchNode> = emptyList()
}

private val CHARGE_SWITCH_CANDIDATES = listOf(
    ChargeSwitchNode("/sys/class/power_supply/battery/charging_enabled", "0", "1", "Bypass"),
    ChargeSwitchNode("/sys/class/power_supply/battery/battery_charging_enabled", "0", "1", "Bypass"),
    ChargeSwitchNode("/sys/class/power_supply/battery/mmi_charging_enable", "0", "1", "Bypass"),
    ChargeSwitchNode("/sys/class/power_supply/battery/chg_enable", "0", "1", "Bypass"),
    ChargeSwitchNode("/sys/class/power_supply/mtk-master-charger/charging_enabled", "0", "1", "Bypass"),
    ChargeSwitchNode("/sys/class/power_supply/battery/batt_slate_mode", "1", "0", "Bypass"),
    ChargeSwitchNode("/sys/class/power_supply/battery/charge_disable", "1", "0", "Cut-off"),
    ChargeSwitchNode("/sys/class/power_supply/battery/stop_charging_enable", "1", "0", "Cut-off"),
    ChargeSwitchNode("/sys/class/power_supply/battery/input_suspend", "1", "0", "Cut-off"),
    ChargeSwitchNode("/sys/class/power_supply/usb/input_suspend", "1", "0", "Cut-off"),
    ChargeSwitchNode("/proc/mtk_battery_cmd/current_cmd", "0 1", "0 0", "MTK Cut-off")
)

@Composable
fun BatteryScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()

    var showCompatibilityPage by remember { mutableStateOf(false) }
    var isLimitEnabled by remember { mutableStateOf(BatteryUiCache.enabled ?: false) }
    var targetPercent by remember { mutableFloatStateOf((BatteryUiCache.targetPercent ?: 80).toFloat()) }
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
            val parsedEnabled = enabledRaw == "1" && parsedNode != null
            val parsedTarget = targetRaw.toIntOrNull()?.coerceIn(70, 95) ?: 80

            BatteryUiCache.activeNode = parsedNode
            BatteryUiCache.enabled = parsedEnabled
            BatteryUiCache.targetPercent = parsedTarget
            if (parsedNode != null && BatteryUiCache.compatibleNodes.none { it.path == parsedNode.path }) {
                BatteryUiCache.compatibleNodes = listOf(parsedNode) + BatteryUiCache.compatibleNodes
            }

            withContext(Dispatchers.Main) {
                activeNode = parsedNode
                isLimitEnabled = parsedEnabled
                targetPercent = parsedTarget.toFloat()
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
            isLimitEnabled = isLimitEnabled,
            targetPercent = targetPercent,
            onToggleLimit = { next ->
                if (activeNode == null) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    showCompatibilityPage = true
                } else {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    isLimitEnabled = next
                    BatteryUiCache.enabled = next
                    coroutineScope.launch(Dispatchers.IO) {
                        val flagVal = if (next) "1" else "0"
                        runSuCommand("mkdir -p $LUMINA_CONFIG_DIR && echo $flagVal > $CHARGE_LIMIT_ENABLED_FILE")
                    }
                }
            },
            onTargetPercentChange = { draft ->
                targetPercent = draft
            },
            onTargetPercentFinished = {
                val snapped = targetPercent.roundToInt().coerceIn(70, 95)
                targetPercent = snapped.toFloat()
                BatteryUiCache.targetPercent = snapped
                coroutineScope.launch(Dispatchers.IO) {
                    runSuCommand("mkdir -p $LUMINA_CONFIG_DIR && echo $snapped > $CHARGE_LIMIT_TARGET_FILE")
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
                        if (activeNode == null && nodes.isNotEmpty()) {
                            val first = nodes.first()
                            activeNode = first
                            BatteryUiCache.activeNode = first
                            coroutineScope.launch(Dispatchers.IO) {
                                saveChargeSwitchNode(first)
                            }
                        }
                    },
                    onSelectNode = { node ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        activeNode = node
                        BatteryUiCache.activeNode = node
                        coroutineScope.launch(Dispatchers.IO) {
                            saveChargeSwitchNode(node)
                        }
                    },
                    onResetNode = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val prev = activeNode
                        activeNode = null
                        isLimitEnabled = false
                        BatteryUiCache.activeNode = null
                        BatteryUiCache.enabled = false
                        coroutineScope.launch(Dispatchers.IO) {
                            runSuCommand("echo 0 > $CHARGE_LIMIT_ENABLED_FILE && rm -f $CHARGE_SWITCH_FILE")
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
    isLimitEnabled: Boolean,
    targetPercent: Float,
    onToggleLimit: (Boolean) -> Unit,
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
    val targetInt = targetPercent.roundToInt().coerceIn(70, 95)
    val resumeInt = (targetInt - 5).coerceAtLeast(20)
    val isNodeReady = activeNode != null
    val isPausedAtLimit = isLimitEnabled && isNodeReady && snapshot.percent >= targetInt && !snapshot.isCharging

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
                    isLimitEnabled = isLimitEnabled,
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
                        BatterySwitchRow(
                            index = 0,
                            count = 3,
                            icon = Icons.Rounded.BatterySaver,
                            title = localizedLabel("Batas Pengisian Otomatis", "Auto Charge Limit"),
                            subtitle = if (!isNodeReady) {
                                localizedLabel("Perlu pemeriksaan kompatibilitas terlebih dahulu", "Requires compatibility check first")
                            } else if (isLimitEnabled) {
                                localizedLabel(
                                    "Jeda di $targetInt% • Lanjut otomatis di $resumeInt%",
                                    "Pause at $targetInt% • Resume at $resumeInt%"
                                )
                            } else {
                                localizedLabel(
                                    "Hentikan pengisian di batas sehat harian",
                                    "Stop charging at your daily health target"
                                )
                            },
                            checked = isLimitEnabled,
                            enabled = isNodeReady,
                            onCheckedChange = onToggleLimit
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(connectedContainerShape(index = 1, count = 3))
                                .background(scheme.surfaceContainerHigh)
                                .alpha(if (isNodeReady) 1f else 0.55f)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = localizedLabel("Batas Penghentian", "Cut-off Limit"),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = scheme.onSurface
                                    )
                                    Text(
                                        text = localizedLabel(
                                            "Pengisian lanjut lagi jika turun ke $resumeInt%",
                                            "Resumes automatically once level drops to $resumeInt%"
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = scheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "$targetInt%",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = scheme.primary
                                )
                            }

                            Slider(
                                value = targetPercent,
                                onValueChange = { raw ->
                                    sliderHaptics(raw, 70f..95f, 0)
                                    onTargetPercentChange(raw)
                                },
                                onValueChangeFinished = onTargetPercentFinished,
                                valueRange = 70f..95f,
                                enabled = isNodeReady
                            )
                        }

                        BatteryActionRow(
                            index = 2,
                            count = 3,
                            icon = if (isNodeReady) Icons.Rounded.Verified else Icons.Rounded.Search,
                            title = localizedLabel("Pemeriksaan Kompatibilitas", "Compatibility Check"),
                            subtitle = if (activeNode != null) {
                                "${activeNode.mode} • ${activeNode.shortName}"
                            } else {
                                localizedLabel(
                                    "Pindai & verifikasi node kontrol pengisian",
                                    "Scan & verify kernel charge switch nodes"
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
                            "Membatasi pengisian di kisaran 80% mengurangi tegangan tinggi berkepanjangan pada sel Li-ion. Pengaman batas bawah 20% memastikan pengisian tidak pernah dijeda saat baterai kritis, dan jalur daya otomatis kembali normal jika fitur dimatikan atau perangkat restart.",
                            "Limiting charge around 80% reduces prolonged high-voltage stress on Li-ion cells. A 20% hard floor ensures charging is never paused when low, and normal charging is always restored when disabled or rebooted."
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
    isLimitEnabled: Boolean,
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
                    text = if (isNodeReady) {
                        localizedLabel("Node Siap", "Node Ready")
                    } else {
                        localizedLabel("Perlu Setup", "Need Setup")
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

        // Progress bar dengan penanda batas pengisian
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

            if (isLimitEnabled && isNodeReady) {
                val targetFrac = (targetPercent / 100f).coerceIn(0.70f, 0.95f)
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

    var isScanning by remember { mutableStateOf(false) }
    var scanStatusText by remember { mutableStateOf<String?>(null) }
    var hasScannedOnce by remember { mutableStateOf(false) }

    val canStartScan = snapshot.isPlugged && !isScanning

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
                            text = localizedLabel("Pemeriksaan Kompatibilitas", "Compatibility Check"),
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
            item(key = "compat_status") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    BatterySectionHeader(
                        title = localizedLabel("Status Saat Ini", "Current Status")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(26.dp))
                            .background(scheme.surfaceContainerHigh)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(
                                    if (activeNode != null) {
                                        scheme.primary.copy(alpha = 0.16f)
                                    } else {
                                        scheme.error.copy(alpha = 0.14f)
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (activeNode != null) Icons.Rounded.Verified else Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = if (activeNode != null) scheme.primary else scheme.error,
                                modifier = Modifier.size(21.dp)
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = if (activeNode != null) {
                                    localizedLabel("SIAP • ${activeNode.mode}", "READY • ${activeNode.mode}")
                                } else {
                                    "NEED_SETUP"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = activeNode?.shortName ?: localizedLabel(
                                    "Belum ada node kontrol pengisian dipilih",
                                    "No charge switch node selected yet"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (activeNode != null && !isScanning) {
                            TextButton(onClick = onResetNode) {
                                Text(
                                    text = localizedLabel("Reset", "Reset"),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            item(key = "compat_diagnostic_runner") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    BatterySectionHeader(
                        title = localizedLabel("Diagnostik", "Diagnostics")
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(26.dp))
                            .background(scheme.surfaceContainerHigh)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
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
                                if (isScanning) {
                                    CircularWavyProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        color = scheme.primary,
                                        trackColor = scheme.primary.copy(alpha = 0.22f)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = scheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = localizedLabel("Pindai & Uji Node Kernel", "Scan & Verify Kernel Nodes"),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = scheme.onSurface
                                )
                                Text(
                                    text = when {
                                        isScanning -> scanStatusText ?: localizedLabel("Memindai kandidat node...", "Scanning candidate nodes...")
                                        snapshot.isPlugged -> localizedLabel(
                                            "Pengisi daya terdeteksi (${snapshot.percent}%). Siap memulai pengujian.",
                                            "Charger detected (${snapshot.percent}%). Ready to run probe."
                                        )
                                        else -> localizedLabel(
                                            "Sambungan pengisi daya belum terdeteksi. Colokkan charger untuk menjalankan diagnostik.",
                                            "No charger detected. Plug in a charger before running diagnostics."
                                        )
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (!snapshot.isPlugged && !isScanning) {
                                        scheme.error
                                    } else {
                                        scheme.onSurfaceVariant
                                    }
                                )
                            }
                        }

                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                isScanning = true
                                hasScannedOnce = true
                                scanStatusText = localizedLabel(
                                    "Mencari kandidat node di sysfs...",
                                    "Discovering sysfs candidate nodes..."
                                )
                                coroutineScope.launch {
                                    val found = runLiveCompatibilityProbe(
                                        onProgress = { msg -> scanStatusText = msg }
                                    )
                                    onNodesDiscovered(found)
                                    scanStatusText = if (found.isNotEmpty()) {
                                        localizedLabel(
                                            "Selesai • ${found.size} node kompatibel ditemukan",
                                            "Done • ${found.size} compatible node(s) found"
                                        )
                                    } else {
                                        localizedLabel(
                                            "Selesai • Tidak ada node yang merespons",
                                            "Done • No responsive node found"
                                        )
                                    }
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
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Icon(
                                imageVector = if (hasScannedOnce) Icons.Rounded.Refresh else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = when {
                                    isScanning -> localizedLabel("Sedang memeriksa...", "Running diagnostics...")
                                    hasScannedOnce -> localizedLabel("Uji ulang kompatibilitas", "Re-run compatibility check")
                                    else -> localizedLabel("Mulai pemeriksaan kompatibilitas", "Start compatibility check")
                                },
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            item(key = "compat_results_group") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    BatterySectionHeader(
                        title = localizedLabel(
                            "Node Target Tersedia (${compatibleNodes.size})",
                            "Compatible Target Nodes (${compatibleNodes.size})"
                        )
                    )

                    if (compatibleNodes.isEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(26.dp))
                                .background(scheme.surfaceContainerHigh)
                                .padding(horizontal = 16.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(scheme.surfaceContainerHighest),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = scheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = localizedLabel("Belum ada node kompatibel", "No compatible nodes yet"),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = scheme.onSurface
                                )
                                Text(
                                    text = localizedLabel(
                                        "Jalankan diagnostik di atas saat charger terhubung untuk memverifikasi node pengisian kernel.",
                                        "Run diagnostics above while plugged in to verify supported kernel switches."
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant
                                )
                            }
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
                                            text = "${node.mode} • stop=${node.stopVal}, resume=${node.resumeVal}",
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
private fun BatterySwitchRow(
    index: Int,
    count: Int,
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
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
                indication = null
            ) { onCheckedChange(!checked) }
            .alpha(if (enabled) 1f else 0.72f)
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
                color = scheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier.padding(start = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
                interactionSource = interactionSource,
                thumbContent = {
                    if (checked) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(SwitchDefaults.IconSize)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = null,
                            tint = scheme.surfaceContainerHighest,
                            modifier = Modifier.size(SwitchDefaults.IconSize)
                        )
                    }
                }
            )
        }
    }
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

private suspend fun runLiveCompatibilityProbe(
    onProgress: (String) -> Unit
): List<ChargeSwitchNode> = withContext(Dispatchers.IO) {
    val compatible = mutableListOf<ChargeSwitchNode>()
    runSuCommand("mkdir -p $LUMINA_CONFIG_DIR && echo 1 > $CHARGE_PROBE_LOCK_FILE")

    try {
        // Saring kandidat yang benar-benar ada & bisa ditulis di perangkat
        val existingCandidates = CHARGE_SWITCH_CANDIDATES.filter { node ->
            runSuCommand("[ -w '${node.path}' ] && echo YES || echo NO").trim() == "YES"
        }

        val total = existingCandidates.size
        existingCandidates.forEachIndexed { idx, node ->
            withContext(Dispatchers.Main) {
                onProgress(
                    localizedLabel(
                        "Menguji (${idx + 1}/$total): ${node.shortName}",
                        "Testing (${idx + 1}/$total): ${node.shortName}"
                    )
                )
            }

            val beforeStatus = readSysfsBatteryStatus()
            val beforeCur = readSysfsCurrentUa()

            writeSwitchValue(node.path, node.stopVal)
            delay(1800L)

            val afterStatus = readSysfsBatteryStatus()
            val afterCur = readSysfsCurrentUa()

            // Wajib kembalikan ke normal seketika setelah pembacaan
            writeSwitchValue(node.path, node.resumeVal)

            val statusStopped = afterStatus.equals("Not charging", ignoreCase = true) ||
                afterStatus.equals("Discharging", ignoreCase = true)
            val statusChanged = beforeStatus.equals("Charging", ignoreCase = true) && statusStopped

            val beforeMag = abs(beforeCur)
            val afterMag = abs(afterCur)
            val currentDropped = beforeMag >= 100_000L && (
                afterMag <= 50_000L ||
                    (beforeCur != 0L && afterCur != 0L && ((beforeCur > 0L) != (afterCur > 0L))) ||
                    afterMag <= (beforeMag * 35L / 100L)
                )

            if (statusChanged || currentDropped) {
                compatible.add(node)
            }

            delay(750L)
        }
    } finally {
        runSuCommand("rm -f $CHARGE_PROBE_LOCK_FILE")
    }

    compatible
}

private fun saveChargeSwitchNode(node: ChargeSwitchNode) {
    val payload = node.serialize().replace("'", "")
    runSuCommand("mkdir -p $LUMINA_CONFIG_DIR && printf '%s\n' '$payload' > $CHARGE_SWITCH_FILE")
}

private fun writeSwitchValue(path: String, value: String) {
    val safeVal = value.replace("'", "")
    runSuCommand("printf '%s\n' '$safeVal' > '$path' 2>/dev/null")
}

private fun readSysfsBatteryStatus(): String {
    return runSuCommand("cat /sys/class/power_supply/battery/status 2>/dev/null").trim()
}

private fun readSysfsCurrentUa(): Long {
    val raw = runSuCommand(
        "cat /sys/class/power_supply/battery/current_now 2>/dev/null || cat /sys/class/power_supply/bms/current_now 2>/dev/null"
    ).trim().toLongOrNull() ?: 0L
    return if (abs(raw) in 1L..20_000L) raw * 1000L else raw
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

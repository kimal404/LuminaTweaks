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

import android.app.ActivityManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luminatweaks.R
import com.luminatweaks.data.ConfigRepository
import com.luminatweaks.ui.component.LuminaBackButton
import com.luminatweaks.ui.component.luminaHazeHeader
import com.luminatweaks.ui.component.pressScale
import com.luminatweaks.ui.component.rememberSliderHaptics
import com.luminatweaks.ui.theme.LocalCornerRadius
import com.luminatweaks.ui.theme.LocalFloatingNavBar
import com.luminatweaks.util.DeviceUtil
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val ZRAM_OEM_DEFAULT_PATH = "/data/adb/.config/lumina/zram_oem_default"

private data class ZramMemorySnapshot(
    val ramTotalMb: Long = 0L,
    val ramUsedMb: Long = 0L,
    val zramTotalMb: Long = 0L,
    val zramUsedMb: Long = 0L
) {
    val ramPercent: Int
        get() = if (ramTotalMb > 0L) ((ramUsedMb * 100L) / ramTotalMb).toInt().coerceIn(0, 100) else 0

    val zramPercent: Int
        get() = if (zramTotalMb > 0L) ((zramUsedMb * 100L) / zramTotalMb).toInt().coerceIn(0, 100) else 0
}

private data class ZramOemDefault(
    val disksizeBytes: Long,
    val sizeGb: Int,
    val algorithm: String,
    val swappiness: Int
)

private data class MemoryZramInit(
    val physicalRamGb: Int,
    val zramSizeGb: Int,
    val kernelDisksizeBytes: Long,
    val algorithm: String,
    val algorithms: List<String>,
    val swappiness: Float,
    val oemDefault: ZramOemDefault?,
    val usage: ZramMemorySnapshot,
    val needsReapply: Boolean
)

@Composable
fun MemoryZramScreen(
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val isFloating = LocalFloatingNavBar.current

    var physicalRamGb by remember { mutableIntStateOf(8) }
    var zramSizeGb by remember { mutableIntStateOf(4) }
    var kernelDisksizeBytes by remember { mutableLongStateOf(0L) }
    var selectedAlgorithm by remember { mutableStateOf("lz4") }
    var algorithms by remember { mutableStateOf(listOf("zstd", "lz4", "lzo-rle", "lzo")) }
    var swappinessValue by remember { mutableFloatStateOf(60f) }
    var oemDefault by remember { mutableStateOf<ZramOemDefault?>(null) }
    var usage by remember { mutableStateOf(readZramMemorySnapshot(context)) }

    var showSizeSheet by remember { mutableStateOf(false) }
    var showAlgorithmSheet by remember { mutableStateOf(false) }
    var isDroppingCaches by remember { mutableStateOf(false) }
    var isTrimmingStorage by remember { mutableStateOf(false) }
    var isLoaded by remember { mutableStateOf(false) }

    val maxZramLimit = remember(physicalRamGb) {
        (physicalRamGb * 1.5).roundToInt().coerceAtLeast(4)
    }

    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) {
            val totalRam = DeviceUtil.getTotalRamGb(context)
            val currentZram = DeviceUtil.getCurrentZramDisksizeGb()
            val diskBytes = readZramDisksizeBytes()
            val currentSwap = DeviceUtil.getSwappiness()
            val activeAlgo = DeviceUtil.getActiveZramAlgorithm()
            val availableAlgos = DeviceUtil.getAvailableZramAlgorithms()
            val dynamicMax = (totalRam * 1.5).roundToInt().coerceAtLeast(4)
            val oem = readZramOemDefault(dynamicMax)
            val mem = readZramMemorySnapshot(context)

            val state = ConfigRepository.getTweaksState(forceRefresh = true)
            val targetZramSize = if (state.zramSizeGb > 0) state.zramSizeGb else currentZram
            val targetAlgo = if (state.zramAlgorithm.isNotBlank()) state.zramAlgorithm else activeAlgo
            val targetSwap = if (state.swappiness in 0..200) state.swappiness else currentSwap
            val needsReapply = targetZramSize != currentZram ||
                !targetAlgo.equals(activeAlgo, ignoreCase = true) ||
                targetSwap != currentSwap

            MemoryZramInit(
                physicalRamGb = totalRam,
                zramSizeGb = targetZramSize.coerceIn(1, dynamicMax),
                kernelDisksizeBytes = diskBytes,
                algorithm = targetAlgo,
                algorithms = availableAlgos,
                swappiness = targetSwap.coerceIn(0, 200).toFloat(),
                oemDefault = oem,
                usage = mem,
                needsReapply = needsReapply
            )
        }

        physicalRamGb = loaded.physicalRamGb
        zramSizeGb = loaded.zramSizeGb
        kernelDisksizeBytes = loaded.kernelDisksizeBytes
        selectedAlgorithm = loaded.algorithm
        if (loaded.algorithms.isNotEmpty()) {
            algorithms = loaded.algorithms
        }
        swappinessValue = loaded.swappiness
        oemDefault = loaded.oemDefault
        usage = loaded.usage
        isLoaded = true

        if (loaded.needsReapply) {
            ConfigRepository.reapplyGlobalTweaks()
        }
    }

    LaunchedEffect(Unit) {
        while (isActive) {
            delay(2500L)
            val latest = withContext(Dispatchers.IO) {
                readZramMemorySnapshot(context) to readZramDisksizeBytes()
            }
            usage = latest.first
            if (latest.second > 0L) {
                kernelDisksizeBytes = latest.second
            }
        }
    }

    val zramSizeDisplay = remember(kernelDisksizeBytes, zramSizeGb) {
        if (kernelDisksizeBytes > 0L) {
            formatZramBytesGb(kernelDisksizeBytes)
        } else {
            "$zramSizeGb GB"
        }
    }

    val sizeOptions = remember(maxZramLimit) {
        (1..maxZramLimit).map { gb -> gb to "$gb GB" }
    }

    val algorithmOptions = remember(algorithms, selectedAlgorithm) {
        (algorithms + selectedAlgorithm)
            .filter { it.isNotBlank() }
            .distinct()
            .map { it to it }
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomPadding = if (isFloating) 112.dp + navInset else 28.dp + navInset
    val fadeSurface = MaterialTheme.colorScheme.background
    val hazeState = remember { HazeState() }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0.dp),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Box(
                modifier = Modifier.luminaHazeHeader(
                    hazeState = hazeState,
                    surfaceColor = fadeSurface,
                    overlappedFraction = scrollBehavior.state.overlappedFraction
                )
            ) {
                LargeFlexibleTopAppBar(
                    navigationIcon = { LuminaBackButton(onBack = onBack) },
                    title = {
                        Text(
                            text = "zRAM",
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
                    windowInsets = WindowInsets(0, 0, 0, 0)
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = hazeState),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 4.dp,
                bottom = bottomPadding,
                start = 16.dp,
                end = 16.dp
            )
        ) {
            item(key = "header_memory") {
                ZramSectionHeader(
                    title = localizedLabel("Memori", "Memory"),
                    topPadding = 8.dp
                )
            }

            item(key = "memory_rings") {
                ZramMemoryRingCard(usage = usage)
            }

            item(key = "header_zram") {
                ZramSectionHeader(title = "zRAM")
            }

            item(key = "group_zram") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    ZramCleanRow(
                        shape = connectedContainerShape(index = 0, count = 4),
                        title = localizedLabel("Ukuran zRAM", "zRAM size"),
                        subtitle = zramSizeDisplay,
                        onClick = { showSizeSheet = true }
                    )

                    ZramCleanRow(
                        shape = connectedContainerShape(index = 1, count = 4),
                        title = stringResource(R.string.memory_zram_compression),
                        subtitle = selectedAlgorithm,
                        onClick = { showAlgorithmSheet = true }
                    )

                    ZramSwappinessCleanRow(
                        shape = connectedContainerShape(index = 2, count = 4),
                        value = swappinessValue,
                        onValueChange = { swappinessValue = it },
                        onValueChangeFinished = {
                            val snapped = ((swappinessValue / 5f).roundToInt() * 5).coerceIn(0, 200)
                            swappinessValue = snapped.toFloat()
                            coroutineScope.launch {
                                ConfigRepository.setZramConfig(swappiness = snapped)
                            }
                        }
                    )

                    val oem = oemDefault
                    val oemSubtitle = if (oem != null) {
                        "${formatZramBytesGb(oem.disksizeBytes)} · ${oem.algorithm} · Swappiness ${oem.swappiness}"
                    } else {
                        localizedLabel(
                            "Reboot sekali untuk mendeteksi bawaan ROM",
                            "Reboot once to detect ROM defaults"
                        )
                    }

                    ZramCleanRow(
                        shape = connectedContainerShape(index = 3, count = 4),
                        title = localizedLabel("Default bawaan", "OEM default"),
                        subtitle = oemSubtitle,
                        enabled = oem != null,
                        onClick = {
                            val target = oem ?: return@ZramCleanRow
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            zramSizeGb = target.sizeGb
                            kernelDisksizeBytes = target.sizeGb.toLong() * 1024L * 1024L * 1024L
                            selectedAlgorithm = target.algorithm
                            swappinessValue = target.swappiness.toFloat()
                            coroutineScope.launch {
                                ConfigRepository.setZramConfig(
                                    sizeGb = target.sizeGb,
                                    algorithm = target.algorithm,
                                    swappiness = target.swappiness
                                )
                                delay(900L)
                                val refreshed = withContext(Dispatchers.IO) {
                                    readZramMemorySnapshot(context) to readZramDisksizeBytes()
                                }
                                usage = refreshed.first
                                if (refreshed.second > 0L) {
                                    kernelDisksizeBytes = refreshed.second
                                }
                            }
                        }
                    )
                }
            }

            item(key = "header_maintenance") {
                ZramSectionHeader(title = stringResource(R.string.memory_section_maintenance))
            }

            item(key = "group_maintenance") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    ZramCleanRow(
                        shape = connectedContainerShape(index = 0, count = 2),
                        title = stringResource(R.string.memory_action_drop_caches),
                        subtitle = if (isDroppingCaches) {
                            localizedLabel("Membersihkan cache...", "Clearing caches...")
                        } else {
                            stringResource(R.string.memory_action_drop_caches_desc)
                        },
                        enabled = !isDroppingCaches,
                        onClick = {
                            isDroppingCaches = true
                            coroutineScope.launch {
                                withContext(Dispatchers.IO) {
                                    runSuZram("echo 3 > /proc/sys/vm/drop_caches")
                                }
                                usage = withContext(Dispatchers.IO) {
                                    readZramMemorySnapshot(context)
                                }
                                isDroppingCaches = false
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.toast_drop_caches_success),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    )

                    ZramCleanRow(
                        shape = connectedContainerShape(index = 1, count = 2),
                        title = stringResource(R.string.memory_action_fstrim),
                        subtitle = if (isTrimmingStorage) {
                            localizedLabel("Menjalankan FSTRIM...", "Running FSTRIM...")
                        } else {
                            stringResource(R.string.memory_action_fstrim_desc)
                        },
                        enabled = !isTrimmingStorage,
                        onClick = {
                            isTrimmingStorage = true
                            coroutineScope.launch {
                                withContext(Dispatchers.IO) {
                                    runSuZram("fstrim -v /data")
                                }
                                isTrimmingStorage = false
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.toast_fstrim_success),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    )
                }
            }
        }

        if (!isLoaded) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }
    }

    ZramOptionSheet(
        show = showSizeSheet,
        title = localizedLabel("Ukuran zRAM", "zRAM size"),
        options = sizeOptions,
        isSelected = { it == zramSizeGb },
        onSelect = { sizeGb ->
            zramSizeGb = sizeGb
            kernelDisksizeBytes = sizeGb.toLong() * 1024L * 1024L * 1024L
            coroutineScope.launch {
                ConfigRepository.setZramConfig(sizeGb = sizeGb)
                delay(900L)
                val refreshed = withContext(Dispatchers.IO) {
                    readZramMemorySnapshot(context) to readZramDisksizeBytes()
                }
                usage = refreshed.first
                if (refreshed.second > 0L) {
                    kernelDisksizeBytes = refreshed.second
                }
            }
        },
        onDismiss = { showSizeSheet = false }
    )

    ZramOptionSheet(
        show = showAlgorithmSheet,
        title = stringResource(R.string.dialog_select_compression),
        options = algorithmOptions,
        isSelected = { it.equals(selectedAlgorithm, ignoreCase = true) },
        onSelect = { algo ->
            selectedAlgorithm = algo
            coroutineScope.launch {
                ConfigRepository.setZramConfig(algorithm = algo)
            }
        },
        onDismiss = { showAlgorithmSheet = false }
    )
}

@Composable
private fun ZramSectionHeader(
    title: String,
    topPadding: androidx.compose.ui.unit.Dp = 20.dp
) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(
            start = 12.dp,
            end = 12.dp,
            top = topPadding,
            bottom = 8.dp
        )
    )
}

@Composable
private fun ZramMemoryRingCard(
    usage: ZramMemorySnapshot,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LocalCornerRadius.current))
            .background(scheme.surfaceContainerLow)
            .padding(horizontal = 18.dp, vertical = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ZramRingMetric(
            label = "RAM",
            percent = usage.ramPercent,
            totalMb = usage.ramTotalMb,
            usedMb = usage.ramUsedMb,
            modifier = Modifier.weight(1f)
        )
        ZramRingMetric(
            label = "zRAM",
            percent = usage.zramPercent,
            totalMb = usage.zramTotalMb,
            usedMb = usage.zramUsedMb,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ZramRingMetric(
    label: String,
    percent: Int,
    totalMb: Long,
    usedMb: Long,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val animatedSweep by animateFloatAsState(
        targetValue = (percent.coerceIn(0, 100) / 100f) * 360f,
        animationSpec = spring(stiffness = 260f),
        label = "zramRingSweep"
    )

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier.size(60.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokePx = 6.dp.toPx()
                    val inset = strokePx / 2f
                    val arcSize = Size(size.width - strokePx, size.height - strokePx)
                    drawArc(
                        color = scheme.surfaceContainerHighest,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                    if (animatedSweep > 0.5f) {
                        drawArc(
                            color = scheme.primary,
                            startAngle = -90f,
                            sweepAngle = animatedSweep,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    }
                }
                Text(
                    text = "$percent%",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = scheme.onSurface,
                    maxLines = 1
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.onSurface,
                maxLines = 1
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Total",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = scheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = "$totalMb MB",
                    style = MaterialTheme.typography.bodySmall.copy(
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = localizedLabel("Terpakai", "Used"),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = scheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = "$usedMb MB",
                    style = MaterialTheme.typography.bodySmall.copy(
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ZramCleanRow(
    shape: Shape,
    title: String,
    subtitle: String? = null,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val scheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val pressScaleModifier = pressScale(interactionSource, 0.98f, enabled)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(pressScaleModifier)
            .clip(shape)
            .background(scheme.surfaceContainerLow)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .alpha(if (enabled) 1f else 0.5f)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = FontWeight.Medium
            ),
            color = scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ZramSwappinessCleanRow(
    shape: Shape,
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val sliderHaptics = rememberSliderHaptics()
    val displayed = ((value / 5f).roundToInt() * 5).coerceIn(0, 200)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceContainerLow)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Swappiness",
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.Medium
                ),
                color = scheme.onSurface
            )
            Text(
                text = "$displayed",
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.SemiBold
                ),
                color = scheme.primary
            )
        }

        Slider(
            value = value.coerceIn(0f, 200f),
            onValueChange = { raw ->
                sliderHaptics(raw, 0f..200f, 0)
                onValueChange(raw)
            },
            onValueChangeFinished = onValueChangeFinished,
            valueRange = 0f..200f,
            colors = SliderDefaults.colors(
                thumbColor = scheme.primary,
                activeTrackColor = scheme.primary
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "0",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant
            )
            Text(
                text = "200",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun <T> ZramOptionSheet(
    show: Boolean,
    title: String,
    options: List<Pair<T, String>>,
    isSelected: (T) -> Boolean,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit
) {
    if (!show) return

    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState()
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val scheme = MaterialTheme.colorScheme

    val hideSheet: (() -> Unit) -> Unit = { afterHide ->
        scope.launch {
            try {
                sheetState.hide()
            } catch (_: CancellationException) {
                return@launch
            }
            if (!sheetState.isVisible) {
                currentOnDismiss()
                afterHide()
            }
        }
    }

    val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

    ModalBottomSheet(
        onDismissRequest = currentOnDismiss,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        scrimColor = if (scheme.surfaceContainerLowest == Color.Black) {
            Color.Black.copy(alpha = 0.5f)
        } else {
            scheme.scrim.copy(alpha = 0.32f)
        },
        shape = sheetShape,
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0.dp) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(sheetShape)
                .background(scheme.surfaceContainerLow)
                .navigationBarsPadding()
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 12.dp, bottom = 4.dp)
                    .width(32.dp)
                    .height(4.dp)
                    .background(scheme.onSurfaceVariant.copy(alpha = 0.4f), CircleShape)
            )

            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = scheme.onSurface,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 4.dp)
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = 16.dp
                ),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                itemsIndexed(options) { index, (value, label) ->
                    val selected = isSelected(value)
                    val rowShape = RoundedCornerShape(
                        topStart = if (index == 0) 20.dp else 4.dp,
                        topEnd = if (index == 0) 20.dp else 4.dp,
                        bottomStart = if (index == options.lastIndex) 20.dp else 4.dp,
                        bottomEnd = if (index == options.lastIndex) 20.dp else 4.dp
                    )
                    val haptic = LocalHapticFeedback.current
                    val interactionSource = remember { MutableInteractionSource() }
                    val pressScaleModifier = pressScale(interactionSource, 0.97f)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(pressScaleModifier)
                            .clip(rowShape)
                            .background(
                                if (selected) scheme.secondaryContainer else scheme.surfaceContainer
                            )
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null
                            ) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                hideSheet {}
                                onSelect(value)
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal
                            ),
                            color = if (selected) scheme.onSecondaryContainer else scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        ZramRadioRing(selected = selected)
                    }
                }
            }
        }
    }
}

@Composable
private fun ZramRadioRing(selected: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val ringColor = if (selected) scheme.primary else scheme.onSurfaceVariant

    Box(
        modifier = Modifier.size(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(20.dp)) {
            val stroke = 2.dp.toPx()
            val radius = (size.width / 2f) - (stroke / 2f)
            drawCircle(
                color = ringColor,
                radius = radius,
                style = Stroke(width = stroke)
            )
            if (selected) {
                drawCircle(
                    color = scheme.primary,
                    radius = (size.width / 2f) * 0.3f
                )
            }
        }
    }
}

private fun formatZramBytesGb(bytes: Long): String {
    val gb = bytes.toDouble() / (1024.0 * 1024.0 * 1024.0)
    val rounded = gb.roundToInt()
    return if (abs(gb - rounded.toDouble()) < 0.05) {
        "$rounded GB"
    } else {
        String.format(Locale.US, "%.1f GB", gb)
    }
}

private fun readZramMemorySnapshot(context: Context): ZramMemorySnapshot {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val memInfo = ActivityManager.MemoryInfo()
    am?.getMemoryInfo(memInfo)
    val mbDiv = 1024L * 1024L
    val ramTotalMb = (memInfo.totalMem / mbDiv).coerceAtLeast(0L)
    val ramAvailMb = (memInfo.availMem / mbDiv).coerceIn(0L, ramTotalMb)
    val ramUsedMb = (ramTotalMb - ramAvailMb).coerceAtLeast(0L)

    var swapTotalKb = 0L
    var swapFreeKb = 0L
    runCatching {
        File("/proc/meminfo").forEachLine { line ->
            when {
                line.startsWith("SwapTotal:") ->
                    swapTotalKb = line.substringAfter(':').trim().substringBefore(' ').toLongOrNull() ?: 0L
                line.startsWith("SwapFree:") ->
                    swapFreeKb = line.substringAfter(':').trim().substringBefore(' ').toLongOrNull() ?: 0L
            }
        }
    }
    val zramTotalMb = (swapTotalKb / 1024L).coerceAtLeast(0L)
    val zramUsedMb = ((swapTotalKb - swapFreeKb).coerceAtLeast(0L) / 1024L).coerceAtLeast(0L)

    return ZramMemorySnapshot(
        ramTotalMb = ramTotalMb,
        ramUsedMb = ramUsedMb,
        zramTotalMb = zramTotalMb,
        zramUsedMb = zramUsedMb
    )
}

private fun readZramDisksizeBytes(): Long {
    val direct = runCatching {
        File("/sys/block/zram0/disksize").readText().trim().toLongOrNull()
    }.getOrNull()
    if (direct != null && direct > 0L) return direct
    return runSuZram("cat /sys/block/zram0/disksize 2>/dev/null").trim().toLongOrNull() ?: 0L
}

private fun readZramOemDefault(maxGb: Int): ZramOemDefault? {
    val raw = runSuZram("cat $ZRAM_OEM_DEFAULT_PATH 2>/dev/null").trim()
    if (raw.isEmpty()) return null
    var bytes = 0L
    var algo = ""
    var swap = -1
    raw.lineSequence().forEach { line ->
        when {
            line.startsWith("disksize_bytes=") -> bytes = line.removePrefix("disksize_bytes=").trim().toLongOrNull() ?: 0L
            line.startsWith("algorithm=") -> algo = line.removePrefix("algorithm=").trim()
            line.startsWith("swappiness=") -> swap = line.removePrefix("swappiness=").trim().toIntOrNull() ?: -1
        }
    }
    if (bytes <= 0L || algo.isBlank() || swap !in 0..200) return null
    val sizeGb = (bytes.toDouble() / (1024.0 * 1024.0 * 1024.0)).roundToInt().coerceIn(1, maxGb)
    return ZramOemDefault(
        disksizeBytes = bytes,
        sizeGb = sizeGb,
        algorithm = algo,
        swappiness = swap
    )
}

private fun runSuZram(cmd: String): String {
    return runCatching {
        val proc = Runtime.getRuntime().exec(arrayOf("su", "-c", cmd))
        val output = proc.inputStream.bufferedReader().use { it.readText() }
        if (!proc.waitFor(5, TimeUnit.SECONDS)) {
            proc.destroyForcibly()
        }
        output
    }.getOrDefault("")
}

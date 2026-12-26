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

@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class
)

package com.luminatweaks.ui.screen

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.luminatweaks.data.DEFAULT_FAS_GEARS
import com.luminatweaks.data.DEFAULT_FAS_MARGIN
import com.luminatweaks.data.FasAppEntry
import com.luminatweaks.data.FasConfig
import com.luminatweaks.data.FasGameOverride
import com.luminatweaks.data.FasRepository
import com.luminatweaks.data.FasSchedulerMode
import com.luminatweaks.data.FasSnapshot
import com.luminatweaks.data.FasStatus
import com.luminatweaks.ui.component.LuminaBackButton
import com.luminatweaks.ui.component.luminaHazeHeader
import com.luminatweaks.ui.component.pressScale
import com.luminatweaks.ui.theme.LocalFloatingNavBar
import com.luminatweaks.ui.theme.LocalHapticConfig
import com.luminatweaks.ui.theme.LuminaHapticEngine
import com.luminatweaks.ui.theme.LuminaHapticPulse
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private enum class FasPickerTarget {
    WHITELIST,
    BLACKLIST
}

@Composable
fun FasScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    val hapticConfig = LocalHapticConfig.current
    val isFloating = LocalFloatingNavBar.current

    var snapshot by remember { mutableStateOf<FasSnapshot?>(null) }
    var config by remember { mutableStateOf(FasConfig()) }
    var installedApps by remember { mutableStateOf<List<FasAppEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }

    var showRiskDialog by remember { mutableStateOf(false) }
    var pickerTarget by remember { mutableStateOf<FasPickerTarget?>(null) }
    var editingOverridePkg by remember { mutableStateOf<String?>(null) }

    val daemonErrMsg = localizedLabel("Daemon tidak merespons", "Daemon did not respond")
    val appLabels = remember(installedApps) {
        installedApps.associateBy({ it.packageName }, { it.label })
    }

    fun tick() {
        LuminaHapticEngine.perform(context, hapticConfig, LuminaHapticPulse.Tick)
    }

    suspend fun refreshAll(includeConfig: Boolean) {
        val snap = FasRepository.getStatus()
        snapshot = snap
        if (includeConfig) {
            config = FasRepository.getConfig()
        }
        loading = false
    }

    LaunchedEffect(Unit) {
        refreshAll(includeConfig = true)
        installedApps = FasRepository.loadInstalledApps(context)
        while (isActive) {
            delay(2000L)
            snapshot = FasRepository.getStatus()
        }
    }

    val effectiveMode = snapshot?.mode ?: config.mode
    val effectiveConsent = snapshot?.riskAccepted ?: config.riskAccepted
    val effectiveStatus = snapshot?.status ?: FasStatus.DISABLED
    val diag = snapshot?.diag

    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomPadding = if (isFloating) 112.dp + navInset else 28.dp + navInset
    val listState = rememberLazyListState()
    val hazeState = remember { HazeState() }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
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
                    navigationIcon = { LuminaBackButton(onBack = onBack) },
                    title = {
                        Text(
                            text = "Lumina FAS",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    actions = {
                        IconButton(
                            enabled = !busy,
                            onClick = {
                                tick()
                                scope.launch { refreshAll(includeConfig = true) }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = localizedLabel("Muat ulang", "Refresh")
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
                top = innerPadding.calculateTopPadding() + 6.dp,
                bottom = bottomPadding,
                start = 16.dp,
                end = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "fas_hero") {
                FasHeroCard(
                    daemonOnline = snapshot != null || !loading,
                    loading = loading,
                    mode = effectiveMode,
                    status = effectiveStatus,
                    fpsBackend = diag?.fpsBackend ?: "none",
                    cpuBackend = diag?.cpuBackend ?: "none",
                    targetFps = diag?.targetFps,
                    perfIndex = diag?.perfIndex ?: 0.0,
                    note = diag?.note
                )
            }

            item(key = "fas_mode") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    FasGroupHeader(
                        icon = Icons.Rounded.Tune,
                        title = localizedLabel("Mode penjadwalan", "Scheduling mode")
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = fasSegmentedShape(0, if (effectiveMode == FasSchedulerMode.FAS) 2 else 1),
                            color = scheme.surfaceContainerHigh
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(6.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                FasModePill(
                                    label = localizedLabel("Profil biasa", "Standard"),
                                    selected = effectiveMode == FasSchedulerMode.STATIC,
                                    enabled = !busy,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        if (effectiveMode == FasSchedulerMode.STATIC) return@FasModePill
                                        tick()
                                        scope.launch {
                                            busy = true
                                            val ok = FasRepository.setMode(FasSchedulerMode.STATIC)
                                            if (!ok) {
                                                Toast.makeText(context, daemonErrMsg, Toast.LENGTH_SHORT).show()
                                            }
                                            refreshAll(includeConfig = true)
                                            busy = false
                                        }
                                    }
                                )
                                FasModePill(
                                    label = "FAS",
                                    selected = effectiveMode == FasSchedulerMode.FAS,
                                    enabled = !busy,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        if (effectiveMode == FasSchedulerMode.FAS) return@FasModePill
                                        tick()
                                        if (!effectiveConsent) {
                                            showRiskDialog = true
                                        } else {
                                            scope.launch {
                                                busy = true
                                                val ok = FasRepository.setMode(FasSchedulerMode.FAS)
                                                if (!ok) {
                                                    Toast.makeText(context, daemonErrMsg, Toast.LENGTH_SHORT).show()
                                                }
                                                refreshAll(includeConfig = true)
                                                busy = false
                                            }
                                        }
                                    }
                                )
                            }
                        }

                        if (effectiveMode == FasSchedulerMode.FAS) {
                            FasInfoRow(
                                shape = fasSegmentedShape(1, 2),
                                icon = Icons.Rounded.WarningAmber,
                                title = localizedLabel("Risiko anti-cheat", "Anti-cheat risk"),
                                value = if (effectiveConsent) {
                                    localizedLabel("Disetujui", "Accepted")
                                } else {
                                    localizedLabel("Belum disetujui", "Pending")
                                },
                                highlight = !effectiveConsent
                            )
                        }
                    }
                }
            }

            if (effectiveMode == FasSchedulerMode.FAS) {
                item(key = "fas_diag") {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        FasGroupHeader(
                            icon = Icons.Rounded.AutoGraph,
                            title = localizedLabel("Diagnostik", "Diagnostics")
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            FasInfoRow(
                                shape = fasSegmentedShape(0, 4),
                                icon = Icons.Rounded.Speed,
                                title = localizedLabel("Sensor frame", "Frame source"),
                                value = formatFpsBackend(diag?.fpsBackend)
                            )
                            FasInfoRow(
                                shape = fasSegmentedShape(1, 4),
                                icon = Icons.Rounded.Memory,
                                title = localizedLabel("Sensor CPU", "CPU source"),
                                value = formatCpuBackend(diag?.cpuBackend)
                            )
                            FasInfoRow(
                                shape = fasSegmentedShape(2, 4),
                                icon = Icons.Rounded.SportsEsports,
                                title = localizedLabel("Game aktif", "Active game"),
                                value = diag?.activePackage?.let { appLabels[it] ?: it } ?: "-"
                            )
                            FasInfoRow(
                                shape = fasSegmentedShape(3, 4),
                                icon = Icons.Rounded.Tune,
                                title = localizedLabel("Error / drop", "Errors / drops"),
                                value = "${diag?.attachErrors ?: 0} / ${diag?.droppedEvents ?: 0}"
                            )
                        }
                    }
                }
            }

            item(key = "fas_whitelist_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SportsEsports,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = localizedLabel("Whitelist game", "Game whitelist"),
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalButton(
                        enabled = !busy,
                        onClick = {
                            tick()
                            pickerTarget = FasPickerTarget.WHITELIST
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(localizedLabel("Tambah", "Add"), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            val wlSorted = config.whitelist.sorted()
            if (wlSorted.isEmpty()) {
                item(key = "fas_wl_empty") {
                    FasEmptyCard(
                        icon = Icons.Rounded.SportsEsports,
                        title = localizedLabel("Belum ada game", "No games yet"),
                        body = localizedLabel(
                            "Tambahkan game agar probe FAS hanya aktif pada game pilihanmu.",
                            "Add games so FAS probes only attach to selected titles."
                        )
                    )
                }
            } else {
                item(key = "fas_wl_list") {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        wlSorted.forEachIndexed { idx, pkg ->
                            val ov = config.overrides[pkg]
                            val gears = (ov?.targetFpsGears ?: config.defaultGears).joinToString("/")
                            val margin = String.format(Locale.US, "%.1f", ov?.marginFps ?: config.defaultMarginFps)
                            FasPackageRow(
                                shape = fasSegmentedShape(idx, wlSorted.size),
                                title = appLabels[pkg] ?: pkg,
                                subtitle = "$gears FPS · Margin $margin",
                                onClick = {
                                    tick()
                                    editingOverridePkg = pkg
                                },
                                onRemove = {
                                    tick()
                                    scope.launch {
                                        busy = true
                                        val ok = FasRepository.setWhitelist(pkg, false)
                                        if (!ok) {
                                            Toast.makeText(context, daemonErrMsg, Toast.LENGTH_SHORT).show()
                                        }
                                        refreshAll(includeConfig = true)
                                        busy = false
                                    }
                                }
                            )
                        }
                    }
                }
            }

            item(key = "fas_blacklist_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = localizedLabel("Blacklist anti-tamper", "Anti-tamper blacklist"),
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalButton(
                        enabled = !busy,
                        onClick = {
                            tick()
                            pickerTarget = FasPickerTarget.BLACKLIST
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(localizedLabel("Tambah", "Add"), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            val blSorted = config.blacklist.sorted()
            if (blSorted.isEmpty()) {
                item(key = "fas_bl_empty") {
                    FasEmptyCard(
                        icon = Icons.Rounded.Shield,
                        title = localizedLabel("Blacklist kosong", "Blacklist is empty"),
                        body = localizedLabel(
                            "Aplikasi di sini tidak akan pernah disentuh probe eBPF.",
                            "Apps listed here are strictly excluded from eBPF probes."
                        )
                    )
                }
            } else {
                item(key = "fas_bl_list") {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        blSorted.forEachIndexed { idx, pkg ->
                            FasPackageRow(
                                shape = fasSegmentedShape(idx, blSorted.size),
                                title = appLabels[pkg] ?: pkg,
                                subtitle = pkg,
                                onClick = null,
                                onRemove = {
                                    tick()
                                    scope.launch {
                                        busy = true
                                        val ok = FasRepository.setBlacklist(pkg, false)
                                        if (!ok) {
                                            Toast.makeText(context, daemonErrMsg, Toast.LENGTH_SHORT).show()
                                        }
                                        refreshAll(includeConfig = true)
                                        busy = false
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRiskDialog) {
        FasRiskDialog(
            onDismiss = { showRiskDialog = false },
            onConfirm = {
                tick()
                showRiskDialog = false
                scope.launch {
                    busy = true
                    val okConsent = FasRepository.setRiskAccepted(true)
                    val okMode = if (okConsent) FasRepository.setMode(FasSchedulerMode.FAS) else false
                    if (!okConsent || !okMode) {
                        Toast.makeText(context, daemonErrMsg, Toast.LENGTH_SHORT).show()
                    }
                    refreshAll(includeConfig = true)
                    busy = false
                }
            }
        )
    }

    pickerTarget?.let { target ->
        val selectedSet = if (target == FasPickerTarget.WHITELIST) config.whitelist else config.blacklist
        FasAppPickerDialog(
            title = if (target == FasPickerTarget.WHITELIST) {
                localizedLabel("Pilih game whitelist", "Select whitelisted games")
            } else {
                localizedLabel("Pilih aplikasi blacklist", "Select blacklisted apps")
            },
            apps = installedApps,
            selected = selectedSet,
            onDismiss = { pickerTarget = null },
            onToggle = { pkg, checked ->
                tick()
                scope.launch {
                    val ok = if (target == FasPickerTarget.WHITELIST) {
                        FasRepository.setWhitelist(pkg, checked)
                    } else {
                        FasRepository.setBlacklist(pkg, checked)
                    }
                    if (!ok) {
                        Toast.makeText(context, daemonErrMsg, Toast.LENGTH_SHORT).show()
                    }
                    refreshAll(includeConfig = true)
                }
            }
        )
    }

    editingOverridePkg?.let { pkg ->
        val existing = config.overrides[pkg] ?: FasGameOverride(
            enabled = true,
            targetFpsGears = config.defaultGears,
            marginFps = config.defaultMarginFps
        )
        FasOverrideDialog(
            title = appLabels[pkg] ?: pkg,
            initial = existing,
            onDismiss = { editingOverridePkg = null },
            onSave = { updated ->
                tick()
                editingOverridePkg = null
                scope.launch {
                    busy = true
                    val ok = FasRepository.setOverride(pkg, updated)
                    if (!ok) {
                        Toast.makeText(context, daemonErrMsg, Toast.LENGTH_SHORT).show()
                    }
                    refreshAll(includeConfig = true)
                    busy = false
                }
            }
        )
    }
}

private fun fasSegmentedShape(index: Int, count: Int): Shape {
    val outer = 26.dp
    val inner = 4.dp
    return when {
        count <= 1 -> RoundedCornerShape(outer)
        index == 0 -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner)
        index == count - 1 -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer)
        else -> RoundedCornerShape(inner)
    }
}

@Composable
private fun FasGroupHeader(icon: ImageVector, title: String) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, bottom = 6.dp),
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
            style = MaterialTheme.typography.labelLarge,
            color = scheme.primary
        )
    }
}

@Composable
private fun FasHeroCard(
    daemonOnline: Boolean,
    loading: Boolean,
    mode: FasSchedulerMode,
    status: FasStatus,
    fpsBackend: String,
    cpuBackend: String,
    targetFps: Int?,
    perfIndex: Double,
    note: String?
) {
    val scheme = MaterialTheme.colorScheme
    val (bg, fg) = when {
        !daemonOnline -> scheme.errorContainer to scheme.onErrorContainer
        status == FasStatus.ACTIVE_EBPF -> scheme.primaryContainer to scheme.onPrimaryContainer
        status == FasStatus.ACTIVE_FALLBACK -> scheme.secondaryContainer to scheme.onSecondaryContainer
        status == FasStatus.KERNEL_UNSUPPORTED || status == FasStatus.BLACKLISTED ->
            scheme.errorContainer to scheme.onErrorContainer
        status == FasStatus.PAUSED_LOADING || status == FasStatus.PAUSED_FREEFORM ->
            scheme.tertiaryContainer to scheme.onTertiaryContainer
        else -> scheme.surfaceContainerHigh to scheme.onSurface
    }

    val statusTitle = when {
        loading -> localizedLabel("Memeriksa daemon...", "Checking daemon...")
        !daemonOnline -> localizedLabel("Daemon offline", "Daemon offline")
        mode == FasSchedulerMode.STATIC -> localizedLabel("Mode profil biasa", "Standard profile mode")
        status == FasStatus.ACTIVE_EBPF -> localizedLabel("FAS aktif (eBPF)", "FAS active (eBPF)")
        status == FasStatus.ACTIVE_FALLBACK -> localizedLabel("FAS aktif (fallback)", "FAS active (fallback)")
        status == FasStatus.WAITING_GAME -> localizedLabel("Menunggu game", "Waiting for game")
        status == FasStatus.PAUSED_LOADING -> localizedLabel("Dijeda (loading)", "Paused (loading)")
        status == FasStatus.PAUSED_FREEFORM -> localizedLabel("Dijeda (jendela mengambang)", "Paused (freeform)")
        status == FasStatus.KERNEL_UNSUPPORTED -> localizedLabel("Kernel tidak mendukung eBPF", "Kernel lacks eBPF")
        status == FasStatus.BLACKLISTED -> localizedLabel("Diblokir blacklist", "Blocked by blacklist")
        else -> localizedLabel("FAS nonaktif", "FAS disabled")
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(bg)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(fg.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                if (loading) {
                    CircularProgressIndicator(
                        color = fg,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(22.dp)
                    )
                } else {
                    Icon(
                        imageVector = when (status) {
                            FasStatus.KERNEL_UNSUPPORTED, FasStatus.BLACKLISTED -> Icons.Rounded.WarningAmber
                            FasStatus.ACTIVE_EBPF, FasStatus.ACTIVE_FALLBACK -> Icons.Rounded.AutoGraph
                            else -> Icons.Rounded.Speed
                        },
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = statusTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = fg,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!note.isNullOrBlank() && mode == FasSchedulerMode.FAS) {
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodySmall,
                        color = fg.copy(alpha = 0.8f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (mode == FasSchedulerMode.FAS && daemonOnline) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FasBadgeChip(formatFpsBackend(fpsBackend), fg)
                FasBadgeChip(formatCpuBackend(cpuBackend), fg)
                if (targetFps != null) {
                    FasBadgeChip("$targetFps FPS", fg)
                }
                if (perfIndex > 0.0) {
                    FasBadgeChip("Perf ${(perfIndex * 100.0).toInt()}%", fg)
                }
            }
        }
    }
}

@Composable
private fun FasBadgeChip(label: String, fg: Color) {
    Surface(
        shape = CircleShape,
        color = fg.copy(alpha = 0.12f)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun FasModePill(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val bg by animateColorAsState(
        targetValue = if (selected) scheme.primary else Color.Transparent,
        animationSpec = motion.fastEffectsSpec(),
        label = "fasModeBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) scheme.onPrimary else scheme.onSurfaceVariant,
        animationSpec = motion.fastEffectsSpec(),
        label = "fasModeFg"
    )

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(bg)
            .semantics { role = Role.RadioButton }
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FasInfoRow(
    shape: Shape,
    icon: ImageVector,
    title: String,
    value: String,
    highlight: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceContainerHigh)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (highlight) scheme.error else scheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
            color = if (highlight) scheme.error else scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FasPackageRow(
    shape: Shape,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)?,
    onRemove: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val src = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) pressScale(src, 0.99f, true) else Modifier)
            .clip(shape)
            .background(scheme.surfaceContainerHigh)
            .then(
                if (onClick != null) {
                    Modifier.clickable(interactionSource = src, indication = null, onClick = onClick)
                } else {
                    Modifier
                }
            )
            .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onRemove) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = localizedLabel("Hapus", "Remove"),
                tint = scheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun FasEmptyCard(
    icon: ImageVector,
    title: String,
    body: String
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(scheme.surfaceContainerLow)
            .padding(horizontal = 24.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = scheme.primary,
            modifier = Modifier.size(26.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = scheme.onSurface
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun FasRiskDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val isAmoled = scheme.surfaceContainerLowest == Color.Black
    val scrim = if (isAmoled) Color.Black.copy(alpha = 0.5f) else scheme.scrim.copy(alpha = 0.32f)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrim)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(min = 280.dp, max = 380.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                shape = RoundedCornerShape(28.dp),
                color = scheme.surfaceContainerHigh
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(scheme.errorContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = scheme.onErrorContainer,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Text(
                        text = localizedLabel("Aktifkan Lumina FAS?", "Enable Lumina FAS?"),
                        style = MaterialTheme.typography.headlineSmall,
                        color = scheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = localizedLabel(
                            "FAS memasang uprobe eBPF pada game whitelist untuk membaca frametime. Anti-cheat tertentu dapat mendeteksi hook tersebut. Gunakan blacklist untuk aplikasi perbankan/anti-tamper.",
                            "FAS attaches an eBPF uprobe to whitelisted games to read frametimes. Some anti-cheat systems may detect it. Add banking/anti-tamper apps to the blacklist."
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text(localizedLabel("Batal", "Cancel"))
                        }
                        Button(
                            onClick = onConfirm,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = scheme.error,
                                contentColor = scheme.onError
                            )
                        ) {
                            Text(localizedLabel("Setuju & aktifkan", "Accept & enable"))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FasAppPickerDialog(
    title: String,
    apps: List<FasAppEntry>,
    selected: Set<String>,
    onDismiss: () -> Unit,
    onToggle: (String, Boolean) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val isAmoled = scheme.surfaceContainerLowest == Color.Black
    val scrim = if (isAmoled) Color.Black.copy(alpha = 0.5f) else scheme.scrim.copy(alpha = 0.32f)
    var query by remember { mutableStateOf("") }
    val filtered = remember(apps, query) {
        val q = query.trim().lowercase()
        apps.filter {
            (!it.isSystem || q.isNotEmpty()) &&
                (q.isEmpty() || it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q))
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrim)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(min = 320.dp, max = 400.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                shape = RoundedCornerShape(28.dp),
                color = scheme.surfaceContainerHigh
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = scheme.onSurface
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CircleShape)
                            .background(scheme.surfaceContainerHighest)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            if (query.isEmpty()) {
                                Text(
                                    text = localizedLabel("Cari aplikasi...", "Search apps..."),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = scheme.onSurfaceVariant.copy(alpha = 0.65f)
                                )
                            }
                            BasicTextField(
                                value = query,
                                onValueChange = { query = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = scheme.onSurface),
                                cursorBrush = SolidColor(scheme.primary),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        itemsIndexed(
                            items = filtered,
                            key = { _, app -> app.packageName }
                        ) { idx, app ->
                            val isSelected = app.packageName in selected
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(fasSegmentedShape(idx, filtered.size))
                                    .background(if (isSelected) scheme.primaryContainer else scheme.surfaceContainerLow)
                                    .clickable { onToggle(app.packageName, !isSelected) }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = app.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isSelected) scheme.onPrimaryContainer else scheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = app.packageName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) {
                                            scheme.onPrimaryContainer.copy(alpha = 0.78f)
                                        } else {
                                            scheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = scheme.onPrimaryContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text(localizedLabel("Selesai", "Done"))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FasOverrideDialog(
    title: String,
    initial: FasGameOverride,
    onDismiss: () -> Unit,
    onSave: (FasGameOverride) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val isAmoled = scheme.surfaceContainerLowest == Color.Black
    val scrim = if (isAmoled) Color.Black.copy(alpha = 0.5f) else scheme.scrim.copy(alpha = 0.32f)
    var gears by remember { mutableStateOf(initial.targetFpsGears.toSet()) }
    var margin by remember { mutableDoubleStateOf(initial.marginFps) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrim)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(min = 320.dp, max = 400.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                shape = RoundedCornerShape(28.dp),
                color = scheme.surfaceContainerHigh
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = localizedLabel("Target FPS", "Target FPS"),
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DEFAULT_FAS_GEARS.forEach { gear ->
                            val selected = gear in gears
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    gears = if (selected && gears.size > 1) {
                                        gears - gear
                                    } else {
                                        gears + gear
                                    }
                                },
                                label = { Text("$gear") }
                            )
                        }
                    }

                    Text(
                        text = localizedLabel("Margin FPS", "FPS margin"),
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0.5, 1.0, 2.0, 3.0, 4.0).forEach { opt ->
                            FilterChip(
                                selected = kotlin.math.abs(margin - opt) < 0.01,
                                onClick = { margin = opt },
                                label = { Text(String.format(Locale.US, "%.1f", opt)) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text(localizedLabel("Batal", "Cancel"))
                        }
                        Button(
                            onClick = {
                                onSave(
                                    FasGameOverride(
                                        enabled = true,
                                        targetFpsGears = gears.toList().sorted().ifEmpty { DEFAULT_FAS_GEARS },
                                        marginFps = margin.coerceIn(0.0, 10.0)
                                    )
                                )
                            }
                        ) {
                            Text(localizedLabel("Simpan", "Save"))
                        }
                    }
                }
            }
        }
    }
}

private fun formatFpsBackend(raw: String?): String = when (raw?.lowercase()) {
    "ringbuf" -> "eBPF RingBuf"
    "perf" -> "eBPF Perf"
    "tracefs" -> "Tracefs"
    else -> "-"
}

private fun formatCpuBackend(raw: String?): String = when (raw?.lowercase()) {
    "ebpf_sched" -> "eBPF sched"
    "proc" -> "Proc"
    else -> "-"
}

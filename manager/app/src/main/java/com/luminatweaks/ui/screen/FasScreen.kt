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
    ExperimentalMaterial3ExpressiveApi::class
)

package com.luminatweaks.ui.screen

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.os.Build
import android.util.LruCache
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Clear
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
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.luminatweaks.data.ConfigRepository
import com.luminatweaks.data.DEFAULT_FAS_GEARS
import com.luminatweaks.data.FasAppEntry
import com.luminatweaks.data.FasConfig
import com.luminatweaks.data.FasDiagnostics
import com.luminatweaks.data.FasGameOverride
import com.luminatweaks.data.FasRepository
import com.luminatweaks.data.FasSchedulerMode
import com.luminatweaks.data.FasSnapshot
import com.luminatweaks.data.FasStatus
import com.luminatweaks.ui.component.LuminaBackButton
import com.luminatweaks.ui.component.OdometerNumber
import com.luminatweaks.ui.component.luminaHazeHeader
import com.luminatweaks.ui.component.pressScale
import com.luminatweaks.ui.theme.LocalCornerRadius
import com.luminatweaks.ui.theme.LocalFloatingNavBar
import com.luminatweaks.ui.theme.LocalHapticConfig
import com.luminatweaks.ui.theme.LuminaHapticEngine
import com.luminatweaks.ui.theme.LuminaHapticPulse
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class FasListTab {
    WHITELIST,
    BLACKLIST
}

private enum class FasPickerFilter {
    GAMES,
    APPS,
    ALL
}

private val fasNoPad = PlatformTextStyle(includeFontPadding = false)
private val FAS_MARGIN_OPTIONS = listOf(0.5, 1.0, 2.0, 3.0, 4.0)

private object FasAppIconCache {
    private val cache = LruCache<String, ImageBitmap>(160)

    fun get(packageName: String): ImageBitmap? = synchronized(cache) { cache.get(packageName) }

    suspend fun load(pm: PackageManager, packageName: String, sizePx: Int): ImageBitmap? =
        withContext(Dispatchers.IO) {
            get(packageName)?.let { return@withContext it }
            runCatching {
                val drawable = pm.getApplicationIcon(packageName)
                val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
                val canvas = AndroidCanvas(bitmap)
                drawable.setBounds(0, 0, sizePx, sizePx)
                drawable.draw(canvas)
                val img = bitmap.asImageBitmap()
                synchronized(cache) { cache.put(packageName, img) }
                img
            }.getOrNull()
        }
}

@Composable
private fun FasAppIcon(
    packageName: String,
    contentDescription: String?,
    fallbackIcon: ImageVector,
    size: Dp = 44.dp,
    cornerRadius: Dp = 14.dp,
    showShieldBadge: Boolean = false
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val pm = remember(context) { context.packageManager }
    val density = LocalDensity.current
    val sizePx = remember(size, density) { with(density) { size.roundToPx().coerceAtLeast(32) } }

    var iconBitmap by remember(packageName) { mutableStateOf(FasAppIconCache.get(packageName)) }

    LaunchedEffect(packageName, sizePx) {
        if (iconBitmap == null) {
            iconBitmap = FasAppIconCache.load(pm, packageName, sizePx)
        }
    }

    Box(modifier = Modifier.size(size)) {
        Crossfade(
            targetState = iconBitmap,
            animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
            label = "fasAppIcon"
        ) { bmp ->
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = contentDescription,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(cornerRadius))
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(cornerRadius))
                        .background(scheme.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = fallbackIcon,
                        contentDescription = contentDescription,
                        tint = scheme.primary,
                        modifier = Modifier.size(size * 0.48f)
                    )
                }
            }
        }

        if (showShieldBadge) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(scheme.surfaceContainerLow)
                    .padding(1.5.dp)
                    .clip(CircleShape)
                    .background(scheme.tertiaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = scheme.onTertiaryContainer,
                    modifier = Modifier.size(10.dp)
                )
            }
        }
    }
}

@Composable
private fun FasGroupHeader(
    icon: ImageVector,
    title: String,
    trailing: String? = null
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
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
                platformStyle = fasNoPad
            ),
            color = scheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (!trailing.isNullOrBlank()) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                    platformStyle = fasNoPad
                ),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun FasScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val hapticConfig = LocalHapticConfig.current
    val isFloating = LocalFloatingNavBar.current
    val outerRadius = LocalCornerRadius.current
    val innerRadius = if (outerRadius <= 4.dp) outerRadius else 4.dp

    var snapshot by remember { mutableStateOf<FasSnapshot?>(null) }
    var config by remember { mutableStateOf(FasConfig()) }
    var installedApps by remember { mutableStateOf(emptyList<FasAppEntry>()) }
    var gamePackages by remember { mutableStateOf(emptySet<String>()) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var refreshSpinTarget by remember { mutableFloatStateOf(0f) }

    var activeTab by rememberSaveable { mutableStateOf(FasListTab.WHITELIST) }
    var showRiskDialog by remember { mutableStateOf(false) }
    var showDiagSheet by remember { mutableStateOf(false) }
    var showTuningSheet by remember { mutableStateOf(false) }
    var pickerTarget by remember { mutableStateOf<FasListTab?>(null) }
    var editingOverridePkg by remember { mutableStateOf<String?>(null) }

    val daemonErrMsg = localizedLabel("Daemon tidak merespons", "Daemon did not respond")
    val appLabels = remember(installedApps) {
        installedApps.associateBy({ it.packageName }, { it.label })
    }

    val refreshRotation by animateFloatAsState(
        targetValue = refreshSpinTarget,
        animationSpec = motion.defaultSpatialSpec<Float>(),
        label = "fasRefreshSpin"
    )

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
        gamePackages = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val detected = HashSet<String>(ConfigRepository.defaultGames)
            runCatching {
                pm.getInstalledApplications(0).forEach { info ->
                    val isGame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        info.category == ApplicationInfo.CATEGORY_GAME
                    } else {
                        @Suppress("DEPRECATION")
                        (info.flags and ApplicationInfo.FLAG_IS_GAME) != 0
                    }
                    if (isGame) detected.add(info.packageName)
                }
            }
            detected
        }
        while (isActive) {
            delay(2000L)
            snapshot = FasRepository.getStatus()
        }
    }

    val effectiveMode = snapshot?.mode ?: config.mode
    val fasEnabled = effectiveMode == FasSchedulerMode.FAS
    val effectiveConsent = snapshot?.riskAccepted ?: config.riskAccepted
    val effectiveStatus = snapshot?.status ?: FasStatus.DISABLED
    val diag = snapshot?.diag
    val daemonOnline = snapshot != null
    val wlSorted = remember(config.whitelist) { config.whitelist.sorted() }
    val blSorted = remember(config.blacklist) { config.blacklist.sorted() }

    fun toggleFas(nextEnabled: Boolean) {
        if (busy || loading || !daemonOnline) return
        tick()
        if (nextEnabled && !effectiveConsent) {
            showRiskDialog = true
            return
        }
        scope.launch {
            busy = true
            val targetMode = if (nextEnabled) FasSchedulerMode.FAS else FasSchedulerMode.STATIC
            val ok = FasRepository.setMode(targetMode)
            if (!ok) {
                Toast.makeText(context, daemonErrMsg, Toast.LENGTH_SHORT).show()
            }
            refreshAll(includeConfig = true)
            busy = false
        }
    }

    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomPadding = if (isFloating) 136.dp + navInset else 96.dp + navInset
    val fabBottomPadding = if (isFloating) 16.dp + navInset else 16.dp + navInset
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
                    navigationIcon = {
                        LuminaBackButton(
                            onBack = onBack,
                            contentDescription = localizedLabel("Kembali", "Go back")
                        )
                    },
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
                            onClick = {
                                tick()
                                showDiagSheet = true
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoGraph,
                                contentDescription = localizedLabel("Diagnostik", "Diagnostics"),
                                tint = if (
                                    (diag?.attachErrors ?: 0L) > 0L ||
                                    (diag?.governorClobbers ?: 0L) > 0L ||
                                    diag?.zeroFrameWarning == true
                                ) {
                                    scheme.error
                                } else {
                                    scheme.onSurfaceVariant
                                }
                            )
                        }
                        IconButton(
                            enabled = !busy,
                            onClick = {
                                tick()
                                refreshSpinTarget += 360f
                                scope.launch { refreshAll(includeConfig = true) }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = localizedLabel("Muat ulang", "Refresh"),
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.graphicsLayer { rotationZ = refreshRotation }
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
        val controlTitle = when {
            loading -> localizedLabel("Memuat", "Loading")
            !daemonOnline -> localizedLabel("Daemon offline", "Daemon offline")
            fasEnabled -> localizedLabel("Aktif", "On")
            else -> localizedLabel("Mati", "Off")
        }
        val activeGameName = diag?.activePackage?.let { appLabels[it] ?: it }
        val controlSubtitle = when {
            loading || !daemonOnline -> null
            !fasEnabled -> localizedLabel("Mode profil biasa", "Static profile mode")
            effectiveStatus == FasStatus.ACTIVE_EBPF || effectiveStatus == FasStatus.ACTIVE_FALLBACK -> {
                listOfNotNull(
                    diag?.targetFps?.let { "$it FPS" },
                    activeGameName
                ).joinToString(" · ").ifBlank {
                    localizedLabel("Menyesuaikan clock", "Scaling clocks")
                }
            }
            effectiveStatus == FasStatus.PAUSED_LOADING -> localizedLabel("Jeda loading", "Paused loading")
            effectiveStatus == FasStatus.PAUSED_FREEFORM -> localizedLabel("Jeda jendela mengambang", "Paused freeform")
            effectiveStatus == FasStatus.KERNEL_UNSUPPORTED -> localizedLabel("Kernel tidak mendukung", "Kernel unsupported")
            effectiveStatus == FasStatus.BLACKLISTED -> localizedLabel("Diblokir blacklist", "Blocked by blacklist")
            else -> localizedLabel("Menunggu game", "Waiting for game")
        }
        val statusDotColor = when {
            !daemonOnline || effectiveStatus == FasStatus.KERNEL_UNSUPPORTED -> scheme.error
            fasEnabled && (effectiveStatus == FasStatus.ACTIVE_EBPF || effectiveStatus == FasStatus.ACTIVE_FALLBACK) -> scheme.primary
            fasEnabled -> scheme.secondary
            else -> scheme.outline
        }

        val tempValue = if (config.coreTempThreshMc <= 0L) {
            localizedLabel("Mati", "Off")
        } else {
            "${config.coreTempThreshMc / 1000L}°C"
        }
        val ceilPct = (config.defaultCpuCeil * 100.0).toInt().coerceIn(45, 100)
        val frameShort = when (diag?.fpsBackend?.lowercase(Locale.ROOT)) {
            "ringbuf" -> "eBPF"
            "perf" -> "Perf"
            "tracefs" -> "Tracefs"
            else -> "—"
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = hazeState),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = bottomPadding,
                start = 16.dp,
                end = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "fas_control_strip") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val switchSrc = remember { MutableInteractionSource() }
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .then(pressScale(switchSrc, 0.985f, !busy && !loading && daemonOnline))
                            .clip(RoundedCornerShape(outerRadius))
                            .clickable(
                                enabled = !busy && !loading && daemonOnline,
                                interactionSource = switchSrc,
                                indication = null
                            ) { toggleFas(!fasEnabled) },
                        shape = RoundedCornerShape(outerRadius),
                        color = if (fasEnabled && daemonOnline) {
                            scheme.primaryContainer
                        } else {
                            scheme.surfaceContainerHigh
                        }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(statusDotColor)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = controlTitle,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        platformStyle = fasNoPad
                                    ),
                                    color = if (fasEnabled && daemonOnline) {
                                        scheme.onPrimaryContainer
                                    } else {
                                        scheme.onSurface
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (controlSubtitle != null) {
                                    Text(
                                        text = controlSubtitle,
                                        style = MaterialTheme.typography.bodySmall.copy(platformStyle = fasNoPad),
                                        color = if (fasEnabled && daemonOnline) {
                                            scheme.onPrimaryContainer.copy(alpha = 0.8f)
                                        } else {
                                            scheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Switch(
                                checked = fasEnabled,
                                onCheckedChange = ::toggleFas,
                                enabled = !busy && !loading && daemonOnline
                            )
                        }
                    }

                    val tuneSrc = remember { MutableInteractionSource() }
                    Surface(
                        modifier = Modifier
                            .size(width = 62.dp, height = 70.dp)
                            .then(pressScale(tuneSrc, 0.94f, true))
                            .clip(RoundedCornerShape(outerRadius))
                            .semantics { role = Role.Button }
                            .clickable(
                                interactionSource = tuneSrc,
                                indication = null
                            ) {
                                tick()
                                showTuningSheet = true
                            },
                        shape = RoundedCornerShape(outerRadius),
                        color = scheme.secondaryContainer,
                        contentColor = scheme.onSecondaryContainer
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = localizedLabel("Atur parameter", "Tune parameters"),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            if (!loading && daemonOnline && fasEnabled && !effectiveConsent) {
                item(key = "fas_consent_notice") {
                    val consentShape = RoundedCornerShape(outerRadius)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(consentShape)
                            .clickable(enabled = !busy) {
                                tick()
                                showRiskDialog = true
                            },
                        shape = consentShape,
                        color = scheme.errorContainer,
                        contentColor = scheme.onErrorContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = localizedLabel("Setujui risiko eBPF", "Accept eBPF risk"),
                                style = MaterialTheme.typography.labelLarge.copy(platformStyle = fasNoPad),
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            item(key = "fas_metric_grid") {
                val tileInner = 6.dp
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        FasMetricTile(
                            shape = RoundedCornerShape(
                                topStart = outerRadius,
                                topEnd = tileInner,
                                bottomStart = tileInner,
                                bottomEnd = tileInner
                            ),
                            label = localizedLabel("Suhu maks", "Temp limit"),
                            value = tempValue,
                            highlighted = config.coreTempThreshMc in 1L..80_000L,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                tick()
                                showTuningSheet = true
                            }
                        )
                        FasMetricTile(
                            shape = RoundedCornerShape(
                                topStart = tileInner,
                                topEnd = outerRadius,
                                bottomStart = tileInner,
                                bottomEnd = tileInner
                            ),
                            label = localizedLabel("Plafon CPU", "CPU ceiling"),
                            value = "$ceilPct%",
                            highlighted = ceilPct < 100,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                tick()
                                showTuningSheet = true
                            }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        FasMetricTile(
                            shape = RoundedCornerShape(
                                topStart = tileInner,
                                topEnd = tileInner,
                                bottomStart = outerRadius,
                                bottomEnd = tileInner
                            ),
                            label = localizedLabel("Frame", "Frame"),
                            value = frameShort,
                            highlighted = diag?.zeroFrameWarning != true && frameShort != "—",
                            isAlert = diag?.zeroFrameWarning == true,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                tick()
                                showDiagSheet = true
                            }
                        )
                        FasMetricTile(
                            shape = RoundedCornerShape(
                                topStart = tileInner,
                                topEnd = tileInner,
                                bottomStart = tileInner,
                                bottomEnd = outerRadius
                            ),
                            label = localizedLabel("Interval", "Interval"),
                            value = "${config.pollIntervalMs} ms",
                            highlighted = false,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                tick()
                                showTuningSheet = true
                            }
                        )
                    }
                }
            }

            item(key = "fas_lists_section") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(CircleShape)
                                .background(scheme.surfaceContainerHigh)
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FasTabSegment(
                                label = localizedLabel("Whitelist", "Whitelist"),
                                count = wlSorted.size,
                                selected = activeTab == FasListTab.WHITELIST,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    if (activeTab != FasListTab.WHITELIST) {
                                        tick()
                                        activeTab = FasListTab.WHITELIST
                                    }
                                }
                            )
                            FasTabSegment(
                                label = localizedLabel("Blacklist", "Blacklist"),
                                count = blSorted.size,
                                selected = activeTab == FasListTab.BLACKLIST,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    if (activeTab != FasListTab.BLACKLIST) {
                                        tick()
                                        activeTab = FasListTab.BLACKLIST
                                    }
                                }
                            )
                        }

                        Surface(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .semantics { role = Role.Button }
                                .clickable(enabled = !busy) {
                                    tick()
                                    pickerTarget = activeTab
                                },
                            shape = CircleShape,
                            color = scheme.primary,
                            contentColor = scheme.onPrimary
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = if (activeTab == FasListTab.WHITELIST) {
                                        localizedLabel("Tambah game", "Add game")
                                    } else {
                                        localizedLabel("Tambah aplikasi", "Add app")
                                    },
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    AnimatedContent(
                        targetState = activeTab,
                        transitionSpec = {
                            val toBlacklist = targetState == FasListTab.BLACKLIST
                            val enter = slideInHorizontally(motion.defaultSpatialSpec()) {
                                if (toBlacklist) it / 8 else -it / 8
                            } + fadeIn(motion.fastEffectsSpec())
                            val exit = slideOutHorizontally(motion.fastSpatialSpec()) {
                                if (toBlacklist) -it / 8 else it / 8
                            } + fadeOut(motion.fastEffectsSpec())
                            enter togetherWith exit
                        },
                        label = "fasTabContent"
                    ) { tab ->
                        when (tab) {
                            FasListTab.WHITELIST -> {
                                if (wlSorted.isEmpty()) {
                                    FasEmptyCard(
                                        icon = Icons.Rounded.SportsEsports,
                                        title = localizedLabel("Belum ada game", "No games yet"),
                                        body = localizedLabel(
                                            "Ketuk + untuk memilih game.",
                                            "Tap + to pick a game."
                                        ),
                                        shape = RoundedCornerShape(outerRadius)
                                    )
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        wlSorted.forEachIndexed { idx, pkg ->
                                            val ov = config.overrides[pkg]
                                            val gears = ov?.targetFpsGears?.takeIf { it.isNotEmpty() } ?: config.defaultGears
                                            val margin = ov?.marginFps ?: config.defaultMarginFps
                                            val isRunningNow = !loading && daemonOnline &&
                                                diag?.activePackage == pkg &&
                                                (effectiveStatus == FasStatus.ACTIVE_EBPF || effectiveStatus == FasStatus.ACTIVE_FALLBACK)

                                            FasWhitelistGameRow(
                                                shape = connectedContainerShape(
                                                    index = idx,
                                                    count = wlSorted.size,
                                                    outerRadius = outerRadius,
                                                    innerRadius = innerRadius
                                                ),
                                                packageName = pkg,
                                                title = appLabels[pkg] ?: pkg,
                                                gears = gears,
                                                marginFps = margin,
                                                isLive = isRunningNow,
                                                onTune = {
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

                            FasListTab.BLACKLIST -> {
                                if (blSorted.isEmpty()) {
                                    FasEmptyCard(
                                        icon = Icons.Rounded.Shield,
                                        title = localizedLabel("Belum ada pengecualian", "No exclusions yet"),
                                        body = localizedLabel(
                                            "Aplikasi di sini tidak disentuh eBPF.",
                                            "Apps here are never touched by eBPF."
                                        ),
                                        shape = RoundedCornerShape(outerRadius)
                                    )
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        blSorted.forEachIndexed { idx, pkg ->
                                            FasBlacklistRow(
                                                shape = connectedContainerShape(
                                                    index = idx,
                                                    count = blSorted.size,
                                                    outerRadius = outerRadius,
                                                    innerRadius = innerRadius
                                                ),
                                                packageName = pkg,
                                                title = appLabels[pkg] ?: pkg,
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
                }
            }
        }
    }

    if (showDiagSheet) {
        FasDiagnosticsSheet(
            diag = diag,
            status = effectiveStatus,
            appLabels = appLabels,
            onDismiss = { showDiagSheet = false }
        )
    }

    if (showTuningSheet) {
        FasTuningSheet(
            config = config,
            onDismiss = { showTuningSheet = false },
            onSave = { tempMc, marginFps, pollMs, cpuCeil, fallbackFps ->
                tick()
                showTuningSheet = false
                scope.launch {
                    busy = true
                    val ok = FasRepository.setTuning(
                        coreTempThreshMc = tempMc,
                        defaultMarginFps = marginFps,
                        pollIntervalMs = pollMs,
                        defaultCpuCeil = cpuCeil,
                        fallbackTargetFps = fallbackFps
                    )
                    if (!ok) {
                        Toast.makeText(context, daemonErrMsg, Toast.LENGTH_SHORT).show()
                    }
                    refreshAll(includeConfig = true)
                    busy = false
                }
            }
        )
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
        val selectedSet = if (target == FasListTab.WHITELIST) config.whitelist else config.blacklist
        FasAppPickerSheet(
            target = target,
            apps = installedApps,
            gamePackages = gamePackages,
            selected = selectedSet,
            outerRadius = outerRadius,
            innerRadius = innerRadius,
            onTick = ::tick,
            onDismiss = { pickerTarget = null },
            onToggle = { pkg, checked ->
                tick()
                scope.launch {
                    val ok = if (target == FasListTab.WHITELIST) {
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
        FasOverrideSheet(
            packageName = pkg,
            title = appLabels[pkg] ?: pkg,
            initial = existing,
            onTick = ::tick,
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

@Composable
private fun FasHeroCard(
    daemonOnline: Boolean,
    loading: Boolean,
    enabled: Boolean,
    busy: Boolean,
    status: FasStatus,
    diag: FasDiagnostics?,
    activeAppLabel: String?,
    whitelistCount: Int,
    outerRadius: Dp,
    onToggleEnabled: (Boolean) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val isLive = !loading && enabled && daemonOnline &&
        (status == FasStatus.ACTIVE_EBPF || status == FasStatus.ACTIVE_FALLBACK)
    val isError = !loading && (!daemonOnline ||
        (enabled && (status == FasStatus.KERNEL_UNSUPPORTED || status == FasStatus.BLACKLISTED)))
    val isPaused = !loading && enabled && daemonOnline &&
        (status == FasStatus.PAUSED_LOADING || status == FasStatus.PAUSED_FREEFORM)

    val containerBg by animateColorAsState(
        targetValue = when {
            isError -> scheme.errorContainer
            loading || !enabled -> scheme.surfaceContainerLow
            isPaused -> scheme.tertiaryContainer
            else -> scheme.primaryContainer
        },
        animationSpec = motion.defaultEffectsSpec<Color>(),
        label = "fasHeroBg"
    )
    val contentFg by animateColorAsState(
        targetValue = when {
            isError -> scheme.onErrorContainer
            loading || !enabled -> scheme.onSurface
            isPaused -> scheme.onTertiaryContainer
            else -> scheme.onPrimaryContainer
        },
        animationSpec = motion.defaultEffectsSpec<Color>(),
        label = "fasHeroFg"
    )
    val iconBoxBg by animateColorAsState(
        targetValue = when {
            isError -> scheme.onErrorContainer.copy(alpha = 0.14f)
            !loading && enabled && daemonOnline && isPaused -> scheme.tertiary
            !loading && enabled && daemonOnline -> scheme.primary
            else -> scheme.surfaceContainerHighest
        },
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "fasHeroIconBg"
    )
    val iconTint by animateColorAsState(
        targetValue = when {
            isError -> scheme.onErrorContainer
            !loading && enabled && daemonOnline && isPaused -> scheme.onTertiary
            !loading && enabled && daemonOnline -> scheme.onPrimary
            else -> scheme.onSurfaceVariant
        },
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "fasHeroIconTint"
    )

    val perfIndex = diag?.perfIndex ?: 0.0
    val animatedPerf by animateFloatAsState(
        targetValue = perfIndex.toFloat().coerceIn(0f, 1f),
        animationSpec = motion.defaultSpatialSpec<Float>(),
        label = "fasHeroPerf"
    )

    val headlineText = when {
        loading -> localizedLabel("Memuat", "Loading")
        !daemonOnline -> localizedLabel("Offline", "Offline")
        !enabled -> localizedLabel("Nonaktif", "Off")
        status == FasStatus.ACTIVE_EBPF -> localizedLabel("Aktif · eBPF", "Active · eBPF")
        status == FasStatus.ACTIVE_FALLBACK -> localizedLabel("Aktif · Fallback", "Active · Fallback")
        status == FasStatus.PAUSED_LOADING -> localizedLabel("Dijeda · Loading", "Paused · Loading")
        status == FasStatus.PAUSED_FREEFORM -> localizedLabel("Dijeda · Freeform", "Paused · Freeform")
        status == FasStatus.KERNEL_UNSUPPORTED -> localizedLabel("Tidak didukung", "Unsupported")
        status == FasStatus.BLACKLISTED -> localizedLabel("Diblokir", "Blacklisted")
        else -> localizedLabel("Aktif", "Active")
    }

    val sublineText = when {
        loading -> localizedLabel("Menghubungkan ke luminad", "Connecting to luminad")
        !daemonOnline -> localizedLabel("Jalankan daemon dari Beranda", "Start daemon from Home")
        !enabled -> localizedLabel("Penjadwalan frekuensi adaptif", "Adaptive frequency scaling")
        !diag?.note.isNullOrBlank() -> diag?.note.orEmpty()
        isLive && activeAppLabel != null -> activeAppLabel
        whitelistCount == 0 -> localizedLabel("Belum ada game", "No games yet")
        else -> localizedLabel("$whitelistCount game di whitelist", "$whitelistCount games whitelisted")
    }

    val nestedRadius = (outerRadius - 8.dp).coerceAtLeast(14.dp)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(outerRadius),
        color = containerBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(iconBoxBg),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        loading -> CircularWavyProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = iconTint,
                            trackColor = iconTint.copy(alpha = 0.24f)
                        )
                        isLive && diag?.activePackage != null -> FasAppIcon(
                            packageName = diag.activePackage,
                            contentDescription = activeAppLabel,
                            fallbackIcon = Icons.Rounded.AutoGraph,
                            size = 48.dp,
                            cornerRadius = 14.dp
                        )
                        else -> Icon(
                            imageVector = when {
                                isError -> Icons.Rounded.WarningAmber
                                enabled -> Icons.Rounded.AutoGraph
                                else -> Icons.Rounded.Speed
                            },
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = headlineText,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            platformStyle = fasNoPad
                        ),
                        color = contentFg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = sublineText,
                        style = MaterialTheme.typography.bodySmall.copy(platformStyle = fasNoPad),
                        color = contentFg.copy(alpha = 0.80f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Switch(
                    checked = !loading && daemonOnline && enabled,
                    enabled = !busy && !loading && daemonOnline,
                    onCheckedChange = onToggleEnabled,
                    thumbContent = {
                        Icon(
                            imageVector = if (!loading && daemonOnline && enabled) {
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

            if (isLive && (diag?.targetFps != null || perfIndex > 0.0)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(nestedRadius))
                        .background(contentFg.copy(alpha = 0.08f))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = localizedLabel("Target FPS", "Target FPS"),
                                style = MaterialTheme.typography.labelSmall.copy(platformStyle = fasNoPad),
                                color = contentFg.copy(alpha = 0.72f)
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                OdometerNumber(
                                    value = diag?.targetFps?.toString() ?: "--",
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = contentFg
                                )
                                Text(
                                    text = "FPS",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        platformStyle = fasNoPad
                                    ),
                                    color = contentFg.copy(alpha = 0.72f)
                                )
                            }
                        }

                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = localizedLabel("Indeks performa", "Perf index"),
                                style = MaterialTheme.typography.labelSmall.copy(platformStyle = fasNoPad),
                                color = contentFg.copy(alpha = 0.72f)
                            )
                            OdometerNumber(
                                value = "${(perfIndex * 100.0).toInt()}%",
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = contentFg
                            )
                        }
                    }

                    LinearWavyProgressIndicator(
                        progress = { animatedPerf },
                        color = contentFg,
                        trackColor = contentFg.copy(alpha = 0.20f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FasStatusRow(
    shape: Shape,
    icon: ImageVector,
    title: String,
    value: String,
    highlighted: Boolean,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val src = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(pressScale(src, 0.985f))
            .clip(shape)
            .background(scheme.surfaceContainerLow)
            .clickable(interactionSource = src, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(
                    if (highlighted) scheme.primary.copy(alpha = 0.14f)
                    else scheme.surfaceContainerHigh
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (highlighted) scheme.primary else scheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
                platformStyle = fasNoPad
            ),
            color = scheme.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
                platformStyle = fasNoPad
            ),
            color = if (highlighted) scheme.primary else scheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun FasTabSegment(
    label: String,
    count: Int,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val corner by animateDpAsState(
        targetValue = if (selected) 22.dp else 14.dp,
        animationSpec = motion.fastSpatialSpec<Dp>(),
        label = "fasTabCorner"
    )
    val bg by animateColorAsState(
        targetValue = if (selected) scheme.secondaryContainer else Color.Transparent,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "fasTabBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "fasTabFg"
    )
    val countBg by animateColorAsState(
        targetValue = if (selected) {
            scheme.onSecondaryContainer.copy(alpha = 0.14f)
        } else {
            scheme.surfaceContainerHighest
        },
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "fasTabCountBg"
    )
    val src = remember { MutableInteractionSource() }

    Row(
        modifier = modifier
            .height(38.dp)
            .then(pressScale(src, 0.96f))
            .clip(RoundedCornerShape(corner))
            .background(bg)
            .semantics { role = Role.Tab }
            .clickable(interactionSource = src, indication = null, onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(platformStyle = fasNoPad),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = fg,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(countBg)
                .padding(horizontal = 6.dp, vertical = 1.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "$count",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                    platformStyle = fasNoPad
                ),
                color = fg,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun FasGearStrip(
    selectedGears: Set<Int>,
    interactive: Boolean,
    containerColor: Color,
    height: Dp,
    onToggleGear: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val peakGear = selectedGears.maxOrNull()

    Row(
        modifier = modifier
            .height(height)
            .clip(CircleShape)
            .background(containerColor)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DEFAULT_FAS_GEARS.forEachIndexed { idx, gear ->
            val selected = gear in selectedGears
            val isPeak = selected && gear == peakGear
            val segShape = when (idx) {
                0 -> RoundedCornerShape(
                    topStart = height / 2,
                    bottomStart = height / 2,
                    topEnd = 6.dp,
                    bottomEnd = 6.dp
                )
                DEFAULT_FAS_GEARS.lastIndex -> RoundedCornerShape(
                    topStart = 6.dp,
                    bottomStart = 6.dp,
                    topEnd = height / 2,
                    bottomEnd = height / 2
                )
                else -> RoundedCornerShape(6.dp)
            }
            val bg by animateColorAsState(
                targetValue = when {
                    isPeak -> scheme.primary
                    selected -> scheme.secondaryContainer
                    else -> Color.Transparent
                },
                animationSpec = motion.fastEffectsSpec<Color>(),
                label = "fasGearSegBg"
            )
            val fg by animateColorAsState(
                targetValue = when {
                    isPeak -> scheme.onPrimary
                    selected -> scheme.onSecondaryContainer
                    else -> scheme.onSurfaceVariant.copy(alpha = 0.45f)
                },
                animationSpec = motion.fastEffectsSpec<Color>(),
                label = "fasGearSegFg"
            )
            val src = remember(gear) { MutableInteractionSource() }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(segShape)
                    .background(bg)
                    .then(
                        if (interactive && onToggleGear != null) {
                            Modifier
                                .semantics {
                                    role = Role.Checkbox
                                    toggleableState = if (selected) ToggleableState.On else ToggleableState.Off
                                }
                                .clickable(interactionSource = src, indication = null) {
                                    onToggleGear(gear)
                                }
                        } else {
                            Modifier
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "$gear",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        fontFeatureSettings = "tnum",
                        platformStyle = fasNoPad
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
private fun FasWhitelistGameRow(
    shape: Shape,
    packageName: String,
    title: String,
    gears: List<Int>,
    marginFps: Double,
    isLive: Boolean,
    onTune: () -> Unit,
    onRemove: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val src = remember { MutableInteractionSource() }
    val peakGear = remember(gears) { gears.maxOrNull() ?: 60 }
    val marginStr = remember(marginFps) { String.format(Locale.US, "±%.1f", marginFps) }
    val bgColor = if (isLive) {
        scheme.primaryContainer.copy(alpha = 0.42f)
    } else {
        scheme.surfaceContainerLow
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .then(pressScale(src, 0.985f))
            .clip(shape)
            .clickable(interactionSource = src, indication = null, onClick = onTune),
        shape = shape,
        color = bgColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FasAppIcon(
                packageName = packageName,
                contentDescription = title,
                fallbackIcon = Icons.Rounded.SportsEsports,
                size = 44.dp,
                cornerRadius = 13.dp
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            platformStyle = fasNoPad
                        ),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isLive) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(scheme.primary)
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = localizedLabel("Aktif", "Live"),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    platformStyle = fasNoPad
                                ),
                                color = scheme.onPrimary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                Text(
                    text = packageName,
                    style = MaterialTheme.typography.bodySmall.copy(platformStyle = fasNoPad),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                shape = CircleShape,
                color = scheme.secondaryContainer
            ) {
                Text(
                    text = "$peakGear · $marginStr",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                        platformStyle = fasNoPad
                    ),
                    color = scheme.onSecondaryContainer,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }

            IconButton(
                onClick = onRemove,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = localizedLabel("Hapus dari whitelist", "Remove from whitelist"),
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun FasBlacklistRow(
    shape: Shape,
    packageName: String,
    title: String,
    onRemove: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceContainerLow)
            .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        FasAppIcon(
            packageName = packageName,
            contentDescription = title,
            fallbackIcon = Icons.Rounded.Shield,
            size = 44.dp,
            cornerRadius = 13.dp,
            showShieldBadge = true
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = fasNoPad
                ),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = packageName,
                style = MaterialTheme.typography.bodySmall.copy(platformStyle = fasNoPad),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Surface(
            shape = CircleShape,
            color = scheme.tertiaryContainer
        ) {
            Text(
                text = localizedLabel("Dikecualikan", "Excluded"),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = fasNoPad
                ),
                color = scheme.onTertiaryContainer,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
            )
        }
        IconButton(
            onClick = onRemove,
            modifier = Modifier.size(34.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = localizedLabel("Hapus dari blacklist", "Remove from blacklist"),
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun FasEmptyCard(
    icon: ImageVector,
    title: String,
    body: String,
    shape: Shape
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceContainerLow)
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(scheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(22.dp)
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = scheme.onSurface,
            textAlign = TextAlign.Center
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
private fun FasDiagnosticsSheet(
    diag: FasDiagnostics?,
    status: FasStatus,
    appLabels: Map<String, String>,
    onDismiss: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isAmoled = scheme.surfaceContainerLowest == Color.Black
    val scrim = if (isAmoled) Color.Black.copy(alpha = 0.5f) else scheme.scrim.copy(alpha = 0.32f)
    val sheetBg = lerp(scheme.surfaceContainerLow, scheme.primary, 0.05f)

    val activePkg = diag?.activePackage
    val activeName = activePkg?.let { appLabels[it] ?: it } ?: "-"
    val errCount = diag?.attachErrors ?: 0L
    val dropCount = diag?.droppedEvents ?: 0L
    val perfIndex = diag?.perfIndex ?: 0.0
    val animPerf by animateFloatAsState(
        targetValue = perfIndex.toFloat().coerceIn(0f, 1f),
        animationSpec = motion.defaultSpatialSpec<Float>(),
        label = "diagPerf"
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = sheetBg,
        scrimColor = scrim,
        tonalElevation = 1.dp,
        dragHandle = null,
        contentWindowInsets = { WindowInsets.statusBars }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 4.dp)
                    .size(width = 32.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(scheme.onSurfaceVariant.copy(alpha = 0.4f))
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = localizedLabel("Diagnostik engine", "Engine diagnostics"),
                    style = MaterialTheme.typography.headlineSmall,
                    color = scheme.onSurface
                )
                Text(
                    text = localizedLabel(
                        "Status sensor frame, utilitas CPU, dan probe eBPF real-time",
                        "Real-time frame source, CPU sampler, and eBPF probe status"
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant
                )
            }

            if (perfIndex > 0.0 || diag?.targetFps != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(scheme.surfaceContainerHigh)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = localizedLabel("Indeks performa aktif", "Active performance index"),
                            style = MaterialTheme.typography.labelLarge.copy(platformStyle = fasNoPad),
                            color = scheme.onSurface
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (diag?.targetFps != null) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(scheme.primaryContainer)
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "${diag.targetFps} FPS",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum",
                                            platformStyle = fasNoPad
                                        ),
                                        color = scheme.onPrimaryContainer
                                    )
                                }
                            }
                            Text(
                                text = "${(perfIndex * 100.0).toInt()}%",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                    platformStyle = fasNoPad
                                ),
                                color = scheme.primary
                            )
                        }
                    }
                    LinearWavyProgressIndicator(
                        progress = { animPerf },
                        color = scheme.primary,
                        trackColor = scheme.surfaceContainerHighest,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    FasDiagCell(
                        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 4.dp, bottomStart = 4.dp, bottomEnd = 4.dp),
                        icon = Icons.Rounded.Speed,
                        label = localizedLabel("Sumber frame", "Frame source"),
                        value = formatFpsBackend(diag?.fpsBackend),
                        highlighted = diag?.fpsBackend != null && diag.fpsBackend != "none",
                        modifier = Modifier.weight(1f)
                    )
                    FasDiagCell(
                        shape = RoundedCornerShape(topStart = 4.dp, topEnd = 24.dp, bottomStart = 4.dp, bottomEnd = 4.dp),
                        icon = Icons.Rounded.Memory,
                        label = localizedLabel("Sumber CPU", "CPU source"),
                        value = formatCpuBackend(diag?.cpuBackend),
                        highlighted = diag?.cpuBackend != null && diag.cpuBackend != "none",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    FasDiagCell(
                        shape = RoundedCornerShape(4.dp),
                        icon = Icons.Rounded.SportsEsports,
                        appPackage = activePkg,
                        label = localizedLabel("Game aktif", "Active game"),
                        value = activeName,
                        highlighted = activePkg != null,
                        modifier = Modifier.weight(1f)
                    )
                    FasDiagCell(
                        shape = RoundedCornerShape(4.dp),
                        icon = Icons.Rounded.Tune,
                        label = localizedLabel("Error / drop", "Errors / drops"),
                        value = "$errCount / $dropCount",
                        isAlert = errCount > 0L || dropCount > 0L,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    val clobbers = diag?.governorClobbers ?: 0L
                    val zeroFrame = diag?.zeroFrameWarning == true
                    FasDiagCell(
                        shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 24.dp, bottomEnd = 4.dp),
                        icon = Icons.Rounded.Shield,
                        label = localizedLabel("Clobber sysfs", "Sysfs clobbers"),
                        value = "$clobbers",
                        isAlert = clobbers > 0L,
                        modifier = Modifier.weight(1f)
                    )
                    FasDiagCell(
                        shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 4.dp, bottomEnd = 24.dp),
                        icon = Icons.Rounded.AutoGraph,
                        label = localizedLabel("Frame eBPF", "eBPF frames"),
                        value = if (zeroFrame) {
                            localizedLabel("0 frame", "0 frames")
                        } else if (diag?.fpsBackend == "ringbuf" || diag?.fpsBackend == "perf") {
                            localizedLabel("Normal", "Healthy")
                        } else {
                            "—"
                        },
                        highlighted = !zeroFrame && (diag?.fpsBackend == "ringbuf" || diag?.fpsBackend == "perf"),
                        isAlert = zeroFrame,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (!diag?.note.isNullOrBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = if (status == FasStatus.KERNEL_UNSUPPORTED || status == FasStatus.BLACKLISTED) {
                        scheme.errorContainer
                    } else {
                        scheme.surfaceContainerHigh
                    }
                ) {
                    Text(
                        text = diag?.note.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (status == FasStatus.KERNEL_UNSUPPORTED || status == FasStatus.BLACKLISTED) {
                            scheme.onErrorContainer
                        } else {
                            scheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
                horizontalArrangement = Arrangement.End
            ) {
                Button(
                    onClick = onDismiss,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp)
                ) {
                    Text(localizedLabel("Tutup", "Close"))
                }
            }
        }
    }
}

@Composable
private fun FasDiagCell(
    shape: Shape,
    icon: ImageVector,
    label: String,
    value: String,
    appPackage: String? = null,
    highlighted: Boolean = false,
    isAlert: Boolean = false,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = shape,
        color = scheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (appPackage != null) {
                FasAppIcon(
                    packageName = appPackage,
                    contentDescription = value,
                    fallbackIcon = icon,
                    size = 34.dp,
                    cornerRadius = 10.dp
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            when {
                                isAlert -> scheme.errorContainer
                                highlighted -> scheme.primary.copy(alpha = 0.14f)
                                else -> scheme.surfaceContainerHighest
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = when {
                            isAlert -> scheme.onErrorContainer
                            highlighted -> scheme.primary
                            else -> scheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(platformStyle = fasNoPad),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                        platformStyle = fasNoPad
                    ),
                    color = if (isAlert) scheme.error else scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun FasAppPickerSheet(
    target: FasListTab,
    apps: List<FasAppEntry>,
    gamePackages: Set<String>,
    selected: Set<String>,
    outerRadius: Dp,
    innerRadius: Dp,
    onTick: () -> Unit,
    onDismiss: () -> Unit,
    onToggle: (String, Boolean) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isAmoled = scheme.surfaceContainerLowest == Color.Black
    val scrim = if (isAmoled) Color.Black.copy(alpha = 0.5f) else scheme.scrim.copy(alpha = 0.32f)
    val sheetBg = lerp(scheme.surfaceContainerLow, scheme.primary, 0.05f)

    val initialSelected = remember(target) { selected }
    val hasDetectedGames = remember(apps, gamePackages) {
        apps.any { it.packageName in gamePackages }
    }
    var filter by remember(target, hasDetectedGames) {
        mutableStateOf(
            if (target == FasListTab.WHITELIST && hasDetectedGames) {
                FasPickerFilter.GAMES
            } else {
                FasPickerFilter.APPS
            }
        )
    }
    var query by remember { mutableStateOf("") }

    val filtered = remember(apps, gamePackages, filter, query, initialSelected) {
        val q = query.trim().lowercase(Locale.ROOT)
        val base = if (q.isNotEmpty()) {
            apps.filter {
                it.label.lowercase(Locale.ROOT).contains(q) ||
                    it.packageName.lowercase(Locale.ROOT).contains(q)
            }
        } else {
            when (filter) {
                FasPickerFilter.GAMES -> apps.filter {
                    it.packageName in gamePackages || it.packageName in initialSelected
                }
                FasPickerFilter.APPS -> apps.filter {
                    !it.isSystem || it.packageName in initialSelected
                }
                FasPickerFilter.ALL -> apps
            }
        }
        base.sortedWith(
            compareByDescending<FasAppEntry> { it.packageName in initialSelected }
                .thenByDescending { it.packageName in gamePackages }
                .thenBy { it.label.lowercase(Locale.ROOT) }
        )
    }

    val closeSheet: () -> Unit = {
        scope.launch {
            sheetState.hide()
        }.invokeOnCompletion {
            if (!sheetState.isVisible) onDismiss()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = sheetBg,
        scrimColor = scrim,
        tonalElevation = 1.dp,
        dragHandle = null,
        contentWindowInsets = { WindowInsets.statusBars }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 4.dp)
                    .size(width = 32.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(scheme.onSurfaceVariant.copy(alpha = 0.4f))
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, top = 10.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (target == FasListTab.WHITELIST) {
                            localizedLabel("Pilih game", "Select games")
                        } else {
                            localizedLabel("Pilih aplikasi", "Select apps")
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (target == FasListTab.WHITELIST) {
                            localizedLabel("Ketuk untuk memilih, lalu tekan Selesai.", "Tap to select, then tap Done.")
                        } else {
                            localizedLabel("Aplikasi terpilih dikecualikan dari eBPF.", "Selected apps are excluded from eBPF.")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = scheme.primaryContainer
                ) {
                    Text(
                        text = "${selected.size}",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                            platformStyle = fasNoPad
                        ),
                        color = scheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .height(46.dp)
                    .clip(CircleShape)
                    .background(scheme.surfaceContainerHigh)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            text = localizedLabel("Cari nama atau paket...", "Search name or package..."),
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant.copy(alpha = 0.7f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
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
                AnimatedVisibility(
                    visible = query.isNotEmpty(),
                    enter = fadeIn(motion.fastEffectsSpec()) + scaleIn(initialScale = 0.8f),
                    exit = fadeOut(motion.fastEffectsSpec()) + scaleOut(targetScale = 0.8f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(scheme.surfaceContainerHighest)
                            .clickable { query = "" },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Clear,
                            contentDescription = localizedLabel("Hapus pencarian", "Clear search"),
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            if (query.isEmpty()) {
                val filterTabs = listOf(
                    FasPickerFilter.GAMES to localizedLabel("Game", "Games"),
                    FasPickerFilter.APPS to localizedLabel("Aplikasi", "Apps"),
                    FasPickerFilter.ALL to localizedLabel("Semua", "All")
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(CircleShape)
                        .background(scheme.surfaceContainerHigh)
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    filterTabs.forEach { (tab, lbl) ->
                        val active = filter == tab
                        val pillBg by animateColorAsState(
                            targetValue = if (active) scheme.secondaryContainer else Color.Transparent,
                            animationSpec = motion.fastEffectsSpec<Color>(),
                            label = "fasFilterBg"
                        )
                        val pillFg by animateColorAsState(
                            targetValue = if (active) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
                            animationSpec = motion.fastEffectsSpec<Color>(),
                            label = "fasFilterFg"
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(pillBg)
                                .semantics { role = Role.Tab }
                                .clickable {
                                    if (!active) {
                                        onTick()
                                        filter = tab
                                    }
                                }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = lbl,
                                style = MaterialTheme.typography.labelMedium.copy(platformStyle = fasNoPad),
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = pillFg,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .weight(1f, fill = false),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (filtered.isEmpty()) {
                    item(key = "picker_empty") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(outerRadius))
                                .background(scheme.surfaceContainerHigh)
                                .padding(vertical = 28.dp, horizontal = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = localizedLabel("Tidak ada hasil", "No matching apps"),
                                style = MaterialTheme.typography.titleSmall,
                                color = scheme.onSurface
                            )
                            Text(
                                text = localizedLabel(
                                    "Coba kata kunci lain atau tab Semua.",
                                    "Try another query or the All tab."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    itemsIndexed(
                        items = filtered,
                        key = { _, app -> app.packageName }
                    ) { idx, app ->
                        val isSelected = app.packageName in selected
                        val rowBg by animateColorAsState(
                            targetValue = if (isSelected) scheme.secondaryContainer else scheme.surfaceContainerHigh,
                            animationSpec = motion.fastEffectsSpec<Color>(),
                            label = "fasPickerRowBg"
                        )
                        val rowFg = if (isSelected) scheme.onSecondaryContainer else scheme.onSurface
                        val rowSub = if (isSelected) {
                            scheme.onSecondaryContainer.copy(alpha = 0.78f)
                        } else {
                            scheme.onSurfaceVariant
                        }
                        val src = remember(app.packageName) { MutableInteractionSource() }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(pressScale(src, 0.99f))
                                .clip(
                                    connectedContainerShape(
                                        index = idx,
                                        count = filtered.size,
                                        outerRadius = outerRadius,
                                        innerRadius = innerRadius
                                    )
                                )
                                .background(rowBg)
                                .semantics {
                                    role = Role.Checkbox
                                    toggleableState = if (isSelected) ToggleableState.On else ToggleableState.Off
                                }
                                .clickable(interactionSource = src, indication = null) {
                                    onToggle(app.packageName, !isSelected)
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            FasAppIcon(
                                packageName = app.packageName,
                                contentDescription = app.label,
                                fallbackIcon = if (app.packageName in gamePackages) Icons.Rounded.SportsEsports else Icons.Rounded.Speed,
                                size = 40.dp,
                                cornerRadius = 12.dp
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.titleSmall.copy(platformStyle = fasNoPad),
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = rowFg,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = app.packageName,
                                    style = MaterialTheme.typography.bodySmall.copy(platformStyle = fasNoPad),
                                    color = rowSub,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) scheme.primary else scheme.surfaceContainerHighest),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = localizedLabel("Dipilih", "Selected"),
                                        tint = scheme.onPrimary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 14.dp),
                horizontalArrangement = Arrangement.End
            ) {
                Button(
                    onClick = {
                        onTick()
                        closeSheet()
                    },
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = localizedLabel("Selesai", "Done"),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun FasOverrideSheet(
    packageName: String,
    title: String,
    initial: FasGameOverride,
    onTick: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (FasGameOverride) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isAmoled = scheme.surfaceContainerLowest == Color.Black
    val scrim = if (isAmoled) Color.Black.copy(alpha = 0.5f) else scheme.scrim.copy(alpha = 0.32f)
    val sheetBg = lerp(scheme.surfaceContainerLow, scheme.primary, 0.05f)

    var gears by remember(initial) { mutableStateOf(initial.targetFpsGears.toSet()) }
    var margin by remember(initial) { mutableDoubleStateOf(initial.marginFps) }

    val quickPresets = remember {
        listOf(
            "60" to setOf(30, 60),
            "90" to setOf(30, 60, 90),
            "120" to setOf(30, 60, 90, 120),
            "ALL" to DEFAULT_FAS_GEARS.toSet()
        )
    }

    val closeSheet: (() -> Unit) -> Unit = { after ->
        scope.launch {
            sheetState.hide()
        }.invokeOnCompletion {
            if (!sheetState.isVisible) {
                onDismiss()
                after()
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = sheetBg,
        scrimColor = scrim,
        tonalElevation = 1.dp,
        dragHandle = null,
        contentWindowInsets = { WindowInsets.statusBars }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 4.dp)
                    .size(width = 32.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(scheme.onSurfaceVariant.copy(alpha = 0.4f))
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, top = 10.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FasAppIcon(
                    packageName = packageName,
                    contentDescription = title,
                    fallbackIcon = Icons.Rounded.SportsEsports,
                    size = 44.dp,
                    cornerRadius = 13.dp
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(scheme.surfaceContainerHigh)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = localizedLabel("Target FPS", "Target FPS"),
                            style = MaterialTheme.typography.titleSmall.copy(platformStyle = fasNoPad),
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onSurface
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            quickPresets.forEach { (tag, presetSet) ->
                                val matched = gears == presetSet
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (matched) scheme.secondaryContainer else scheme.surfaceContainerHighest)
                                        .clickable {
                                            onTick()
                                            gears = presetSet
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = if (tag == "ALL") localizedLabel("Semua", "All") else tag,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum",
                                            platformStyle = fasNoPad
                                        ),
                                        color = if (matched) scheme.onSecondaryContainer else scheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    FasGearStrip(
                        selectedGears = gears,
                        interactive = true,
                        containerColor = scheme.surfaceContainerHighest,
                        height = 42.dp,
                        onToggleGear = { gear ->
                            onTick()
                            gears = if (gear in gears && gears.size > 1) {
                                gears - gear
                            } else {
                                gears + gear
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        text = localizedLabel(
                            "Ketuk tiap angka untuk mengaktifkan atau menonaktifkan target.",
                            "Tap each step to enable or disable a target."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(scheme.surfaceContainerHigh)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = localizedLabel("Margin FPS", "FPS margin"),
                            style = MaterialTheme.typography.titleSmall.copy(platformStyle = fasNoPad),
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onSurface
                        )
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(scheme.primaryContainer)
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = String.format(Locale.US, "±%.1f FPS", margin),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                    platformStyle = fasNoPad
                                ),
                                color = scheme.onPrimaryContainer
                            )
                        }
                    }
                    Text(
                        text = localizedLabel(
                            "Toleransi turun FPS sebelum frekuensi dinaikkan (lebih kecil lebih responsif).",
                            "Allowed FPS dip before scaling up (smaller is more responsive)."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .clip(CircleShape)
                            .background(scheme.surfaceContainerHighest)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        FAS_MARGIN_OPTIONS.forEach { opt ->
                            val selected = abs(margin - opt) < 0.01
                            val pillBg by animateColorAsState(
                                targetValue = if (selected) scheme.primary else Color.Transparent,
                                animationSpec = motion.fastEffectsSpec<Color>(),
                                label = "fasMarginBg"
                            )
                            val pillFg by animateColorAsState(
                                targetValue = if (selected) scheme.onPrimary else scheme.onSurfaceVariant,
                                animationSpec = motion.fastEffectsSpec<Color>(),
                                label = "fasMarginFg"
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(pillBg)
                                    .semantics { role = Role.RadioButton }
                                    .clickable {
                                        onTick()
                                        margin = opt
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = String.format(Locale.US, "%.1f", opt),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        fontFeatureSettings = "tnum",
                                        platformStyle = fasNoPad
                                    ),
                                    color = pillFg,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                ) {
                    TextButton(onClick = { closeSheet {} }) {
                        Text(localizedLabel("Batal", "Cancel"))
                    }
                    Button(
                        shape = CircleShape,
                        onClick = {
                            val result = FasGameOverride(
                                enabled = true,
                                targetFpsGears = gears.toList().sorted().ifEmpty { DEFAULT_FAS_GEARS },
                                marginFps = margin.coerceIn(0.0, 10.0)
                            )
                            closeSheet { onSave(result) }
                        }
                    ) {
                        Text(localizedLabel("Simpan perubahan", "Save changes"))
                    }
                }
            }
        }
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
                    .widthIn(min = 280.dp, max = 340.dp)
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
                            "FAS memasang uprobe eBPF pada game whitelist untuk membaca frametime. Anti-cheat tertentu dapat mendeteksi hook tersebut. Gunakan blacklist untuk aplikasi perbankan atau anti-tamper.",
                            "FAS attaches an eBPF uprobe to whitelisted games to read frametimes. Some anti-cheat systems may detect it. Add banking or anti-tamper apps to the blacklist."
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
                            shape = CircleShape,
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun FasTuningSheet(
    config: FasConfig,
    onDismiss: () -> Unit,
    onSave: (
        coreTempThreshMc: Long,
        defaultMarginFps: Double,
        pollIntervalMs: Long,
        defaultCpuCeil: Double,
        fallbackTargetFps: Int
    ) -> Unit
) {
    val context = LocalContext.current
    val hapticConfig = LocalHapticConfig.current
    val scheme = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var tempMc by remember(config.coreTempThreshMc) { mutableStateOf(config.coreTempThreshMc) }
    var cpuCeilPct by remember(config.defaultCpuCeil) {
        mutableStateOf((config.defaultCpuCeil * 100.0).toInt().coerceIn(45, 100))
    }
    var pollMs by remember(config.pollIntervalMs) { mutableStateOf(config.pollIntervalMs) }
    var marginFps by remember(config.defaultMarginFps) { mutableStateOf(config.defaultMarginFps) }
    var fallbackFps by remember(config.fallbackTargetFps) { mutableStateOf(config.fallbackTargetFps) }

    val tempOptions = listOf(68_000L, 72_000L, 75_000L, 78_000L, 82_000L, 85_000L, 90_000L, 0L)
    val ceilOptions = listOf(60, 70, 80, 85, 90, 100)
    val pollOptions = listOf(100L, 150L, 200L, 300L, 500L)
    val marginOptions = listOf(1.0, 2.0, 3.0, 4.0, 5.0)
    val fallbackOptions = listOf(0, 60, 90, 120)

    fun tick() {
        LuminaHapticEngine.perform(context, hapticConfig, LuminaHapticPulse.Tick)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = scheme.surfaceContainerLow,
        scrimColor = if (scheme.surfaceContainerLowest == Color.Black) {
            Color.Black.copy(alpha = 0.5f)
        } else {
            scheme.scrim.copy(alpha = 0.32f)
        },
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 32.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(scheme.onSurfaceVariant.copy(alpha = 0.4f))
                )
            }

            Text(
                text = localizedLabel("Kontrol adaptif FAS", "Adaptive FAS tuning"),
                style = MaterialTheme.typography.headlineSmall.copy(platformStyle = fasNoPad),
                color = scheme.onSurface
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                FasTuningChipGroup(
                    title = localizedLabel("Target suhu inti", "Core temp limit"),
                    options = tempOptions,
                    selected = tempMc,
                    labelFor = { v -> if (v <= 0L) localizedLabel("Nonaktif", "Off") else "${v / 1000L}°C" },
                    onSelect = {
                        tick()
                        tempMc = it
                    }
                )

                FasTuningChipGroup(
                    title = localizedLabel("Plafon CPU maksimal", "Max CPU ceiling"),
                    options = ceilOptions,
                    selected = cpuCeilPct,
                    labelFor = { "$it%" },
                    onSelect = {
                        tick()
                        cpuCeilPct = it
                    }
                )

                FasTuningChipGroup(
                    title = localizedLabel("Interval kontrol", "Poll interval"),
                    options = pollOptions,
                    selected = pollMs,
                    labelFor = { "$it ms" },
                    onSelect = {
                        tick()
                        pollMs = it
                    }
                )

                FasTuningChipGroup(
                    title = localizedLabel("Margin FPS", "FPS margin"),
                    options = marginOptions,
                    selected = marginFps,
                    labelFor = { String.format(Locale.US, "%.1f", it) },
                    onSelect = {
                        tick()
                        marginFps = it
                    }
                )

                FasTuningChipGroup(
                    title = localizedLabel("Fallback target FPS", "Fallback target FPS"),
                    options = fallbackOptions,
                    selected = fallbackFps,
                    labelFor = { v -> if (v <= 0) localizedLabel("Otomatis", "Auto") else "$v FPS" },
                    onSelect = {
                        tick()
                        fallbackFps = it
                    }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text(localizedLabel("Batal", "Cancel"))
                }
                Button(
                    onClick = {
                        onSave(
                            tempMc,
                            marginFps,
                            pollMs,
                            cpuCeilPct / 100.0,
                            fallbackFps
                        )
                    },
                    shape = CircleShape
                ) {
                    Text(localizedLabel("Simpan perubahan", "Save changes"))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> FasTuningChipGroup(
    title: String,
    options: List<T>,
    selected: T,
    labelFor: (T) -> String,
    onSelect: (T) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge.copy(platformStyle = fasNoPad),
            color = scheme.primary
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { opt ->
                val isSelected = opt == selected
                Surface(
                    shape = CircleShape,
                    color = if (isSelected) scheme.primaryContainer else scheme.surfaceContainerHigh,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onSelect(opt) }
                ) {
                    Text(
                        text = labelFor(opt),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFeatureSettings = "tnum",
                            platformStyle = fasNoPad
                        ),
                        color = if (isSelected) scheme.onPrimaryContainer else scheme.onSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FasMetricTile(
    shape: Shape,
    label: String,
    value: String,
    highlighted: Boolean,
    isAlert: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val src = remember { MutableInteractionSource() }
    val bg = when {
        isAlert -> scheme.errorContainer
        highlighted -> scheme.secondaryContainer
        else -> scheme.surfaceContainerHigh
    }
    val fg = when {
        isAlert -> scheme.onErrorContainer
        highlighted -> scheme.onSecondaryContainer
        else -> scheme.onSurface
    }
    Surface(
        modifier = modifier
            .then(pressScale(src, 0.96f, true))
            .clip(shape)
            .semantics { role = Role.Button }
            .clickable(
                interactionSource = src,
                indication = null,
                onClick = onClick
            ),
        shape = shape,
        color = bg,
        contentColor = fg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(platformStyle = fasNoPad),
                color = fg.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                    platformStyle = fasNoPad
                ),
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatFpsBackend(raw: String?): String = when (raw?.lowercase(Locale.ROOT)) {
    "ringbuf" -> "eBPF RingBuf"
    "perf" -> "eBPF Perf"
    "tracefs" -> "Tracefs"
    else -> "-"
}

private fun formatCpuBackend(raw: String?): String = when (raw?.lowercase(Locale.ROOT)) {
    "ebpf_sched" -> "eBPF sched"
    "proc" -> "Proc"
    else -> "-"
}

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.luminatweaks.ui.screen

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luminatweaks.R
import com.luminatweaks.ui.component.LuminaBackButton
import com.luminatweaks.ui.component.luminaHazeHeader
import com.luminatweaks.ui.theme.LocalCornerRadius
import com.luminatweaks.ui.theme.LocalFloatingNavBar
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.delay

private fun compactNodePath(path: String): String {
    val parts = path.trim('/').split('/').filter { it.isNotBlank() }
    return if (parts.size >= 2) {
        "${parts[parts.size - 2]}/${parts.last()}"
    } else {
        path
    }
}

@Composable
internal fun BatteryCalibrationScreen(
    liveSnapshot: BatteryLiveSnapshot,
    calibration: CalibrationSnapshot,
    availableNodes: List<ChargeNodeInfo>,
    activeNodePath: String?,
    activeMode: String,
    isDaemonOffline: Boolean,
    onStartScan: () -> Unit,
    onCancelScan: () -> Unit,
    onSelectNode: (ChargeNodeInfo) -> Unit,
    onTestNode: (ChargeNodeInfo) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val scheme = MaterialTheme.colorScheme
    val isFloating = LocalFloatingNavBar.current
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomPadding = if (isFloating) 112.dp + navInset else 28.dp + navInset
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val hazeState = remember { HazeState() }
    val canRunDiag = liveSnapshot.isPlugged &&
        liveSnapshot.percent < 95 &&
        !isDaemonOffline &&
        availableNodes.isNotEmpty()

    var showManual by remember { mutableStateOf(false) }
    var manualMounted by remember { mutableStateOf(false) }
    var modeFilter by remember { mutableStateOf("all") }

    val hasBypass = remember(availableNodes) { availableNodes.any { it.mode == "bypass" } }
    val hasCut = remember(availableNodes) { availableNodes.any { it.mode != "bypass" } }
    val showFilters = hasBypass && hasCut

    val filteredNodes = remember(availableNodes, modeFilter) {
        when (modeFilter) {
            "bypass" -> availableNodes.filter { it.mode == "bypass" }
            "cut" -> availableNodes.filter { it.mode != "bypass" }
            else -> availableNodes
        }
    }

    LaunchedEffect(showManual) {
        if (showManual) {
            manualMounted = true
        } else if (manualMounted) {
            val exitDurationMs = (filteredNodes.size.coerceAtMost(6) * 26L) + 170L
            delay(exitDurationMs)
            manualMounted = false
        }
    }

    val resultByNode = remember(calibration.results) {
        calibration.results.associateBy { it.node }
    }

    val manualChevronRotation by animateFloatAsState(
        targetValue = if (showManual) 180f else 0f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "manualChevronRotation"
    )

    val filtersReveal by animateFloatAsState(
        targetValue = if (showManual) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (showManual) 220 else 180,
            delayMillis = if (showManual) 0 else (filteredNodes.size.coerceAtMost(6) * 18),
            easing = FastOutSlowInEasing
        ),
        label = "filtersReveal"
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
                            text = localizedLabel("Kalibrasi Node", "Node Calibration"),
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
            item(key = "calib_hero_card") {
                val configured = !activeNodePath.isNullOrBlank()
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(LocalCornerRadius.current),
                    color = scheme.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize(
                                animationSpec = spring(
                                    dampingRatio = 0.86f,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (configured) {
                                            scheme.primary.copy(alpha = 0.14f)
                                        } else {
                                            scheme.surfaceContainerHighest
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (configured) {
                                        Icons.Rounded.Verified
                                    } else {
                                        Icons.Rounded.Tune
                                    },
                                    contentDescription = null,
                                    tint = if (configured) scheme.primary else scheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = if (configured) {
                                        friendlyNodeName(activeNodePath)
                                    } else {
                                        localizedLabel("Belum Dikalibrasi", "Not Calibrated")
                                    },
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                                    ),
                                    color = scheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (configured) {
                                        localizedLabel(
                                            "Node utama aktif • ChargeHold & Batas Pengisian",
                                            "Active primary node • ChargeHold & Charge Limit"
                                        )
                                    } else {
                                        localizedLabel(
                                            "Deteksi jalur kontrol pengisian terbaik otomatis",
                                            "Automatically detects the best charge control path"
                                        )
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant
                                )
                            }

                            if (configured) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(scheme.primaryContainer)
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = modeBadgeLabel(activeMode),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                                        ),
                                        color = scheme.onPrimaryContainer
                                    )
                                }
                            }
                        }

                        if (calibration.isRunning) {
                            val phaseLabel = when (calibration.phase) {
                                "sampling_baseline" -> localizedLabel("Mengukur arus awal...", "Measuring baseline...")
                                "fast_fail" -> localizedLabel("Memeriksa respons sistem...", "Checking system response...")
                                "trend_check" -> localizedLabel("Memantau penurunan arus...", "Monitoring current drop...")
                                "settling" -> localizedLabel("Menunggu arus stabil...", "Waiting for current to settle...")
                                "recovering" -> localizedLabel("Memulihkan arus...", "Recovering current...")
                                else -> localizedLabel("Menguji jalur...", "Testing path...")
                            }
                            val currentName = if (!calibration.node.isNullOrBlank()) {
                                friendlyNodeName(calibration.node, calibration.label)
                            } else {
                                localizedLabel("Persiapan", "Preparing")
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = currentName,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    val stepText = if (calibration.step > 0 && calibration.total > 0) {
                                        "${calibration.step}/${calibration.total}"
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

                            OutlinedButton(
                                onClick = onCancelScan,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp),
                                shape = CircleShape
                            ) {
                                Text(localizedLabel("Hentikan", "Stop"))
                            }
                        } else {
                            if (isDaemonOffline) {
                                BatteryWarningBanner(
                                    title = localizedLabel("Daemon luminad tidak aktif", "luminad daemon offline"),
                                    description = localizedLabel(
                                        "Aktifkan daemon terlebih dahulu sebelum menjalankan kalibrasi.",
                                        "Start the daemon before running calibration."
                                    )
                                )
                            } else if (calibration.state == "failed" && !calibration.error.isNullOrBlank()) {
                                BatteryWarningBanner(
                                    title = localizedLabel("Kalibrasi gagal", "Calibration failed"),
                                    description = localizeCalibrationError(calibration.error)
                                )
                            }

                            Button(
                                onClick = onStartScan,
                                enabled = canRunDiag,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp),
                                shape = CircleShape
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (configured) {
                                        localizedLabel("Kalibrasi Ulang", "Recalibrate")
                                    } else {
                                        localizedLabel("Mulai Kalibrasi", "Start Calibration")
                                    },
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1
                                )
                            }

                            if (!canRunDiag && !isDaemonOffline) {
                                val hintText = when {
                                    !liveSnapshot.isPlugged -> localizedLabel(
                                        "Colokkan charger (baterai < 95%) untuk memulai kalibrasi",
                                        "Plug in a charger (battery < 95%) to start calibration"
                                    )
                                    liveSnapshot.percent >= 95 -> localizedLabel(
                                        "Baterai ${liveSnapshot.percent}% terlalu penuh, uji saat di bawah 95%",
                                        "Battery ${liveSnapshot.percent}% is too full, test below 95%"
                                    )
                                    else -> ""
                                }
                                if (hintText.isNotEmpty()) {
                                    Text(
                                        text = hintText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = scheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (availableNodes.isNotEmpty()) {
                item(key = "calib_manual_section") {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showManual = !showManual },
                            shape = RoundedCornerShape(LocalCornerRadius.current),
                            color = scheme.surfaceContainerLow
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
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(scheme.surfaceContainerHighest),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Memory,
                                        contentDescription = null,
                                        tint = scheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = localizedLabel("Pilih Manual", "Manual Selection"),
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                                        ),
                                        color = scheme.onSurface
                                    )
                                    Text(
                                        text = localizedLabel(
                                            "${availableNodes.size} node tersedia • Pilih 1 node utama",
                                            "${availableNodes.size} nodes available • Pick 1 primary node"
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = scheme.onSurfaceVariant
                                    )
                                }

                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = scheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .graphicsLayer { rotationZ = manualChevronRotation }
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = manualMounted,
                            enter = expandVertically(
                                animationSpec = spring(
                                    dampingRatio = 0.86f,
                                    stiffness = Spring.StiffnessMediumLow
                                ),
                                expandFrom = Alignment.Top
                            ) + fadeIn(animationSpec = tween(180)),
                            exit = shrinkVertically(
                                animationSpec = tween(
                                    durationMillis = 220,
                                    easing = FastOutSlowInEasing
                                ),
                                shrinkTowards = Alignment.Top
                            ) + fadeOut(animationSpec = tween(160))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .animateContentSize(
                                        animationSpec = spring(
                                            dampingRatio = 0.86f,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    ),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (showFilters) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .graphicsLayer {
                                                alpha = filtersReveal
                                                translationY = (1f - filtersReveal) * -10.dp.toPx()
                                            },
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = localizedLabel("Filter", "Filter"),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = scheme.onSurfaceVariant,
                                            modifier = Modifier.padding(start = 4.dp, end = 2.dp)
                                        )
                                        listOf(
                                            "all" to localizedLabel("Semua", "All"),
                                            "bypass" to "Bypass",
                                            "cut" to "Cut"
                                        ).forEach { (keyName, label) ->
                                            val active = modeFilter == keyName
                                            val bg by animateColorAsState(
                                                targetValue = if (active) scheme.primary else scheme.surfaceContainerHigh,
                                                animationSpec = tween(180),
                                                label = "filterBg"
                                            )
                                            val fg by animateColorAsState(
                                                targetValue = if (active) scheme.onPrimary else scheme.onSurfaceVariant,
                                                animationSpec = tween(180),
                                                label = "filterFg"
                                            )
                                            Surface(
                                                onClick = { modeFilter = keyName },
                                                shape = CircleShape,
                                                color = bg
                                            ) {
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                                                    ),
                                                    color = fg,
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                val canTestItem = canRunDiag && !calibration.isRunning
                                AnimatedContent(
                                    targetState = modeFilter,
                                    transitionSpec = {
                                        (fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                                            scaleIn(
                                                initialScale = 0.96f,
                                                animationSpec = tween(220, easing = FastOutSlowInEasing)
                                            ) +
                                            slideInVertically(
                                                animationSpec = tween(220, easing = FastOutSlowInEasing),
                                                initialOffsetY = { it / 12 }
                                            ))
                                            .togetherWith(
                                                fadeOut(tween(150, easing = FastOutSlowInEasing)) +
                                                    scaleOut(
                                                        targetScale = 0.96f,
                                                        animationSpec = tween(150, easing = FastOutSlowInEasing)
                                                    ) +
                                                    slideOutVertically(
                                                        animationSpec = tween(150, easing = FastOutSlowInEasing),
                                                        targetOffsetY = { -it / 16 }
                                                    )
                                            )
                                    },
                                    label = "nodeFilterContent"
                                ) { targetFilter ->
                                    val listForTab = remember(availableNodes, targetFilter) {
                                        when (targetFilter) {
                                            "bypass" -> availableNodes.filter { it.mode == "bypass" }
                                            "cut" -> availableNodes.filter { it.mode != "bypass" }
                                            else -> availableNodes
                                        }
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        listForTab.forEachIndexed { index, node ->
                                            StaggeredNodeRow(
                                                index = index,
                                                count = listForTab.size,
                                                visible = showManual,
                                                node = node,
                                                selected = node.path == activeNodePath,
                                                testResult = resultByNode[node.path],
                                                canTestItem = canTestItem,
                                                onSelectNode = onSelectNode,
                                                onTestNode = onTestNode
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
}

@Composable
private fun StaggeredNodeRow(
    index: Int,
    count: Int,
    visible: Boolean,
    node: ChargeNodeInfo,
    selected: Boolean,
    testResult: CalibrationResultItem?,
    canTestItem: Boolean,
    onSelectNode: (ChargeNodeInfo) -> Unit,
    onTestNode: (ChargeNodeInfo) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val reveal = remember { Animatable(0f) }

    LaunchedEffect(visible) {
        if (visible) {
            val staggerMs = (index.coerceAtMost(7) * 38L)
            if (staggerMs > 0L) {
                delay(staggerMs)
            }
            reveal.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.80f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        } else {
            val revIndex = (count - 1 - index).coerceAtLeast(0).coerceAtMost(6)
            val staggerMs = revIndex * 26L
            if (staggerMs > 0L) {
                delay(staggerMs)
            }
            reveal.animateTo(
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = 170,
                    easing = FastOutSlowInEasing
                )
            )
        }
    }

    val cardBg by animateColorAsState(
        targetValue = if (selected) {
            scheme.primaryContainer.copy(alpha = 0.48f)
        } else {
            scheme.surfaceContainerLow
        },
        animationSpec = tween(180),
        label = "nodeRowBg"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.05f else 1f,
        animationSpec = spring(
            dampingRatio = 0.65f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "nodeIconScale"
    )
    val pathLine = if (testResult != null) {
        "${compactNodePath(node.path)} • ${localizeCalibrationReason(testResult.reason)}"
    } else {
        compactNodePath(node.path)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                val p = reveal.value
                alpha = p.coerceIn(0f, 1f)
                translationY = (1f - p) * (if (visible) 22.dp.toPx() else 14.dp.toPx())
                val s = 0.955f + 0.045f * p
                scaleX = s
                scaleY = s
            }
            .clickable(enabled = visible) { onSelectNode(node) },
        shape = connectedContainerShape(index = index, count = count),
        color = cardBg
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 10.dp, top = 11.dp, bottom = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    }
                    .clip(RoundedCornerShape(11.dp))
                    .background(
                        if (selected) {
                            scheme.primary
                        } else {
                            scheme.surfaceContainerHighest
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (selected) Icons.Rounded.Check else Icons.Rounded.Memory,
                    contentDescription = null,
                    tint = if (selected) scheme.onPrimary else scheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = node.label,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (selected) {
                                    scheme.onPrimaryContainer.copy(alpha = 0.14f)
                                } else {
                                    scheme.surfaceContainerHighest
                                }
                            )
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = modeBadgeLabel(node.mode),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            ),
                            color = if (selected) {
                                scheme.onPrimaryContainer
                            } else {
                                scheme.onSurfaceVariant
                            }
                        )
                    }
                    if (testResult != null) {
                        val passed = testResult.outcome == "passed"
                        Text(
                            text = if (passed) {
                                localizedLabel("Lolos", "Pass")
                            } else {
                                localizedLabel("Gagal", "Fail")
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            ),
                            color = if (passed) scheme.primary else scheme.error
                        )
                    }
                }
                Text(
                    text = pathLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selected) {
                        scheme.onPrimaryContainer.copy(alpha = 0.78f)
                    } else {
                        scheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = { onTestNode(node) },
                enabled = canTestItem && visible,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = localizedLabel("Uji Node", "Test Node"),
                    tint = if (canTestItem) {
                        if (selected) scheme.onPrimaryContainer else scheme.primary
                    } else {
                        scheme.onSurfaceVariant.copy(alpha = 0.35f)
                    },
                    modifier = Modifier.size(20.dp)
                )
            }
        }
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
            "Colokkan charger terlebih dahulu sebelum memulai pengujian.",
            "Plug in a charger before starting diagnostics."
        )
        "UNPLUGGED_MID_TEST" -> localizedLabel(
            "Kabel charger terlepas di tengah pengujian.",
            "Charger cable was unplugged during diagnostics."
        )
        "SOC_TOO_HIGH" -> localizedLabel(
            "Kapasitas baterai terlalu penuh (>= 95%). Uji saat baterai di bawah 95%.",
            "Battery level is too high (>= 95%). Run diagnostics below 95%."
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

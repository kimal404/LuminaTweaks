@file:OptIn(
    androidx.compose.animation.ExperimentalSharedTransitionApi::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalMaterial3Api::class
)

package com.luminatweaks.ui.screen

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DataSaverOn
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.luminatweaks.R
import com.luminatweaks.data.ConfigRepository
import com.luminatweaks.data.DisplayRrMode
import com.luminatweaks.gamedeck.GameDeckPrefs
import com.luminatweaks.gamedeck.GameDeckSettingsScreen
import com.luminatweaks.service.FloatingFpsService
import com.luminatweaks.ui.component.LocalAppHazeState
import com.luminatweaks.ui.component.LocalAppSharedTransitionScope
import com.luminatweaks.ui.component.LuminaBackButton
import com.luminatweaks.ui.component.OdometerNumber
import com.luminatweaks.ui.component.RootAppDialog
import com.luminatweaks.ui.component.SharedBoundsAnchor
import com.luminatweaks.ui.component.luminaDialogBoundsTransform
import com.luminatweaks.ui.component.luminaGlassSurface
import com.luminatweaks.ui.component.luminaHazeHeader
import com.luminatweaks.ui.component.pressScale
import com.luminatweaks.ui.component.rememberSliderHaptics
import com.luminatweaks.ui.component.trackSubpageBounds
import com.luminatweaks.ui.theme.LocalCornerRadius
import com.luminatweaks.ui.theme.LocalFloatingNavBar
import com.luminatweaks.ui.theme.LocalGlassBlurSettings
import com.luminatweaks.ui.theme.LocalHapticConfig
import com.luminatweaks.ui.theme.LuminaHapticEngine
import com.luminatweaks.ui.theme.LuminaHapticPulse
import com.luminatweaks.util.DeviceUtil
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class TweaksSubpage(val key: String) {
    FLOATING_HUD("tweaks_floating_hud"),
    GAME_BAR("tweaks_game_bar"),
    MEMORY_ZRAM("tweaks_memory_zram"),
    HARDWARE("tweaks_hardware"),
    BATTERY("tweaks_battery"),
    UTILITY("tweaks_utility")
}

data class RendererItem(
    val id: String,
    val labelRes: Int
)

val RENDERER_OPTIONS = listOf(
    RendererItem("default", R.string.tweaks_renderer_system_default),
    RendererItem("skiagl", R.string.opt_default),
    RendererItem("skiavk", R.string.opt_default)
)

fun normalizeRendererId(id: String): String {
    return when (id.trim().lowercase()) {
        "skiavk", "skiavkthreaded", "vulkan", "vk" -> "skiavk"
        "skiagl", "skiaglthreaded", "opengl", "openglthreaded", "gles" -> "skiagl"
        else -> "default"
    }
}

fun getRendererDisplayLabel(id: String, defaultLabel: String): String {
    return when (normalizeRendererId(id)) {
        "skiavk" -> "Skia Vulkan"
        "skiagl" -> "Skia OpenGL"
        else -> defaultLabel
    }
}

fun getRendererShortLabel(id: String, defaultLabel: String): String {
    return when (normalizeRendererId(id)) {
        "skiavk" -> "Skia Vulkan"
        "skiagl" -> "Skia OpenGL"
        else -> defaultLabel
    }
}

private data class TweakDialogOption<T>(
    val value: T,
    val label: String
)

internal fun localizedLabel(id: String, en: String): String {
    val lang = Locale.getDefault().language.lowercase(Locale.ROOT)
    val isIndonesian = lang == "in" || lang == "id"
    return if (isIndonesian) id else en
}

@Suppress("DEPRECATION")
private fun currentDisplayHz(context: Context, windowManager: WindowManager?): Int? {
    val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        runCatching { context.display }.getOrNull() ?: windowManager?.defaultDisplay
    } else {
        windowManager?.defaultDisplay
    }
    return display?.refreshRate?.roundToInt()
}

private suspend fun applyTweakChange(
    snackbarHostState: SnackbarHostState,
    errorMessage: String,
    revert: () -> Unit,
    change: suspend () -> Any?
) {
    val result = runCatching { change() }
    val succeeded = result.isSuccess && ((result.getOrNull() as? Boolean) ?: true)
    if (!succeeded) {
        revert()
        snackbarHostState.showSnackbar(errorMessage)
    }
}

private suspend fun awaitPagerSettled(pagerState: PagerState?) {
    pagerState ?: return
    snapshotFlow { pagerState.isScrollInProgress }.first { !it }
}

@Composable
fun TweaksScreen(
    pagerState: PagerState? = null,
    onRegisterSubpageBounds: ((TweaksSubpage, Rect) -> Unit)? = null,
    onOpenSubpage: ((TweaksSubpage, Int) -> Unit)? = null,
    onOpenFloatingHud: (() -> Unit)? = null,
    onBackClick: (() -> Unit)? = null
) {
    BackHandler(enabled = onBackClick != null) { onBackClick?.invoke() }
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val cached = ConfigRepository.cachedTweaksState

    var isGlobalLiteMode by remember { mutableStateOf(cached?.isGlobalLiteMode ?: false) }
    var isGlobalTextureEnabled by remember { mutableStateOf(cached?.isGlobalTextureEnabled ?: false) }
    var rrModes by remember { mutableStateOf<List<DisplayRrMode>>(cached?.rrModes ?: emptyList()) }
    var currentRrId by remember { mutableStateOf<Int?>(cached?.currentRrId) }
    var liveRefreshRate by remember { mutableIntStateOf(60) }
    var currentRendererId by remember { mutableStateOf(normalizeRendererId(cached?.currentRendererId ?: "default")) }
    var currentIoScheduler by remember { mutableStateOf(cached?.currentIoScheduler ?: "mq-deadline") }
    var availableIoSchedulers by remember { mutableStateOf(emptyList<String>()) }

    var physicalRamGb by remember { mutableIntStateOf(8) }
    var zramSizeGb by remember { mutableIntStateOf(cached?.zramSizeGb?.takeIf { it > 0 } ?: 4) }
    var selectedZramAlgo by remember { mutableStateOf(cached?.zramAlgorithm?.takeIf { it.isNotBlank() } ?: "zstd") }
    var availableZramAlgos by remember { mutableStateOf(listOf("zstd", "lz4", "lzo-rle", "lzo")) }
    var swappinessValue by remember { mutableFloatStateOf((cached?.swappiness?.takeIf { it in 0..200 } ?: 100).toFloat()) }
    var memoryUsage by remember { mutableStateOf(readMemoryUsageSnapshot(context)) }
    var isDroppingCaches by remember { mutableStateOf(false) }
    var isTrimmingStorage by remember { mutableStateOf(false) }

    var fpsConfig by remember { mutableStateOf(FloatingFpsPrefs.load(context)) }
    var gameBarEnabled by remember { mutableStateOf(GameDeckPrefs.load(context).enabled) }
    val updateFpsConfig: (FloatingFpsConfig) -> Unit = { updated ->
        val wasEnabled = fpsConfig.enabled
        fpsConfig = updated
        FloatingFpsPrefs.save(context, updated)
        if (updated.enabled && !wasEnabled) {
            coroutineScope.launch {
                val granted = FloatingFpsService.ensureOverlayPermission(context)
                if (granted) {
                    FloatingFpsService.sync(context, updated)
                } else {
                    val reverted = updated.copy(enabled = false)
                    fpsConfig = reverted
                    FloatingFpsPrefs.save(context, reverted)
                }
            }
        } else {
            FloatingFpsService.sync(context, updated)
        }
    }

    LaunchedEffect(Unit) {
        if (fpsConfig.enabled) {
            val granted = FloatingFpsService.ensureOverlayPermission(context)
            if (granted) {
                FloatingFpsService.sync(context, fpsConfig)
            }
        }
    }

    var showRefreshRateDialog by rememberSaveable { mutableStateOf(false) }
    var showRenderDialog by rememberSaveable { mutableStateOf(false) }
    var showIoSchedulerDialog by rememberSaveable { mutableStateOf(false) }
    var showZramSizeDialog by rememberSaveable { mutableStateOf(false) }
    var showZramAlgoDialog by rememberSaveable { mutableStateOf(false) }

    var fallbackSubpage by rememberSaveable { mutableStateOf<TweaksSubpage?>(null) }

    LaunchedEffect(fallbackSubpage) {
        if (fallbackSubpage == null) {
            gameBarEnabled = GameDeckPrefs.load(context).enabled
            fpsConfig = FloatingFpsPrefs.load(context)
        }
    }

    val openSubpage: (TweaksSubpage) -> Unit = { target ->
        if (onOpenSubpage != null) {
            onOpenSubpage(target, liveRefreshRate)
        } else if (target == TweaksSubpage.FLOATING_HUD && onOpenFloatingHud != null) {
            onOpenFloatingHud()
        } else {
            fallbackSubpage = target
        }
    }

    val defaultDynamicLabel = stringResource(R.string.tweaks_rr_default_dynamic)
    val defaultRendererLabel = stringResource(R.string.tweaks_renderer_system_default)
    val applyFailedText = localizedLabel(
        "Gagal menerapkan perubahan",
        "Failed to apply change"
    )

    LaunchedEffect(Unit) {
        awaitPagerSettled(pagerState)
        val state = ConfigRepository.getTweaksState(forceRefresh = true)
        isGlobalLiteMode = state.isGlobalLiteMode
        isGlobalTextureEnabled = state.isGlobalTextureEnabled
        rrModes = state.rrModes
        currentRrId = state.currentRrId
        currentRendererId = normalizeRendererId(state.currentRendererId)
        currentIoScheduler = state.currentIoScheduler

        val sysInfo = withContext(Dispatchers.IO) {
            val ioScheds = DeviceUtil.getAvailableIoSchedulers()
            val totalRam = DeviceUtil.getTotalRamGb(context)
            val currentZram = DeviceUtil.getCurrentZramDisksizeGb()
            val currentSwap = DeviceUtil.getSwappiness()
            val activeAlgo = DeviceUtil.getActiveZramAlgorithm()
            val availableAlgos = DeviceUtil.getAvailableZramAlgorithms()
            val usage = readMemoryUsageSnapshot(context)
            TweaksZramSnapshot(
                ioSchedulers = ioScheds,
                physicalRamGb = totalRam,
                zramSizeGb = if (state.zramSizeGb > 0) state.zramSizeGb else currentZram,
                algorithm = if (state.zramAlgorithm.isNotBlank()) state.zramAlgorithm else activeAlgo,
                algorithms = availableAlgos,
                swappiness = if (state.swappiness in 0..200) state.swappiness else currentSwap,
                usage = usage
            )
        }
        availableIoSchedulers = sysInfo.ioSchedulers
        physicalRamGb = sysInfo.physicalRamGb
        val dynMax = (sysInfo.physicalRamGb * 1.5).roundToInt().coerceAtLeast(4)
        zramSizeGb = sysInfo.zramSizeGb.coerceIn(1, dynMax)
        selectedZramAlgo = sysInfo.algorithm
        if (sysInfo.algorithms.isNotEmpty()) {
            availableZramAlgos = sysInfo.algorithms
        }
        swappinessValue = sysInfo.swappiness.coerceIn(0, 200).toFloat()
        memoryUsage = sysInfo.usage
    }

    LaunchedEffect(Unit) {
        while (isActive) {
            delay(3000L)
            if (pagerState?.isScrollInProgress != true) {
                memoryUsage = withContext(Dispatchers.IO) {
                    readMemoryUsageSnapshot(context)
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        while (isActive) {
            if (pagerState?.isScrollInProgress != true) {
                val hz = currentDisplayHz(context, windowManager)
                if (hz != null && hz > 0) {
                    liveRefreshRate = hz
                }
            }
            delay(1200L)
        }
    }

    val rrModeSubtitle = remember(liveRefreshRate, currentRrId, rrModes, defaultDynamicLabel) {
        val targetMode = rrModes.find { it.id == currentRrId }
        when {
            targetMode != null && targetMode.hz != liveRefreshRate ->
                localizedLabel("Target ${targetMode.hz} Hz", "Target ${targetMode.hz} Hz")
            currentRrId == null ->
                defaultDynamicLabel
            else ->
                localizedLabel(
                    "Terkunci ${targetMode?.hz ?: liveRefreshRate} Hz",
                    "Locked ${targetMode?.hz ?: liveRefreshRate} Hz"
                )
        }
    }

    val currentRendererShortText = remember(currentRendererId, defaultRendererLabel) {
        getRendererShortLabel(currentRendererId, defaultRendererLabel)
    }

    val effectiveRendererText = if (isGlobalTextureEnabled) {
        stringResource(R.string.tweaks_renderer_locked_note)
    } else {
        currentRendererShortText
    }

    val rendererOptions = remember(defaultRendererLabel) {
        RENDERER_OPTIONS.map {
            TweakDialogOption(it.id, getRendererDisplayLabel(it.id, defaultRendererLabel))
        }
    }

    val ioSchedulerOptions = remember(availableIoSchedulers, currentIoScheduler) {
        (availableIoSchedulers + currentIoScheduler)
            .filter { it.isNotBlank() }
            .distinct()
    }

    val maxZramLimit = remember(physicalRamGb) {
        (physicalRamGb * 1.5).roundToInt().coerceAtLeast(4)
    }
    val defaultZramGb = remember(physicalRamGb, maxZramLimit) {
        physicalRamGb.coerceIn(1, maxZramLimit)
    }
    val zramSizeOptions = remember(maxZramLimit) {
        (1..maxZramLimit).map { gb -> TweakDialogOption(gb, "$gb GB") }
    }
    val zramAlgoOptions = remember(availableZramAlgos, selectedZramAlgo) {
        (availableZramAlgos + selectedZramAlgo)
            .filter { it.isNotBlank() }
            .distinct()
            .map { TweakDialogOption(it, it) }
    }

    RootAppDialog(key = "tweaks_option_dialogs") {
        TweakMorphOptionDialog(
            visible = showRefreshRateDialog,
            sharedKey = "tweaks_shared_rr",
            onDismiss = { showRefreshRateDialog = false },
            title = stringResource(R.string.tweaks_dialog_select_rr),
            options = rrModes.map { TweakDialogOption(it.id, "${it.hz} Hz") },
            isSelected = { it == currentRrId },
            onSelect = { id ->
                val previous = currentRrId
                currentRrId = id
                showRefreshRateDialog = false
                coroutineScope.launch {
                    applyTweakChange(
                        snackbarHostState = snackbarHostState,
                        errorMessage = applyFailedText,
                        revert = { currentRrId = previous }
                    ) { ConfigRepository.setRefreshRate(id) }
                }
            }
        )

        TweakMorphOptionDialog(
            visible = showRenderDialog,
            sharedKey = "tweaks_shared_renderer",
            onDismiss = { showRenderDialog = false },
            title = stringResource(R.string.tweaks_dialog_select_renderer),
            options = rendererOptions,
            isSelected = { it.equals(normalizeRendererId(currentRendererId), ignoreCase = true) },
            onSelect = { rawId ->
                val previous = currentRendererId
                currentRendererId = rawId
                showRenderDialog = false
                coroutineScope.launch {
                    applyTweakChange(
                        snackbarHostState = snackbarHostState,
                        errorMessage = applyFailedText,
                        revert = { currentRendererId = previous }
                    ) { ConfigRepository.setRenderer(rawId) }
                }
            }
        )

        TweakMorphOptionDialog(
            visible = showIoSchedulerDialog,
            sharedKey = "tweaks_shared_io",
            onDismiss = { showIoSchedulerDialog = false },
            title = stringResource(R.string.dialog_select_io_scheduler),
            options = ioSchedulerOptions.map { TweakDialogOption(it, it) },
            isSelected = { it.equals(currentIoScheduler, ignoreCase = true) },
            onSelect = { scheduler ->
                val previous = currentIoScheduler
                currentIoScheduler = scheduler
                showIoSchedulerDialog = false
                coroutineScope.launch {
                    applyTweakChange(
                        snackbarHostState = snackbarHostState,
                        errorMessage = applyFailedText,
                        revert = { currentIoScheduler = previous }
                    ) { ConfigRepository.setIoScheduler(scheduler) }
                }
            }
        )

        TweakMorphOptionDialog(
            visible = showZramSizeDialog,
            sharedKey = "tweaks_shared_zram_size",
            onDismiss = { showZramSizeDialog = false },
            title = stringResource(R.string.memory_zram_size),
            options = zramSizeOptions,
            isSelected = { it == zramSizeGb },
            onSelect = { sizeGb ->
                val previous = zramSizeGb
                zramSizeGb = sizeGb
                showZramSizeDialog = false
                coroutineScope.launch {
                    applyTweakChange(
                        snackbarHostState = snackbarHostState,
                        errorMessage = applyFailedText,
                        revert = { zramSizeGb = previous }
                    ) { ConfigRepository.setZramConfig(sizeGb = sizeGb) }
                    memoryUsage = withContext(Dispatchers.IO) { readMemoryUsageSnapshot(context) }
                }
            }
        )

        TweakMorphOptionDialog(
            visible = showZramAlgoDialog,
            sharedKey = "tweaks_shared_zram_algo",
            onDismiss = { showZramAlgoDialog = false },
            title = stringResource(R.string.dialog_select_compression),
            options = zramAlgoOptions,
            isSelected = { it.equals(selectedZramAlgo, ignoreCase = true) },
            onSelect = { algo ->
                val previous = selectedZramAlgo
                selectedZramAlgo = algo
                showZramAlgoDialog = false
                coroutineScope.launch {
                    applyTweakChange(
                        snackbarHostState = snackbarHostState,
                        errorMessage = applyFailedText,
                        revert = { selectedZramAlgo = previous }
                    ) { ConfigRepository.setZramConfig(algorithm = algo) }
                }
            }
        )
    }

    val scheme = MaterialTheme.colorScheme
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val hazeState = remember { HazeState() }
    val isFloating = LocalFloatingNavBar.current
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomPadding = if (isFloating) 112.dp + navInset else 28.dp + navInset

    val tweaksMainContent: @Composable () -> Unit = {
        Scaffold(
            modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
            contentWindowInsets = WindowInsets(0.dp),
            topBar = {
                TweaksFlexibleTopBar(
                    title = stringResource(R.string.tweaks_title),
                    scrollBehavior = scrollBehavior,
                    hazeState = hazeState,
                    onBackClick = onBackClick
                )
            },
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(bottom = if (isFloating) 92.dp else 12.dp)
                ) { data ->
                    Snackbar(
                        snackbarData = data,
                        shape = RoundedCornerShape(18.dp),
                        contentColor = scheme.onErrorContainer
                    )
                }
            }
        ) { innerPadding ->
            val outerRadius = LocalCornerRadius.current
            val innerRadius = if (outerRadius <= 4.dp) outerRadius else 4.dp

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(state = hazeState),
                contentPadding = PaddingValues(
                    top = innerPadding.calculateTopPadding() + 6.dp,
                    bottom = bottomPadding,
                    start = 16.dp,
                    end = 16.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "performance_display_group") {
                    val telemetrySubtitle = if (fpsConfig.enabled) {
                        val count = fpsConfig.activeModuleCount.coerceAtLeast(1)
                        localizedLabel("Aktif · $count metrik", "Active · $count metrics")
                    } else {
                        localizedLabel("Metrik real-time", "Real-time metrics")
                    }

                    val gameBarSubtitle = if (gameBarEnabled) {
                        localizedLabel("Aktif · DockRail", "Active · DockRail")
                    } else {
                        localizedLabel("Panel game cepat", "Quick game dock")
                    }

                    ConnectedSectionGroup(
                        title = localizedLabel("Performa & Tampilan", "Performance & Display")
                    ) {
                        LiteModeMasterCapsule(
                            title = stringResource(R.string.tweaks_lite_mode),
                            subtitle = if (isGlobalLiteMode) {
                                localizedLabel("Aktif · Batas daya CPU", "Active · CPU power limit")
                            } else {
                                localizedLabel("Hemat daya CPU", "CPU power limit")
                            },
                            shape = connectedContainerShape(index = 0, count = 5),
                            checked = isGlobalLiteMode,
                            onCheckedChange = { newState ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val previous = isGlobalLiteMode
                                isGlobalLiteMode = newState
                                coroutineScope.launch {
                                    applyTweakChange(
                                        snackbarHostState = snackbarHostState,
                                        errorMessage = applyFailedText,
                                        revert = { isGlobalLiteMode = previous }
                                    ) { ConfigRepository.setGlobalLiteMode(newState) }
                                }
                            }
                        )

                        val rrShape = connectedContainerShape(index = 1, count = 5)
                        Box(modifier = Modifier.fillMaxWidth()) {
                            SharedBoundsAnchor(
                                visible = !showRefreshRateDialog,
                                sharedKey = "tweaks_shared_rr",
                                shape = rrShape,
                                modifier = Modifier.matchParentSize()
                            )
                            RefreshRateHeroStrip(
                                label = stringResource(R.string.tweaks_refresh_rate),
                                hzValue = "$liveRefreshRate Hz",
                                statusText = rrModeSubtitle,
                                shape = rrShape,
                                onClick = { showRefreshRateDialog = true }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            SlimOverlayConnectedButton(
                                modifier = Modifier
                                    .weight(1f)
                                    .then(
                                        if (onRegisterSubpageBounds != null) {
                                            Modifier.trackSubpageBounds(TweaksSubpage.FLOATING_HUD, onRegisterSubpageBounds)
                                        } else {
                                            Modifier
                                        }
                                    ),
                                shape = RoundedCornerShape(innerRadius),
                                icon = Icons.Rounded.Speed,
                                title = "Floating HUD",
                                subtitle = telemetrySubtitle,
                                active = fpsConfig.enabled,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    openSubpage(TweaksSubpage.FLOATING_HUD)
                                }
                            )

                            SlimOverlayConnectedButton(
                                modifier = Modifier
                                    .weight(1f)
                                    .then(
                                        if (onRegisterSubpageBounds != null) {
                                            Modifier.trackSubpageBounds(TweaksSubpage.GAME_BAR, onRegisterSubpageBounds)
                                        } else {
                                            Modifier
                                        }
                                    ),
                                shape = RoundedCornerShape(innerRadius),
                                icon = Icons.Rounded.SportsEsports,
                                title = "Game Bar",
                                subtitle = gameBarSubtitle,
                                active = gameBarEnabled,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    openSubpage(TweaksSubpage.GAME_BAR)
                                }
                            )
                        }

                        val rendererShape = connectedContainerShape(index = 3, count = 5)
                        Box(modifier = Modifier.fillMaxWidth()) {
                            SharedBoundsAnchor(
                                visible = !showRenderDialog,
                                sharedKey = "tweaks_shared_renderer",
                                shape = rendererShape,
                                modifier = Modifier.matchParentSize()
                            )
                            ConnectedTweakActionRow(
                                index = 3,
                                count = 5,
                                icon = if (isGlobalTextureEnabled) Icons.Rounded.Lock else Icons.Rounded.DeveloperBoard,
                                title = stringResource(R.string.tweaks_renderer),
                                subtitle = effectiveRendererText,
                                enabled = !isGlobalTextureEnabled,
                                highlightSubtitle = !isGlobalTextureEnabled &&
                                    normalizeRendererId(currentRendererId) != "default",
                                onClick = { showRenderDialog = true }
                            )
                        }

                        val ioShape = connectedContainerShape(index = 4, count = 5)
                        Box(modifier = Modifier.fillMaxWidth()) {
                            SharedBoundsAnchor(
                                visible = !showIoSchedulerDialog,
                                sharedKey = "tweaks_shared_io",
                                shape = ioShape,
                                modifier = Modifier.matchParentSize()
                            )
                            ConnectedTweakActionRow(
                                index = 4,
                                count = 5,
                                icon = Icons.Rounded.Storage,
                                title = stringResource(R.string.tweak_io_scheduler),
                                subtitle = currentIoScheduler,
                                highlightSubtitle = true,
                                onClick = { showIoSchedulerDialog = true }
                            )
                        }
                    }
                }

                item(key = "memory_zram_group") {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        TweaksSectionHeader(title = localizedLabel("Memori & zRAM", "Memory & zRAM"))
                        MemoryUsageOverviewCard(usage = memoryUsage)
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            val zramSizeShape = connectedContainerShape(index = 0, count = 5)
                            Box(modifier = Modifier.fillMaxWidth()) {
                                SharedBoundsAnchor(
                                    visible = !showZramSizeDialog,
                                    sharedKey = "tweaks_shared_zram_size",
                                    shape = zramSizeShape,
                                    modifier = Modifier.matchParentSize()
                                )
                                ConnectedTweakActionRow(
                                    index = 0,
                                    count = 5,
                                    icon = Icons.Rounded.DataSaverOn,
                                    title = stringResource(R.string.memory_zram_size),
                                    subtitle = "$zramSizeGb GB",
                                    highlightSubtitle = true,
                                    onClick = { showZramSizeDialog = true }
                                )
                            }

                            val zramAlgoShape = connectedContainerShape(index = 1, count = 5)
                            Box(modifier = Modifier.fillMaxWidth()) {
                                SharedBoundsAnchor(
                                    visible = !showZramAlgoDialog,
                                    sharedKey = "tweaks_shared_zram_algo",
                                    shape = zramAlgoShape,
                                    modifier = Modifier.matchParentSize()
                                )
                                ConnectedTweakActionRow(
                                    index = 1,
                                    count = 5,
                                    icon = Icons.Rounded.Layers,
                                    title = stringResource(R.string.memory_zram_compression),
                                    subtitle = selectedZramAlgo,
                                    highlightSubtitle = true,
                                    onClick = { showZramAlgoDialog = true }
                                )
                            }

                            ZramSwappinessSliderRow(
                                shape = connectedContainerShape(index = 2, count = 5),
                                value = swappinessValue,
                                onValueChange = { swappinessValue = it },
                                onValueChangeFinished = {
                                    val snapped = ((swappinessValue / 10f).roundToInt() * 10).coerceIn(0, 200)
                                    val previous = swappinessValue
                                    swappinessValue = snapped.toFloat()
                                    coroutineScope.launch {
                                        applyTweakChange(
                                            snackbarHostState = snackbarHostState,
                                            errorMessage = applyFailedText,
                                            revert = { swappinessValue = previous }
                                        ) { ConfigRepository.setZramConfig(swappiness = snapped) }
                                    }
                                }
                            )

                            ConnectedTweakActionRow(
                                index = 3,
                                count = 5,
                                icon = Icons.Rounded.RestartAlt,
                                title = localizedLabel("Default Bawaan", "OEM Default"),
                                subtitle = "$defaultZramGb GB · Swappiness 100",
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    val prevSize = zramSizeGb
                                    val prevSwap = swappinessValue
                                    zramSizeGb = defaultZramGb
                                    swappinessValue = 100f
                                    coroutineScope.launch {
                                        applyTweakChange(
                                            snackbarHostState = snackbarHostState,
                                            errorMessage = applyFailedText,
                                            revert = {
                                                zramSizeGb = prevSize
                                                swappinessValue = prevSwap
                                            }
                                        ) {
                                            ConfigRepository.setZramConfig(
                                                sizeGb = defaultZramGb,
                                                swappiness = 100
                                            )
                                        }
                                        memoryUsage = withContext(Dispatchers.IO) {
                                            readMemoryUsageSnapshot(context)
                                        }
                                    }
                                }
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                SlimMaintenanceButton(
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(
                                        topStart = innerRadius,
                                        topEnd = innerRadius,
                                        bottomStart = outerRadius,
                                        bottomEnd = innerRadius
                                    ),
                                    icon = Icons.Rounded.CleaningServices,
                                    title = stringResource(R.string.memory_action_drop_caches),
                                    subtitle = if (isDroppingCaches) {
                                        localizedLabel("Membersihkan...", "Cleaning...")
                                    } else {
                                        localizedLabel("Kosongkan cache RAM", "Clear RAM cache")
                                    },
                                    enabled = !isDroppingCaches,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        isDroppingCaches = true
                                        coroutineScope.launch {
                                            withContext(Dispatchers.IO) {
                                                runCatching {
                                                    Runtime.getRuntime()
                                                        .exec(arrayOf("su", "-c", "echo 3 > /proc/sys/vm/drop_caches"))
                                                        .waitFor()
                                                }
                                            }
                                            memoryUsage = withContext(Dispatchers.IO) {
                                                readMemoryUsageSnapshot(context)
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

                                SlimMaintenanceButton(
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(
                                        topStart = innerRadius,
                                        topEnd = innerRadius,
                                        bottomStart = innerRadius,
                                        bottomEnd = outerRadius
                                    ),
                                    icon = Icons.Rounded.Storage,
                                    title = stringResource(R.string.memory_action_fstrim),
                                    subtitle = if (isTrimmingStorage) {
                                        localizedLabel("Menjalankan...", "Trimming...")
                                    } else {
                                        localizedLabel("Optimasi blok /data", "Trim /data blocks")
                                    },
                                    enabled = !isTrimmingStorage,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        isTrimmingStorage = true
                                        coroutineScope.launch {
                                            withContext(Dispatchers.IO) {
                                                runCatching {
                                                    Runtime.getRuntime()
                                                        .exec(arrayOf("su", "-c", "fstrim -v /data"))
                                                        .waitFor()
                                                }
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
                }

                item(key = "system_modules_group") {
                    ConnectedSectionGroup(
                        title = localizedLabel("Sistem", "System")
                    ) {
                        ConnectedTweakActionRow(
                            modifier = if (onRegisterSubpageBounds != null) {
                                Modifier.trackSubpageBounds(TweaksSubpage.HARDWARE, onRegisterSubpageBounds)
                            } else {
                                Modifier
                            },
                            index = 0,
                            count = 3,
                            icon = Icons.Rounded.DeveloperBoard,
                            title = stringResource(R.string.hardware_diag_title),
                            subtitle = stringResource(R.string.hardware_diag_desc),
                            onClick = { openSubpage(TweaksSubpage.HARDWARE) }
                        )

                        ConnectedTweakActionRow(
                            modifier = if (onRegisterSubpageBounds != null) {
                                Modifier.trackSubpageBounds(TweaksSubpage.BATTERY, onRegisterSubpageBounds)
                            } else {
                                Modifier
                            },
                            index = 1,
                            count = 3,
                            icon = Icons.Rounded.BatteryChargingFull,
                            title = localizedLabel("Baterai", "Battery"),
                            subtitle = localizedLabel(
                                "Batas pengisian otomatis & kontrol node",
                                "Auto charge limit & switch diagnostics"
                            ),
                            onClick = { openSubpage(TweaksSubpage.BATTERY) }
                        )

                        ConnectedTweakActionRow(
                            modifier = if (onRegisterSubpageBounds != null) {
                                Modifier.trackSubpageBounds(TweaksSubpage.UTILITY, onRegisterSubpageBounds)
                            } else {
                                Modifier
                            },
                            index = 2,
                            count = 3,
                            icon = Icons.Rounded.Widgets,
                            title = stringResource(R.string.utility_screen_title),
                            subtitle = stringResource(R.string.utility_screen_desc),
                            onClick = { openSubpage(TweaksSubpage.UTILITY) }
                        )
                    }
                }
            }
        }
    }

    if (onOpenSubpage != null) {
        tweaksMainContent()
    } else {
        BackHandler(enabled = fallbackSubpage != null) {
            fallbackSubpage = null
        }
        LuminaDrillTransition(
            targetState = fallbackSubpage,
            isForward = { _, target -> target != null },
            contentKey = { it?.key ?: "tweaks_root" }
        ) { targetSubpage ->
            when (targetSubpage) {
                null -> tweaksMainContent()
                TweaksSubpage.FLOATING_HUD -> TelemetryOverlayScreen(
                    config = fpsConfig,
                    targetHz = liveRefreshRate,
                    onConfigChange = updateFpsConfig,
                    onBack = { fallbackSubpage = null }
                )
                TweaksSubpage.GAME_BAR -> GameDeckSettingsScreen(
                    onBack = { fallbackSubpage = null }
                )
                TweaksSubpage.MEMORY_ZRAM -> MemoryZramScreen(
                    onBack = { fallbackSubpage = null }
                )
                TweaksSubpage.HARDWARE -> HardwareDiagnosticScreen(
                    onBack = { fallbackSubpage = null }
                )
                TweaksSubpage.BATTERY -> BatteryScreen(
                    onBack = { fallbackSubpage = null }
                )
                TweaksSubpage.UTILITY -> UtilityScreen(
                    onBack = { fallbackSubpage = null }
                )
            }
        }
    }
}

@Composable
private fun LiteModeMasterCapsule(
    title: String,
    subtitle: String,
    shape: Shape,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val hapticConfig = LocalHapticConfig.current
    val interactionSource = remember { MutableInteractionSource() }
    val containerColor by animateColorAsState(
        targetValue = if (checked) scheme.tertiaryContainer else scheme.surfaceContainerLow,
        animationSpec = tween(220),
        label = "liteModeCapsuleBg"
    )
    val iconTint by animateColorAsState(
        targetValue = if (checked) scheme.onTertiaryContainer else scheme.primary,
        animationSpec = tween(220),
        label = "liteModeCapsuleIcon"
    )
    val titleColor by animateColorAsState(
        targetValue = if (checked) scheme.onTertiaryContainer else scheme.onSurface,
        animationSpec = tween(220),
        label = "liteModeCapsuleTitle"
    )
    val subColor by animateColorAsState(
        targetValue = if (checked) scheme.onTertiaryContainer.copy(alpha = 0.80f) else scheme.onSurfaceVariant,
        animationSpec = tween(220),
        label = "liteModeCapsuleSub"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(pressScale(interactionSource, 0.975f))
            .clip(shape)
            .background(containerColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) {
                LuminaHapticEngine.perform(context, hapticConfig, LuminaHapticPulse.Tick)
                onCheckedChange(!checked)
            }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(iconTint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.BatterySaver,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(22.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = subColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Switch(
            checked = checked,
            onCheckedChange = { next ->
                LuminaHapticEngine.perform(context, hapticConfig, LuminaHapticPulse.Tick)
                onCheckedChange(next)
            },
            interactionSource = interactionSource,
            thumbContent = {
                if (checked) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = null,
                        modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                }
            },
            colors = SwitchDefaults.colors(
                checkedThumbColor = scheme.onTertiary,
                checkedIconColor = scheme.tertiary,
                checkedTrackColor = scheme.tertiary,
                uncheckedThumbColor = scheme.outline,
                uncheckedIconColor = scheme.surfaceContainerHighest,
                uncheckedTrackColor = scheme.surfaceContainerHighest
            )
        )
    }
}

@Composable
private fun RefreshRateHeroStrip(
    label: String,
    hzValue: String,
    statusText: String,
    shape: Shape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        interactionSource = interactionSource,
        shape = shape,
        color = scheme.secondaryContainer,
        contentColor = scheme.onSecondaryContainer,
        modifier = modifier
            .fillMaxWidth()
            .then(pressScale(interactionSource, 0.975f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(scheme.onSecondaryContainer.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = scheme.onSecondaryContainer,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = scheme.onSecondaryContainer.copy(alpha = 0.80f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                OdometerNumber(
                    value = hzValue,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 26.sp,
                        lineHeight = 30.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-0.8).sp
                    ),
                    color = scheme.onSecondaryContainer
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = scheme.onSecondaryContainer.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        color = scheme.onSecondaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(scheme.onSecondaryContainer.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = scheme.onSecondaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SlimOverlayConnectedButton(
    shape: Shape,
    icon: ImageVector,
    title: String,
    subtitle: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val bgColor by animateColorAsState(
        targetValue = if (active) scheme.primaryContainer else scheme.surfaceContainerLow,
        animationSpec = tween(220),
        label = "slimOverlayBg"
    )
    val iconColor by animateColorAsState(
        targetValue = if (active) scheme.onPrimaryContainer else scheme.primary,
        animationSpec = tween(220),
        label = "slimOverlayIcon"
    )
    val titleColor by animateColorAsState(
        targetValue = if (active) scheme.onPrimaryContainer else scheme.onSurface,
        animationSpec = tween(220),
        label = "slimOverlayTitle"
    )
    val subtitleColor by animateColorAsState(
        targetValue = if (active) scheme.onPrimaryContainer.copy(alpha = 0.80f) else scheme.onSurfaceVariant,
        animationSpec = tween(220),
        label = "slimOverlaySub"
    )

    Row(
        modifier = modifier
            .height(64.dp)
            .then(pressScale(interactionSource, 0.965f))
            .clip(shape)
            .background(bgColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(iconColor.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(22.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (active) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(iconColor)
                    )
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = subtitleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TweaksFlexibleTopBar(
    title: String,
    scrollBehavior: TopAppBarScrollBehavior,
    hazeState: HazeState,
    onBackClick: (() -> Unit)? = null
) {
    val fadeSurface = MaterialTheme.colorScheme.background
    Box(
        modifier = Modifier.luminaHazeHeader(
            hazeState = hazeState,
            surfaceColor = fadeSurface,
            overlappedFraction = scrollBehavior.state.overlappedFraction
        )
    ) {
        LargeFlexibleTopAppBar(
            title = {
                Text(
                    text = title,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            navigationIcon = {
                if (onBackClick != null) {
                    LuminaBackButton(onBack = onBackClick)
                }
            },
            actions = {
                Spacer(modifier = Modifier.size(48.dp))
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

@Composable
private fun TweaksSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(
            start = 12.dp,
            end = 12.dp,
            top = 10.dp,
            bottom = 6.dp
        )
    )
}

@Composable
private fun TweakSquircleIcon(
    icon: ImageVector,
    enabled: Boolean = true
) {
    val contentColor = if (enabled) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
    }

    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun ExpressiveTweakTile(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    label: String,
    value: String,
    highlight: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.98f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "tweakTileScale"
    )

    val iconBoxBgColor by animateColorAsState(
        targetValue = if (highlight && enabled) {
            colorScheme.primaryContainer
        } else {
            colorScheme.surfaceVariant.copy(alpha = 0.5f)
        },
        animationSpec = tween(350),
        label = "tileIconBoxBg"
    )

    val iconColor by animateColorAsState(
        targetValue = if (highlight && enabled) {
            colorScheme.onPrimaryContainer
        } else {
            colorScheme.onSurfaceVariant
        },
        animationSpec = tween(350),
        label = "tileIconColor"
    )

    Surface(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(26.dp),
        color = colorScheme.surfaceContainerLow,
        modifier = modifier
            .alpha(if (enabled) 1f else 0.55f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    ) {
        Column(
            modifier = Modifier.padding(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(82.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(iconBoxBgColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(36.dp)
                )

                Icon(
                    imageVector = if (enabled) Icons.Rounded.ChevronRight else Icons.Rounded.Lock,
                    contentDescription = null,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(if (enabled) 20.dp else 17.dp),
                    tint = iconColor.copy(alpha = 0.6f)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                modifier = Modifier.padding(horizontal = 4.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun <T> TweakMorphOptionDialog(
    visible: Boolean,
    sharedKey: String,
    onDismiss: () -> Unit,
    title: String,
    options: List<TweakDialogOption<T>>,
    isSelected: (T) -> Boolean,
    onSelect: (T) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val hapticConfig = LocalHapticConfig.current
    val scheme = MaterialTheme.colorScheme
    val blurSettings = LocalGlassBlurSettings.current
    val appHazeState = LocalAppHazeState.current
    val sharedScope = LocalAppSharedTransitionScope.current
    val useSharedBounds = sharedScope != null
    val useGlass = blurSettings.enabled && appHazeState != null
    val cardShape = RoundedCornerShape(28.dp)

    BackHandler(enabled = visible, onBack = onDismiss)

    val scrimOverlayModifier = if (useSharedBounds) {
        with(sharedScope) {
            Modifier.renderInSharedTransitionScopeOverlay(
                renderInOverlay = { isTransitionActive },
                zIndexInOverlay = 1f
            )
        }
    } else {
        Modifier
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            modifier = scrimOverlayModifier,
            enter = fadeIn(animationSpec = tween(260, easing = FastOutSlowInEasing)),
            exit = fadeOut(animationSpec = tween(240, easing = FastOutSlowInEasing))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scheme.scrim.copy(alpha = 0.44f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(2f)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = if (useSharedBounds) {
                    EnterTransition.None
                } else {
                    fadeIn(animationSpec = tween(200)) + scaleIn(
                        initialScale = 0.90f,
                        animationSpec = tween(240, easing = FastOutSlowInEasing)
                    )
                },
                exit = if (useSharedBounds) {
                    ExitTransition.None
                } else {
                    fadeOut(animationSpec = tween(160)) + scaleOut(
                        targetScale = 0.90f,
                        animationSpec = tween(180, easing = FastOutSlowInEasing)
                    )
                }
            ) {
                val sharedCardModifier = if (useSharedBounds) {
                    with(sharedScope) {
                        Modifier.sharedBounds(
                            sharedContentState = rememberSharedContentState(key = sharedKey),
                            animatedVisibilityScope = this@AnimatedVisibility,
                            boundsTransform = luminaDialogBoundsTransform(expanding = visible),
                            enter = fadeIn(
                                animationSpec = tween(
                                    durationMillis = 120,
                                    easing = FastOutSlowInEasing
                                )
                            ),
                            exit = fadeOut(
                                animationSpec = tween(
                                    durationMillis = 135,
                                    delayMillis = 95,
                                    easing = FastOutSlowInEasing
                                )
                            ),
                            zIndexInOverlay = 2f,
                            clipInOverlayDuringTransition = OverlayClip(cardShape)
                        )
                    }
                } else {
                    Modifier
                }

                Box(
                    modifier = Modifier
                        .then(sharedCardModifier)
                        .widthIn(min = 280.dp, max = 352.dp)
                        .clip(cardShape)
                        .luminaGlassSurface(
                            hazeState = appHazeState,
                            baseColor = scheme.surfaceContainerHigh,
                            blurSettings = blurSettings
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (useSharedBounds) {
                                    Modifier.animateEnterExit(
                                        enter = fadeIn(
                                            animationSpec = tween(
                                                durationMillis = 200,
                                                delayMillis = 80,
                                                easing = FastOutSlowInEasing
                                            )
                                        ),
                                        exit = fadeOut(
                                            animationSpec = tween(
                                                durationMillis = 90,
                                                easing = FastOutSlowInEasing
                                            )
                                        )
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLargeEmphasized,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        if (options.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = localizedLabel(
                                        "Belum ada opsi tersedia",
                                        "No options available yet"
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = scheme.onSurfaceVariant
                                )
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 360.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                options.forEachIndexed { index, option ->
                                    val selected = isSelected(option.value)
                                    val rowShape = connectedContainerShape(
                                        index = index,
                                        count = options.size,
                                        outerRadius = 20.dp,
                                        innerRadius = 4.dp
                                    )
                                    val targetRowFill = when {
                                        selected && useGlass -> scheme.secondaryContainer.copy(alpha = 0.86f)
                                        selected -> scheme.secondaryContainer
                                        useGlass -> scheme.surfaceContainerLow.copy(alpha = 0.52f)
                                        else -> scheme.surfaceContainerLow
                                    }
                                    val fillColor by animateColorAsState(
                                        targetValue = targetRowFill,
                                        animationSpec = tween(200),
                                        label = "morphOptionFill"
                                    )
                                    val textColor by animateColorAsState(
                                        targetValue = if (selected) scheme.onSecondaryContainer else scheme.onSurface,
                                        animationSpec = tween(200),
                                        label = "morphOptionText"
                                    )

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(rowShape)
                                            .background(fillColor, rowShape)
                                            .clickable {
                                                LuminaHapticEngine.perform(context, hapticConfig, LuminaHapticPulse.Click)
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onSelect(option.value)
                                            }
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = option.label,
                                            style = MaterialTheme.typography.bodyLarge.copy(
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                            ),
                                            color = textColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        DialogRadioRing(selected = selected)
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = onDismiss) {
                                Text(
                                    text = localizedLabel("Tutup", "Close"),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DialogRadioRing(selected: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val ringColor by animateColorAsState(
        targetValue = if (selected) scheme.primary else scheme.onSurfaceVariant,
        animationSpec = tween(200),
        label = "dialogRadioRingColor"
    )
    val dotScale by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "dialogRadioRingDot"
    )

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
            if (dotScale > 0f) {
                drawCircle(
                    color = scheme.primary,
                    radius = (size.width / 2f) * 0.3f * dotScale
                )
            }
        }
    }
}

@Composable
internal fun connectedContainerShape(
    index: Int,
    count: Int,
    outerRadius: Dp = LocalCornerRadius.current,
    innerRadius: Dp = if (outerRadius <= 4.dp) outerRadius else 4.dp
): Shape {
    return when {
        count <= 1 -> RoundedCornerShape(outerRadius)
        index <= 0 -> RoundedCornerShape(
            topStart = outerRadius,
            topEnd = outerRadius,
            bottomStart = innerRadius,
            bottomEnd = innerRadius
        )
        index >= count - 1 -> RoundedCornerShape(
            topStart = innerRadius,
            topEnd = innerRadius,
            bottomStart = outerRadius,
            bottomEnd = outerRadius
        )
        else -> RoundedCornerShape(innerRadius)
    }
}

@Composable
internal fun ConnectedSectionGroup(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = modifier.fillMaxWidth()) {
        TweaksSectionHeader(title = title)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            content = content
        )
    }
}

@Composable
internal fun ConnectedTweakSwitchRow(
    index: Int,
    count: Int,
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val shape = connectedContainerShape(index = index, count = count)
    val context = LocalContext.current
    val hapticConfig = LocalHapticConfig.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressScaleModifier = pressScale(interactionSource, 0.975f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(pressScaleModifier)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) {
                LuminaHapticEngine.perform(context, hapticConfig, LuminaHapticPulse.Tick)
                onCheckedChange(!checked)
            }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.padding(end = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            TweakSquircleIcon(icon = icon)
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Box(
            modifier = Modifier.padding(start = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                interactionSource = interactionSource,
                thumbContent = {
                    if (checked) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(SwitchDefaults.IconSize)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier.size(SwitchDefaults.IconSize)
                        )
                    }
                }
            )
        }
    }
}

@Composable
internal fun ConnectedTweakActionRow(
    index: Int,
    count: Int,
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    highlightSubtitle: Boolean = false
) {
    val haptic = LocalHapticFeedback.current
    val shape = connectedContainerShape(index = index, count = count)
    val interactionSource = remember { MutableInteractionSource() }
    val pressScaleModifier = pressScale(interactionSource, 0.975f, enabled)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(pressScaleModifier)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .alpha(if (enabled) 1f else 0.55f)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.padding(end = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            TweakSquircleIcon(icon = icon, enabled = enabled)
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (highlightSubtitle) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
        Box(
            modifier = Modifier.padding(start = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (enabled) Icons.Rounded.ChevronRight else Icons.Rounded.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun NestedTweakCardGroup(
    headerIcon: ImageVector,
    headerTitle: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    ConnectedSectionGroup(
        title = headerTitle,
        modifier = modifier,
        content = content
    )
}

@Composable
internal fun NestedTweakSwitchItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    ConnectedTweakSwitchRow(
        index = 0,
        count = 1,
        icon = icon,
        title = title,
        subtitle = subtitle,
        checked = checked,
        onCheckedChange = onCheckedChange
    )
}

@Composable
internal fun NestedTweakActionItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    enabled: Boolean = true
) {
    ConnectedTweakActionRow(
        index = 0,
        count = 1,
        icon = icon,
        title = title,
        subtitle = subtitle,
        onClick = onClick,
        enabled = enabled
    )
}

@Composable
internal fun NestedTweakCompactCard(
    icon: ImageVector,
    title: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    ExpressiveTweakTile(
        modifier = modifier,
        icon = icon,
        label = title,
        value = value,
        highlight = enabled,
        enabled = enabled,
        onClick = onClick
    )
}

private data class MemoryUsageSnapshot(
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

private data class TweaksZramSnapshot(
    val ioSchedulers: List<String>,
    val physicalRamGb: Int,
    val zramSizeGb: Int,
    val algorithm: String,
    val algorithms: List<String>,
    val swappiness: Int,
    val usage: MemoryUsageSnapshot
)

private fun readMemoryUsageSnapshot(context: Context): MemoryUsageSnapshot {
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

    return MemoryUsageSnapshot(
        ramTotalMb = ramTotalMb,
        ramUsedMb = ramUsedMb,
        zramTotalMb = zramTotalMb,
        zramUsedMb = zramUsedMb
    )
}

@Composable
private fun MemoryUsageOverviewCard(
    usage: MemoryUsageSnapshot,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LocalCornerRadius.current))
            .background(scheme.surfaceContainerLow)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MemoryUsageRingItem(
            label = "RAM",
            percent = usage.ramPercent,
            totalMb = usage.ramTotalMb,
            usedMb = usage.ramUsedMb,
            accentColor = scheme.primary,
            modifier = Modifier.weight(1f)
        )
        MemoryUsageRingItem(
            label = "zRAM",
            percent = usage.zramPercent,
            totalMb = usage.zramTotalMb,
            usedMb = usage.zramUsedMb,
            accentColor = scheme.primary,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun MemoryUsageRingItem(
    label: String,
    percent: Int,
    totalMb: Long,
    usedMb: Long,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val animatedSweep by animateFloatAsState(
        targetValue = (percent.coerceIn(0, 100) / 100f) * 360f,
        animationSpec = spring(stiffness = 280f),
        label = "memRingSweep"
    )

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier.size(54.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokePx = 5.5.dp.toPx()
                    val inset = strokePx / 2f
                    val arcSize = Size(size.width - strokePx, size.height - strokePx)
                    drawArc(
                        color = accentColor.copy(alpha = 0.18f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                    if (animatedSweep > 0.5f) {
                        drawArc(
                            color = accentColor,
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
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = scheme.onSurface,
                    maxLines = 1
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.onSurface,
                maxLines = 1
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = "Total",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = accentColor,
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
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = localizedLabel("Terpakai", "Used"),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = accentColor,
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
private fun ZramSwappinessSliderRow(
    shape: Shape,
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val sliderHaptics = rememberSliderHaptics()
    val displayed = ((value / 10f).roundToInt() * 10).coerceIn(0, 200)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceContainerLow)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TweakSquircleIcon(icon = Icons.Rounded.Tune)
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = stringResource(R.string.memory_swappiness_title),
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurface,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "$displayed",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = scheme.primary
            )
        }

        Slider(
            value = value.coerceIn(0f, 200f),
            onValueChange = { raw ->
                sliderHaptics(raw, 0f..200f, 19)
                onValueChange(raw)
            },
            onValueChangeFinished = onValueChangeFinished,
            valueRange = 0f..200f,
            steps = 19,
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
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant
            )
            Text(
                text = "200",
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SlimMaintenanceButton(
    shape: Shape,
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier = modifier
            .height(64.dp)
            .then(pressScale(interactionSource, 0.965f, enabled))
            .clip(shape)
            .background(scheme.surfaceContainerLow)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick
            )
            .alpha(if (enabled) 1f else 0.55f)
            .padding(horizontal = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        TweakSquircleIcon(icon = icon, enabled = enabled)

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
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

@file:OptIn(
    androidx.compose.animation.ExperimentalSharedTransitionApi::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalMaterial3Api::class
)

package com.luminatweaks.ui.screen

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import android.view.WindowManager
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
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DataSaverOn
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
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
import java.util.concurrent.TimeUnit
import kotlin.math.abs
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
    BENCHMARK("tweaks_benchmark"),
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
private fun currentDisplayHz(context: Context): Int? {
    val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
    val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
        ?: if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { context.display }.getOrNull()
        } else {
            (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)?.defaultDisplay
        }
    val hz = display?.refreshRate ?: return null
    return if (hz > 0f) hz.roundToInt() else null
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
    var balanceCpuFreqLimit by remember { mutableIntStateOf(cached?.balanceCpuFreqLimit ?: 100) }
    var cpuFreqSliderValue by remember { mutableFloatStateOf((cached?.balanceCpuFreqLimit ?: 100).toFloat()) }
    var cpuFreqExpanded by rememberSaveable { mutableStateOf(false) }
    var isGlobalTextureEnabled by remember { mutableStateOf(cached?.isGlobalTextureEnabled ?: false) }
    var rrModes by remember { mutableStateOf<List<DisplayRrMode>>(cached?.rrModes ?: emptyList()) }
    var currentRrId by remember { mutableStateOf<Int?>(cached?.currentRrId) }
    var liveRefreshRate by remember { mutableIntStateOf(currentDisplayHz(context) ?: 60) }
    var currentRendererId by remember { mutableStateOf(normalizeRendererId(cached?.currentRendererId ?: "default")) }
    var currentIoScheduler by remember { mutableStateOf(cached?.currentIoScheduler ?: "mq-deadline") }
    var availableIoSchedulers by remember { mutableStateOf(emptyList<String>()) }

    var physicalRamGb by remember { mutableIntStateOf(8) }
    var zramSizeGb by remember { mutableIntStateOf(cached?.zramSizeGb?.takeIf { it > 0 } ?: 4) }
    var kernelZramBytes by remember { mutableLongStateOf(0L) }
    var selectedZramAlgo by remember { mutableStateOf(cached?.zramAlgorithm?.takeIf { it.isNotBlank() } ?: "lz4") }
    var availableZramAlgos by remember { mutableStateOf(listOf("zstd", "lz4", "lzo-rle", "lzo")) }
    var swappinessValue by remember { mutableFloatStateOf((cached?.swappiness?.takeIf { it in 0..200 } ?: 60).toFloat()) }
    var zramOemDefault by remember { mutableStateOf<InlineZramOemDefault?>(null) }
    var zramUsage by remember { mutableStateOf(readInlineZramUsage()) }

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

    val defaultRendererLabel = stringResource(R.string.tweaks_renderer_system_default)
    val applyFailedText = localizedLabel(
        "Gagal menerapkan perubahan",
        "Failed to apply change"
    )

    LaunchedEffect(Unit) {
        awaitPagerSettled(pagerState)
        val state = ConfigRepository.getTweaksState(forceRefresh = true)
        isGlobalLiteMode = state.isGlobalLiteMode
        balanceCpuFreqLimit = state.balanceCpuFreqLimit
        cpuFreqSliderValue = state.balanceCpuFreqLimit.toFloat()
        isGlobalTextureEnabled = state.isGlobalTextureEnabled
        rrModes = state.rrModes
        currentRrId = state.currentRrId
        currentRendererId = normalizeRendererId(state.currentRendererId)
        currentIoScheduler = state.currentIoScheduler

        val loaded = withContext(Dispatchers.IO) {
            val ioScheds = DeviceUtil.getAvailableIoSchedulers()
            val totalRam = DeviceUtil.getTotalRamGb(context)
            val dynMax = (totalRam * 1.5).roundToInt().coerceAtLeast(4)
            val currentZram = DeviceUtil.getCurrentZramDisksizeGb()
            val diskBytes = readInlineZramDisksizeBytes()
            val currentSwap = DeviceUtil.getSwappiness()
            val activeAlgo = DeviceUtil.getActiveZramAlgorithm()
            val algos = DeviceUtil.getAvailableZramAlgorithms()
            val oem = readInlineZramOemDefault(dynMax)
            val usage = readInlineZramUsage()
            InlineZramInit(
                ioSchedulers = ioScheds,
                physicalRamGb = totalRam,
                zramSizeGb = (if (state.zramSizeGb > 0) state.zramSizeGb else currentZram).coerceIn(1, dynMax),
                diskBytes = diskBytes,
                algorithm = if (state.zramAlgorithm.isNotBlank()) state.zramAlgorithm else activeAlgo,
                algorithms = algos,
                swappiness = (if (state.swappiness in 0..200) state.swappiness else currentSwap).coerceIn(0, 200),
                oemDefault = oem,
                usage = usage
            )
        }
        availableIoSchedulers = loaded.ioSchedulers
        physicalRamGb = loaded.physicalRamGb
        zramSizeGb = loaded.zramSizeGb
        kernelZramBytes = loaded.diskBytes
        selectedZramAlgo = loaded.algorithm
        if (loaded.algorithms.isNotEmpty()) {
            availableZramAlgos = loaded.algorithms
        }
        swappinessValue = loaded.swappiness.toFloat()
        zramOemDefault = loaded.oemDefault
        zramUsage = loaded.usage
    }

    LaunchedEffect(Unit) {
        while (isActive) {
            delay(3000L)
            if (pagerState?.isScrollInProgress != true) {
                zramUsage = withContext(Dispatchers.IO) { readInlineZramUsage() }
            }
        }
    }

    DisposableEffect(context) {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = Unit
            override fun onDisplayRemoved(displayId: Int) = Unit
            override fun onDisplayChanged(displayId: Int) {
                if (displayId == Display.DEFAULT_DISPLAY) {
                    currentDisplayHz(context)?.let { liveRefreshRate = it }
                }
            }
        }
        dm?.registerDisplayListener(listener, null)
        onDispose {
            dm?.unregisterDisplayListener(listener)
        }
    }

    LaunchedEffect(Unit) {
        while (isActive) {
            if (pagerState?.isScrollInProgress != true) {
                currentDisplayHz(context)?.let { liveRefreshRate = it }
            }
            delay(1000L)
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
    val zramSizeDisplay = remember(kernelZramBytes, zramSizeGb) {
        if (kernelZramBytes > 0L) formatInlineZramBytesGb(kernelZramBytes) else "$zramSizeGb GB"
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
                    delay(250L)
                    currentDisplayHz(context)?.let { liveRefreshRate = it }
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
            title = localizedLabel("Ukuran zRAM", "zRAM size"),
            options = zramSizeOptions,
            isSelected = { it == zramSizeGb },
            onSelect = { sizeGb ->
                val prevSize = zramSizeGb
                val prevBytes = kernelZramBytes
                zramSizeGb = sizeGb
                kernelZramBytes = sizeGb.toLong() * 1024L * 1024L * 1024L
                showZramSizeDialog = false
                coroutineScope.launch {
                    applyTweakChange(
                        snackbarHostState = snackbarHostState,
                        errorMessage = applyFailedText,
                        revert = {
                            zramSizeGb = prevSize
                            kernelZramBytes = prevBytes
                        }
                    ) { ConfigRepository.setZramConfig(sizeGb = sizeGb) }
                    delay(800L)
                    val refreshed = withContext(Dispatchers.IO) {
                        readInlineZramUsage() to readInlineZramDisksizeBytes()
                    }
                    zramUsage = refreshed.first
                    if (refreshed.second > 0L) kernelZramBytes = refreshed.second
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
            val bentoShape = RoundedCornerShape(outerRadius)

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
                        localizedLabel("Aktif · $count", "Active · $count")
                    } else {
                        localizedLabel("Nonaktif", "Off")
                    }

                    val gameBarSubtitle = if (gameBarEnabled) {
                        localizedLabel("Aktif", "Active")
                    } else {
                        localizedLabel("Nonaktif", "Off")
                    }

                    Column(modifier = Modifier.fillMaxWidth()) {
                        TweaksSectionHeader(
                            title = localizedLabel("Performa & Tampilan", "Performance & Display")
                        )

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                ) {
                                    SharedBoundsAnchor(
                                        visible = !showRefreshRateDialog,
                                        sharedKey = "tweaks_shared_rr",
                                        shape = bentoShape,
                                        modifier = Modifier.matchParentSize()
                                    )
                                    RefreshRateBentoCard(
                                        label = stringResource(R.string.tweaks_refresh_rate),
                                        hzValue = "$liveRefreshRate Hz",
                                        shape = bentoShape,
                                        onClick = { showRefreshRateDialog = true },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CompactOverlayBentoTile(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .then(
                                                if (onRegisterSubpageBounds != null) {
                                                    Modifier.trackSubpageBounds(TweaksSubpage.FLOATING_HUD, onRegisterSubpageBounds)
                                                } else {
                                                    Modifier
                                                }
                                            ),
                                        shape = bentoShape,
                                        icon = Icons.Rounded.Speed,
                                        title = "Floating HUD",
                                        subtitle = telemetrySubtitle,
                                        active = fpsConfig.enabled,
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            openSubpage(TweaksSubpage.FLOATING_HUD)
                                        }
                                    )

                                    CompactOverlayBentoTile(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .then(
                                                if (onRegisterSubpageBounds != null) {
                                                    Modifier.trackSubpageBounds(TweaksSubpage.GAME_BAR, onRegisterSubpageBounds)
                                                } else {
                                                    Modifier
                                                }
                                            ),
                                        shape = bentoShape,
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
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    SharedBoundsAnchor(
                                        visible = !showRenderDialog,
                                        sharedKey = "tweaks_shared_renderer",
                                        shape = bentoShape,
                                        modifier = Modifier.matchParentSize()
                                    )
                                    CompactValueBentoTile(
                                        shape = bentoShape,
                                        icon = if (isGlobalTextureEnabled) Icons.Rounded.Lock else Icons.Rounded.DeveloperBoard,
                                        title = stringResource(R.string.tweaks_renderer),
                                        value = effectiveRendererText,
                                        enabled = !isGlobalTextureEnabled,
                                        highlightValue = !isGlobalTextureEnabled &&
                                            normalizeRendererId(currentRendererId) != "default",
                                        onClick = { showRenderDialog = true }
                                    )
                                }

                                Box(modifier = Modifier.weight(1f)) {
                                    SharedBoundsAnchor(
                                        visible = !showIoSchedulerDialog,
                                        sharedKey = "tweaks_shared_io",
                                        shape = bentoShape,
                                        modifier = Modifier.matchParentSize()
                                    )
                                    CompactValueBentoTile(
                                        shape = bentoShape,
                                        icon = Icons.Rounded.Storage,
                                        title = stringResource(R.string.tweak_io_scheduler),
                                        value = currentIoScheduler,
                                        highlightValue = true,
                                        onClick = { showIoSchedulerDialog = true }
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                LiteModeMasterCapsule(
                                    title = stringResource(R.string.tweaks_lite_mode),
                                    subtitle = if (isGlobalLiteMode) {
                                        localizedLabel("Aktif", "Active")
                                    } else {
                                        localizedLabel("Nonaktif", "Off")
                                    },
                                    shape = connectedContainerShape(index = 0, count = 2),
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

                                CpuFreqLimitExpandableRow(
                                    shape = connectedContainerShape(index = 1, count = 2),
                                    value = cpuFreqSliderValue,
                                    expanded = cpuFreqExpanded,
                                    onToggleExpand = { cpuFreqExpanded = !cpuFreqExpanded },
                                    onValueChange = { cpuFreqSliderValue = it },
                                    onValueChangeFinished = {
                                        val snapped = ((cpuFreqSliderValue / 10f).roundToInt() * 10).coerceIn(40, 100)
                                        val prevLimit = balanceCpuFreqLimit
                                        balanceCpuFreqLimit = snapped
                                        cpuFreqSliderValue = snapped.toFloat()
                                        coroutineScope.launch {
                                            applyTweakChange(
                                                snackbarHostState = snackbarHostState,
                                                errorMessage = applyFailedText,
                                                revert = {
                                                    balanceCpuFreqLimit = prevLimit
                                                    cpuFreqSliderValue = prevLimit.toFloat()
                                                }
                                            ) { ConfigRepository.setBalanceCpuFreqLimit(snapped) }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                item(key = "zram_inline_group") {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "zRAM",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Normal
                                ),
                                color = scheme.primary,
                                maxLines = 1
                            )
                            if (zramUsage.totalMb > 0L) {
                                Text(
                                    text = "${zramUsage.percent}% · ${zramUsage.usedMb} / ${zramUsage.totalMb} MB",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            val sizeShape = connectedContainerShape(index = 0, count = 4)
                            Box(modifier = Modifier.fillMaxWidth()) {
                                SharedBoundsAnchor(
                                    visible = !showZramSizeDialog,
                                    sharedKey = "tweaks_shared_zram_size",
                                    shape = sizeShape,
                                    modifier = Modifier.matchParentSize()
                                )
                                ConnectedTweakActionRow(
                                    index = 0,
                                    count = 4,
                                    icon = Icons.Rounded.DataSaverOn,
                                    title = localizedLabel("Ukuran zRAM", "zRAM size"),
                                    subtitle = zramSizeDisplay,
                                    highlightSubtitle = true,
                                    onClick = { showZramSizeDialog = true }
                                )
                            }

                            val algoShape = connectedContainerShape(index = 1, count = 4)
                            Box(modifier = Modifier.fillMaxWidth()) {
                                SharedBoundsAnchor(
                                    visible = !showZramAlgoDialog,
                                    sharedKey = "tweaks_shared_zram_algo",
                                    shape = algoShape,
                                    modifier = Modifier.matchParentSize()
                                )
                                ConnectedTweakActionRow(
                                    index = 1,
                                    count = 4,
                                    icon = Icons.Rounded.Layers,
                                    title = stringResource(R.string.memory_zram_compression),
                                    subtitle = selectedZramAlgo,
                                    highlightSubtitle = true,
                                    onClick = { showZramAlgoDialog = true }
                                )
                            }

                            SimpleSwappinessRow(
                                shape = connectedContainerShape(index = 2, count = 4),
                                value = swappinessValue,
                                onValueChange = { swappinessValue = it },
                                onValueChangeFinished = {
                                    val snapped = ((swappinessValue / 5f).roundToInt() * 5).coerceIn(0, 200)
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

                            val oem = zramOemDefault
                            val oemSubtitle = if (oem != null) {
                                "${formatInlineZramBytesGb(oem.disksizeBytes)} · ${oem.algorithm} · Swappiness ${oem.swappiness}"
                            } else {
                                localizedLabel(
                                    "Reboot sekali untuk deteksi bawaan ROM",
                                    "Reboot once to detect ROM defaults"
                                )
                            }

                            ConnectedTweakActionRow(
                                index = 3,
                                count = 4,
                                icon = Icons.Rounded.RestartAlt,
                                title = localizedLabel("Default bawaan", "OEM default"),
                                subtitle = oemSubtitle,
                                enabled = oem != null,
                                onClick = {
                                    val target = oem ?: return@ConnectedTweakActionRow
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    val prevSize = zramSizeGb
                                    val prevBytes = kernelZramBytes
                                    val prevAlgo = selectedZramAlgo
                                    val prevSwap = swappinessValue
                                    zramSizeGb = target.sizeGb
                                    kernelZramBytes = target.sizeGb.toLong() * 1024L * 1024L * 1024L
                                    selectedZramAlgo = target.algorithm
                                    swappinessValue = target.swappiness.toFloat()
                                    coroutineScope.launch {
                                        applyTweakChange(
                                            snackbarHostState = snackbarHostState,
                                            errorMessage = applyFailedText,
                                            revert = {
                                                zramSizeGb = prevSize
                                                kernelZramBytes = prevBytes
                                                selectedZramAlgo = prevAlgo
                                                swappinessValue = prevSwap
                                            }
                                        ) {
                                            ConfigRepository.setZramConfig(
                                                sizeGb = target.sizeGb,
                                                algorithm = target.algorithm,
                                                swappiness = target.swappiness
                                            )
                                        }
                                        delay(800L)
                                        val refreshed = withContext(Dispatchers.IO) {
                                            readInlineZramUsage() to readInlineZramDisksizeBytes()
                                        }
                                        zramUsage = refreshed.first
                                        if (refreshed.second > 0L) kernelZramBytes = refreshed.second
                                    }
                                }
                            )
                        }
                    }
                }

                item(key = "system_modules_group") {
                    ConnectedSectionGroup(
                        title = localizedLabel("Sistem", "System")
                    ) {
                        ConnectedTweakActionRow(
                            modifier = if (onRegisterSubpageBounds != null) {
                                Modifier.trackSubpageBounds(TweaksSubpage.BENCHMARK, onRegisterSubpageBounds)
                            } else {
                                Modifier
                            },
                            index = 0,
                            count = 4,
                            icon = LuminaBenchmarkIcon,
                            title = localizedLabel("Benchmark Game", "Game Benchmark"),
                            subtitle = localizedLabel(
                                "Riwayat FPS, grafik suhu & bandingkan sesi",
                                "FPS history, thermal chart & session compare"
                            ),
                            onClick = { openSubpage(TweaksSubpage.BENCHMARK) }
                        )

                        ConnectedTweakActionRow(
                            modifier = if (onRegisterSubpageBounds != null) {
                                Modifier.trackSubpageBounds(TweaksSubpage.HARDWARE, onRegisterSubpageBounds)
                            } else {
                                Modifier
                            },
                            index = 1,
                            count = 4,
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
                            index = 2,
                            count = 4,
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
                            index = 3,
                            count = 4,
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
                TweaksSubpage.BENCHMARK -> BenchmarkScreen(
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

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(pressScale(interactionSource, 0.975f))
            .clip(shape)
            .background(scheme.surfaceContainerLow)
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
        TweakSquircleIcon(icon = Icons.Rounded.BatterySaver)

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = if (checked) scheme.primary else scheme.onSurfaceVariant,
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

@Composable
private fun CpuFreqLimitExpandableRow(
    shape: Shape,
    value: Float,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val hapticConfig = LocalHapticConfig.current
    val sliderHaptics = rememberSliderHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val displayed = ((value / 10f).roundToInt() * 10).coerceIn(40, 100)
    val isLimited = displayed < 100
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "cpuFreqExpandArrow"
    )
    val stepsList = remember { listOf(40, 50, 60, 70, 80, 90, 100) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceContainerLow)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(pressScale(interactionSource, 0.975f))
                .clickable(
                    interactionSource = interactionSource,
                    indication = null
                ) {
                    LuminaHapticEngine.perform(context, hapticConfig, LuminaHapticPulse.Tick)
                    onToggleExpand()
                }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            TweakSquircleIcon(icon = Icons.Rounded.Tune)

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = localizedLabel("Batas Frekuensi CPU", "CPU Frequency Limit"),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isLimited) {
                        "$displayed%"
                    } else {
                        localizedLabel("Nonaktif", "Off")
                    },
                    style = MaterialTheme.typography.bodySmall.copy(
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = if (isLimited) scheme.primary else scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer { rotationZ = arrowRotation }
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
            ) + fadeIn(animationSpec = tween(durationMillis = 180)),
            exit = shrinkVertically(
                animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
            ) + fadeOut(animationSpec = tween(durationMillis = 140))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Slider(
                    value = value.coerceIn(40f, 100f),
                    onValueChange = { raw ->
                        sliderHaptics(raw, 40f..100f, 5)
                        onValueChange(raw)
                    },
                    onValueChangeFinished = onValueChangeFinished,
                    valueRange = 40f..100f,
                    steps = 5,
                    colors = SliderDefaults.colors(
                        thumbColor = scheme.primary,
                        activeTrackColor = scheme.primary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    stepsList.forEach { step ->
                        val active = step == displayed
                        Text(
                            text = "$step",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (active) scheme.primary else scheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RefreshRateBentoCard(
    label: String,
    hzValue: String,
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
        color = scheme.surfaceContainerLow,
        contentColor = scheme.onSurface,
        modifier = modifier.then(pressScale(interactionSource, 0.97f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TweakSquircleIcon(icon = Icons.Rounded.Refresh)
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Medium,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                OdometerNumber(
                    value = hzValue,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 28.sp,
                        lineHeight = 32.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-0.8).sp
                    ),
                    color = scheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun CompactOverlayBentoTile(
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

    Row(
        modifier = modifier
            .heightIn(min = 66.dp)
            .then(pressScale(interactionSource, 0.965f))
            .clip(shape)
            .background(scheme.surfaceContainerLow)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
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
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (active) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(scheme.primary)
                    )
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = if (active) scheme.primary else scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CompactValueBentoTile(
    shape: Shape,
    icon: ImageVector,
    title: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    highlightValue: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(pressScale(interactionSource, 0.97f, enabled))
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
            .alpha(if (enabled) 1f else 0.55f)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TweakSquircleIcon(icon = icon, enabled = enabled)
            Icon(
                imageVector = if (enabled) Icons.Rounded.ChevronRight else Icons.Rounded.Lock,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall.copy(
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = if (highlightValue) scheme.primary else scheme.onSurfaceVariant,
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
        style = MaterialTheme.typography.labelMedium.copy(
            fontWeight = FontWeight.Normal
        ),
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

private const val ZRAM_OEM_DEFAULT_PATH = "/data/adb/.config/lumina/zram_oem_default"

private data class InlineZramUsage(
    val totalMb: Long = 0L,
    val usedMb: Long = 0L
) {
    val percent: Int
        get() = if (totalMb > 0L) ((usedMb * 100L) / totalMb).toInt().coerceIn(0, 100) else 0
}

private data class InlineZramOemDefault(
    val disksizeBytes: Long,
    val sizeGb: Int,
    val algorithm: String,
    val swappiness: Int
)

private data class InlineZramInit(
    val ioSchedulers: List<String>,
    val physicalRamGb: Int,
    val zramSizeGb: Int,
    val diskBytes: Long,
    val algorithm: String,
    val algorithms: List<String>,
    val swappiness: Int,
    val oemDefault: InlineZramOemDefault?,
    val usage: InlineZramUsage
)

@Composable
private fun SimpleSwappinessRow(
    shape: Shape,
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val sliderHaptics = rememberSliderHaptics()
    val displayed = ((value / 5f).roundToInt() * 5).coerceIn(0, 200)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceContainerLow)
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TweakSquircleIcon(icon = Icons.Rounded.Tune)
            Spacer(modifier = Modifier.width(16.dp))
            Text(
                text = "Swappiness",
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
    }
}

private fun formatInlineZramBytesGb(bytes: Long): String {
    val gb = bytes.toDouble() / (1024.0 * 1024.0 * 1024.0)
    val rounded = gb.roundToInt()
    return if (abs(gb - rounded.toDouble()) < 0.05) {
        "$rounded GB"
    } else {
        String.format(Locale.US, "%.1f GB", gb)
    }
}

private fun readInlineZramUsage(): InlineZramUsage {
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
    val totalMb = (swapTotalKb / 1024L).coerceAtLeast(0L)
    val usedMb = ((swapTotalKb - swapFreeKb).coerceAtLeast(0L) / 1024L).coerceAtLeast(0L)
    return InlineZramUsage(totalMb = totalMb, usedMb = usedMb)
}

private fun readInlineZramDisksizeBytes(): Long {
    val direct = runCatching {
        File("/sys/block/zram0/disksize").readText().trim().toLongOrNull()
    }.getOrNull()
    if (direct != null && direct > 0L) return direct
    return runInlineZramSu("cat /sys/block/zram0/disksize 2>/dev/null").trim().toLongOrNull() ?: 0L
}

private fun readInlineZramOemDefault(maxGb: Int): InlineZramOemDefault? {
    val raw = runInlineZramSu("cat $ZRAM_OEM_DEFAULT_PATH 2>/dev/null").trim()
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
    return InlineZramOemDefault(
        disksizeBytes = bytes,
        sizeGb = sizeGb,
        algorithm = algo,
        swappiness = swap
    )
}

private fun runInlineZramSu(cmd: String): String {
    return runCatching {
        val proc = Runtime.getRuntime().exec(arrayOf("su", "-c", cmd))
        val output = proc.inputStream.bufferedReader().use { it.readText() }
        if (!proc.waitFor(5, TimeUnit.SECONDS)) {
            proc.destroyForcibly()
        }
        output
    }.getOrDefault("")
}

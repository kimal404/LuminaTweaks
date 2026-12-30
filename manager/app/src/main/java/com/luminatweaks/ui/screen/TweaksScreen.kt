@file:OptIn(
    androidx.compose.animation.ExperimentalSharedTransitionApi::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalMaterial3Api::class
)

package com.luminatweaks.ui.screen

import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SettingsBackupRestore
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import com.luminatweaks.data.BackupParseResult
import com.luminatweaks.data.BackupRepository
import com.luminatweaks.data.LuminaBackupPreview
import java.text.SimpleDateFormat
import java.util.Date

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DataSaverOn
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
import com.luminatweaks.ui.component.RootAppDialog
import com.luminatweaks.ui.component.SharedBoundsAnchor
import com.luminatweaks.ui.component.TouchOriginDialog
import com.luminatweaks.ui.component.luminaDialogBoundsTransform
import com.luminatweaks.ui.component.luminaGlassSurface
import com.luminatweaks.ui.component.luminaHazeHeader
import com.luminatweaks.ui.component.pressScale
import com.luminatweaks.util.RootUtil
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.ui.text.style.TextAlign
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
import kotlinx.coroutines.Job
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

private data class TweakSearchEntry(
    val id: String,
    val title: String,
    val subtitle: String,
    val keywords: String,
    val icon: ImageVector,
    val enabled: Boolean = true,
    val onClick: () -> Unit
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

    var isTweaksDisabled by remember { mutableStateOf(cached?.isTweaksDisabled ?: false) }
    var isGlobalLiteMode by remember { mutableStateOf(cached?.isGlobalLiteMode ?: false) }
    var liteCpuFreqLimit by remember { mutableIntStateOf(cached?.liteCpuFreqLimit ?: 80) }
    var cpuFreqSliderValue by remember { mutableFloatStateOf((cached?.liteCpuFreqLimit ?: 80).toFloat()) }
    var isGlobalTextureEnabled by remember { mutableStateOf(cached?.isGlobalTextureEnabled ?: false) }
    var rrModes by remember { mutableStateOf<List<DisplayRrMode>>(cached?.rrModes ?: emptyList()) }
    var currentRrId by remember { mutableStateOf<Int?>(cached?.currentRrId) }
    var liveRefreshRate by remember { mutableIntStateOf(currentDisplayHz(context) ?: 60) }
    var currentRendererId by remember { mutableStateOf(normalizeRendererId(cached?.currentRendererId ?: "default")) }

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
    var showDisableTweaksRebootDialog by rememberSaveable { mutableStateOf(false) }
    var showZramSizeDialog by rememberSaveable { mutableStateOf(false) }
    var showZramAlgoDialog by rememberSaveable { mutableStateOf(false) }
    var zramApplyJob by remember { mutableStateOf<Job?>(null) }
    var isDroppingCaches by remember { mutableStateOf(false) }
    var isTrimmingStorage by remember { mutableStateOf(false) }

    val focusManager = LocalFocusManager.current
    var isSearchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showBackupDialog by rememberSaveable { mutableStateOf(false) }
    var optBackupGlobal by rememberSaveable { mutableStateOf(true) }
    var optBackupApps by rememberSaveable { mutableStateOf(true) }
    var pendingRestorePreview by remember { mutableStateOf<LuminaBackupPreview?>(null) }
    var optRestoreGlobal by remember { mutableStateOf(true) }
    var optRestoreApps by remember { mutableStateOf(true) }
    var isBackupBusy by remember { mutableStateOf(false) }

    var fallbackSubpage by rememberSaveable { mutableStateOf<TweaksSubpage?>(null) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                isBackupBusy = true
                val ok = runCatching {
                    BackupRepository.exportToUri(
                        context = context,
                        uri = uri,
                        includeGlobal = optBackupGlobal,
                        includeAppProfiles = optBackupApps
                    )
                }.getOrDefault(false)
                isBackupBusy = false
                Toast.makeText(
                    context,
                    if (ok) {
                        localizedLabel("Cadangan berhasil disimpan", "Backup saved")
                    } else {
                        localizedLabel("Gagal mencadangkan konfigurasi", "Failed to export backup")
                    },
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                isBackupBusy = true
                val result = runCatching { BackupRepository.parseFromUri(context, uri) }.getOrNull()
                isBackupBusy = false
                when (result) {
                    is BackupParseResult.Valid -> {
                        optRestoreGlobal = result.preview.hasGlobal && !result.preview.isSocMismatch
                        optRestoreApps = result.preview.hasAppProfiles
                        pendingRestorePreview = result.preview
                    }
                    is BackupParseResult.Invalid -> {
                        Toast.makeText(context, result.reason, Toast.LENGTH_LONG).show()
                    }
                    null -> {
                        Toast.makeText(
                            context,
                            localizedLabel("Gagal membaca file cadangan", "Failed to read backup file"),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }
    }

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
        isTweaksDisabled = state.isTweaksDisabled
        isGlobalLiteMode = state.isGlobalLiteMode
        liteCpuFreqLimit = state.liteCpuFreqLimit
        cpuFreqSliderValue = state.liteCpuFreqLimit.toFloat()
        isGlobalTextureEnabled = state.isGlobalTextureEnabled
        rrModes = state.rrModes
        currentRrId = state.currentRrId
        currentRendererId = normalizeRendererId(state.currentRendererId)

        val loaded = withContext(Dispatchers.IO) {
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

    val triggerDropCaches: () -> Unit = {
        if (!isDroppingCaches) {
            isDroppingCaches = true
            coroutineScope.launch {
                withContext(Dispatchers.IO) {
                    runCatching {
                        val proc = Runtime.getRuntime()
                            .exec(arrayOf("su", "-c", "echo 3 > /proc/sys/vm/drop_caches"))
                        if (!proc.waitFor(5, TimeUnit.SECONDS)) proc.destroyForcibly()
                    }
                }
                isDroppingCaches = false
                Toast.makeText(
                    context,
                    context.getString(R.string.toast_drop_caches_success),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
    val triggerFstrim: () -> Unit = {
        if (!isTrimmingStorage) {
            isTrimmingStorage = true
            coroutineScope.launch {
                withContext(Dispatchers.IO) {
                    runCatching {
                        val proc = Runtime.getRuntime()
                            .exec(arrayOf("su", "-c", "fstrim -v /data"))
                        if (!proc.waitFor(15, TimeUnit.SECONDS)) proc.destroyForcibly()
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
    }

    val closeSearch: () -> Unit = {
        focusManager.clearFocus()
        searchQuery = ""
        isSearchOpen = false
    }

    val allSearchEntries = listOf(
        TweakSearchEntry(
            id = "disable_tweaks",
            title = localizedLabel("Nonaktifkan Tweaks", "Disable Tweaks"),
            subtitle = if (isTweaksDisabled) {
                localizedLabel("Aktif · Setelan kernel bawaan", "On · Stock kernel settings")
            } else {
                localizedLabel("Nonaktif · Tweaks berjalan", "Off · Tweaks active")
            },
            keywords = "nonaktifkan disable tweaks off stock bawaan reset matikan",
            icon = Icons.Rounded.RestartAlt,
            onClick = {
                closeSearch()
                val previous = isTweaksDisabled
                val next = !isTweaksDisabled
                isTweaksDisabled = next
                coroutineScope.launch {
                    applyTweakChange(
                        snackbarHostState = snackbarHostState,
                        errorMessage = applyFailedText,
                        revert = { isTweaksDisabled = previous }
                    ) {
                        ConfigRepository.setMasterTweaksEnabled(!next)
                        showDisableTweaksRebootDialog = true
                        true
                    }
                }
            }
        ),
        TweakSearchEntry(
            id = "lite_mode",
            title = stringResource(R.string.tweaks_lite_mode),
            subtitle = if (isGlobalLiteMode) {
                localizedLabel("Aktif · Plafon CPU $liteCpuFreqLimit%", "On · CPU cap $liteCpuFreqLimit%")
            } else {
                localizedLabel("Nonaktif", "Off")
            },
            keywords = "lite mode performa cpu freq hemat",
            icon = Icons.Rounded.BatterySaver,
            enabled = !isTweaksDisabled,
            onClick = {
                closeSearch()
                val previous = isGlobalLiteMode
                val next = !isGlobalLiteMode
                isGlobalLiteMode = next
                coroutineScope.launch {
                    applyTweakChange(
                        snackbarHostState = snackbarHostState,
                        errorMessage = applyFailedText,
                        revert = { isGlobalLiteMode = previous }
                    ) { ConfigRepository.setGlobalLiteMode(next) }
                }
            }
        ),
        TweakSearchEntry(
            id = "refresh_rate",
            title = stringResource(R.string.tweaks_refresh_rate),
            subtitle = "$liveRefreshRate Hz",
            keywords = "refresh rate hz layar display",
            icon = LuminaRefreshRateIcon,
            onClick = {
                closeSearch()
                showRefreshRateDialog = true
            }
        ),
        TweakSearchEntry(
            id = "renderer",
            title = stringResource(R.string.tweaks_renderer),
            subtitle = effectiveRendererText,
            keywords = "renderer render vulkan opengl skia hwui grafis",
            icon = if (isGlobalTextureEnabled) Icons.Rounded.Lock else Icons.Rounded.DeveloperBoard,
            enabled = !isGlobalTextureEnabled,
            onClick = {
                closeSearch()
                showRenderDialog = true
            }
        ),
        TweakSearchEntry(
            id = "fps_meter",
            title = "FPS Meter",
            subtitle = if (fpsConfig.enabled) localizedLabel("Aktif", "Active") else localizedLabel("Nonaktif", "Off"),
            keywords = "fps meter floating hud overlay frametime",
            icon = Icons.Rounded.Speed,
            onClick = {
                closeSearch()
                openSubpage(TweaksSubpage.FLOATING_HUD)
            }
        ),
        TweakSearchEntry(
            id = "side_panel",
            title = "Side Panel",
            subtitle = if (gameBarEnabled) localizedLabel("Aktif", "Active") else localizedLabel("Nonaktif", "Off"),
            keywords = "side panel game bar overlay dock",
            icon = Icons.Rounded.SportsEsports,
            onClick = {
                closeSearch()
                openSubpage(TweaksSubpage.GAME_BAR)
            }
        ),
        TweakSearchEntry(
            id = "benchmark",
            title = "Benchmark",
            subtitle = localizedLabel("Riwayat FPS, grafik suhu & bandingkan sesi", "FPS history, thermal chart & session compare"),
            keywords = "benchmark fps riwayat history grafik chart suhu",
            icon = LuminaBenchmarkIcon,
            onClick = {
                closeSearch()
                openSubpage(TweaksSubpage.BENCHMARK)
            }
        ),
        TweakSearchEntry(
            id = "zram_size",
            title = localizedLabel("Ukuran zRAM", "zRAM size"),
            subtitle = zramSizeDisplay,
            keywords = "zram ram ukuran size memori swap",
            icon = Icons.Rounded.DataSaverOn,
            onClick = {
                closeSearch()
                showZramSizeDialog = true
            }
        ),
        TweakSearchEntry(
            id = "zram_algo",
            title = stringResource(R.string.memory_zram_compression),
            subtitle = selectedZramAlgo,
            keywords = "zram kompresi compression algo zstd lz4 lzo",
            icon = Icons.Rounded.Layers,
            onClick = {
                closeSearch()
                showZramAlgoDialog = true
            }
        ),
        TweakSearchEntry(
            id = "drop_caches",
            title = stringResource(R.string.memory_action_drop_caches),
            subtitle = stringResource(R.string.memory_action_drop_caches_desc),
            keywords = "bersihkan ram drop caches cache memori pemeliharaan",
            icon = Icons.Rounded.CleaningServices,
            enabled = !isDroppingCaches,
            onClick = {
                closeSearch()
                triggerDropCaches()
            }
        ),
        TweakSearchEntry(
            id = "fstrim",
            title = stringResource(R.string.memory_action_fstrim),
            subtitle = stringResource(R.string.memory_action_fstrim_desc),
            keywords = "fstrim storage penyimpanan trim pemeliharaan",
            icon = Icons.Rounded.Storage,
            enabled = !isTrimmingStorage,
            onClick = {
                closeSearch()
                triggerFstrim()
            }
        ),
        TweakSearchEntry(
            id = "hardware",
            title = stringResource(R.string.hardware_diag_title),
            subtitle = stringResource(R.string.hardware_diag_desc),
            keywords = "hardware diagnostik sensor cpu gpu baterai ufs",
            icon = Icons.Rounded.DeveloperBoard,
            onClick = {
                closeSearch()
                openSubpage(TweaksSubpage.HARDWARE)
            }
        ),
        TweakSearchEntry(
            id = "battery",
            title = localizedLabel("Baterai", "Battery"),
            subtitle = localizedLabel("Batas pengisian otomatis & kontrol node", "Auto charge limit & switch diagnostics"),
            keywords = "baterai battery charge charging batas pengisian",
            icon = Icons.Rounded.BatteryChargingFull,
            onClick = {
                closeSearch()
                openSubpage(TweaksSubpage.BATTERY)
            }
        ),
        TweakSearchEntry(
            id = "utility",
            title = stringResource(R.string.utility_screen_title),
            subtitle = stringResource(R.string.utility_screen_desc),
            keywords = "utility utilitas doze gms hemat daya",
            icon = Icons.Rounded.Widgets,
            onClick = {
                closeSearch()
                openSubpage(TweaksSubpage.UTILITY)
            }
        ),
        TweakSearchEntry(
            id = "backup_restore",
            title = localizedLabel("Cadangkan & Pulihkan", "Backup & Restore"),
            subtitle = localizedLabel("Ekspor atau impor preset pengaturan JSON", "Export or import JSON settings preset"),
            keywords = "backup restore cadangkan pulihkan preset impor ekspor",
            icon = Icons.Rounded.SettingsBackupRestore,
            enabled = !isBackupBusy,
            onClick = {
                closeSearch()
                showBackupDialog = true
            }
        )
    )

    RootAppDialog(key = "tweaks_search_overlay") {
        TweaksSearchFullScreen(
            visible = isSearchOpen,
            query = searchQuery,
            placeholder = localizedLabel(
                "Cari ${stringResource(R.string.tweaks_title)}",
                "Search ${stringResource(R.string.tweaks_title)}"
            ),
            entries = allSearchEntries,
            onQueryChange = { searchQuery = it },
            onDismiss = closeSearch
        )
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
            visible = showZramSizeDialog,
            sharedKey = "tweaks_shared_zram_size",
            onDismiss = { showZramSizeDialog = false },
            title = localizedLabel("Ukuran zRAM", "zRAM size"),
            options = zramSizeOptions,
            isSelected = { it == zramSizeGb },
            onSelect = { sizeGb ->
                val prevSize = zramSizeGb
                val prevBytes = kernelZramBytes
                val targetBytes = sizeGb.toLong() * 1024L * 1024L * 1024L
                val activeAlgo = selectedZramAlgo
                zramSizeGb = sizeGb
                kernelZramBytes = targetBytes
                showZramSizeDialog = false
                zramApplyJob?.cancel()
                zramApplyJob = coroutineScope.launch {
                    applyTweakChange(
                        snackbarHostState = snackbarHostState,
                        errorMessage = applyFailedText,
                        revert = {
                            zramSizeGb = prevSize
                            kernelZramBytes = prevBytes
                        }
                    ) {
                        ConfigRepository.setZramConfig(
                            sizeGb = sizeGb,
                            algorithm = activeAlgo
                        )
                    }
                    val refreshed = awaitInlineZramApplied(targetBytes)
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
                val activeSize = zramSizeGb
                selectedZramAlgo = algo
                showZramAlgoDialog = false
                zramApplyJob?.cancel()
                zramApplyJob = coroutineScope.launch {
                    applyTweakChange(
                        snackbarHostState = snackbarHostState,
                        errorMessage = applyFailedText,
                        revert = { selectedZramAlgo = previous }
                    ) {
                        ConfigRepository.setZramConfig(
                            sizeGb = activeSize,
                            algorithm = algo
                        )
                    }
                }
            }
        )

        TweakBackupHubDialog(
            visible = showBackupDialog,
            includeGlobal = optBackupGlobal,
            includeApps = optBackupApps,
            busy = isBackupBusy,
            onIncludeGlobalChange = { optBackupGlobal = it },
            onIncludeAppsChange = { optBackupApps = it },
            onStartBackup = {
                showBackupDialog = false
                val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                runCatching { exportBackupLauncher.launch("lumina_backup_$stamp.json") }
            },
            onStartRestore = {
                showBackupDialog = false
                runCatching { importBackupLauncher.launch(arrayOf("application/json", "*/*")) }
            },
            onDismiss = { showBackupDialog = false }
        )

        TweakRestoreConfirmDialog(
            preview = pendingRestorePreview,
            restoreGlobal = optRestoreGlobal,
            restoreApps = optRestoreApps,
            busy = isBackupBusy,
            onRestoreGlobalChange = { optRestoreGlobal = it },
            onRestoreAppsChange = { optRestoreApps = it },
            onConfirm = { target ->
                coroutineScope.launch {
                    isBackupBusy = true
                    val ok = runCatching {
                        BackupRepository.restoreFromPreview(
                            preview = target,
                            restoreGlobal = optRestoreGlobal && target.hasGlobal,
                            restoreAppProfiles = optRestoreApps && target.hasAppProfiles
                        )
                    }.getOrDefault(false)
                    if (ok) {
                        val refreshed = ConfigRepository.getTweaksState(forceRefresh = true)
                        isTweaksDisabled = refreshed.isTweaksDisabled
                        isGlobalLiteMode = refreshed.isGlobalLiteMode
                        liteCpuFreqLimit = refreshed.liteCpuFreqLimit
                        cpuFreqSliderValue = refreshed.liteCpuFreqLimit.toFloat()
                        isGlobalTextureEnabled = refreshed.isGlobalTextureEnabled
                        rrModes = refreshed.rrModes
                        currentRrId = refreshed.currentRrId
                        currentRendererId = normalizeRendererId(refreshed.currentRendererId)
                        if (refreshed.zramSizeGb > 0) zramSizeGb = refreshed.zramSizeGb
                        if (refreshed.zramAlgorithm.isNotBlank()) selectedZramAlgo = refreshed.zramAlgorithm
                        if (refreshed.swappiness in 0..200) swappinessValue = refreshed.swappiness.toFloat()
                        currentDisplayHz(context)?.let { liveRefreshRate = it }
                    }
                    isBackupBusy = false
                    pendingRestorePreview = null
                    Toast.makeText(
                        context,
                        if (ok) {
                            localizedLabel("Konfigurasi berhasil dipulihkan", "Configuration restored")
                        } else {
                            localizedLabel("Gagal memulihkan konfigurasi", "Failed to restore configuration")
                        },
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            onDismiss = { if (!isBackupBusy) pendingRestorePreview = null }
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
                    isBackupBusy = isBackupBusy,
                    onOpenSearch = {
                        searchQuery = ""
                        isSearchOpen = true
                    },
                    onOpenBackup = {
                        focusManager.clearFocus()
                        showBackupDialog = true
                    },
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
                        shape = RoundedCornerShape(20.dp),
                        contentColor = scheme.onErrorContainer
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
                item(key = "performance_group") {
                    ConnectedSectionGroup(
                        title = localizedLabel("Performa", "Performance")
                    ) {
                        LiteModeExpandableCard(
                            shape = connectedContainerShape(index = 0, count = 1),
                            modifier = Modifier.alpha(if (isTweaksDisabled) 0.55f else 1f),
                            enabled = !isTweaksDisabled,
                            checked = isGlobalLiteMode,
                            sliderValue = cpuFreqSliderValue,
                            onCheckedChange = { newState ->
                                val previous = isGlobalLiteMode
                                isGlobalLiteMode = newState
                                coroutineScope.launch {
                                    applyTweakChange(
                                        snackbarHostState = snackbarHostState,
                                        errorMessage = applyFailedText,
                                        revert = { isGlobalLiteMode = previous }
                                    ) { ConfigRepository.setGlobalLiteMode(newState) }
                                }
                            },
                            onSliderChange = { cpuFreqSliderValue = it },
                            onSliderChangeFinished = {
                                val snapped = ((cpuFreqSliderValue / 5f).roundToInt() * 5).coerceIn(40, 95)
                                val prevLimit = liteCpuFreqLimit
                                liteCpuFreqLimit = snapped
                                cpuFreqSliderValue = snapped.toFloat()
                                coroutineScope.launch {
                                    applyTweakChange(
                                        snackbarHostState = snackbarHostState,
                                        errorMessage = applyFailedText,
                                        revert = {
                                            liteCpuFreqLimit = prevLimit
                                            cpuFreqSliderValue = prevLimit.toFloat()
                                        }
                                    ) { ConfigRepository.setLiteCpuFreqLimit(snapped) }
                                }
                            }
                        )
                    }
                }

                item(key = "display_tiles_row") {
                    val tileShape = RoundedCornerShape(LocalCornerRadius.current)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            SharedBoundsAnchor(
                                visible = !showRefreshRateDialog,
                                sharedKey = "tweaks_shared_rr",
                                shape = tileShape,
                                modifier = Modifier.matchParentSize()
                            )
                            ExpressiveTweakTile(
                                modifier = Modifier.fillMaxWidth(),
                                icon = LuminaRefreshRateIcon,
                                label = stringResource(R.string.tweaks_refresh_rate),
                                value = "$liveRefreshRate Hz",
                                highlight = true,
                                onClick = { showRefreshRateDialog = true }
                            )
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            SharedBoundsAnchor(
                                visible = !showRenderDialog,
                                sharedKey = "tweaks_shared_renderer",
                                shape = tileShape,
                                modifier = Modifier.matchParentSize()
                            )
                            ExpressiveTweakTile(
                                modifier = Modifier.fillMaxWidth(),
                                icon = if (isGlobalTextureEnabled) Icons.Rounded.Lock else Icons.Rounded.DeveloperBoard,
                                label = stringResource(R.string.tweaks_renderer),
                                value = effectiveRendererText,
                                highlight = !isGlobalTextureEnabled &&
                                    normalizeRendererId(currentRendererId) != "default",
                                enabled = !isGlobalTextureEnabled,
                                onClick = { showRenderDialog = true }
                            )
                        }
                    }
                }

                item(key = "display_overlay_group") {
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

                    ConnectedSectionGroup(
                        title = "Overlay"
                    ) {
                        ConnectedTweakActionRow(
                            modifier = if (onRegisterSubpageBounds != null) {
                                Modifier.trackSubpageBounds(TweaksSubpage.FLOATING_HUD, onRegisterSubpageBounds)
                            } else {
                                Modifier
                            },
                            index = 0,
                            count = 3,
                            icon = Icons.Rounded.Speed,
                            title = "FPS Meter",
                            subtitle = telemetrySubtitle,
                            highlightSubtitle = fpsConfig.enabled,
                            onClick = { openSubpage(TweaksSubpage.FLOATING_HUD) }
                        )

                        ConnectedTweakActionRow(
                            modifier = if (onRegisterSubpageBounds != null) {
                                Modifier.trackSubpageBounds(TweaksSubpage.GAME_BAR, onRegisterSubpageBounds)
                            } else {
                                Modifier
                            },
                            index = 1,
                            count = 3,
                            icon = Icons.Rounded.SportsEsports,
                            title = "Side Panel",
                            subtitle = gameBarSubtitle,
                            highlightSubtitle = gameBarEnabled,
                            onClick = { openSubpage(TweaksSubpage.GAME_BAR) }
                        )

                        ConnectedTweakActionRow(
                            modifier = if (onRegisterSubpageBounds != null) {
                                Modifier.trackSubpageBounds(TweaksSubpage.BENCHMARK, onRegisterSubpageBounds)
                            } else {
                                Modifier
                            },
                            index = 2,
                            count = 3,
                            icon = LuminaBenchmarkIcon,
                            title = "Benchmark",
                            subtitle = localizedLabel(
                                "Riwayat FPS, grafik suhu & bandingkan sesi",
                                "FPS history, thermal chart & session compare"
                            ),
                            onClick = { openSubpage(TweaksSubpage.BENCHMARK) }
                        )
                    }
                }

                item(key = "zram_inline_group") {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "zRAM",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                                ),
                                color = scheme.primary,
                                maxLines = 1
                            )
                            if (zramUsage.totalMb > 0L) {
                                Surface(
                                    shape = CircleShape,
                                    color = scheme.surfaceContainerHigh
                                ) {
                                    Text(
                                        text = "${zramUsage.percent}% · ${zramUsage.usedMb} / ${zramUsage.totalMb} MB",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum",
                                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                                        ),
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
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
                                    val targetBytes = target.sizeGb.toLong() * 1024L * 1024L * 1024L
                                    zramSizeGb = target.sizeGb
                                    kernelZramBytes = targetBytes
                                    selectedZramAlgo = target.algorithm
                                    swappinessValue = target.swappiness.toFloat()
                                    zramApplyJob?.cancel()
                                    zramApplyJob = coroutineScope.launch {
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
                                        val refreshed = awaitInlineZramApplied(targetBytes)
                                        zramUsage = refreshed.first
                                        if (refreshed.second > 0L) kernelZramBytes = refreshed.second
                                    }
                                }
                            )
                        }
                    }
                }

                item(key = "maintenance_group") {
                    ConnectedSectionGroup(
                        title = stringResource(R.string.memory_section_maintenance)
                    ) {
                        ConnectedTweakActionRow(
                            index = 0,
                            count = 2,
                            icon = Icons.Rounded.CleaningServices,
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
                                        runCatching {
                                            val proc = Runtime.getRuntime()
                                                .exec(arrayOf("su", "-c", "echo 3 > /proc/sys/vm/drop_caches"))
                                            if (!proc.waitFor(5, TimeUnit.SECONDS)) proc.destroyForcibly()
                                        }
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

                        ConnectedTweakActionRow(
                            index = 1,
                            count = 2,
                            icon = Icons.Rounded.Storage,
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
                                        runCatching {
                                            val proc = Runtime.getRuntime()
                                                .exec(arrayOf("su", "-c", "fstrim -v /data"))
                                            if (!proc.waitFor(15, TimeUnit.SECONDS)) proc.destroyForcibly()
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

                item(key = "master_control_group") {
                    ConnectedSectionGroup(
                        title = localizedLabel("Kontrol Utama", "Master Control")
                    ) {
                        DisableTweaksCard(
                            shape = connectedContainerShape(index = 0, count = 1),
                            checked = isTweaksDisabled,
                            onCheckedChange = { newState ->
                                val previous = isTweaksDisabled
                                isTweaksDisabled = newState
                                coroutineScope.launch {
                                    applyTweakChange(
                                        snackbarHostState = snackbarHostState,
                                        errorMessage = applyFailedText,
                                        revert = { isTweaksDisabled = previous }
                                    ) {
                                        ConfigRepository.setMasterTweaksEnabled(!newState)
                                        showDisableTweaksRebootDialog = true
                                        true
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    TouchOriginDialog(
        visible = showDisableTweaksRebootDialog,
        onDismiss = { showDisableTweaksRebootDialog = false }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.dialog_reboot_required_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (isTweaksDisabled) {
                    localizedLabel(
                        "Tweaks performa sudah dimatikan. Mulai ulang perangkat agar semua setelan kernel kembali ke bawaan sepenuhnya.",
                        "Performance tweaks have been turned off. Reboot your device so all kernel settings fully return to stock."
                    )
                } else {
                    localizedLabel(
                        "Tweaks performa sudah diaktifkan kembali. Mulai ulang perangkat agar semua perubahan berjalan bersih.",
                        "Performance tweaks have been turned back on. Reboot your device so all changes apply cleanly."
                    )
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = { showDisableTweaksRebootDialog = false }) {
                    Text(
                        text = stringResource(R.string.action_later),
                        fontWeight = FontWeight.Medium
                    )
                }
                TextButton(
                    onClick = {
                        showDisableTweaksRebootDialog = false
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        Toast.makeText(
                            context,
                            context.getString(R.string.toast_rebooting_device),
                            Toast.LENGTH_SHORT
                        ).show()
                        coroutineScope.launch {
                            RootUtil.rebootDevice("")
                        }
                    }
                ) {
                    Text(
                        text = stringResource(R.string.action_reboot_now),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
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
private fun DisableTweaksCard(
    shape: Shape,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val hapticConfig = LocalHapticConfig.current
    val interactionSource = remember { MutableInteractionSource() }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceContainerLow)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(pressScale(interactionSource, 0.985f))
                .clickable(
                    interactionSource = interactionSource,
                    indication = null
                ) {
                    LuminaHapticEngine.perform(context, hapticConfig, LuminaHapticPulse.Tick)
                    onCheckedChange(!checked)
                }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TweakSquircleIcon(icon = Icons.Rounded.RestartAlt)

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = localizedLabel("Nonaktifkan Tweaks", "Disable Tweaks"),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = localizedLabel(
                        "Matikan tweak performa dan kembalikan setelan kernel ke bawaan. FPS Meter, Side Panel, ChargeHold, Refresh Rate, Aggressive Doze, dan GMS Limit akan tetap berfungsi.",
                        "Stop performance tweaks and restore stock kernel settings. FPS Meter, Side Panel, ChargeHold, Refresh Rate, Aggressive Doze, and GMS Limit stay active."
                    ),
                    style = MaterialTheme.typography.bodySmall.copy(
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = if (checked) scheme.primary else scheme.onSurfaceVariant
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
}

@Composable
private fun LiteModeExpandableCard(
    shape: Shape,
    checked: Boolean,
    sliderValue: Float,
    onCheckedChange: (Boolean) -> Unit,
    onSliderChange: (Float) -> Unit,
    onSliderChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val hapticConfig = LocalHapticConfig.current
    val sliderHaptics = rememberSliderHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val displayed = ((sliderValue / 5f).roundToInt() * 5).coerceIn(40, 95)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceContainerLow)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (enabled) pressScale(interactionSource, 0.985f) else Modifier)
                .clickable(
                    enabled = enabled,
                    interactionSource = interactionSource,
                    indication = null
                ) {
                    LuminaHapticEngine.perform(context, hapticConfig, LuminaHapticPulse.Tick)
                    onCheckedChange(!checked)
                }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TweakSquircleIcon(icon = Icons.Rounded.BatterySaver)

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = stringResource(R.string.tweaks_lite_mode),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (!enabled) {
                        localizedLabel("Nonaktif · Tweaks dimatikan", "Off · Tweaks disabled")
                    } else if (checked) {
                        localizedLabel("Plafon CPU $displayed%", "CPU cap $displayed%")
                    } else {
                        localizedLabel("Nonaktif", "Off")
                    },
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = if (enabled && checked) FontWeight.SemiBold else FontWeight.Normal,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = if (enabled && checked) scheme.primary else scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Switch(
                checked = checked,
                enabled = enabled,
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

        AnimatedVisibility(
            visible = enabled && checked,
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
                    .padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .height(1.dp)
                        .background(scheme.outlineVariant.copy(alpha = 0.25f))
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = localizedLabel("Batas Frekuensi CPU", "CPU Frequency Limit"),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Medium,
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = CircleShape,
                        color = scheme.primaryContainer
                    ) {
                        Text(
                            text = "$displayed%",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            ),
                            color = scheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }

                Slider(
                    value = sliderValue.coerceIn(40f, 95f),
                    onValueChange = { raw ->
                        sliderHaptics(raw, 40f..95f, 10)
                        onSliderChange(raw)
                    },
                    onValueChangeFinished = onSliderChangeFinished,
                    valueRange = 40f..95f,
                    steps = 10,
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
                    Text(
                        text = "40%",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = scheme.onSurfaceVariant
                    )
                    Text(
                        text = "95%",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = scheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun TweaksFlexibleTopBar(
    title: String,
    scrollBehavior: TopAppBarScrollBehavior,
    hazeState: HazeState,
    isBackupBusy: Boolean,
    onOpenSearch: () -> Unit,
    onOpenBackup: () -> Unit,
    onBackClick: (() -> Unit)? = null
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val fadeSurface = scheme.background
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
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenSearch()
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = localizedLabel("Cari", "Search"),
                        tint = scheme.onSurface
                    )
                }
                IconButton(
                    enabled = !isBackupBusy,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenBackup()
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SettingsBackupRestore,
                        contentDescription = localizedLabel("Cadangkan & Pulihkan", "Backup & Restore"),
                        tint = scheme.onSurface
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

@Composable
private fun TweaksSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(
            fontWeight = FontWeight.SemiBold,
            platformStyle = PlatformTextStyle(includeFontPadding = false)
        ),
        color = MaterialTheme.colorScheme.primary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(
            start = 12.dp,
            end = 12.dp,
            top = 6.dp,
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
            .size(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(20.dp)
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
        shape = RoundedCornerShape(LocalCornerRadius.current),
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
                    .height(80.dp)
                    .clip(RoundedCornerShape(16.dp))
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
                        .padding(10.dp)
                        .size(if (enabled) 20.dp else 18.dp),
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
                Spacer(modifier = Modifier.height(3.dp))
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
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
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
                                        count = options.size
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
                                            .padding(horizontal = 16.dp, vertical = 13.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = option.label,
                                            style = MaterialTheme.typography.bodyLarge.copy(
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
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
    onCheckedChange: (Boolean) -> Unit,
    highlightSubtitle: Boolean = false
) {
    val shape = connectedContainerShape(index = index, count = count)
    val context = LocalContext.current
    val hapticConfig = LocalHapticConfig.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressScaleModifier = pressScale(interactionSource, 0.985f)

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
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TweakSquircleIcon(icon = icon)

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
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = if (highlightSubtitle) FontWeight.SemiBold else FontWeight.Normal,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = if (highlightSubtitle) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 2,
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
    val pressScaleModifier = pressScale(interactionSource, 0.985f, enabled)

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
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TweakSquircleIcon(icon = icon, enabled = enabled)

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
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = if (highlightSubtitle) FontWeight.SemiBold else FontWeight.Normal,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = if (highlightSubtitle) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Icon(
            imageVector = if (enabled) Icons.Rounded.ChevronRight else Icons.Rounded.Lock,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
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
            .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TweakSquircleIcon(icon = Icons.Rounded.Tune)
            Text(
                text = "Swappiness",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.onSurface,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Surface(
                shape = CircleShape,
                color = scheme.primaryContainer
            ) {
                Text(
                    text = "$displayed",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = scheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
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

private val LuminaRefreshRateIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "LuminaRefreshRateIcon",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(13.7f, 4.5f)
            lineTo(18.3f, 4.5f)
            quadTo(20.5f, 4.5f, 20.5f, 6.7f)
            lineTo(20.5f, 17.3f)
            quadTo(20.5f, 19.5f, 18.3f, 19.5f)
            lineTo(13.7f, 19.5f)
            quadTo(11.5f, 19.5f, 11.5f, 17.3f)
            lineTo(11.5f, 6.7f)
            quadTo(11.5f, 4.5f, 13.7f, 4.5f)
            close()
        }
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(8.8f, 6.5f)
            quadTo(7.5f, 6.5f, 7.5f, 7.8f)
            lineTo(7.5f, 16.2f)
            quadTo(7.5f, 17.5f, 8.8f, 17.5f)
        }
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(4.8f, 8.5f)
            quadTo(3.5f, 8.5f, 3.5f, 9.8f)
            lineTo(3.5f, 14.2f)
            quadTo(3.5f, 15.5f, 4.8f, 15.5f)
        }
    }.build()
}

private suspend fun awaitInlineZramApplied(expectedBytes: Long): Pair<InlineZramUsage, Long> {
    val tolerance = 64L * 1024L * 1024L
    var lastBytes = 0L
    repeat(16) {
        delay(350L)
        val curBytes = withContext(Dispatchers.IO) { readInlineZramDisksizeBytes() }
        if (curBytes > 0L) {
            lastBytes = curBytes
            if (abs(curBytes - expectedBytes) <= tolerance) {
                val usage = withContext(Dispatchers.IO) { readInlineZramUsage() }
                return usage to curBytes
            }
        }
    }
    val usage = withContext(Dispatchers.IO) { readInlineZramUsage() }
    return usage to lastBytes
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

@Suppress("DEPRECATION")
@Composable
private fun TweaksSearchFullScreen(
    visible: Boolean,
    query: String,
    placeholder: String,
    entries: List<TweakSearchEntry>,
    onQueryChange: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    val outerRadius = LocalCornerRadius.current

    BackHandler(enabled = visible) {
        keyboardController?.hide()
        focusManager.clearFocus()
        onDismiss()
    }

    LaunchedEffect(visible) {
        if (visible) {
            delay(80L)
            runCatching { focusRequester.requestFocus() }
            keyboardController?.show()
        } else {
            focusManager.clearFocus()
            keyboardController?.hide()
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(200, easing = FastOutSlowInEasing)) +
            scaleIn(initialScale = 0.97f, animationSpec = tween(220, easing = FastOutSlowInEasing)),
        exit = fadeOut(animationSpec = tween(160, easing = FastOutSlowInEasing)) +
            scaleOut(targetScale = 0.98f, animationSpec = tween(160, easing = FastOutSlowInEasing))
    ) {
        val normalizedQuery = query.trim().lowercase(Locale.getDefault())
        val filteredEntries = remember(entries, normalizedQuery) {
            if (normalizedQuery.isEmpty()) {
                emptyList()
            } else {
                entries.filter { item ->
                    item.title.lowercase(Locale.getDefault()).contains(normalizedQuery) ||
                        item.subtitle.lowercase(Locale.getDefault()).contains(normalizedQuery) ||
                        item.keywords.contains(normalizedQuery)
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 16.dp, top = 8.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        keyboardController?.hide()
                        focusManager.clearFocus()
                        onDismiss()
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowBack,
                        contentDescription = localizedLabel("Kembali", "Back"),
                        tint = scheme.onBackground,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                    shape = CircleShape,
                    color = scheme.surfaceContainerHigh,
                    shadowElevation = 0.dp,
                    onClick = { runCatching { focusRequester.requestFocus() } }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )

                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (query.isEmpty()) {
                                Text(
                                    text = placeholder,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = scheme.onSurfaceVariant.copy(alpha = 0.8f),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = query,
                                onValueChange = onQueryChange,
                                singleLine = true,
                                cursorBrush = SolidColor(scheme.primary),
                                textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        focusManager.clearFocus()
                                        keyboardController?.hide()
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(focusRequester)
                            )
                        }

                        AnimatedVisibility(
                            visible = query.isNotEmpty(),
                            enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.8f),
                            exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.8f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(scheme.surfaceContainerLow)
                                    .clickable { onQueryChange("") },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Clear,
                                    contentDescription = localizedLabel("Hapus", "Clear"),
                                    tint = scheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (normalizedQuery.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = scheme.primary.copy(alpha = 0.42f),
                            modifier = Modifier.size(56.dp)
                        )
                        Text(
                            text = localizedLabel("Ketik untuk mencari", "Type to search"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            color = scheme.onSurfaceVariant.copy(alpha = 0.85f)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 4.dp,
                            bottom = 24.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (filteredEntries.isEmpty()) {
                            item(key = "tweaks_search_empty") {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(outerRadius),
                                    color = scheme.surfaceContainerLow,
                                    shadowElevation = 0.dp
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 36.dp, horizontal = 20.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = localizedLabel(
                                                "Tidak ada pengaturan yang cocok",
                                                "No matching tweaks found"
                                            ),
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium,
                                            color = scheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        } else {
                            itemsIndexed(
                                items = filteredEntries,
                                key = { _, entry -> entry.id }
                            ) { index, entry ->
                                ConnectedTweakActionRow(
                                    index = index,
                                    count = filteredEntries.size,
                                    icon = entry.icon,
                                    title = entry.title,
                                    subtitle = entry.subtitle,
                                    enabled = entry.enabled,
                                    onClick = {
                                        keyboardController?.hide()
                                        entry.onClick()
                                    },
                                    modifier = Modifier.animateItem(
                                        fadeInSpec = null,
                                        placementSpec = spring(
                                            dampingRatio = Spring.DampingRatioLowBouncy,
                                            stiffness = Spring.StiffnessLow
                                        ),
                                        fadeOutSpec = null
                                    )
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
private fun TweakBackupToggleRow(
    index: Int,
    count: Int,
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    useGlass: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val shape = connectedContainerShape(index = index, count = count)
    val rowBg = if (useGlass) {
        scheme.surfaceContainerLow.copy(alpha = 0.56f)
    } else {
        scheme.surfaceContainerLow
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(rowBg, shape)
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .alpha(if (enabled) 1f else 0.5f)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TweakSquircleIcon(icon = icon, enabled = enabled)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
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
private fun TweakBackupHubDialog(
    visible: Boolean,
    includeGlobal: Boolean,
    includeApps: Boolean,
    busy: Boolean,
    onIncludeGlobalChange: (Boolean) -> Unit,
    onIncludeAppsChange: (Boolean) -> Unit,
    onStartBackup: () -> Unit,
    onStartRestore: () -> Unit,
    onDismiss: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val blurSettings = LocalGlassBlurSettings.current
    val appHazeState = LocalAppHazeState.current
    val useGlass = blurSettings.enabled && appHazeState != null
    val cardShape = RoundedCornerShape(28.dp)
    val canBackup = !busy && (includeGlobal || includeApps)

    BackHandler(enabled = visible, onBack = onDismiss)

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(220, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(180, easing = FastOutSlowInEasing))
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
                enter = fadeIn(tween(200)) + scaleIn(
                    initialScale = 0.90f,
                    animationSpec = tween(220, easing = FastOutSlowInEasing)
                ),
                exit = fadeOut(tween(150)) + scaleOut(
                    targetScale = 0.90f,
                    animationSpec = tween(170, easing = FastOutSlowInEasing)
                )
            ) {
                Box(
                    modifier = Modifier
                        .widthIn(min = 290.dp, max = 368.dp)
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
                            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = localizedLabel("Cadangkan & Pulihkan", "Backup & Restore"),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = scheme.onSurface
                            )
                            Text(
                                text = localizedLabel(
                                    "Pilih cakupan data lalu cadangkan atau pulihkan file JSON.",
                                    "Choose scope to export or import a JSON preset."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            TweakBackupToggleRow(
                                index = 0,
                                count = 2,
                                icon = Icons.Rounded.Tune,
                                title = localizedLabel("Pengaturan Global", "Global Settings"),
                                subtitle = localizedLabel("Lite Mode, zRAM, Refresh Rate & Renderer", "Lite Mode, zRAM, Refresh Rate & Renderer"),
                                checked = includeGlobal,
                                enabled = !busy,
                                useGlass = useGlass,
                                onCheckedChange = onIncludeGlobalChange
                            )
                            TweakBackupToggleRow(
                                index = 1,
                                count = 2,
                                icon = Icons.Rounded.Apps,
                                title = localizedLabel("Profil Per-Aplikasi", "Per-App Profiles"),
                                subtitle = localizedLabel("Daftar game & setelan tiap aplikasi", "Game list & individual app tweaks"),
                                checked = includeApps,
                                enabled = !busy,
                                useGlass = useGlass,
                                onCheckedChange = onIncludeAppsChange
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = onStartRestore,
                                enabled = !busy,
                                shape = RoundedCornerShape(16.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = localizedLabel("Pulihkan", "Restore"),
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }

                            Button(
                                onClick = onStartBackup,
                                enabled = canBackup,
                                shape = RoundedCornerShape(16.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Upload,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = localizedLabel("Cadangkan", "Backup"),
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = onDismiss, enabled = !busy) {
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
private fun TweakRestoreConfirmDialog(
    preview: LuminaBackupPreview?,
    restoreGlobal: Boolean,
    restoreApps: Boolean,
    busy: Boolean,
    onRestoreGlobalChange: (Boolean) -> Unit,
    onRestoreAppsChange: (Boolean) -> Unit,
    onConfirm: (LuminaBackupPreview) -> Unit,
    onDismiss: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val blurSettings = LocalGlassBlurSettings.current
    val appHazeState = LocalAppHazeState.current
    val useGlass = blurSettings.enabled && appHazeState != null
    val cardShape = RoundedCornerShape(28.dp)
    var lastPreview by remember { mutableStateOf<LuminaBackupPreview?>(null) }
    if (preview != null) {
        lastPreview = preview
    }
    val visible = preview != null

    BackHandler(enabled = visible && !busy, onBack = onDismiss)

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(220, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(180, easing = FastOutSlowInEasing))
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
                visible = visible && lastPreview != null,
                enter = fadeIn(tween(200)) + scaleIn(
                    initialScale = 0.90f,
                    animationSpec = tween(220, easing = FastOutSlowInEasing)
                ),
                exit = fadeOut(tween(150)) + scaleOut(
                    targetScale = 0.90f,
                    animationSpec = tween(170, easing = FastOutSlowInEasing)
                )
            ) {
                val target = lastPreview ?: return@AnimatedVisibility
                val dateLabel = remember(target.exportedAtMs) {
                    if (target.exportedAtMs > 0L) {
                        SimpleDateFormat("dd MMM yyyy · HH:mm", Locale.getDefault()).format(Date(target.exportedAtMs))
                    } else {
                        "-"
                    }
                }
                val canConfirm = !busy && ((restoreGlobal && target.hasGlobal) || (restoreApps && target.hasAppProfiles))

                Box(
                    modifier = Modifier
                        .widthIn(min = 290.dp, max = 368.dp)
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
                            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = localizedLabel("Pulihkan Konfigurasi", "Restore Configuration"),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = scheme.onSurface
                            )
                            Text(
                                text = "${target.deviceModel} · ${target.socModel} · $dateLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (target.isSocMismatch) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = scheme.errorContainer,
                                contentColor = scheme.onErrorContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = localizedLabel(
                                        "SoC berbeda (${target.socModel}). Disarankan hanya pulihkan profil aplikasi.",
                                        "Different SoC (${target.socModel}). Restoring app profiles only is recommended."
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            TweakBackupToggleRow(
                                index = 0,
                                count = 2,
                                icon = Icons.Rounded.Tune,
                                title = localizedLabel("Pengaturan Global", "Global Settings"),
                                subtitle = if (target.hasGlobal) {
                                    localizedLabel("Tersedia di cadangan", "Included in backup")
                                } else {
                                    localizedLabel("Tidak tersedia", "Not included")
                                },
                                checked = restoreGlobal && target.hasGlobal,
                                enabled = target.hasGlobal && !busy,
                                useGlass = useGlass,
                                onCheckedChange = onRestoreGlobalChange
                            )
                            TweakBackupToggleRow(
                                index = 1,
                                count = 2,
                                icon = Icons.Rounded.Apps,
                                title = localizedLabel("Profil Per-Aplikasi", "Per-App Profiles"),
                                subtitle = if (target.hasAppProfiles) {
                                    localizedLabel("${target.appProfileCount} profil aplikasi", "${target.appProfileCount} app profiles")
                                } else {
                                    localizedLabel("Tidak tersedia", "Not included")
                                },
                                checked = restoreApps && target.hasAppProfiles,
                                enabled = target.hasAppProfiles && !busy,
                                useGlass = useGlass,
                                onCheckedChange = onRestoreAppsChange
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = onDismiss, enabled = !busy) {
                                Text(localizedLabel("Batal", "Cancel"))
                            }
                            Button(
                                onClick = { onConfirm(target) },
                                enabled = canConfirm,
                                shape = CircleShape
                            ) {
                                Text(
                                    text = if (busy) localizedLabel("Memulihkan...", "Restoring...") else localizedLabel("Pulihkan", "Restore"),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@file:OptIn(
    androidx.compose.animation.ExperimentalSharedTransitionApi::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalMaterial3Api::class,
)

package com.luminatweaks.ui.screen

import android.os.Build
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.BackEventCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.luminatweaks.BuildConfig
import com.luminatweaks.R
import com.luminatweaks.data.DaemonManager
import com.luminatweaks.gamedeck.GameDeckSettingsScreen
import com.luminatweaks.service.FloatingFpsService
import com.luminatweaks.ui.component.AppOverlayHost
import com.luminatweaks.ui.component.AppOverlayRegistry
import com.luminatweaks.ui.component.LocalAppHazeState
import com.luminatweaks.ui.component.LocalAppOverlayRegistry
import com.luminatweaks.ui.component.LocalAppSharedTransitionScope
import com.luminatweaks.ui.component.LuminaBottomBar
import com.luminatweaks.ui.component.OdometerNumber
import com.luminatweaks.ui.component.RootAppDialog
import com.luminatweaks.ui.component.SharedBoundsAnchor
import com.luminatweaks.ui.component.TouchOriginDialog
import com.luminatweaks.ui.component.bouncyClickable
import com.luminatweaks.ui.component.luminaDialogBoundsTransform
import com.luminatweaks.ui.component.luminaGlassSurface
import com.luminatweaks.ui.component.luminaHazeHeader
import com.luminatweaks.ui.component.pressScale
import com.luminatweaks.ui.theme.ArtworkBannerStyle
import com.luminatweaks.ui.theme.ArtworkMediaSource
import com.luminatweaks.ui.theme.FullBleedArtworkLayer
import com.luminatweaks.ui.theme.LocalCornerRadius
import com.luminatweaks.ui.theme.LocalFloatingNavBar
import com.luminatweaks.ui.theme.LocalGlassBlurSettings
import com.luminatweaks.ui.theme.LocalPageTransition
import com.luminatweaks.ui.theme.LuminaArtworkManager
import com.luminatweaks.ui.theme.LuminaArtworkState
import com.luminatweaks.ui.theme.PageTransition
import com.luminatweaks.ui.theme.rememberLuminaArtworkState
import com.luminatweaks.util.DeviceUtil
import com.luminatweaks.util.RootUtil
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private object HomeArtworkMediaCache {
    var revision: Int = Int.MIN_VALUE
    var media: ArtworkMediaSource? = null
}

enum class ContainerPosition {
    Top, Middle, Bottom, Single
}

@Composable
fun getConnectedContainerShape(
    position: ContainerPosition,
    outerRadius: Dp = LocalCornerRadius.current,
    innerRadius: Dp = if (outerRadius <= 4.dp) outerRadius else 4.dp
): RoundedCornerShape {
    return when (position) {
        ContainerPosition.Top -> RoundedCornerShape(
            topStart = outerRadius,
            topEnd = outerRadius,
            bottomStart = innerRadius,
            bottomEnd = innerRadius
        )
        ContainerPosition.Middle -> RoundedCornerShape(innerRadius)
        ContainerPosition.Bottom -> RoundedCornerShape(
            topStart = innerRadius,
            topEnd = innerRadius,
            bottomStart = outerRadius,
            bottomEnd = outerRadius
        )
        ContainerPosition.Single -> RoundedCornerShape(outerRadius)
    }
}

@Composable
private fun homeLocalizedLabel(id: String, en: String): String {
    val isIndonesian = remember {
        val lang = Locale.getDefault().language.lowercase(Locale.ROOT)
        lang == "in" || lang == "id"
    }
    return if (isIndonesian) id else en
}

@Composable
fun HomeScreen(onOpenSetupWizard: () -> Unit = {}) {
    val context = LocalContext.current
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val tabStateHolder = rememberSaveableStateHolder()

    val onTabSelected: (Int) -> Unit = { index ->
        if (selectedTab != index) {
            selectedTab = index
        }
    }

    var currentSubscreen by rememberSaveable { mutableStateOf<String?>(null) }

    var activeTweaksSubpage by rememberSaveable { mutableStateOf<TweaksSubpage?>(null) }
    var tweaksTargetHz by rememberSaveable { mutableIntStateOf(120) }
    val isAnyOverlayOpen = currentSubscreen != null || activeTweaksSubpage != null

    val unknownLabel = stringResource(R.string.status_unknown)
    val kernelVersion = remember(unknownLabel) { System.getProperty("os.version") ?: unknownLabel }
    val deviceModel = remember { DeviceUtil.getMarketDeviceName(context) }

    var batteryTemp by remember { mutableStateOf(DeviceUtil.getBatteryTemperature(context)) }
    var isChecking by remember { mutableStateOf(true) }
    var daemonPid by remember { mutableStateOf<String?>(null) }
    var isRootGranted by remember { mutableStateOf(true) }
    var isModuleInstalled by remember { mutableStateOf(true) }
    var isRebootRequired by remember { mutableStateOf(false) }
    var currentProfile by remember {
        mutableStateOf(DaemonManager.readCurrentProfile() ?: unknownLabel)
    }
    var showRebootDialog by remember { mutableStateOf(false) }
    var isScreenResumed by remember { mutableStateOf(true) }
    var resumeToken by remember { mutableIntStateOf(0) }

    DisposableEffect(context) {
        val lifecycleOwner = context as? LifecycleOwner
        if (lifecycleOwner == null) {
            onDispose { }
        } else {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> {
                        isScreenResumed = true
                        resumeToken += 1
                    }
                    Lifecycle.Event.ON_PAUSE -> isScreenResumed = false
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
            }
        }
    }

    LaunchedEffect(Unit) {
        preloadSettingsScreenState(context)
    }

    LaunchedEffect(Unit) {
        val rootOk = withContext(Dispatchers.IO) {
            checkHomeRootAccess()
        }
        isRootGranted = rootOk

        if (rootOk) {
            val needsReboot = DaemonManager.isRebootRequired()
            val moduleInstalled = DaemonManager.isModuleInstalled()
            isRebootRequired = needsReboot
            isModuleInstalled = moduleInstalled

            if (needsReboot) {
                showRebootDialog = true
            } else if (moduleInstalled) {
                DaemonManager.startDaemon(context)
            }
        }

        withContext(Dispatchers.IO) {
            val initialTemp = DeviceUtil.getBatteryTemperature(context)
            val initialStatus = if (rootOk) DaemonManager.getStatus() else null

            withContext(Dispatchers.Main) {
                batteryTemp = initialTemp
                daemonPid = initialStatus?.pid
                if (initialStatus?.pid != null) {
                    currentProfile = initialStatus.profile
                }
                isChecking = false
            }
        }
    }

    LaunchedEffect(selectedTab, isScreenResumed, isAnyOverlayOpen, resumeToken) {
        if (selectedTab != 0 || !isScreenResumed || isAnyOverlayOpen) {
            return@LaunchedEffect
        }

        withContext(Dispatchers.IO) {
            while (isActive) {
                val resolved = DaemonManager.readCurrentProfile() ?: unknownLabel
                withContext(Dispatchers.Main) {
                    if (resolved != currentProfile) {
                        currentProfile = resolved
                    }
                }
                delay(200L)
            }
        }
    }

    LaunchedEffect(selectedTab, isScreenResumed, isAnyOverlayOpen, resumeToken) {
        if (selectedTab != 0 || !isScreenResumed || isAnyOverlayOpen) {
            return@LaunchedEffect
        }

        withContext(Dispatchers.IO) {
            var fallbackChecks = 0
            while (isActive) {
                val currentTemp = DeviceUtil.getBatteryTemperature(context)
                val rootOk = checkHomeRootAccess()
                val status = if (rootOk) DaemonManager.getStatus() else null
                val checkFallback = rootOk && status?.pid == null && fallbackChecks % 4 == 0
                fallbackChecks++
                val rebootNeeded = when {
                    !rootOk -> false
                    checkFallback -> DaemonManager.isRebootRequired()
                    status?.pid == null -> isRebootRequired
                    else -> false
                }
                val installed = when {
                    !rootOk -> true
                    checkFallback -> DaemonManager.isModuleInstalled()
                    status?.pid == null -> isModuleInstalled
                    else -> true
                }

                withContext(Dispatchers.Main) {
                    isRootGranted = rootOk
                    batteryTemp = currentTemp
                    daemonPid = status?.pid
                    isRebootRequired = rebootNeeded
                    isModuleInstalled = installed
                }
                delay(5000L)
            }
        }
    }

    val coroutineScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    TouchOriginDialog(
        visible = showRebootDialog,
        onDismiss = { showRebootDialog = false }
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
                text = stringResource(R.string.dialog_reboot_required_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = { showRebootDialog = false }) {
                    Text(
                        text = stringResource(R.string.action_later),
                        fontWeight = FontWeight.Medium
                    )
                }
                TextButton(
                    onClick = {
                        showRebootDialog = false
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

    val isFloating = LocalFloatingNavBar.current

    var isRecheckingRoot by remember { mutableStateOf(false) }

    val recheckRootAction: () -> Unit = {
        if (!isRecheckingRoot && !isChecking) {
            isRecheckingRoot = true
            coroutineScope.launch {
                val rootOk = withContext(Dispatchers.IO) { checkHomeRootAccess() }
                val status = if (rootOk) withContext(Dispatchers.IO) { DaemonManager.getStatus() } else null
                isRootGranted = rootOk
                daemonPid = status?.pid
                if (status?.pid != null) {
                    currentProfile = status.profile
                }
                isRecheckingRoot = false
                if (!rootOk) {
                    onOpenSetupWizard()
                }
            }
        }
    }

    val restartAction: suspend () -> Unit = {
        daemonPid = null
        DaemonManager.restartDaemon(context)
        val updated = DaemonManager.getStatus()
        daemonPid = updated.pid
        if (updated.pid == null) {
            isRebootRequired = DaemonManager.isRebootRequired()
            isModuleInstalled = DaemonManager.isModuleInstalled()
        }
    }

    var overlayConfig by remember { mutableStateOf(FloatingFpsPrefs.load(context)) }
    val homeScope = rememberCoroutineScope()

    val predictiveBackProgress = remember { Animatable(0f) }
    var predictiveBackEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }

    LaunchedEffect(activeTweaksSubpage) {
        if (activeTweaksSubpage != null) {
            predictiveBackProgress.snapTo(0f)
        }
    }

    val hasDepthOverlay = activeTweaksSubpage != null || currentSubscreen != null
    val depthProgress by animateFloatAsState(
        targetValue = if (hasDepthOverlay) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.90f,
            stiffness = 420f
        ),
        label = "tweaksSubpageDepth"
    )
    val backPeek = if (activeTweaksSubpage != null) predictiveBackProgress.value else 0f
    val effectiveDepth = (depthProgress * (1f - backPeek * 0.65f)).coerceIn(0f, 1f)
    val containerDepthScale = 1f - 0.045f * effectiveDepth
    val containerScrimAlpha = 0.28f * effectiveDepth

    PredictiveBackHandler(enabled = activeTweaksSubpage != null) { progress ->
        try {
            progress.collect { backEvent ->
                predictiveBackEdge = backEvent.swipeEdge
                predictiveBackProgress.snapTo(backEvent.progress)
            }
            activeTweaksSubpage = null
        } catch (_: CancellationException) {
            predictiveBackProgress.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.82f,
                    stiffness = 460f
                )
            )
        }
    }

    val appHazeState = remember { HazeState() }
    val overlayRegistry = remember { AppOverlayRegistry() }

    SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
        CompositionLocalProvider(
            LocalAppHazeState provides appHazeState,
            LocalAppOverlayRegistry provides overlayRegistry,
            LocalAppSharedTransitionScope provides this
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                val pagerScaleModifier = Modifier.graphicsLayer {
                    scaleX = containerDepthScale
                    scaleY = containerDepthScale
                }

                if (isFloating) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        LuminaFadeThroughTabHost(
                            selectedTab = selectedTab,
                            stateHolder = tabStateHolder,
                            modifier = Modifier
                                .fillMaxSize()
                                .hazeSource(state = appHazeState)
                                .then(pagerScaleModifier)
                        ) { tab ->
                            when (tab) {
                                0 -> HomeDashboardContent(
                                    isTabActive = selectedTab == 0 && !isAnyOverlayOpen,
                                    batteryTemp = batteryTemp,
                                    daemonPid = daemonPid,
                                    isChecking = isChecking,
                                    isModuleInstalled = isModuleInstalled,
                                    isRebootRequired = isRebootRequired,
                                    currentProfile = currentProfile,
                                    kernelVersion = kernelVersion,
                                    deviceModel = deviceModel,
                                    isRootGranted = isRootGranted,
                                    isRecheckingRoot = isRecheckingRoot,
                                    onRecheckRoot = recheckRootAction,
                                    onOpenSetupWizard = onOpenSetupWizard,
                                    onRequestRebootDialog = { showRebootDialog = true },
                                    onRestartDaemon = restartAction
                                )
                                1 -> AppsScreen()
                                2 -> TweaksScreen(
                                    onOpenSubpage = { subpage, hz ->
                                        if (subpage == TweaksSubpage.FLOATING_HUD) {
                                            overlayConfig = FloatingFpsPrefs.load(context)
                                        }
                                        tweaksTargetHz = hz
                                        activeTweaksSubpage = subpage
                                    }
                                )
                                3 -> SettingsScreen(
                                    onNavigateToAbout = { currentSubscreen = "about" },
                                    onNavigateToPersonalisasi = { currentSubscreen = "personalisasi" },
                                    onNavigateToCompatibility = { currentSubscreen = "compatibility" },
                                    onNavigateToTweaks = { onTabSelected(2) },
                                    onOpenSetupWizard = onOpenSetupWizard
                                )
                            }
                        }

                        val barSpatial = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
                        val barEffects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
                        AnimatedVisibility(
                            visible = !isAnyOverlayOpen,
                            enter = slideInVertically(animationSpec = barSpatial) { it } + fadeIn(animationSpec = barEffects),
                            exit = slideOutVertically(animationSpec = barSpatial) { it } + fadeOut(animationSpec = barEffects),
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                        ) {
                            LuminaBottomBar(
                                selectedTab = selectedTab,
                                onTabSelected = onTabSelected
                            )
                        }
                    }
                } else {
                    Scaffold(
                        contentWindowInsets = WindowInsets(0.dp),
                        bottomBar = {
                            val barSpatial = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
                            val barEffects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
                            AnimatedVisibility(
                                visible = !isAnyOverlayOpen,
                                enter = slideInVertically(animationSpec = barSpatial) { it } + fadeIn(animationSpec = barEffects),
                                exit = slideOutVertically(animationSpec = barSpatial) { it } + fadeOut(animationSpec = barEffects)
                            ) {
                                LuminaBottomBar(
                                    selectedTab = selectedTab,
                                    onTabSelected = onTabSelected
                                )
                            }
                        }
                    ) { innerPadding ->
                        LuminaFadeThroughTabHost(
                            selectedTab = selectedTab,
                            stateHolder = tabStateHolder,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .hazeSource(state = appHazeState)
                                .then(pagerScaleModifier)
                        ) { tab ->
                            when (tab) {
                                0 -> HomeDashboardContent(
                                    isTabActive = selectedTab == 0 && !isAnyOverlayOpen,
                                    batteryTemp = batteryTemp,
                                    daemonPid = daemonPid,
                                    isChecking = isChecking,
                                    isModuleInstalled = isModuleInstalled,
                                    isRebootRequired = isRebootRequired,
                                    currentProfile = currentProfile,
                                    kernelVersion = kernelVersion,
                                    deviceModel = deviceModel,
                                    isRootGranted = isRootGranted,
                                    isRecheckingRoot = isRecheckingRoot,
                                    onRecheckRoot = recheckRootAction,
                                    onOpenSetupWizard = onOpenSetupWizard,
                                    onRequestRebootDialog = { showRebootDialog = true },
                                    onRestartDaemon = restartAction
                                )
                                1 -> AppsScreen()
                                2 -> TweaksScreen(
                                    onOpenSubpage = { subpage, hz ->
                                        if (subpage == TweaksSubpage.FLOATING_HUD) {
                                            overlayConfig = FloatingFpsPrefs.load(context)
                                        }
                                        tweaksTargetHz = hz
                                        activeTweaksSubpage = subpage
                                    }
                                )
                                3 -> SettingsScreen(
                                    onNavigateToAbout = { currentSubscreen = "about" },
                                    onNavigateToPersonalisasi = { currentSubscreen = "personalisasi" },
                                    onNavigateToCompatibility = { currentSubscreen = "compatibility" },
                                    onNavigateToTweaks = { onTabSelected(2) },
                                    onOpenSetupWizard = onOpenSetupWizard
                                )
                            }
                        }
                    }
                }

                if (containerScrimAlpha > 0.005f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(1f)
                            .background(Color.Black.copy(alpha = containerScrimAlpha))
                    )
                }

                AnimatedContent(
                    targetState = activeTweaksSubpage,
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(2f),
                    transitionSpec = {
                        if (targetState != null) {
                            val enterOffset = spring<IntOffset>(dampingRatio = 0.88f, stiffness = 420f)
                            val enterScale = spring<Float>(dampingRatio = 0.88f, stiffness = 420f)
                            val enter = slideInHorizontally(animationSpec = enterOffset) { (it * 0.22f).toInt() } +
                                fadeIn(animationSpec = tween(durationMillis = 175, easing = TabEmphasizedDecelerate)) +
                                scaleIn(initialScale = 0.965f, animationSpec = enterScale)
                            (enter togetherWith ExitTransition.None).using(SizeTransform(clip = false))
                        } else {
                            val exitOffset = spring<IntOffset>(dampingRatio = 0.92f, stiffness = 480f)
                            val exitScale = spring<Float>(dampingRatio = 0.92f, stiffness = 480f)
                            val exit = slideOutHorizontally(animationSpec = exitOffset) { (it * 0.26f).toInt() } +
                                fadeOut(animationSpec = tween(durationMillis = 150, easing = TabEmphasizedAccelerate)) +
                                scaleOut(targetScale = 0.965f, animationSpec = exitScale)
                            (EnterTransition.None togetherWith exit).using(SizeTransform(clip = false))
                        }
                    },
                    contentKey = { it?.key ?: "no_tweaks_subpage" },
                    label = "tweaksSubpageParallaxTransition"
                ) { currentSubpage ->
                    if (currentSubpage != null) {
                        val dragProgress = predictiveBackProgress.value
                        val edgeDir = if (predictiveBackEdge == BackEventCompat.EDGE_LEFT) 1f else -1f
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    if (dragProgress > 0.001f) {
                                        val s = 1f - 0.11f * dragProgress
                                        scaleX = s
                                        scaleY = s
                                        translationX = edgeDir * size.width * 0.08f * dragProgress
                                        shape = RoundedCornerShape((28f * dragProgress).dp)
                                        clip = true
                                    }
                                }
                                .background(MaterialTheme.colorScheme.background)
                        ) {
                            when (currentSubpage) {
                                TweaksSubpage.FLOATING_HUD -> TelemetryOverlayScreen(
                                    config = overlayConfig,
                                    targetHz = tweaksTargetHz,
                                    onConfigChange = { updated ->
                                        val wasEnabled = overlayConfig.enabled
                                        overlayConfig = updated
                                        FloatingFpsPrefs.save(context, updated)
                                        if (updated.enabled && !wasEnabled) {
                                            homeScope.launch {
                                                val granted = FloatingFpsService.ensureOverlayPermission(context)
                                                if (granted) {
                                                    FloatingFpsService.sync(context, updated)
                                                } else {
                                                    val reverted = updated.copy(enabled = false)
                                                    overlayConfig = reverted
                                                    FloatingFpsPrefs.save(context, reverted)
                                                }
                                            }
                                        } else {
                                            FloatingFpsService.sync(context, updated)
                                        }
                                    },
                                    onBack = { activeTweaksSubpage = null }
                                )
                                TweaksSubpage.GAME_BAR -> GameDeckSettingsScreen(
                                    onBack = { activeTweaksSubpage = null }
                                )
                                TweaksSubpage.BENCHMARK -> BenchmarkScreen(
                                    onBack = { activeTweaksSubpage = null }
                                )
                                TweaksSubpage.FAS -> FasScreen(
                                    onBack = { activeTweaksSubpage = null }
                                )
                                TweaksSubpage.HARDWARE -> HardwareDiagnosticScreen(
                                    onBack = { activeTweaksSubpage = null }
                                )
                                TweaksSubpage.BATTERY -> BatteryScreen(
                                    onBack = { activeTweaksSubpage = null }
                                )
                                TweaksSubpage.UTILITY -> UtilityScreen(
                                    onBack = { activeTweaksSubpage = null }
                                )
                            }
                        }
                    }
                }

                AnimatedContent(
                    targetState = currentSubscreen,
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(3f),
                    transitionSpec = {
                        if (targetState != null) {
                            val enterOffset = spring<IntOffset>(dampingRatio = 0.88f, stiffness = 420f)
                            val enterScale = spring<Float>(dampingRatio = 0.88f, stiffness = 420f)
                            val enter = slideInHorizontally(animationSpec = enterOffset) { (it * 0.22f).toInt() } +
                                fadeIn(animationSpec = tween(durationMillis = 175, easing = TabEmphasizedDecelerate)) +
                                scaleIn(initialScale = 0.965f, animationSpec = enterScale)
                            (enter togetherWith ExitTransition.None).using(SizeTransform(clip = false))
                        } else {
                            val exitOffset = spring<IntOffset>(dampingRatio = 0.92f, stiffness = 480f)
                            val exitScale = spring<Float>(dampingRatio = 0.92f, stiffness = 480f)
                            val exit = slideOutHorizontally(animationSpec = exitOffset) { (it * 0.26f).toInt() } +
                                fadeOut(animationSpec = tween(durationMillis = 150, easing = TabEmphasizedAccelerate)) +
                                scaleOut(targetScale = 0.965f, animationSpec = exitScale)
                            (EnterTransition.None togetherWith exit).using(SizeTransform(clip = false))
                        }
                    },
                    contentKey = { it ?: "no_subscreen" },
                    label = "homeSubscreenSharedAxisTransition"
                ) { activeSubscreen ->
                    if (activeSubscreen != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background)
                        ) {
                            when (activeSubscreen) {
                                "personalisasi" -> PersonalisasiScreen(
                                    onBackClick = { currentSubscreen = null }
                                )
                                "compatibility" -> CompatibilityScreen(
                                    onBackClick = { currentSubscreen = null }
                                )
                                "about" -> AboutScreen(
                                    onBackClick = { currentSubscreen = null }
                                )
                            }
                        }
                    }
                }

                AppOverlayHost(
                    registry = overlayRegistry,
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(10f)
                )
            }
        }
    }
}

private val TabEmphasizedAccelerate = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)
private val TabEmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)

@Composable
internal fun LuminaFadeThroughTabHost(
    selectedTab: Int,
    stateHolder: SaveableStateHolder,
    modifier: Modifier = Modifier,
    pageContent: @Composable (Int) -> Unit
) {
    AnimatedContent(
        targetState = selectedTab,
        modifier = modifier,
        transitionSpec = {
            val enterSpringFloat = spring<Float>(dampingRatio = 0.88f, stiffness = 520f)
            val enterSpringOffset = spring<IntOffset>(dampingRatio = 0.88f, stiffness = 520f)
            val enter = fadeIn(
                animationSpec = tween(
                    durationMillis = 210,
                    delayMillis = 35,
                    easing = TabEmphasizedDecelerate
                )
            ) + scaleIn(
                initialScale = 0.968f,
                animationSpec = enterSpringFloat
            ) + slideInVertically(
                animationSpec = enterSpringOffset
            ) { (it * 0.018f).toInt() }

            val exit = fadeOut(
                animationSpec = tween(
                    durationMillis = 95,
                    easing = TabEmphasizedAccelerate
                )
            ) + scaleOut(
                targetScale = 0.975f,
                animationSpec = tween(
                    durationMillis = 105,
                    easing = TabEmphasizedAccelerate
                )
            )

            (enter togetherWith exit).apply {
                targetContentZIndex = 1f
            }.using(SizeTransform(clip = false))
        },
        contentKey = { it },
        label = "homeFadeThroughTabTransition"
    ) { tab ->
        stateHolder.SaveableStateProvider(key = tab) {
            Box(modifier = Modifier.fillMaxSize()) {
                pageContent(tab)
            }
        }
    }
}

@Composable
internal fun LuminaTabTransition(
    selectedTab: Int,
    modifier: Modifier = Modifier,
    content: @Composable (Int) -> Unit
) {
    val pageTransition = LocalPageTransition.current
    val spatialOffset = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val spatialFloat = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val effectsFloat = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

    AnimatedContent(
        targetState = selectedTab,
        modifier = modifier,
        transitionSpec = {
            val forward = targetState > initialState
            val transform = when (pageTransition) {
                PageTransition.Vertical -> {
                    (slideInVertically(animationSpec = spatialOffset) { h ->
                        if (forward) (h * 0.06f).toInt() else -(h * 0.06f).toInt()
                    } + fadeIn(animationSpec = effectsFloat)) togetherWith
                        (slideOutVertically(animationSpec = spatialOffset) { h ->
                            if (forward) -(h * 0.06f).toInt() else (h * 0.06f).toInt()
                        } + fadeOut(animationSpec = effectsFloat))
                }
                PageTransition.Horizontal -> {
                    (slideInHorizontally(animationSpec = spatialOffset) { w ->
                        if (forward) (w * 0.14f).toInt() else -(w * 0.14f).toInt()
                    } + fadeIn(animationSpec = effectsFloat)) togetherWith
                        (slideOutHorizontally(animationSpec = spatialOffset) { w ->
                            if (forward) -(w * 0.14f).toInt() else (w * 0.14f).toInt()
                        } + fadeOut(animationSpec = effectsFloat))
                }
                PageTransition.CrossAxis -> {
                    (slideInHorizontally(animationSpec = spatialOffset) { w ->
                        if (forward) (w * 0.08f).toInt() else -(w * 0.08f).toInt()
                    } + fadeIn(animationSpec = effectsFloat) + scaleIn(
                        initialScale = 0.975f,
                        animationSpec = spatialFloat
                    )) togetherWith
                        (slideOutHorizontally(animationSpec = spatialOffset) { w ->
                            if (forward) -(w * 0.08f).toInt() else (w * 0.08f).toInt()
                        } + fadeOut(animationSpec = effectsFloat) + scaleOut(
                            targetScale = 0.975f,
                            animationSpec = spatialFloat
                        ))
                }
            }
            transform.using(SizeTransform(clip = false))
        },
        label = "mainTabTransition"
    ) { tab ->
        content(tab)
    }
}

@Composable
internal fun <T> LuminaDrillTransition(
    targetState: T,
    isForward: (initial: T, target: T) -> Boolean,
    modifier: Modifier = Modifier,
    contentKey: (T) -> Any = { it ?: "root_state" },
    content: @Composable (T) -> Unit
) {
    val backgroundColor = MaterialTheme.colorScheme.background

    AnimatedContent(
        targetState = targetState,
        modifier = modifier.background(backgroundColor),
        contentKey = contentKey,
        transitionSpec = {
            if (isForward(initialState, targetState)) {
                val enterOffset = spring<IntOffset>(dampingRatio = 0.88f, stiffness = 420f)
                val enterScale = spring<Float>(dampingRatio = 0.88f, stiffness = 420f)
                val enter = slideInHorizontally(animationSpec = enterOffset) { (it * 0.22f).toInt() } +
                    scaleIn(initialScale = 0.965f, animationSpec = enterScale) +
                    fadeIn(animationSpec = tween(durationMillis = 180, easing = TabEmphasizedDecelerate))
                val exit = slideOutHorizontally(animationSpec = enterOffset) { -(it * 0.10f).toInt() } +
                    scaleOut(targetScale = 0.955f, animationSpec = enterScale) +
                    fadeOut(animationSpec = tween(durationMillis = 200, easing = TabEmphasizedAccelerate))
                (enter togetherWith exit).apply {
                    targetContentZIndex = 1f
                }.using(SizeTransform(clip = false))
            } else {
                val exitOffset = spring<IntOffset>(dampingRatio = 0.92f, stiffness = 480f)
                val exitScale = spring<Float>(dampingRatio = 0.92f, stiffness = 480f)
                val enter = slideInHorizontally(animationSpec = exitOffset) { -(it * 0.10f).toInt() } +
                    scaleIn(initialScale = 0.955f, animationSpec = exitScale) +
                    fadeIn(animationSpec = tween(durationMillis = 200, easing = TabEmphasizedDecelerate))
                val exit = slideOutHorizontally(animationSpec = exitOffset) { (it * 0.26f).toInt() } +
                    scaleOut(targetScale = 0.965f, animationSpec = exitScale) +
                    fadeOut(animationSpec = tween(durationMillis = 155, easing = TabEmphasizedAccelerate))
                (enter togetherWith exit).apply {
                    targetContentZIndex = -1f
                }.using(SizeTransform(clip = false))
            }
        },
        label = "subscreenDrillTransition"
    ) { state ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(backgroundColor)
        ) {
            content(state)
        }
    }
}

@Composable
fun HomeDashboardContent(
    isTabActive: Boolean = true,
    batteryTemp: String,
    daemonPid: String?,
    isChecking: Boolean = false,
    isModuleInstalled: Boolean = true,
    isRebootRequired: Boolean = false,
    currentProfile: String,
    kernelVersion: String,
    deviceModel: String,
    isRootGranted: Boolean = true,
    isRecheckingRoot: Boolean = false,
    onRecheckRoot: () -> Unit = {},
    selinuxStatus: String = "",
    onOpenSetupWizard: () -> Unit = {},
    onRequestRebootDialog: () -> Unit,
    onRestartDaemon: suspend () -> Unit,
    onNavigateToPersonalisasi: () -> Unit = {}
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val uriHandler = LocalUriHandler.current
    val scheme = MaterialTheme.colorScheme
    var isRestarting by remember { mutableStateOf(false) }
    var showPowerDialog by remember { mutableStateOf(false) }
    val isRunning = daemonPid != null

    val artworkState = rememberLuminaArtworkState()
    var headerMedia by remember(artworkState.revision, artworkState.enabled) {
        mutableStateOf(
            if (artworkState.enabled && HomeArtworkMediaCache.revision == artworkState.revision) {
                HomeArtworkMediaCache.media
            } else {
                null
            }
        )
    }

    LaunchedEffect(artworkState.revision, artworkState.enabled) {
        if (!artworkState.enabled) {
            HomeArtworkMediaCache.revision = artworkState.revision
            HomeArtworkMediaCache.media = null
            headerMedia = null
        } else if (HomeArtworkMediaCache.revision != artworkState.revision || headerMedia == null) {
            val loaded = withContext(Dispatchers.IO) {
                LuminaArtworkManager.loadMediaSource(context)
            }
            HomeArtworkMediaCache.revision = artworkState.revision
            HomeArtworkMediaCache.media = loaded
            headerMedia = loaded
        }
    }

    val socModel = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MODEL.takeIf { it.isNotBlank() && it != Build.UNKNOWN }
        } else {
            null
        } ?: Build.HARDWARE
    }

    val restartScope = rememberCoroutineScope()
    val launchRestart: () -> Unit = {
        if (!isRestarting) {
            isRestarting = true
            Toast.makeText(context, context.getString(R.string.toast_restarting_service), Toast.LENGTH_SHORT).show()
            restartScope.launch {
                onRestartDaemon()
                isRestarting = false
            }
        }
    }

    var activePowerSharedKey by remember { mutableStateOf<String?>(null) }

    RootAppDialog(key = "home_power_dialog") {
        PowerMenuMorphDialog(
            visible = showPowerDialog,
            sharedKey = activePowerSharedKey,
            onDismiss = { showPowerDialog = false },
            onReboot = {
                showPowerDialog = false
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                Toast.makeText(context, context.getString(R.string.toast_rebooting_device), Toast.LENGTH_SHORT).show()
                restartScope.launch { rootReboot("") }
            },
            onRecovery = {
                showPowerDialog = false
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                Toast.makeText(context, context.getString(R.string.toast_rebooting_recovery), Toast.LENGTH_SHORT).show()
                restartScope.launch { rootReboot("recovery") }
            },
            onRestartService = {
                showPowerDialog = false
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                launchRestart()
            }
        )
    }

    val isFloating = LocalFloatingNavBar.current
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomPadding = if (isFloating) 112.dp + navInset else 28.dp + navInset
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val hazeState = remember { HazeState() }
    val listState = rememberLazyListState()
    val hasBackdropArtwork = artworkState.enabled && artworkState.hasImage && artworkState.bannerStyle == ArtworkBannerStyle.Backdrop
    val hasCardArtwork = artworkState.enabled && artworkState.hasImage && artworkState.bannerStyle == ArtworkBannerStyle.Card

    var prevHasCardArtwork by rememberSaveable { mutableStateOf(hasCardArtwork) }
    LaunchedEffect(hasCardArtwork) {
        if (hasCardArtwork && !prevHasCardArtwork) {
            listState.scrollToItem(0)
            scrollBehavior.state.heightOffset = 0f
        }
        prevHasCardArtwork = hasCardArtwork
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0.dp),
        topBar = {
            Box(modifier = Modifier.fillMaxWidth()) {
                if (!hasBackdropArtwork) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .luminaHazeHeader(
                                hazeState = hazeState,
                                surfaceColor = scheme.background,
                                overlappedFraction = scrollBehavior.state.overlappedFraction
                            )
                    )
                }
                LargeFlexibleTopAppBar(
                    title = {
                        Text(
                            text = "LuminaTweaks",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                activePowerSharedKey = null
                                showPowerDialog = true
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PowerSettingsNew,
                                contentDescription = stringResource(R.string.power_menu_title),
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background)
                .then(
                    if (!hasBackdropArtwork) {
                        Modifier.hazeSource(state = hazeState)
                    } else {
                        Modifier
                    }
                )
        ) {
            if (hasBackdropArtwork && headerMedia != null) {
                HomeHeaderArtworkBackdrop(
                    media = headerMedia!!,
                    artwork = artworkState,
                    surfaceColor = scheme.background,
                    isPlaying = isTabActive
                )
            }

            val outerRadius = LocalCornerRadius.current
            val innerRadius = if (outerRadius <= 8.dp) outerRadius else 8.dp

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = innerPadding.calculateTopPadding() + 12.dp,
                    bottom = bottomPadding,
                    start = 16.dp,
                    end = 16.dp
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (hasCardArtwork) {
                    item(key = "hero_card_banner") {
                        HomeCardBannerArtwork(
                            media = headerMedia,
                            artwork = artworkState,
                            isPlaying = isTabActive
                        )
                    }
                }

                item(key = "hero_status_strip") {
                    val stripShape = RoundedCornerShape(outerRadius)
                    val daemonTileVisible = !(showPowerDialog && activePowerSharedKey == "home_shared_power")
                    Box(modifier = Modifier.fillMaxWidth()) {
                        SharedBoundsAnchor(
                            visible = daemonTileVisible,
                            sharedKey = "home_shared_power",
                            shape = stripShape,
                            modifier = Modifier.matchParentSize()
                        )
                        DaemonStatusStrip(
                            shape = stripShape,
                            isChecking = isChecking,
                            isRestarting = isRestarting,
                            isRunning = isRunning,
                            isRootGranted = isRootGranted,
                            isModuleInstalled = isModuleInstalled,
                            isRebootRequired = isRebootRequired,
                            daemonPid = daemonPid,
                            profileName = currentProfile,
                            onClick = {
                                when {
                                    isChecking || isRestarting -> Unit
                                    !isRootGranted -> onOpenSetupWizard()
                                    isRunning -> {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        activePowerSharedKey = "home_shared_power"
                                        showPowerDialog = true
                                    }
                                    isRebootRequired -> onRequestRebootDialog()
                                    else -> launchRestart()
                                }
                            }
                        )
                    }
                }

                item(key = "telemetry_connected_group") {
                    HomeDualStatusCard(
                        batteryTemp = batteryTemp,
                        isChecking = isChecking,
                        isRecheckingRoot = isRecheckingRoot,
                        isRootGranted = isRootGranted,
                        outerRadius = outerRadius,
                        onRecheckRoot = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onRecheckRoot()
                        }
                    )
                }

                item(key = "device_specs_group") {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        DeviceSpecsCard(
                            shape = getConnectedContainerShape(
                                position = ContainerPosition.Top,
                                outerRadius = outerRadius,
                                innerRadius = innerRadius
                            ),
                            deviceLabel = homeLocalizedLabel("Model perangkat", "Device model"),
                            deviceValue = deviceModel,
                            socLabel = "SoC",
                            socValue = socModel,
                            kernelLabel = homeLocalizedLabel("Versi kernel", "Kernel version"),
                            kernelValue = kernelVersion,
                            managerLabel = homeLocalizedLabel("Versi manajer", "Manager version"),
                            managerValue = stringResource(
                                R.string.home_version_release_format,
                                BuildConfig.VERSION_NAME.removeSuffix(".0")
                            )
                        )

                        UptimeConnectedRow(
                            shape = getConnectedContainerShape(
                                position = ContainerPosition.Bottom,
                                outerRadius = outerRadius,
                                innerRadius = innerRadius
                            )
                        )
                    }
                }

                item(key = "community_links_group") {
                    val telegramDesc = homeLocalizedLabel(
                        "Rilis terbaru, changelog & diskusi komunitas LuminaTweaks",
                        "Latest releases, changelogs & LuminaTweaks community"
                    )
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        HomeLinkActionRow(
                            position = ContainerPosition.Top,
                            icon = Icons.Rounded.Send,
                            iconTint = scheme.primary,
                            title = homeLocalizedLabel("Channel Telegram", "Telegram Channel"),
                            subtitle = telegramDesc,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                uriHandler.openUri("https://t.me/LuminaArchID")
                            }
                        )

                        HomeLinkActionRow(
                            position = ContainerPosition.Middle,
                            icon = Icons.Rounded.Favorite,
                            iconTint = scheme.tertiary,
                            title = stringResource(R.string.home_support_us),
                            subtitle = homeLocalizedLabel("Dukung proyek", "Support project"),
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                uriHandler.openUri("https://sociabuzz.com/kimal404")
                            }
                        )

                        HomeLinkActionRow(
                            position = ContainerPosition.Bottom,
                            icon = Icons.Rounded.MenuBook,
                            iconTint = scheme.primary,
                            title = homeLocalizedLabel("Dokumentasi", "Documentation"),
                            subtitle = homeLocalizedLabel("Panduan & GitHub", "Guides & GitHub"),
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                uriHandler.openUri("https://github.com/kimal404/LuminaTweaks")
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeCardBannerArtwork(
    media: ArtworkMediaSource?,
    artwork: LuminaArtworkState,
    isPlaying: Boolean = true
) {
    val scheme = MaterialTheme.colorScheme
    val cardHeight = (artwork.bannerHeightDp * 0.68f).coerceIn(132f, 248f).dp
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(cardHeight)
            .clip(RoundedCornerShape(LocalCornerRadius.current))
            .background(scheme.surfaceContainerLow)
            .clipToBounds()
    ) {
        if (media != null) {
            FullBleedArtworkLayer(
                media = media,
                effectiveAlpha = artwork.alpha.coerceIn(0.15f, 1f),
                offsetX = artwork.offsetX,
                offsetY = artwork.offsetY,
                zoom = artwork.zoom,
                rotationDegrees = artwork.rotationDegrees,
                flipHorizontal = artwork.flipHorizontal,
                flipVertical = artwork.flipVertical,
                blurDp = artwork.blurDp,
                isPlaying = isPlaying,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun HomeHeaderArtworkBackdrop(
    media: ArtworkMediaSource,
    artwork: LuminaArtworkState,
    surfaceColor: Color,
    isPlaying: Boolean = true
) {
    val isDark = surfaceColor.luminance() < 0.5f
    val effectiveAlpha = if (isDark) artwork.alpha * 0.88f else artwork.alpha
    val fade = artwork.fadeStrength.coerceIn(0.2f, 1.0f)

    val clearStop = (0.48f - fade * 0.28f).coerceIn(0.15f, 0.45f)
    val midStop = (0.78f - fade * 0.20f).coerceIn(clearStop + 0.12f, 0.76f)
    val endStop = (0.98f - fade * 0.10f).coerceIn(midStop + 0.10f, 0.98f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(artwork.bannerHeightDp.dp)
            .clipToBounds()
    ) {
        FullBleedArtworkLayer(
            media = media,
            effectiveAlpha = effectiveAlpha,
            offsetX = artwork.offsetX,
            offsetY = artwork.offsetY,
            zoom = artwork.zoom,
            rotationDegrees = artwork.rotationDegrees,
            flipHorizontal = artwork.flipHorizontal,
            flipVertical = artwork.flipVertical,
            blurDp = artwork.blurDp,
            isPlaying = isPlaying,
            modifier = Modifier.fillMaxSize()
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to surfaceColor.copy(alpha = 0.32f),
                        clearStop to Color.Transparent,
                        midStop to surfaceColor.copy(alpha = 0.58f),
                        endStop to surfaceColor.copy(alpha = 0.94f),
                        1.0f to surfaceColor
                    )
                )
        )
    }
}

@Composable
private fun DaemonStatusStrip(
    shape: RoundedCornerShape,
    isChecking: Boolean,
    isRestarting: Boolean,
    isRunning: Boolean,
    isRootGranted: Boolean,
    isModuleInstalled: Boolean,
    isRebootRequired: Boolean,
    daemonPid: String?,
    profileName: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val isAlive = isRunning && !isRestarting && isRootGranted
    val interactionSource = remember { MutableInteractionSource() }
    val containerColor by animateColorAsState(
        targetValue = when {
            isChecking || isRestarting -> scheme.surfaceContainerHighest
            !isRootGranted -> scheme.errorContainer
            isAlive -> scheme.primaryContainer
            isRebootRequired -> scheme.tertiaryContainer
            else -> scheme.errorContainer
        },
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "daemonStripContainer"
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            isChecking || isRestarting -> scheme.onSurfaceVariant
            !isRootGranted -> scheme.onErrorContainer
            isAlive -> scheme.onPrimaryContainer
            isRebootRequired -> scheme.onTertiaryContainer
            else -> scheme.onErrorContainer
        },
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "daemonStripContent"
    )
    val statusText = when {
        isChecking -> homeLocalizedLabel("Memeriksa", "Checking")
        isRestarting -> homeLocalizedLabel("Memulai", "Starting")
        !isRootGranted -> homeLocalizedLabel("Butuh Akses Root", "Root Required")
        isAlive -> homeLocalizedLabel("Aktif", "Active")
        isRebootRequired -> stringResource(R.string.dialog_reboot_required_title)
        !isModuleInstalled -> stringResource(R.string.home_core_module_inactive)
        else -> homeLocalizedLabel("Tidak Aktif", "Inactive")
    }
    val cleanPid = daemonPid?.takeIf { it.all(Char::isDigit) }
    val statusSubtitle = when {
        !isRootGranted -> homeLocalizedLabel("Ketuk untuk beri izin root", "Tap to grant root access")
        isAlive && cleanPid != null -> "PID: $cleanPid"
        else -> homeLocalizedLabel("Ketuk untuk kelola", "Tap to manage")
    }

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = shape,
        color = containerColor,
        contentColor = contentColor,
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .then(pressScale(interactionSource, 0.98f))
            .animateContentSize(animationSpec = spring())
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(contentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                when {
                    isChecking || isRestarting -> CircularWavyProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = contentColor,
                        trackColor = contentColor.copy(alpha = 0.24f)
                    )
                    isAlive -> Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(26.dp)
                    )
                    isRebootRequired -> Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(26.dp)
                    )
                    !isRootGranted || !isModuleInstalled -> Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(26.dp)
                    )
                    else -> Icon(
                        imageVector = Icons.Rounded.HourglassEmpty,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = statusSubtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Medium,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = contentColor.copy(alpha = 0.80f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                shape = CircleShape,
                color = contentColor.copy(alpha = 0.14f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Speed,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    AnimatedContent(
                        targetState = profileName,
                        transitionSpec = {
                            (fadeIn(animationSpec = tween(180)) + slideInVertically { it / 3 }) togetherWith
                                (fadeOut(animationSpec = tween(140)) + slideOutVertically { -it / 3 })
                        },
                        label = "activeProfilePillTransition"
                    ) { targetProfile ->
                        Text(
                            text = targetProfile,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            ),
                            color = contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeDualStatusCard(
    batteryTemp: String,
    isChecking: Boolean,
    isRecheckingRoot: Boolean,
    isRootGranted: Boolean,
    outerRadius: Dp,
    onRecheckRoot: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        TempCompactCard(
            batteryTemp = batteryTemp,
            outerRadius = outerRadius,
            modifier = Modifier.weight(1f)
        )
        RootCompactCard(
            granted = isRootGranted,
            checking = isChecking || isRecheckingRoot,
            outerRadius = outerRadius,
            onRecheck = onRecheckRoot,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun TempCompactCard(
    batteryTemp: String,
    outerRadius: Dp,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val tempC = remember(batteryTemp) {
        val normalized = batteryTemp.replace(',', '.')
        Regex("-?\\d+(\\.\\d+)?").find(normalized)?.value?.toFloatOrNull() ?: 35f
    }
    val tier = when {
        tempC >= 45f -> 2
        tempC >= 40f -> 1
        else -> 0
    }
    val tileBg by animateColorAsState(
        targetValue = when (tier) {
            2 -> scheme.errorContainer
            1 -> scheme.tertiaryContainer
            else -> scheme.primaryContainer
        },
        animationSpec = tween(260),
        label = "tempTileBg"
    )
    val tileFg by animateColorAsState(
        targetValue = when (tier) {
            2 -> scheme.onErrorContainer
            1 -> scheme.onTertiaryContainer
            else -> scheme.onPrimaryContainer
        },
        animationSpec = tween(260),
        label = "tempTileFg"
    )
    val status = when (tier) {
        2 -> homeLocalizedLabel("Panas", "Hot")
        1 -> homeLocalizedLabel("Hangat", "Warm")
        else -> homeLocalizedLabel("Normal", "Normal")
    }
    val loadTarget = ((tempC - 25f) / 25f).coerceIn(0.08f, 1f)
    val animatedLoad by animateFloatAsState(
        targetValue = loadTarget,
        animationSpec = spring(stiffness = 300f),
        label = "tempWavyLoad"
    )
    val innerCorner = (outerRadius - 6.dp).coerceAtLeast(14.dp)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(outerRadius))
            .background(scheme.surfaceContainerLow)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .clip(RoundedCornerShape(innerCorner))
                .background(tileBg)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Thermostat,
                    contentDescription = null,
                    tint = tileFg.copy(alpha = 0.85f),
                    modifier = Modifier.size(16.dp)
                )
                Surface(shape = CircleShape, color = tileFg.copy(alpha = 0.16f)) {
                    Text(
                        text = status,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        color = tileFg,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            OdometerNumber(
                value = batteryTemp,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.ExtraBold
                ),
                color = tileFg
            )
            LinearWavyProgressIndicator(
                progress = { animatedLoad },
                color = tileFg,
                trackColor = tileFg.copy(alpha = 0.25f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
            )
        }
        Column(
            modifier = Modifier.padding(start = 4.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = homeLocalizedLabel("Suhu", "Thermal"),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = homeLocalizedLabel("Baterai · aman < 45°C", "Battery · safe < 45°C"),
                style = MaterialTheme.typography.labelMedium.copy(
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
private fun RootCompactCard(
    granted: Boolean,
    checking: Boolean,
    outerRadius: Dp,
    onRecheck: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val tileBg by animateColorAsState(
        targetValue = when {
            checking -> scheme.surfaceContainerHighest
            granted -> scheme.primaryContainer
            else -> scheme.errorContainer
        },
        animationSpec = tween(260),
        label = "rootTileBg"
    )
    val tileFg by animateColorAsState(
        targetValue = when {
            checking -> scheme.onSurfaceVariant
            granted -> scheme.onPrimaryContainer
            else -> scheme.onErrorContainer
        },
        animationSpec = tween(260),
        label = "rootTileFg"
    )
    val statusColor by animateColorAsState(
        targetValue = when {
            checking -> scheme.onSurfaceVariant
            granted -> scheme.primary
            else -> scheme.error
        },
        animationSpec = tween(260),
        label = "rootStatusColor"
    )
    val innerCorner = (outerRadius - 6.dp).coerceAtLeast(14.dp)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(outerRadius))
            .background(scheme.surfaceContainerLow)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .clip(RoundedCornerShape(innerCorner))
                .background(tileBg)
                .then(pressScale(interactionSource, 0.97f, !checking))
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = !checking,
                    onClick = onRecheck
                )
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            if (checking) {
                CircularWavyProgressIndicator(
                    color = tileFg,
                    trackColor = tileFg.copy(alpha = 0.24f),
                    modifier = Modifier.align(Alignment.Center)
                )
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(tileFg.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (granted) Icons.Rounded.Check else Icons.Rounded.Close,
                                contentDescription = null,
                                tint = tileFg,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Text(
                            text = if (granted) "GRANTED" else "DENIED",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            ),
                            color = tileFg,
                            maxLines = 1
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = if (granted) "UID 0" else "No Root",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            ),
                            color = tileFg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = homeLocalizedLabel("Ketuk cek ulang", "Tap to recheck"),
                            style = MaterialTheme.typography.labelSmall.copy(
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            ),
                            color = tileFg.copy(alpha = 0.75f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        Column(
            modifier = Modifier.padding(start = 4.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = homeLocalizedLabel("Akses Root", "Root Access"),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = when {
                    checking -> homeLocalizedLabel("Memeriksa...", "Checking...")
                    granted -> homeLocalizedLabel("Diizinkan", "Granted")
                    else -> homeLocalizedLabel("Ditolak", "Denied")
                },
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Medium,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = statusColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun UptimeConnectedRow(
    shape: RoundedCornerShape,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    var uptimeText by remember { mutableStateOf(formatHomeUptime()) }
    LaunchedEffect(Unit) {
        while (isActive) {
            uptimeText = formatHomeUptime()
            delay(1000L)
        }
    }
    val pulseTransition = rememberInfiniteTransition(label = "uptimePulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "uptimePulseAlpha"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceContainerLow)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        HomeSquircleIcon(
            icon = Icons.Rounded.Schedule,
            tint = scheme.secondary,
            containerColor = scheme.secondary.copy(alpha = 0.14f),
            size = 40.dp,
            cornerRadius = 12.dp,
            iconSize = 20.dp
        )
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(scheme.secondary.copy(alpha = pulseAlpha))
            )
            Text(
                text = homeLocalizedLabel("Waktu aktif", "Device uptime"),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.Medium,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        OdometerNumber(
            value = uptimeText,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold
            ),
            color = scheme.onSurface
        )
    }
}

@Composable
private fun HomeLinkActionRow(
    position: ContainerPosition,
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String? = null,
    subtitleContent: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val outer = LocalCornerRadius.current
    val inner = if (outer <= 8.dp) outer else 8.dp
    val shape = getConnectedContainerShape(
        position = position,
        outerRadius = outer,
        innerRadius = inner
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(pressScale(interactionSource, 0.98f))
            .clip(shape)
            .background(scheme.surfaceContainerLow)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        HomeSquircleIcon(
            icon = icon,
            tint = iconTint,
            containerColor = iconTint.copy(alpha = 0.14f),
            size = 42.dp,
            cornerRadius = 14.dp,
            iconSize = 22.dp
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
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
            if (subtitleContent != null) {
                subtitleContent()
            } else if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun DeviceSpecsCard(
    shape: RoundedCornerShape,
    deviceLabel: String,
    deviceValue: String,
    socLabel: String,
    socValue: String,
    kernelLabel: String,
    kernelValue: String,
    managerLabel: String,
    managerValue: String
) {
    val scheme = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceContainerLow)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        HomeSpecRow(
            label = deviceLabel,
            value = deviceValue,
            icon = Icons.Rounded.Smartphone
        )
        HomeSpecRow(
            label = socLabel,
            value = socValue,
            icon = Icons.Rounded.Memory
        )
        HomeSpecRow(
            label = kernelLabel,
            value = kernelValue,
            icon = Icons.Rounded.DeveloperBoard
        )
        HomeSpecRow(
            label = managerLabel,
            value = managerValue,
            icon = Icons.Rounded.Tag
        )
    }
}

@Composable
private fun HomeSpecRow(
    label: String,
    value: String,
    icon: ImageVector
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        HomeSquircleIcon(
            icon = icon,
            tint = scheme.primary,
            containerColor = scheme.primary.copy(alpha = 0.14f),
            size = 40.dp,
            cornerRadius = 12.dp,
            iconSize = 20.dp
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Medium,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private suspend fun checkHomeRootAccess(): Boolean {
    if (runCatching { RootUtil.checkRootAccess() }.getOrDefault(false)) {
        return true
    }
    return runCatching {
        val process = ProcessBuilder("su", "-c", "id")
            .redirectErrorStream(true)
            .start()
        val output = process.inputStream.bufferedReader().use { it.readText() }
        val exitCode = process.waitFor()
        exitCode == 0 && output.contains("uid=0")
    }.getOrDefault(false)
}

private fun formatHomeUptime(): String {
    val totalSec = (SystemClock.elapsedRealtime() / 1000L).coerceAtLeast(0L)
    val hours = totalSec / 3600L
    val minutes = (totalSec % 3600L) / 60L
    val seconds = totalSec % 60L
    return "${hours}h ${minutes}m ${seconds}s"
}

private suspend fun rootReboot(mode: String) {
    RootUtil.rebootDevice(mode)
}

@Composable
private fun PowerMenuMorphDialog(
    visible: Boolean,
    sharedKey: String?,
    onDismiss: () -> Unit,
    onReboot: () -> Unit,
    onRecovery: () -> Unit,
    onRestartService: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val blurSettings = LocalGlassBlurSettings.current
    val appHazeState = LocalAppHazeState.current
    val sharedScope = LocalAppSharedTransitionScope.current
    val useSharedBounds = sharedScope != null && sharedKey != null
    val useGlass = blurSettings.enabled && appHazeState != null
    val cardShape = RoundedCornerShape(28.dp)

    val rowFillColor = if (useGlass) {
        scheme.surfaceContainerLow.copy(alpha = 0.56f)
    } else {
        scheme.surfaceContainerLow
    }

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
                            text = stringResource(R.string.power_menu_title),
                            style = MaterialTheme.typography.titleLargeEmphasized,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            PowerActionRow(
                                index = 0,
                                count = 3,
                                icon = Icons.Rounded.Refresh,
                                title = stringResource(R.string.power_action_reboot),
                                containerColor = rowFillColor,
                                onClick = onReboot
                            )
                            PowerActionRow(
                                index = 1,
                                count = 3,
                                icon = Icons.Rounded.Memory,
                                title = stringResource(R.string.power_action_recovery),
                                containerColor = rowFillColor,
                                onClick = onRecovery
                            )
                            PowerActionRow(
                                index = 2,
                                count = 3,
                                icon = Icons.Rounded.PowerSettingsNew,
                                title = stringResource(R.string.power_action_restart_service),
                                containerColor = rowFillColor,
                                onClick = onRestartService
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = onDismiss) {
                                Text(
                                    text = homeLocalizedLabel("Tutup", "Close"),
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
private fun HomeSquircleIcon(
    icon: ImageVector,
    tint: Color = MaterialTheme.colorScheme.primary,
    containerColor: Color = tint.copy(alpha = 0.14f),
    size: Dp = 38.dp,
    cornerRadius: Dp = 12.dp,
    iconSize: Dp = 20.dp
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
private fun PowerActionRow(
    index: Int,
    count: Int,
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressScaleModifier = pressScale(interactionSource, 0.98f)
    val shape = connectedContainerShape(
        index = index,
        count = count,
        outerRadius = 20.dp,
        innerRadius = 4.dp
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(pressScaleModifier)
            .clip(shape)
            .background(containerColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HomeSquircleIcon(
            icon = icon,
            size = 36.dp,
            cornerRadius = 10.dp,
            iconSize = 18.dp
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
fun ConnectedCardRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    position: ContainerPosition,
    modifier: Modifier = Modifier,
    iconContainer: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
    iconTint: Color = MaterialTheme.colorScheme.primary
) {
    val outer = LocalCornerRadius.current
    val inner = if (outer <= 4.dp) outer else 4.dp
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(getConnectedContainerShape(position, outerRadius = outer, innerRadius = inner))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.padding(end = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            HomeSquircleIcon(icon = icon, tint = iconTint, containerColor = iconContainer)
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ConnectedActionCardRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    position: ContainerPosition,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconContainer: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
    iconTint: Color = MaterialTheme.colorScheme.primary
) {
    val outer = LocalCornerRadius.current
    val inner = if (outer <= 4.dp) outer else 4.dp
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(getConnectedContainerShape(position, outerRadius = outer, innerRadius = inner))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .bouncyClickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.padding(end = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            HomeSquircleIcon(icon = icon, tint = iconTint, containerColor = iconContainer)
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier.padding(start = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

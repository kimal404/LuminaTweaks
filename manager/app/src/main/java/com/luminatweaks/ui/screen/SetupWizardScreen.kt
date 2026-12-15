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


@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.luminatweaks.ui.screen

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.luminance
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.material3.HorizontalSharedAxisNavigationTransitions
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.VideogameAsset
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.CircularWavyProgressIndicator
import java.util.Locale
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.luminatweaks.R
import com.luminatweaks.data.ConfigRepository
import com.luminatweaks.data.DaemonManager
import com.luminatweaks.data.DetectedGame
import com.luminatweaks.ui.theme.ColorEngine
import com.luminatweaks.ui.theme.ColorMode
import com.luminatweaks.ui.theme.ThemeController
import com.luminatweaks.util.RootUtil
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

private const val PAGE_COUNT = 4
private val CardShape = RoundedCornerShape(24.dp)

private enum class CheckState { CHECKING, READY, MISSING }
private enum class WizardFinishPhase { IDLE, PREPARING, CELEBRATE, EXITING }

private data class DecorIconSpec(
    val icon: ImageVector,
    val size: Dp,
    val alignment: Alignment,
    val offsetX: Dp,
    val offsetY: Dp,
    val rotation: Float,
    val alpha: Float,
    val usePrimaryTint: Boolean = true,
    val phaseOffset: Float = 0f
)

private val colorModeOptions = listOf(
    ColorMode.SYSTEM to R.string.mode_system,
    ColorMode.DARK to R.string.mode_dark,
    ColorMode.DARKAMOLED to R.string.mode_amoled
)

private val colorEngineOptions = listOf(
    ColorEngine.MaterialYou to R.string.personalization_engine_material_you,
    ColorEngine.MaterialExpressive to R.string.personalization_engine_expressive
)

@Composable
fun SetupWizardScreen(
    onComplete: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val savedTheme = remember { ThemeController.getAppSettings(context) }

    var currentPage by rememberSaveable { mutableIntStateOf(0) }
    var finishPhase by remember { mutableStateOf(WizardFinishPhase.IDLE) }
    val isBusy = finishPhase != WizardFinishPhase.IDLE
    val wizardHidden = finishPhase == WizardFinishPhase.CELEBRATE || finishPhase == WizardFinishPhase.EXITING
    val wizardContentAlpha by animateFloatAsState(
        targetValue = if (wizardHidden) 0f else 1f,
        animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing),
        label = "wizardContentAlpha"
    )
    val wizardContentScale by animateFloatAsState(
        targetValue = if (wizardHidden) 0.93f else 1f,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "wizardContentScale"
    )
    val glowIntensity by animateFloatAsState(
        targetValue = when (finishPhase) {
            WizardFinishPhase.IDLE -> 0f
            WizardFinishPhase.PREPARING -> 0.42f
            WizardFinishPhase.CELEBRATE -> 1f
            WizardFinishPhase.EXITING -> 0.30f
        },
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "wizardGlowIntensity"
    )

    var isCheckingRoot by remember { mutableStateOf(true) }
    var isRootGranted by remember { mutableStateOf(false) }
    var rootProvider by remember { mutableStateOf<String?>(null) }
    var resumeTrigger by remember { mutableIntStateOf(0) }

    var floatingNavBar by remember { mutableStateOf(savedTheme.floatingNavBar) }
    var colorMode by remember { mutableStateOf(savedTheme.colorMode) }
    var colorEngine by remember { mutableStateOf(savedTheme.colorSpec) }

    val rootCheckMutex = remember { Mutex() }

    suspend fun verifyRoot(
        showSpinner: Boolean = false,
        delayMs: Long = 0L
    ) {
        rootCheckMutex.withLock {
            if (showSpinner && !isRootGranted) {
                isCheckingRoot = true
            }
            if (delayMs > 0L) {
                delay(delayMs)
            }
            val granted = probeRootAccess()
            val provider = if (granted) detectRootManagerName(context) else null
            isRootGranted = granted
            rootProvider = provider
            isCheckingRoot = false
        }
    }

    fun persistTheme(
        mode: ColorMode = colorMode,
        engine: ColorEngine = colorEngine,
        floating: Boolean = floatingNavBar
    ) {
        ThemeController.saveTheme(
            context = context,
            mode = mode,
            key = savedTheme.keyColor,
            spec = engine,
            intensity = savedTheme.accentIntensity,
            cornerRadius = savedTheme.cornerRadius,
            floatingNavBar = floating
        )
    }

    DisposableEffect(context) {
        val lifecycleOwner = context as? LifecycleOwner
        if (lifecycleOwner == null) {
            onDispose { }
        } else {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    resumeTrigger += 1
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
            }
        }
    }

    LaunchedEffect(Unit) {
        verifyRoot(showSpinner = true)
    }

    LaunchedEffect(resumeTrigger) {
        if (resumeTrigger > 0 && !isRootGranted) {
            verifyRoot(showSpinner = true, delayMs = 300L)
        }
    }

    BackHandler(enabled = currentPage > 0 && !isBusy) {
        currentPage = (currentPage - 1).coerceAtLeast(0)
    }

    LaunchedEffect(currentPage, isRootGranted) {
        if (currentPage == 0 && !isRootGranted) {
            while (isActive && !isRootGranted) {
                delay(1200L)
                verifyRoot(showSpinner = false)
            }
        }
    }

    val goNext: () -> Unit = {
        if (!isBusy) {
            if (currentPage < PAGE_COUNT - 1) {
                currentPage += 1
            } else {
                finishPhase = WizardFinishPhase.PREPARING
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                scope.launch {
                    val startMs = System.currentTimeMillis()
                    withTimeoutOrNull(2500L) {
                        withContext(Dispatchers.IO) {
                            if (isRootGranted) {
                                val detectedPkgs = runCatching {
                                    ConfigRepository.detectInstalledGames(context.packageManager)
                                        .map { it.packageName }
                                }.getOrDefault(emptyList())
                                if (detectedPkgs.isNotEmpty()) {
                                    runCatching {
                                        ConfigRepository.syncInstalledGameWhitelist(detectedPkgs)
                                    }
                                }
                                val pid = runCatching { DaemonManager.getDaemonPid() }.getOrNull()
                                if (pid == null) {
                                    val installed = runCatching {
                                        DaemonManager.isModuleInstalled()
                                    }.getOrDefault(false)
                                    val needsReboot = runCatching {
                                        DaemonManager.isRebootRequired()
                                    }.getOrDefault(false)
                                    if (installed && !needsReboot) {
                                        runCatching { DaemonManager.startDaemon(context) }
                                    }
                                }
                            }
                        }
                    }
                    val elapsed = System.currentTimeMillis() - startMs
                    if (elapsed < 850L) {
                        delay(850L - elapsed)
                    }
                    finishPhase = WizardFinishPhase.CELEBRATE
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    delay(1150L)
                    finishPhase = WizardFinishPhase.EXITING
                    delay(400L)
                    onComplete()
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        WizardAmbientGlowBackground(
            page = currentPage,
            glowIntensity = glowIntensity
        )

        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = wizardContentScale
                    scaleY = wizardContentScale
                    alpha = wizardContentAlpha
                },
            containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0.dp),
        topBar = {
            WizardTopBar(
                page = currentPage,
                canGoBack = currentPage > 0 && !isBusy,
                canSkip = currentPage < PAGE_COUNT - 1 && !isBusy,
                onBack = {
                    if (currentPage > 0 && !isBusy) {
                        currentPage -= 1
                    }
                },
                onSkip = onComplete
            )
        },
        bottomBar = {
            WizardFooter(
                page = currentPage,
                enabled = true,
                finishPhase = finishPhase,
                onNext = goNext
            )
        }
    ) { innerPadding ->
        AnimatedContent(
            targetState = currentPage,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            transitionSpec = {
                if (targetState >= initialState) {
                    HorizontalSharedAxisNavigationTransitions.forwardTransform()
                } else {
                    HorizontalSharedAxisNavigationTransitions.backwardTransform()
                }
            },
            contentKey = { it },
            label = "setupWizardSharedAxisTransition"
        ) { page ->
            when (page) {
                0 -> WelcomePage(
                    isCheckingRoot = isCheckingRoot,
                    isRootGranted = isRootGranted,
                    rootProvider = rootProvider,
                    onRetry = { scope.launch { verifyRoot(showSpinner = true, delayMs = 400L) } }
                )

                1 -> DiagnosticsPage(isActive = currentPage == 1)

                2 -> AppearancePage(
                    floatingNavBar = floatingNavBar,
                    onFloatingNavBarChange = { enabled ->
                        floatingNavBar = enabled
                        persistTheme(floating = enabled)
                    },
                    colorMode = colorMode,
                    onColorModeChange = { mode ->
                        colorMode = mode
                        persistTheme(mode = mode)
                    },
                    colorEngine = colorEngine,
                    onColorEngineChange = { engine ->
                        colorEngine = engine
                        persistTheme(engine = engine)
                    }
                )

                else -> GamesPage(isRootGranted = isRootGranted)
            }
        }
        }

        WizardCompletionOverlay(phase = finishPhase)
    }
}

@Composable
private fun WizardTopBar(
    page: Int,
    canGoBack: Boolean,
    canSkip: Boolean,
    onBack: () -> Unit,
    onSkip: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.width(84.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            WizardBackButton(visible = canGoBack, onClick = onBack)
        }

        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(PAGE_COUNT) { index ->
                val isSelected = index == page
                val pillWidth by animateDpAsState(
                    targetValue = if (isSelected) 36.dp else 16.dp,
                    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                    label = "wizardPillWidth"
                )
                val pillColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                    label = "wizardPillColor"
                )
                Box(
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .height(6.dp)
                        .width(pillWidth)
                        .clip(CircleShape)
                        .background(pillColor)
                )
            }
        }

        Box(
            modifier = Modifier.width(84.dp),
            contentAlignment = Alignment.CenterEnd
        ) {
            WizardSkipButton(
                visible = canSkip,
                onClick = onSkip
            )
        }
    }
}

@Composable
private fun WizardBackButton(
    visible: Boolean,
    onClick: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.8f),
        exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.8f)
    ) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.size(44.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.setup_back),
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun WizardSkipButton(
    visible: Boolean,
    onClick: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(120))
    ) {
        TextButton(
            onClick = onClick,
            modifier = Modifier.defaultMinSize(minWidth = 1.dp, minHeight = 36.dp),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text(
                text = stringResource(R.string.setup_skip),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Visible
            )
        }
    }
}

@Composable
private fun wizardLocalizedLabel(id: String, en: String): String {
    val isIndonesian = remember {
        val lang = Locale.getDefault().language.lowercase(Locale.ROOT)
        lang == "in" || lang == "id"
    }
    return if (isIndonesian) id else en
}

@Composable
private fun WizardFooter(
    page: Int,
    enabled: Boolean,
    finishPhase: WizardFinishPhase,
    onNext: () -> Unit
) {
    val isLastPage = page == PAGE_COUNT - 1
    val isBusy = finishPhase != WizardFinishPhase.IDLE

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp)
            .padding(top = 8.dp, bottom = 12.dp)
    ) {
        AnimatedContent(
            targetState = page,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
            label = "setupFooterNote"
        ) { targetPage ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(footerNoteForPage(targetPage)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Button(
            onClick = { if (!isBusy) onNext() },
            enabled = enabled,
            shape = CircleShape,
            contentPadding = PaddingValues(horizontal = 24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            AnimatedContent(
                targetState = if (isLastPage) finishPhase else WizardFinishPhase.IDLE,
                transitionSpec = {
                    (fadeIn(tween(220)) + scaleIn(initialScale = 0.92f, animationSpec = tween(220))) togetherWith
                        (fadeOut(tween(160)) + scaleOut(targetScale = 0.92f, animationSpec = tween(160)))
                },
                label = "wizardFooterButtonContent"
            ) { phase ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    when (phase) {
                        WizardFinishPhase.PREPARING -> {
                            CircularWavyProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                trackColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.28f)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = wizardLocalizedLabel("Menyiapkan...", "Preparing..."),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        WizardFinishPhase.CELEBRATE, WizardFinishPhase.EXITING -> {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = wizardLocalizedLabel("Siap", "Ready"),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        WizardFinishPhase.IDLE -> {
                            Text(
                                text = stringResource(
                                    if (isLastPage) R.string.setup_start else R.string.setup_next
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = if (isLastPage) {
                                    Icons.Rounded.RocketLaunch
                                } else {
                                    Icons.Rounded.ArrowForward
                                },
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@StringRes
private fun footerNoteForPage(page: Int): Int = when (page) {
    0 -> R.string.setup_root_note
    1 -> R.string.setup_diag_note
    2 -> R.string.setup_appearance_note
    else -> R.string.setup_games_note
}

@Composable
private fun WizardAmbientGlowBackground(
    page: Int,
    glowIntensity: Float = 0f,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.background.luminance() < 0.5f

    val primaryGlow by animateColorAsState(
        targetValue = scheme.primary,
        animationSpec = tween(durationMillis = 450),
        label = "wizardGlowPrimary"
    )
    val tertiaryGlow by animateColorAsState(
        targetValue = scheme.tertiary,
        animationSpec = tween(durationMillis = 450),
        label = "wizardGlowTertiary"
    )
    val secondaryGlow by animateColorAsState(
        targetValue = scheme.secondary,
        animationSpec = tween(durationMillis = 450),
        label = "wizardGlowSecondary"
    )

    val pageShift by animateFloatAsState(
        targetValue = page.toFloat() / (PAGE_COUNT - 1).coerceAtLeast(1).toFloat(),
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "wizardGlowPageShift"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "wizardAmbientGlow")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wizardGlowPhase"
    )

    val boost = glowIntensity.coerceIn(0f, 1f)
    val ambientMult = 1f + boost * 0.40f
    val primaryPeak = (if (isDark) 0.28f else 0.22f) * ambientMult
    val tertiaryPeak = (if (isDark) 0.22f else 0.17f) * ambientMult
    val secondaryPeak = (if (isDark) 0.16f else 0.13f) * ambientMult

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val driftX = cos(phase) * w * 0.045f
        val driftY = sin(phase) * h * 0.03f
        val radiusBoost = 1f + boost * 0.22f

        val orb1Center = Offset(
            x = w * (0.82f - pageShift * 0.48f) + driftX,
            y = h * 0.15f + driftY
        )
        val orb1Radius = w * 0.88f * radiusBoost
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to primaryGlow.copy(alpha = primaryPeak.coerceAtMost(0.50f)),
                0.38f to primaryGlow.copy(alpha = (primaryPeak * 0.45f).coerceAtMost(0.30f)),
                0.72f to primaryGlow.copy(alpha = (primaryPeak * 0.12f).coerceAtMost(0.12f)),
                1.0f to Color.Transparent,
                center = orb1Center,
                radius = orb1Radius
            ),
            radius = orb1Radius,
            center = orb1Center
        )

        val orb2Center = Offset(
            x = w * (0.16f + pageShift * 0.36f) - driftX,
            y = h * 0.84f - driftY
        )
        val orb2Radius = w * 0.82f * radiusBoost
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to tertiaryGlow.copy(alpha = tertiaryPeak.coerceAtMost(0.42f)),
                0.40f to tertiaryGlow.copy(alpha = (tertiaryPeak * 0.42f).coerceAtMost(0.24f)),
                0.74f to tertiaryGlow.copy(alpha = (tertiaryPeak * 0.10f).coerceAtMost(0.10f)),
                1.0f to Color.Transparent,
                center = orb2Center,
                radius = orb2Radius
            ),
            radius = orb2Radius,
            center = orb2Center
        )

        val orb3Center = Offset(
            x = w * (0.90f - pageShift * 0.22f) + driftY,
            y = h * (0.54f + (pageShift - 0.5f) * 0.14f) - driftX * 0.5f
        )
        val orb3Radius = w * 0.68f * radiusBoost
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to secondaryGlow.copy(alpha = secondaryPeak.coerceAtMost(0.35f)),
                0.42f to secondaryGlow.copy(alpha = (secondaryPeak * 0.38f).coerceAtMost(0.20f)),
                0.75f to secondaryGlow.copy(alpha = (secondaryPeak * 0.08f).coerceAtMost(0.08f)),
                1.0f to Color.Transparent,
                center = orb3Center,
                radius = orb3Radius
            ),
            radius = orb3Radius,
            center = orb3Center
        )

        if (boost > 0.01f) {
            val centerAlpha = (if (isDark) 0.44f else 0.34f) * boost
            val burstCenter = Offset(x = w * 0.5f, y = h * (0.56f - boost * 0.08f))
            val burstRadius = w * (0.38f + boost * 0.82f)
            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to primaryGlow.copy(alpha = centerAlpha),
                    0.42f to primaryGlow.copy(alpha = centerAlpha * 0.52f),
                    0.74f to tertiaryGlow.copy(alpha = centerAlpha * 0.18f),
                    1.0f to Color.Transparent,
                    center = burstCenter,
                    radius = burstRadius
                ),
                radius = burstRadius,
                center = burstCenter
            )
        }
    }
}

@Composable
private fun WizardCompletionOverlay(
    phase: WizardFinishPhase
) {
    if (phase != WizardFinishPhase.CELEBRATE && phase != WizardFinishPhase.EXITING) return

    val scheme = MaterialTheme.colorScheme
    val isExiting = phase == WizardFinishPhase.EXITING

    var revealed by remember { mutableStateOf(false) }
    var textRevealed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        revealed = true
        delay(160L)
        textRevealed = true
    }

    val overlayAlpha by animateFloatAsState(
        targetValue = when {
            !revealed -> 0f
            isExiting -> 0f
            else -> 1f
        },
        animationSpec = tween(
            durationMillis = if (isExiting) 380 else 320,
            easing = FastOutSlowInEasing
        ),
        label = "completionOverlayAlpha"
    )

    val badgeScale by animateFloatAsState(
        targetValue = when {
            !revealed -> 0.42f
            isExiting -> 1.10f
            else -> 1f
        },
        animationSpec = if (isExiting) {
            tween(durationMillis = 380, easing = FastOutSlowInEasing)
        } else {
            spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        },
        label = "completionBadgeScale"
    )

    val ringProgress by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = tween(durationMillis = 1050, easing = FastOutSlowInEasing),
        label = "completionRingProgress"
    )

    val textAlpha by animateFloatAsState(
        targetValue = if (textRevealed && !isExiting) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (isExiting) 240 else 340,
            easing = FastOutSlowInEasing
        ),
        label = "completionTextAlpha"
    )

    val textOffsetY by animateDpAsState(
        targetValue = if (textRevealed) 0.dp else 18.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "completionTextOffsetY"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = overlayAlpha },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 32.dp)
        ) {
            Box(
                modifier = Modifier.size(200.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val startR = 44.dp.toPx()

                    val r1 = startR + ringProgress * 54.dp.toPx()
                    val a1 = ((1f - ringProgress) * 0.50f).coerceIn(0f, 1f)
                    if (a1 > 0.005f) {
                        drawCircle(
                            color = scheme.primary.copy(alpha = a1),
                            radius = r1,
                            center = center,
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }

                    val p2 = ((ringProgress - 0.16f) / 0.84f).coerceIn(0f, 1f)
                    val r2 = startR + p2 * 76.dp.toPx()
                    val a2 = ((1f - p2) * 0.34f).coerceIn(0f, 1f)
                    if (p2 > 0f && a2 > 0.005f) {
                        drawCircle(
                            color = scheme.tertiary.copy(alpha = a2),
                            radius = r2,
                            center = center,
                            style = Stroke(width = 1.5.dp.toPx())
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(88.dp)
                        .graphicsLayer {
                            scaleX = badgeScale
                            scaleY = badgeScale
                        }
                        .clip(CircleShape)
                        .background(scheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(scheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = scheme.onPrimary,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .offset(y = textOffsetY)
                    .graphicsLayer { alpha = textAlpha }
            ) {
                Text(
                    text = wizardLocalizedLabel("LuminaTweaks Siap", "LuminaTweaks Ready"),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = wizardLocalizedLabel(
                        "Profil game & modul telah disiapkan",
                        "Game profiles & modules are ready"
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun WizardBackgroundDecor(
    specs: List<DecorIconSpec>,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "wizardBgDecor")
    val drift by infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "wizardBgDrift"
    )

    Box(modifier = modifier.fillMaxSize()) {
        specs.forEach { spec ->
            val bobY = (drift * 6f * (if (spec.phaseOffset >= 0f) 1f else -1f)).dp
            val tint = if (spec.usePrimaryTint) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onBackground
            }
            Box(
                modifier = Modifier
                    .align(spec.alignment)
                    .offset(x = spec.offsetX, y = spec.offsetY + bobY)
                    .rotate(spec.rotation)
                    .alpha(spec.alpha)
                    .size(spec.size + 22.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(tint.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = spec.icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(spec.size)
                )
            }
        }
    }
}

@Composable
private fun WizardPage(
    @StringRes titleRes: Int,
    @StringRes descriptionRes: Int,
    decorSpecs: List<DecorIconSpec> = emptyList(),
    content: @Composable ColumnScope.() -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        if (decorSpecs.isNotEmpty()) {
            WizardBackgroundDecor(specs = decorSpecs)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(top = 8.dp, bottom = 24.dp)
        ) {
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(descriptionRes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(24.dp))
            content()
        }
    }
}

@Composable
private fun WelcomePage(
    isCheckingRoot: Boolean,
    isRootGranted: Boolean,
    rootProvider: String?,
    onRetry: () -> Unit
) {
    val rootDecor = remember {
        listOf(
            DecorIconSpec(
                icon = Icons.Rounded.Security,
                size = 64.dp,
                alignment = Alignment.BottomEnd,
                offsetX = (-18).dp,
                offsetY = (-44).dp,
                rotation = -14f,
                alpha = 0.14f,
                usePrimaryTint = true,
                phaseOffset = 1f
            ),
            DecorIconSpec(
                icon = Icons.Rounded.AdminPanelSettings,
                size = 54.dp,
                alignment = Alignment.BottomStart,
                offsetX = 20.dp,
                offsetY = (-84).dp,
                rotation = 12f,
                alpha = 0.12f,
                usePrimaryTint = false,
                phaseOffset = -1f
            ),
            DecorIconSpec(
                icon = Icons.Rounded.Terminal,
                size = 44.dp,
                alignment = Alignment.BottomCenter,
                offsetX = (-6).dp,
                offsetY = (-20).dp,
                rotation = -8f,
                alpha = 0.11f,
                usePrimaryTint = true,
                phaseOffset = 1f
            ),
            DecorIconSpec(
                icon = Icons.Rounded.Key,
                size = 38.dp,
                alignment = Alignment.CenterEnd,
                offsetX = (-28).dp,
                offsetY = 68.dp,
                rotation = 22f,
                alpha = 0.10f,
                usePrimaryTint = false,
                phaseOffset = -1f
            ),
            DecorIconSpec(
                icon = Icons.Rounded.VerifiedUser,
                size = 40.dp,
                alignment = Alignment.CenterStart,
                offsetX = 28.dp,
                offsetY = 56.dp,
                rotation = -16f,
                alpha = 0.10f,
                usePrimaryTint = true,
                phaseOffset = 1f
            )
        )
    }

    WizardPage(
        titleRes = R.string.setup_title_welcome,
        descriptionRes = R.string.setup_desc_welcome,
        decorSpecs = rootDecor
    ) {
        val badgeColor = when {
            isCheckingRoot -> MaterialTheme.colorScheme.surfaceContainerHigh
            isRootGranted -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.error
        }
        val badgeContentColor = when {
            isCheckingRoot -> MaterialTheme.colorScheme.onSurfaceVariant
            isRootGranted -> MaterialTheme.colorScheme.onPrimary
            else -> MaterialTheme.colorScheme.onError
        }
        val grantedText = stringResource(R.string.setup_root_granted)
        val subtitle = when {
            isCheckingRoot -> stringResource(R.string.setup_root_checking)
            isRootGranted -> rootProvider
                ?.takeIf { it.isNotBlank() }
                ?.let { "$grantedText · $it" }
                ?: grantedText

            else -> stringResource(R.string.setup_root_denied)
        }

        StatusHeroCard(
            icon = Icons.Rounded.Security,
            title = stringResource(R.string.setup_root_privilege),
            subtitle = subtitle,
            badgeColor = badgeColor,
            badgeContentColor = badgeContentColor,
            trailing = {
                AnimatedContent(
                    targetState = when {
                        isCheckingRoot -> 0
                        isRootGranted -> 1
                        else -> 2
                    },
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                    label = "setupRootStatus"
                ) { state ->
                    when (state) {
                        0 -> CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp,
                            color = MaterialTheme.colorScheme.primary
                        )

                        1 -> Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        else -> IconButton(onClick = onRetry) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.setup_retry),
                                modifier = Modifier.size(22.dp),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        )

        AnimatedVisibility(
            visible = !isCheckingRoot && !isRootGranted,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(150))
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = wizardLocalizedLabel(
                            "Jika izin baru diberikan manual di KernelSU/APatch dan belum terbaca, tutup lalu buka ulang aplikasi.",
                            "If root was just granted manually in KernelSU/APatch and is not detected yet, close and reopen the app."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun DiagnosticsPage(isActive: Boolean) {
    var revealCount by remember { mutableIntStateOf(0) }
    var coreChecked by remember { mutableStateOf(false) }
    var corePid by remember { mutableStateOf<String?>(null) }
    var socChecked by remember { mutableStateOf(false) }
    var socLabel by remember { mutableStateOf<String?>(null) }
    var binderChecked by remember { mutableStateOf(false) }
    var binderReady by remember { mutableStateOf(false) }

    val gearRocketDecor = remember {
        listOf(
            DecorIconSpec(
                icon = Icons.Rounded.RocketLaunch,
                size = 64.dp,
                alignment = Alignment.BottomEnd,
                offsetX = (-20).dp,
                offsetY = (-36).dp,
                rotation = -12f,
                alpha = 0.14f,
                usePrimaryTint = true,
                phaseOffset = 1f
            ),
            DecorIconSpec(
                icon = Icons.Rounded.Settings,
                size = 56.dp,
                alignment = Alignment.BottomStart,
                offsetX = 22.dp,
                offsetY = (-68).dp,
                rotation = 18f,
                alpha = 0.12f,
                usePrimaryTint = false,
                phaseOffset = -1f
            ),
            DecorIconSpec(
                icon = Icons.Rounded.Tune,
                size = 42.dp,
                alignment = Alignment.BottomCenter,
                offsetX = (-4).dp,
                offsetY = (-16).dp,
                rotation = -10f,
                alpha = 0.11f,
                usePrimaryTint = true,
                phaseOffset = 1f
            ),
            DecorIconSpec(
                icon = Icons.Rounded.Speed,
                size = 40.dp,
                alignment = Alignment.BottomEnd,
                offsetX = (-96).dp,
                offsetY = (-96).dp,
                rotation = 14f,
                alpha = 0.09f,
                usePrimaryTint = false,
                phaseOffset = -1f
            )
        )
    }

    LaunchedEffect(isActive) {
        if (!isActive || revealCount >= 3) return@LaunchedEffect
        delay(80)
        revealCount = 1
        delay(110)
        revealCount = 2
        delay(110)
        revealCount = 3
    }

    LaunchedEffect(isActive) {
        if (!isActive) return@LaunchedEffect
        launch {
            val pid = runCatching { DaemonManager.getDaemonPid() }.getOrNull()
            corePid = pid
            coreChecked = true
        }
        launch {
            socLabel = runCatching { DaemonManager.getSocLabel() }.getOrNull()
            socChecked = true
        }
        launch {
            binderReady = runCatching { DaemonManager.isBinderBridgeReady() }.getOrDefault(false)
            binderChecked = true
        }
    }

    WizardPage(
        titleRes = R.string.setup_title_diagnostics,
        descriptionRes = R.string.setup_desc_diagnostics,
        decorSpecs = gearRocketDecor
    ) {
        val coreState = when {
            !coreChecked -> CheckState.CHECKING
            corePid != null -> CheckState.READY
            else -> CheckState.MISSING
        }
        val socState = when {
            !socChecked -> CheckState.CHECKING
            socLabel != null -> CheckState.READY
            else -> CheckState.MISSING
        }
        val binderState = when {
            !binderChecked -> CheckState.CHECKING
            binderReady -> CheckState.READY
            else -> CheckState.MISSING
        }

        val coreText = when {
            !coreChecked -> stringResource(R.string.setup_status_checking)
            corePid == null -> stringResource(R.string.setup_status_offline)
            corePid == "ipc" -> stringResource(R.string.setup_core_ipc)
            else -> stringResource(R.string.setup_core_pid, corePid ?: "-")
        }
        val socText = when {
            !socChecked -> stringResource(R.string.setup_status_checking)
            socLabel != null -> socLabel ?: ""
            else -> stringResource(R.string.setup_status_missing)
        }
        val binderText = when {
            !binderChecked -> stringResource(R.string.setup_status_checking)
            binderReady -> stringResource(R.string.setup_status_detected)
            else -> stringResource(R.string.setup_status_missing)
        }

        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            StaggeredItem(visible = revealCount > 0) {
                DiagnosticRow(
                    icon = Icons.Rounded.Memory,
                    title = stringResource(R.string.setup_core_name),
                    subtitle = stringResource(R.string.setup_core_desc),
                    status = coreState,
                    statusText = coreText,
                    shape = groupedShape(0, 3)
                )
            }
            StaggeredItem(visible = revealCount > 1) {
                DiagnosticRow(
                    icon = Icons.Rounded.DeveloperBoard,
                    title = stringResource(R.string.setup_soc_name),
                    subtitle = stringResource(R.string.setup_soc_desc),
                    status = socState,
                    statusText = socText,
                    shape = groupedShape(1, 3)
                )
            }
            StaggeredItem(visible = revealCount > 2) {
                DiagnosticRow(
                    icon = Icons.Rounded.Settings,
                    title = stringResource(R.string.setup_binder_name),
                    subtitle = stringResource(R.string.setup_binder_desc),
                    status = binderState,
                    statusText = binderText,
                    shape = groupedShape(2, 3)
                )
            }
        }
    }
}

@Composable
private fun StaggeredItem(
    visible: Boolean,
    content: @Composable () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(240)) + slideInVertically(tween(240)) { it / 3 }
    ) {
        content()
    }
}

@Composable
private fun DiagnosticRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    status: CheckState,
    statusText: String,
    shape: Shape
) {
    val statusColor = when (status) {
        CheckState.CHECKING -> MaterialTheme.colorScheme.onSurfaceVariant
        CheckState.READY -> MaterialTheme.colorScheme.primary
        CheckState.MISSING -> MaterialTheme.colorScheme.error
    }
    val iconContainer = when (status) {
        CheckState.READY -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val iconTint = when (status) {
        CheckState.READY -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconContainer),
                contentAlignment = Alignment.Center
            ) {
                if (status == CheckState.CHECKING) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = iconTint
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (status != CheckState.CHECKING) {
                    Icon(
                        imageVector = if (status == CheckState.READY) {
                            Icons.Rounded.CheckCircle
                        } else {
                            Icons.Rounded.ErrorOutline
                        },
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = statusColor
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = statusColor,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun AppearancePage(
    floatingNavBar: Boolean,
    onFloatingNavBarChange: (Boolean) -> Unit,
    colorMode: ColorMode,
    onColorModeChange: (ColorMode) -> Unit,
    colorEngine: ColorEngine,
    onColorEngineChange: (ColorEngine) -> Unit
) {
    WizardPage(
        titleRes = R.string.setup_title_appearance,
        descriptionRes = R.string.setup_desc_appearance
    ) {
        ToggleHeroCard(
            icon = Icons.Rounded.Palette,
            title = stringResource(R.string.setup_floating_nav),
            subtitle = stringResource(R.string.setup_floating_nav_desc),
            checked = floatingNavBar,
            onCheckedChange = onFloatingNavBarChange
        )

        Spacer(modifier = Modifier.height(22.dp))

        GroupLabel(text = stringResource(R.string.setup_color_mode))
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            colorModeOptions.forEachIndexed { index, (mode, labelRes) ->
                GroupedOptionRow(
                    label = stringResource(labelRes),
                    selected = colorMode == mode,
                    shape = groupedShape(index, colorModeOptions.size),
                    onClick = { onColorModeChange(mode) }
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        GroupLabel(text = stringResource(R.string.setup_color_engine))
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            colorEngineOptions.forEachIndexed { index, (engine, labelRes) ->
                GroupedOptionRow(
                    label = stringResource(labelRes),
                    selected = colorEngine == engine,
                    shape = groupedShape(index, colorEngineOptions.size),
                    onClick = { onColorEngineChange(engine) }
                )
            }
        }
    }
}

@Composable
private fun GroupLabel(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun GroupedOptionRow(
    label: String,
    selected: Boolean,
    shape: Shape,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val container = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val content = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Surface(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        shape = shape,
        color = container,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = content
            )
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun ToggleHeroCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = MaterialTheme.colorScheme.onPrimary
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                thumbContent = if (checked) {
                    {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                } else {
                    null
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    checkedIconColor = MaterialTheme.colorScheme.primary
                )
            )
        }
    }
}

@Composable
private fun GamesPage(isRootGranted: Boolean) {
    val context = LocalContext.current
    var games by remember { mutableStateOf<List<DetectedGame>>(emptyList()) }
    var isScanning by remember { mutableStateOf(true) }
    var scanToken by remember { mutableIntStateOf(0) }

    val gamingDecor = remember {
        listOf(
            DecorIconSpec(
                icon = Icons.Rounded.SportsEsports,
                size = 64.dp,
                alignment = Alignment.BottomEnd,
                offsetX = (-20).dp,
                offsetY = (-36).dp,
                rotation = -14f,
                alpha = 0.14f,
                usePrimaryTint = true,
                phaseOffset = 1f
            ),
            DecorIconSpec(
                icon = Icons.Rounded.VideogameAsset,
                size = 54.dp,
                alignment = Alignment.BottomStart,
                offsetX = 20.dp,
                offsetY = (-74).dp,
                rotation = 14f,
                alpha = 0.12f,
                usePrimaryTint = false,
                phaseOffset = -1f
            ),
            DecorIconSpec(
                icon = Icons.Rounded.EmojiEvents,
                size = 44.dp,
                alignment = Alignment.BottomCenter,
                offsetX = (-4).dp,
                offsetY = (-16).dp,
                rotation = -8f,
                alpha = 0.11f,
                usePrimaryTint = true,
                phaseOffset = 1f
            ),
            DecorIconSpec(
                icon = Icons.Rounded.Bolt,
                size = 40.dp,
                alignment = Alignment.BottomEnd,
                offsetX = (-96).dp,
                offsetY = (-96).dp,
                rotation = 18f,
                alpha = 0.09f,
                usePrimaryTint = false,
                phaseOffset = -1f
            )
        )
    }

    LaunchedEffect(scanToken, isRootGranted) {
        isScanning = true
        val canScan = isRootGranted || probeRootAccess()
        games = if (canScan) {
            runCatching {
                ConfigRepository.detectInstalledGames(context.packageManager)
            }.getOrElse { emptyList() }
        } else {
            emptyList()
        }
        isScanning = false
    }

    WizardPage(
        titleRes = R.string.setup_title_games,
        descriptionRes = R.string.setup_desc_games,
        decorSpecs = gamingDecor
    ) {
        Surface(
            shape = CardShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize()
        ) {
            when {
                isScanning -> Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.5.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Text(
                        text = stringResource(R.string.setup_games_scanning),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                games.isNotEmpty() -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SportsEsports,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Text(
                            text = stringResource(R.string.setup_games_count, games.size),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    games.take(6).forEach { game ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = game.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = game.packageName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    if (games.size > 6) {
                        Text(
                            text = stringResource(R.string.setup_games_more, games.size - 6),
                            modifier = Modifier.padding(start = 20.dp, top = 4.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    TextButton(
                        onClick = { scanToken += 1 },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = stringResource(R.string.setup_games_scan_again))
                    }
                }

                else -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SportsEsports,
                            contentDescription = null,
                            modifier = Modifier.size(30.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.setup_games_empty),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.setup_games_empty_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    TextButton(onClick = { scanToken += 1 }) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = stringResource(R.string.setup_games_scan_again))
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusHeroCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badgeColor: Color,
    badgeContentColor: Color,
    trailing: @Composable () -> Unit
) {
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(badgeColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = badgeContentColor
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            trailing()
        }
    }
}

private suspend fun probeRootAccess(): Boolean = withContext(Dispatchers.IO) {
    runCatching { RootUtil.checkRootAccess() }.getOrDefault(false)
}

private suspend fun detectRootManagerName(context: Context): String? = withContext(Dispatchers.IO) {
    val fromUtil = runCatching { RootUtil.detectRootProvider() }.getOrNull()
        ?.takeIf { it.isNotBlank() }
    if (fromUtil != null) return@withContext fromUtil

    val knownPackages = listOf(
        "com.rifsxd.ksunext" to "KernelSU Next",
        "me.weishu.kernelsu" to "KernelSU",
        "me.bmax.apatch" to "APatch",
        "com.topjohnwu.magisk" to "Magisk"
    )
    val pm = context.packageManager
    for ((pkg, label) in knownPackages) {
        val installed = runCatching {
            pm.getPackageInfo(pkg, 0)
            true
        }.getOrDefault(false)
        if (installed) return@withContext label
    }

    runCatching {
        val process = ProcessBuilder("su", "-v")
            .redirectErrorStream(true)
            .start()
        val out = process.inputStream.bufferedReader().use { it.readText() }.trim()
        process.waitFor()
        when {
            out.contains("kernelsu", ignoreCase = true) -> "KernelSU"
            out.contains("apatch", ignoreCase = true) -> "APatch"
            out.contains("magisk", ignoreCase = true) -> "Magisk"
            out.isNotBlank() -> out.lineSequence().firstOrNull()?.take(24)
            else -> null
        }
    }.getOrNull()
}

private fun groupedShape(index: Int, count: Int): Shape {
    val outer = 24.dp
    val inner = 4.dp
    return when {
        count <= 1 -> RoundedCornerShape(outer)
        index == 0 -> RoundedCornerShape(
            topStart = outer,
            topEnd = outer,
            bottomStart = inner,
            bottomEnd = inner
        )

        index == count - 1 -> RoundedCornerShape(
            topStart = inner,
            topEnd = inner,
            bottomStart = outer,
            bottomEnd = outer
        )

        else -> RoundedCornerShape(inner)
    }
}

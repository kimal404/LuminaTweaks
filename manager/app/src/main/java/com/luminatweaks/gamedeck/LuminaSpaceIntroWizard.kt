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

package com.luminatweaks.gamedeck

import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.luminatweaks.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class SpaceEntryPhase {
    INTRO,
    READY
}

private enum class SpaceBootStep(@StringRes val labelRes: Int) {
    DAEMON(R.string.space_boot_step_daemon),
    GAMES(R.string.space_boot_step_games),
    PROFILE(R.string.space_boot_step_profile),
    READY(R.string.space_boot_step_ready)
}

private enum class BurstParticleKind {
    SPARKLE,
    CLOVER,
    DOT
}

private data class PadSmokePuff(
    val side: Float,
    val speedX: Float,
    val liftY: Float,
    val baseRadiusDp: Float,
    val phaseOffset: Float,
    val warmth: Float
)

private data class IgnitionSpark(
    val side: Float,
    val speedX: Float,
    val speedY: Float,
    val radiusDp: Float,
    val phaseOffset: Float
)

private data class ContrailPuff(
    val trailFrac: Float,
    val driftX: Float,
    val baseRadiusDp: Float,
    val alphaScale: Float
)

private data class VerticalStarStreak(
    val xFrac: Float,
    val startYFrac: Float,
    val speed: Float,
    val lengthDp: Float,
    val widthDp: Float,
    val alpha: Float
)

private data class SuctionMote(
    val angleRad: Float,
    val startDistFrac: Float,
    val radiusDp: Float,
    val phaseOffset: Float
)

private data class CosmicBurstParticle(
    val kind: BurstParticleKind,
    val angleRad: Float,
    val distFrac: Float,
    val sizeDp: Float,
    val spinDeg: Float,
    val useAccent: Boolean,
    val delayFrac: Float
)

@Composable
fun LuminaSpaceEntryHost(
    onExit: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val palette = rememberSpacePalette()
    val soundEngine = remember(context) { LuminaSpaceSoundEngine(context) }
    val lifecycleOwner = remember(context) { context.findActivity() as? LifecycleOwner }
    val preloadDeferred = remember { CompletableDeferred<SpacePreloadData>() }

    var phase by remember { mutableStateOf(SpaceEntryPhase.INTRO) }
    var preloadedData by remember { mutableStateOf<SpacePreloadData?>(null) }

    LaunchedEffect(Unit) {
        soundEngine.setBgmFadeFactor(0f)
        val loaded = withContext(Dispatchers.IO) {
            val installed = loadLaunchableApps(context)
            val savedPackages = if (LuminaSpaceStore.hasInitialized(context)) {
                LuminaSpaceStore.loadPackages(context)
            } else {
                val detected = installed.filter { it.isGame }.map { it.packageName }
                LuminaSpaceStore.savePackages(context, detected)
                detected
            }
            val installedMap = installed.associateBy { it.packageName }
            val resolvedGames = savedPackages.mapNotNull { installedMap[it] }
            val resolvedConfigs = resolvedGames.associate {
                it.packageName to SpaceAppConfigStore.load(context, it.packageName)
            }
            val resolvedAccents = resolvedGames.associate { app ->
                app.packageName to extractDominantAccent(app.icon, palette.primary)
            }
            SpacePreloadData(
                allApps = installed,
                games = resolvedGames,
                appConfigs = resolvedConfigs,
                accentCache = resolvedAccents
            )
        }
        preloadedData = loaded
        preloadDeferred.complete(loaded)
    }

    DisposableEffect(Unit) {
        val activity = context.findActivity()
        val previousOrientation = activity?.requestedOrientation
            ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

        val window = activity?.window
        val insetsController = window?.let { WindowCompat.getInsetsController(it, view) }
        insetsController?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insetsController?.hide(WindowInsetsCompat.Type.systemBars())

        onDispose {
            soundEngine.release()
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
            activity?.requestedOrientation = previousOrientation
        }
    }

    DisposableEffect(lifecycleOwner) {
        if (lifecycleOwner == null) {
            onDispose {}
        } else {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_PAUSE -> soundEngine.setActivityPaused(true)
                    Lifecycle.Event.ON_RESUME -> soundEngine.setActivityPaused(false)
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
            }
        }
    }

    BackHandler(enabled = phase != SpaceEntryPhase.READY) {
        onExit()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF04060C))
    ) {
        AnimatedContent(
            targetState = phase,
            transitionSpec = {
                val enter = fadeIn(tween(280)) + scaleIn(
                    initialScale = 0.95f,
                    animationSpec = spring(dampingRatio = 0.58f, stiffness = 340f)
                )
                val exit = fadeOut(tween(180))
                enter togetherWith exit
            },
            label = "luminaSpaceEntryPhase"
        ) { currentPhase ->
            when (currentPhase) {
                SpaceEntryPhase.INTRO -> {
                    SpaceRocketWelcomeIntro(
                        soundEngine = soundEngine,
                        palette = palette,
                        preloadDeferred = preloadDeferred,
                        onFinished = { loaded ->
                            preloadedData = loaded
                            phase = SpaceEntryPhase.READY
                        }
                    )
                }

                SpaceEntryPhase.READY -> {
                    LuminaSpaceScreenContent(
                        onBack = onExit,
                        sharedSoundEngine = soundEngine,
                        manageSystemBars = false,
                        preloadData = preloadedData,
                        fadeInBgmOnEnter = true
                    )
                }
            }
        }
    }
}

@Composable
private fun SpaceRocketWelcomeIntro(
    soundEngine: LuminaSpaceSoundEngine,
    palette: SpacePalette,
    preloadDeferred: CompletableDeferred<SpacePreloadData>,
    onFinished: (SpacePreloadData) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val accent = palette.primary
    val onAccent = if (accent.luminance() > 0.48f) Color(0xFF0A0F18) else Color(0xFFF7F9FC)

    val entryAnim = remember { Animatable(0f) }
    val ignAnim = remember { Animatable(0f) }
    val liftAnim = remember { Animatable(0f) }
    val settleAnim = remember { Animatable(0f) }
    val burstAnim = remember { Animatable(0f) }

    var bootStep by remember { mutableStateOf(SpaceBootStep.DAEMON) }
    var showWelcome by remember { mutableStateOf(false) }
    var fxClockSec by remember { mutableFloatStateOf(0f) }

    val padSmoke = remember { buildPadSmokePuffs() }
    val sparks = remember { buildIgnitionSparks() }
    val contrail = remember { buildContrailPuffs() }
    val starStreaks = remember { buildVerticalStarStreaks() }
    val suctionMotes = remember { buildSuctionMotes() }
    val burstParticles = remember { buildCosmicBurstParticles() }
    val sparklePath = remember { buildFourPointSparklePath() }
    val cloverPath = remember { buildMiniCloverPath() }

    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (isActive) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val delta = ((frameNanos - lastNanos) / 1_000_000_000.0).coerceIn(0.0, 0.08)
                    fxClockSec += delta.toFloat()
                }
                lastNanos = frameNanos
            }
        }
    }

    LaunchedEffect(Unit) {
        soundEngine.setBgmFadeFactor(0f)
        delay(70L)

        launch {
            entryAnim.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
        }

        bootStep = SpaceBootStep.DAEMON
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        soundEngine.play(SpaceSfx.ROCKET_CHARGE)
        ignAnim.animateTo(0.36f, tween(380, easing = LinearEasing))

        bootStep = SpaceBootStep.GAMES
        val gamesAnimJob = launch {
            ignAnim.animateTo(0.72f, tween(390, easing = LinearEasing))
        }
        val loaded = preloadDeferred.await()
        gamesAnimJob.join()

        bootStep = SpaceBootStep.PROFILE
        ignAnim.animateTo(1f, tween(360, easing = LinearEasing))

        bootStep = SpaceBootStep.READY
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        delay(170L)

        soundEngine.play(SpaceSfx.ROCKET_WHOOSH)
        launch {
            delay(560L)
            showWelcome = true
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            launch {
                burstAnim.animateTo(1f, tween(920, easing = FastOutSlowInEasing))
            }
            launch {
                settleAnim.animateTo(1f, tween(460, easing = FastOutSlowInEasing))
            }
        }

        liftAnim.animateTo(1f, tween(780, easing = LinearEasing))

        delay(860L)
        onFinished(loaded)
    }

    val entryAlpha = entryAnim.value
    val ign = ignAnim.value
    val lift = liftAnim.value
    val settle = settleAnim.value
    val burst = burstAnim.value
    val rocketSizeDp = 62.dp

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        val w = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val h = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val rocketPx = with(density) { rocketSizeDp.toPx() }
        val u = (h * 0.25f).coerceIn(with(density) { 74.dp.toPx() }, with(density) { 112.dp.toPx() })
        val cx = w * 0.5f
        val baseY = h * 0.56f
        val padY = baseY + rocketPx * 0.48f

        val anticipation = when {
            bootStep == SpaceBootStep.READY && lift <= 0.01f -> 1f
            ign > 0.72f && lift <= 0.01f -> ((ign - 0.72f) / 0.28f).coerceIn(0f, 1f)
            lift in 0.01f..0.14f -> 1f - (lift / 0.14f)
            else -> 0f
        }
        val anticipationPx = anticipation * with(density) { 9.dp.toPx() }

        val heavyTravel = 0.08f * lift + 0.92f * lift.pow(2.85f)
        val totalAscent = baseY + rocketPx * 1.95f
        val rocketBaseY = baseY + anticipationPx - heavyTravel * totalAscent

        val rumbleStrength = when {
            ign <= 0.01f -> 0f
            lift <= 0.01f -> ign * ign * with(density) { 3.4.dp.toPx() }
            else -> (1f - lift * 0.75f).coerceAtLeast(0f) * with(density) { 4.6.dp.toPx() }
        }
        val camShake = if (lift in 0.01f..0.68f) {
            sin(lift * PI.toFloat() / 0.68f) * with(density) { 3.4.dp.toPx() }
        } else {
            0f
        }
        val camOffsetX = sin(fxClockSec * 92f) * camShake
        val camOffsetY = cos(fxClockSec * 76f) * camShake * 0.55f

        val rocketX = cx + camOffsetX + sin(fxClockSec * 124f) * rumbleStrength
        val rocketY = rocketBaseY + camOffsetY + cos(fxClockSec * 102f) * rumbleStrength * 0.35f
        val nozzleY = rocketY + rocketPx * 0.28f

        val padGlowIntensity = when {
            ign <= 0.01f -> 0f
            lift <= 0.01f -> ign.pow(1.2f)
            else -> (1f - lift * 1.3f).coerceIn(0f, 1f)
        }

        val streakVelocity = when {
            lift <= 0.01f -> 0f
            settle <= 0.01f -> lift.pow(1.45f)
            else -> (1f - settle).coerceAtLeast(0f)
        }

        val speedFlashAlpha = if (lift in 0.56f..0.96f) {
            sin(((lift - 0.56f) / 0.40f) * PI.toFloat()).coerceIn(0f, 1f) * 0.24f
        } else {
            0f
        }

        LuminaSpaceBackdrop(
            warpProvider = { 0f },
            accentColor = accent,
            isAnimating = true
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            if (ign > 0.05f && lift < 0.22f) {
                drawIgnitionSuctionMotes(
                    motes = suctionMotes,
                    cx = rocketX,
                    cy = nozzleY + rocketPx * 0.14f,
                    clockSec = fxClockSec,
                    intensity = ign * (1f - (lift / 0.22f).coerceIn(0f, 1f)),
                    accent = accent,
                    u = u
                )
            }

            if (streakVelocity > 0.01f) {
                drawVerticalStarStreaks(
                    streaks = starStreaks,
                    clockSec = fxClockSec,
                    velocity = streakVelocity,
                    accent = accent
                )
            }

            if (padGlowIntensity > 0.005f) {
                drawLaunchpadGlow(
                    cx = cx + camOffsetX,
                    padY = padY + camOffsetY,
                    intensity = padGlowIntensity,
                    screenW = w,
                    screenH = h
                )
            }

            if (lift > 0.02f && settle < 0.99f) {
                drawRocketContrail(
                    puffs = contrail,
                    cx = cx + camOffsetX,
                    padY = padY + camOffsetY,
                    rocketNozzleY = nozzleY,
                    lift = lift,
                    settle = settle,
                    u = u
                )
            }

            if (ign > 0.04f && lift < 0.98f) {
                val power = if (lift <= 0.01f) {
                    0.18f + ign * 0.60f
                } else {
                    0.78f + (1f - (1f - lift).pow(2f)) * 0.80f
                }
                val flicker = 1f + 0.075f * sin(fxClockSec * 110f) + 0.045f * cos(fxClockSec * 172f)
                drawThrusterPlume(
                    nozzleX = rocketX,
                    nozzleY = nozzleY,
                    rocketPx = rocketPx,
                    power = power,
                    flicker = flicker,
                    machStrength = (ign * 0.45f + lift * 0.90f).coerceIn(0f, 1f)
                )
            }

            if (entryAlpha > 0.01f && rocketY > -rocketPx * 1.4f) {
                val auraStrength = (0.28f + ign * 0.44f + (if (lift > 0f) 0.30f else 0f)).coerceIn(0f, 1f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFFC978).copy(alpha = 0.24f * auraStrength * entryAlpha),
                            accent.copy(alpha = 0.14f * auraStrength * entryAlpha),
                            Color.Transparent
                        ),
                        center = Offset(rocketX, rocketY + rocketPx * 0.12f),
                        radius = rocketPx * 1.18f
                    ),
                    radius = rocketPx * 1.18f,
                    center = Offset(rocketX, rocketY + rocketPx * 0.12f)
                )
            }

            if (speedFlashAlpha > 0.005f) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            accent.copy(alpha = speedFlashAlpha),
                            Color.White.copy(alpha = speedFlashAlpha * 0.35f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = h * 0.58f
                    )
                )
            }

            if (showWelcome) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.24f),
                            accent.copy(alpha = 0.07f),
                            Color.Transparent
                        ),
                        center = Offset(cx, h * 0.5f),
                        radius = minOf(w, h) * 0.65f
                    ),
                    radius = minOf(w, h) * 0.65f,
                    center = Offset(cx, h * 0.5f)
                )

                if (burst > 0.005f && burst < 0.995f) {
                    drawCosmicWelcomeBurst(
                        particles = burstParticles,
                        cx = cx,
                        cy = h * 0.5f,
                        progress = burst,
                        accent = accent,
                        sparklePath = sparklePath,
                        cloverPath = cloverPath
                    )
                }
            }
        }

        if (entryAlpha > 0.01f && rocketY > -rocketPx * 1.4f) {
            val warmTint = lerp(
                Color.White,
                Color(0xFFFFF3DC),
                (ign * 0.45f + lift * 0.35f).coerceIn(0f, 0.65f)
            )
            val iconScaleX = (0.86f + entryAlpha * 0.14f) * (1f + anticipation * 0.05f - lift * 0.04f)
            val iconScaleY = (0.86f + entryAlpha * 0.14f) * (1f - anticipation * 0.05f + lift * 0.16f)
            val iconAlpha = entryAlpha * (1f - ((lift - 0.85f) / 0.15f).coerceIn(0f, 1f))

            Icon(
                imageVector = Icons.Rounded.RocketLaunch,
                contentDescription = null,
                tint = warmTint,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .size(rocketSizeDp)
                    .graphicsLayer {
                        translationX = rocketX - rocketPx * 0.5f
                        translationY = rocketY - rocketPx * 0.5f
                        scaleX = iconScaleX
                        scaleY = iconScaleY
                        rotationZ = -45f
                        alpha = iconAlpha
                    }
            )
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            if (ign > 0.06f && settle < 0.98f) {
                drawPadSmokeClouds(
                    puffs = padSmoke,
                    cx = cx + camOffsetX,
                    padY = padY + camOffsetY,
                    clockSec = fxClockSec,
                    ign = ign,
                    lift = lift,
                    settle = settle,
                    padGlow = padGlowIntensity,
                    u = u
                )
            }

            if (ign > 0.08f && lift < 0.70f) {
                drawPadSparks(
                    sparks = sparks,
                    cx = cx + camOffsetX,
                    padY = padY + camOffsetY,
                    clockSec = fxClockSec,
                    intensity = padGlowIntensity,
                    u = u
                )
            }
        }

        AnimatedVisibility(
            visible = !showWelcome && lift < 0.55f,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 26.dp),
            enter = fadeIn(tween(240)),
            exit = fadeOut(tween(180))
        ) {
            SpaceBootStatusFooter(
                step = bootStep,
                accent = accent,
                palette = palette
            )
        }

        AnimatedVisibility(
            visible = showWelcome,
            enter = fadeIn(tween(320)) +
                scaleIn(
                    initialScale = 0.86f,
                    animationSpec = spring(dampingRatio = 0.52f, stiffness = 320f)
                ) +
                slideInVertically(
                    animationSpec = spring(dampingRatio = 0.54f, stiffness = 320f)
                ) { it / 5 },
            exit = fadeOut(tween(180))
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = accent
                ) {
                    Text(
                        text = "LUMINA SPACE",
                        style = MaterialTheme.typography.labelMedium.copy(
                            letterSpacing = 1.6.sp
                        ),
                        fontWeight = FontWeight.Black,
                        color = onAccent,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }

                Text(
                    text = stringResource(R.string.space_welcome_title),
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 42.sp,
                        lineHeight = 46.sp,
                        letterSpacing = (-1.1).sp
                    ),
                    fontWeight = FontWeight.Black,
                    color = palette.onSurface
                )

                Text(
                    text = stringResource(R.string.space_welcome_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SpaceBootStatusFooter(
    step: SpaceBootStep,
    accent: Color,
    palette: SpacePalette
) {
    val isReady = step == SpaceBootStep.READY

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AnimatedContent(
            targetState = step,
            transitionSpec = {
                val enter = fadeIn(tween(190)) + slideInVertically(
                    animationSpec = spring(dampingRatio = 0.64f, stiffness = 420f)
                ) { it / 2 }
                val exit = fadeOut(tween(130)) + slideOutVertically(tween(140)) { -it / 2 }
                enter togetherWith exit
            },
            label = "spaceBootStepLabel"
        ) { current ->
            val currentReady = current == SpaceBootStep.READY
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (currentReady) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.24f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
                Text(
                    text = stringResource(current.labelRes),
                    style = MaterialTheme.typography.labelLarge.copy(
                        letterSpacing = 0.2.sp
                    ),
                    fontWeight = if (currentReady) FontWeight.ExtraBold else FontWeight.SemiBold,
                    color = if (currentReady) accent else palette.onSurface.copy(alpha = 0.88f)
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SpaceBootStep.entries.forEach { entry ->
                val isActive = entry == step
                val isCompleted = entry.ordinal < step.ordinal || isReady
                val dotWidth by animateDpAsState(
                    targetValue = if (isActive) 22.dp else 6.dp,
                    animationSpec = spring(dampingRatio = 0.56f, stiffness = 420f),
                    label = "bootDotWidth"
                )
                val dotColor by animateColorAsState(
                    targetValue = when {
                        isActive -> accent
                        isCompleted -> accent.copy(alpha = 0.58f)
                        else -> palette.onSurface.copy(alpha = 0.22f)
                    },
                    animationSpec = tween(220),
                    label = "bootDotColor"
                )
                Box(
                    modifier = Modifier
                        .width(dotWidth)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
        }
    }
}

private fun DrawScope.drawIgnitionSuctionMotes(
    motes: List<SuctionMote>,
    cx: Float,
    cy: Float,
    clockSec: Float,
    intensity: Float,
    accent: Color,
    u: Float
) {
    if (intensity <= 0.02f) return
    motes.forEach { m ->
        val age = (clockSec * 1.15f + m.phaseOffset) % 1f
        val dist = (1f - age).pow(1.4f) * u * 1.55f * m.startDistFrac + 10.dp.toPx()
        val px = cx + cos(m.angleRad) * dist
        val py = cy + sin(m.angleRad) * dist * 0.72f
        val fadeIn = (age / 0.20f).coerceIn(0f, 1f)
        val fadeOut = (1f - age).coerceIn(0f, 1f)
        val alpha = fadeIn * fadeOut * intensity * 0.72f
        if (alpha <= 0.01f) return@forEach

        drawCircle(
            color = if (m.phaseOffset > 0.5f) Color.White.copy(alpha = alpha) else accent.copy(alpha = alpha),
            radius = m.radiusDp.dp.toPx() * (0.6f + fadeOut * 0.5f),
            center = Offset(px, py)
        )
    }
}

private fun DrawScope.drawCosmicWelcomeBurst(
    particles: List<CosmicBurstParticle>,
    cx: Float,
    cy: Float,
    progress: Float,
    accent: Color,
    sparklePath: Path,
    cloverPath: Path
) {
    val maxSpan = minOf(size.width, size.height) * 0.68f
    particles.forEach { p ->
        val local = ((progress - p.delayFrac) / (1f - p.delayFrac)).coerceIn(0f, 1f)
        if (local <= 0.005f || local >= 0.995f) return@forEach

        val eased = 1f - (1f - local).pow(2.4f)
        val dist = eased * maxSpan * p.distFrac
        val px = cx + cos(p.angleRad) * dist * 1.32f
        val py = cy + sin(p.angleRad) * dist * 0.92f
        val fadeIn = (local / 0.14f).coerceIn(0f, 1f)
        val fadeOut = (1f - local).pow(1.55f)
        val alpha = fadeIn * fadeOut * 0.85f
        if (alpha <= 0.01f) return@forEach

        val color = if (p.useAccent) accent.copy(alpha = alpha) else Color.White.copy(alpha = alpha)
        val radiusPx = p.sizeDp.dp.toPx() * (0.55f + 0.55f * fadeIn) * (1f - local * 0.25f)

        when (p.kind) {
            BurstParticleKind.DOT -> {
                drawCircle(
                    color = color,
                    radius = radiusPx,
                    center = Offset(px, py)
                )
            }
            BurstParticleKind.SPARKLE -> {
                withTransform({
                    translate(left = px, top = py)
                    rotate(degrees = p.spinDeg * eased, pivot = Offset.Zero)
                    scale(scaleX = radiusPx, scaleY = radiusPx, pivot = Offset.Zero)
                }) {
                    drawPath(path = sparklePath, color = color)
                }
            }
            BurstParticleKind.CLOVER -> {
                withTransform({
                    translate(left = px, top = py)
                    rotate(degrees = p.spinDeg * eased, pivot = Offset.Zero)
                    scale(scaleX = radiusPx, scaleY = radiusPx, pivot = Offset.Zero)
                }) {
                    drawPath(path = cloverPath, color = color)
                }
            }
        }
    }
}

private fun DrawScope.drawThrusterPlume(
    nozzleX: Float,
    nozzleY: Float,
    rocketPx: Float,
    power: Float,
    flicker: Float,
    machStrength: Float
) {
    val rw = rocketPx * 0.24f
    val plumeLen = rocketPx * (0.55f + power * 2.35f) * flicker
    val outerW = rw * (0.90f + power * 0.45f) * (0.94f + (flicker - 1f) * 0.6f)

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFAA33).copy(alpha = (0.42f * power).coerceIn(0f, 0.55f)),
                Color(0xFFFF5722).copy(alpha = (0.16f * power).coerceIn(0f, 0.24f)),
                Color.Transparent
            ),
            center = Offset(nozzleX, nozzleY + plumeLen * 0.28f),
            radius = plumeLen * 0.72f
        ),
        radius = plumeLen * 0.72f,
        center = Offset(nozzleX, nozzleY + plumeLen * 0.28f)
    )

    val outerPath = Path().apply {
        moveTo(nozzleX - rw * 0.68f, nozzleY)
        cubicTo(
            nozzleX - outerW * 1.25f, nozzleY + plumeLen * 0.28f,
            nozzleX - outerW * 0.62f, nozzleY + plumeLen * 0.72f,
            nozzleX, nozzleY + plumeLen
        )
        cubicTo(
            nozzleX + outerW * 0.62f, nozzleY + plumeLen * 0.72f,
            nozzleX + outerW * 1.25f, nozzleY + plumeLen * 0.28f,
            nozzleX + rw * 0.68f, nozzleY
        )
        close()
    }
    drawPath(
        path = outerPath,
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFFFFB74D).copy(alpha = 0.94f),
                Color(0xFFFF6D1F).copy(alpha = 0.85f),
                Color(0xFFE63900).copy(alpha = 0.35f),
                Color.Transparent
            ),
            startY = nozzleY,
            endY = nozzleY + plumeLen
        )
    )

    val midLen = plumeLen * 0.74f
    val midW = outerW * 0.68f
    val midPath = Path().apply {
        moveTo(nozzleX - rw * 0.48f, nozzleY)
        cubicTo(
            nozzleX - midW * 1.15f, nozzleY + midLen * 0.32f,
            nozzleX - midW * 0.45f, nozzleY + midLen * 0.74f,
            nozzleX, nozzleY + midLen
        )
        cubicTo(
            nozzleX + midW * 0.45f, nozzleY + midLen * 0.74f,
            nozzleX + midW * 1.15f, nozzleY + midLen * 0.32f,
            nozzleX + rw * 0.48f, nozzleY
        )
        close()
    }
    drawPath(
        path = midPath,
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFFFFF5C2).copy(alpha = 0.96f),
                Color(0xFFFFC145).copy(alpha = 0.86f),
                Color.Transparent
            ),
            startY = nozzleY,
            endY = nozzleY + midLen
        )
    )

    val coreLen = plumeLen * 0.44f
    val coreW = outerW * 0.38f
    val corePath = Path().apply {
        moveTo(nozzleX - rw * 0.28f, nozzleY)
        cubicTo(
            nozzleX - coreW, nozzleY + coreLen * 0.40f,
            nozzleX - coreW * 0.35f, nozzleY + coreLen * 0.80f,
            nozzleX, nozzleY + coreLen
        )
        cubicTo(
            nozzleX + coreW * 0.35f, nozzleY + coreLen * 0.80f,
            nozzleX + coreW, nozzleY + coreLen * 0.40f,
            nozzleX + rw * 0.28f, nozzleY
        )
        close()
    }
    drawPath(
        path = corePath,
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.White,
                Color(0xFFFFF8DC).copy(alpha = 0.85f),
                Color.Transparent
            ),
            startY = nozzleY,
            endY = nozzleY + coreLen
        )
    )

    if (machStrength > 0.15f) {
        for (i in 1..3) {
            val dy = nozzleY + plumeLen * (0.14f * i)
            val mw = rw * (0.34f - i * 0.055f)
            val mh = rocketPx * (0.095f - i * 0.015f)
            drawOval(
                color = Color.White.copy(alpha = (0.58f - i * 0.13f) * machStrength),
                topLeft = Offset(nozzleX - mw, dy - mh),
                size = Size(mw * 2f, mh * 2f)
            )
        }
    }
}

private fun DrawScope.drawLaunchpadGlow(
    cx: Float,
    padY: Float,
    intensity: Float,
    screenW: Float,
    screenH: Float
) {
    val wideR = maxOf(screenW, screenH) * 0.46f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFC15A).copy(alpha = 0.34f * intensity),
                Color(0xFFFF6D1F).copy(alpha = 0.16f * intensity),
                Color.Transparent
            ),
            center = Offset(cx, padY + 10.dp.toPx()),
            radius = wideR
        ),
        radius = wideR,
        center = Offset(cx, padY + 10.dp.toPx())
    )

    val padHalfW = 76.dp.toPx() * (0.65f + intensity * 0.55f)
    drawLine(
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color.Transparent,
                Color(0xFFFFD580).copy(alpha = 0.55f * intensity),
                Color.White.copy(alpha = 0.72f * intensity),
                Color(0xFFFFD580).copy(alpha = 0.55f * intensity),
                Color.Transparent
            ),
            startX = cx - padHalfW,
            endX = cx + padHalfW
        ),
        start = Offset(cx - padHalfW, padY + 4.dp.toPx()),
        end = Offset(cx + padHalfW, padY + 4.dp.toPx()),
        strokeWidth = 2.6.dp.toPx(),
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawPadSmokeClouds(
    puffs: List<PadSmokePuff>,
    cx: Float,
    padY: Float,
    clockSec: Float,
    ign: Float,
    lift: Float,
    settle: Float,
    padGlow: Float,
    u: Float
) {
    val activeEnvelope = if (lift <= 0.01f) {
        (ign / 0.28f).coerceIn(0f, 1f)
    } else {
        (1f - settle) * (1f - ((lift - 0.45f) / 0.55f).coerceIn(0f, 0.78f))
    }.coerceIn(0f, 1f)
    if (activeEnvelope <= 0.005f) return

    val smokeClock = clockSec * 0.95f
    val spreadBoost = 0.65f + ign * 0.48f + lift * 0.80f

    puffs.forEach { puff ->
        val age = (smokeClock + puff.phaseOffset) % 1f
        val distX = puff.side * (10.dp.toPx() + age.pow(0.76f) * u * 2.45f * puff.speedX * spreadBoost)
        val curlUp = -age * age * u * 0.68f * puff.liftY
        val px = cx + distX
        val py = padY + 8.dp.toPx() + curlUp + sin(age * 6.28f) * 3.dp.toPx()
        val radius = puff.baseRadiusDp.dp.toPx() * (0.48f + age * 1.48f) * (0.85f + lift * 0.35f)
        val fadeIn = (age / 0.16f).coerceIn(0f, 1f)
        val fadeOut = (1f - age).pow(1.35f)
        val alpha = fadeIn * fadeOut * activeEnvelope * 0.36f
        if (alpha <= 0.004f) return@forEach

        val centerHeat = ((1f - age * 1.45f) * padGlow * puff.warmth).coerceIn(0f, 1f)
        val coreColor = Color(
            red = (0.76f + 0.24f * centerHeat).coerceIn(0f, 1f),
            green = (0.80f + 0.02f * centerHeat).coerceIn(0f, 1f),
            blue = (0.88f - 0.46f * centerHeat).coerceIn(0f, 1f),
            alpha = alpha
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    coreColor,
                    coreColor.copy(alpha = alpha * 0.45f),
                    Color.Transparent
                ),
                center = Offset(px, py),
                radius = radius
            ),
            radius = radius,
            center = Offset(px, py)
        )
    }
}

private fun DrawScope.drawRocketContrail(
    puffs: List<ContrailPuff>,
    cx: Float,
    padY: Float,
    rocketNozzleY: Float,
    lift: Float,
    settle: Float,
    u: Float
) {
    val trailSpan = (padY - rocketNozzleY).coerceAtLeast(0f)
    if (trailSpan <= 4f) return

    val fadeAll = (1f - settle).coerceIn(0f, 1f)

    drawLine(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFFFFD180).copy(alpha = 0.26f * fadeAll * (1f - lift * 0.35f)),
                Color(0xFFD8E0EC).copy(alpha = 0.14f * fadeAll),
                Color.Transparent
            ),
            startY = rocketNozzleY.coerceAtLeast(0f),
            endY = padY
        ),
        start = Offset(cx, rocketNozzleY.coerceAtLeast(0f)),
        end = Offset(cx, padY),
        strokeWidth = (u * 0.25f) * (1f + settle * 0.65f),
        cap = StrokeCap.Round
    )

    puffs.forEach { puff ->
        val y = padY - puff.trailFrac * (padY + u * 0.5f)
        if (y < rocketNozzleY + u * 0.12f) return@forEach
        val distBelowNozzle = ((y - rocketNozzleY) / (padY + u)).coerceIn(0f, 1f)
        val driftDown = settle * 26.dp.toPx()
        val px = cx + puff.driftX * (10.dp.toPx() + distBelowNozzle * 24.dp.toPx() + settle * 16.dp.toPx())
        val py = y + driftDown
        val r = puff.baseRadiusDp.dp.toPx() * (0.75f + distBelowNozzle * 1.15f + settle * 0.55f)
        val alpha = puff.alphaScale * fadeAll * (1f - distBelowNozzle * 0.45f) * 0.26f
        if (alpha <= 0.004f) return@forEach

        val warm = (1f - distBelowNozzle * 2.2f).coerceIn(0f, 1f) * (1f - settle)
        val col = Color(
            red = (0.82f + 0.18f * warm).coerceIn(0f, 1f),
            green = (0.85f - 0.04f * warm).coerceIn(0f, 1f),
            blue = (0.91f - 0.36f * warm).coerceIn(0f, 1f),
            alpha = alpha
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(col, col.copy(alpha = alpha * 0.4f), Color.Transparent),
                center = Offset(px, py),
                radius = r
            ),
            radius = r,
            center = Offset(px, py)
        )
    }
}

private fun DrawScope.drawPadSparks(
    sparks: List<IgnitionSpark>,
    cx: Float,
    padY: Float,
    clockSec: Float,
    intensity: Float,
    u: Float
) {
    if (intensity <= 0.05f) return
    val clock = clockSec * 1.65f
    sparks.forEach { sp ->
        val age = (clock + sp.phaseOffset) % 1f
        val dx = sp.side * age * u * 1.95f * sp.speedX
        val dy = -age * u * 0.72f * sp.speedY + age * age * u * 0.92f
        val px = cx + dx
        val py = padY + 3.dp.toPx() + dy
        val alpha = (1f - age).pow(1.4f) * intensity * 0.92f
        if (alpha <= 0.02f) return@forEach

        drawCircle(
            color = if (age < 0.35f) Color(0xFFFFF4C2).copy(alpha = alpha) else Color(0xFFFF8A33).copy(alpha = alpha),
            radius = sp.radiusDp.dp.toPx() * (1f - age * 0.5f),
            center = Offset(px, py)
        )
    }
}

private fun DrawScope.drawVerticalStarStreaks(
    streaks: List<VerticalStarStreak>,
    clockSec: Float,
    velocity: Float,
    accent: Color
) {
    val w = size.width
    val h = size.height
    streaks.forEachIndexed { idx, st ->
        val rawY = (st.startYFrac + clockSec * 1.95f * st.speed * (0.45f + velocity * 1.15f)) % 1.28f
        val y = (rawY - 0.14f) * h
        val x = st.xFrac * w
        val len = st.lengthDp.dp.toPx() * (0.45f + velocity * 1.65f)
        val alpha = (st.alpha * velocity).coerceIn(0f, 0.85f)
        if (alpha <= 0.01f) return@forEachIndexed

        val tint = if (idx % 4 == 0) accent.copy(alpha = alpha) else Color.White.copy(alpha = alpha)
        drawLine(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    tint
                ),
                startY = y - len,
                endY = y
            ),
            start = Offset(x, y - len),
            end = Offset(x, y),
            strokeWidth = st.widthDp.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

private fun buildFourPointSparklePath(): Path {
    val inner = 0.24f
    return Path().apply {
        moveTo(0f, -1f)
        quadraticTo(inner * 0.4f, -inner * 0.4f, 1f, 0f)
        quadraticTo(inner * 0.4f, inner * 0.4f, 0f, 1f)
        quadraticTo(-inner * 0.4f, inner * 0.4f, -1f, 0f)
        quadraticTo(-inner * 0.4f, -inner * 0.4f, 0f, -1f)
        close()
    }
}

private fun buildMiniCloverPath(): Path {
    val steps = 48
    val path = Path()
    val twoPi = (PI * 2.0).toFloat()
    for (i in 0 until steps) {
        val theta = twoPi * i / steps.toFloat()
        val r = 0.82f + 0.22f * cos(4f * theta)
        val x = r * cos(theta)
        val y = r * sin(theta)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

private fun buildPadSmokePuffs(): List<PadSmokePuff> {
    val rng = Random(20261203)
    return List(32) { idx ->
        val side = if (idx % 2 == 0) -1f else 1f
        PadSmokePuff(
            side = side,
            speedX = 0.45f + rng.nextFloat() * 0.85f,
            liftY = 0.25f + rng.nextFloat() * 0.95f,
            baseRadiusDp = 16f + rng.nextFloat() * 20f,
            phaseOffset = rng.nextFloat(),
            warmth = 0.55f + rng.nextFloat() * 0.45f
        )
    }
}

private fun buildIgnitionSparks(): List<IgnitionSpark> {
    val rng = Random(4041203)
    return List(22) { idx ->
        IgnitionSpark(
            side = if (idx % 2 == 0) -1f else 1f,
            speedX = 0.40f + rng.nextFloat() * 0.95f,
            speedY = 0.30f + rng.nextFloat() * 0.85f,
            radiusDp = 1.2f + rng.nextFloat() * 1.6f,
            phaseOffset = rng.nextFloat()
        )
    }
}

private fun buildContrailPuffs(): List<ContrailPuff> {
    val rng = Random(7781203)
    return List(22) { idx ->
        ContrailPuff(
            trailFrac = (idx.toFloat() / 22f) + rng.nextFloat() * 0.04f,
            driftX = (rng.nextFloat() - 0.5f) * 2f,
            baseRadiusDp = 13f + rng.nextFloat() * 14f,
            alphaScale = 0.55f + rng.nextFloat() * 0.45f
        )
    }
}

private fun buildVerticalStarStreaks(): List<VerticalStarStreak> {
    val rng = Random(9911203)
    return List(46) {
        VerticalStarStreak(
            xFrac = 0.02f + rng.nextFloat() * 0.96f,
            startYFrac = rng.nextFloat(),
            speed = 0.65f + rng.nextFloat() * 1.05f,
            lengthDp = 22f + rng.nextFloat() * 42f,
            widthDp = 0.9f + rng.nextFloat() * 1.3f,
            alpha = 0.28f + rng.nextFloat() * 0.54f
        )
    }
}

private fun buildSuctionMotes(): List<SuctionMote> {
    val rng = Random(5121203)
    return List(24) {
        SuctionMote(
            angleRad = rng.nextFloat() * (PI * 2.0).toFloat(),
            startDistFrac = 0.55f + rng.nextFloat() * 0.70f,
            radiusDp = 1.1f + rng.nextFloat() * 1.5f,
            phaseOffset = rng.nextFloat()
        )
    }
}

private fun buildCosmicBurstParticles(): List<CosmicBurstParticle> {
    val rng = Random(8081203)
    return List(28) { idx ->
        val baseAngle = (idx.toFloat() / 28f) * (PI * 2.0).toFloat()
        val jitter = (rng.nextFloat() - 0.5f) * 0.22f
        val kind = when {
            idx % 5 == 0 -> BurstParticleKind.CLOVER
            idx % 2 == 0 -> BurstParticleKind.SPARKLE
            else -> BurstParticleKind.DOT
        }
        CosmicBurstParticle(
            kind = kind,
            angleRad = baseAngle + jitter,
            distFrac = 0.42f + rng.nextFloat() * 0.68f,
            sizeDp = when (kind) {
                BurstParticleKind.CLOVER -> 5.5f + rng.nextFloat() * 4.5f
                BurstParticleKind.SPARKLE -> 4.2f + rng.nextFloat() * 4.2f
                BurstParticleKind.DOT -> 1.8f + rng.nextFloat() * 2.2f
            },
            spinDeg = (rng.nextFloat() - 0.5f) * 140f,
            useAccent = idx % 3 != 0,
            delayFrac = rng.nextFloat() * 0.14f
        )
    }
}

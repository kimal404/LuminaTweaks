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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class SpaceEntryPhase {
    INTRO,
    READY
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
    val accent = palette.primary
    val onAccent = if (accent.luminance() > 0.48f) Color(0xFF0A0F18) else Color(0xFFF7F9FC)

    val timeline = remember { Animatable(0f) }
    var showWelcome by remember { mutableStateOf(false) }

    val padSmoke = remember { buildPadSmokePuffs() }
    val sparks = remember { buildIgnitionSparks() }
    val contrail = remember { buildContrailPuffs() }
    val starStreaks = remember { buildVerticalStarStreaks() }

    LaunchedEffect(Unit) {
        soundEngine.setBgmFadeFactor(0f)
        delay(90L)

        launch {
            delay(170L)
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            soundEngine.play(SpaceSfx.ROCKET_CHARGE)
        }
        launch {
            delay(960L)
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            soundEngine.play(SpaceSfx.ROCKET_WHOOSH)
        }
        launch {
            delay(2020L)
            showWelcome = true
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }

        timeline.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 2320, easing = LinearEasing)
        )

        delay(1080L)
        val loaded = preloadDeferred.await()
        onFinished(loaded)
    }

    val t = timeline.value

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        LuminaSpaceBackdrop(
            warpProvider = { 0f },
            accentColor = accent,
            isAnimating = true
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            val u = (h * 0.25f).coerceIn(74.dp.toPx(), 114.dp.toPx())
            val cx = w * 0.5f
            val baseY = h * 0.63f
            val padY = baseY + u * 0.55f

            val entryAlpha = (t / 0.08f).coerceIn(0f, 1f)
            val ign = ((t - 0.08f) / 0.35f).coerceIn(0f, 1f)
            val lift = ((t - 0.43f) / 0.45f).coerceIn(0f, 1f)
            val settle = ((t - 0.84f) / 0.16f).coerceIn(0f, 1f)

            val heavyTravel = 0.06f * lift + 0.94f * lift.pow(3.2f)
            val totalAscent = baseY + u * 1.45f
            val rocketBaseY = baseY - heavyTravel * totalAscent

            val rumbleStrength = when {
                t < 0.08f -> 0f
                t < 0.43f -> ign * ign * 3.4.dp.toPx()
                else -> (1f - lift * 0.72f).coerceAtLeast(0f) * 4.4.dp.toPx()
            }
            val camShake = if (lift in 0.01f..0.62f) {
                sin(lift * PI.toFloat() / 0.62f) * 3.2.dp.toPx()
            } else {
                0f
            }
            val camOffsetX = sin(t * 215f) * camShake
            val camOffsetY = cos(t * 175f) * camShake * 0.55f

            val rocketX = cx + camOffsetX + sin(t * 290f) * rumbleStrength
            val rocketY = rocketBaseY + camOffsetY + cos(t * 240f) * rumbleStrength * 0.35f

            val streakVelocity = when {
                lift <= 0.02f -> 0f
                lift < 1f -> lift.pow(1.65f)
                else -> (1f - settle).coerceAtLeast(0f)
            }
            if (streakVelocity > 0.01f) {
                drawVerticalStarStreaks(
                    streaks = starStreaks,
                    timeNorm = t,
                    velocity = streakVelocity
                )
            }

            val padGlowIntensity = when {
                t < 0.08f -> 0f
                t < 0.43f -> ign.pow(1.25f)
                else -> (1f - lift * 1.25f).coerceIn(0f, 1f)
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
                    rocketNozzleY = rocketY + u * 0.50f,
                    lift = lift,
                    settle = settle,
                    u = u
                )
            }

            if (t >= 0.08f && lift < 0.98f) {
                val nozzleX = rocketX
                val nozzleY = rocketY + u * 0.50f
                val power = when {
                    t < 0.43f -> 0.18f + ign * 0.58f
                    else -> 0.76f + (1f - (1f - lift).pow(2f)) * 0.74f
                }
                val flicker = 1f + 0.07f * sin(t * 260f) + 0.045f * cos(t * 410f)
                drawThrusterPlume(
                    nozzleX = nozzleX,
                    nozzleY = nozzleY,
                    u = u,
                    power = power,
                    flicker = flicker,
                    machStrength = (ign * 0.45f + lift * 0.85f).coerceIn(0f, 1f)
                )
            }

            if (entryAlpha > 0.01f && rocketY > -u * 1.25f) {
                val underGlow = (ign * 0.65f + (if (lift > 0f) 0.35f else 0f)).coerceIn(0f, 1f)
                drawCustomRocket(
                    rx = rocketX,
                    ry = rocketY,
                    u = u,
                    accent = accent,
                    alpha = entryAlpha,
                    underGlow = underGlow
                )
            }

            if (t >= 0.10f && settle < 0.98f) {
                drawPadSmokeClouds(
                    puffs = padSmoke,
                    cx = cx + camOffsetX,
                    padY = padY + camOffsetY,
                    t = t,
                    ign = ign,
                    lift = lift,
                    settle = settle,
                    padGlow = padGlowIntensity,
                    u = u
                )
            }

            if (t in 0.12f..0.72f) {
                drawPadSparks(
                    sparks = sparks,
                    cx = cx + camOffsetX,
                    padY = padY + camOffsetY,
                    t = t,
                    intensity = padGlowIntensity,
                    u = u
                )
            }

            if (showWelcome) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.22f),
                            accent.copy(alpha = 0.06f),
                            Color.Transparent
                        ),
                        center = Offset(cx, h * 0.5f),
                        radius = minOf(w, h) * 0.62f
                    ),
                    radius = minOf(w, h) * 0.62f,
                    center = Offset(cx, h * 0.5f)
                )
            }
        }

        AnimatedVisibility(
            visible = showWelcome,
            enter = fadeIn(tween(340)) +
                scaleIn(
                    initialScale = 0.86f,
                    animationSpec = spring(dampingRatio = 0.54f, stiffness = 310f)
                ) +
                slideInVertically(
                    animationSpec = spring(dampingRatio = 0.56f, stiffness = 310f)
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
                    text = "Selamat Datang",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 42.sp,
                        lineHeight = 46.sp,
                        letterSpacing = (-1.1).sp
                    ),
                    fontWeight = FontWeight.Black,
                    color = palette.onSurface
                )

                Text(
                    text = "Ruang konsol siap dimainkan",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onSurfaceVariant
                )
            }
        }
    }
}

private fun DrawScope.drawCustomRocket(
    rx: Float,
    ry: Float,
    u: Float,
    accent: Color,
    alpha: Float,
    underGlow: Float
) {
    val rw = u * 0.22f
    val tipY = ry - u * 0.58f
    val bodyBottomY = ry + u * 0.37f
    val nozzleTopY = ry + u * 0.35f
    val nozzleBottomY = ry + u * 0.50f

    val leftFin = Path().apply {
        moveTo(rx - rw * 0.90f, ry + u * 0.06f)
        cubicTo(
            rx - rw * 1.85f, ry + u * 0.20f,
            rx - rw * 2.25f, ry + u * 0.34f,
            rx - rw * 2.15f, ry + u * 0.48f
        )
        lineTo(rx - rw * 0.98f, ry + u * 0.34f)
        close()
    }
    val rightFin = Path().apply {
        moveTo(rx + rw * 0.90f, ry + u * 0.06f)
        cubicTo(
            rx + rw * 1.85f, ry + u * 0.20f,
            rx + rw * 2.25f, ry + u * 0.34f,
            rx + rw * 2.15f, ry + u * 0.48f
        )
        lineTo(rx + rw * 0.98f, ry + u * 0.34f)
        close()
    }

    drawPath(
        path = leftFin,
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFF4B5568).copy(alpha = alpha),
                Color(0xFF28303E).copy(alpha = alpha)
            ),
            start = Offset(rx - rw * 2.2f, ry + u * 0.1f),
            end = Offset(rx - rw * 0.8f, ry + u * 0.48f)
        )
    )
    drawPath(
        path = rightFin,
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFF353E4E).copy(alpha = alpha),
                Color(0xFF1A202B).copy(alpha = alpha)
            ),
            start = Offset(rx + rw * 0.8f, ry + u * 0.1f),
            end = Offset(rx + rw * 2.2f, ry + u * 0.48f)
        )
    )

    val nozzlePath = Path().apply {
        moveTo(rx - rw * 0.56f, nozzleTopY)
        lineTo(rx + rw * 0.56f, nozzleTopY)
        lineTo(rx + rw * 0.78f, nozzleBottomY)
        lineTo(rx - rw * 0.78f, nozzleBottomY)
        close()
    }
    drawPath(
        path = nozzlePath,
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color(0xFF566074).copy(alpha = alpha),
                Color(0xFF2B3240).copy(alpha = alpha),
                Color(0xFF181D26).copy(alpha = alpha)
            ),
            startX = rx - rw * 0.8f,
            endX = rx + rw * 0.8f
        )
    )

    if (underGlow > 0.02f) {
        drawOval(
            color = Color(0xFFFFE082).copy(alpha = (underGlow * 0.95f * alpha).coerceIn(0f, 1f)),
            topLeft = Offset(rx - rw * 0.64f, nozzleBottomY - u * 0.03f),
            size = Size(rw * 1.28f, u * 0.06f)
        )
    }

    val bodyPath = Path().apply {
        moveTo(rx, tipY)
        cubicTo(
            rx + rw * 0.78f, ry - u * 0.40f,
            rx + rw * 1.04f, ry - u * 0.12f,
            rx + rw, ry + u * 0.14f
        )
        lineTo(rx + rw * 0.84f, bodyBottomY)
        lineTo(rx - rw * 0.84f, bodyBottomY)
        lineTo(rx - rw, ry + u * 0.14f)
        cubicTo(
            rx - rw * 1.04f, ry - u * 0.12f,
            rx - rw * 0.78f, ry - u * 0.40f,
            rx, tipY
        )
        close()
    }
    drawPath(
        path = bodyPath,
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color(0xFFF6F8FC).copy(alpha = alpha),
                Color(0xFFDCE3EF).copy(alpha = alpha),
                Color(0xFF9AA5BA).copy(alpha = alpha)
            ),
            startX = rx - rw,
            endX = rx + rw
        )
    )

    val noseCapPath = Path().apply {
        moveTo(rx, tipY)
        cubicTo(
            rx + rw * 0.56f, ry - u * 0.44f,
            rx + rw * 0.76f, ry - u * 0.34f,
            rx + rw * 0.80f, ry - u * 0.27f
        )
        lineTo(rx - rw * 0.80f, ry - u * 0.27f)
        cubicTo(
            rx - rw * 0.76f, ry - u * 0.34f,
            rx - rw * 0.56f, ry - u * 0.44f,
            rx, tipY
        )
        close()
    }
    drawPath(
        path = noseCapPath,
        brush = Brush.horizontalGradient(
            colors = listOf(
                accent.copy(alpha = alpha),
                accent.copy(alpha = alpha * 0.72f)
            ),
            startX = rx - rw * 0.8f,
            endX = rx + rw * 0.8f
        )
    )

    val bandTop = ry + u * 0.24f
    val bandBottom = ry + u * 0.32f
    val lowerBand = Path().apply {
        moveTo(rx - rw * 0.94f, bandTop)
        lineTo(rx + rw * 0.94f, bandTop)
        lineTo(rx + rw * 0.88f, bandBottom)
        lineTo(rx - rw * 0.88f, bandBottom)
        close()
    }
    drawPath(
        path = lowerBand,
        color = accent.copy(alpha = 0.86f * alpha)
    )

    val winCy = ry - u * 0.07f
    val winR = rw * 0.44f
    drawCircle(
        color = Color(0xFF394457).copy(alpha = alpha),
        radius = winR * 1.24f,
        center = Offset(rx, winCy)
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF4788FF).copy(alpha = alpha),
                Color(0xFF0E1D38).copy(alpha = alpha)
            ),
            center = Offset(rx - winR * 0.25f, winCy - winR * 0.25f),
            radius = winR * 1.25f
        ),
        radius = winR,
        center = Offset(rx, winCy)
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.78f * alpha),
        radius = winR * 0.26f,
        center = Offset(rx - winR * 0.32f, winCy - winR * 0.32f)
    )

    val centerKeel = Path().apply {
        moveTo(rx, ry + u * 0.16f)
        lineTo(rx + rw * 0.14f, ry + u * 0.45f)
        lineTo(rx - rw * 0.14f, ry + u * 0.45f)
        close()
    }
    drawPath(
        path = centerKeel,
        color = Color(0xFF2D3647).copy(alpha = alpha)
    )

    if (underGlow > 0.05f) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFFB74D).copy(alpha = 0.38f * underGlow * alpha),
                    Color.Transparent
                ),
                center = Offset(rx, bodyBottomY + u * 0.05f),
                radius = rw * 2.1f
            ),
            radius = rw * 2.1f,
            center = Offset(rx, bodyBottomY + u * 0.05f)
        )
    }
}

private fun DrawScope.drawThrusterPlume(
    nozzleX: Float,
    nozzleY: Float,
    u: Float,
    power: Float,
    flicker: Float,
    machStrength: Float
) {
    val rw = u * 0.22f
    val plumeLen = u * (0.45f + power * 1.75f) * flicker
    val outerW = rw * (0.85f + power * 0.42f) * (0.94f + (flicker - 1f) * 0.6f)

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
        moveTo(nozzleX - rw * 0.66f, nozzleY)
        cubicTo(
            nozzleX - outerW * 1.25f, nozzleY + plumeLen * 0.28f,
            nozzleX - outerW * 0.62f, nozzleY + plumeLen * 0.72f,
            nozzleX, nozzleY + plumeLen
        )
        cubicTo(
            nozzleX + outerW * 0.62f, nozzleY + plumeLen * 0.72f,
            nozzleX + outerW * 1.25f, nozzleY + plumeLen * 0.28f,
            nozzleX + rw * 0.66f, nozzleY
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
            val mh = u * (0.075f - i * 0.012f)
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
    t: Float,
    ign: Float,
    lift: Float,
    settle: Float,
    padGlow: Float,
    u: Float
) {
    val activeEnvelope = when {
        t < 0.10f -> 0f
        t < 0.43f -> ((t - 0.10f) / 0.18f).coerceIn(0f, 1f)
        else -> (1f - settle) * (1f - ((lift - 0.55f) / 0.45f).coerceIn(0f, 0.72f))
    }.coerceIn(0f, 1f)
    if (activeEnvelope <= 0.005f) return

    val smokeClock = (t - 0.10f).coerceAtLeast(0f) * 2.15f
    val spreadBoost = 0.65f + ign * 0.45f + lift * 0.75f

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
        strokeWidth = (u * 0.28f) * (1f + settle * 0.65f),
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
    t: Float,
    intensity: Float,
    u: Float
) {
    if (intensity <= 0.05f) return
    val clock = (t - 0.12f).coerceAtLeast(0f) * 3.4f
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
    timeNorm: Float,
    velocity: Float
) {
    val w = size.width
    val h = size.height
    streaks.forEach { st ->
        val rawY = (st.startYFrac + timeNorm * 3.8f * st.speed * (0.35f + velocity * 0.95f)) % 1.25f
        val y = (rawY - 0.12f) * h
        val x = st.xFrac * w
        val len = st.lengthDp.dp.toPx() * (0.35f + velocity * 1.45f)
        val alpha = (st.alpha * velocity).coerceIn(0f, 0.78f)
        if (alpha <= 0.01f) return@forEach

        drawLine(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.White.copy(alpha = alpha)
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
    return List(30) {
        VerticalStarStreak(
            xFrac = 0.03f + rng.nextFloat() * 0.94f,
            startYFrac = rng.nextFloat(),
            speed = 0.55f + rng.nextFloat() * 0.95f,
            lengthDp = 18f + rng.nextFloat() * 34f,
            widthDp = 0.9f + rng.nextFloat() * 1.1f,
            alpha = 0.24f + rng.nextFloat() * 0.48f
        )
    }
}

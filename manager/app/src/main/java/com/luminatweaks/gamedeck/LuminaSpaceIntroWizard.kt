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
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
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

private enum class IntroSubPhase {
    PREPARE,
    LIFTOFF,
    WELCOME
}

private data class LaunchSpark(
    val angleRad: Float,
    val speed: Float,
    val radiusDp: Float,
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
                    initialScale = 0.94f,
                    animationSpec = spring(dampingRatio = 0.56f, stiffness = 340f)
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
    var subPhase by remember { mutableStateOf(IntroSubPhase.PREPARE) }

    val enterScale = remember { Animatable(0.68f) }
    val chargeAnim = remember { Animatable(0f) }
    val launchAnim = remember { Animatable(0f) }
    val warpAnim = remember { Animatable(0f) }
    val sparks = remember { buildLaunchSparks() }

    LaunchedEffect(Unit) {
        soundEngine.setBgmFadeFactor(0f)
        delay(120L)
        launch {
            enterScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.50f, stiffness = 340f)
            )
        }
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        soundEngine.play(SpaceSfx.ROCKET_CHARGE)
        chargeAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1050, easing = FastOutSlowInEasing)
        )

        subPhase = IntroSubPhase.LIFTOFF
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        soundEngine.play(SpaceSfx.ROCKET_WHOOSH)
        launch {
            warpAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 760, easing = FastOutLinearInEasing)
            )
        }
        launchAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 900, easing = FastOutLinearInEasing)
        )

        subPhase = IntroSubPhase.WELCOME
        launch {
            warpAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 560, easing = LinearOutSlowInEasing)
            )
        }
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        delay(1220L)

        val loaded = preloadDeferred.await()
        onFinished(loaded)
    }

    val charge = chargeAnim.value
    val flight = launchAnim.value
    val anticipation = if (subPhase == IntroSubPhase.PREPARE && charge > 0.78f) {
        val t = ((charge - 0.78f) / 0.22f).coerceIn(0f, 1f)
        sin(t * PI.toFloat() * 0.5f)
    } else if (subPhase == IntroSubPhase.LIFTOFF && flight < 0.14f) {
        1f - (flight / 0.14f)
    } else {
        0f
    }

    val shakeIntensity = when (subPhase) {
        IntroSubPhase.PREPARE -> (charge * charge) * 4.2f
        IntroSubPhase.LIFTOFF -> (1f - flight * 0.85f).coerceAtLeast(0f) * 5.2f
        IntroSubPhase.WELCOME -> 0f
    }
    val shakeClock = if (subPhase == IntroSubPhase.PREPARE) charge * 95f else 95f + flight * 150f
    val shakeX = sin(shakeClock) * shakeIntensity
    val shakeY = cos(shakeClock * 1.3f) * shakeIntensity * 0.45f

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        LuminaSpaceBackdrop(
            warpProvider = { warpAnim.value },
            accentColor = accent,
            isAnimating = true
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f
            val baseCy = size.height * 0.50f

            if (subPhase == IntroSubPhase.PREPARE) {
                val ringRadius = 56.dp.toPx() * (0.94f + charge * 0.08f)
                val arcTopLeft = Offset(cx - ringRadius, baseCy - ringRadius)
                val arcSize = Size(ringRadius * 2f, ringRadius * 2f)

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.22f * charge),
                            accent.copy(alpha = 0.06f * charge),
                            Color.Transparent
                        ),
                        center = Offset(cx, baseCy),
                        radius = 128.dp.toPx() * (0.75f + charge * 0.45f)
                    ),
                    radius = 128.dp.toPx() * (0.75f + charge * 0.45f),
                    center = Offset(cx, baseCy)
                )

                drawArc(
                    color = accent.copy(alpha = 0.20f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )

                drawArc(
                    color = accent.copy(alpha = 0.92f),
                    startAngle = -90f,
                    sweepAngle = 360f * charge,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
                )

                val preFlameLen = (10.dp.toPx() + charge * 26.dp.toPx()) * (0.85f + 0.15f * sin(charge * 65f))
                val preFlameY = baseCy + anticipation * 16.dp.toPx() + 34.dp.toPx()
                drawLine(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.72f * charge),
                            accent.copy(alpha = 0.62f * charge),
                            Color.Transparent
                        ),
                        startY = preFlameY,
                        endY = preFlameY + preFlameLen
                    ),
                    start = Offset(cx + shakeX, preFlameY),
                    end = Offset(cx + shakeX, preFlameY + preFlameLen),
                    strokeWidth = (6.dp.toPx() + charge * 5.dp.toPx()),
                    cap = StrokeCap.Round
                )
            }

            if (subPhase == IntroSubPhase.LIFTOFF) {
                val rocketY = baseCy + anticipation * 16.dp.toPx() - flight * flight * size.height * 1.02f
                val fadeTail = (1f - ((flight - 0.80f) / 0.20f).coerceIn(0f, 1f))

                val wave1 = (flight * 1.45f).coerceIn(0f, 1f)
                if (wave1 < 1f) {
                    val r1 = 36.dp.toPx() + wave1 * size.minDimension * 0.72f
                    drawCircle(
                        color = accent.copy(alpha = (1f - wave1) * 0.52f),
                        radius = r1,
                        center = Offset(cx, baseCy + 18.dp.toPx()),
                        style = Stroke(width = (3.8.dp.toPx() * (1f - wave1)).coerceAtLeast(0.8f))
                    )
                }

                val wave2 = ((flight - 0.10f) * 1.35f).coerceIn(0f, 1f)
                if (wave2 > 0f && wave2 < 1f) {
                    val r2 = 28.dp.toPx() + wave2 * size.minDimension * 0.92f
                    drawCircle(
                        color = Color.White.copy(alpha = (1f - wave2) * 0.30f),
                        radius = r2,
                        center = Offset(cx, baseCy + 18.dp.toPx()),
                        style = Stroke(width = (2.4.dp.toPx() * (1f - wave2)).coerceAtLeast(0.6f))
                    )
                }

                sparks.forEach { sp ->
                    val local = ((flight - sp.delayFrac) / (1f - sp.delayFrac)).coerceIn(0f, 1f)
                    if (local <= 0f || local >= 1f) return@forEach
                    val dist = local * size.minDimension * 0.56f * sp.speed
                    val sx = cx + cos(sp.angleRad) * dist
                    val sy = baseCy + 22.dp.toPx() + sin(sp.angleRad) * dist + local * local * 72.dp.toPx()
                    val alpha = (1f - local) * 0.85f
                    drawCircle(
                        color = if (sp.speed > 0.75f) Color.White.copy(alpha = alpha) else accent.copy(alpha = alpha),
                        radius = sp.radiusDp.dp.toPx() * (1f - local * 0.45f),
                        center = Offset(sx, sy)
                    )
                }

                val plumeLen = (34.dp.toPx() + flight * size.height * 0.56f) * (1f - flight * 0.20f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.48f * fadeTail),
                            accent.copy(alpha = 0.14f * fadeTail),
                            Color.Transparent
                        ),
                        center = Offset(cx + shakeX, rocketY + 26.dp.toPx()),
                        radius = 94.dp.toPx() * (0.9f + flight * 0.7f)
                    ),
                    radius = 94.dp.toPx() * (0.9f + flight * 0.7f),
                    center = Offset(cx + shakeX, rocketY + 26.dp.toPx())
                )

                drawLine(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.95f * fadeTail),
                            accent.copy(alpha = 0.82f * fadeTail),
                            Color.Transparent
                        ),
                        startY = rocketY + 18.dp.toPx(),
                        endY = rocketY + 18.dp.toPx() + plumeLen
                    ),
                    start = Offset(cx + shakeX, rocketY + 18.dp.toPx()),
                    end = Offset(cx + shakeX, rocketY + 18.dp.toPx() + plumeLen),
                    strokeWidth = (13.dp.toPx() + flight * 9.dp.toPx()),
                    cap = StrokeCap.Round
                )

                drawLine(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.98f * fadeTail),
                            Color.Transparent
                        ),
                        startY = rocketY + 16.dp.toPx(),
                        endY = rocketY + 16.dp.toPx() + plumeLen * 0.55f
                    ),
                    start = Offset(cx + shakeX, rocketY + 16.dp.toPx()),
                    end = Offset(cx + shakeX, rocketY + 16.dp.toPx() + plumeLen * 0.55f),
                    strokeWidth = 5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            if (subPhase == IntroSubPhase.WELCOME) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.22f),
                            accent.copy(alpha = 0.06f),
                            Color.Transparent
                        ),
                        center = Offset(cx, baseCy),
                        radius = size.minDimension * 0.62f
                    ),
                    radius = size.minDimension * 0.62f,
                    center = Offset(cx, baseCy)
                )
            }
        }

        if (subPhase != IntroSubPhase.WELCOME) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer {
                    val travelPx = anticipation * 16.dp.toPx() - flight * flight * 380.dp.toPx()
                    translationX = shakeX
                    translationY = travelPx + shakeY
                    val baseS = enterScale.value * (1f - anticipation * 0.08f) + flight * 0.22f
                    scaleX = baseS
                    scaleY = baseS + flight * 0.16f
                    alpha = if (subPhase == IntroSubPhase.LIFTOFF) {
                        (1f - ((flight - 0.72f) / 0.28f).coerceIn(0f, 1f))
                    } else {
                        1f
                    }
                }
            ) {
                Surface(
                    modifier = Modifier.size(80.dp),
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.22f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.RocketLaunch,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier
                                .size(42.dp)
                                .graphicsLayer { rotationZ = -45f }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                Text(
                    text = if (charge < 0.72f) "Menyiapkan mesin..." else "Siap meluncur",
                    style = MaterialTheme.typography.labelLarge.copy(
                        letterSpacing = 0.4.sp
                    ),
                    fontWeight = FontWeight.Bold,
                    color = palette.onSurfaceVariant,
                    modifier = Modifier.graphicsLayer {
                        alpha = if (subPhase == IntroSubPhase.LIFTOFF) {
                            (1f - flight * 3.5f).coerceIn(0f, 1f)
                        } else {
                            (charge * 2.2f).coerceIn(0f, 1f)
                        }
                    }
                )
            }
        }

        AnimatedVisibility(
            visible = subPhase == IntroSubPhase.WELCOME,
            enter = fadeIn(tween(340)) +
                scaleIn(
                    initialScale = 0.84f,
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
                    color = accent.copy(alpha = 0.22f)
                ) {
                    Text(
                        text = "LUMINA SPACE",
                        style = MaterialTheme.typography.labelMedium.copy(
                            letterSpacing = 1.6.sp
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        color = accent,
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

private fun buildLaunchSparks(): List<LaunchSpark> {
    val rng = Random(202612)
    return List(26) {
        val spread = (rng.nextFloat() - 0.5f) * 1.45f
        val angle = (PI * 0.5).toFloat() + spread
        LaunchSpark(
            angleRad = angle,
            speed = 0.45f + rng.nextFloat() * 0.75f,
            radiusDp = 1.6f + rng.nextFloat() * 2.2f,
            delayFrac = rng.nextFloat() * 0.24f
        )
    }
}

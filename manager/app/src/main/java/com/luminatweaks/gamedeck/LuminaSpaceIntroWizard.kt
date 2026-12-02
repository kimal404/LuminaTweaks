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

import android.content.Context
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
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
import com.luminatweaks.ui.component.pressScale
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay

private const val WIZARD_PREFS = "lumina_space_prefs"
private const val KEY_WIZARD_COMPLETED = "space_setup_wizard_done"

private enum class SpaceEntryPhase {
    SETUP_WIZARD,
    ROCKET_LAUNCH,
    READY
}

internal object LuminaSpaceWizardPrefs {
    fun isCompleted(context: Context): Boolean {
        return context.applicationContext
            .getSharedPreferences(WIZARD_PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_WIZARD_COMPLETED, false)
    }

    fun setCompleted(context: Context, done: Boolean) {
        context.applicationContext
            .getSharedPreferences(WIZARD_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_WIZARD_COMPLETED, done)
            .apply()
    }
}

@Composable
fun LuminaSpaceEntryHost(
    onExit: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val palette = rememberSpacePalette()
    val soundEngine = remember(context) { LuminaSpaceSoundEngine(context) }
    val lifecycleOwner = remember(context) { context.findActivity() as? LifecycleOwner }

    var phase by remember {
        mutableStateOf(
            if (LuminaSpaceWizardPrefs.isCompleted(context)) {
                SpaceEntryPhase.ROCKET_LAUNCH
            } else {
                SpaceEntryPhase.SETUP_WIZARD
            }
        )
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
                val enter = fadeIn(tween(260)) + scaleIn(
                    initialScale = 0.93f,
                    animationSpec = spring(dampingRatio = 0.54f, stiffness = 340f)
                )
                val exit = fadeOut(tween(180))
                enter togetherWith exit
            },
            label = "luminaSpaceEntryPhase"
        ) { currentPhase ->
            when (currentPhase) {
                SpaceEntryPhase.SETUP_WIZARD -> {
                    SpaceSetupWizardStep(
                        soundEngine = soundEngine,
                        palette = palette,
                        onLaunch = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            LuminaSpaceWizardPrefs.setCompleted(context, true)
                            phase = SpaceEntryPhase.ROCKET_LAUNCH
                        },
                        onClose = onExit
                    )
                }

                SpaceEntryPhase.ROCKET_LAUNCH -> {
                    SpaceRocketLaunchSplash(
                        soundEngine = soundEngine,
                        palette = palette,
                        onFinished = {
                            phase = SpaceEntryPhase.READY
                        }
                    )
                }

                SpaceEntryPhase.READY -> {
                    LuminaSpaceScreenContent(
                        onBack = onExit,
                        sharedSoundEngine = soundEngine,
                        manageSystemBars = false
                    )
                }
            }
        }
    }
}

@Composable
private fun SpaceSetupWizardStep(
    soundEngine: LuminaSpaceSoundEngine,
    palette: SpacePalette,
    onLaunch: () -> Unit,
    onClose: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var soundEnabled by remember { mutableStateOf(soundEngine.enabled) }
    var themeVolume by remember { mutableFloatStateOf(soundEngine.themeVolume) }
    val accent = palette.primary
    val onAccent = if (accent.luminance() > 0.48f) Color(0xFF0A0F18) else Color(0xFFF7F9FC)

    val floatAnim = rememberInfiniteTransition(label = "wizardRocketFloat")
    val rocketBob by floatAnim.animateFloat(
        initialValue = -7f,
        targetValue = 7f,
        animationSpec = infiniteRepeatable(
            animation = tween(1700, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rocketBob"
    )
    val glowPulse by floatAnim.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1350, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowPulse"
    )

    Box(modifier = Modifier.fillMaxSize()) {
        LuminaSpaceBackdrop(
            accentColor = accent,
            isAnimating = true
        )

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 14.dp, end = 20.dp)
        ) {
            SpaceTonalIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = "Tutup",
                containerColor = palette.panelHigh,
                contentColor = palette.onSurfaceVariant,
                size = 38.dp,
                iconSize = 18.dp,
                onClick = onClose
            )
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 36.dp, vertical = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(28.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(0.92f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.Start
            ) {
                Box(
                    modifier = Modifier.size(96.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    accent.copy(alpha = 0.34f * glowPulse),
                                    accent.copy(alpha = 0.10f * glowPulse),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = size.minDimension * 0.56f
                            ),
                            radius = size.minDimension * 0.56f
                        )
                    }

                    Surface(
                        modifier = Modifier
                            .size(68.dp)
                            .graphicsLayer {
                                translationY = rocketBob
                                rotationZ = -8f
                            },
                        shape = RoundedCornerShape(24.dp),
                        color = accent.copy(alpha = 0.22f)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.RocketLaunch,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Lumina Space",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontSize = 32.sp,
                        letterSpacing = (-0.8).sp
                    ),
                    fontWeight = FontWeight.Black,
                    color = palette.onSurface
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Atur suasana audio ruang game sebelum meluncur ke mode konsol penuh.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onSurfaceVariant
                )
            }

            Column(
                modifier = Modifier.weight(1.08f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val topShape = spaceVerticalConnectedShape(0, 2, outerRadius = 24.dp, innerRadius = 8.dp)
                val bottomShape = spaceVerticalConnectedShape(1, 2, outerRadius = 24.dp, innerRadius = 8.dp)

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(topShape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val next = !soundEnabled
                            soundEnabled = next
                            soundEngine.setSoundEnabled(next)
                        },
                    shape = topShape,
                    color = palette.panelHigh
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(accent.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (soundEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Efek Suara UI",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.onSurface
                            )
                            Text(
                                text = "Klik, geser, & lepas landas roket",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.onSurfaceVariant
                            )
                        }

                        Switch(
                            checked = soundEnabled,
                            onCheckedChange = { next ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                soundEnabled = next
                                soundEngine.setSoundEnabled(next)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = onAccent,
                                checkedTrackColor = accent,
                                uncheckedThumbColor = palette.onSurfaceVariant,
                                uncheckedTrackColor = palette.panel
                            )
                        )
                    }
                }

                val pct = (themeVolume * 100f).roundToInt().coerceIn(0, 100)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = bottomShape,
                    color = palette.panelHigh
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(accent.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MusicNote,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = "Tema Audio Space",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (pct == 0) "Mati" else "$pct%",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                fontWeight = FontWeight.ExtraBold,
                                color = accent
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Slider(
                            value = themeVolume,
                            onValueChange = { raw ->
                                val nextPct = (raw * 100f).roundToInt()
                                if (nextPct != pct && nextPct % 10 == 0) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                themeVolume = raw
                                soundEngine.setThemeVolume(raw)
                            },
                            valueRange = 0f..1f,
                            colors = SliderDefaults.colors(
                                thumbColor = accent,
                                activeTrackColor = accent,
                                inactiveTrackColor = palette.panel
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                val launchSource = remember { MutableInteractionSource() }
                val launchPressed by launchSource.collectIsPressedAsState()
                val launchCorner by animateDpAsState(
                    targetValue = if (launchPressed) 14.dp else 24.dp,
                    animationSpec = spring(dampingRatio = 0.48f, stiffness = 460f),
                    label = "wizardLaunchCorner"
                )

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .then(pressScale(launchSource, 0.94f))
                        .clip(RoundedCornerShape(launchCorner))
                        .clickable(
                            interactionSource = launchSource,
                            indication = null,
                            onClick = onLaunch
                        ),
                    shape = RoundedCornerShape(launchCorner),
                    color = accent
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RocketLaunch,
                            contentDescription = null,
                            tint = onAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Luncurkan Lumina Space",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = onAccent
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpaceRocketLaunchSplash(
    soundEngine: LuminaSpaceSoundEngine,
    palette: SpacePalette,
    onFinished: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val accent = palette.primary
    val launchProgress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        delay(80L)
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        soundEngine.play(SpaceSfx.ROCKET_WHOOSH)
        launchProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1040, easing = FastOutLinearInEasing)
        )
        onFinished()
    }

    val p = launchProgress.value
    val anticipation = if (p < 0.22f) {
        sin((p / 0.22f) * PI.toFloat())
    } else {
        0f
    }
    val flight = ((p - 0.18f) / 0.82f).coerceIn(0f, 1f)
    val warpVal = (flight * flight * 1.15f).coerceIn(0f, 1f)
    val shakeX = if (p in 0.04f..0.46f) {
        sin(p * 170f) * (1f - flight * 0.7f) * 4.5f
    } else {
        0f
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        LuminaSpaceBackdrop(
            warpProvider = { warpVal },
            accentColor = accent,
            isAnimating = true
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f + shakeX
            val baseCy = size.height * 0.54f
            val travelY = anticipation * 18.dp.toPx() - flight * flight * size.height * 0.92f
            val rocketY = baseCy + travelY

            val plumeLen = (26.dp.toPx() + flight * size.height * 0.48f) * (1f - flight * 0.25f)
            val plumeAlpha = (0.35f + flight * 0.65f) * (1f - ((p - 0.84f) / 0.16f).coerceIn(0f, 1f))

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.42f * plumeAlpha),
                        accent.copy(alpha = 0.12f * plumeAlpha),
                        Color.Transparent
                    ),
                    center = Offset(cx, rocketY + 26.dp.toPx()),
                    radius = 78.dp.toPx() * (0.85f + flight * 0.65f)
                ),
                radius = 78.dp.toPx() * (0.85f + flight * 0.65f),
                center = Offset(cx, rocketY + 26.dp.toPx())
            )

            drawLine(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.92f * plumeAlpha),
                        accent.copy(alpha = 0.75f * plumeAlpha),
                        Color.Transparent
                    ),
                    startY = rocketY + 18.dp.toPx(),
                    endY = rocketY + 18.dp.toPx() + plumeLen
                ),
                start = Offset(cx, rocketY + 18.dp.toPx()),
                end = Offset(cx, rocketY + 18.dp.toPx() + plumeLen),
                strokeWidth = (12.dp.toPx() + flight * 8.dp.toPx()),
                cap = StrokeCap.Round
            )

            drawLine(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.95f * plumeAlpha),
                        Color.Transparent
                    ),
                    startY = rocketY + 16.dp.toPx(),
                    endY = rocketY + 16.dp.toPx() + plumeLen * 0.55f
                ),
                start = Offset(cx, rocketY + 16.dp.toPx()),
                end = Offset(cx, rocketY + 16.dp.toPx() + plumeLen * 0.55f),
                strokeWidth = 4.5.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.graphicsLayer {
                val travelPx = anticipation * 18.dp.toPx() - flight * flight * 340.dp.toPx()
                translationX = shakeX
                translationY = travelPx
                val s = 1f - anticipation * 0.08f + flight * 0.24f
                scaleX = s
                scaleY = s + flight * 0.14f
                alpha = (1f - ((p - 0.78f) / 0.22f).coerceIn(0f, 1f))
            }
        ) {
            Surface(
                modifier = Modifier.size(76.dp),
                shape = CircleShape,
                color = accent.copy(alpha = 0.22f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.RocketLaunch,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier
                            .size(40.dp)
                            .graphicsLayer { rotationZ = -45f }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Lumina Space",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 22.sp,
                    letterSpacing = (-0.4).sp
                ),
                fontWeight = FontWeight.Black,
                color = palette.onSurface,
                modifier = Modifier.graphicsLayer {
                    alpha = (1f - flight * 2.1f).coerceIn(0f, 1f)
                }
            )
        }
    }
}

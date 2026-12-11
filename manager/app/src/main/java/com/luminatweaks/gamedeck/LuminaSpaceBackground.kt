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

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VideogameAsset
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val TWO_PI = (2.0 * PI).toFloat()
private const val GLOW_PERIOD_SEC = 16f
private const val DECOR_PERIOD_SEC = 12f
private const val AMBIENT_TICK_MS = 33L

private val GRADIENT_RAD = 122f * (PI.toFloat() / 180f)
private val GRADIENT_DIR_X = cos(GRADIENT_RAD)
private val GRADIENT_DIR_Y = sin(GRADIENT_RAD)

private object SpaceAmbientClock {
    val seconds = mutableFloatStateOf(0f)

    private val clockScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var consumers = 0
    private var ticker: Job? = null

    fun retain() {
        consumers += 1
        if (ticker?.isActive != true) {
            val baseSeconds = seconds.floatValue
            ticker = clockScope.launch {
                val startMs = SystemClock.uptimeMillis()
                while (isActive) {
                    seconds.floatValue = baseSeconds + (SystemClock.uptimeMillis() - startMs) / 1000f
                    delay(AMBIENT_TICK_MS)
                }
            }
        }
    }

    fun release() {
        if (consumers <= 1) {
            consumers = 0
            ticker?.cancel()
            ticker = null
        } else {
            consumers -= 1
        }
    }
}

@Composable
private fun rememberSpaceAmbientClock(running: Boolean): FloatState {
    DisposableEffect(running) {
        if (running) {
            SpaceAmbientClock.retain()
            onDispose { SpaceAmbientClock.release() }
        } else {
            onDispose {}
        }
    }
    return SpaceAmbientClock.seconds
}

private fun phaseFromClock(seconds: Float, periodSec: Float): Float =
    ((seconds % periodSec) / periodSec) * TWO_PI

private data class SpaceDecorSpec(
    val icon: ImageVector,
    val size: Dp,
    val alignment: Alignment,
    val offsetX: Dp,
    val offsetY: Dp,
    val baseRotX: Float,
    val baseRotY: Float,
    val baseRotZ: Float,
    val tiltAmpX: Float,
    val tiltAmpY: Float,
    val tiltAmpZ: Float,
    val alpha: Float,
    val depth: Float,
    val blurDp: Dp,
    val usePrimaryTint: Boolean,
    val phaseOffset: Float
)

@Composable
fun LuminaSpaceBackground(
    modifier: Modifier = Modifier,
    focusShift: Float = 0f,
    accentColor: Color? = null,
    showDecor: Boolean = false,
    running: Boolean = true
) {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.background.luminance() < 0.5f
    val clampedShift = focusShift.coerceIn(-1f, 1f)

    val targetPrimary = if (accentColor != null) {
        lerp(scheme.primary, accentColor, 0.58f)
    } else {
        scheme.primary
    }
    val targetSecondary = if (accentColor != null) {
        lerp(scheme.secondary, accentColor, 0.36f)
    } else {
        scheme.secondary
    }
    val targetTertiary = if (accentColor != null) {
        lerp(scheme.tertiary, accentColor, 0.20f)
    } else {
        scheme.tertiary
    }

    val primaryGlow by animateColorAsState(
        targetValue = targetPrimary,
        animationSpec = tween(durationMillis = 560),
        label = "spaceGlowPrimary"
    )
    val secondaryGlow by animateColorAsState(
        targetValue = targetSecondary,
        animationSpec = tween(durationMillis = 560),
        label = "spaceGlowSecondary"
    )
    val tertiaryGlow by animateColorAsState(
        targetValue = targetTertiary,
        animationSpec = tween(durationMillis = 560),
        label = "spaceGlowTertiary"
    )

    val fastShiftState = animateFloatAsState(
        targetValue = clampedShift,
        animationSpec = spring(dampingRatio = 0.96f, stiffness = 360f),
        label = "spaceFocusShiftFast"
    )
    val shiftState = animateFloatAsState(
        targetValue = clampedShift,
        animationSpec = spring(dampingRatio = 0.92f, stiffness = 140f),
        label = "spaceFocusShiftSlow"
    )

    val clockState = rememberSpaceAmbientClock(running = running)

    val baseStart = lerp(scheme.background, primaryGlow, if (isDark) 0.22f else 0.16f).copy(alpha = 1f)
    val baseMid = lerp(scheme.surfaceContainerLow, tertiaryGlow, if (isDark) 0.16f else 0.11f).copy(alpha = 1f)
    val baseEnd = (if (isDark) scheme.surfaceContainerLowest else scheme.background).copy(alpha = 1f)
    val baseStops = remember(baseStart, baseMid, baseEnd) {
        Array(9) { i ->
            val u = i / 8f
            val g = u * u * (3f - 2f * u)
            val color = if (g < 0.5f) {
                lerp(baseStart, baseMid, g * 2f)
            } else {
                lerp(baseMid, baseEnd, (g - 0.5f) * 2f)
            }
            u to color
        }
    }

    val scrimBase = if (isDark) scheme.surfaceContainerLowest else scheme.background
    val horizontalScrim = remember(scrimBase, isDark) {
        Brush.horizontalGradient(
            colorStops = arrayOf(
                0.00f to scrimBase.copy(alpha = if (isDark) 0.58f else 0.42f),
                0.28f to scrimBase.copy(alpha = if (isDark) 0.30f else 0.20f),
                0.58f to scrimBase.copy(alpha = if (isDark) 0.06f else 0.04f),
                1.00f to Color.Transparent
            )
        )
    }
    val verticalScrim = remember(scrimBase, isDark) {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.00f to scrimBase.copy(alpha = if (isDark) 0.24f else 0.14f),
                0.46f to Color.Transparent,
                1.00f to scrimBase.copy(alpha = if (isDark) 0.54f else 0.32f)
            )
        )
    }

    val decorSpecs = remember {
        listOf(
            SpaceDecorSpec(
                icon = Icons.Rounded.SportsEsports,
                size = 24.dp,
                alignment = Alignment.TopCenter,
                offsetX = (-140).dp,
                offsetY = 30.dp,
                baseRotX = 10f,
                baseRotY = -12f,
                baseRotZ = -12f,
                tiltAmpX = 6f,
                tiltAmpY = 7f,
                tiltAmpZ = 2.5f,
                alpha = 0.17f,
                depth = 0.48f,
                blurDp = 3.0.dp,
                usePrimaryTint = true,
                phaseOffset = 0.4f
            ),
            SpaceDecorSpec(
                icon = Icons.Rounded.Speed,
                size = 22.dp,
                alignment = Alignment.TopCenter,
                offsetX = 12.dp,
                offsetY = 20.dp,
                baseRotX = -9f,
                baseRotY = 10f,
                baseRotZ = 11f,
                tiltAmpX = 5f,
                tiltAmpY = 6f,
                tiltAmpZ = 2.5f,
                alpha = 0.15f,
                depth = 0.44f,
                blurDp = 3.2.dp,
                usePrimaryTint = false,
                phaseOffset = 4.1f
            ),
            SpaceDecorSpec(
                icon = Icons.Rounded.Bolt,
                size = 22.dp,
                alignment = Alignment.TopEnd,
                offsetX = (-168).dp,
                offsetY = 122.dp,
                baseRotX = -10f,
                baseRotY = 13f,
                baseRotZ = 14f,
                tiltAmpX = 6f,
                tiltAmpY = 7f,
                tiltAmpZ = 2.5f,
                alpha = 0.16f,
                depth = 0.46f,
                blurDp = 3.0.dp,
                usePrimaryTint = false,
                phaseOffset = 2.7f
            ),
            SpaceDecorSpec(
                icon = Icons.Rounded.RocketLaunch,
                size = 26.dp,
                alignment = Alignment.TopEnd,
                offsetX = (-120).dp,
                offsetY = 36.dp,
                baseRotX = 12f,
                baseRotY = 12f,
                baseRotZ = -9f,
                tiltAmpX = 7f,
                tiltAmpY = 9f,
                tiltAmpZ = 3.0f,
                alpha = 0.23f,
                depth = 0.72f,
                blurDp = 1.4.dp,
                usePrimaryTint = true,
                phaseOffset = 1.5f
            ),
            SpaceDecorSpec(
                icon = Icons.Rounded.Tune,
                size = 23.dp,
                alignment = Alignment.TopCenter,
                offsetX = (-74).dp,
                offsetY = 114.dp,
                baseRotX = -11f,
                baseRotY = -13f,
                baseRotZ = -10f,
                tiltAmpX = 7f,
                tiltAmpY = 8f,
                tiltAmpZ = 3.0f,
                alpha = 0.20f,
                depth = 0.68f,
                blurDp = 1.5.dp,
                usePrimaryTint = false,
                phaseOffset = 5.0f
            ),
            SpaceDecorSpec(
                icon = Icons.Rounded.SportsEsports,
                size = 32.dp,
                alignment = Alignment.TopCenter,
                offsetX = 68.dp,
                offsetY = 92.dp,
                baseRotX = 13f,
                baseRotY = -14f,
                baseRotZ = -11f,
                tiltAmpX = 8f,
                tiltAmpY = 10f,
                tiltAmpZ = 3.5f,
                alpha = 0.30f,
                depth = 1.00f,
                blurDp = 0.dp,
                usePrimaryTint = true,
                phaseOffset = 0.0f
            ),
            SpaceDecorSpec(
                icon = Icons.Rounded.VideogameAsset,
                size = 25.dp,
                alignment = Alignment.TopEnd,
                offsetX = (-38).dp,
                offsetY = 120.dp,
                baseRotX = -12f,
                baseRotY = 14f,
                baseRotZ = 10f,
                tiltAmpX = 8f,
                tiltAmpY = 10f,
                tiltAmpZ = 3.2f,
                alpha = 0.25f,
                depth = 0.92f,
                blurDp = 0.dp,
                usePrimaryTint = false,
                phaseOffset = 2.2f
            )
        )
    }

    val primaryPeak = if (isDark) 0.30f else 0.20f
    val secondaryPeak = if (isDark) 0.20f else 0.14f
    val tertiaryPeak = if (isDark) 0.20f else 0.14f
    val accentPeak = if (isDark) 0.14f else 0.09f
    val neutralTint = lerp(scheme.onBackground, secondaryGlow, 0.35f)

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            val cx = w * 0.5f
            val cy = h * 0.5f
            val halfSpan = (abs(GRADIENT_DIR_X) * w + abs(GRADIENT_DIR_Y) * h) * 0.5f
            drawRect(
                brush = Brush.linearGradient(
                    colorStops = baseStops,
                    start = Offset(cx - GRADIENT_DIR_X * halfSpan, cy - GRADIENT_DIR_Y * halfSpan),
                    end = Offset(cx + GRADIENT_DIR_X * halfSpan, cy + GRADIENT_DIR_Y * halfSpan)
                )
            )

            val phase = phaseFromClock(clockState.floatValue, GLOW_PERIOD_SEC)
            val shift = shiftState.value
            val longSide = max(w, h)
            val driftX = cos(phase) * w * 0.055f
            val driftY = sin(phase) * h * 0.065f
            val parallaxX = shift * w * 0.085f

            val orb1Center = Offset(
                x = w * 0.78f - parallaxX + driftX,
                y = h * 0.22f + driftY
            )
            val orb1Radius = longSide * (0.60f + sin(phase) * 0.04f)
            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to primaryGlow.copy(alpha = primaryPeak),
                    0.30f to primaryGlow.copy(alpha = primaryPeak * 0.65f),
                    0.60f to primaryGlow.copy(alpha = primaryPeak * 0.26f),
                    0.84f to primaryGlow.copy(alpha = primaryPeak * 0.07f),
                    1.0f to Color.Transparent,
                    center = orb1Center,
                    radius = orb1Radius
                ),
                radius = orb1Radius,
                center = orb1Center
            )

            val orb2Center = Offset(
                x = w * 0.18f + parallaxX * 0.70f - driftX,
                y = h * 0.84f - driftY
            )
            val orb2Radius = longSide * (0.56f + cos(phase) * 0.035f)
            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to tertiaryGlow.copy(alpha = tertiaryPeak),
                    0.32f to tertiaryGlow.copy(alpha = tertiaryPeak * 0.62f),
                    0.60f to tertiaryGlow.copy(alpha = tertiaryPeak * 0.24f),
                    0.84f to tertiaryGlow.copy(alpha = tertiaryPeak * 0.06f),
                    1.0f to Color.Transparent,
                    center = orb2Center,
                    radius = orb2Radius
                ),
                radius = orb2Radius,
                center = orb2Center
            )

            val orb3Center = Offset(
                x = w * 0.52f - parallaxX * 0.36f + driftY,
                y = h * 0.42f - driftX * 0.50f
            )
            val orb3Radius = longSide * (0.50f - sin(phase) * 0.03f)
            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to secondaryGlow.copy(alpha = secondaryPeak),
                    0.32f to secondaryGlow.copy(alpha = secondaryPeak * 0.60f),
                    0.62f to secondaryGlow.copy(alpha = secondaryPeak * 0.22f),
                    0.85f to secondaryGlow.copy(alpha = secondaryPeak * 0.06f),
                    1.0f to Color.Transparent,
                    center = orb3Center,
                    radius = orb3Radius
                ),
                radius = orb3Radius,
                center = orb3Center
            )

            val orb4Center = Offset(
                x = w * 0.34f + parallaxX * 0.28f - driftY * 0.55f,
                y = h * 0.16f + driftX * 0.40f
            )
            val orb4Radius = longSide * 0.42f
            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to primaryGlow.copy(alpha = accentPeak),
                    0.36f to primaryGlow.copy(alpha = accentPeak * 0.52f),
                    0.68f to primaryGlow.copy(alpha = accentPeak * 0.16f),
                    1.0f to Color.Transparent,
                    center = orb4Center,
                    radius = orb4Radius
                ),
                radius = orb4Radius,
                center = orb4Center
            )
        }

        if (showDecor) {
            decorSpecs.forEach { spec ->
                val tint = if (spec.usePrimaryTint) primaryGlow else neutralTint
                SpaceDecorTile3D(
                    spec = spec,
                    tint = tint,
                    background = scheme.background,
                    onBackground = scheme.onBackground,
                    isDark = isDark,
                    clockState = clockState,
                    shiftState = shiftState,
                    fastShiftState = fastShiftState,
                    modifier = Modifier
                        .align(spec.alignment)
                        .offset(x = spec.offsetX, y = spec.offsetY)
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRect(brush = horizontalScrim)
                    drawRect(brush = verticalScrim)
                }
        )
    }
}

@Composable
private fun SpaceDecorTile3D(
    spec: SpaceDecorSpec,
    tint: Color,
    background: Color,
    onBackground: Color,
    isDark: Boolean,
    clockState: FloatState,
    shiftState: State<Float>,
    fastShiftState: State<Float>,
    modifier: Modifier = Modifier
) {
    val localDensity = LocalDensity.current
    val tileSize = spec.size + 16.dp
    val tileShape = RoundedCornerShape(tileSize * 0.28f)
    val hasBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && spec.blurDp > 0.dp
    val blurPad = if (hasBlur) spec.blurDp * 4f else 0.dp
    val innerSize = tileSize + (blurPad + 8.dp) * 2f

    val blurEffect = remember(spec.blurDp, localDensity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && spec.blurDp > 0.dp) {
            val radiusPx = with(localDensity) { spec.blurDp.toPx() }
            RenderEffect.createBlurEffect(radiusPx, radiusPx, Shader.TileMode.DECAL)
                .asComposeRenderEffect()
        } else {
            null
        }
    }

    val deepEdgeColor = if (isDark) {
        lerp(lerp(background, tint, 0.10f), Color.Black, 0.42f)
    } else {
        lerp(background, tint, 0.34f)
    }
    val midEdgeColor = if (isDark) {
        lerp(background, tint, 0.18f)
    } else {
        lerp(background, tint, 0.26f)
    }
    val iconColor = lerp(tint, onBackground, if (isDark) 0.26f else 0.22f)
    val iconShadowColor = deepEdgeColor.copy(alpha = 0.48f)
    val faceBrush = remember(tint, background, isDark) {
        if (isDark) {
            Brush.linearGradient(
                0.0f to lerp(background, tint, 0.54f),
                0.52f to lerp(background, tint, 0.34f),
                1.0f to lerp(background, tint, 0.22f)
            )
        } else {
            Brush.linearGradient(
                0.0f to lerp(background, tint, 0.10f),
                0.52f to lerp(background, tint, 0.18f),
                1.0f to lerp(background, tint, 0.28f)
            )
        }
    }

    Box(
        modifier = modifier
            .size(innerSize)
            .graphicsLayer {
                val wave = phaseFromClock(clockState.floatValue, DECOR_PERIOD_SEC) + spec.phaseOffset
                val currentShift = shiftState.value
                val swipeTilt = ((fastShiftState.value - currentShift) * 1.4f).coerceIn(-0.8f, 0.8f)
                val rotX = decorRotX(spec, wave)
                val rotY = decorRotY(spec, wave, swipeTilt)
                val rotZ = spec.baseRotZ + sin(wave + 0.7f) * spec.tiltAmpZ
                val scale = 1f + sin(wave + 1.2f) * 0.03f * spec.depth

                translationX = (cos(wave) * 6f * spec.depth - currentShift * 26f * spec.depth).dp.toPx()
                translationY = ((sin(wave) * 5f + sin(wave * 2f) * 2.5f) * spec.depth).dp.toPx()
                scaleX = scale
                scaleY = scale
                rotationX = rotX
                rotationY = rotY
                rotationZ = rotZ
                cameraDistance = 14f * density
                alpha = spec.alpha
                compositingStrategy = CompositingStrategy.Offscreen
                clip = false
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (blurEffect != null) {
                        renderEffect = blurEffect
                    }
                    clip = false
                },
            contentAlignment = Alignment.Center
        ) {
            for (step in 3 downTo 1) {
                val fraction = step / 3f
                val sliceColor = lerp(midEdgeColor, deepEdgeColor, fraction)
                Box(
                    modifier = Modifier
                        .size(tileSize)
                        .graphicsLayer {
                            val wave = phaseFromClock(clockState.floatValue, DECOR_PERIOD_SEC) + spec.phaseOffset
                            val swipeTilt = ((fastShiftState.value - shiftState.value) * 1.4f).coerceIn(-0.8f, 0.8f)
                            val rotX = decorRotX(spec, wave)
                            val rotY = decorRotY(spec, wave, swipeTilt)
                            val maxDepthDp = 4.0f * spec.depth
                            val dx = (-rotY / 24f).coerceIn(-1f, 1f) * maxDepthDp * fraction
                            val dy = (rotX / 24f + 0.35f).coerceIn(-1f, 1.15f) * maxDepthDp * fraction
                            translationX = dx.dp.toPx()
                            translationY = dy.dp.toPx()
                        }
                        .clip(tileShape)
                        .background(sliceColor)
                )
            }

            Box(
                modifier = Modifier
                    .size(tileSize)
                    .clip(tileShape)
                    .background(faceBrush),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = spec.icon,
                    contentDescription = null,
                    tint = iconShadowColor,
                    modifier = Modifier
                        .size(spec.size)
                        .graphicsLayer {
                            val wave = phaseFromClock(clockState.floatValue, DECOR_PERIOD_SEC) + spec.phaseOffset
                            val swipeTilt = ((fastShiftState.value - shiftState.value) * 1.4f).coerceIn(-0.8f, 0.8f)
                            val rotX = decorRotX(spec, wave)
                            val rotY = decorRotY(spec, wave, swipeTilt)
                            val dx = (-rotY / 24f).coerceIn(-1f, 1f) * 1.2f * spec.depth
                            val dy = (rotX / 24f).coerceIn(-1f, 1f) * 1.2f * spec.depth + 1.0f * spec.depth
                            translationX = dx.dp.toPx()
                            translationY = dy.dp.toPx()
                        }
                )
                Icon(
                    imageVector = spec.icon,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier
                        .size(spec.size)
                        .graphicsLayer {
                            val wave = phaseFromClock(clockState.floatValue, DECOR_PERIOD_SEC) + spec.phaseOffset
                            val swipeTilt = ((fastShiftState.value - shiftState.value) * 1.4f).coerceIn(-0.8f, 0.8f)
                            val rotX = decorRotX(spec, wave)
                            val rotY = decorRotY(spec, wave, swipeTilt)
                            val dx = (rotY / 24f).coerceIn(-1f, 1f) * 0.9f * spec.depth
                            val dy = (-rotX / 24f).coerceIn(-1f, 1f) * 0.9f * spec.depth
                            translationX = dx.dp.toPx()
                            translationY = dy.dp.toPx()
                        }
                )
            }
        }
    }
}

private fun decorRotX(spec: SpaceDecorSpec, wave: Float): Float =
    spec.baseRotX + sin(wave) * spec.tiltAmpX

private fun decorRotY(spec: SpaceDecorSpec, wave: Float, swipeTilt: Float): Float =
    spec.baseRotY + cos(wave) * spec.tiltAmpY - swipeTilt * 10f * spec.depth

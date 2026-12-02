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

import android.graphics.Paint
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.isActive

private const val MD3_DIFFUSED_BLUR_AGSL = """
uniform float2 iResolution;
uniform float iTime;
uniform float iParallax;
uniform float iWarp;
uniform float3 iBase;
uniform float3 iPrimary;
uniform float3 iSecondary;

float hash21(float2 p) {
    p = fract(p * float2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

half4 main(float2 fragCoord) {
    float2 res = max(iResolution, float2(1.0, 1.0));
    float2 uv = (fragCoord - 0.5 * res) / res.y;
    uv *= (1.0 - iWarp * 0.06);

    float swayX = cos(iTime * 0.14) * 0.045;
    float swayY = sin(iTime * 0.18) * 0.035;
    float px = iParallax * 0.022;

    float2 warmCenter = float2(-0.52 - px + swayX, -0.14 + swayY);
    float2 mistCenter = float2(-0.12 - px * 0.7, 0.28 - swayY * 0.8);
    float2 deepCorner = float2(0.58 - px * 0.4, 0.24);

    float washLeft = exp(-dot(uv - warmCenter, uv - warmCenter) * 0.52);
    float washMid = exp(-dot(uv - mistCenter, uv - mistCenter) * 0.68);
    float shadowRight = exp(-dot(uv - deepCorner, uv - deepCorner) * 0.75);

    float3 col = iBase;
    col += iPrimary * washLeft * 0.30;
    col += iSecondary * washMid * 0.18;
    col = mix(col, iBase * 0.62, clamp(shadowRight * 0.58, 0.0, 0.58));

    float softVig = 1.0 - dot(uv * float2(0.28, 0.46), uv * float2(0.28, 0.46));
    col *= clamp(softVig, 0.78, 1.0);

    float dither = (hash21(fragCoord) - 0.5) / 255.0;
    col = clamp(col + dither, 0.0, 1.0);

    return half4(half3(col), half(1.0));
}
"""

private enum class Md3WatermarkKind {
    COOKIE,
    TRIANGLE,
    SQUIRCLE,
    CIRCLE
}

private data class SubtleMd3Element(
    val kind: Md3WatermarkKind,
    val useSecondaryTone: Boolean,
    val x: Float,
    val y: Float,
    val radiusFraction: Float,
    val depth: Float,
    val baseRotationDeg: Float,
    val spinDegPerSec: Float,
    val bobAmplitudeFraction: Float,
    val phase: Float,
    val alpha: Float
)

private data class FaintGalaxyStar(
    val x: Float,
    val y: Float,
    val depth: Float,
    val radiusDp: Float,
    val alpha: Float,
    val phase: Float
)

@Composable
fun LuminaSpaceBackdrop(
    modifier: Modifier = Modifier,
    parallaxOffset: Float = 0f,
    warpProgress: Float = 0f,
    accentColor: Color = MaterialTheme.colorScheme.primary
) {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.background.luminance() < 0.5f

    val targetBase = if (isDark) {
        lerp(scheme.background, Color(0xFF07090D), 0.45f)
    } else {
        lerp(Color(0xFF0B0E14), accentColor, 0.08f)
    }
    val targetSecondary = lerp(scheme.tertiary, accentColor, 0.42f)

    val baseColor by animateColorAsState(
        targetValue = targetBase,
        animationSpec = tween(360),
        label = "spaceBlurBaseColor"
    )
    val primaryColor by animateColorAsState(
        targetValue = accentColor,
        animationSpec = tween(360),
        label = "spaceBlurPrimaryColor"
    )
    val secondaryColor by animateColorAsState(
        targetValue = targetSecondary,
        animationSpec = tween(360),
        label = "spaceBlurSecondaryColor"
    )

    var elapsedSec by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        var startNanos = 0L
        while (isActive) {
            withFrameNanos { frameNanos ->
                if (startNanos == 0L) startNanos = frameNanos
                elapsedSec = (((frameNanos - startNanos) / 1_000_000_000.0) % 3600.0).toFloat()
            }
        }
    }

    val stars = remember { buildFaintGalaxyStars() }
    val elements = remember { buildSubtleMd3Elements() }
    val cookiePath = remember { buildScallopedCookiePath(lobes = 10, amplitude = 0.072f) }
    val trianglePath = remember { buildRoundedTrianglePath() }
    val squirclePath = remember { buildSquirclePath(exponent = 2.65f) }

    val elementLayerModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier
            .fillMaxSize()
            .blur(14.dp)
    } else {
        Modifier.fillMaxSize()
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            AgslDiffusedWashLayer(
                timeSec = elapsedSec,
                parallaxOffset = parallaxOffset,
                warpProgress = warpProgress,
                baseColor = baseColor,
                primaryColor = primaryColor,
                secondaryColor = secondaryColor
            )
        } else {
            FallbackDiffusedWashLayer(
                baseColor = baseColor,
                primaryColor = primaryColor,
                secondaryColor = secondaryColor,
                parallaxOffset = parallaxOffset
            )
        }

        Canvas(modifier = elementLayerModifier) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            drawSubtleMd3Elements(
                elements = elements,
                timeSec = elapsedSec,
                parallaxOffset = parallaxOffset,
                warpProgress = warpProgress,
                primaryTint = lerp(primaryColor, Color.White, 0.22f),
                secondaryTint = lerp(secondaryColor, Color.White, 0.18f),
                cookiePath = cookiePath,
                trianglePath = trianglePath,
                squirclePath = squirclePath
            )
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            drawFaintGalaxyStars(
                stars = stars,
                timeSec = elapsedSec,
                parallaxOffset = parallaxOffset,
                warpProgress = warpProgress,
                tint = lerp(Color.White, primaryColor, 0.24f)
            )
        }
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun AgslDiffusedWashLayer(
    timeSec: Float,
    parallaxOffset: Float,
    warpProgress: Float,
    baseColor: Color,
    primaryColor: Color,
    secondaryColor: Color
) {
    val shader = remember {
        runCatching { RuntimeShader(MD3_DIFFUSED_BLUR_AGSL) }.getOrNull()
    }
    val paint = remember { Paint() }

    if (shader == null) {
        FallbackDiffusedWashLayer(
            baseColor = baseColor,
            primaryColor = primaryColor,
            secondaryColor = secondaryColor,
            parallaxOffset = parallaxOffset
        )
        return
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        shader.setFloatUniform("iResolution", size.width, size.height)
        shader.setFloatUniform("iTime", timeSec)
        shader.setFloatUniform("iParallax", parallaxOffset)
        shader.setFloatUniform("iWarp", warpProgress)
        shader.setFloatUniform("iBase", baseColor.red, baseColor.green, baseColor.blue)
        shader.setFloatUniform("iPrimary", primaryColor.red, primaryColor.green, primaryColor.blue)
        shader.setFloatUniform("iSecondary", secondaryColor.red, secondaryColor.green, secondaryColor.blue)
        paint.shader = shader
        drawIntoCanvas { canvas ->
            canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height, paint)
        }
    }
}

@Composable
private fun FallbackDiffusedWashLayer(
    baseColor: Color,
    primaryColor: Color,
    secondaryColor: Color,
    parallaxOffset: Float
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        drawRect(color = baseColor)
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    primaryColor.copy(alpha = 0.28f),
                    primaryColor.copy(alpha = 0.10f),
                    Color.Transparent
                ),
                center = Offset(w * 0.22f - parallaxOffset * 14f, h * 0.34f),
                radius = maxOf(w, h) * 0.85f
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    secondaryColor.copy(alpha = 0.16f),
                    Color.Transparent
                ),
                center = Offset(w * 0.44f - parallaxOffset * 10f, h * 0.72f),
                radius = maxOf(w, h) * 0.75f
            )
        )
    }
}

private fun buildSubtleMd3Elements(): List<SubtleMd3Element> = listOf(
    SubtleMd3Element(
        kind = Md3WatermarkKind.COOKIE,
        useSecondaryTone = false,
        x = 0.18f,
        y = 0.26f,
        radiusFraction = 0.16f,
        depth = 0.55f,
        baseRotationDeg = 10f,
        spinDegPerSec = 2.1f,
        bobAmplitudeFraction = 0.012f,
        phase = 0.3f,
        alpha = 0.075f
    ),
    SubtleMd3Element(
        kind = Md3WatermarkKind.SQUIRCLE,
        useSecondaryTone = true,
        x = 0.34f,
        y = 0.72f,
        radiusFraction = 0.14f,
        depth = 0.45f,
        baseRotationDeg = 24f,
        spinDegPerSec = -1.6f,
        bobAmplitudeFraction = 0.014f,
        phase = 1.4f,
        alpha = 0.06f
    ),
    SubtleMd3Element(
        kind = Md3WatermarkKind.TRIANGLE,
        useSecondaryTone = false,
        x = 0.76f,
        y = 0.24f,
        radiusFraction = 0.15f,
        depth = 0.65f,
        baseRotationDeg = -18f,
        spinDegPerSec = 1.4f,
        bobAmplitudeFraction = 0.011f,
        phase = 2.6f,
        alpha = 0.055f
    ),
    SubtleMd3Element(
        kind = Md3WatermarkKind.COOKIE,
        useSecondaryTone = true,
        x = 0.84f,
        y = 0.66f,
        radiusFraction = 0.18f,
        depth = 0.40f,
        baseRotationDeg = 0f,
        spinDegPerSec = -1.8f,
        bobAmplitudeFraction = 0.013f,
        phase = 3.9f,
        alpha = 0.05f
    ),
    SubtleMd3Element(
        kind = Md3WatermarkKind.CIRCLE,
        useSecondaryTone = false,
        x = 0.56f,
        y = 0.18f,
        radiusFraction = 0.075f,
        depth = 0.50f,
        baseRotationDeg = 0f,
        spinDegPerSec = 0f,
        bobAmplitudeFraction = 0.010f,
        phase = 4.8f,
        alpha = 0.065f
    )
)

private fun buildRoundedTrianglePath(): Path {
    val vertices = Array(3) { idx ->
        val angle = (-90.0 + idx * 120.0) * PI / 180.0
        Offset(cos(angle).toFloat(), sin(angle).toFloat())
    }
    val cornerPull = 0.38f
    val controlPull = 0.72f
    val path = Path()

    for (i in 0 until 3) {
        val prev = vertices[(i + 2) % 3]
        val curr = vertices[i]
        val next = vertices[(i + 1) % 3]

        val start = Offset(
            curr.x + (prev.x - curr.x) * cornerPull,
            curr.y + (prev.y - curr.y) * cornerPull
        )
        val end = Offset(
            curr.x + (next.x - curr.x) * cornerPull,
            curr.y + (next.y - curr.y) * cornerPull
        )
        val cp1 = Offset(
            start.x + (curr.x - start.x) * controlPull,
            start.y + (curr.y - start.y) * controlPull
        )
        val cp2 = Offset(
            end.x + (curr.x - end.x) * controlPull,
            end.y + (curr.y - end.y) * controlPull
        )

        if (i == 0) {
            path.moveTo(start.x, start.y)
        } else {
            path.lineTo(start.x, start.y)
        }
        path.cubicTo(cp1.x, cp1.y, cp2.x, cp2.y, end.x, end.y)
    }
    path.close()
    return path
}

private fun buildScallopedCookiePath(lobes: Int, amplitude: Float): Path {
    val steps = 96
    val path = Path()
    val twoPi = (PI * 2.0).toFloat()
    for (i in 0 until steps) {
        val theta = twoPi * i / steps.toFloat()
        val r = 1f + amplitude * cos(lobes * theta)
        val x = r * cos(theta)
        val y = r * sin(theta)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

private fun buildSquirclePath(exponent: Float): Path {
    val steps = 72
    val path = Path()
    val twoPi = (PI * 2.0).toFloat()
    val invExp = 2f / exponent
    for (i in 0 until steps) {
        val theta = twoPi * i / steps.toFloat()
        val c = cos(theta)
        val s = sin(theta)
        val x = sign(c) * abs(c).pow(invExp)
        val y = sign(s) * abs(s).pow(invExp)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

private fun DrawScope.drawSubtleMd3Elements(
    elements: List<SubtleMd3Element>,
    timeSec: Float,
    parallaxOffset: Float,
    warpProgress: Float,
    primaryTint: Color,
    secondaryTint: Color,
    cookiePath: Path,
    trianglePath: Path,
    squirclePath: Path
) {
    val w = size.width
    val h = size.height
    val baseDim = minOf(w, h)
    val cxScreen = w * 0.5f
    val cyScreen = h * 0.5f

    elements.forEach { elem ->
        val bobY = sin(timeSec * 0.40f + elem.phase) * (baseDim * elem.bobAmplitudeFraction)
        val bobX = cos(timeSec * 0.28f + elem.phase) * (baseDim * elem.bobAmplitudeFraction * 0.5f)
        val parallaxX = -parallaxOffset * 20f * elem.depth

        var cx = elem.x * w + parallaxX + bobX
        var cy = elem.y * h + bobY

        if (warpProgress > 0.005f) {
            val dx = cx - cxScreen
            val dy = cy - cyScreen
            cx += dx * warpProgress * 0.35f * elem.depth
            cy += dy * warpProgress * 0.35f * elem.depth
        }

        val radiusPx = baseDim * elem.radiusFraction * (1f + warpProgress * 0.12f)
        val effectiveAlpha = (elem.alpha * (1f - warpProgress * 0.85f)).coerceIn(0f, 1f)
        if (effectiveAlpha <= 0.002f) return@forEach

        val baseTint = if (elem.useSecondaryTone) secondaryTint else primaryTint
        val fillColor = baseTint.copy(alpha = effectiveAlpha)

        if (elem.kind == Md3WatermarkKind.CIRCLE) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(fillColor, fillColor.copy(alpha = effectiveAlpha * 0.35f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = radiusPx * 1.15f
                ),
                radius = radiusPx * 1.15f,
                center = Offset(cx, cy)
            )
        } else {
            val rotDeg = elem.baseRotationDeg + timeSec * elem.spinDegPerSec
            val path = when (elem.kind) {
                Md3WatermarkKind.COOKIE -> cookiePath
                Md3WatermarkKind.TRIANGLE -> trianglePath
                Md3WatermarkKind.SQUIRCLE -> squirclePath
                Md3WatermarkKind.CIRCLE -> squirclePath
            }
            withTransform({
                translate(left = cx, top = cy)
                rotate(degrees = rotDeg, pivot = Offset.Zero)
                scale(scaleX = radiusPx, scaleY = radiusPx, pivot = Offset.Zero)
            }) {
                drawPath(
                    path = path,
                    color = fillColor
                )
            }
        }
    }
}

private fun buildFaintGalaxyStars(): List<FaintGalaxyStar> {
    val rng = Random(40426)
    return List(36) {
        FaintGalaxyStar(
            x = rng.nextFloat(),
            y = rng.nextFloat(),
            depth = 0.40f + rng.nextFloat() * 0.75f,
            radiusDp = 0.45f + rng.nextFloat() * 0.65f,
            alpha = 0.14f + rng.nextFloat() * 0.30f,
            phase = rng.nextFloat() * 6.283f
        )
    }
}

private fun DrawScope.drawFaintGalaxyStars(
    stars: List<FaintGalaxyStar>,
    timeSec: Float,
    parallaxOffset: Float,
    warpProgress: Float,
    tint: Color
) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.5f

    stars.forEach { star ->
        val shifted = (star.x - parallaxOffset * 0.038f * star.depth) % 1f
        val nx = if (shifted < 0f) shifted + 1f else shifted
        val sx = nx * w
        val sy = star.y * h
        val twinkle = 0.78f + 0.22f * sin(timeSec * 1.05f + star.phase)

        if (warpProgress > 0.01f) {
            val dx = sx - cx
            val dy = sy - cy
            val dist = hypot(dx, dy).coerceAtLeast(1f)
            val ux = dx / dist
            val uy = dy / dist
            val len = (16f + dist * 0.48f) * warpProgress * star.depth
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(Color.Transparent, tint.copy(alpha = 0.75f)),
                    start = Offset(sx, sy),
                    end = Offset(sx + ux * len, sy + uy * len)
                ),
                start = Offset(sx, sy),
                end = Offset(sx + ux * len, sy + uy * len),
                strokeWidth = (star.radiusDp * 1.1f).dp.toPx(),
                cap = StrokeCap.Round
            )
        } else {
            drawCircle(
                color = tint.copy(alpha = (star.alpha * twinkle).coerceIn(0.08f, 0.48f)),
                radius = star.radiusDp.dp.toPx(),
                center = Offset(sx, sy)
            )
        }
    }
}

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

private const val MD3_SMOOTH_SPACE_AGSL = """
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
    uv *= (1.0 - iWarp * 0.08);

    float sway = sin(iTime * 0.18) * 0.035;
    float px = iParallax * 0.025;

    float2 c1 = float2(-0.42 - px, -0.24 + sway);
    float2 c2 = float2(0.52 - px * 0.7, 0.20 - sway * 0.8);
    float2 c3 = float2(0.04 - px * 0.4, 0.02);

    float g1 = exp(-dot(uv - c1, uv - c1) * 1.45);
    float g2 = exp(-dot(uv - c2, uv - c2) * 1.65);
    float g3 = exp(-dot(uv - c3, uv - c3) * 0.85);

    float3 col = iBase;
    col += iPrimary * g1 * 0.21;
    col += iSecondary * g2 * 0.16;
    col += iPrimary * g3 * 0.05;

    float vig = 1.0 - dot(uv * float2(0.36, 0.56), uv * float2(0.36, 0.56));
    col *= clamp(vig, 0.68, 1.0);

    float dither = (hash21(fragCoord) - 0.5) / 255.0;
    col = clamp(col + dither, 0.0, 1.0);

    return half4(half3(col), half(1.0));
}
"""

private enum class Md3ShapeKind {
    TRIANGLE,
    COOKIE,
    SQUIRCLE,
    CIRCLE
}

private enum class Md3ShapeTone {
    DARK_TONAL,
    PRIMARY_SOFT,
    SECONDARY_SOFT
}

private data class FloatingMd3Shape(
    val kind: Md3ShapeKind,
    val tone: Md3ShapeTone,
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

private data class AmbientStar(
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
        scheme.background
    } else {
        lerp(Color(0xFF0A0C10), accentColor, 0.06f)
    }
    val targetSecondary = lerp(scheme.tertiary, accentColor, 0.35f)
    val targetDarkShape = lerp(Color(0xFF04060A), targetBase, 0.35f)

    val baseColor by animateColorAsState(
        targetValue = targetBase,
        animationSpec = tween(320),
        label = "spaceBaseColor"
    )
    val primaryColor by animateColorAsState(
        targetValue = accentColor,
        animationSpec = tween(320),
        label = "spacePrimaryColor"
    )
    val secondaryColor by animateColorAsState(
        targetValue = targetSecondary,
        animationSpec = tween(320),
        label = "spaceSecondaryColor"
    )
    val darkShapeColor by animateColorAsState(
        targetValue = targetDarkShape,
        animationSpec = tween(320),
        label = "spaceDarkShapeColor"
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

    val ambientStars = remember { buildAmbientStars() }
    val md3Shapes = remember { buildFloatingMd3Shapes() }
    val triangleUnitPath = remember { buildRoundedTrianglePath() }
    val cookieUnitPath = remember { buildScallopedCookiePath(lobes = 10, amplitude = 0.075f) }
    val squircleUnitPath = remember { buildSquirclePath(exponent = 2.65f) }

    Box(modifier = modifier.fillMaxSize()) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            AgslSmoothGlowLayer(
                timeSec = elapsedSec,
                parallaxOffset = parallaxOffset,
                warpProgress = warpProgress,
                baseColor = baseColor,
                primaryColor = primaryColor,
                secondaryColor = secondaryColor
            )
        } else {
            FallbackSmoothGlowLayer(
                baseColor = baseColor,
                primaryColor = primaryColor,
                secondaryColor = secondaryColor,
                parallaxOffset = parallaxOffset
            )
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            drawAmbientStars(
                stars = ambientStars,
                timeSec = elapsedSec,
                parallaxOffset = parallaxOffset,
                warpProgress = warpProgress,
                tint = lerp(Color.White, primaryColor, 0.22f)
            )
            drawFloatingMd3Shapes(
                shapes = md3Shapes,
                timeSec = elapsedSec,
                parallaxOffset = parallaxOffset,
                warpProgress = warpProgress,
                darkTone = darkShapeColor,
                primaryTone = primaryColor,
                secondaryTone = secondaryColor,
                trianglePath = triangleUnitPath,
                cookiePath = cookieUnitPath,
                squirclePath = squircleUnitPath
            )
        }
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun AgslSmoothGlowLayer(
    timeSec: Float,
    parallaxOffset: Float,
    warpProgress: Float,
    baseColor: Color,
    primaryColor: Color,
    secondaryColor: Color
) {
    val shader = remember {
        runCatching { RuntimeShader(MD3_SMOOTH_SPACE_AGSL) }.getOrNull()
    }
    val paint = remember { Paint() }

    if (shader == null) {
        FallbackSmoothGlowLayer(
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
private fun FallbackSmoothGlowLayer(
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
                colors = listOf(primaryColor.copy(alpha = 0.20f), Color.Transparent),
                center = Offset(w * 0.28f - parallaxOffset * 16f, h * 0.26f),
                radius = maxOf(w, h) * 0.65f
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(secondaryColor.copy(alpha = 0.15f), Color.Transparent),
                center = Offset(w * 0.76f - parallaxOffset * 12f, h * 0.68f),
                radius = maxOf(w, h) * 0.58f
            )
        )
    }
}

private fun buildFloatingMd3Shapes(): List<FloatingMd3Shape> = listOf(
    FloatingMd3Shape(
        kind = Md3ShapeKind.COOKIE,
        tone = Md3ShapeTone.PRIMARY_SOFT,
        x = 0.27f,
        y = 0.22f,
        radiusFraction = 0.105f,
        depth = 0.65f,
        baseRotationDeg = 12f,
        spinDegPerSec = 3.2f,
        bobAmplitudeFraction = 0.012f,
        phase = 0.4f,
        alpha = 0.17f
    ),
    FloatingMd3Shape(
        kind = Md3ShapeKind.TRIANGLE,
        tone = Md3ShapeTone.DARK_TONAL,
        x = 0.22f,
        y = 0.23f,
        radiusFraction = 0.145f,
        depth = 0.90f,
        baseRotationDeg = -22f,
        spinDegPerSec = -1.6f,
        bobAmplitudeFraction = 0.014f,
        phase = 1.1f,
        alpha = 0.78f
    ),
    FloatingMd3Shape(
        kind = Md3ShapeKind.SQUIRCLE,
        tone = Md3ShapeTone.PRIMARY_SOFT,
        x = 0.13f,
        y = 0.68f,
        radiusFraction = 0.118f,
        depth = 0.80f,
        baseRotationDeg = 28f,
        spinDegPerSec = 2.0f,
        bobAmplitudeFraction = 0.016f,
        phase = 2.3f,
        alpha = 0.15f
    ),
    FloatingMd3Shape(
        kind = Md3ShapeKind.SQUIRCLE,
        tone = Md3ShapeTone.SECONDARY_SOFT,
        x = 0.56f,
        y = 0.19f,
        radiusFraction = 0.064f,
        depth = 0.45f,
        baseRotationDeg = 14f,
        spinDegPerSec = -2.4f,
        bobAmplitudeFraction = 0.010f,
        phase = 3.5f,
        alpha = 0.11f
    ),
    FloatingMd3Shape(
        kind = Md3ShapeKind.COOKIE,
        tone = Md3ShapeTone.SECONDARY_SOFT,
        x = 0.78f,
        y = 0.58f,
        radiusFraction = 0.155f,
        depth = 0.55f,
        baseRotationDeg = 0f,
        spinDegPerSec = -2.6f,
        bobAmplitudeFraction = 0.013f,
        phase = 4.2f,
        alpha = 0.11f
    ),
    FloatingMd3Shape(
        kind = Md3ShapeKind.CIRCLE,
        tone = Md3ShapeTone.PRIMARY_SOFT,
        x = 0.88f,
        y = 0.27f,
        radiusFraction = 0.068f,
        depth = 0.75f,
        baseRotationDeg = 0f,
        spinDegPerSec = 0f,
        bobAmplitudeFraction = 0.015f,
        phase = 5.0f,
        alpha = 0.18f
    ),
    FloatingMd3Shape(
        kind = Md3ShapeKind.CIRCLE,
        tone = Md3ShapeTone.DARK_TONAL,
        x = 0.92f,
        y = 0.73f,
        radiusFraction = 0.056f,
        depth = 0.95f,
        baseRotationDeg = 0f,
        spinDegPerSec = 0f,
        bobAmplitudeFraction = 0.012f,
        phase = 1.9f,
        alpha = 0.72f
    ),
    FloatingMd3Shape(
        kind = Md3ShapeKind.CIRCLE,
        tone = Md3ShapeTone.PRIMARY_SOFT,
        x = 0.67f,
        y = 0.77f,
        radiusFraction = 0.022f,
        depth = 0.60f,
        baseRotationDeg = 0f,
        spinDegPerSec = 0f,
        bobAmplitudeFraction = 0.010f,
        phase = 2.8f,
        alpha = 0.26f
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

private fun DrawScope.drawFloatingMd3Shapes(
    shapes: List<FloatingMd3Shape>,
    timeSec: Float,
    parallaxOffset: Float,
    warpProgress: Float,
    darkTone: Color,
    primaryTone: Color,
    secondaryTone: Color,
    trianglePath: Path,
    cookiePath: Path,
    squirclePath: Path
) {
    val w = size.width
    val h = size.height
    val baseDim = minOf(w, h)
    val cxScreen = w * 0.5f
    val cyScreen = h * 0.5f

    shapes.forEach { shape ->
        val bobY = sin(timeSec * 0.45f + shape.phase) * (baseDim * shape.bobAmplitudeFraction)
        val bobX = cos(timeSec * 0.32f + shape.phase) * (baseDim * shape.bobAmplitudeFraction * 0.5f)
        val parallaxX = -parallaxOffset * 26f * shape.depth

        var cx = shape.x * w + parallaxX + bobX
        var cy = shape.y * h + bobY

        if (warpProgress > 0.005f) {
            val dx = cx - cxScreen
            val dy = cy - cyScreen
            cx += dx * warpProgress * 0.45f * shape.depth
            cy += dy * warpProgress * 0.45f * shape.depth
        }

        val radiusPx = baseDim * shape.radiusFraction * (1f + warpProgress * 0.14f)
        val effectiveAlpha = (shape.alpha * (1f - warpProgress * 0.85f)).coerceIn(0f, 1f)
        if (effectiveAlpha <= 0.005f) return@forEach

        val fillColor = when (shape.tone) {
            Md3ShapeTone.DARK_TONAL -> darkTone.copy(alpha = effectiveAlpha)
            Md3ShapeTone.PRIMARY_SOFT -> primaryTone.copy(alpha = effectiveAlpha)
            Md3ShapeTone.SECONDARY_SOFT -> secondaryTone.copy(alpha = effectiveAlpha)
        }

        if (shape.kind == Md3ShapeKind.CIRCLE) {
            drawCircle(
                color = fillColor,
                radius = radiusPx,
                center = Offset(cx, cy)
            )
        } else {
            val rotDeg = shape.baseRotationDeg + timeSec * shape.spinDegPerSec
            val path = when (shape.kind) {
                Md3ShapeKind.TRIANGLE -> trianglePath
                Md3ShapeKind.COOKIE -> cookiePath
                Md3ShapeKind.SQUIRCLE -> squirclePath
                Md3ShapeKind.CIRCLE -> squirclePath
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

private fun buildAmbientStars(): List<AmbientStar> {
    val rng = Random(40426)
    return List(46) {
        AmbientStar(
            x = rng.nextFloat(),
            y = rng.nextFloat(),
            depth = 0.40f + rng.nextFloat() * 0.80f,
            radiusDp = 0.50f + rng.nextFloat() * 0.75f,
            alpha = 0.22f + rng.nextFloat() * 0.48f,
            phase = rng.nextFloat() * 6.283f
        )
    }
}

private fun DrawScope.drawAmbientStars(
    stars: List<AmbientStar>,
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
        val shifted = (star.x - parallaxOffset * 0.045f * star.depth) % 1f
        val nx = if (shifted < 0f) shifted + 1f else shifted
        val sx = nx * w
        val sy = star.y * h
        val twinkle = 0.78f + 0.22f * sin(timeSec * 1.15f + star.phase)

        if (warpProgress > 0.01f) {
            val dx = sx - cx
            val dy = sy - cy
            val dist = hypot(dx, dy).coerceAtLeast(1f)
            val ux = dx / dist
            val uy = dy / dist
            val len = (18f + dist * 0.52f) * warpProgress * star.depth
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(Color.Transparent, tint.copy(alpha = 0.82f)),
                    start = Offset(sx, sy),
                    end = Offset(sx + ux * len, sy + uy * len)
                ),
                start = Offset(sx, sy),
                end = Offset(sx + ux * len, sy + uy * len),
                strokeWidth = (star.radiusDp * 1.15f).dp.toPx(),
                cap = StrokeCap.Round
            )
        } else {
            drawCircle(
                color = tint.copy(alpha = (star.alpha * twinkle).coerceIn(0.10f, 0.72f)),
                radius = star.radiusDp.dp.toPx(),
                center = Offset(sx, sy)
            )
        }
    }
}

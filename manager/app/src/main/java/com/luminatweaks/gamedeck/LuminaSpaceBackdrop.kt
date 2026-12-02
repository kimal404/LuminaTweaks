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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.isActive

private const val MD3_GALAXY_AGSL = """
uniform float2 iResolution;
uniform float iTime;
uniform float iParallax;
uniform float iWarp;
uniform float3 iBase;
uniform float3 iPrimary;
uniform float3 iSecondary;

float hash21(float2 p) {
    p = fract(p * float2(234.34, 435.345));
    p += dot(p, p + 34.23);
    return fract(p.x * p.y);
}

float2 hash22(float2 p) {
    float3 p3 = fract(float3(p.xyx) * float3(0.1031, 0.1030, 0.0973));
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.xx + p3.yz) * p3.zy);
}

float valueNoise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    float2 u = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + float2(1.0, 0.0));
    float c = hash21(i + float2(0.0, 1.0));
    float d = hash21(i + float2(1.0, 1.0));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

float softFbm(float2 p) {
    float v = 0.0;
    float amp = 0.55;
    float2x2 rot = float2x2(0.80, -0.60, 0.60, 0.80);
    for (int i = 0; i < 3; i++) {
        v += amp * valueNoise(p);
        p = rot * p * 1.95 + float2(11.4, 23.7);
        amp *= 0.48;
    }
    return v;
}

float starField(float2 uv, float scale, float bandBoost, float time, float seed) {
    float2 gv = uv * scale;
    float2 id = floor(gv);
    float2 f = fract(gv) - 0.5;
    float2 rnd = hash22(id + seed);
    float2 pos = (rnd - 0.5) * 0.76;
    float d = length(f - pos);
    float prob = hash21(id + seed * 1.71);
    float threshold = clamp(0.91 - bandBoost * 0.16, 0.70, 0.94);
    float present = step(threshold, prob);
    float mag = pow(clamp((prob - threshold) / (1.0 - threshold + 0.0001), 0.0, 1.0), 2.0);
    float radius = mix(0.016, 0.044, mag);
    float dotCore = 1.0 - smoothstep(0.0, radius, d);
    float twinkle = 0.84 + 0.16 * sin(time * (0.9 + rnd.x * 1.8) + rnd.y * 6.2831);
    return dotCore * present * twinkle * mix(0.28, 0.88, mag);
}

half4 main(float2 fragCoord) {
    float2 res = max(iResolution, float2(1.0, 1.0));
    float2 uv = (fragCoord - 0.5 * res) / res.y;
    uv *= (1.0 - iWarp * 0.10);

    float drift = iTime * 0.004;
    float2 p = uv + float2(iParallax * 0.025, 0.0);

    float angle = -0.26;
    float ca = cos(angle);
    float sa = sin(angle);
    float2 bandUv = float2(p.x * ca - p.y * sa, p.x * sa + p.y * ca);

    float band = exp(-bandUv.y * bandUv.y * 5.2);
    float cloudA = softFbm(bandUv * 1.65 + float2(drift, 0.0));
    float cloudB = softFbm(bandUv * 2.40 - float2(drift * 0.6, 3.1) + cloudA * 0.65);

    float primaryMist = band * smoothstep(0.26, 0.86, cloudA);
    float secondaryMist = band * smoothstep(0.38, 0.90, cloudB);

    float3 col = iBase;
    col += iPrimary * primaryMist * 0.17;
    col += iSecondary * secondaryMist * 0.11;

    float ambientGlow = exp(-dot(uv - float2(0.0, -0.35), uv - float2(0.0, -0.35)) * 1.4);
    col += iPrimary * ambientGlow * 0.045;

    float2 starUvFar = uv + float2(iParallax * 0.016, 0.0);
    float2 starUvNear = uv + float2(iParallax * 0.036, 0.0);
    float sFar = starField(starUvFar, 46.0, band, iTime, 13.7);
    float sNear = starField(starUvNear, 25.0, band * 0.7, iTime, 61.3);

    float3 starColor = mix(float3(0.94, 0.96, 1.0), iPrimary, 0.18);
    col += starColor * (sFar * 0.52 + sNear * 0.72);

    float vig = 1.0 - dot(uv * float2(0.42, 0.62), uv * float2(0.42, 0.62));
    col *= clamp(vig, 0.72, 1.0);

    float dither = (hash21(fragCoord) - 0.5) / 255.0;
    col = clamp(col + dither, 0.0, 1.0);

    return half4(half3(col), half(1.0));
}
"""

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

    Box(modifier = modifier.fillMaxSize()) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            AgslGalaxyLayer(
                timeSec = elapsedSec,
                parallaxOffset = parallaxOffset,
                warpProgress = warpProgress,
                baseColor = baseColor,
                primaryColor = primaryColor,
                secondaryColor = secondaryColor
            )
        } else {
            FallbackGalaxyLayer(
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
                tint = lerp(Color.White, primaryColor, 0.2f)
            )
        }
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun AgslGalaxyLayer(
    timeSec: Float,
    parallaxOffset: Float,
    warpProgress: Float,
    baseColor: Color,
    primaryColor: Color,
    secondaryColor: Color
) {
    val shader = remember {
        runCatching { RuntimeShader(MD3_GALAXY_AGSL) }.getOrNull()
    }
    val paint = remember { Paint() }

    if (shader == null) {
        FallbackGalaxyLayer(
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
private fun FallbackGalaxyLayer(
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
                colors = listOf(primaryColor.copy(alpha = 0.16f), Color.Transparent),
                center = Offset(w * 0.38f - parallaxOffset * 16f, h * 0.42f),
                radius = maxOf(w, h) * 0.62f
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(secondaryColor.copy(alpha = 0.11f), Color.Transparent),
                center = Offset(w * 0.68f - parallaxOffset * 12f, h * 0.54f),
                radius = maxOf(w, h) * 0.54f
            )
        )
    }
}

private fun buildAmbientStars(): List<AmbientStar> {
    val rng = Random(40426)
    return List(34) {
        AmbientStar(
            x = rng.nextFloat(),
            y = rng.nextFloat(),
            depth = 0.45f + rng.nextFloat() * 0.75f,
            radiusDp = 0.55f + rng.nextFloat() * 0.75f,
            alpha = 0.25f + rng.nextFloat() * 0.45f,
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
        val twinkle = 0.80f + 0.20f * sin(timeSec * 1.2f + star.phase)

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
                color = tint.copy(alpha = (star.alpha * twinkle).coerceIn(0.12f, 0.78f)),
                radius = star.radiusDp.dp.toPx(),
                center = Offset(sx, sy)
            )
        }
    }
}

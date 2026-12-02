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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.isActive

private const val REAL_SPACE_AGSL = """
uniform float2 iResolution;
uniform float iTime;
uniform float iParallax;
uniform float iWarp;
uniform float3 iAccent;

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

float fbm(float2 p) {
    float value = 0.0;
    float amp = 0.52;
    float2x2 rot = float2x2(0.80, -0.60, 0.60, 0.80);
    for (int i = 0; i < 4; i++) {
        value += amp * valueNoise(p);
        p = rot * p * 2.04 + float2(17.1, 31.7);
        amp *= 0.50;
    }
    return value;
}

float3 starTint(float seed) {
    if (seed < 0.24) return float3(0.70, 0.84, 1.00);
    if (seed < 0.60) return float3(0.95, 0.97, 1.00);
    if (seed < 0.84) return float3(1.00, 0.91, 0.78);
    return float3(1.00, 0.74, 0.54);
}

float3 starLayer(float2 uv, float scale, float densityBoost, float time, float seedOffset) {
    float2 gv = uv * scale;
    float2 id = floor(gv);
    float2 f = fract(gv) - 0.5;
    float2 rnd = hash22(id + seedOffset);
    float2 pos = (rnd - 0.5) * 0.78;
    float d = length(f - pos);
    float prob = hash21(id + seedOffset * 1.73);
    float threshold = clamp(0.87 - densityBoost * 0.25, 0.52, 0.92);
    float present = step(threshold, prob);
    float mag = pow(clamp((prob - threshold) / (1.0 - threshold + 0.0001), 0.0, 1.0), 2.3);
    float size = mix(0.020, 0.072, mag);
    float core = 1.0 - smoothstep(0.0, size, d);
    float halo = exp(-d * 19.0) * 0.26 * mag;
    float twinkle = 0.80 + 0.20 * sin(time * (1.1 + rnd.x * 2.6) + rnd.y * 6.2831);
    float3 col = starTint(rnd.x);
    return col * (core + halo) * present * twinkle * mix(0.32, 1.35, mag);
}

half4 main(float2 fragCoord) {
    float2 res = max(iResolution, float2(1.0, 1.0));
    float2 uv = (fragCoord - 0.5 * res) / res.y;
    uv *= (1.0 - iWarp * 0.16);
    float drift = iTime * 0.0055;

    float2 p = uv + float2(iParallax * 0.04, 0.0);
    float angle = -0.34;
    float ca = cos(angle);
    float sa = sin(angle);
    float2 bandUv = float2(p.x * ca - p.y * sa, p.x * sa + p.y * ca);

    float bandProfile = exp(-bandUv.y * bandUv.y * 7.2);

    float2 q = float2(
        fbm(bandUv * 2.2 + float2(drift, 0.0)),
        fbm(bandUv * 2.2 + float2(5.2, 1.3 - drift * 0.7))
    );
    float2 r = float2(
        fbm(bandUv * 3.1 + 1.85 * q + float2(1.7, 9.2)),
        fbm(bandUv * 3.1 + 1.85 * q + float2(8.3, 2.8))
    );
    float nebula = fbm(bandUv * 2.5 + 1.6 * r);
    float fineGas = fbm(bandUv * 5.6 - 1.2 * q);

    float dustRift = smoothstep(0.42, 0.76, fbm(bandUv * 3.8 + r * 1.15));
    float riftMask = exp(-bandUv.y * bandUv.y * 26.0);
    float occlusion = 1.0 - dustRift * riftMask * 0.80;

    float3 col = float3(0.005, 0.008, 0.015);
    col += float3(0.010, 0.018, 0.038) * smoothstep(-0.6, 0.6, -uv.y);

    float3 outerHalo = float3(0.042, 0.082, 0.190);
    float3 tealFilament = float3(0.075, 0.215, 0.335);
    float3 warmCore = float3(0.42, 0.30, 0.20);
    float3 subtleEmission = mix(float3(0.20, 0.08, 0.16), iAccent * 0.40, 0.22);

    float coreMask = exp(-bandUv.y * bandUv.y * 19.0) * smoothstep(0.30, 0.82, nebula);
    float gasIntensity = bandProfile * smoothstep(0.24, 0.85, nebula);

    col += outerHalo * gasIntensity * 0.90;
    col += tealFilament * bandProfile * smoothstep(0.48, 0.88, fineGas) * 0.42;
    col += warmCore * coreMask * 0.56;
    col += subtleEmission * bandProfile * smoothstep(0.56, 0.90, r.x) * 0.30;
    col *= occlusion;

    float starDensity = bandProfile * occlusion;
    float2 starUv1 = uv + float2(iParallax * 0.022, 0.0);
    float2 starUv2 = uv + float2(iParallax * 0.052, 0.0);
    float2 starUv3 = uv + float2(iParallax * 0.090, 0.0);

    col += starLayer(starUv1, 64.0, starDensity, iTime, 11.3) * 0.72;
    col += starLayer(starUv2, 36.0, starDensity * 0.8, iTime, 47.9) * 0.95;
    col += starLayer(starUv3, 19.0, starDensity * 0.5, iTime, 91.7) * 1.15;

    float2 planetCenter = float2(0.86 - iParallax * 0.075, 1.38);
    float planetRadius = 1.18;
    float2 dp = uv - planetCenter;
    float pDist = length(dp);
    float insidePlanet = 1.0 - smoothstep(planetRadius - 0.004, planetRadius + 0.004, pDist);

    float2 sunDir = normalize(float2(-0.62, -0.78));
    float2 nrm = dp / max(pDist, 0.0001);
    float sunLit = smoothstep(-0.18, 0.85, dot(nrm, sunDir));

    float atmoDist = max(pDist - planetRadius, 0.0);
    float atmoOuter = exp(-atmoDist * 26.0) * (0.20 + 0.80 * sunLit);
    float atmoRim = exp(-abs(pDist - planetRadius) * 135.0) * (0.35 + 0.65 * sunLit);

    float3 nightSide = float3(0.003, 0.005, 0.010);
    float surfaceNoise = fbm(dp * 6.0 + float2(0.0, iTime * 0.002));
    float3 terminatorTint = float3(0.05, 0.11, 0.22) * smoothstep(0.35, 0.95, sunLit) * (0.55 + 0.45 * surfaceNoise) * smoothstep(planetRadius - 0.14, planetRadius, pDist);

    col = mix(col, nightSide + terminatorTint, insidePlanet);
    col += float3(0.28, 0.58, 1.00) * atmoOuter * 0.56 * (1.0 - insidePlanet * 0.65);
    col += float3(0.76, 0.90, 1.00) * atmoRim * 0.85;

    float vig = 1.0 - dot(uv * float2(0.45, 0.68), uv * float2(0.45, 0.68));
    col *= clamp(vig, 0.58, 1.0);

    col = col / (col + float3(0.85));
    col = pow(max(col, float3(0.0001)), float3(0.92));

    return half4(half3(col), half(1.0));
}
"""

private data class HeroStar(
    val x: Float,
    val y: Float,
    val depth: Float,
    val size: Float,
    val color: Color,
    val phase: Float,
    val hasSpikes: Boolean
)

@Composable
fun LuminaSpaceBackdrop(
    modifier: Modifier = Modifier,
    parallaxOffset: Float = 0f,
    warpProgress: Float = 0f,
    accentColor: Color = Color(0xFF4F8CFF)
) {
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

    val heroStars = remember { buildHeroStars() }

    Box(modifier = modifier.fillMaxSize()) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            AgslSpaceLayer(
                timeSec = elapsedSec,
                parallaxOffset = parallaxOffset,
                warpProgress = warpProgress,
                accentColor = accentColor
            )
        } else {
            FallbackSpaceLayer(
                timeSec = elapsedSec,
                parallaxOffset = parallaxOffset
            )
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            drawOpticalHeroStars(
                stars = heroStars,
                timeSec = elapsedSec,
                parallaxOffset = parallaxOffset,
                warpProgress = warpProgress
            )
            drawSubtleMeteor(timeSec = elapsedSec)
        }
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun AgslSpaceLayer(
    timeSec: Float,
    parallaxOffset: Float,
    warpProgress: Float,
    accentColor: Color
) {
    val shader = remember {
        runCatching { RuntimeShader(REAL_SPACE_AGSL) }.getOrNull()
    }
    val paint = remember { Paint() }

    if (shader == null) {
        FallbackSpaceLayer(timeSec = timeSec, parallaxOffset = parallaxOffset)
        return
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        shader.setFloatUniform("iResolution", size.width, size.height)
        shader.setFloatUniform("iTime", timeSec)
        shader.setFloatUniform("iParallax", parallaxOffset)
        shader.setFloatUniform("iWarp", warpProgress)
        shader.setFloatUniform("iAccent", accentColor.red, accentColor.green, accentColor.blue)
        paint.shader = shader
        drawIntoCanvas { canvas ->
            canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height, paint)
        }
    }
}

@Composable
private fun FallbackSpaceLayer(
    timeSec: Float,
    parallaxOffset: Float
) {
    val fieldStars = remember {
        val rng = Random(2026)
        List(180) {
            HeroStar(
                x = rng.nextFloat(),
                y = rng.nextFloat(),
                depth = 0.25f + rng.nextFloat() * 0.75f,
                size = 0.55f + rng.nextFloat() * 1.05f,
                color = when (rng.nextInt(4)) {
                    0 -> Color(0xFFB5D2FF)
                    1 -> Color(0xFFF5F8FF)
                    2 -> Color(0xFFFFE9C8)
                    else -> Color(0xFFFFC194)
                },
                phase = rng.nextFloat() * 6.283f,
                hasSpikes = false
            )
        }
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        drawRect(color = Color(0xFF04060C))
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x2E22447A), Color(0x1417294A), Color.Transparent),
                center = Offset(w * 0.45f - parallaxOffset * 18f, h * 0.48f),
                radius = maxOf(w, h) * 0.65f
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x226E4D36), Color.Transparent),
                center = Offset(w * 0.56f - parallaxOffset * 14f, h * 0.42f),
                radius = maxOf(w, h) * 0.36f
            )
        )

        fieldStars.forEach { star ->
            val shifted = (star.x - parallaxOffset * 0.04f * star.depth) % 1f
            val nx = if (shifted < 0f) shifted + 1f else shifted
            val twinkle = 0.65f + 0.35f * sin(timeSec * 1.4f + star.phase)
            drawCircle(
                color = star.color.copy(alpha = (0.68f * twinkle).coerceIn(0.15f, 0.9f)),
                radius = star.size.dp.toPx(),
                center = Offset(nx * w, star.y * h)
            )
        }

        val pCenter = Offset(w * 0.88f - parallaxOffset * 28f, h * 1.88f)
        val pRadius = h * 1.18f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x554892FF), Color.Transparent),
                center = pCenter,
                radius = pRadius * 1.12f
            ),
            radius = pRadius * 1.12f,
            center = pCenter
        )
        drawCircle(
            color = Color(0xFF04060B),
            radius = pRadius,
            center = pCenter
        )
    }
}

private fun buildHeroStars(): List<HeroStar> {
    val rng = Random(40499)
    val palette = listOf(
        Color(0xFFA8CCFF),
        Color(0xFFF6F9FF),
        Color(0xFFFFECCD),
        Color(0xFFFFC89E)
    )
    return List(18) { idx ->
        HeroStar(
            x = rng.nextFloat(),
            y = 0.06f + rng.nextFloat() * 0.74f,
            depth = 0.85f + rng.nextFloat() * 0.6f,
            size = if (idx < 6) 1.55f + rng.nextFloat() * 0.65f else 1.0f + rng.nextFloat() * 0.45f,
            color = palette[idx % palette.size],
            phase = rng.nextFloat() * 6.283f,
            hasSpikes = idx < 6
        )
    }
}

private fun DrawScope.drawOpticalHeroStars(
    stars: List<HeroStar>,
    timeSec: Float,
    parallaxOffset: Float,
    warpProgress: Float
) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.5f

    stars.forEach { star ->
        val shifted = (star.x - parallaxOffset * 0.075f * star.depth) % 1f
        val nx = if (shifted < 0f) shifted + 1f else shifted
        val sx = nx * w
        val sy = star.y * h

        val twinkle = 0.78f + 0.22f * sin(timeSec * 1.7f + star.phase)

        if (warpProgress > 0.01f) {
            val dx = sx - cx
            val dy = sy - cy
            val dist = hypot(dx, dy).coerceAtLeast(1f)
            val ux = dx / dist
            val uy = dy / dist
            val len = (24f + dist * 0.65f) * warpProgress * star.depth
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(Color.Transparent, star.color.copy(alpha = 0.9f)),
                    start = Offset(sx, sy),
                    end = Offset(sx + ux * len, sy + uy * len)
                ),
                start = Offset(sx, sy),
                end = Offset(sx + ux * len, sy + uy * len),
                strokeWidth = (star.size * 0.9f).dp.toPx(),
                cap = StrokeCap.Round
            )
            return@forEach
        }

        val haloRadius = (star.size * 5.8f).dp.toPx().coerceAtLeast(2f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    star.color.copy(alpha = 0.34f * twinkle),
                    star.color.copy(alpha = 0.08f * twinkle),
                    Color.Transparent
                ),
                center = Offset(sx, sy),
                radius = haloRadius
            ),
            radius = haloRadius,
            center = Offset(sx, sy)
        )

        if (star.hasSpikes) {
            val spikeLen = (star.size * 8.5f).dp.toPx() * (0.85f + 0.15f * twinkle)
            val stroke = 0.75.dp.toPx()
            val spikeColor = star.color.copy(alpha = 0.52f * twinkle)

            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, spikeColor, Color.Transparent),
                    startX = sx - spikeLen,
                    endX = sx + spikeLen
                ),
                start = Offset(sx - spikeLen, sy),
                end = Offset(sx + spikeLen, sy),
                strokeWidth = stroke
            )
            drawLine(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, spikeColor, Color.Transparent),
                    startY = sy - spikeLen,
                    endY = sy + spikeLen
                ),
                start = Offset(sx, sy - spikeLen),
                end = Offset(sx, sy + spikeLen),
                strokeWidth = stroke
            )
        }

        drawCircle(
            color = Color.White.copy(alpha = (0.92f * twinkle).coerceIn(0.4f, 1f)),
            radius = (star.size * 0.85f).dp.toPx(),
            center = Offset(sx, sy)
        )
    }
}

private fun DrawScope.drawSubtleMeteor(timeSec: Float) {
    val cycleDur = 9.5f
    val activeDur = 0.65f
    val localT = timeSec % cycleDur
    if (localT > activeDur) return

    val cycleIdx = (timeSec / cycleDur).toInt()
    val seedX = ((cycleIdx * 73 + 19) % 100) / 100f
    val seedY = ((cycleIdx * 41 + 11) % 100) / 100f

    val progress = (localT / activeDur).coerceIn(0f, 1f)
    val fade = sin(progress * 3.1415927f).coerceIn(0f, 1f)

    val startX = size.width * (0.28f + seedX * 0.52f)
    val startY = size.height * (0.06f + seedY * 0.28f)
    val angle = 2.52f
    val travel = size.width * 0.24f * progress
    val tailLen = size.width * 0.11f * (0.4f + 0.6f * fade)

    val headX = startX + cos(angle) * travel
    val headY = startY + sin(angle) * travel
    val tailX = headX - cos(angle) * tailLen
    val tailY = headY - sin(angle) * tailLen

    drawLine(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.Transparent,
                Color(0xFFB7D6FF).copy(alpha = 0.35f * fade),
                Color.White.copy(alpha = 0.88f * fade)
            ),
            start = Offset(tailX, tailY),
            end = Offset(headX, headY)
        ),
        start = Offset(tailX, tailY),
        end = Offset(headX, headY),
        strokeWidth = 1.4.dp.toPx(),
        cap = StrokeCap.Round
    )
}

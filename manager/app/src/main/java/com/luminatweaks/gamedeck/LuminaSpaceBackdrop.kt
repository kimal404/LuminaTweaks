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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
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

    float swayX = cos(iTime * 0.22) * 0.095;
    float swayY = sin(iTime * 0.26) * 0.065;
    float px = iParallax * 0.028;

    float2 warmCenter = float2(-0.46 - px + swayX, -0.16 + swayY);
    float2 mistCenter = float2(0.32 - px * 0.7 - swayX * 0.8, 0.22 - swayY * 0.9);
    float2 upperCenter = float2(0.05 - px * 0.5 + swayY, -0.38 + swayX * 0.5);

    float washLeft = exp(-dot(uv - warmCenter, uv - warmCenter) * 0.54);
    float washRight = exp(-dot(uv - mistCenter, uv - mistCenter) * 0.62);
    float washTop = exp(-dot(uv - upperCenter, uv - upperCenter) * 0.82);

    float3 col = iBase;
    col += iPrimary * washLeft * 0.34;
    col += iSecondary * washRight * 0.24;
    col += iPrimary * washTop * 0.14;

    float softVig = 1.0 - dot(uv * float2(0.26, 0.44), uv * float2(0.26, 0.44));
    col *= clamp(softVig, 0.74, 1.0);

    float dither = (hash21(fragCoord) - 0.5) / 255.0;
    col = clamp(col + dither, 0.0, 1.0);

    return half4(half3(col), half(1.0));
}
"""

private enum class Md3ShapeKind {
    COOKIE,
    CLOVER,
    PILL,
    TRIANGLE,
    SQUIRCLE,
    CIRCLE
}

private data class FloatingMd3Shape(
    val kind: Md3ShapeKind,
    val useSecondaryTone: Boolean,
    val startX: Float,
    val startY: Float,
    val vx: Float,
    val vy: Float,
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
    val vx: Float,
    val vy: Float,
    val depth: Float,
    val radiusDp: Float,
    val alpha: Float,
    val phase: Float
)

@Composable
fun LuminaSpaceBackdrop(
    modifier: Modifier = Modifier,
    parallaxProvider: () -> Float = { 0f },
    warpProvider: () -> Float = { 0f },
    accentColor: Color = MaterialTheme.colorScheme.primary,
    isAnimating: Boolean = true
) {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.background.luminance() < 0.5f

    val targetBase = if (isDark) {
        lerp(scheme.background, Color(0xFF070A10), 0.48f)
    } else {
        lerp(Color(0xFF0A0E16), accentColor, 0.10f)
    }
    val targetSecondary = lerp(scheme.tertiary, accentColor, 0.48f)

    val baseColorState = animateColorAsState(
        targetValue = targetBase,
        animationSpec = tween(420),
        label = "spaceBlurBaseColor"
    )
    val primaryColorState = animateColorAsState(
        targetValue = accentColor,
        animationSpec = tween(420),
        label = "spaceBlurPrimaryColor"
    )
    val secondaryColorState = animateColorAsState(
        targetValue = targetSecondary,
        animationSpec = tween(420),
        label = "spaceBlurSecondaryColor"
    )

    val context = LocalContext.current
    val lifecycleOwner = remember(context) { context.findActivity() as? LifecycleOwner }
    var isResumed by remember { mutableStateOf(true) }

    DisposableEffect(lifecycleOwner) {
        if (lifecycleOwner == null) {
            onDispose {}
        } else {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> isResumed = true
                    Lifecycle.Event.ON_PAUSE -> isResumed = false
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
            }
        }
    }

    val elapsedSecState = remember { mutableFloatStateOf(0f) }
    val shouldAnimate = isAnimating && isResumed

    LaunchedEffect(shouldAnimate) {
        if (!shouldAnimate) return@LaunchedEffect
        var lastNanos = 0L
        while (isActive) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val deltaSec = ((frameNanos - lastNanos) / 1_000_000_000.0).coerceIn(0.0, 0.1)
                    elapsedSecState.floatValue = ((elapsedSecState.floatValue + deltaSec) % 3600.0).toFloat()
                }
                lastNanos = frameNanos
            }
        }
    }

    val stars = remember { buildFaintGalaxyStars() }
    val farShapes = remember { buildFarBlurredMd3Shapes() }
    val midShapes = remember { buildMidFloatingMd3Shapes() }
    val cookiePath = remember { buildScallopedCookiePath(lobes = 10, amplitude = 0.082f) }
    val cloverPath = remember { buildCloverPath() }
    val pillPath = remember { buildPillPath() }
    val trianglePath = remember { buildRoundedTrianglePath() }
    val squirclePath = remember { buildSquirclePath(exponent = 2.65f) }

    val farBlurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier
            .fillMaxSize()
            .blur(18.dp)
    } else {
        Modifier.fillMaxSize()
    }

    val midBlurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier
            .fillMaxSize()
            .blur(3.dp)
    } else {
        Modifier.fillMaxSize()
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            AgslDiffusedWashLayer(
                timeProvider = { elapsedSecState.floatValue },
                parallaxProvider = parallaxProvider,
                warpProvider = warpProvider,
                baseColorProvider = { baseColorState.value },
                primaryColorProvider = { primaryColorState.value },
                secondaryColorProvider = { secondaryColorState.value }
            )
        } else {
            FallbackDiffusedWashLayer(
                timeProvider = { elapsedSecState.floatValue },
                parallaxProvider = parallaxProvider,
                baseColorProvider = { baseColorState.value },
                primaryColorProvider = { primaryColorState.value },
                secondaryColorProvider = { secondaryColorState.value }
            )
        }

        Canvas(modifier = farBlurModifier) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            drawFloatingMd3Shapes(
                shapes = farShapes,
                timeSec = elapsedSecState.floatValue,
                parallaxOffset = parallaxProvider(),
                warpProgress = warpProvider(),
                primaryTint = lerp(primaryColorState.value, Color.White, 0.24f),
                secondaryTint = lerp(secondaryColorState.value, Color.White, 0.20f),
                cookiePath = cookiePath,
                cloverPath = cloverPath,
                pillPath = pillPath,
                trianglePath = trianglePath,
                squirclePath = squirclePath
            )
        }

        Canvas(modifier = midBlurModifier) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            drawFloatingMd3Shapes(
                shapes = midShapes,
                timeSec = elapsedSecState.floatValue,
                parallaxOffset = parallaxProvider(),
                warpProgress = warpProvider(),
                primaryTint = lerp(primaryColorState.value, Color.White, 0.34f),
                secondaryTint = lerp(secondaryColorState.value, Color.White, 0.28f),
                cookiePath = cookiePath,
                cloverPath = cloverPath,
                pillPath = pillPath,
                trianglePath = trianglePath,
                squirclePath = squirclePath
            )
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            drawFaintGalaxyStars(
                stars = stars,
                timeSec = elapsedSecState.floatValue,
                parallaxOffset = parallaxProvider(),
                warpProgress = warpProvider(),
                tint = lerp(Color.White, primaryColorState.value, 0.28f)
            )
        }
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun AgslDiffusedWashLayer(
    timeProvider: () -> Float,
    parallaxProvider: () -> Float,
    warpProvider: () -> Float,
    baseColorProvider: () -> Color,
    primaryColorProvider: () -> Color,
    secondaryColorProvider: () -> Color
) {
    val shader = remember {
        runCatching { RuntimeShader(MD3_DIFFUSED_BLUR_AGSL) }.getOrNull()
    }
    val paint = remember { Paint() }

    if (shader == null) {
        FallbackDiffusedWashLayer(
            timeProvider = timeProvider,
            parallaxProvider = parallaxProvider,
            baseColorProvider = baseColorProvider,
            primaryColorProvider = primaryColorProvider,
            secondaryColorProvider = secondaryColorProvider
        )
        return
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        val base = baseColorProvider()
        val primary = primaryColorProvider()
        val secondary = secondaryColorProvider()
        shader.setFloatUniform("iResolution", size.width, size.height)
        shader.setFloatUniform("iTime", timeProvider())
        shader.setFloatUniform("iParallax", parallaxProvider())
        shader.setFloatUniform("iWarp", warpProvider())
        shader.setFloatUniform("iBase", base.red, base.green, base.blue)
        shader.setFloatUniform("iPrimary", primary.red, primary.green, primary.blue)
        shader.setFloatUniform("iSecondary", secondary.red, secondary.green, secondary.blue)
        paint.shader = shader
        drawIntoCanvas { canvas ->
            canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height, paint)
        }
    }
}

@Composable
private fun FallbackDiffusedWashLayer(
    timeProvider: () -> Float,
    parallaxProvider: () -> Float,
    baseColorProvider: () -> Color,
    primaryColorProvider: () -> Color,
    secondaryColorProvider: () -> Color
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val t = timeProvider()
        val px = parallaxProvider()
        val base = baseColorProvider()
        val primary = primaryColorProvider()
        val secondary = secondaryColorProvider()

        drawRect(color = base)
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    primary.copy(alpha = 0.30f),
                    primary.copy(alpha = 0.11f),
                    Color.Transparent
                ),
                center = Offset(
                    w * 0.24f - px * 16f + cos(t * 0.22f) * w * 0.05f,
                    h * 0.32f + sin(t * 0.26f) * h * 0.05f
                ),
                radius = maxOf(w, h) * 0.85f
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    secondary.copy(alpha = 0.20f),
                    Color.Transparent
                ),
                center = Offset(
                    w * 0.72f - px * 12f - cos(t * 0.18f) * w * 0.05f,
                    h * 0.68f - sin(t * 0.24f) * h * 0.05f
                ),
                radius = maxOf(w, h) * 0.78f
            )
        )
    }
}

private fun buildFarBlurredMd3Shapes(): List<FloatingMd3Shape> = listOf(
    FloatingMd3Shape(
        kind = Md3ShapeKind.COOKIE,
        useSecondaryTone = false,
        startX = 0.16f,
        startY = 0.24f,
        vx = 0.008f,
        vy = -0.005f,
        radiusFraction = 0.22f,
        depth = 0.45f,
        baseRotationDeg = 12f,
        spinDegPerSec = 4.2f,
        bobAmplitudeFraction = 0.022f,
        phase = 0.3f,
        alpha = 0.14f
    ),
    FloatingMd3Shape(
        kind = Md3ShapeKind.CLOVER,
        useSecondaryTone = true,
        startX = 0.78f,
        startY = 0.28f,
        vx = -0.007f,
        vy = 0.006f,
        radiusFraction = 0.24f,
        depth = 0.55f,
        baseRotationDeg = -18f,
        spinDegPerSec = -3.8f,
        bobAmplitudeFraction = 0.025f,
        phase = 1.6f,
        alpha = 0.13f
    ),
    FloatingMd3Shape(
        kind = Md3ShapeKind.SQUIRCLE,
        useSecondaryTone = false,
        startX = 0.44f,
        startY = 0.74f,
        vx = 0.009f,
        vy = -0.007f,
        radiusFraction = 0.20f,
        depth = 0.40f,
        baseRotationDeg = 28f,
        spinDegPerSec = 3.2f,
        bobAmplitudeFraction = 0.020f,
        phase = 2.8f,
        alpha = 0.12f
    ),
    FloatingMd3Shape(
        kind = Md3ShapeKind.TRIANGLE,
        useSecondaryTone = true,
        startX = 0.88f,
        startY = 0.76f,
        vx = -0.006f,
        vy = -0.008f,
        radiusFraction = 0.19f,
        depth = 0.50f,
        baseRotationDeg = -10f,
        spinDegPerSec = 4.8f,
        bobAmplitudeFraction = 0.024f,
        phase = 4.1f,
        alpha = 0.12f
    ),
    FloatingMd3Shape(
        kind = Md3ShapeKind.CIRCLE,
        useSecondaryTone = false,
        startX = 0.56f,
        startY = 0.18f,
        vx = 0.006f,
        vy = 0.005f,
        radiusFraction = 0.16f,
        depth = 0.35f,
        baseRotationDeg = 0f,
        spinDegPerSec = 0f,
        bobAmplitudeFraction = 0.018f,
        phase = 5.2f,
        alpha = 0.13f
    )
)

private fun buildMidFloatingMd3Shapes(): List<FloatingMd3Shape> = listOf(
    FloatingMd3Shape(
        kind = Md3ShapeKind.CLOVER,
        useSecondaryTone = false,
        startX = 0.22f,
        startY = 0.54f,
        vx = 0.014f,
        vy = -0.011f,
        radiusFraction = 0.088f,
        depth = 0.85f,
        baseRotationDeg = 14f,
        spinDegPerSec = 8.5f,
        bobAmplitudeFraction = 0.028f,
        phase = 0.5f,
        alpha = 0.14f
    ),
    FloatingMd3Shape(
        kind = Md3ShapeKind.COOKIE,
        useSecondaryTone = true,
        startX = 0.62f,
        startY = 0.38f,
        vx = 0.012f,
        vy = -0.014f,
        radiusFraction = 0.095f,
        depth = 0.92f,
        baseRotationDeg = -22f,
        spinDegPerSec = -7.2f,
        bobAmplitudeFraction = 0.032f,
        phase = 1.9f,
        alpha = 0.15f
    ),
    FloatingMd3Shape(
        kind = Md3ShapeKind.PILL,
        useSecondaryTone = false,
        startX = 0.42f,
        startY = 0.22f,
        vx = 0.016f,
        vy = -0.009f,
        radiusFraction = 0.068f,
        depth = 0.78f,
        baseRotationDeg = 32f,
        spinDegPerSec = 9.4f,
        bobAmplitudeFraction = 0.026f,
        phase = 2.7f,
        alpha = 0.13f
    ),
    FloatingMd3Shape(
        kind = Md3ShapeKind.TRIANGLE,
        useSecondaryTone = false,
        startX = 0.80f,
        startY = 0.52f,
        vx = -0.011f,
        vy = -0.013f,
        radiusFraction = 0.080f,
        depth = 0.88f,
        baseRotationDeg = 8f,
        spinDegPerSec = 6.8f,
        bobAmplitudeFraction = 0.030f,
        phase = 3.5f,
        alpha = 0.13f
    ),
    FloatingMd3Shape(
        kind = Md3ShapeKind.SQUIRCLE,
        useSecondaryTone = true,
        startX = 0.10f,
        startY = 0.82f,
        vx = 0.015f,
        vy = -0.012f,
        radiusFraction = 0.072f,
        depth = 0.80f,
        baseRotationDeg = 18f,
        spinDegPerSec = -8.2f,
        bobAmplitudeFraction = 0.024f,
        phase = 4.4f,
        alpha = 0.12f
    ),
    FloatingMd3Shape(
        kind = Md3ShapeKind.PILL,
        useSecondaryTone = true,
        startX = 0.52f,
        startY = 0.78f,
        vx = -0.013f,
        vy = -0.010f,
        radiusFraction = 0.058f,
        depth = 0.95f,
        baseRotationDeg = -28f,
        spinDegPerSec = 10.5f,
        bobAmplitudeFraction = 0.028f,
        phase = 5.1f,
        alpha = 0.12f
    ),
    FloatingMd3Shape(
        kind = Md3ShapeKind.CIRCLE,
        useSecondaryTone = false,
        startX = 0.34f,
        startY = 0.44f,
        vx = 0.011f,
        vy = -0.015f,
        radiusFraction = 0.048f,
        depth = 1.0f,
        baseRotationDeg = 0f,
        spinDegPerSec = 0f,
        bobAmplitudeFraction = 0.022f,
        phase = 0.9f,
        alpha = 0.16f
    ),
    FloatingMd3Shape(
        kind = Md3ShapeKind.CLOVER,
        useSecondaryTone = true,
        startX = 0.90f,
        startY = 0.16f,
        vx = -0.014f,
        vy = 0.009f,
        radiusFraction = 0.064f,
        depth = 0.82f,
        baseRotationDeg = 42f,
        spinDegPerSec = -9.0f,
        bobAmplitudeFraction = 0.026f,
        phase = 2.2f,
        alpha = 0.13f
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
    val steps = 88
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

private fun buildCloverPath(): Path {
    val steps = 80
    val path = Path()
    val twoPi = (PI * 2.0).toFloat()
    for (i in 0 until steps) {
        val theta = twoPi * i / steps.toFloat()
        val r = 0.85f + 0.20f * cos(4f * theta)
        val x = r * cos(theta)
        val y = r * sin(theta)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

private fun buildPillPath(): Path {
    return Path().apply {
        addRoundRect(
            RoundRect(
                left = -1.18f,
                top = -0.56f,
                right = 1.18f,
                bottom = 0.56f,
                cornerRadius = CornerRadius(0.56f, 0.56f)
            )
        )
    }
}

private fun buildSquirclePath(exponent: Float): Path {
    val steps = 64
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
    primaryTint: Color,
    secondaryTint: Color,
    cookiePath: Path,
    cloverPath: Path,
    pillPath: Path,
    trianglePath: Path,
    squirclePath: Path
) {
    val w = size.width
    val h = size.height
    val baseDim = minOf(w, h)
    val cxScreen = w * 0.5f
    val cyScreen = h * 0.5f
    val wrapSpan = 1.36f
    val wrapMargin = 0.18f

    shapes.forEach { elem ->
        val rawX = (elem.startX + wrapMargin + timeSec * elem.vx - parallaxOffset * 0.036f * elem.depth) % wrapSpan
        val normX = (if (rawX < 0f) rawX + wrapSpan else rawX) - wrapMargin

        val rawY = (elem.startY + wrapMargin + timeSec * elem.vy) % wrapSpan
        val normY = (if (rawY < 0f) rawY + wrapSpan else rawY) - wrapMargin

        val bobY = sin(timeSec * 0.55f + elem.phase) * (baseDim * elem.bobAmplitudeFraction)
        val bobX = cos(timeSec * 0.42f + elem.phase) * (baseDim * elem.bobAmplitudeFraction * 0.65f)

        var cx = normX * w + bobX
        var cy = normY * h + bobY

        if (warpProgress > 0.005f) {
            val dx = cx - cxScreen
            val dy = cy - cyScreen
            cx += dx * warpProgress * 0.42f * elem.depth
            cy += dy * warpProgress * 0.42f * elem.depth
        }

        val radiusPx = baseDim * elem.radiusFraction * (1f + warpProgress * 0.16f)
        val effectiveAlpha = (elem.alpha * (1f - warpProgress * 0.85f)).coerceIn(0f, 1f)
        if (effectiveAlpha <= 0.002f) return@forEach

        val baseTint = if (elem.useSecondaryTone) secondaryTint else primaryTint
        val fillColor = baseTint.copy(alpha = effectiveAlpha)

        if (elem.kind == Md3ShapeKind.CIRCLE) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(fillColor, fillColor.copy(alpha = effectiveAlpha * 0.35f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = radiusPx * 1.2f
                ),
                radius = radiusPx * 1.2f,
                center = Offset(cx, cy)
            )
        } else {
            val rotDeg = elem.baseRotationDeg + timeSec * elem.spinDegPerSec
            val path = when (elem.kind) {
                Md3ShapeKind.COOKIE -> cookiePath
                Md3ShapeKind.CLOVER -> cloverPath
                Md3ShapeKind.PILL -> pillPath
                Md3ShapeKind.TRIANGLE -> trianglePath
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

private fun buildFaintGalaxyStars(): List<FaintGalaxyStar> {
    val rng = Random(40426)
    return List(36) {
        FaintGalaxyStar(
            x = rng.nextFloat(),
            y = rng.nextFloat(),
            vx = (rng.nextFloat() - 0.35f) * 0.006f,
            vy = -(0.003f + rng.nextFloat() * 0.007f),
            depth = 0.40f + rng.nextFloat() * 0.75f,
            radiusDp = 0.55f + rng.nextFloat() * 0.85f,
            alpha = 0.16f + rng.nextFloat() * 0.34f,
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
        val rawX = (star.x + timeSec * star.vx - parallaxOffset * 0.042f * star.depth) % 1f
        val nx = if (rawX < 0f) rawX + 1f else rawX
        val rawY = (star.y + timeSec * star.vy) % 1f
        val ny = if (rawY < 0f) rawY + 1f else rawY
        val sx = nx * w
        val sy = ny * h
        val twinkle = 0.72f + 0.28f * sin(timeSec * 1.25f + star.phase)

        if (warpProgress > 0.01f) {
            val dx = sx - cx
            val dy = sy - cy
            val dist = hypot(dx, dy).coerceAtLeast(1f)
            val ux = dx / dist
            val uy = dy / dist
            val len = (18f + dist * 0.48f) * warpProgress * star.depth
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(Color.Transparent, tint.copy(alpha = 0.78f)),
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
                color = tint.copy(alpha = (star.alpha * twinkle).coerceIn(0.08f, 0.52f)),
                radius = star.radiusDp.dp.toPx(),
                center = Offset(sx, sy)
            )
        }
    }
}

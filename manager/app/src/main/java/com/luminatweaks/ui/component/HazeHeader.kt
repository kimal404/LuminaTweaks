package com.luminatweaks.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.luminatweaks.ui.theme.GlassBlurSettings
import com.luminatweaks.ui.theme.LocalGlassBlurSettings
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

fun Modifier.luminaGlassSurface(
    hazeState: HazeState?,
    baseColor: Color,
    blurSettings: GlassBlurSettings,
    progress: Float = 1f,
    noiseFactor: Float = 0.015f
): Modifier {
    val p = progress.coerceIn(0f, 1f)
    return if (blurSettings.enabled && hazeState != null && p > 0.01f) {
        val effectiveAlpha = (blurSettings.surfaceAlpha * p).coerceIn(0f, 0.96f)
        this.hazeEffect(
            state = hazeState,
            style = HazeStyle(
                backgroundColor = baseColor,
                tints = listOf(
                    HazeTint(baseColor.copy(alpha = effectiveAlpha))
                ),
                blurRadius = (blurSettings.radiusDp * p).dp,
                noiseFactor = noiseFactor
            )
        )
    } else {
        this.background(baseColor.copy(alpha = p))
    }
}

@Composable
fun Modifier.luminaHazeHeader(
    hazeState: HazeState,
    surfaceColor: Color,
    overlappedFraction: Float
): Modifier {
    val blurSettings = LocalGlassBlurSettings.current
    val blurProgress = (overlappedFraction * 1.35f).coerceIn(0f, 1f)
    return when {
        blurProgress <= 0.01f -> {
            this
                .fillMaxWidth()
                .statusBarsPadding()
        }
        blurSettings.enabled -> {
            val tintAlpha = (blurSettings.surfaceAlpha * 1.08f).coerceIn(0.32f, 0.92f)
            this
                .fillMaxWidth()
                .hazeEffect(
                    state = hazeState,
                    style = HazeStyle(
                        backgroundColor = surfaceColor,
                        tints = listOf(
                            HazeTint(surfaceColor.copy(alpha = tintAlpha * blurProgress))
                        ),
                        blurRadius = (blurSettings.radiusDp * blurProgress).dp,
                        noiseFactor = 0f
                    )
                ) {
                    progressive = HazeProgressive.verticalGradient(
                        startIntensity = 1f,
                        endIntensity = 0f
                    )
                }
                .background(
                    brush = Brush.verticalGradient(
                        0.0f to surfaceColor.copy(alpha = 0.84f * blurProgress),
                        0.65f to surfaceColor.copy(alpha = 0.56f * blurProgress),
                        1.0f to Color.Transparent
                    )
                )
                .statusBarsPadding()
        }
        else -> {
            this
                .fillMaxWidth()
                .background(
                    brush = Brush.verticalGradient(
                        0.0f to surfaceColor.copy(alpha = 0.97f * blurProgress),
                        0.72f to surfaceColor.copy(alpha = 0.88f * blurProgress),
                        1.0f to Color.Transparent
                    )
                )
                .statusBarsPadding()
        }
    }
}

/*
 * Copyright (C) 2026-2027 KowX
 * Copyright (C) 2026-2027 Zexshia
 * Copyright (C) 2026 kimal
 *
 * Adapted from KOWX712/KernelSU (KowSU) UI, Apache License 2.0.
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

package com.luminatweaks.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.dp

val LocalCornerRadius = compositionLocalOf { 24.dp }
val LocalFloatingNavBar = compositionLocalOf { false }
val LocalScrollAnimation = compositionLocalOf { true }
val LocalEdgeSwipeBack = compositionLocalOf { true }
data class GlassBlurSettings(
    val enabled: Boolean = false,
    val radiusDp: Float = ThemeController.DEFAULT_GLASS_BLUR_RADIUS,
    val surfaceAlpha: Float = ThemeController.DEFAULT_GLASS_BLUR_ALPHA
)

val LocalPageTransition = compositionLocalOf { PageTransition.CrossAxis }
val LocalGlassBlurSettings = compositionLocalOf { GlassBlurSettings() }

val LuminaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

fun createLuminaShapes(baseRadius: Int): Shapes {
    val r = baseRadius.toFloat().coerceIn(0f, 32f)
    val ratio = r / 24f
    return Shapes(
        extraSmall = RoundedCornerShape((8f * ratio).dp),
        small = RoundedCornerShape((12f * ratio).dp),
        medium = RoundedCornerShape(r.dp),
        large = RoundedCornerShape((28f * ratio).dp),
        extraLarge = RoundedCornerShape((32f * ratio).dp)
    )
}

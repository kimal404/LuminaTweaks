/*
 * Copyright (C) 2025 Zexshia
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

package com.luminatweaks.ui.theme

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import kotlin.math.roundToInt

enum class ColorMode(val value: Int) {
    SYSTEM(3), LIGHT(4), DARK(5), DARKAMOLED(6);

    companion object {
        fun fromValue(value: Int) = entries.find { it.value == value } ?: SYSTEM
    }

    fun getDarkThemeValue(systemDarkTheme: Boolean) = when (this) {
        SYSTEM -> systemDarkTheme
        LIGHT -> false
        DARK -> true
        DARKAMOLED -> true
    }
}

enum class ColorStyle(val persistedName: String) {
    TonalSpot("tonal_spot"),
    Vibrant("vibrant"),
    Expressive("expressive"),
    Spritz("spritz"),
    Rainbow("rainbow"),
    FruitSalad("fruit_salad"),
    Content("content"),
    Monochrome("monochrome");

    companion object {
        val Default = TonalSpot

        fun fromPersisted(value: String?): ColorStyle =
            entries.firstOrNull { it.persistedName == value } ?: Default
    }
}

enum class PageTransition(val persistedName: String, val default: Boolean = false) {
    CrossAxis("cross_axis", true),
    Horizontal("horizontal"),
    Vertical("vertical");

    companion object {
        fun fromPersisted(value: String?): PageTransition =
            entries.firstOrNull { it.persistedName == value } ?: CrossAxis
    }
}

enum class AccentIntensity(val label: String) {
    Neutral("Dibungkam"),
    Balanced("Seimbang"),
    Bright("Cerah"),
    Vibrant("Bersemangat");

    val saturationFactor: Float
        get() = when (this) {
            Neutral -> 0.78f
            Balanced -> 1.12f
            Bright -> 1.30f
            Vibrant -> 1.48f
        }

    val minAccentSaturation: Float
        get() = when (this) {
            Neutral -> 0.42f
            Balanced -> 0.68f
            Bright -> 0.80f
            Vibrant -> 0.90f
        }

    val lightnessShift: Float
        get() = when (this) {
            Neutral -> 0.02f
            Balanced -> 0.0f
            Bright -> 0.03f
            Vibrant -> 0.015f
        }

    companion object {
        fun fromValue(value: Int): AccentIntensity = entries.getOrElse(value) { Balanced }
    }
}

data class HapticSettings(
    val enabled: Boolean = true,
    val intensity: Float = ThemeController.DEFAULT_HAPTIC_INTENSITY
)

val LocalHapticConfig = staticCompositionLocalOf { HapticSettings() }

enum class LuminaHapticPulse(val baseDurationMs: Long, val baseAmplitude: Int) {
    Tick(16L, 120),
    Click(24L, 200),
    Heavy(40L, 255)
}

object LuminaHapticEngine {
    fun perform(
        context: Context,
        settings: HapticSettings,
        pulse: LuminaHapticPulse = LuminaHapticPulse.Click
    ) {
        if (!settings.enabled) return
        val clampedIntensity = settings.intensity.coerceIn(
            ThemeController.MIN_HAPTIC_INTENSITY,
            ThemeController.MAX_HAPTIC_INTENSITY
        )
        val scaledAmplitude = (pulse.baseAmplitude * (0.6f + 0.4f * clampedIntensity))
            .roundToInt()
            .coerceIn(1, 255)

        runCatching {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator == null || !vibrator.hasVibrator()) return

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val primitive = when (pulse) {
                    LuminaHapticPulse.Tick -> VibrationEffect.Composition.PRIMITIVE_TICK
                    LuminaHapticPulse.Click -> VibrationEffect.Composition.PRIMITIVE_CLICK
                    LuminaHapticPulse.Heavy -> VibrationEffect.Composition.PRIMITIVE_THUD
                }
                val supported = runCatching {
                    vibrator.areAllPrimitivesSupported(primitive)
                }.getOrDefault(false)
                if (supported) {
                    val scale = (0.45f + 0.55f * clampedIntensity).coerceIn(0.05f, 1f)
                    vibrator.vibrate(
                        VibrationEffect.startComposition()
                            .addPrimitive(primitive, scale)
                            .compose()
                    )
                    return
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = if (vibrator.hasAmplitudeControl()) {
                    VibrationEffect.createOneShot(pulse.baseDurationMs, scaledAmplitude)
                } else {
                    VibrationEffect.createOneShot(pulse.baseDurationMs, VibrationEffect.DEFAULT_AMPLITUDE)
                }
                vibrator.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(pulse.baseDurationMs)
            }
        }
    }
}

class LuminaHapticFeedback(
    private val context: Context,
    private val systemHaptic: HapticFeedback,
    private val settings: HapticSettings
) : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
        if (!settings.enabled) return
        if (settings.intensity >= 0.6f) {
            val systemType = when (hapticFeedbackType) {
                HapticFeedbackType.LongPress -> HapticFeedbackType.LongPress
                else -> HapticFeedbackType.VirtualKey
            }
            systemHaptic.performHapticFeedback(systemType)
            return
        }
        val pulse = when (hapticFeedbackType) {
            HapticFeedbackType.LongPress -> LuminaHapticPulse.Heavy
            HapticFeedbackType.ToggleOn,
            HapticFeedbackType.ToggleOff,
            HapticFeedbackType.SegmentTick -> LuminaHapticPulse.Tick
            else -> LuminaHapticPulse.Tick
        }
        LuminaHapticEngine.perform(context, settings, pulse)
    }
}

data class AppThemeSettings(
    val colorMode: ColorMode,
    val keyColor: Int,
    val colorSpec: ColorEngine,
    val accentIntensity: AccentIntensity,
    val cornerRadius: Int = ThemeController.DEFAULT_CORNER_RADIUS,
    val floatingNavBar: Boolean = false,
    val colorStyle: ColorStyle = ColorStyle.Default,
    val scrollAnimation: Boolean = true,
    val edgeSwipeBack: Boolean = true,
    val pageTransition: PageTransition = PageTransition.CrossAxis,
    val hapticEnabled: Boolean = true,
    val hapticIntensity: Float = ThemeController.DEFAULT_HAPTIC_INTENSITY,
    val glassBlurEnabled: Boolean = false,
    val glassBlurRadius: Float = ThemeController.DEFAULT_GLASS_BLUR_RADIUS,
    val glassBlurAlpha: Float = ThemeController.DEFAULT_GLASS_BLUR_ALPHA
)

object ThemeController {
    const val DEFAULT_CORNER_RADIUS = 18
    const val MIN_CORNER_RADIUS = 0
    const val MAX_CORNER_RADIUS = 32

    const val DEFAULT_HAPTIC_INTENSITY = 0.7f
    const val MIN_HAPTIC_INTENSITY = 0.1f
    const val MAX_HAPTIC_INTENSITY = 1.0f

    const val DEFAULT_GLASS_BLUR_RADIUS = 24f
    const val MIN_GLASS_BLUR_RADIUS = 12f
    const val MAX_GLASS_BLUR_RADIUS = 36f

    const val DEFAULT_GLASS_BLUR_ALPHA = 0.55f
    const val MIN_GLASS_BLUR_ALPHA = 0.25f
    const val MAX_GLASS_BLUR_ALPHA = 0.85f

    fun getAppSettings(context: Context): AppThemeSettings {
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        val colorMode = ColorMode.fromValue(
            prefs.getInt("color_mode", ColorMode.SYSTEM.value)
        )
        val keyColor = prefs.getInt("key_color", 0)
        val colorSpec = ColorEngine.fromPersisted(prefs.getString("color_spec", null))
        val accentIntensity = AccentIntensity.fromValue(
            prefs.getString("pers_accent_intensity", null)?.toIntOrNull()
                ?: prefs.getInt("pers_accent_intensity", AccentIntensity.Balanced.ordinal)
        )
        val cornerRadius = prefs.getInt("ui_corner_radius", DEFAULT_CORNER_RADIUS)
            .coerceIn(MIN_CORNER_RADIUS, MAX_CORNER_RADIUS)
        val floatingNavBar = prefs.getBoolean("floating_nav_bar", false)
        val colorStyle = ColorStyle.fromPersisted(prefs.getString("color_style", null))
        val scrollAnimation = prefs.getBoolean("scroll_animation", true)
        val edgeSwipeBack = prefs.getBoolean("edge_swipe_back", true)
        val pageTransition = PageTransition.fromPersisted(prefs.getString("page_transition", null))
        val hapticEnabled = prefs.getBoolean("haptic_feedback_enabled", true)
        val hapticIntensity = prefs.getFloat("haptic_feedback_intensity", DEFAULT_HAPTIC_INTENSITY)
            .coerceIn(MIN_HAPTIC_INTENSITY, MAX_HAPTIC_INTENSITY)
        val glassBlurEnabled = prefs.getBoolean("glass_blur_enabled", false)
        val glassBlurRadius = prefs.getFloat("glass_blur_radius_dp", DEFAULT_GLASS_BLUR_RADIUS)
            .coerceIn(MIN_GLASS_BLUR_RADIUS, MAX_GLASS_BLUR_RADIUS)
        val glassBlurAlpha = prefs.getFloat("glass_blur_alpha", DEFAULT_GLASS_BLUR_ALPHA)
            .coerceIn(MIN_GLASS_BLUR_ALPHA, MAX_GLASS_BLUR_ALPHA)

        return AppThemeSettings(
            colorMode = colorMode,
            keyColor = keyColor,
            colorSpec = colorSpec,
            accentIntensity = accentIntensity,
            cornerRadius = cornerRadius,
            floatingNavBar = floatingNavBar,
            colorStyle = colorStyle,
            scrollAnimation = scrollAnimation,
            edgeSwipeBack = edgeSwipeBack,
            pageTransition = pageTransition,
            hapticEnabled = hapticEnabled,
            hapticIntensity = hapticIntensity,
            glassBlurEnabled = glassBlurEnabled,
            glassBlurRadius = glassBlurRadius,
            glassBlurAlpha = glassBlurAlpha
        )
    }

    fun saveTheme(
        context: Context,
        mode: ColorMode,
        key: Int,
        spec: ColorEngine,
        intensity: AccentIntensity,
        cornerRadius: Int? = null,
        floatingNavBar: Boolean? = null
    ) {
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        val editor = prefs.edit()
            .putInt("color_mode", mode.value)
            .putInt("key_color", key)
            .putString("color_spec", spec.persistedName)
            .putString("pers_accent_intensity", intensity.ordinal.toString())

        if (cornerRadius != null) {
            editor.putInt("ui_corner_radius", cornerRadius.coerceIn(MIN_CORNER_RADIUS, MAX_CORNER_RADIUS))
        }
        if (floatingNavBar != null) {
            editor.putBoolean("floating_nav_bar", floatingNavBar)
        }
        editor.apply()
    }

    fun saveHapticSettings(context: Context, enabled: Boolean, intensity: Float) {
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean("haptic_feedback_enabled", enabled)
            .putFloat("haptic_feedback_intensity", intensity.coerceIn(MIN_HAPTIC_INTENSITY, MAX_HAPTIC_INTENSITY))
            .apply()
    }

    fun saveCornerRadius(context: Context, radius: Int) {
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        prefs.edit()
            .putInt("ui_corner_radius", radius.coerceIn(MIN_CORNER_RADIUS, MAX_CORNER_RADIUS))
            .apply()
    }

    fun saveColorStyle(context: Context, style: ColorStyle) {
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        prefs.edit()
            .putString("color_style", style.persistedName)
            .apply()
    }

    fun saveScrollAnimation(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean("scroll_animation", enabled)
            .apply()
    }

    fun saveEdgeSwipeBack(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean("edge_swipe_back", enabled)
            .apply()
    }

    fun savePageTransition(context: Context, transition: PageTransition) {
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        prefs.edit()
            .putString("page_transition", transition.persistedName)
            .apply()
    }

    fun saveGlassBlurSettings(
        context: Context,
        enabled: Boolean,
        radiusDp: Float = DEFAULT_GLASS_BLUR_RADIUS,
        surfaceAlpha: Float = DEFAULT_GLASS_BLUR_ALPHA
    ) {
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean("glass_blur_enabled", enabled)
            .putFloat("glass_blur_radius_dp", radiusDp.coerceIn(MIN_GLASS_BLUR_RADIUS, MAX_GLASS_BLUR_RADIUS))
            .putFloat("glass_blur_alpha", surfaceAlpha.coerceIn(MIN_GLASS_BLUR_ALPHA, MAX_GLASS_BLUR_ALPHA))
            .apply()
    }

    fun saveFloatingNavBar(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean("floating_nav_bar", enabled)
            .apply()
    }
}

val keyColorOptions = listOf(
    Color(0xFFFF3B6B).toArgb(),
    Color(0xFFFF5252).toArgb(),
    Color(0xFFE040FB).toArgb(),
    Color(0xFF7C4DFF).toArgb(),
    Color(0xFF448AFF).toArgb(),
    Color(0xFF00B0FF).toArgb(),
    Color(0xFF00E5FF).toArgb(),
    Color(0xFF1DE9B6).toArgb(),
    Color(0xFF00E676).toArgb(),
    Color(0xFFC6FF00).toArgb(),
    Color(0xFFFFD740).toArgb(),
    Color(0xFFFF9100).toArgb(),
    Color(0xFFFF6E40).toArgb(),
    Color(0xFF536DFE).toArgb(),
    Color(0xFFFF80AB).toArgb()
)

fun ColorScheme.withAccentIntensity(
    intensity: AccentIntensity,
    isDark: Boolean = true,
    isAmoled: Boolean = false
): ColorScheme {
    val satFactor = intensity.saturationFactor
    val minSat = intensity.minAccentSaturation
    val lift = intensity.lightnessShift

    val accentMinL = if (isDark) 0.66f else 0.36f
    val accentMaxL = if (isDark) 0.78f else 0.50f
    val accentShift = if (isDark) lift else -lift * 0.4f

    val containerMinL = if (isDark) 0.27f else 0.85f
    val containerMaxL = if (isDark) 0.37f else 0.93f
    val containerShift = if (isDark) lift * 0.8f else lift * 0.2f
    val containerMinSat = (minSat * 0.78f).coerceIn(0.32f, 0.86f)

    return copy(
        primary = primary.withVividTone(satFactor, minSat, accentMinL, accentMaxL, accentShift),
        onPrimary = onPrimary.withVividTone(satFactor, 0.25f, if (isDark) 0.10f else 0.97f, if (isDark) 0.20f else 1f, 0f),
        primaryContainer = primaryContainer.withVividTone(satFactor, containerMinSat, containerMinL, containerMaxL, containerShift),
        onPrimaryContainer = onPrimaryContainer.withVividTone(satFactor, 0.45f, if (isDark) 0.91f else 0.10f, if (isDark) 0.97f else 0.20f, 0f),
        secondary = secondary.withVividTone(satFactor * 0.96f, minSat * 0.88f, accentMinL - 0.02f, accentMaxL - 0.01f, accentShift * 0.85f),
        onSecondary = onSecondary.withVividTone(satFactor * 0.96f, 0.25f, if (isDark) 0.10f else 0.97f, if (isDark) 0.20f else 1f, 0f),
        secondaryContainer = secondaryContainer.withVividTone(satFactor * 0.96f, containerMinSat * 0.92f, containerMinL - 0.01f, containerMaxL - 0.01f, containerShift * 0.85f),
        onSecondaryContainer = onSecondaryContainer.withVividTone(satFactor * 0.96f, 0.45f, if (isDark) 0.91f else 0.10f, if (isDark) 0.97f else 0.20f, 0f),
        tertiary = tertiary.withVividTone(satFactor * 1.04f, minSat, accentMinL, accentMaxL + 0.01f, accentShift),
        onTertiary = onTertiary.withVividTone(satFactor * 1.04f, 0.25f, if (isDark) 0.10f else 0.97f, if (isDark) 0.20f else 1f, 0f),
        tertiaryContainer = tertiaryContainer.withVividTone(satFactor * 1.04f, containerMinSat, containerMinL, containerMaxL, containerShift),
        onTertiaryContainer = onTertiaryContainer.withVividTone(satFactor * 1.04f, 0.45f, if (isDark) 0.91f else 0.10f, if (isDark) 0.97f else 0.20f, 0f)
    )
}

internal fun Color.asTintedNeutral(targetLightness: Float, targetSaturation: Float): Color {
    val hsl = FloatArray(3)
    colorToHSL(this, hsl)
    val effectiveSat = if (hsl[1] < 0.05f) 0f else targetSaturation.coerceIn(0f, 0.34f)
    return hslToColor(
        floatArrayOf(hsl[0], effectiveSat, targetLightness.coerceIn(0f, 1f)),
        this.alpha
    )
}

private fun Color.withVividTone(
    satFactor: Float,
    minSaturation: Float,
    minLightness: Float,
    maxLightness: Float,
    lightnessShift: Float
): Color {
    val hsl = FloatArray(3)
    colorToHSL(this, hsl)
    if (hsl[1] >= 0.04f) {
        hsl[1] = (hsl[1] * satFactor).coerceIn(minSaturation, 0.98f)
    }
    hsl[2] = (hsl[2] + lightnessShift).coerceIn(minLightness, maxLightness)
    return hslToColor(hsl, this.alpha)
}

data class OverlayPalette(
    val background: Int,
    val onSurface: Int,
    val onSurfaceVariant: Int,
    val primary: Int,
    val tertiary: Int,
    val error: Int
)

private const val OVERLAY_FALLBACK_SEED = 0xFFFF3B6B.toInt()

fun ThemeController.overlayPalette(context: Context): OverlayPalette {
    val settings = getAppSettings(context)
    val systemNight = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES
    val dark = when (settings.colorMode) {
        ColorMode.LIGHT -> false
        ColorMode.DARK, ColorMode.DARKAMOLED -> true
        ColorMode.SYSTEM -> systemNight
    }
    val amoled = settings.colorMode == ColorMode.DARKAMOLED
    val seed = when {
        settings.keyColor != 0 -> settings.keyColor
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            runCatching { context.getColor(android.R.color.system_accent1_500) }
                .getOrDefault(OVERLAY_FALLBACK_SEED)
        else -> OVERLAY_FALLBACK_SEED
    }

    val primary = adjustOverlaySaturation(
        seed,
        settings.accentIntensity.saturationFactor,
        if (dark) 1f else 0.92f
    )
    val tertiary = shiftOverlayHue(primary, 52f)
    val background = if (amoled) {
        AndroidColor.BLACK
    } else {
        blendOverlayColor(
            if (dark) 0xFF18151E.toInt() else 0xFFF8F9FB.toInt(),
            seed,
            if (dark) 0.11f else 0.06f
        )
    }
    val onSurface = if (dark) 0xFFF4F6FA.toInt() else 0xFF11161B.toInt()
    val onSurfaceVariant = blendOverlayColor(onSurface, background, if (dark) 0.36f else 0.46f)
    val error = if (dark) 0xFFFFB4AB.toInt() else 0xFFB3261E.toInt()

    return OverlayPalette(
        background = background,
        onSurface = onSurface,
        onSurfaceVariant = onSurfaceVariant,
        primary = primary,
        tertiary = tertiary,
        error = error
    )
}

private fun adjustOverlaySaturation(color: Int, factor: Float, brightness: Float): Int {
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(color, hsv)
    hsv[1] = (hsv[1] * factor).coerceIn(0f, 1f)
    hsv[2] = (hsv[2] * brightness).coerceIn(0.18f, 1f)
    return AndroidColor.HSVToColor(hsv)
}

private fun shiftOverlayHue(color: Int, degrees: Float): Int {
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(color, hsv)
    hsv[0] = (hsv[0] + degrees) % 360f
    return AndroidColor.HSVToColor(hsv)
}

private fun blendOverlayColor(base: Int, tint: Int, amount: Float): Int {
    val t = amount.coerceIn(0f, 1f)
    fun channel(b: Int, c: Int) = (b + (c - b) * t).toInt().coerceIn(0, 255)
    return AndroidColor.argb(
        255,
        channel(AndroidColor.red(base), AndroidColor.red(tint)),
        channel(AndroidColor.green(base), AndroidColor.green(tint)),
        channel(AndroidColor.blue(base), AndroidColor.blue(tint))
    )
}

private fun colorToHSL(color: Color, out: FloatArray) {
    val r = color.red
    val g = color.green
    val b = color.blue
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val l = (max + min) / 2f
    out[2] = l
    if (max == min) {
        out[0] = 0f
        out[1] = 0f
        return
    }
    val d = max - min
    out[1] = if (l > 0.5f) d / (2f - max - min) else d / (max + min)
    out[0] = when (max) {
        r -> ((g - b) / d + if (g < b) 6f else 0f) / 6f
        g -> ((b - r) / d + 2f) / 6f
        else -> ((r - g) / d + 4f) / 6f
    }
}

private fun hslToColor(hsl: FloatArray, alpha: Float): Color {
    val (h, s, l) = hsl
    if (s == 0f) return Color(l, l, l, alpha)
    val q = if (l < 0.5f) l * (1f + s) else l + s - l * s
    val p = 2f * l - q
    fun channel(t: Float): Float {
        var tt = t
        if (tt < 0f) tt += 1f
        if (tt > 1f) tt -= 1f
        return when {
            tt < 1f / 6f -> p + (q - p) * 6f * tt
            tt < 1f / 2f -> q
            tt < 2f / 3f -> p + (q - p) * (2f / 3f - tt) * 6f
            else -> p
        }
    }
    return Color(channel(h + 1f / 3f), channel(h), channel(h - 1f / 3f), alpha)
}

@Composable
fun animateColorSchemeAsState(
    targetColorScheme: ColorScheme,
    animationSpec: androidx.compose.animation.core.AnimationSpec<Float> = tween(400)
): ColorScheme {
    var from by remember { mutableStateOf(targetColorScheme) }
    var to by remember { mutableStateOf(targetColorScheme) }
    val progress = remember { Animatable(1f) }

    val key = targetColorScheme.roleColors()

    LaunchedEffect(key) {
        if (key == to.roleColors()) return@LaunchedEffect
        from = to
        to = targetColorScheme
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec)
    }

    return if (progress.value >= 1f) {
        to
    } else {
        lerpScheme(from, to, progress.value)
    }
}

private fun ColorScheme.roleColors(): List<Color> = listOf(
    primary, onPrimary, primaryContainer, onPrimaryContainer, inversePrimary,
    secondary, onSecondary, secondaryContainer, onSecondaryContainer,
    tertiary, onTertiary, tertiaryContainer, onTertiaryContainer,
    background, onBackground, surface, onSurface, surfaceVariant, onSurfaceVariant,
    surfaceTint, inverseSurface, inverseOnSurface,
    error, onError, errorContainer, onErrorContainer,
    outline, outlineVariant, scrim,
    surfaceBright, surfaceDim,
    surfaceContainer, surfaceContainerHigh, surfaceContainerHighest,
    surfaceContainerLow, surfaceContainerLowest
)

private fun lerpScheme(from: ColorScheme, to: ColorScheme, t: Float): ColorScheme = ColorScheme(
    primary = lerpColor(from.primary, to.primary, t),
    onPrimary = lerpColor(from.onPrimary, to.onPrimary, t),
    primaryContainer = lerpColor(from.primaryContainer, to.primaryContainer, t),
    onPrimaryContainer = lerpColor(from.onPrimaryContainer, to.onPrimaryContainer, t),
    inversePrimary = lerpColor(from.inversePrimary, to.inversePrimary, t),
    secondary = lerpColor(from.secondary, to.secondary, t),
    onSecondary = lerpColor(from.onSecondary, to.onSecondary, t),
    secondaryContainer = lerpColor(from.secondaryContainer, to.secondaryContainer, t),
    onSecondaryContainer = lerpColor(from.onSecondaryContainer, to.onSecondaryContainer, t),
    tertiary = lerpColor(from.tertiary, to.tertiary, t),
    onTertiary = lerpColor(from.onTertiary, to.onTertiary, t),
    tertiaryContainer = lerpColor(from.tertiaryContainer, to.tertiaryContainer, t),
    onTertiaryContainer = lerpColor(from.onTertiaryContainer, to.onTertiaryContainer, t),
    background = lerpColor(from.background, to.background, t),
    onBackground = lerpColor(from.onBackground, to.onBackground, t),
    surface = lerpColor(from.surface, to.surface, t),
    onSurface = lerpColor(from.onSurface, to.onSurface, t),
    surfaceVariant = lerpColor(from.surfaceVariant, to.surfaceVariant, t),
    onSurfaceVariant = lerpColor(from.onSurfaceVariant, to.onSurfaceVariant, t),
    surfaceTint = lerpColor(from.surfaceTint, to.surfaceTint, t),
    inverseSurface = lerpColor(from.inverseSurface, to.inverseSurface, t),
    inverseOnSurface = lerpColor(from.inverseOnSurface, to.inverseOnSurface, t),
    error = lerpColor(from.error, to.error, t),
    onError = lerpColor(from.onError, to.onError, t),
    errorContainer = lerpColor(from.errorContainer, to.errorContainer, t),
    onErrorContainer = lerpColor(from.onErrorContainer, to.onErrorContainer, t),
    outline = lerpColor(from.outline, to.outline, t),
    outlineVariant = lerpColor(from.outlineVariant, to.outlineVariant, t),
    scrim = lerpColor(from.scrim, to.scrim, t),
    surfaceBright = lerpColor(from.surfaceBright, to.surfaceBright, t),
    surfaceDim = lerpColor(from.surfaceDim, to.surfaceDim, t),
    surfaceContainer = lerpColor(from.surfaceContainer, to.surfaceContainer, t),
    surfaceContainerHigh = lerpColor(from.surfaceContainerHigh, to.surfaceContainerHigh, t),
    surfaceContainerHighest = lerpColor(from.surfaceContainerHighest, to.surfaceContainerHighest, t),
    surfaceContainerLow = lerpColor(from.surfaceContainerLow, to.surfaceContainerLow, t),
    surfaceContainerLowest = lerpColor(from.surfaceContainerLowest, to.surfaceContainerLowest, t)
)

private fun lerpColor(from: Color, to: Color, t: Float): Color = Color(
    red = from.red + (to.red - from.red) * t,
    green = from.green + (to.green - from.green) * t,
    blue = from.blue + (to.blue - from.blue) * t,
    alpha = from.alpha + (to.alpha - from.alpha) * t
)

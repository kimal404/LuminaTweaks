@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.luminatweaks.gamedeck

import androidx.compose.ui.res.stringResource
import com.luminatweaks.R
import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.luminatweaks.ui.component.pressScale
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class ColorFilterPreset(
    val key: String,
    val red: Int,
    val green: Int,
    val blue: Int,
    val saturation: Int
) {
    DEFAULT("default", 1000, 1000, 1000, 1000),
    CUSTOM("custom", 1000, 1000, 1000, 1000);

    @Composable
    fun localizedLabel(): String = stringResource(
        when (this) {
            DEFAULT -> R.string.deck_cf_preset_default
            CUSTOM -> R.string.deck_cf_preset_custom
        }
    )

    companion object {
        fun fromKey(raw: String?): ColorFilterPreset =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: CUSTOM
    }
}

@Immutable
data class ColorFilterConfig(
    val enabled: Boolean = false,
    val preset: ColorFilterPreset = ColorFilterPreset.DEFAULT,
    val red: Int = DEFAULT_CHANNEL_VALUE,
    val green: Int = DEFAULT_CHANNEL_VALUE,
    val blue: Int = DEFAULT_CHANNEL_VALUE,
    val saturation: Int = DEFAULT_CHANNEL_VALUE,
    val autoRestoreOnExit: Boolean = false,
    val transitionDelayMs: Int = DEFAULT_TRANSITION_DELAY_MS
) {
    val isIdentity: Boolean
        get() = saturation == DEFAULT_CHANNEL_VALUE

    fun sanitized(): ColorFilterConfig {
        val safeSat = saturation.coerceIn(MIN_CHANNEL_VALUE, MAX_CHANNEL_VALUE)
        val active = enabled && safeSat != DEFAULT_CHANNEL_VALUE
        return copy(
            enabled = active,
            preset = if (active) ColorFilterPreset.CUSTOM else ColorFilterPreset.DEFAULT,
            red = DEFAULT_CHANNEL_VALUE,
            green = DEFAULT_CHANNEL_VALUE,
            blue = DEFAULT_CHANNEL_VALUE,
            saturation = if (active) safeSat else DEFAULT_CHANNEL_VALUE,
            transitionDelayMs = DEFAULT_TRANSITION_DELAY_MS
        )
    }

    companion object {
        const val MIN_CHANNEL_VALUE = 0
        const val DEFAULT_CHANNEL_VALUE = 1000
        const val MAX_CHANNEL_VALUE = 2000
        const val DEFAULT_TRANSITION_DELAY_MS = 150
    }
}

internal data class ColorFilterValues(
    val red: Int,
    val green: Int,
    val blue: Int,
    val saturation: Int
)

object ColorFilterPrefs {
    private const val PREF_NAME = "lumina_color_filter_prefs"

    fun load(context: Context): ColorFilterConfig {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val d = ColorFilterConfig.DEFAULT_CHANNEL_VALUE
        val sat = sp.getInt("saturation_v2", d)
        val enabled = sp.getBoolean("enabled", false)
        return ColorFilterConfig(
            enabled = enabled,
            preset = if (enabled && sat != d) ColorFilterPreset.CUSTOM else ColorFilterPreset.DEFAULT,
            red = d,
            green = d,
            blue = d,
            saturation = sat,
            autoRestoreOnExit = sp.getBoolean("auto_restore_on_exit", false),
            transitionDelayMs = ColorFilterConfig.DEFAULT_TRANSITION_DELAY_MS
        ).sanitized()
    }

    fun save(context: Context, config: ColorFilterConfig) {
        val safe = config.sanitized()
        val d = ColorFilterConfig.DEFAULT_CHANNEL_VALUE
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean("enabled", safe.enabled)
            .putString("preset", safe.preset.key)
            .putInt("red", d)
            .putInt("green", d)
            .putInt("blue", d)
            .putInt("saturation_v2", safe.saturation)
            .putBoolean("auto_restore_on_exit", safe.autoRestoreOnExit)
            .putInt("transition_delay_ms", ColorFilterConfig.DEFAULT_TRANSITION_DELAY_MS)
            .apply()
    }

    internal fun hasSnapshot(context: Context): Boolean =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getBoolean("sf_active", false)

    internal fun setActive(context: Context, active: Boolean) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean("sf_active", active)
            .apply()
    }

    internal fun loadLastApplied(context: Context): ColorFilterValues {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val d = ColorFilterConfig.DEFAULT_CHANNEL_VALUE
        val min = ColorFilterConfig.MIN_CHANNEL_VALUE
        val max = ColorFilterConfig.MAX_CHANNEL_VALUE
        return ColorFilterValues(
            red = sp.getInt("last_red", d).coerceIn(min, max),
            green = sp.getInt("last_green", d).coerceIn(min, max),
            blue = sp.getInt("last_blue", d).coerceIn(min, max),
            saturation = sp.getInt("last_sat_v2", d).coerceIn(min, max)
        )
    }

    internal fun saveLastApplied(context: Context, values: ColorFilterValues) {
        val min = ColorFilterConfig.MIN_CHANNEL_VALUE
        val max = ColorFilterConfig.MAX_CHANNEL_VALUE
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putInt("last_red", values.red.coerceIn(min, max))
            .putInt("last_green", values.green.coerceIn(min, max))
            .putInt("last_blue", values.blue.coerceIn(min, max))
            .putInt("last_sat_v2", values.saturation.coerceIn(min, max))
            .apply()
    }
}

object ColorFilterRoot {
    private const val SF_TRANSACTION_COLOR_MATRIX = 1015
    private const val RAMP_STEPS = 8
    private const val STEP_SLEEP_SEC = "0.045"
    private val workerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val execMutex = Mutex()

    @Volatile
    private var activeJob: Job? = null

    @Volatile
    private var activeProcess: Process? = null

    fun cancelPending() {
        activeJob?.cancel()
        activeJob = null
        activeProcess?.destroyForcibly()
        activeProcess = null
    }

    fun applySmooth(
        context: Context,
        config: ColorFilterConfig,
        pauseBeforeMs: Long = 0L,
        onError: ((String) -> Unit)? = null
    ) {
        val appCtx = context.applicationContext
        val safe = config.sanitized()
        if (!safe.enabled || safe.isIdentity) {
            restoreSmooth(
                context = appCtx,
                pauseMs = pauseBeforeMs.coerceAtLeast(ColorFilterConfig.DEFAULT_TRANSITION_DELAY_MS.toLong()),
                clearOnlyIfSaved = false,
                onError = onError
            )
            return
        }
        val d = ColorFilterConfig.DEFAULT_CHANNEL_VALUE
        val target = ColorFilterValues(d, d, d, safe.saturation)
        cancelPending()
        activeJob = workerScope.launch {
            execMutex.withLock {
                val from = ColorFilterPrefs.loadLastApplied(appCtx)
                val sb = StringBuilder()
                appendPause(sb, pauseBeforeMs)
                appendMatrixRamp(sb, from, target, clearAtEnd = false)
                val (ok, output) = runShellCancelable(sb.toString())
                if (ok) {
                    ColorFilterPrefs.saveLastApplied(appCtx, target)
                    ColorFilterPrefs.setActive(appCtx, true)
                } else if (output.isNotBlank()) {
                    onError?.invoke(output)
                }
            }
        }
    }

    fun restoreSmooth(
        context: Context,
        pauseMs: Long = ColorFilterConfig.DEFAULT_TRANSITION_DELAY_MS.toLong(),
        clearOnlyIfSaved: Boolean = true,
        onError: ((String) -> Unit)? = null
    ) {
        val appCtx = context.applicationContext
        if (clearOnlyIfSaved && !ColorFilterPrefs.hasSnapshot(appCtx)) return
        val d = ColorFilterConfig.DEFAULT_CHANNEL_VALUE
        val identity = ColorFilterValues(d, d, d, d)
        cancelPending()
        activeJob = workerScope.launch {
            execMutex.withLock {
                val from = ColorFilterPrefs.loadLastApplied(appCtx)
                val sb = StringBuilder()
                appendPause(sb, pauseMs)
                appendMatrixRamp(sb, from, identity, clearAtEnd = true)
                val (ok, output) = runShellCancelable(sb.toString())
                if (ok) {
                    ColorFilterPrefs.saveLastApplied(appCtx, identity)
                    ColorFilterPrefs.setActive(appCtx, false)
                } else if (output.isNotBlank()) {
                    onError?.invoke(output)
                }
            }
        }
    }

    private fun appendPause(sb: StringBuilder, pauseMs: Long) {
        val clamped = pauseMs.coerceIn(0L, 2500L)
        if (clamped >= 20L) {
            val sec = String.format(Locale.US, "%.3f", clamped / 1000.0)
            sb.append("sleep $sec;\n")
        }
    }

    private fun appendMatrixRamp(
        sb: StringBuilder,
        from: ColorFilterValues,
        to: ColorFilterValues,
        clearAtEnd: Boolean
    ) {
        if (from == to) {
            if (clearAtEnd) {
                sb.append("service call SurfaceFlinger $SF_TRANSACTION_COLOR_MATRIX i32 0;\n")
            } else {
                sb.append(formatSurfaceFlingerCall(to)).append(";\n")
            }
            return
        }
        for (step in 1..RAMP_STEPS) {
            val t = step.toFloat() / RAMP_STEPS.toFloat()
            val cur = ColorFilterValues(
                red = lerpInt(from.red, to.red, t),
                green = lerpInt(from.green, to.green, t),
                blue = lerpInt(from.blue, to.blue, t),
                saturation = lerpInt(from.saturation, to.saturation, t)
            )
            if (clearAtEnd && step == RAMP_STEPS) {
                sb.append("service call SurfaceFlinger $SF_TRANSACTION_COLOR_MATRIX i32 0;\n")
            } else {
                sb.append(formatSurfaceFlingerCall(cur)).append(";\n")
            }
            if (step < RAMP_STEPS) {
                sb.append("sleep $STEP_SLEEP_SEC;\n")
            }
        }
    }

    private fun lerpInt(a: Int, b: Int, t: Float): Int =
        (a + (b - a) * t).roundToInt().coerceIn(
            ColorFilterConfig.MIN_CHANNEL_VALUE,
            ColorFilterConfig.MAX_CHANNEL_VALUE
        )

    private fun formatSurfaceFlingerCall(v: ColorFilterValues): String {
        val rg = (v.red / 1000f).coerceIn(0f, 2f)
        val gg = (v.green / 1000f).coerceIn(0f, 2f)
        val bg = (v.blue / 1000f).coerceIn(0f, 2f)
        val s = (v.saturation / 1000f).coerceIn(0f, 2f)
        val rw = (1f - s) * 0.2126f
        val gw = (1f - s) * 0.7152f
        val bw = (1f - s) * 0.0722f
        val m = floatArrayOf(
            rg * (rw + s), gg * rw, bg * rw, 0f,
            rg * gw, gg * (gw + s), bg * gw, 0f,
            rg * bw, gg * bw, bg * (bw + s), 0f,
            0f, 0f, 0f, 1f
        )
        val args = m.joinToString(" ") { f -> String.format(Locale.US, "f %.4f", f) }
        return "service call SurfaceFlinger $SF_TRANSACTION_COLOR_MATRIX i32 1 $args"
    }

    private fun runShellCancelable(script: String): Pair<Boolean, String> {
        return try {
            val proc = ProcessBuilder("su", "-c", script).redirectErrorStream(true).start()
            activeProcess = proc
            val finished = proc.waitFor(10L, TimeUnit.SECONDS)
            if (!finished) {
                proc.destroyForcibly()
                return false to "Timeout"
            }
            val output = proc.inputStream.bufferedReader().use { it.readText() }.trim()
            val hasBinderError = output.contains("Error", ignoreCase = true) ||
                output.contains("Exception", ignoreCase = true) ||
                output.contains("UNKNOWN_TRANSACTION", ignoreCase = true) ||
                output.contains("Permission denied", ignoreCase = true) ||
                output.contains("ffffffff", ignoreCase = true)
            (proc.exitValue() == 0 && !hasBinderError) to output
        } catch (_: InterruptedException) {
            activeProcess?.destroyForcibly()
            false to ""
        } catch (e: Exception) {
            false to (e.message ?: "Error")
        } finally {
            activeProcess = null
        }
    }
}

private val cfNoFontPadding = PlatformTextStyle(includeFontPadding = false)

private fun snapChannelValue(raw: Float): Int {
    val rounded = ((raw / 10f).roundToInt() * 10)
        .coerceIn(ColorFilterConfig.MIN_CHANNEL_VALUE, ColorFilterConfig.MAX_CHANNEL_VALUE)
    val def = ColorFilterConfig.DEFAULT_CHANNEL_VALUE
    return if (abs(rounded - def) <= 20) def else rounded
}

private fun formatChannelPercent(raw: Int): String = "${(raw / 10f).roundToInt()}%"

@Composable
internal fun DeckColorFilterPanel(
    config: ColorFilterConfig,
    cornerRadiusDp: Int,
    compact: Boolean,
    onChange: (ColorFilterConfig) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val pad = if (compact) 10.dp else 14.dp
    val gap = if (compact) 8.dp else 10.dp
    val outerCorner = cornerRadiusDp.coerceIn(12, 28).dp
    val innerCorner = (outerCorner * (4f / 26f)).coerceIn(2.dp, 6.dp)
    val latestConfig by rememberUpdatedState(config)
    val resetSrc = remember { MutableInteractionSource() }
    val defaultValue = ColorFilterConfig.DEFAULT_CHANNEL_VALUE

    var satDraft by remember {
        mutableFloatStateOf((if (config.enabled) config.saturation else defaultValue).toFloat())
    }

    LaunchedEffect(config.enabled, config.saturation) {
        satDraft = (if (config.enabled) config.saturation else defaultValue).toFloat()
    }

    val canReset = config.enabled || satDraft.roundToInt() != defaultValue
    val resetDesc = stringResource(R.string.deck_cf_reset_cd)

    val commitSaturation: (Int) -> Unit = { sat ->
        val safeSat = sat.coerceIn(
            ColorFilterConfig.MIN_CHANNEL_VALUE,
            ColorFilterConfig.MAX_CHANNEL_VALUE
        )
        val active = safeSat != defaultValue
        onChange(
            latestConfig.copy(
                enabled = active,
                preset = if (active) ColorFilterPreset.CUSTOM else ColorFilterPreset.DEFAULT,
                red = defaultValue,
                green = defaultValue,
                blue = defaultValue,
                saturation = safeSat,
                transitionDelayMs = ColorFilterConfig.DEFAULT_TRANSITION_DELAY_MS
            )
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(pad),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        DeckSubpageHeader(
            title = stringResource(R.string.deck_cf_title),
            onBack = onBack,
            trailing = {
                Row(
                    modifier = Modifier
                        .height(30.dp)
                        .graphicsLayer { alpha = if (canReset) 1f else 0.45f }
                        .then(pressScale(resetSrc, 0.94f, canReset))
                        .clip(CircleShape)
                        .background(scheme.surfaceContainerHigh)
                        .semantics {
                            role = Role.Button
                            contentDescription = resetDesc
                        }
                        .clickable(
                            enabled = canReset,
                            interactionSource = resetSrc,
                            indication = null
                        ) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            satDraft = defaultValue.toFloat()
                            commitSaturation(defaultValue)
                        }
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = stringResource(R.string.action_reset),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            platformStyle = cfNoFontPadding
                        ),
                        color = scheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .deckFadingScroll(),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = deckGroupedShape(0, 2, outerCorner, innerCorner),
                color = scheme.surfaceContainer
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = if (compact) 12.dp else 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SaturationCapsuleSlider(
                        label = stringResource(R.string.deck_cf_saturation),
                        value = satDraft,
                        height = if (compact) 44.dp else 48.dp,
                        onValueChange = { raw -> satDraft = snapChannelValue(raw).toFloat() },
                        onValueChangeFinished = {
                            val s = snapChannelValue(satDraft)
                            satDraft = s.toFloat()
                            commitSaturation(s)
                        }
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "0%",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum",
                                platformStyle = cfNoFontPadding
                            ),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Text(
                            text = "100%",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum",
                                platformStyle = cfNoFontPadding
                            ),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Text(
                            text = "200%",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum",
                                platformStyle = cfNoFontPadding
                            ),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }

            ColorFilterToggleRow(
                icon = Icons.Rounded.RestartAlt,
                title = stringResource(R.string.deck_cf_restore_title),
                subtitle = stringResource(R.string.deck_cf_restore_desc),
                checked = config.autoRestoreOnExit,
                shape = deckGroupedShape(1, 2, outerCorner, innerCorner),
                onCheckedChange = { next ->
                    onChange(
                        latestConfig.copy(
                            autoRestoreOnExit = next,
                            transitionDelayMs = ColorFilterConfig.DEFAULT_TRANSITION_DELAY_MS
                        )
                    )
                }
            )

            Spacer(Modifier.height(2.dp))
        }
    }
}

@Composable
private fun SaturationCapsuleSlider(
    label: String,
    value: Float,
    height: Dp,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val minVal = ColorFilterConfig.MIN_CHANNEL_VALUE.toFloat()
    val maxVal = ColorFilterConfig.MAX_CHANNEL_VALUE.toFloat()
    val span = (maxVal - minVal).coerceAtLeast(1f)
    val clamped = value.coerceIn(minVal, maxVal)
    val targetFraction = ((clamped - minVal) / span).coerceIn(0f, 1f)

    var pressed by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    var lastDetent by remember { mutableIntStateOf(snapChannelValue(clamped)) }
    val interacting = pressed || dragging

    val animFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = if (interacting) snap() else tween(180, easing = DeckMotion.EmphasizedDecelerate),
        label = "cfSatFrac"
    )
    val pressScaleVal by animateFloatAsState(
        targetValue = if (interacting) 0.985f else 1f,
        animationSpec = tween(120, easing = DeckMotion.Standard),
        label = "cfSatScale"
    )

    val latestChange by rememberUpdatedState(onValueChange)
    val latestFinish by rememberUpdatedState(onValueChangeFinished)

    fun mapX(x: Float, widthPx: Float): Float {
        val f = (x / widthPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
        return (minVal + f * span).coerceIn(minVal, maxVal)
    }

    fun maybeTick(raw: Float) {
        val snapped = snapChannelValue(raw)
        val hitCenter = snapped == ColorFilterConfig.DEFAULT_CHANNEL_VALUE && lastDetent != snapped
        val crossedStep = (snapped / 100) != (lastDetent / 100)
        if (hitCenter || crossedStep) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        lastDetent = snapped
    }

    val valueText = formatChannelPercent(clamped.roundToInt())
    val fillPath = remember { Path() }
    val trackBg = scheme.surfaceContainerHighest
    val fillColor = scheme.primary
    val onFillColor = scheme.onPrimary
    val semDesc = "$label $valueText"

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .graphicsLayer {
                scaleX = pressScaleVal
                scaleY = pressScaleVal
            }
            .semantics { contentDescription = semDesc }
            .clip(CircleShape)
            .background(trackBg)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = { offset ->
                        pressed = true
                        val next = mapX(offset.x, size.width.toFloat())
                        maybeTick(next)
                        latestChange(next)
                        val released = tryAwaitRelease()
                        pressed = false
                        if (released) {
                            latestFinish()
                        }
                    }
                )
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragging = true
                        val next = mapX(offset.x, size.width.toFloat())
                        maybeTick(next)
                        latestChange(next)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val next = mapX(change.position.x, size.width.toFloat())
                        maybeTick(next)
                        latestChange(next)
                    },
                    onDragEnd = {
                        dragging = false
                        latestFinish()
                    },
                    onDragCancel = {
                        dragging = false
                        latestFinish()
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val midX = size.width * 0.5f
            val tickH = size.height * 0.44f
            drawRect(
                color = scheme.onSurfaceVariant.copy(alpha = 0.28f),
                topLeft = Offset(midX - 0.75.dp.toPx(), (size.height - tickH) * 0.5f),
                size = Size(1.5.dp.toPx(), tickH)
            )
        }

        SaturationCapsuleRow(
            label = label,
            valueText = valueText,
            labelColor = scheme.onSurface,
            valueColor = scheme.onSurfaceVariant
        )

        Box(
            modifier = Modifier
                .matchParentSize()
                .drawWithContent {
                    val fillW = size.width * animFraction.coerceIn(0f, 1f)
                    if (fillW > 1f) {
                        val r = minOf(size.height / 2f, fillW / 2f)
                        fillPath.reset()
                        fillPath.addRoundRect(
                            RoundRect(
                                left = 0f,
                                top = 0f,
                                right = fillW,
                                bottom = size.height,
                                cornerRadius = CornerRadius(r, r)
                            )
                        )
                        clipPath(fillPath) {
                            this@drawWithContent.drawContent()
                        }
                    }
                }
                .background(fillColor)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val midX = size.width * 0.5f
                val tickH = size.height * 0.44f
                drawRect(
                    color = onFillColor.copy(alpha = 0.30f),
                    topLeft = Offset(midX - 0.75.dp.toPx(), (size.height - tickH) * 0.5f),
                    size = Size(1.5.dp.toPx(), tickH)
                )
            }
            SaturationCapsuleRow(
                label = label,
                valueText = valueText,
                labelColor = onFillColor,
                valueColor = onFillColor.copy(alpha = 0.90f)
            )
        }
    }
}

@Composable
private fun SaturationCapsuleRow(
    label: String,
    valueText: String,
    labelColor: Color,
    valueColor: Color
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.SemiBold,
                platformStyle = cfNoFontPadding
            ),
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
                platformStyle = cfNoFontPadding
            ),
            color = valueColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun ColorFilterToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    shape: Shape,
    onCheckedChange: (Boolean) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val haptic = LocalHapticFeedback.current
    val src = remember { MutableInteractionSource() }
    val badgeBg by animateColorAsState(
        targetValue = if (checked) scheme.surfaceContainerHighest else scheme.surfaceContainerHigh,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "cfToggleBadgeBg"
    )
    val badgeFg by animateColorAsState(
        targetValue = if (checked) scheme.onSurface else scheme.onSurfaceVariant,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "cfToggleBadgeFg"
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = scheme.surfaceContainer
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 58.dp)
                .semantics {
                    role = Role.Switch
                    toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
                    contentDescription = title
                }
                .clickable(
                    interactionSource = src,
                    indication = null,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCheckedChange(!checked)
                    }
                )
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = badgeFg,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        platformStyle = cfNoFontPadding
                    ),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(platformStyle = cfNoFontPadding),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = { next ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCheckedChange(next)
                },
                thumbContent = {
                    Icon(
                        imageVector = if (checked) Icons.Filled.Check else Icons.Filled.Close,
                        contentDescription = null,
                        tint = if (checked) scheme.primary else scheme.surfaceContainerHighest,
                        modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                }
            )
        }
    }
}

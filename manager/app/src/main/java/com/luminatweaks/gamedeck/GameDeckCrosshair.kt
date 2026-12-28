@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.luminatweaks.gamedeck

import androidx.compose.ui.res.stringResource
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.view.View
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.luminatweaks.R
import com.luminatweaks.ui.component.pressScale
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class CrosshairStyle(
    val key: String,
    val label: String,
    @DrawableRes val drawableRes: Int
) {
    STYLE_1("style_1", "Gaya 1", R.drawable.ic_deck_crosshair_1),
    STYLE_2("style_2", "Gaya 2", R.drawable.ic_deck_crosshair_2),
    STYLE_3("style_3", "Gaya 3", R.drawable.ic_deck_crosshair_3),
    STYLE_4("style_4", "Gaya 4", R.drawable.ic_deck_crosshair_4),
    STYLE_5("style_5", "Gaya 5", R.drawable.ic_deck_crosshair_5),
    STYLE_6("style_6", "Gaya 6", R.drawable.ic_deck_crosshair_6),
    STYLE_7("style_7", "Gaya 7", R.drawable.ic_deck_crosshair_7);

    @Composable
    fun localizedLabel(): String {
        val idx = ordinal + 1
        return stringResource(R.string.deck_ch_style_format, idx)
    }

    companion object {
        fun fromKey(raw: String?): CrosshairStyle =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: STYLE_1
    }
}

@Immutable
data class CrosshairConfig(
    val enabled: Boolean = false,
    val style: CrosshairStyle = CrosshairStyle.STYLE_1,
    val colorArgb: Int = 0xFFF5F7FA.toInt(),
    val customColors: List<Int> = emptyList(),
    val sizeDp: Int = 28,
    val thicknessDp: Float = 0.5f,
    val alpha: Float = 0.9f,
    val offsetXDp: Int = 0,
    val offsetYDp: Int = 0,
    val rotationDeg: Int = 0
)

object CrosshairPrefs {
    private const val PREF_NAME = "lumina_game_deck_crosshair"

    fun load(context: Context): CrosshairConfig {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val savedCustom = sp.getString("custom_colors", "")
            .orEmpty()
            .split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .distinct()
            .take(6)
        return CrosshairConfig(
            enabled = sp.getBoolean("enabled", false),
            style = CrosshairStyle.fromKey(sp.getString("style", CrosshairStyle.STYLE_1.key)),
            colorArgb = sp.getInt("color", 0xFFF5F7FA.toInt()),
            customColors = savedCustom,
            sizeDp = sp.getInt("size_dp", 28).coerceIn(12, 64),
            thicknessDp = sp.getFloat("thickness_dp", 0.5f).coerceIn(0f, 3f),
            alpha = sp.getFloat("alpha", 0.9f).coerceIn(0.25f, 1f),
            offsetXDp = sp.getInt("offset_x_dp", 0).coerceIn(-60, 60),
            offsetYDp = sp.getInt("offset_y_dp", 0).coerceIn(-60, 60),
            rotationDeg = sp.getInt("rotation_deg", 0).mod(360)
        )
    }

    fun save(context: Context, config: CrosshairConfig) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean("enabled", config.enabled)
            .putString("style", config.style.key)
            .putInt("color", config.colorArgb)
            .putString("custom_colors", config.customColors.distinct().take(6).joinToString(","))
            .putInt("size_dp", config.sizeDp.coerceIn(12, 64))
            .putFloat("thickness_dp", config.thicknessDp.coerceIn(0f, 3f))
            .putFloat("alpha", config.alpha.coerceIn(0.25f, 1f))
            .putInt("offset_x_dp", config.offsetXDp.coerceIn(-60, 60))
            .putInt("offset_y_dp", config.offsetYDp.coerceIn(-60, 60))
            .putInt("rotation_deg", config.rotationDeg.mod(360))
            .apply()
    }
}

private val CROSSHAIR_COLOR_PRESETS = listOf(
    0xFFF5F7FA.toInt(),
    0xFF4ADE80.toInt(),
    0xFFF87171.toInt(),
    0xFF38BDF8.toInt(),
    0xFFFBBF24.toInt(),
    0xFFE879F9.toInt()
)

private val WHEEL_HUE_COLORS = listOf(
    Color(0xFFFF0000),
    Color(0xFFFFFF00),
    Color(0xFF00FF00),
    Color(0xFF00FFFF),
    Color(0xFF0000FF),
    Color(0xFFFF00FF),
    Color(0xFFFF0000)
)

private val chNoFontPadding = PlatformTextStyle(includeFontPadding = false)

private fun renderCrosshairBitmap(
    context: Context,
    style: CrosshairStyle,
    colorArgb: Int,
    sizeDp: Int,
    thicknessDp: Float,
    density: Float
): Bitmap? {
    val drawable = ContextCompat.getDrawable(context, style.drawableRes)?.mutate() ?: return null
    val drawPx = (sizeDp * density).roundToInt().coerceAtLeast(8)
    val expandPx = thicknessDp.coerceIn(0f, 3f) * density
    val pad = ceil(expandPx).toInt() + 2
    val bmpSize = drawPx + pad * 2

    val solidColor = (0xFF shl 24) or (colorArgb and 0x00FFFFFF)
    drawable.alpha = 255
    drawable.colorFilter = PorterDuffColorFilter(solidColor, PorterDuff.Mode.SRC_IN)
    drawable.setBounds(pad, pad, pad + drawPx, pad + drawPx)

    val bmp = Bitmap.createBitmap(bmpSize, bmpSize, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    drawable.draw(canvas)

    if (expandPx > 0.1f) {
        val ringStep = (0.75f * density).coerceAtLeast(1f)
        val rings = ceil(expandPx / ringStep).toInt().coerceAtLeast(1)
        for (ring in 1..rings) {
            val r = expandPx * (ring.toFloat() / rings.toFloat())
            val samples = (2.0 * PI * r).roundToInt().coerceIn(8, 32)
            for (k in 0 until samples) {
                val angle = (2.0 * PI * k) / samples
                canvas.save()
                canvas.translate((cos(angle) * r).toFloat(), (sin(angle) * r).toFloat())
                drawable.draw(canvas)
                canvas.restore()
            }
        }
    }
    return bmp
}

internal class CrosshairOverlayView(context: Context) : View(context) {

    var config: CrosshairConfig = CrosshairConfig()
        set(value) {
            val prev = field
            if (prev != value) {
                val needRebuild = cachedBitmap == null ||
                    prev.enabled != value.enabled ||
                    prev.style != value.style ||
                    prev.colorArgb != value.colorArgb ||
                    prev.sizeDp != value.sizeDp ||
                    prev.thicknessDp != value.thicknessDp
                field = value
                if (needRebuild) rebuildBitmap()
                invalidate()
            }
        }

    private var cachedBitmap: Bitmap? = null
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    private fun rebuildBitmap() {
        cachedBitmap?.recycle()
        cachedBitmap = if (config.enabled) {
            renderCrosshairBitmap(
                context = context,
                style = config.style,
                colorArgb = config.colorArgb,
                sizeDp = config.sizeDp,
                thicknessDp = config.thicknessDp,
                density = resources.displayMetrics.density
            )
        } else {
            null
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        cachedBitmap?.recycle()
        cachedBitmap = null
    }

    override fun onDraw(canvas: AndroidCanvas) {
        val cfg = config
        if (!cfg.enabled) return
        if (cachedBitmap == null || cachedBitmap?.isRecycled == true) rebuildBitmap()
        val bmp = cachedBitmap ?: return
        val d = resources.displayMetrics.density
        val cx = width / 2f + cfg.offsetXDp * d
        val cy = height / 2f + cfg.offsetYDp * d

        bitmapPaint.alpha = (cfg.alpha.coerceIn(0.25f, 1f) * 255f).roundToInt()
        canvas.save()
        if (cfg.rotationDeg != 0) {
            canvas.rotate(cfg.rotationDeg.toFloat(), cx, cy)
        }
        canvas.drawBitmap(bmp, cx - bmp.width / 2f, cy - bmp.height / 2f, bitmapPaint)
        canvas.restore()
    }
}

@Composable
internal fun DeckCrosshairPanel(
    config: CrosshairConfig,
    cornerRadiusDp: Int,
    compact: Boolean,
    onChange: (CrosshairConfig) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val haptic = LocalHapticFeedback.current
    val pad = if (compact) 10.dp else 14.dp
    val gap = if (compact) 8.dp else 10.dp
    val outerCorner = cornerRadiusDp.coerceIn(12, 28).dp
    val innerCorner = (outerCorner * (4f / 26f)).coerceIn(2.dp, 6.dp)
    val styleRows = remember { CrosshairStyle.entries.chunked(4) }
    val resetSrc = remember { MutableInteractionSource() }
    val latestConfig by rememberUpdatedState(config)
    var sizeDraft by remember { mutableFloatStateOf(config.sizeDp.toFloat()) }
    var thicknessDraft by remember { mutableFloatStateOf(config.thicknessDp) }
    var alphaDraft by remember { mutableFloatStateOf(config.alpha) }
    var rotationDraft by remember { mutableFloatStateOf(config.rotationDeg.toFloat()) }

    LaunchedEffect(config.sizeDp) { sizeDraft = config.sizeDp.toFloat() }
    LaunchedEffect(config.thicknessDp) { thicknessDraft = config.thicknessDp }
    LaunchedEffect(config.alpha) { alphaDraft = config.alpha }
    LaunchedEffect(config.rotationDeg) { rotationDraft = config.rotationDeg.toFloat() }

    val previewConfig = remember(config, alphaDraft, rotationDraft) {
        config.copy(
            alpha = alphaDraft.coerceIn(0.25f, 1f),
            rotationDeg = rotationDraft.roundToInt().mod(360)
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(pad),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        DeckSubpageHeader(
            title = "Crosshair",
            onBack = onBack,
            trailing = {
                Row(
                    modifier = Modifier
                        .height(30.dp)
                        .then(pressScale(resetSrc, 0.94f))
                        .clip(CircleShape)
                        .background(scheme.surfaceContainerHigh)
                        .semantics { role = Role.Button }
                        .clickable(interactionSource = resetSrc, indication = null) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onChange(
                                CrosshairConfig(
                                    enabled = config.enabled,
                                    customColors = config.customColors
                                )
                            )
                        }
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = stringResource(R.string.deck_ch_reset_cd),
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = stringResource(R.string.action_reset),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            platformStyle = chNoFontPadding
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
            verticalArrangement = Arrangement.spacedBy(gap)
        ) {
            CrosshairPreviewCard(
                config = previewConfig,
                outerCorner = outerCorner,
                compact = compact,
                onToggleEnabled = { next -> onChange(latestConfig.copy(enabled = next)) }
            )

            CrosshairGroupHeader(
                icon = Icons.Rounded.Palette,
                title = stringResource(R.string.deck_ch_appearance)
            )

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = deckGroupedShape(0, 2, outerCorner, innerCorner),
                    color = scheme.surfaceContainer
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.deck_ch_shape),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                platformStyle = chNoFontPadding
                            ),
                            color = scheme.onSurface
                        )
                        styleRows.forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                rowItems.forEach { st ->
                                    val selected = config.style == st
                                    val src = remember { MutableInteractionSource() }
                                    val bg by animateColorAsState(
                                        targetValue = if (selected) scheme.primaryContainer else scheme.surfaceContainerHigh,
                                        animationSpec = motion.fastEffectsSpec<Color>(),
                                        label = "chStyleBg"
                                    )
                                    val fg by animateColorAsState(
                                        targetValue = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                                        animationSpec = motion.fastEffectsSpec<Color>(),
                                        label = "chStyleFg"
                                    )
                                    val tileCorner by animateDpAsState(
                                        targetValue = if (selected) 22.dp else 14.dp,
                                        animationSpec = motion.fastSpatialSpec<Dp>(),
                                        label = "chStyleCorner"
                                    )
                                    val styleDesc = st.localizedLabel()
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(46.dp)
                                            .then(pressScale(src, 0.94f))
                                            .clip(RoundedCornerShape(tileCorner))
                                            .background(bg)
                                            .semantics {
                                                role = Role.RadioButton
                                                contentDescription = styleDesc
                                            }
                                            .clickable(interactionSource = src, indication = null) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onChange(config.copy(style = st))
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Image(
                                            painter = painterResource(st.drawableRes),
                                            contentDescription = null,
                                            contentScale = ContentScale.Fit,
                                            colorFilter = ColorFilter.tint(fg),
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                                repeat(4 - rowItems.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                CrosshairColorCard(
                    colorArgb = config.colorArgb,
                    customColors = config.customColors,
                    shape = deckGroupedShape(1, 2, outerCorner, innerCorner),
                    onSelectColor = { argb -> onChange(config.copy(colorArgb = argb)) },
                    onAddCustomColor = { argb ->
                        val updated = (listOf(argb) + config.customColors.filterNot { it == argb })
                            .filterNot { it in CROSSHAIR_COLOR_PRESETS }
                            .take(6)
                        onChange(config.copy(colorArgb = argb, customColors = updated))
                    }
                )
            }

            CrosshairGroupHeader(
                icon = Icons.Rounded.Tune,
                title = stringResource(R.string.deck_ch_tuning)
            )

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = deckGroupedShape(0, 2, outerCorner, innerCorner),
                    color = scheme.surfaceContainer
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DeckContinuousSlider(
                            label = stringResource(R.string.deck_ch_size),
                            valueText = "${sizeDraft.roundToInt().coerceIn(12, 64)} dp",
                            value = sizeDraft,
                            valueRange = 12f..64f,
                            onValueChange = {
                                sizeDraft = it.roundToInt().coerceIn(12, 64).toFloat()
                            },
                            onValueChangeFinished = { raw ->
                                val next = raw.roundToInt().coerceIn(12, 64)
                                sizeDraft = next.toFloat()
                                if (next != latestConfig.sizeDp) {
                                    onChange(latestConfig.copy(sizeDp = next))
                                }
                            }
                        )
                        DeckContinuousSlider(
                            label = stringResource(R.string.deck_ch_thickness),
                            valueText = if (thicknessDraft <= 0.01f) {
                                stringResource(R.string.deck_ch_native)
                            } else {
                                String.format(Locale.US, "+%.2f dp", thicknessDraft)
                            },
                            value = thicknessDraft,
                            valueRange = 0f..3f,
                            onValueChange = {
                                thicknessDraft = ((it * 4f).roundToInt() / 4f).coerceIn(0f, 3f)
                            },
                            onValueChangeFinished = { raw ->
                                val stepped = ((raw * 4f).roundToInt() / 4f).coerceIn(0f, 3f)
                                thicknessDraft = stepped
                                if (stepped != latestConfig.thicknessDp) {
                                    onChange(latestConfig.copy(thicknessDp = stepped))
                                }
                            }
                        )
                        DeckContinuousSlider(
                            label = stringResource(R.string.deck_ch_opacity),
                            valueText = "${(alphaDraft * 100f).roundToInt()}%",
                            value = alphaDraft,
                            valueRange = 0.25f..1f,
                            onValueChange = {
                                alphaDraft = it.coerceIn(0.25f, 1f)
                            },
                            onValueChangeFinished = { raw ->
                                val next = raw.coerceIn(0.25f, 1f)
                                alphaDraft = next
                                if (next != latestConfig.alpha) {
                                    onChange(latestConfig.copy(alpha = next))
                                }
                            }
                        )
                        DeckContinuousSlider(
                            label = stringResource(R.string.deck_ch_rotation),
                            valueText = "${rotationDraft.roundToInt().mod(360)}°",
                            value = rotationDraft,
                            valueRange = 0f..360f,
                            onValueChange = {
                                rotationDraft = it.roundToInt().mod(360).toFloat()
                            },
                            onValueChangeFinished = { raw ->
                                val next = raw.roundToInt().mod(360)
                                rotationDraft = next.toFloat()
                                if (next != latestConfig.rotationDeg) {
                                    onChange(latestConfig.copy(rotationDeg = next))
                                }
                            }
                        )
                    }
                }

                CrosshairPositionCard(
                    offsetXDp = config.offsetXDp,
                    offsetYDp = config.offsetYDp,
                    shape = deckGroupedShape(1, 2, outerCorner, innerCorner),
                    onOffsetChange = { nx, ny ->
                        onChange(
                            config.copy(
                                offsetXDp = nx.coerceIn(-60, 60),
                                offsetYDp = ny.coerceIn(-60, 60)
                            )
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun CrosshairGroupHeader(
    icon: ImageVector,
    title: String
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 6.dp, top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = scheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
                platformStyle = chNoFontPadding
            ),
            color = scheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CrosshairColorCard(
    colorArgb: Int,
    customColors: List<Int>,
    shape: androidx.compose.ui.graphics.Shape,
    onSelectColor: (Int) -> Unit,
    onAddCustomColor: (Int) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val haptic = LocalHapticFeedback.current
    var showWheel by remember { mutableStateOf(false) }
    var wheelHue by remember { mutableFloatStateOf(0f) }
    var wheelSat by remember { mutableFloatStateOf(0.8f) }
    var wheelVal by remember { mutableFloatStateOf(1f) }
    val addSrc = remember { MutableInteractionSource() }

    val allSwatches = remember(customColors) {
        (customColors + CROSSHAIR_COLOR_PRESETS).distinct()
    }
    val hexLabel = remember(colorArgb) {
        String.format(Locale.US, "#%06X", colorArgb and 0x00FFFFFF)
    }
    val pickedArgb = AndroidColor.HSVToColor(floatArrayOf(wheelHue, wheelSat, wheelVal))
    val pickedHex = String.format(Locale.US, "#%06X", pickedArgb and 0x00FFFFFF)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = scheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.deck_ch_color),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        platformStyle = chNoFontPadding
                    ),
                    color = scheme.onSurface
                )
                Spacer(Modifier.weight(1f))
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(scheme.surfaceContainerHigh)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(Color(colorArgb))
                    )
                    Text(
                        text = hexLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                            platformStyle = chNoFontPadding
                        ),
                        color = scheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val addBg by animateColorAsState(
                    targetValue = if (showWheel) scheme.primaryContainer else scheme.surfaceContainerHigh,
                    animationSpec = motion.fastEffectsSpec<Color>(),
                    label = "addColorBg"
                )
                val addFg by animateColorAsState(
                    targetValue = if (showWheel) scheme.onPrimaryContainer else scheme.onSurface,
                    animationSpec = motion.fastEffectsSpec<Color>(),
                    label = "addColorFg"
                )
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .then(pressScale(addSrc, 0.90f))
                        .clip(CircleShape)
                        .background(addBg)
                        .semantics { role = Role.Button }
                        .clickable(interactionSource = addSrc, indication = null) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (!showWheel) {
                                val hsv = FloatArray(3)
                                AndroidColor.colorToHSV(colorArgb, hsv)
                                wheelHue = hsv[0]
                                wheelSat = if (hsv[1] < 0.05f) 0.75f else hsv[1]
                                wheelVal = hsv[2].coerceAtLeast(0.2f)
                            }
                            showWheel = !showWheel
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.deck_ch_add_color_cd),
                        tint = addFg,
                        modifier = Modifier.size(18.dp)
                    )
                }

                allSwatches.forEach { argb ->
                    val selected = colorArgb == argb
                    val src = remember { MutableInteractionSource() }
                    val swatchHex = remember(argb) {
                        String.format(Locale.US, "#%06X", argb and 0x00FFFFFF)
                    }
                    val ringColor by animateColorAsState(
                        targetValue = if (selected) scheme.primary else Color.Transparent,
                        animationSpec = motion.fastEffectsSpec<Color>(),
                        label = "swatchRing"
                    )
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .then(pressScale(src, 0.92f))
                            .clip(CircleShape)
                            .background(ringColor)
                            .semantics {
                                role = Role.RadioButton
                                contentDescription = swatchHex
                            }
                            .clickable(interactionSource = src, indication = null) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectColor(argb)
                            }
                            .padding(2.dp)
                            .clip(CircleShape)
                            .background(if (selected) scheme.surfaceContainer else Color.Transparent)
                            .padding(2.dp)
                            .clip(CircleShape)
                            .background(Color(argb))
                    )
                }
            }

            AnimatedVisibility(
                visible = showWheel,
                enter = expandVertically(tween(240, easing = DeckMotion.EmphasizedDecelerate)) +
                    fadeIn(tween(180, easing = DeckMotion.EmphasizedDecelerate)),
                exit = shrinkVertically(tween(180, easing = DeckMotion.EmphasizedAccelerate)) +
                    fadeOut(tween(130, easing = DeckMotion.EmphasizedAccelerate))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(scheme.surfaceContainerLow)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    HsvColorWheel(
                        hue = wheelHue,
                        saturation = wheelSat,
                        value = wheelVal,
                        onHueSatChange = { h, s ->
                            wheelHue = h
                            wheelSat = s
                        },
                        modifier = Modifier.size(144.dp)
                    )

                    DeckContinuousSlider(
                        label = stringResource(R.string.deck_ch_brightness),
                        valueText = "${(wheelVal * 100f).roundToInt()}%",
                        value = wheelVal,
                        valueRange = 0.05f..1f,
                        onValueChange = { wheelVal = it.coerceIn(0.05f, 1f) },
                        onValueChangeFinished = {}
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color(pickedArgb))
                        )
                        Text(
                            text = pickedHex,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                                platformStyle = chNoFontPadding
                            ),
                            color = scheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showWheel = false
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.action_cancel),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    platformStyle = chNoFontPadding
                                )
                            )
                        }
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onAddCustomColor(pickedArgb)
                                showWheel = false
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = scheme.primary,
                                contentColor = scheme.onPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.deck_ch_add),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    platformStyle = chNoFontPadding
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HsvColorWheel(
    hue: Float,
    saturation: Float,
    value: Float,
    onHueSatChange: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnChange by rememberUpdatedState(onHueSatChange)
    val selectedColor = Color(AndroidColor.HSVToColor(floatArrayOf(hue, saturation, value)))

    Canvas(
        modifier = modifier.pointerInput(Unit) {
            awaitEachGesture {
                fun update(pos: Offset) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val r = (minOf(size.width, size.height) / 2f - 4.dp.toPx()).coerceAtLeast(1f)
                    val dx = pos.x - cx
                    val dy = pos.y - cy
                    val sat = (hypot(dx, dy) / r).coerceIn(0f, 1f)
                    val h = ((atan2(dy, dx) * 180f / PI.toFloat()) + 360f) % 360f
                    latestOnChange(h, sat)
                }
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                update(down.position)
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) {
                        change.consume()
                        break
                    }
                    change.consume()
                    update(change.position)
                }
            }
        }
    ) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = (size.minDimension / 2f - 4.dp.toPx()).coerceAtLeast(1f)
        val center = Offset(cx, cy)

        drawCircle(
            brush = Brush.sweepGradient(WHEEL_HUE_COLORS, center),
            radius = r,
            center = center
        )
        drawCircle(
            brush = Brush.radialGradient(listOf(Color.White, Color.Transparent), center, r),
            radius = r,
            center = center
        )
        if (value < 0.999f) {
            drawCircle(
                color = Color.Black.copy(alpha = (1f - value).coerceIn(0f, 1f)),
                radius = r,
                center = center
            )
        }

        val rad = hue * PI.toFloat() / 180f
        val tx = cx + cos(rad) * saturation.coerceIn(0f, 1f) * r
        val ty = cy + sin(rad) * saturation.coerceIn(0f, 1f) * r
        val thumbR = 7.5.dp.toPx()
        drawCircle(Color.Black.copy(alpha = 0.45f), thumbR + 1.5.dp.toPx(), Offset(tx, ty))
        drawCircle(selectedColor, thumbR, Offset(tx, ty))
        drawCircle(Color.White, thumbR, Offset(tx, ty), style = Stroke(width = 2.dp.toPx()))
    }
}

@Composable
private fun CrosshairPositionCard(
    offsetXDp: Int,
    offsetYDp: Int,
    shape: androidx.compose.ui.graphics.Shape,
    onOffsetChange: (Int, Int) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val latestX by rememberUpdatedState(offsetXDp)
    val latestY by rememberUpdatedState(offsetYDp)
    val latestOnChange by rememberUpdatedState(onOffsetChange)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = scheme.surfaceContainer
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = stringResource(R.string.deck_ch_position),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        platformStyle = chNoFontPadding
                    ),
                    color = scheme.onSurface
                )
                Text(
                    text = "X $offsetXDp · Y $offsetYDp",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                        platformStyle = chNoFontPadding
                    ),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
            }

            NudgeButton(Icons.Rounded.KeyboardArrowLeft, stringResource(R.string.deck_ch_left)) {
                latestOnChange(latestX - 1, latestY)
            }
            NudgeButton(Icons.Rounded.KeyboardArrowUp, stringResource(R.string.deck_ch_up)) {
                latestOnChange(latestX, latestY - 1)
            }
            NudgeButton(Icons.Rounded.KeyboardArrowDown, stringResource(R.string.deck_ch_down)) {
                latestOnChange(latestX, latestY + 1)
            }
            NudgeButton(Icons.Rounded.KeyboardArrowRight, stringResource(R.string.deck_ch_right)) {
                latestOnChange(latestX + 1, latestY)
            }
            NudgeButton(Icons.Rounded.RestartAlt, stringResource(R.string.deck_ch_reset_pos), repeatable = false) {
                latestOnChange(0, 0)
            }
        }
    }
}

@Composable
private fun NudgeButton(
    icon: ImageVector,
    contentDescription: String,
    repeatable: Boolean = true,
    onStep: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val haptic = LocalHapticFeedback.current
    val latestOnStep by rememberUpdatedState(onStep)
    var pressed by remember { mutableStateOf(false) }
    val bg by animateColorAsState(
        targetValue = if (pressed) scheme.primaryContainer else scheme.surfaceContainerHigh,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "nudgeBg"
    )
    val fg by animateColorAsState(
        targetValue = if (pressed) scheme.onPrimaryContainer else scheme.onSurface,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "nudgeFg"
    )

    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(bg)
            .semantics { role = Role.Button }
            .pointerInput(repeatable) {
                coroutineScope {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        pressed = true
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        latestOnStep()
                        val repeatJob = if (repeatable) {
                            launch {
                                delay(280L)
                                while (true) {
                                    latestOnStep()
                                    delay(55L)
                                }
                            }
                        } else {
                            null
                        }
                        waitForUpOrCancellation()
                        repeatJob?.cancel()
                        pressed = false
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = fg,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun CrosshairPreviewCard(
    config: CrosshairConfig,
    outerCorner: Dp,
    compact: Boolean,
    onToggleEnabled: (Boolean) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val ctx = LocalContext.current
    val density = LocalDensity.current.density
    val guide = scheme.outlineVariant.copy(alpha = 0.25f)
    val previewSizeDp = config.sizeDp.coerceAtMost(54)
    val previewBmp = remember(config.style, config.colorArgb, previewSizeDp, config.thicknessDp, density) {
        renderCrosshairBitmap(ctx, config.style, config.colorArgb, previewSizeDp, config.thicknessDp, density)
            ?.asImageBitmap()
    }
    val innerRadius = (outerCorner - 6.dp).coerceAtLeast(12.dp)
    val toggleDesc = stringResource(R.string.deck_ch_enable_cd)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(outerCorner),
        color = scheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.deck_ch_preview_title),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            platformStyle = chNoFontPadding
                        ),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (config.enabled) {
                            stringResource(R.string.deck_ch_preview_on)
                        } else {
                            stringResource(R.string.deck_ch_preview_off)
                        },
                        style = MaterialTheme.typography.bodySmall.copy(platformStyle = chNoFontPadding),
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Switch(
                    checked = config.enabled,
                    modifier = Modifier.semantics { contentDescription = toggleDesc },
                    onCheckedChange = { next ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleEnabled(next)
                    },
                    thumbContent = {
                        Icon(
                            imageVector = if (config.enabled) Icons.Filled.Check else Icons.Filled.Close,
                            contentDescription = null,
                            tint = if (config.enabled) scheme.primary else scheme.surfaceContainerHighest,
                            modifier = Modifier.size(SwitchDefaults.IconSize)
                        )
                    }
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (compact) 70.dp else 80.dp)
                    .clip(RoundedCornerShape(innerRadius))
                    .background(scheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    drawLine(guide, Offset(0f, cy), Offset(size.width, cy), strokeWidth = 1.dp.toPx())
                    drawLine(guide, Offset(cx, 0f), Offset(cx, size.height), strokeWidth = 1.dp.toPx())
                }
                if (previewBmp != null) {
                    Image(
                        bitmap = previewBmp,
                        contentDescription = config.style.localizedLabel(),
                        contentScale = ContentScale.Fit,
                        alpha = if (config.enabled) config.alpha else config.alpha * 0.45f,
                        modifier = Modifier
                            .size((previewBmp.width / density).coerceAtMost(66f).dp)
                            .graphicsLayer { rotationZ = config.rotationDeg.toFloat() }
                    )
                }
            }
        }
    }
}

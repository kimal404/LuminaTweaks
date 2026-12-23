package com.luminatweaks.gamedeck

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.Color as AndroidColor
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.view.View
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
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
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
        return deckLabel("Gaya $idx", "Style $idx")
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

private fun chTxt(
    size: TextUnit,
    weight: FontWeight = FontWeight.SemiBold,
    tnum: Boolean = false
) = TextStyle(
    fontSize = size,
    fontWeight = weight,
    fontFeatureSettings = if (tnum) "tnum" else null,
    platformStyle = PlatformTextStyle(includeFontPadding = false)
)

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
    val haptic = LocalHapticFeedback.current
    val pad = if (compact) 10.dp else 14.dp
    val gap = if (compact) 8.dp else 10.dp
    val radius = cornerRadiusDp.dp
    val backSrc = remember { MutableInteractionSource() }
    val styleRows = remember { CrosshairStyle.entries.chunked(4) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(pad),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .then(pressScale(backSrc, 0.90f))
                    .clip(CircleShape)
                    .background(scheme.surfaceContainerHigh)
                    .clickable(interactionSource = backSrc, indication = null) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onBack()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowLeft,
                    contentDescription = deckLabel("Kembali", "Back"),
                    tint = scheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }

            Text(
                text = "Crosshair",
                style = chTxt(13.5.sp, FontWeight.Bold),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            val resetSrc = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .height(30.dp)
                    .then(pressScale(resetSrc, 0.92f))
                    .clip(CircleShape)
                    .background(scheme.surfaceContainerHigh)
                    .clickable(interactionSource = resetSrc, indication = null) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onChange(CrosshairConfig(enabled = config.enabled))
                    }
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = "Reset",
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Reset",
                    style = chTxt(10.5.sp, FontWeight.Bold),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Switch(
                checked = config.enabled,
                onCheckedChange = { next ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onChange(config.copy(enabled = next))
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

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(gap)
        ) {
            CrosshairPreviewCard(config = config, radius = radius)

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(radius),
                color = scheme.surfaceContainer
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Bentuk", style = chTxt(11.5.sp, FontWeight.Bold), color = scheme.onSurface)
                    styleRows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowItems.forEach { st ->
                                val selected = config.style == st
                                val src = remember { MutableInteractionSource() }
                                val bg by animateColorAsState(
                                    if (selected) scheme.primaryContainer else scheme.surfaceContainerHigh,
                                    tween(160),
                                    label = "chStyleBg"
                                )
                                val fg by animateColorAsState(
                                    if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                                    tween(160),
                                    label = "chStyleFg"
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .then(pressScale(src, 0.94f))
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(bg)
                                        .clickable(interactionSource = src, indication = null) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onChange(config.copy(style = st))
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        painter = painterResource(st.drawableRes),
                                        contentDescription = st.label,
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
                radius = radius,
                onSelectColor = { argb -> onChange(config.copy(colorArgb = argb)) },
                onAddCustomColor = { argb ->
                    val updated = (listOf(argb) + config.customColors.filterNot { it == argb })
                        .filterNot { it in CROSSHAIR_COLOR_PRESETS }
                        .take(6)
                    onChange(config.copy(colorArgb = argb, customColors = updated))
                }
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(radius),
                color = scheme.surfaceContainer
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    CrosshairSliderItem(
                        label = deckLabel("Ukuran", "Size"),
                        valueText = "${config.sizeDp} dp",
                        value = config.sizeDp.toFloat(),
                        range = 12f..64f,
                        onValueChange = { onChange(config.copy(sizeDp = it.roundToInt().coerceIn(12, 64))) }
                    )
                    CrosshairSliderItem(
                        label = "Tebal",
                        valueText = if (config.thicknessDp <= 0.01f) {
                            "Asli"
                        } else {
                            String.format(Locale.US, "+%.2f dp", config.thicknessDp)
                        },
                        value = config.thicknessDp,
                        range = 0f..3f,
                        onValueChange = {
                            val stepped = (it * 4f).roundToInt() / 4f
                            onChange(config.copy(thicknessDp = stepped.coerceIn(0f, 3f)))
                        }
                    )
                    CrosshairSliderItem(
                        label = "Opasitas",
                        valueText = "${(config.alpha * 100f).roundToInt()}%",
                        value = config.alpha,
                        range = 0.25f..1f,
                        onValueChange = { onChange(config.copy(alpha = it.coerceIn(0.25f, 1f))) }
                    )
                    CrosshairSliderItem(
                        label = "Rotasi",
                        valueText = "${config.rotationDeg}°",
                        value = config.rotationDeg.toFloat(),
                        range = 0f..360f,
                        onValueChange = { onChange(config.copy(rotationDeg = it.roundToInt().mod(360))) }
                    )
                }
            }

            CrosshairPositionCard(
                offsetXDp = config.offsetXDp,
                offsetYDp = config.offsetYDp,
                radius = radius,
                onOffsetChange = { nx, ny ->
                    onChange(config.copy(offsetXDp = nx.coerceIn(-60, 60), offsetYDp = ny.coerceIn(-60, 60)))
                }
            )
        }
    }
}

@Composable
private fun CrosshairColorCard(
    colorArgb: Int,
    customColors: List<Int>,
    radius: Dp,
    onSelectColor: (Int) -> Unit,
    onAddCustomColor: (Int) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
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
        shape = RoundedCornerShape(radius),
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
                Text(deckLabel("Warna", "Color"), style = chTxt(11.5.sp, FontWeight.Bold), color = scheme.onSurface)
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
                            .border(0.8.dp, scheme.outlineVariant, CircleShape)
                    )
                    Text(
                        text = hexLabel,
                        style = chTxt(9.5.sp, FontWeight.SemiBold, tnum = true),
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
                    if (showWheel) scheme.primaryContainer else scheme.surfaceContainerHigh,
                    tween(150),
                    label = "addColorBg"
                )
                val addFg by animateColorAsState(
                    if (showWheel) scheme.onPrimaryContainer else scheme.onSurface,
                    tween(150),
                    label = "addColorFg"
                )
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .then(pressScale(addSrc, 0.90f))
                        .clip(RoundedCornerShape(12.dp))
                        .background(addBg)
                        .border(1.dp, scheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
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
                        contentDescription = deckLabel("Tambah warna", "Add color"),
                        tint = addFg,
                        modifier = Modifier.size(18.dp)
                    )
                }

                allSwatches.forEach { argb ->
                    val selected = colorArgb == argb
                    val src = remember { MutableInteractionSource() }
                    val ringColor by animateColorAsState(
                        if (selected) scheme.primary else Color.Transparent,
                        tween(150),
                        label = "swatchRing"
                    )
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .then(pressScale(src, 0.92f))
                            .clip(RoundedCornerShape(12.dp))
                            .border(2.dp, ringColor, RoundedCornerShape(12.dp))
                            .padding(3.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(Color(argb))
                            .clickable(interactionSource = src, indication = null) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectColor(argb)
                            }
                    )
                }
            }

            AnimatedVisibility(
                visible = showWheel,
                enter = fadeIn(tween(150)) + expandVertically(tween(200)),
                exit = fadeOut(tween(120)) + shrinkVertically(tween(180))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(scheme.surfaceContainerHigh)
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

                    CrosshairSliderItem(
                        label = deckLabel("Kecerahan", "Brightness"),
                        valueText = "${(wheelVal * 100f).roundToInt()}%",
                        value = wheelVal,
                        range = 0.05f..1f,
                        onValueChange = { wheelVal = it.coerceIn(0.05f, 1f) }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(pickedArgb))
                                .border(1.dp, scheme.outlineVariant, RoundedCornerShape(8.dp))
                        )
                        Text(
                            text = pickedHex,
                            style = chTxt(10.5.sp, FontWeight.Bold, tnum = true),
                            color = scheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        val cancelSrc = remember { MutableInteractionSource() }
                        val saveSrc = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .then(pressScale(cancelSrc, 0.94f))
                                .clip(CircleShape)
                                .background(scheme.surfaceContainerHighest)
                                .clickable(interactionSource = cancelSrc, indication = null) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    showWheel = false
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(deckLabel("Batal", "Cancel"), style = chTxt(10.5.sp, FontWeight.SemiBold), color = scheme.onSurfaceVariant)
                        }
                        Box(
                            modifier = Modifier
                                .then(pressScale(saveSrc, 0.94f))
                                .clip(CircleShape)
                                .background(scheme.primary)
                                .clickable(interactionSource = saveSrc, indication = null) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onAddCustomColor(pickedArgb)
                                    showWheel = false
                                }
                                .padding(horizontal = 13.dp, vertical = 6.dp)
                        ) {
                            Text(deckLabel("Tambah", "Add"), style = chTxt(10.5.sp, FontWeight.Bold), color = scheme.onPrimary)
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
    val scheme = MaterialTheme.colorScheme
    val latestOnChange by rememberUpdatedState(onHueSatChange)
    val selectedColor = Color(AndroidColor.HSVToColor(floatArrayOf(hue, saturation, value)))
    val borderCol = scheme.outlineVariant.copy(alpha = 0.5f)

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
        drawCircle(
            color = borderCol,
            radius = r,
            center = center,
            style = Stroke(width = 1.dp.toPx())
        )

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
    radius: Dp,
    onOffsetChange: (Int, Int) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val latestX by rememberUpdatedState(offsetXDp)
    val latestY by rememberUpdatedState(offsetYDp)
    val latestOnChange by rememberUpdatedState(onOffsetChange)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(radius),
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
                Text(deckLabel("Posisi", "Position"), style = chTxt(11.5.sp, FontWeight.Bold), color = scheme.onSurface)
                Text(
                    text = "X $offsetXDp · Y $offsetYDp",
                    style = chTxt(10.5.sp, FontWeight.SemiBold, tnum = true),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
            }

            NudgeButton(Icons.Rounded.KeyboardArrowLeft, deckLabel("Kiri", "Left")) {
                latestOnChange(latestX - 1, latestY)
            }
            NudgeButton(Icons.Rounded.KeyboardArrowUp, deckLabel("Atas", "Up")) {
                latestOnChange(latestX, latestY - 1)
            }
            NudgeButton(Icons.Rounded.KeyboardArrowDown, deckLabel("Bawah", "Down")) {
                latestOnChange(latestX, latestY + 1)
            }
            NudgeButton(Icons.Rounded.KeyboardArrowRight, deckLabel("Kanan", "Right")) {
                latestOnChange(latestX + 1, latestY)
            }
            NudgeButton(Icons.Rounded.RestartAlt, deckLabel("Reset posisi", "Reset position"), repeatable = false) {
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
    val haptic = LocalHapticFeedback.current
    val latestOnStep by rememberUpdatedState(onStep)
    var pressed by remember { mutableStateOf(false) }
    val bg by animateColorAsState(
        targetValue = if (pressed) scheme.primaryContainer else scheme.surfaceContainerHigh,
        animationSpec = tween(100),
        label = "nudgeBg"
    )
    val fg by animateColorAsState(
        targetValue = if (pressed) scheme.onPrimaryContainer else scheme.onSurface,
        animationSpec = tween(100),
        label = "nudgeFg"
    )

    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(bg)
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
    radius: Dp
) {
    val scheme = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val density = LocalDensity.current.density
    val guide = scheme.outlineVariant.copy(alpha = 0.30f)
    val previewSizeDp = config.sizeDp.coerceAtMost(54)
    val previewBmp = remember(config.style, config.colorArgb, previewSizeDp, config.thicknessDp, density) {
        renderCrosshairBitmap(ctx, config.style, config.colorArgb, previewSizeDp, config.thicknessDp, density)
            ?.asImageBitmap()
    }
    val dotColor = scheme.onSurface.copy(alpha = 0.14f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(94.dp)
            .clip(RoundedCornerShape(radius))
            .background(scheme.surfaceContainerLowest)
            .border(1.dp, scheme.outlineVariant.copy(alpha = 0.25f), RoundedCornerShape(radius)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 12.dp.toPx()
            val dotR = 1.dp.toPx()
            var x = step / 2f
            while (x < size.width) {
                var y = step / 2f
                while (y < size.height) {
                    drawCircle(dotColor, dotR, Offset(x, y))
                    y += step
                }
                x += step
            }
            val cx = size.width / 2f
            val cy = size.height / 2f
            drawLine(guide, Offset(0f, cy), Offset(size.width, cy), strokeWidth = 1.dp.toPx())
            drawLine(guide, Offset(cx, 0f), Offset(cx, size.height), strokeWidth = 1.dp.toPx())
        }
        if (previewBmp != null) {
            Image(
                bitmap = previewBmp,
                contentDescription = config.style.label,
                contentScale = ContentScale.Fit,
                alpha = config.alpha,
                modifier = Modifier
                    .size((previewBmp.width / density).coerceAtMost(72f).dp)
                    .graphicsLayer { rotationZ = config.rotationDeg.toFloat() }
            )
        }
        Surface(
            shape = CircleShape,
            color = scheme.surfaceContainerHigh.copy(alpha = 0.88f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp)
        ) {
            Text(
                text = "${config.sizeDp}dp · ${(config.alpha * 100f).roundToInt()}%",
                style = chTxt(9.sp, FontWeight.Bold, tnum = true),
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun CrosshairSliderItem(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = chTxt(11.5.sp, FontWeight.SemiBold), color = scheme.onSurface)
            Spacer(Modifier.weight(1f))
            Surface(shape = CircleShape, color = scheme.primaryContainer) {
                Text(
                    text = valueText,
                    style = chTxt(10.sp, FontWeight.Bold, tnum = true),
                    color = scheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = scheme.primary,
                activeTrackColor = scheme.primary,
                inactiveTrackColor = scheme.secondaryContainer
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

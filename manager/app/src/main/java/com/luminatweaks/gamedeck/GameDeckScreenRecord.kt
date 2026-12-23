package com.luminatweaks.gamedeck

import android.content.Context
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideogameAsset
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import com.luminatweaks.ui.component.pressScale
import java.util.Locale

enum class ScreenRecordQuality(val key: String, val label: String, val maxShortSide: Int?) {
    LIGHT("720p", "720p", 720),
    SMOOTH("1080p", "1080p", 1080),
    NATIVE("native", "Asli", null);

    @Composable
    fun localizedLabel(): String = when (this) {
        LIGHT -> "720p"
        SMOOTH -> "1080p"
        NATIVE -> deckLabel("Asli", "Native")
    }

    companion object {
        fun fromKey(raw: String?): ScreenRecordQuality =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: SMOOTH
    }
}

internal val RECORD_BITRATE_OPTIONS = listOf(4, 8, 12, 16)
internal val RECORD_FPS_OPTIONS = listOf(30, 60, 90)

@Immutable
data class ScreenRecordConfig(
    val quality: ScreenRecordQuality = ScreenRecordQuality.SMOOTH,
    val fps: Int = 60,
    val bitrateMbps: Int = 8,
    val audioMode: ScreenRecordAudioMode = ScreenRecordAudioMode.defaultMode(),
    val autoCollapse: Boolean = true
)

object ScreenRecordPrefs {
    private const val PREF_NAME = "lumina_game_deck_screen_record"

    fun load(context: Context): ScreenRecordConfig {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val br = sp.getInt("bitrate_mbps", 8).let { if (it in RECORD_BITRATE_OPTIONS) it else 8 }
        val fps = sp.getInt("fps", 60).let { if (it in RECORD_FPS_OPTIONS) it else 60 }
        return ScreenRecordConfig(
            quality = ScreenRecordQuality.fromKey(sp.getString("quality", ScreenRecordQuality.SMOOTH.key)),
            fps = fps,
            bitrateMbps = br,
            audioMode = ScreenRecordAudioMode.fromKey(
                sp.getString("audio_mode", ScreenRecordAudioMode.defaultMode().key)
            ),
            autoCollapse = sp.getBoolean("auto_collapse", true)
        )
    }

    fun save(context: Context, config: ScreenRecordConfig) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putString("quality", config.quality.key)
            .putInt("fps", if (config.fps in RECORD_FPS_OPTIONS) config.fps else 60)
            .putInt("bitrate_mbps", config.bitrateMbps.coerceIn(4, 16))
            .putString("audio_mode", config.audioMode.key)
            .putBoolean("auto_collapse", config.autoCollapse)
            .apply()
    }
}

internal fun formatRecordDuration(totalSec: Int): String {
    val s = totalSec.coerceAtLeast(0)
    val m = s / 60
    val r = s % 60
    return String.format(Locale.US, "%02d:%02d", m, r)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private object RecordHeroMorphShapes {
    val Circle: RoundedPolygon by lazy { MaterialShapes.Circle.normalized() }
    val Cookie9: RoundedPolygon by lazy { MaterialShapes.Cookie9Sided.normalized() }
}

private fun srTxt(
    size: TextUnit,
    weight: FontWeight = FontWeight.SemiBold,
    tnum: Boolean = false
) = TextStyle(
    fontSize = size,
    fontWeight = weight,
    fontFeatureSettings = if (tnum) "tnum" else null,
    platformStyle = PlatformTextStyle(includeFontPadding = false)
)

private fun groupedRowShape(index: Int, count: Int, outer: Dp): Shape {
    val inner = 6.dp
    return when {
        count <= 1 -> RoundedCornerShape(outer)
        index == 0 -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner)
        index == count - 1 -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer)
        else -> RoundedCornerShape(inner)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DeckScreenRecordPanel(
    config: ScreenRecordConfig,
    isRecording: Boolean,
    isPaused: Boolean,
    isSaving: Boolean,
    elapsedSec: Int,
    cornerRadiusDp: Int,
    compact: Boolean,
    onConfigChange: (ScreenRecordConfig) -> Unit,
    onToggleRecord: () -> Unit,
    onTogglePause: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val haptic = LocalHapticFeedback.current
    val pad = if (compact) 10.dp else 14.dp
    val gap = if (compact) 8.dp else 10.dp
    val radius = cornerRadiusDp.dp
    val backSrc = remember { MutableInteractionSource() }
    val locked = isRecording || isSaving

    val fpsOptions = remember(config.quality) {
        GameDeckCodecHelper.getFpsOptions(context, config.quality.maxShortSide)
    }
    val effectiveFps = remember(config.fps, fpsOptions) {
        fpsOptions.firstOrNull { it.fps == config.fps && it.supported }?.fps
            ?: fpsOptions.lastOrNull { it.supported }?.fps
            ?: 60
    }
    LaunchedEffect(effectiveFps, config.fps) {
        if (!locked && effectiveFps != config.fps) {
            onConfigChange(config.copy(fps = effectiveFps))
        }
    }

    val heroBg by animateColorAsState(
        targetValue = when {
            isSaving -> scheme.secondaryContainer
            isRecording && isPaused -> scheme.tertiaryContainer
            isRecording -> scheme.errorContainer
            else -> scheme.surfaceContainerHigh
        },
        animationSpec = motion.fastEffectsSpec(),
        label = "recHeroBg"
    )
    val heroFg by animateColorAsState(
        targetValue = when {
            isSaving -> scheme.onSecondaryContainer
            isRecording && isPaused -> scheme.onTertiaryContainer
            isRecording -> scheme.onErrorContainer
            else -> scheme.onSurface
        },
        animationSpec = motion.fastEffectsSpec(),
        label = "recHeroFg"
    )
    val badgeBg by animateColorAsState(
        targetValue = when {
            isSaving -> scheme.secondary
            isRecording && isPaused -> scheme.tertiary
            isRecording -> scheme.error
            else -> scheme.primaryContainer
        },
        animationSpec = motion.fastEffectsSpec(),
        label = "recBadgeBg"
    )
    val badgeFg by animateColorAsState(
        targetValue = when {
            isSaving -> scheme.onSecondary
            isRecording && isPaused -> scheme.onTertiary
            isRecording -> scheme.onError
            else -> scheme.onPrimaryContainer
        },
        animationSpec = motion.fastEffectsSpec(),
        label = "recBadgeFg"
    )

    val morphProgress = remember { Animatable(if (isRecording) 1f else 0f) }
    val spinDeg = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isRecording, isPaused) {
        morphProgress.animateTo(
            targetValue = if (isRecording && !isPaused) 1f else 0f,
            animationSpec = motion.defaultSpatialSpec()
        )
    }
    LaunchedEffect(isRecording, isPaused) {
        if (isRecording && !isPaused) {
            var lastNs = 0L
            while (true) {
                withFrameNanos { frameNs ->
                    if (lastNs != 0L) {
                        val dt = ((frameNs - lastNs).coerceIn(0L, 50_000_000L)) / 1_000_000_000f
                        spinDeg.floatValue = (spinDeg.floatValue + dt * 28f) % 360f
                    }
                    lastNs = frameNs
                }
            }
        }
    }

    val morph = remember { Morph(RecordHeroMorphShapes.Circle, RecordHeroMorphShapes.Cookie9) }
    val morphPath = remember { Path() }
    val morphMatrix = remember { Matrix() }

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
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = deckLabel("Kembali", "Back"),
                    tint = scheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }

            Text(
                text = deckLabel("Rekam Layar", "Screen Record"),
                style = srTxt(13.5.sp, FontWeight.Bold),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Surface(
                shape = CircleShape,
                color = when {
                    isSaving -> scheme.secondaryContainer
                    isRecording && isPaused -> scheme.tertiaryContainer
                    isRecording -> scheme.errorContainer
                    else -> scheme.surfaceContainerHigh
                }
            ) {
                Text(
                    text = when {
                        isSaving -> deckLabel("MENYIMPAN", "SAVING")
                        isRecording && isPaused -> deckLabel("JEDA", "PAUSED")
                        isRecording -> "LIVE"
                        else -> deckLabel("SIAP", "READY")
                    },
                    style = srTxt(9.sp, FontWeight.ExtraBold),
                    color = when {
                        isSaving -> scheme.onSecondaryContainer
                        isRecording && isPaused -> scheme.onTertiaryContainer
                        isRecording -> scheme.onErrorContainer
                        else -> scheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }

            if (!locked) {
                val resetSrc = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .height(30.dp)
                        .then(pressScale(resetSrc, 0.92f))
                        .clip(CircleShape)
                        .background(scheme.surfaceContainerHigh)
                        .clickable(interactionSource = resetSrc, indication = null) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onConfigChange(ScreenRecordConfig())
                        }
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = deckLabel("Reset", "Reset"),
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Reset",
                        style = srTxt(10.5.sp, FontWeight.Bold),
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(gap)
        ) {
            // Expressive Hero Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(radius),
                color = heroBg
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = if (compact) 11.dp else 13.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(11.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .drawBehind {
                                    if (size.width <= 0f || size.height <= 0f) return@drawBehind
                                    morphPath.rewind()
                                    val outline = morph.toPath(morphProgress.value.coerceIn(0f, 1f), morphPath)
                                    morphMatrix.reset()
                                    morphMatrix.scale(size.width, size.height)
                                    outline.transform(morphMatrix)
                                    rotate(spinDeg.floatValue) {
                                        drawPath(outline, badgeBg)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = when {
                                    isSaving -> Icons.Rounded.Save
                                    isRecording && isPaused -> Icons.Rounded.Pause
                                    isRecording -> Icons.Rounded.FiberManualRecord
                                    else -> Icons.Rounded.Videocam
                                },
                                contentDescription = null,
                                tint = badgeFg,
                                modifier = Modifier.size(if (isRecording && !isPaused) 17.dp else 21.dp)
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = when {
                                    isSaving -> "Menyimpan..."
                                    isRecording -> formatRecordDuration(elapsedSec)
                                    else -> "Siap Merekam"
                                },
                                style = srTxt(
                                    size = if (isRecording) 21.sp else 14.5.sp,
                                    weight = FontWeight.ExtraBold,
                                    tnum = isRecording
                                ),
                                color = heroFg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${config.quality.label} · ${effectiveFps} FPS · ${config.bitrateMbps}M · ${config.audioMode.label}",
                                style = srTxt(10.sp, FontWeight.SemiBold, tnum = true),
                                color = heroFg.copy(alpha = 0.76f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    AnimatedContent(
                        targetState = Triple(isRecording, isPaused, isSaving),
                        transitionSpec = {
                            fadeIn(motion.fastEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec())
                        },
                        label = "recHeroActions"
                    ) { (rec, paused, saving) ->
                        when {
                            saving -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(38.dp)
                                        .clip(CircleShape)
                                        .background(scheme.secondary.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = deckLabel("Menggabungkan & menyimpan MP4...", "Muxing & saving MP4..."),
                                        style = srTxt(11.sp, FontWeight.Bold),
                                        color = scheme.onSecondaryContainer,
                                        maxLines = 1
                                    )
                                }
                            }
                            rec -> {
                                val pauseSrc = remember { MutableInteractionSource() }
                                val stopSrc = remember { MutableInteractionSource() }
                                val pauseRadius by animateDpAsState(
                                    targetValue = if (paused) 20.dp else 13.dp,
                                    animationSpec = motion.fastSpatialSpec(),
                                    label = "recPauseRadius"
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(38.dp)
                                            .then(pressScale(pauseSrc, 0.94f))
                                            .clip(RoundedCornerShape(pauseRadius))
                                            .background(if (paused) scheme.primary else scheme.onErrorContainer.copy(alpha = 0.14f))
                                            .clickable(interactionSource = pauseSrc, indication = null) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onTogglePause()
                                            },
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
                                    ) {
                                        Icon(
                                            imageVector = if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                            contentDescription = null,
                                            tint = if (paused) scheme.onPrimary else scheme.onErrorContainer,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = if (paused) deckLabel("Lanjut", "Resume") else deckLabel("Jeda", "Pause"),
                                            style = srTxt(11.5.sp, FontWeight.Bold),
                                            color = if (paused) scheme.onPrimary else scheme.onErrorContainer,
                                            maxLines = 1
                                        )
                                    }

                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(38.dp)
                                            .then(pressScale(stopSrc, 0.94f))
                                            .clip(RoundedCornerShape(13.dp))
                                            .background(scheme.error)
                                            .clickable(interactionSource = stopSrc, indication = null) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onToggleRecord()
                                            },
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Stop,
                                            contentDescription = null,
                                            tint = scheme.onError,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = deckLabel("Berhenti", "Stop"),
                                            style = srTxt(11.5.sp, FontWeight.Bold),
                                            color = scheme.onError,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                            else -> {
                                val startSrc = remember { MutableInteractionSource() }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(40.dp)
                                        .then(pressScale(startSrc, 0.96f))
                                        .clip(CircleShape)
                                        .background(scheme.primary)
                                        .clickable(interactionSource = startSrc, indication = null) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onToggleRecord()
                                        },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.FiberManualRecord,
                                        contentDescription = null,
                                        tint = scheme.onPrimary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = deckLabel("Mulai Rekam", "Start Record"),
                                        style = srTxt(12.sp, FontWeight.Bold),
                                        color = scheme.onPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Expressive Grouped Controls (6 rows)
            val rowCount = 6
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                // 0: Resolution
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { alpha = if (locked) 0.52f else 1f },
                    shape = groupedRowShape(0, rowCount, radius),
                    color = scheme.surfaceContainer
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(deckLabel("Resolusi", "Resolution"), style = srTxt(11.5.sp, FontWeight.Bold), color = scheme.onSurface)
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = when (config.quality) {
                                    ScreenRecordQuality.LIGHT -> deckLabel("Paling ringan", "Lightest")
                                    ScreenRecordQuality.SMOOTH -> deckLabel("Tajam & mulus", "Sharp & smooth")
                                    ScreenRecordQuality.NATIVE -> deckLabel("Layar penuh", "Full screen")
                                },
                                style = srTxt(10.sp, FontWeight.Medium),
                                color = scheme.onSurfaceVariant
                            )
                        }
                        ExpressiveConnectedSelector(
                            labels = ScreenRecordQuality.entries.map { it.localizedLabel() },
                            selectedIndex = ScreenRecordQuality.entries.indexOf(config.quality),
                            enabledList = ScreenRecordQuality.entries.map { !locked },
                            onSelect = { idx ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onConfigChange(config.copy(quality = ScreenRecordQuality.entries[idx]))
                            }
                        )
                    }
                }

                // 1: Frame Rate (30 / 60 / 90 FPS)
                val fps90Reason = fpsOptions.firstOrNull { it.fps == 90 }?.reason
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { alpha = if (locked) 0.52f else 1f },
                    shape = groupedRowShape(1, rowCount, radius),
                    color = scheme.surfaceContainer
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Frame Rate", style = srTxt(11.5.sp, FontWeight.Bold), color = scheme.onSurface)
                            Spacer(Modifier.weight(1f))
                            Surface(
                                shape = CircleShape,
                                color = if (effectiveFps >= 90) scheme.tertiaryContainer else scheme.primaryContainer
                            ) {
                                Text(
                                    text = if (fps90Reason != null) "$effectiveFps FPS · 90: $fps90Reason" else "$effectiveFps FPS",
                                    style = srTxt(9.5.sp, FontWeight.Bold, tnum = true),
                                    color = if (effectiveFps >= 90) scheme.onTertiaryContainer else scheme.onPrimaryContainer,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        ExpressiveOptionTileGrid(
                            labels = fpsOptions.map { "${it.fps} FPS" },
                            selectedIndex = fpsOptions.indexOfFirst { it.fps == effectiveFps }.coerceAtLeast(0),
                            enabledList = fpsOptions.map { !locked && it.supported },
                            columns = 2,
                            onSelect = { idx ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onConfigChange(config.copy(fps = fpsOptions[idx].fps))
                            }
                        )
                    }
                }

                // 2: Audio Source (2x2 icon tiles)
                val internalSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { alpha = if (locked) 0.52f else 1f },
                    shape = groupedRowShape(2, rowCount, radius),
                    color = scheme.surfaceContainer
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = when (config.audioMode) {
                                    ScreenRecordAudioMode.OFF -> Icons.AutoMirrored.Rounded.VolumeOff
                                    ScreenRecordAudioMode.INTERNAL -> Icons.Rounded.VideogameAsset
                                    ScreenRecordAudioMode.MIC -> Icons.Rounded.Mic
                                    ScreenRecordAudioMode.INTERNAL_AND_MIC -> Icons.Rounded.GraphicEq
                                },
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text("Audio", style = srTxt(11.5.sp, FontWeight.Bold), color = scheme.onSurface)
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = when (config.audioMode) {
                                    ScreenRecordAudioMode.OFF -> deckLabel("Tanpa suara", "No audio")
                                    ScreenRecordAudioMode.INTERNAL -> deckLabel("Suara game", "Game audio")
                                    ScreenRecordAudioMode.MIC -> deckLabel("Mikrofon saja", "Mic only")
                                    ScreenRecordAudioMode.INTERNAL_AND_MIC -> deckLabel("Game + Mic", "Game + Mic")
                                },
                                style = srTxt(10.sp, FontWeight.Medium),
                                color = scheme.onSurfaceVariant
                            )
                        }
                        ExpressiveOptionTileGrid(
                            labels = ScreenRecordAudioMode.entries.map { it.localizedLabel() },
                            icons = ScreenRecordAudioMode.entries.map {
                                when (it) {
                                    ScreenRecordAudioMode.OFF -> Icons.AutoMirrored.Rounded.VolumeOff
                                    ScreenRecordAudioMode.INTERNAL -> Icons.Rounded.VideogameAsset
                                    ScreenRecordAudioMode.MIC -> Icons.Rounded.Mic
                                    ScreenRecordAudioMode.INTERNAL_AND_MIC -> Icons.Rounded.GraphicEq
                                }
                            },
                            selectedIndex = ScreenRecordAudioMode.entries.indexOf(config.audioMode),
                            enabledList = ScreenRecordAudioMode.entries.map { mode ->
                                !locked && (!mode.usesInternal || internalSupported)
                            },
                            columns = 2,
                            onSelect = { idx ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onConfigChange(config.copy(audioMode = ScreenRecordAudioMode.entries[idx]))
                            }
                        )
                    }
                }

                // 3: Bitrate (2x2 grid)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { alpha = if (locked) 0.52f else 1f },
                    shape = groupedRowShape(3, rowCount, radius),
                    color = scheme.surfaceContainer
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Bitrate", style = srTxt(11.5.sp, FontWeight.Bold), color = scheme.onSurface)
                            Spacer(Modifier.weight(1f))
                            Surface(shape = CircleShape, color = scheme.primaryContainer) {
                                Text(
                                    text = "${config.bitrateMbps} Mbps",
                                    style = srTxt(10.sp, FontWeight.Bold, tnum = true),
                                    color = scheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        ExpressiveOptionTileGrid(
                            labels = RECORD_BITRATE_OPTIONS.map { "$it Mbps" },
                            selectedIndex = RECORD_BITRATE_OPTIONS.indexOf(config.bitrateMbps).coerceAtLeast(0),
                            enabledList = RECORD_BITRATE_OPTIONS.map { !locked },
                            columns = 2,
                            onSelect = { idx ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onConfigChange(config.copy(bitrateMbps = RECORD_BITRATE_OPTIONS[idx]))
                            }
                        )
                    }
                }

                // 4: Auto collapse
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = groupedRowShape(4, rowCount, radius),
                    color = scheme.surfaceContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(deckLabel("Tutup panel otomatis", "Auto-collapse panel"), style = srTxt(11.5.sp, FontWeight.Bold), color = scheme.onSurface)
                            Text(
                                text = deckLabel("Sembunyikan panel saat mulai rekam", "Hide panel when recording starts"),
                                style = srTxt(10.sp, FontWeight.Medium),
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Switch(
                            checked = config.autoCollapse,
                            onCheckedChange = { next ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onConfigChange(config.copy(autoCollapse = next))
                            },
                            thumbContent = {
                                Icon(
                                    imageVector = if (config.autoCollapse) Icons.Filled.Check else Icons.Filled.Close,
                                    contentDescription = null,
                                    tint = if (config.autoCollapse) scheme.primary else scheme.surfaceContainerHighest,
                                    modifier = Modifier.size(SwitchDefaults.IconSize)
                                )
                            }
                        )
                    }
                }

                // 5: Save location
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = groupedRowShape(5, rowCount, radius),
                    color = scheme.surfaceContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(scheme.surfaceContainerHigh),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Folder,
                                contentDescription = null,
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Text(deckLabel("Lokasi simpan", "Save location"), style = srTxt(11.sp, FontWeight.Bold), color = scheme.onSurface)
                            Text(
                                text = "Movies/LuminaTweaks · MP4 H.264",
                                style = srTxt(10.sp, FontWeight.Medium),
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpressiveConnectedSelector(
    labels: List<String>,
    selectedIndex: Int,
    enabledList: List<Boolean>,
    onSelect: (Int) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
    ) {
        labels.forEachIndexed { index, label ->
            val checked = index == selectedIndex
            val enabled = enabledList.getOrElse(index) { true }
            val shapes = when (index) {
                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                labels.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }
            ToggleButton(
                checked = checked,
                onCheckedChange = { if (it && enabled) onSelect(index) },
                enabled = enabled,
                shapes = shapes,
                colors = ToggleButtonDefaults.colors(
                    containerColor = scheme.surfaceContainerHigh,
                    contentColor = scheme.onSurfaceVariant,
                    checkedContainerColor = scheme.primary,
                    checkedContentColor = scheme.onPrimary,
                    disabledContainerColor = scheme.surfaceContainerHigh.copy(alpha = 0.45f),
                    disabledContentColor = scheme.onSurfaceVariant.copy(alpha = 0.38f)
                ),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .semantics { role = Role.RadioButton }
            ) {
                Text(
                    text = label,
                    style = srTxt(10.5.sp, if (checked) FontWeight.Bold else FontWeight.SemiBold, tnum = true),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpressiveOptionTileGrid(
    labels: List<String>,
    selectedIndex: Int,
    enabledList: List<Boolean>,
    columns: Int = 2,
    icons: List<ImageVector>? = null,
    onSelect: (Int) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val safeCols = columns.coerceAtLeast(1)
    val indexed = labels.mapIndexed { idx, label -> idx to label }
    val rows = indexed.chunked(safeCols)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        rows.forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rowItems.forEach { (index, label) ->
                    val checked = index == selectedIndex
                    val enabled = enabledList.getOrElse(index) { true }
                    val src = remember { MutableInteractionSource() }
                    val corner by animateDpAsState(
                        targetValue = if (checked) 22.dp else 13.dp,
                        animationSpec = motion.fastSpatialSpec(),
                        label = "optTileCorner_$index"
                    )
                    val bg by animateColorAsState(
                        targetValue = when {
                            !enabled -> scheme.surfaceContainerHigh.copy(alpha = 0.42f)
                            checked -> scheme.primary
                            else -> scheme.surfaceContainerHigh
                        },
                        animationSpec = motion.fastEffectsSpec(),
                        label = "optTileBg_$index"
                    )
                    val fg by animateColorAsState(
                        targetValue = when {
                            !enabled -> scheme.onSurfaceVariant.copy(alpha = 0.38f)
                            checked -> scheme.onPrimary
                            else -> scheme.onSurface
                        },
                        animationSpec = motion.fastEffectsSpec(),
                        label = "optTileFg_$index"
                    )
                    val shape = RoundedCornerShape(corner)
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .then(pressScale(src, 0.96f, enabled))
                            .semantics { role = Role.RadioButton }
                            .clip(shape)
                            .clickable(
                                interactionSource = src,
                                indication = null,
                                enabled = enabled,
                                onClick = { onSelect(index) }
                            ),
                        shape = shape,
                        color = bg,
                        contentColor = fg,
                        border = if (checked) null else BorderStroke(
                            1.dp,
                            scheme.outlineVariant.copy(alpha = if (enabled) 0.30f else 0.14f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(
                                6.dp,
                                if (icons != null) Alignment.Start else Alignment.CenterHorizontally
                            )
                        ) {
                            val icon = icons?.getOrNull(index)
                            if (icon != null) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = fg,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = label,
                                style = srTxt(11.5.sp, if (checked) FontWeight.Bold else FontWeight.SemiBold, tnum = true),
                                color = fg,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = if (icons != null) Modifier.weight(1f) else Modifier
                            )
                            if (checked) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = fg,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun FloatingRecordPill(
    elapsedSec: Int,
    isPaused: Boolean,
    onTogglePause: () -> Unit,
    onStop: () -> Unit,
    onDrag: (dx: Float, dy: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val haptic = LocalHapticFeedback.current
    val pauseSrc = remember { MutableInteractionSource() }
    val stopSrc = remember { MutableInteractionSource() }

    val containerBg by animateColorAsState(
        targetValue = if (isPaused) scheme.tertiaryContainer else scheme.errorContainer,
        animationSpec = motion.fastEffectsSpec(),
        label = "floatRecBg"
    )
    val contentFg by animateColorAsState(
        targetValue = if (isPaused) scheme.onTertiaryContainer else scheme.onErrorContainer,
        animationSpec = motion.fastEffectsSpec(),
        label = "floatRecFg"
    )
    val pauseBg by animateColorAsState(
        targetValue = if (isPaused) scheme.primary else scheme.onErrorContainer.copy(alpha = 0.14f),
        animationSpec = motion.fastEffectsSpec(),
        label = "floatRecPauseBg"
    )
    val pauseFg by animateColorAsState(
        targetValue = if (isPaused) scheme.onPrimary else scheme.onErrorContainer,
        animationSpec = motion.fastEffectsSpec(),
        label = "floatRecPauseFg"
    )
    val pulseAlpha = if (isPaused) {
        0.55f
    } else {
        val alpha by rememberInfiniteTransition(label = "floatRecPulse").animateFloat(
            initialValue = 1f,
            targetValue = 0.25f,
            animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
            label = "floatRecPulseAlpha"
        )
        alpha
    }

    Surface(
        modifier = modifier
            .height(28.dp)
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onDrag(dragAmount.x, dragAmount.y)
                }
            },
        shape = CircleShape,
        color = containerBg,
        contentColor = contentFg
    ) {
        Row(
            modifier = Modifier.padding(start = 8.dp, end = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .graphicsLayer { alpha = pulseAlpha }
                    .clip(CircleShape)
                    .background(if (isPaused) scheme.tertiary else scheme.error)
            )

            Text(
                text = formatRecordDuration(elapsedSec),
                style = srTxt(10.5.sp, FontWeight.Bold, tnum = true),
                color = contentFg,
                maxLines = 1,
                softWrap = false
            )

            Box(
                modifier = Modifier
                    .size(22.dp)
                    .then(pressScale(pauseSrc, 0.88f))
                    .clip(CircleShape)
                    .background(pauseBg)
                    .clickable(interactionSource = pauseSrc, indication = null) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onTogglePause()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    contentDescription = if (isPaused) deckLabel("Lanjutkan rekam", "Resume recording") else deckLabel("Jeda rekam", "Pause recording"),
                    tint = pauseFg,
                    modifier = Modifier.size(13.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(22.dp)
                    .then(pressScale(stopSrc, 0.88f))
                    .clip(CircleShape)
                    .background(scheme.error)
                    .clickable(interactionSource = stopSrc, indication = null) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onStop()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Stop,
                    contentDescription = deckLabel("Berhenti merekam", "Stop recording"),
                    tint = scheme.onError,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.luminatweaks.gamedeck

import android.content.Context
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideogameAsset
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import com.luminatweaks.ui.component.pressScale
import java.util.Locale
import kotlin.math.roundToInt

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
internal val RECORD_FPS_OPTIONS = listOf(30, 60, 90, 120)
private const val AUDIO_BITRATE_BPS = 192_000L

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

private fun estimateMbPerMinute(bitrateMbps: Int, includeAudio: Boolean): Int {
    val videoBps = bitrateMbps.coerceIn(4, 16) * 1_000_000L
    val audioBps = if (includeAudio) AUDIO_BITRATE_BPS else 0L
    return (((videoBps + audioBps) * 60.0) / (8.0 * 1_000_000.0)).roundToInt().coerceAtLeast(1)
}

private object RecordHeroMorphShapes {
    val Circle: RoundedPolygon by lazy { MaterialShapes.Circle.normalized() }
    val Cookie9: RoundedPolygon by lazy { MaterialShapes.Cookie9Sided.normalized() }
}

private val srNoFontPadding = PlatformTextStyle(includeFontPadding = false)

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
    val outerCorner = cornerRadiusDp.coerceIn(12, 28).dp
    val innerCorner = (outerCorner * (4f / 26f)).coerceIn(2.dp, 6.dp)
    val selectorHeight = if (compact) 34.dp else 36.dp
    val locked = isRecording || isSaving
    val internalSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    val fpsOptions = remember(config.quality) {
        GameDeckCodecHelper.getFpsOptions(context, config.quality.maxShortSide)
    }
    val targetSize = remember(config.quality) {
        GameDeckCodecHelper.resolveTargetSize(context, config.quality.maxShortSide)
    }
    val effectiveFps = remember(config.fps, fpsOptions) {
        fpsOptions.firstOrNull { it.fps == config.fps && it.supported }?.fps
            ?: fpsOptions.lastOrNull { it.supported }?.fps
            ?: 60
    }
    val estMbPerMin = remember(config.bitrateMbps, config.audioMode) {
        estimateMbPerMinute(config.bitrateMbps, config.audioMode != ScreenRecordAudioMode.OFF)
    }

    LaunchedEffect(effectiveFps, config.fps, locked) {
        if (!locked && effectiveFps != config.fps) {
            onConfigChange(config.copy(fps = effectiveFps))
        }
    }

    val statusPillBg by animateColorAsState(
        targetValue = when {
            isSaving -> scheme.secondaryContainer
            isRecording && isPaused -> scheme.tertiaryContainer
            isRecording -> scheme.errorContainer
            else -> scheme.surfaceContainerHigh
        },
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "recStatusPillBg"
    )
    val statusPillFg by animateColorAsState(
        targetValue = when {
            isSaving -> scheme.onSecondaryContainer
            isRecording && isPaused -> scheme.onTertiaryContainer
            isRecording -> scheme.onErrorContainer
            else -> scheme.onSurfaceVariant
        },
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "recStatusPillFg"
    )
    val statusDotColor by animateColorAsState(
        targetValue = when {
            isSaving -> scheme.secondary
            isRecording && isPaused -> scheme.tertiary
            isRecording -> scheme.error
            else -> scheme.primary
        },
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "recStatusDot"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(pad),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        DeckSubpageHeader(
            title = deckLabel("Rekam layar", "Screen record"),
            onBack = onBack,
            trailing = {
                Surface(
                    shape = CircleShape,
                    color = statusPillBg
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(statusDotColor)
                        )
                        Text(
                            text = when {
                                isSaving -> deckLabel("Menyimpan", "Saving")
                                isRecording && isPaused -> deckLabel("Dijeda", "Paused")
                                isRecording -> deckLabel("Merekam", "Recording")
                                else -> deckLabel("Siap", "Ready")
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                platformStyle = srNoFontPadding
                            ),
                            color = statusPillFg,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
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
            RecordHeroCard(
                config = config,
                effectiveFps = effectiveFps,
                estMbPerMin = estMbPerMin,
                isRecording = isRecording,
                isPaused = isPaused,
                isSaving = isSaving,
                elapsedSec = elapsedSec,
                outerCorner = outerCorner,
                compact = compact,
                onToggleRecord = onToggleRecord,
                onTogglePause = onTogglePause
            )

            RecordGroupHeader(
                icon = Icons.Rounded.Videocam,
                title = deckLabel("Video", "Video"),
                trailing = if (locked) deckLabel("Terkunci saat merekam", "Locked while recording") else null
            )

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { alpha = if (locked) 0.56f else 1f },
                    shape = deckGroupedShape(0, 3, outerCorner, innerCorner),
                    color = scheme.surfaceContainer
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = deckLabel("Resolusi", "Resolution"),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    platformStyle = srNoFontPadding
                                ),
                                color = scheme.onSurface,
                                maxLines = 1,
                                modifier = Modifier.weight(1f)
                            )
                            RecordValuePill(
                                text = "${targetSize.first}×${targetSize.second}",
                                containerColor = scheme.surfaceContainerHigh,
                                contentColor = scheme.onSurfaceVariant
                            )
                        }
                        DeckConnectedSelector(
                            labels = ScreenRecordQuality.entries.map { it.localizedLabel() },
                            selectedIndex = ScreenRecordQuality.entries.indexOf(config.quality),
                            enabledList = ScreenRecordQuality.entries.map { !locked },
                            height = selectorHeight,
                            onSelect = { idx ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onConfigChange(config.copy(quality = ScreenRecordQuality.entries[idx]))
                            }
                        )
                    }
                }

                val unsupportedFps = fpsOptions.filter { !it.supported }
                val showFpsUnit = fpsOptions.size <= 3
                val unsupportedLabel = if (unsupportedFps.isEmpty()) {
                    null
                } else {
                    val reasons = unsupportedFps.mapNotNull { it.reason }.distinct()
                    if (reasons.size == 1) {
                        val fpsList = unsupportedFps.joinToString("/") { "${it.fps}" }
                        deckLabel(
                            "$fpsList FPS tidak didukung (${reasons.first()})",
                            "$fpsList FPS unavailable (${reasons.first()})"
                        )
                    } else if (reasons.isEmpty()) {
                        val fpsList = unsupportedFps.joinToString("/") { "${it.fps}" }
                        deckLabel(
                            "$fpsList FPS tidak didukung",
                            "$fpsList FPS unavailable"
                        )
                    } else {
                        unsupportedFps.joinToString(" · ") { opt ->
                            if (opt.reason.isNullOrBlank()) "${opt.fps} FPS" else "${opt.fps}: ${opt.reason}"
                        }
                    }
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { alpha = if (locked) 0.56f else 1f },
                    shape = deckGroupedShape(1, 3, outerCorner, innerCorner),
                    color = scheme.surfaceContainer
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = deckLabel("Frame rate", "Frame rate"),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    platformStyle = srNoFontPadding
                                ),
                                color = scheme.onSurface,
                                maxLines = 1,
                                modifier = Modifier.weight(1f)
                            )
                            RecordValuePill(
                                text = "$effectiveFps FPS",
                                containerColor = if (effectiveFps >= 90) scheme.tertiaryContainer else scheme.primaryContainer,
                                contentColor = if (effectiveFps >= 90) scheme.onTertiaryContainer else scheme.onPrimaryContainer
                            )
                        }
                        DeckConnectedSelector(
                            labels = fpsOptions.map { if (showFpsUnit) "${it.fps} FPS" else "${it.fps}" },
                            selectedIndex = fpsOptions.indexOfFirst { it.fps == effectiveFps }.coerceAtLeast(0),
                            enabledList = fpsOptions.map { !locked && it.supported },
                            height = selectorHeight,
                            onSelect = { idx ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onConfigChange(config.copy(fps = fpsOptions[idx].fps))
                            }
                        )
                        if (unsupportedLabel != null) {
                            Text(
                                text = unsupportedLabel,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    platformStyle = srNoFontPadding
                                ),
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { alpha = if (locked) 0.56f else 1f },
                    shape = deckGroupedShape(2, 3, outerCorner, innerCorner),
                    color = scheme.surfaceContainer
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Bitrate",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    platformStyle = srNoFontPadding
                                ),
                                color = scheme.onSurface,
                                maxLines = 1,
                                modifier = Modifier.weight(1f)
                            )
                            RecordValuePill(
                                text = "${config.bitrateMbps} Mbps",
                                containerColor = scheme.primaryContainer,
                                contentColor = scheme.onPrimaryContainer
                            )
                        }
                        DeckConnectedSelector(
                            labels = RECORD_BITRATE_OPTIONS.map { "${it}M" },
                            selectedIndex = RECORD_BITRATE_OPTIONS.indexOf(config.bitrateMbps).coerceAtLeast(0),
                            enabledList = RECORD_BITRATE_OPTIONS.map { !locked },
                            height = selectorHeight,
                            onSelect = { idx ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onConfigChange(config.copy(bitrateMbps = RECORD_BITRATE_OPTIONS[idx]))
                            }
                        )
                        Text(
                            text = deckLabel(
                                "Perkiraan ukuran ~$estMbPerMin MB per menit",
                                "Estimated size ~$estMbPerMin MB per minute"
                            ),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFeatureSettings = "tnum",
                                platformStyle = srNoFontPadding
                            ),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            RecordGroupHeader(
                icon = Icons.Rounded.GraphicEq,
                title = deckLabel("Audio", "Audio")
            )

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = if (locked) 0.56f else 1f },
                shape = deckGroupedShape(0, 1, outerCorner, innerCorner),
                color = scheme.surfaceContainer
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(
                                    if (config.audioMode == ScreenRecordAudioMode.OFF) {
                                        scheme.surfaceContainerHigh
                                    } else {
                                        scheme.secondaryContainer
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = when (config.audioMode) {
                                    ScreenRecordAudioMode.OFF -> Icons.AutoMirrored.Rounded.VolumeOff
                                    ScreenRecordAudioMode.INTERNAL -> Icons.Rounded.VideogameAsset
                                    ScreenRecordAudioMode.MIC -> Icons.Rounded.Mic
                                    ScreenRecordAudioMode.INTERNAL_AND_MIC -> Icons.Rounded.GraphicEq
                                },
                                contentDescription = null,
                                tint = if (config.audioMode == ScreenRecordAudioMode.OFF) {
                                    scheme.onSurfaceVariant
                                } else {
                                    scheme.onSecondaryContainer
                                },
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Text(
                                text = deckLabel("Sumber audio", "Audio source"),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    platformStyle = srNoFontPadding
                                ),
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = when (config.audioMode) {
                                    ScreenRecordAudioMode.OFF -> deckLabel("Video tanpa suara", "Video without audio")
                                    ScreenRecordAudioMode.INTERNAL -> deckLabel("Rekam audio internal game", "Record internal game audio")
                                    ScreenRecordAudioMode.MIC -> deckLabel("Rekam suara dari mikrofon", "Record audio from microphone")
                                    ScreenRecordAudioMode.INTERNAL_AND_MIC -> deckLabel("Gabung audio game dan mikrofon", "Mix game audio and microphone")
                                },
                                style = MaterialTheme.typography.bodySmall.copy(
                                    platformStyle = srNoFontPadding
                                ),
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    DeckConnectedSelector(
                        labels = ScreenRecordAudioMode.entries.map { it.localizedLabel() },
                        selectedIndex = ScreenRecordAudioMode.entries.indexOf(config.audioMode),
                        enabledList = ScreenRecordAudioMode.entries.map { mode ->
                            !locked && (!mode.usesInternal || internalSupported)
                        },
                        height = selectorHeight,
                        onSelect = { idx ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onConfigChange(config.copy(audioMode = ScreenRecordAudioMode.entries[idx]))
                        }
                    )

                    if (!internalSupported) {
                        Text(
                            text = deckLabel(
                                "Audio internal memerlukan Android 10 atau lebih baru",
                                "Internal audio requires Android 10 or newer"
                            ),
                            style = MaterialTheme.typography.bodySmall.copy(
                                platformStyle = srNoFontPadding
                            ),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            RecordGroupHeader(
                icon = Icons.Rounded.Tune,
                title = deckLabel("Pengaturan", "Preferences")
            )

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                RecordToggleRow(
                    icon = Icons.Rounded.Visibility,
                    title = deckLabel("Tutup panel otomatis", "Auto-collapse panel"),
                    subtitle = deckLabel("Sembunyikan panel saat mulai merekam", "Hide panel when recording starts"),
                    checked = config.autoCollapse,
                    shape = deckGroupedShape(0, 2, outerCorner, innerCorner),
                    onCheckedChange = { next ->
                        onConfigChange(config.copy(autoCollapse = next))
                    }
                )

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = deckGroupedShape(1, 2, outerCorner, innerCorner),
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
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(scheme.surfaceContainerHigh),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Folder,
                                contentDescription = null,
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Text(
                                text = deckLabel("Lokasi simpan", "Save location"),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    platformStyle = srNoFontPadding
                                ),
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Movies/LuminaTweaks · MP4 H.264",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    platformStyle = srNoFontPadding
                                ),
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(2.dp))
        }
    }
}

@Composable
private fun RecordHeroCard(
    config: ScreenRecordConfig,
    effectiveFps: Int,
    estMbPerMin: Int,
    isRecording: Boolean,
    isPaused: Boolean,
    isSaving: Boolean,
    elapsedSec: Int,
    outerCorner: Dp,
    compact: Boolean,
    onToggleRecord: () -> Unit,
    onTogglePause: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val haptic = LocalHapticFeedback.current

    val heroBg by animateColorAsState(
        targetValue = when {
            isSaving -> scheme.secondaryContainer
            isRecording && isPaused -> scheme.tertiaryContainer
            isRecording -> scheme.errorContainer
            else -> scheme.surfaceContainerHigh
        },
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "recHeroBg"
    )
    val heroFg by animateColorAsState(
        targetValue = when {
            isSaving -> scheme.onSecondaryContainer
            isRecording && isPaused -> scheme.onTertiaryContainer
            isRecording -> scheme.onErrorContainer
            else -> scheme.onSurface
        },
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "recHeroFg"
    )
    val badgeBg by animateColorAsState(
        targetValue = when {
            isSaving -> scheme.secondary
            isRecording && isPaused -> scheme.tertiary
            isRecording -> scheme.error
            else -> scheme.primaryContainer
        },
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "recBadgeBg"
    )
    val badgeFg by animateColorAsState(
        targetValue = when {
            isSaving -> scheme.onSecondary
            isRecording && isPaused -> scheme.onTertiary
            isRecording -> scheme.onError
            else -> scheme.onPrimaryContainer
        },
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "recBadgeFg"
    )
    val chipBg = if (isRecording || isSaving) {
        heroFg.copy(alpha = 0.12f)
    } else {
        scheme.surfaceContainerHighest
    }
    val chipFg = if (isRecording || isSaving) heroFg else scheme.onSurfaceVariant

    val morphProgress = remember { Animatable(if (isRecording && !isPaused) 1f else 0f) }
    val spinDeg = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isRecording, isPaused) {
        morphProgress.animateTo(
            targetValue = if (isRecording && !isPaused) 1f else 0f,
            animationSpec = motion.defaultSpatialSpec<Float>()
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

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = motion.defaultSpatialSpec<IntSize>()),
        shape = RoundedCornerShape(outerCorner),
        color = heroBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = if (compact) 12.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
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
                    when {
                        isSaving -> CircularProgressIndicator(
                            color = badgeFg,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(20.dp)
                        )
                        isRecording && isPaused -> Icon(
                            imageVector = Icons.Rounded.Pause,
                            contentDescription = null,
                            tint = badgeFg,
                            modifier = Modifier.size(22.dp)
                        )
                        isRecording -> Icon(
                            imageVector = Icons.Rounded.FiberManualRecord,
                            contentDescription = null,
                            tint = badgeFg,
                            modifier = Modifier.size(18.dp)
                        )
                        else -> Icon(
                            imageVector = Icons.Rounded.Videocam,
                            contentDescription = null,
                            tint = badgeFg,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = when {
                            isSaving -> deckLabel("Menyimpan video", "Saving video")
                            isRecording -> formatRecordDuration(elapsedSec)
                            else -> deckLabel("Siap merekam", "Ready to record")
                        },
                        style = (if (isRecording) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium).copy(
                            fontWeight = if (isRecording) FontWeight.ExtraBold else FontWeight.Bold,
                            fontFeatureSettings = if (isRecording) "tnum" else null,
                            platformStyle = srNoFontPadding
                        ),
                        color = heroFg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (isSaving) {
                        Text(
                            text = deckLabel(
                                "Menggabungkan audio dan menyimpan MP4",
                                "Muxing audio and saving MP4"
                            ),
                            style = MaterialTheme.typography.bodySmall.copy(
                                platformStyle = srNoFontPadding
                            ),
                            color = heroFg.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            RecordSpecChip(config.quality.localizedLabel(), chipBg, chipFg)
                            RecordSpecChip("$effectiveFps FPS", chipBg, chipFg)
                            RecordSpecChip(config.audioMode.localizedLabel(), chipBg, chipFg)
                            if (!isRecording) {
                                RecordSpecChip(
                                    deckLabel("~$estMbPerMin MB/mnt", "~$estMbPerMin MB/min"),
                                    chipBg,
                                    chipFg
                                )
                            }
                        }
                    }
                }
            }

            AnimatedContent(
                targetState = Triple(isRecording, isPaused, isSaving),
                transitionSpec = {
                    fadeIn(motion.fastEffectsSpec<Float>()) togetherWith fadeOut(motion.fastEffectsSpec<Float>())
                },
                label = "recHeroActions"
            ) { (rec, paused, saving) ->
                when {
                    saving -> Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 42.dp)
                            .clip(CircleShape)
                            .background(scheme.secondary.copy(alpha = 0.16f))
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = deckLabel("Menyimpan ke galeri...", "Saving to gallery..."),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                platformStyle = srNoFontPadding
                            ),
                            color = scheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    rec -> {
                        val pauseSrc = remember { MutableInteractionSource() }
                        val stopSrc = remember { MutableInteractionSource() }
                        val pauseEndCorner by animateDpAsState(
                            targetValue = if (paused) 22.dp else 6.dp,
                            animationSpec = motion.fastSpatialSpec<Dp>(),
                            label = "recPauseEndCorner"
                        )
                        val pauseBg by animateColorAsState(
                            targetValue = if (paused) scheme.primary else heroFg.copy(alpha = 0.14f),
                            animationSpec = motion.fastEffectsSpec<Color>(),
                            label = "recPauseBg"
                        )
                        val pauseFg by animateColorAsState(
                            targetValue = if (paused) scheme.onPrimary else heroFg,
                            animationSpec = motion.fastEffectsSpec<Color>(),
                            label = "recPauseFg"
                        )
                        val pauseLabel = if (paused) deckLabel("Lanjut", "Resume") else deckLabel("Jeda", "Pause")
                        val stopLabel = deckLabel("Berhenti", "Stop")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 42.dp)
                                    .then(pressScale(pauseSrc, 0.95f))
                                    .clip(
                                        RoundedCornerShape(
                                            topStart = 22.dp,
                                            bottomStart = 22.dp,
                                            topEnd = pauseEndCorner,
                                            bottomEnd = pauseEndCorner
                                        )
                                    )
                                    .background(pauseBg)
                                    .semantics {
                                        role = Role.Button
                                        contentDescription = pauseLabel
                                    }
                                    .clickable(interactionSource = pauseSrc, indication = null) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onTogglePause()
                                    }
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                            ) {
                                Icon(
                                    imageVector = if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                    contentDescription = null,
                                    tint = pauseFg,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = pauseLabel,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        platformStyle = srNoFontPadding
                                    ),
                                    color = pauseFg,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 42.dp)
                                    .then(pressScale(stopSrc, 0.95f))
                                    .clip(
                                        RoundedCornerShape(
                                            topStart = 6.dp,
                                            bottomStart = 6.dp,
                                            topEnd = 22.dp,
                                            bottomEnd = 22.dp
                                        )
                                    )
                                    .background(scheme.error)
                                    .semantics {
                                        role = Role.Button
                                        contentDescription = stopLabel
                                    }
                                    .clickable(interactionSource = stopSrc, indication = null) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onToggleRecord()
                                    }
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Stop,
                                    contentDescription = null,
                                    tint = scheme.onError,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stopLabel,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        platformStyle = srNoFontPadding
                                    ),
                                    color = scheme.onError,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                    else -> {
                        val startSrc = remember { MutableInteractionSource() }
                        val startLabel = deckLabel("Mulai rekam", "Start recording")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 42.dp)
                                .then(pressScale(startSrc, 0.96f))
                                .clip(CircleShape)
                                .background(scheme.primary)
                                .semantics {
                                    role = Role.Button
                                    contentDescription = startLabel
                                }
                                .clickable(interactionSource = startSrc, indication = null) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleRecord()
                                }
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FiberManualRecord,
                                contentDescription = null,
                                tint = scheme.onPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = startLabel,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    platformStyle = srNoFontPadding
                                ),
                                color = scheme.onPrimary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecordGroupHeader(
    icon: ImageVector,
    title: String,
    trailing: String? = null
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
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.SemiBold,
                platformStyle = srNoFontPadding
            ),
            color = scheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (!trailing.isNullOrBlank()) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Medium,
                    platformStyle = srNoFontPadding
                ),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RecordValuePill(
    text: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        shape = CircleShape,
        color = containerColor
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
                platformStyle = srNoFontPadding
            ),
            color = contentColor,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun RecordSpecChip(
    text: String,
    containerColor: Color,
    contentColor: Color
) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(containerColor)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
                platformStyle = srNoFontPadding
            ),
            color = contentColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun RecordToggleRow(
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
        targetValue = if (checked) scheme.primary else scheme.surfaceContainerHigh,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "recToggleBadgeBg"
    )
    val badgeFg by animateColorAsState(
        targetValue = if (checked) scheme.onPrimary else scheme.onSurfaceVariant,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "recToggleBadgeFg"
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = scheme.surfaceContainer
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp)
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
                .padding(horizontal = 12.dp, vertical = 8.dp),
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
                        platformStyle = srNoFontPadding
                    ),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        platformStyle = srNoFontPadding
                    ),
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
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "floatRecBg"
    )
    val contentFg by animateColorAsState(
        targetValue = if (isPaused) scheme.onTertiaryContainer else scheme.onErrorContainer,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "floatRecFg"
    )
    val pauseBg by animateColorAsState(
        targetValue = if (isPaused) scheme.primary else scheme.onErrorContainer.copy(alpha = 0.14f),
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "floatRecPauseBg"
    )
    val pauseFg by animateColorAsState(
        targetValue = if (isPaused) scheme.onPrimary else scheme.onErrorContainer,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "floatRecPauseFg"
    )
    val pauseCorner by animateDpAsState(
        targetValue = if (isPaused) 13.dp else 9.dp,
        animationSpec = motion.fastSpatialSpec<Dp>(),
        label = "floatRecPauseCorner"
    )
    val pulseAlpha = if (isPaused) {
        0.55f
    } else {
        val alpha by rememberInfiniteTransition(label = "floatRecPulse").animateFloat(
            initialValue = 1f,
            targetValue = 0.28f,
            animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
            label = "floatRecPulseAlpha"
        )
        alpha
    }
    val pauseDesc = if (isPaused) {
        deckLabel("Lanjutkan rekaman", "Resume recording")
    } else {
        deckLabel("Jeda rekaman", "Pause recording")
    }
    val stopDesc = deckLabel("Hentikan rekaman", "Stop recording")

    Surface(
        modifier = modifier
            .height(34.dp)
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onDrag(dragAmount.x, dragAmount.y)
                }
            },
        shape = CircleShape,
        color = containerBg,
        contentColor = contentFg,
        tonalElevation = 0.dp,
        shadowElevation = 4.dp
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .graphicsLayer { alpha = pulseAlpha }
                    .clip(CircleShape)
                    .background(if (isPaused) scheme.tertiary else scheme.error)
            )

            Text(
                text = formatRecordDuration(elapsedSec),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                    platformStyle = srNoFontPadding
                ),
                color = contentFg,
                maxLines = 1,
                softWrap = false
            )

            Box(
                modifier = Modifier
                    .size(26.dp)
                    .then(pressScale(pauseSrc, 0.88f))
                    .clip(RoundedCornerShape(pauseCorner))
                    .background(pauseBg)
                    .semantics {
                        role = Role.Button
                        contentDescription = pauseDesc
                    }
                    .clickable(interactionSource = pauseSrc, indication = null) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onTogglePause()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    contentDescription = null,
                    tint = pauseFg,
                    modifier = Modifier.size(15.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(26.dp)
                    .then(pressScale(stopSrc, 0.88f))
                    .clip(CircleShape)
                    .background(scheme.error)
                    .semantics {
                        role = Role.Button
                        contentDescription = stopDesc
                    }
                    .clickable(interactionSource = stopSrc, indication = null) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onStop()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Stop,
                    contentDescription = null,
                    tint = scheme.onError,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

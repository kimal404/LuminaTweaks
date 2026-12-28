@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.luminatweaks.ui.screen

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.net.Uri
import android.os.BatteryManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Deblur
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Gradient
import androidx.compose.material.icons.rounded.Height
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luminatweaks.R
import com.luminatweaks.data.DaemonManager
import com.luminatweaks.ui.component.pressScale
import com.luminatweaks.ui.theme.AnimatedGifView
import com.luminatweaks.ui.theme.ArtworkBannerStyle
import com.luminatweaks.ui.theme.ArtworkMediaSource
import com.luminatweaks.ui.theme.FullBleedArtworkLayer
import com.luminatweaks.ui.theme.LoopingVideoView
import com.luminatweaks.ui.theme.LuminaArtworkManager
import com.luminatweaks.ui.theme.LuminaArtworkState
import com.luminatweaks.ui.theme.computeFullBleedPanRange
import com.luminatweaks.util.DeviceUtil
import java.io.File
import java.util.Locale
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class FloatingEditorTool {
    Clip,
    Opacity,
    Fade,
    Height,
    Blur
}

private fun formatClipSeconds(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1000L).toInt()
    val min = totalSec / 60
    val sec = totalSec % 60
    return String.format(Locale.US, "%02d:%02d", min, sec)
}

@Composable
fun HeaderArtworkEditorOverlay(
    sourceUri: Uri?,
    initialState: LuminaArtworkState,
    onDismiss: () -> Unit,
    onApplied: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme

    val isVideoSource = remember(sourceUri, initialState.isVideo) {
        if (sourceUri != null) {
            LuminaArtworkManager.isVideoUri(context, sourceUri)
        } else {
            initialState.isVideo
        }
    }

    val isGifSource = remember(sourceUri, initialState.isGif, isVideoSource) {
        if (isVideoSource) {
            false
        } else if (sourceUri != null) {
            LuminaArtworkManager.isGifUri(context, sourceUri)
        } else {
            initialState.isGif
        }
    }

    var staticBitmap by remember(sourceUri) { mutableStateOf<Bitmap?>(null) }
    var existingMediaFile by remember(sourceUri) { mutableStateOf<File?>(null) }
    var mediaWidth by remember(sourceUri) { mutableIntStateOf(1) }
    var mediaHeight by remember(sourceUri) { mutableIntStateOf(1) }
    var videoDurationMs by remember(sourceUri) { mutableLongStateOf(0L) }
    var trimStartMs by remember(sourceUri) { mutableLongStateOf(0L) }
    var trimEndMs by remember(sourceUri) { mutableLongStateOf(0L) }
    var videoAudioEnabled by remember(sourceUri) {
        mutableStateOf(if (sourceUri == null) initialState.videoAudioEnabled else false)
    }
    var isVideoPlaying by remember(sourceUri) { mutableStateOf(true) }
    var seekPreviewMs by remember(sourceUri) { mutableStateOf<Long?>(null) }

    var isLoading by remember(sourceUri) { mutableStateOf(true) }
    var isSaving by remember(sourceUri) { mutableStateOf(false) }

    var bannerStyle by remember { mutableStateOf(initialState.bannerStyle) }
    var rotationDegrees by remember { mutableIntStateOf(if (sourceUri == null) initialState.rotationDegrees else 0) }
    var flipHorizontal by remember { mutableStateOf(if (sourceUri == null) initialState.flipHorizontal else false) }
    var flipVertical by remember { mutableStateOf(if (sourceUri == null) initialState.flipVertical else false) }

    var offsetX by remember { mutableFloatStateOf(if (sourceUri == null) initialState.offsetX else 0f) }
    var offsetY by remember { mutableFloatStateOf(if (sourceUri == null) initialState.offsetY else 0f) }
    var zoom by remember { mutableFloatStateOf(if (sourceUri == null) initialState.zoom else LuminaArtworkManager.DEFAULT_ZOOM) }
    var alpha by remember { mutableFloatStateOf(initialState.alpha) }
    var bannerHeightDp by remember { mutableFloatStateOf(initialState.bannerHeightDp) }
    var fadeStrength by remember { mutableFloatStateOf(initialState.fadeStrength) }
    var blurDp by remember { mutableFloatStateOf(initialState.blurDp) }

    val availableTools = remember(isVideoSource, bannerStyle) {
        buildList {
            if (isVideoSource) add(FloatingEditorTool.Clip)
            add(FloatingEditorTool.Opacity)
            if (bannerStyle == ArtworkBannerStyle.Backdrop) add(FloatingEditorTool.Fade)
            add(FloatingEditorTool.Height)
            add(FloatingEditorTool.Blur)
        }
    }
    var activeTool by remember(isVideoSource) {
        mutableStateOf(if (isVideoSource) FloatingEditorTool.Clip else FloatingEditorTool.Opacity)
    }

    LaunchedEffect(availableTools) {
        if (activeTool !in availableTools) {
            activeTool = availableTools.first()
        }
    }

    LaunchedEffect(sourceUri, isVideoSource, isGifSource) {
        isLoading = true
        when {
            isVideoSource -> {
                val meta = withContext(Dispatchers.IO) {
                    LuminaArtworkManager.probeVideoMetadata(context, sourceUri)
                }
                mediaWidth = meta.width
                mediaHeight = meta.height
                videoDurationMs = meta.durationMs
                val defaultEnd = meta.durationMs.coerceAtMost(LuminaArtworkManager.MAX_VIDEO_DURATION_MS)
                if (sourceUri == null && initialState.videoTrimEndMs > initialState.videoTrimStartMs) {
                    trimStartMs = initialState.videoTrimStartMs.coerceIn(0L, meta.durationMs)
                    trimEndMs = initialState.videoTrimEndMs.coerceIn(
                        (trimStartMs + LuminaArtworkManager.MIN_VIDEO_DURATION_MS).coerceAtMost(meta.durationMs),
                        (trimStartMs + LuminaArtworkManager.MAX_VIDEO_DURATION_MS).coerceAtMost(meta.durationMs)
                    )
                } else {
                    trimStartMs = 0L
                    trimEndMs = defaultEnd
                }
                existingMediaFile = if (sourceUri == null) LuminaArtworkManager.activeArtworkFile(context) else null
                isLoading = false
            }
            isGifSource -> {
                val dims = withContext(Dispatchers.IO) {
                    LuminaArtworkManager.probeGifDimensions(context, sourceUri)
                }
                mediaWidth = dims.width
                mediaHeight = dims.height
                existingMediaFile = if (sourceUri == null) LuminaArtworkManager.activeArtworkFile(context) else null
                isLoading = false
            }
            else -> {
                val decoded = withContext(Dispatchers.IO) {
                    LuminaArtworkManager.decodeSourceBitmap(context, sourceUri)
                }
                if (decoded == null) {
                    onDismiss()
                } else {
                    staticBitmap = decoded
                    mediaWidth = decoded.width
                    mediaHeight = decoded.height
                    isLoading = false
                }
            }
        }
    }

    val previewMedia = remember(staticBitmap) {
        staticBitmap?.let { ArtworkMediaSource.StaticBitmap(it.asImageBitmap()) }
    }

    var previewProfile by remember { mutableStateOf("Balanced") }
    var previewPid by remember { mutableStateOf<String?>(null) }
    var previewTemp by remember { mutableStateOf(DeviceUtil.getBatteryTemperature(context)) }
    val previewTelemetry = remember { readEditorPreviewTelemetry(context) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val profile = runCatching { DaemonManager.readCurrentProfile() }.getOrNull()
            val status = runCatching { DaemonManager.getStatus() }.getOrNull()
            val temp = runCatching { DeviceUtil.getBatteryTemperature(context) }.getOrNull()
            withContext(Dispatchers.Main) {
                if (!profile.isNullOrBlank()) {
                    previewProfile = profile
                } else if (!status?.profile.isNullOrBlank()) {
                    previewProfile = status!!.profile
                }
                previewPid = status?.pid
                if (!temp.isNullOrBlank()) {
                    previewTemp = temp
                }
            }
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = scheme.background
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularWavyProgressIndicator(
                        modifier = Modifier.size(42.dp),
                        color = scheme.primary
                    )
                }
            } else {
                val surfaceColor = scheme.background
                val isDark = surfaceColor.luminance() < 0.5f
                val backdropAlpha = if (isDark) alpha * 0.88f else alpha
                val cardAlpha = alpha.coerceIn(0.15f, 1f)

                if (bannerStyle == ArtworkBannerStyle.Backdrop) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        EditorInteractiveArtworkBox(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(bannerHeightDp.dp)
                                .align(Alignment.TopCenter)
                                .clipToBounds(),
                            isVideoSource = isVideoSource,
                            isGifSource = isGifSource,
                            existingMediaFile = existingMediaFile,
                            sourceUri = sourceUri,
                            previewMedia = previewMedia,
                            mediaWidth = mediaWidth,
                            mediaHeight = mediaHeight,
                            trimStartMs = trimStartMs,
                            trimEndMs = trimEndMs,
                            videoAudioEnabled = videoAudioEnabled,
                            isVideoPlaying = isVideoPlaying,
                            seekPreviewMs = seekPreviewMs,
                            effectiveAlpha = backdropAlpha,
                            offsetX = offsetX,
                            offsetY = offsetY,
                            zoom = zoom,
                            rotationDegrees = rotationDegrees,
                            flipHorizontal = flipHorizontal,
                            flipVertical = flipVertical,
                            blurDp = blurDp,
                            fadeStrength = fadeStrength,
                            surfaceColor = surfaceColor,
                            showFade = true,
                            onTransform = { nextX, nextY, nextZoom ->
                                offsetX = nextX
                                offsetY = nextY
                                zoom = nextZoom
                            }
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "LuminaTweaks",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = scheme.onSurface
                                )
                                Icon(
                                    imageVector = Icons.Filled.PowerSettingsNew,
                                    contentDescription = null,
                                    tint = scheme.onSurface,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            EditorHomePreviewCards(
                                daemonPid = previewPid,
                                profileName = previewProfile,
                                batteryTemp = previewTemp,
                                telemetry = previewTelemetry,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                            )
                        }
                    }
                } else {
                    val cardHeight = (bannerHeightDp * 0.68f).coerceIn(132f, 248f).dp
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "LuminaTweaks",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = scheme.onSurface
                            )
                            Icon(
                                imageVector = Icons.Filled.PowerSettingsNew,
                                contentDescription = null,
                                tint = scheme.onSurface,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        EditorInteractiveArtworkBox(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .height(cardHeight)
                                .clip(RoundedCornerShape(26.dp))
                                .background(scheme.surfaceContainerLow)
                                .clipToBounds(),
                            isVideoSource = isVideoSource,
                            isGifSource = isGifSource,
                            existingMediaFile = existingMediaFile,
                            sourceUri = sourceUri,
                            previewMedia = previewMedia,
                            mediaWidth = mediaWidth,
                            mediaHeight = mediaHeight,
                            trimStartMs = trimStartMs,
                            trimEndMs = trimEndMs,
                            videoAudioEnabled = videoAudioEnabled,
                            isVideoPlaying = isVideoPlaying,
                            seekPreviewMs = seekPreviewMs,
                            effectiveAlpha = cardAlpha,
                            offsetX = offsetX,
                            offsetY = offsetY,
                            zoom = zoom,
                            rotationDegrees = rotationDegrees,
                            flipHorizontal = flipHorizontal,
                            flipVertical = flipVertical,
                            blurDp = blurDp,
                            fadeStrength = fadeStrength,
                            surfaceColor = surfaceColor,
                            showFade = false,
                            onTransform = { nextX, nextY, nextZoom ->
                                offsetX = nextX
                                offsetY = nextY
                                zoom = nextZoom
                            }
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        EditorHomePreviewCards(
                            daemonPid = previewPid,
                            profileName = previewProfile,
                            batteryTemp = previewTemp,
                            telemetry = previewTelemetry,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(scheme.surfaceContainerLow)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
                ) {
                    ArtworkBannerStyle.entries.forEachIndexed { index, style ->
                        val styleSource = remember { MutableInteractionSource() }
                        val stylePress = pressScale(styleSource, 0.96f)
                        ToggleButton(
                            checked = bannerStyle == style,
                            onCheckedChange = { checked ->
                                if (checked && bannerStyle != style) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    bannerStyle = style
                                    if (style == ArtworkBannerStyle.Card && alpha <= 0.62f) {
                                        alpha = 1.0f
                                    } else if (style == ArtworkBannerStyle.Backdrop && alpha > 0.92f) {
                                        alpha = LuminaArtworkManager.DEFAULT_ALPHA
                                    }
                                }
                            },
                            interactionSource = styleSource,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .then(stylePress)
                                .semantics { role = Role.RadioButton },
                            shapes = when (index) {
                                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                else -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            }
                        ) {
                            Text(
                                text = stringResource(
                                    if (style == ArtworkBannerStyle.Backdrop) {
                                        R.string.artwork_style_backdrop
                                    } else {
                                        R.string.artwork_style_card
                                    }
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompactTransformChip(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.RotateRight,
                        label = stringResource(R.string.artwork_action_rotate),
                        active = rotationDegrees != 0,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            rotationDegrees = (rotationDegrees + 90) % 360
                        }
                    )
                    CompactTransformChip(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.Flip,
                        label = stringResource(R.string.artwork_action_flip_h),
                        active = flipHorizontal,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            flipHorizontal = !flipHorizontal
                        }
                    )
                    CompactTransformChip(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.Flip,
                        iconRotation = 90f,
                        label = stringResource(R.string.artwork_action_flip_v),
                        active = flipVertical,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            flipVertical = !flipVertical
                        }
                    )
                    CompactTransformChip(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Filled.Restore,
                        label = stringResource(R.string.action_reset),
                        active = false,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            rotationDegrees = 0
                            flipHorizontal = false
                            flipVertical = false
                            offsetX = 0f
                            offsetY = 0f
                            zoom = LuminaArtworkManager.DEFAULT_ZOOM
                            alpha = if (bannerStyle == ArtworkBannerStyle.Card) {
                                1.0f
                            } else {
                                LuminaArtworkManager.DEFAULT_ALPHA
                            }
                            bannerHeightDp = LuminaArtworkManager.DEFAULT_HEIGHT_DP
                            fadeStrength = LuminaArtworkManager.DEFAULT_FADE
                            blurDp = 0f
                            if (isVideoSource) {
                                trimStartMs = 0L
                                trimEndMs = videoDurationMs.coerceAtMost(LuminaArtworkManager.MAX_VIDEO_DURATION_MS)
                                videoAudioEnabled = false
                                isVideoPlaying = true
                                seekPreviewMs = 0L
                            }
                        }
                    )
                }

                AnimatedContent(
                    targetState = activeTool,
                    transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
                    label = "floatingEditorSlider"
                ) { tool ->
                    when (tool) {
                        FloatingEditorTool.Clip -> VideoClipTrimPanel(
                            totalDurationMs = videoDurationMs,
                            trimStartMs = trimStartMs,
                            trimEndMs = trimEndMs,
                            isPlaying = isVideoPlaying,
                            audioEnabled = videoAudioEnabled,
                            onTogglePlay = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (!isVideoPlaying) {
                                    seekPreviewMs = null
                                }
                                isVideoPlaying = !isVideoPlaying
                            },
                            onToggleAudio = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                videoAudioEnabled = !videoAudioEnabled
                            },
                            onRangeChange = { newStart, newEnd ->
                                val movedStart = newStart != trimStartMs
                                trimStartMs = newStart
                                trimEndMs = newEnd
                                isVideoPlaying = false
                                seekPreviewMs = if (movedStart) newStart else newEnd
                            },
                            onRangeFinish = {
                                seekPreviewMs = trimStartMs
                                isVideoPlaying = true
                            }
                        )
                        FloatingEditorTool.Opacity -> FloatingSliderRow(
                            label = stringResource(R.string.artwork_tool_opacity),
                            valueText = "${(alpha * 100f).roundToInt()}%",
                            value = alpha,
                            range = LuminaArtworkManager.MIN_ALPHA..LuminaArtworkManager.MAX_ALPHA,
                            onValueChange = { alpha = it }
                        )
                        FloatingEditorTool.Fade -> FloatingSliderRow(
                            label = stringResource(R.string.artwork_tool_fade_bottom),
                            valueText = "${(fadeStrength * 100f).roundToInt()}%",
                            value = fadeStrength,
                            range = LuminaArtworkManager.MIN_FADE..LuminaArtworkManager.MAX_FADE,
                            onValueChange = { fadeStrength = it }
                        )
                        FloatingEditorTool.Height -> {
                            val displayedDp = if (bannerStyle == ArtworkBannerStyle.Card) {
                                (bannerHeightDp * 0.68f).coerceIn(132f, 248f).roundToInt()
                            } else {
                                bannerHeightDp.roundToInt()
                            }
                            FloatingSliderRow(
                                label = stringResource(R.string.artwork_tool_header_height),
                                valueText = "$displayedDp dp",
                                value = bannerHeightDp,
                                range = LuminaArtworkManager.MIN_HEIGHT_DP..LuminaArtworkManager.MAX_HEIGHT_DP,
                                onValueChange = { bannerHeightDp = it }
                            )
                        }
                        FloatingEditorTool.Blur -> FloatingSliderRow(
                            label = stringResource(R.string.artwork_tool_blur),
                            valueText = "${blurDp.roundToInt()} dp",
                            value = blurDp,
                            range = LuminaArtworkManager.MIN_BLUR_DP..LuminaArtworkManager.MAX_BLUR_DP,
                            onValueChange = { blurDp = it }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
                ) {
                    availableTools.forEachIndexed { index, tool ->
                        val tabSource = remember { MutableInteractionSource() }
                        val tabPress = pressScale(tabSource, 0.95f)
                        val toolIcon = when (tool) {
                            FloatingEditorTool.Clip -> Icons.Rounded.ContentCut
                            FloatingEditorTool.Opacity -> Icons.Rounded.Contrast
                            FloatingEditorTool.Fade -> Icons.Rounded.Gradient
                            FloatingEditorTool.Height -> Icons.Rounded.Height
                            FloatingEditorTool.Blur -> Icons.Rounded.Deblur
                        }
                        val toolLabel = stringResource(
                            when (tool) {
                                FloatingEditorTool.Clip -> R.string.artwork_tool_clip
                                FloatingEditorTool.Opacity -> R.string.artwork_tool_opacity
                                FloatingEditorTool.Fade -> R.string.artwork_tool_fade
                                FloatingEditorTool.Height -> R.string.artwork_tool_height
                                FloatingEditorTool.Blur -> R.string.artwork_tool_blur
                            }
                        )

                        ToggleButton(
                            checked = activeTool == tool,
                            onCheckedChange = { checked ->
                                if (checked && activeTool != tool) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    activeTool = tool
                                }
                            },
                            interactionSource = tabSource,
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .then(tabPress)
                                .semantics { role = Role.RadioButton },
                            shapes = when (index) {
                                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                availableTools.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                            }
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = toolIcon,
                                    contentDescription = toolLabel,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = toolLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val cancelSource = remember { MutableInteractionSource() }
                    val cancelPress = pressScale(cancelSource, 0.96f)
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .then(cancelPress)
                            .clip(CircleShape)
                            .background(scheme.surfaceContainerHighest)
                            .clickable(
                                interactionSource = cancelSource,
                                indication = null,
                                enabled = !isSaving,
                                onClick = onDismiss
                            ),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            tint = scheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_cancel),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onSurface
                        )
                    }

                    val applySource = remember { MutableInteractionSource() }
                    val applyPress = pressScale(applySource, 0.96f)
                    Row(
                        modifier = Modifier
                            .weight(1.2f)
                            .height(44.dp)
                            .then(applyPress)
                            .clip(CircleShape)
                            .background(scheme.primary)
                            .clickable(
                                interactionSource = applySource,
                                indication = null,
                                enabled = !isLoading && !isSaving
                            ) {
                                if (isSaving) return@clickable
                                isSaving = true
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                scope.launch {
                                    val ok = withContext(Dispatchers.IO) {
                                        when {
                                            isVideoSource -> LuminaArtworkManager.saveEditedVideoArtwork(
                                                context = context,
                                                sourceUri = sourceUri,
                                                trimStartMs = trimStartMs,
                                                trimEndMs = trimEndMs,
                                                durationMs = videoDurationMs,
                                                audioEnabled = videoAudioEnabled,
                                                offsetX = offsetX,
                                                offsetY = offsetY,
                                                zoom = zoom,
                                                rotationDegrees = rotationDegrees,
                                                flipHorizontal = flipHorizontal,
                                                flipVertical = flipVertical,
                                                alpha = alpha,
                                                bannerHeightDp = bannerHeightDp,
                                                fadeStrength = fadeStrength,
                                                blurDp = blurDp,
                                                bannerStyle = bannerStyle
                                            )
                                            isGifSource -> LuminaArtworkManager.saveEditedGifArtwork(
                                                context = context,
                                                sourceUri = sourceUri,
                                                offsetX = offsetX,
                                                offsetY = offsetY,
                                                zoom = zoom,
                                                rotationDegrees = rotationDegrees,
                                                flipHorizontal = flipHorizontal,
                                                flipVertical = flipVertical,
                                                alpha = alpha,
                                                bannerHeightDp = bannerHeightDp,
                                                fadeStrength = fadeStrength,
                                                blurDp = blurDp,
                                                bannerStyle = bannerStyle
                                            )
                                            else -> {
                                                val bmp = staticBitmap ?: return@withContext false
                                                LuminaArtworkManager.saveEditedStaticArtwork(
                                                    context = context,
                                                    bitmap = bmp,
                                                    offsetX = offsetX,
                                                    offsetY = offsetY,
                                                    zoom = zoom,
                                                    rotationDegrees = rotationDegrees,
                                                    flipHorizontal = flipHorizontal,
                                                    flipVertical = flipVertical,
                                                    alpha = alpha,
                                                    bannerHeightDp = bannerHeightDp,
                                                    fadeStrength = fadeStrength,
                                                    blurDp = blurDp,
                                                    bannerStyle = bannerStyle
                                                )
                                            }
                                        }
                                    }
                                    isSaving = false
                                    if (ok) onApplied() else onDismiss()
                                }
                            },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = scheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.artwork_action_apply),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = scheme.onPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorInteractiveArtworkBox(
    modifier: Modifier,
    isVideoSource: Boolean,
    isGifSource: Boolean,
    existingMediaFile: File?,
    sourceUri: Uri?,
    previewMedia: ArtworkMediaSource?,
    mediaWidth: Int,
    mediaHeight: Int,
    trimStartMs: Long,
    trimEndMs: Long,
    videoAudioEnabled: Boolean,
    isVideoPlaying: Boolean,
    seekPreviewMs: Long?,
    effectiveAlpha: Float,
    offsetX: Float,
    offsetY: Float,
    zoom: Float,
    rotationDegrees: Int,
    flipHorizontal: Boolean,
    flipVertical: Boolean,
    blurDp: Float,
    fadeStrength: Float,
    surfaceColor: Color,
    showFade: Boolean,
    onTransform: (Float, Float, Float) -> Unit
) {
    val density = LocalDensity.current
    val curX by rememberUpdatedState(offsetX)
    val curY by rememberUpdatedState(offsetY)
    val curZoom by rememberUpdatedState(zoom)
    val curRot by rememberUpdatedState(rotationDegrees)
    val curMediaW by rememberUpdatedState(mediaWidth)
    val curMediaH by rememberUpdatedState(mediaHeight)
    val curOnTransform by rememberUpdatedState(onTransform)

    val fade = fadeStrength.coerceIn(0.2f, 1.0f)
    val clearStop = (0.48f - fade * 0.28f).coerceIn(0.15f, 0.45f)
    val midStop = (0.78f - fade * 0.20f).coerceIn(clearStop + 0.12f, 0.76f)
    val endStop = (0.98f - fade * 0.10f).coerceIn(midStop + 0.10f, 0.98f)

    BoxWithConstraints(modifier = modifier) {
        val boxW = with(density) { maxWidth.toPx() }
        val boxH = with(density) { maxHeight.toPx() }
        val curBoxW by rememberUpdatedState(boxW)
        val curBoxH by rememberUpdatedState(boxH)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoomChange, _ ->
                        val nextZoom = (curZoom * zoomChange).coerceIn(
                            LuminaArtworkManager.MIN_ZOOM,
                            LuminaArtworkManager.MAX_ZOOM
                        )
                        val (maxPanX, maxPanY) = computeFullBleedPanRange(
                            containerWidthPx = curBoxW,
                            containerHeightPx = curBoxH,
                            mediaWidth = curMediaW,
                            mediaHeight = curMediaH,
                            rotationDegrees = curRot,
                            zoom = nextZoom
                        )
                        val nextX = if (maxPanX > 1f) {
                            (curX + pan.x / maxPanX).coerceIn(-1f, 1f)
                        } else {
                            0f
                        }
                        val nextY = if (maxPanY > 1f) {
                            (curY + pan.y / maxPanY).coerceIn(-1f, 1f)
                        } else {
                            0f
                        }
                        curOnTransform(nextX, nextY, nextZoom)
                    }
                }
        ) {
            val (maxPanX, maxPanY) = remember(boxW, boxH, mediaWidth, mediaHeight, rotationDegrees, zoom) {
                computeFullBleedPanRange(
                    containerWidthPx = boxW,
                    containerHeightPx = boxH,
                    mediaWidth = mediaWidth,
                    mediaHeight = mediaHeight,
                    rotationDegrees = rotationDegrees,
                    zoom = zoom
                )
            }
            val rotated = (rotationDegrees % 180) != 0
            val baseExtraScale = if (rotated && boxW > 0f && boxH > 0f && mediaWidth > 0 && mediaHeight > 0) {
                val origAspect = mediaWidth.toFloat() / mediaHeight.toFloat()
                val rotAspect = mediaHeight.toFloat() / mediaWidth.toFloat()
                val boxAspect = boxW / boxH
                val origW = if (origAspect > boxAspect) boxH * origAspect else boxW
                val origH = if (origAspect > boxAspect) boxH else boxW / origAspect
                val targetW = if (rotAspect > boxAspect) boxH * rotAspect else boxW
                val targetH = if (rotAspect > boxAspect) boxH else boxW / rotAspect
                maxOf(targetW / origH, targetH / origW).coerceAtLeast(1f)
            } else {
                1f
            }

            val mediaTransformModifier = Modifier
                .fillMaxSize()
                .then(if (blurDp > 0.5f) Modifier.blur(blurDp.dp) else Modifier)
                .graphicsLayer {
                    val totalScale = zoom * baseExtraScale
                    scaleX = if (flipHorizontal) -totalScale else totalScale
                    scaleY = if (flipVertical) -totalScale else totalScale
                    rotationZ = rotationDegrees.toFloat()
                    translationX = offsetX * maxPanX
                    translationY = offsetY * maxPanY
                    this.alpha = effectiveAlpha
                }

            when {
                isVideoSource -> {
                    LoopingVideoView(
                        file = existingMediaFile,
                        uri = sourceUri,
                        videoWidth = mediaWidth,
                        videoHeight = mediaHeight,
                        trimStartMs = trimStartMs,
                        trimEndMs = trimEndMs,
                        audioEnabled = videoAudioEnabled,
                        isPlaying = isVideoPlaying,
                        seekPreviewMs = seekPreviewMs,
                        modifier = mediaTransformModifier
                    )
                }
                isGifSource -> {
                    AnimatedGifView(
                        file = existingMediaFile,
                        uri = sourceUri,
                        isPlaying = true,
                        modifier = mediaTransformModifier
                    )
                }
                previewMedia != null -> {
                    FullBleedArtworkLayer(
                        media = previewMedia,
                        effectiveAlpha = effectiveAlpha,
                        offsetX = offsetX,
                        offsetY = offsetY,
                        zoom = zoom,
                        rotationDegrees = rotationDegrees,
                        flipHorizontal = flipHorizontal,
                        flipVertical = flipVertical,
                        blurDp = blurDp,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            if (showFade) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to surfaceColor.copy(alpha = 0.32f),
                                clearStop to Color.Transparent,
                                midStop to surfaceColor.copy(alpha = 0.58f),
                                endStop to surfaceColor.copy(alpha = 0.94f),
                                1.0f to surfaceColor
                            )
                        )
                )
            }
        }
    }
}

private data class EditorPreviewTelemetry(
    val ramUsedGb: Float,
    val ramTotalGb: Float,
    val ramPercent: Float,
    val batteryPercent: Int,
    val batteryVoltageV: Float,
    val isCharging: Boolean
)

private fun readEditorPreviewTelemetry(context: Context): EditorPreviewTelemetry {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val memInfo = ActivityManager.MemoryInfo()
    am?.getMemoryInfo(memInfo)
    val totalBytes = memInfo.totalMem.coerceAtLeast(1L)
    val availBytes = memInfo.availMem.coerceIn(0L, totalBytes)
    val usedBytes = totalBytes - availBytes
    val bytesPerGb = 1024f * 1024f * 1024f
    val ramTotalGb = totalBytes / bytesPerGb
    val ramUsedGb = usedBytes / bytesPerGb
    val ramPercent = (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)

    val batteryIntent = runCatching {
        context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }.getOrNull()
    val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val batteryPercent = if (level >= 0 && scale > 0) {
        ((level * 100f) / scale.toFloat()).toInt().coerceIn(0, 100)
    } else {
        80
    }
    val voltageMv = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
    val batteryVoltageV = if (voltageMv > 100) voltageMv / 1000f else voltageMv.toFloat()
    val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
        status == BatteryManager.BATTERY_STATUS_FULL

    return EditorPreviewTelemetry(
        ramUsedGb = ramUsedGb,
        ramTotalGb = ramTotalGb,
        ramPercent = ramPercent,
        batteryPercent = batteryPercent,
        batteryVoltageV = batteryVoltageV,
        isCharging = isCharging
    )
}

@Composable
private fun EditorHomePreviewCards(
    daemonPid: String?,
    profileName: String,
    batteryTemp: String,
    telemetry: EditorPreviewTelemetry,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val cleanPid = daemonPid?.takeIf { it.all(Char::isDigit) }
    val statusSubtitle = if (cleanPid != null) "PID: $cleanPid" else stringResource(R.string.artwork_preview_service_active)

    val tempCelsius = remember(batteryTemp) {
        val normalized = batteryTemp.replace(',', '.')
        Regex("-?\\d+(\\.\\d+)?").find(normalized)?.value?.toFloatOrNull() ?: 35f
    }
    val tempProgress = ((tempCelsius - 25f) / 25f).coerceIn(0.08f, 1f)
    val thermalAccent = when {
        tempCelsius >= 44f -> scheme.error
        tempCelsius >= 40f -> scheme.tertiary
        else -> scheme.primary
    }
    val thermalStateLabel = stringResource(
        when {
            tempCelsius >= 44f -> R.string.artwork_preview_temp_high
            tempCelsius >= 40f -> R.string.artwork_preview_temp_warm
            else -> R.string.artwork_preview_temp_normal
        }
    )

    val ramValueText = remember(telemetry.ramUsedGb, telemetry.ramTotalGb) {
        String.format(Locale.US, "%.1f / %.1f GB", telemetry.ramUsedGb, telemetry.ramTotalGb)
    }
    val usedPct = (telemetry.ramPercent * 100f).toInt().coerceIn(0, 100)
    val batteryAccent = when {
        telemetry.isCharging -> scheme.tertiary
        telemetry.batteryPercent <= 20 -> scheme.error
        else -> scheme.secondary
    }
    val chargingLabel = stringResource(R.string.artwork_preview_charging)
    val dischargingLabel = stringResource(R.string.artwork_preview_discharging)
    val batteryMeta = remember(telemetry.isCharging, telemetry.batteryVoltageV, chargingLabel, dischargingLabel) {
        when {
            telemetry.batteryVoltageV > 0f -> String.format(Locale.US, "%.2f V", telemetry.batteryVoltageV)
            telemetry.isCharging -> chargingLabel
            else -> dischargingLabel
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(scheme.primaryContainer.copy(alpha = 0.88f))
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(scheme.onPrimaryContainer.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = scheme.onPrimaryContainer,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "ALIVE",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Black,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = scheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = statusSubtitle,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Medium,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = scheme.onPrimaryContainer.copy(alpha = 0.80f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(scheme.onPrimaryContainer.copy(alpha = 0.14f))
                    .padding(horizontal = 11.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Speed,
                    contentDescription = null,
                    tint = scheme.onPrimaryContainer,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = profileName,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = scheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp, bottomStart = 4.dp, bottomEnd = 4.dp))
                    .background(scheme.surfaceContainerLow.copy(alpha = 0.88f))
                    .padding(horizontal = 16.dp, vertical = 13.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(thermalAccent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Thermostat,
                            contentDescription = null,
                            tint = thermalAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.home_temp_label),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            ),
                            color = scheme.onSurface,
                            maxLines = 1
                        )
                        Text(
                            text = thermalStateLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            ),
                            color = thermalAccent,
                            maxLines = 1
                        )
                    }

                    Text(
                        text = batteryTemp,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Black,
                            letterSpacing = (-0.5).sp
                        ),
                        color = scheme.onSurface,
                        maxLines = 1
                    )
                }

                EditorWavyThermalBar(
                    progress = tempProgress,
                    activeColor = thermalAccent,
                    trackColor = thermalAccent.copy(alpha = 0.2f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(9.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 26.dp, bottomEnd = 4.dp))
                        .background(scheme.surfaceContainerLow.copy(alpha = 0.88f))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Memory,
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "RAM",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                                ),
                                color = scheme.primary,
                                maxLines = 1
                            )
                        }
                        Text(
                            text = "$usedPct%",
                            style = MaterialTheme.typography.labelSmall.copy(
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            ),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }

                    Text(
                        text = ramValueText,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = scheme.onSurface,
                        maxLines = 1
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(scheme.primary.copy(alpha = 0.16f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(telemetry.ramPercent.coerceIn(0.05f, 1f))
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(scheme.primary)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 4.dp, bottomEnd = 26.dp))
                        .background(scheme.surfaceContainerLow.copy(alpha = 0.88f))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (telemetry.isCharging) {
                                    Icons.Rounded.BatteryChargingFull
                                } else {
                                    Icons.Rounded.BatteryStd
                                },
                                contentDescription = null,
                                tint = batteryAccent,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = stringResource(R.string.battery_title),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                                ),
                                color = batteryAccent,
                                maxLines = 1
                            )
                        }
                        Text(
                            text = batteryMeta,
                            style = MaterialTheme.typography.labelSmall.copy(
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            ),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Text(
                        text = "${telemetry.batteryPercent}%",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = scheme.onSurface,
                        maxLines = 1
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(batteryAccent.copy(alpha = 0.16f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth((telemetry.batteryPercent / 100f).coerceIn(0.05f, 1f))
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(batteryAccent)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorWavyThermalBar(
    progress: Float,
    activeColor: Color,
    trackColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val strokeWidth = 2.8.dp.toPx()
        val halfStroke = strokeWidth / 2f
        val centerY = size.height / 2f
        val usableWidth = (size.width - strokeWidth).coerceAtLeast(1f)
        val clamped = progress.coerceIn(0f, 1f)
        val activeEnd = halfStroke + usableWidth * clamped
        val waveLength = 13.dp.toPx()
        val amplitude = 2.1.dp.toPx()

        if (activeEnd < size.width - halfStroke) {
            val trackStart = (activeEnd + 4.dp.toPx()).coerceAtMost(size.width - halfStroke)
            drawLine(
                color = trackColor,
                start = Offset(trackStart, centerY),
                end = Offset(size.width - halfStroke, centerY),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
        }

        if (clamped > 0f) {
            val wavePath = Path()
            var x = halfStroke
            var isFirst = true
            while (x <= activeEnd) {
                val angle = ((x - halfStroke) / waveLength) * 2f * PI.toFloat()
                val y = centerY + sin(angle) * amplitude
                if (isFirst) {
                    wavePath.moveTo(x, y)
                    isFirst = false
                } else {
                    wavePath.lineTo(x, y)
                }
                x += 2f
            }
            val endAngle = ((activeEnd - halfStroke) / waveLength) * 2f * PI.toFloat()
            wavePath.lineTo(activeEnd, centerY + sin(endAngle) * amplitude)

            drawPath(
                path = wavePath,
                color = activeColor,
                style = Stroke(
                    width = strokeWidth,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
    }
}

@Composable
private fun VideoClipTrimPanel(
    totalDurationMs: Long,
    trimStartMs: Long,
    trimEndMs: Long,
    isPlaying: Boolean,
    audioEnabled: Boolean,
    onTogglePlay: () -> Unit,
    onToggleAudio: () -> Unit,
    onRangeChange: (Long, Long) -> Unit,
    onRangeFinish: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val maxTotalSec = (totalDurationMs.coerceAtLeast(LuminaArtworkManager.MIN_VIDEO_DURATION_MS) / 1000f)
    val startSec = (trimStartMs / 1000f).coerceIn(0f, maxTotalSec)
    val endSec = (trimEndMs / 1000f).coerceIn(startSec, maxTotalSec)
    val selectedDurationSec = ((trimEndMs - trimStartMs).coerceAtLeast(0L) / 1000f).roundToInt()

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(scheme.secondaryContainer)
                    .clickable(onClick = onTogglePlay),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = scheme.onSecondaryContainer,
                    modifier = Modifier.size(18.dp)
                )
            }

            val audioBg by animateColorAsState(
                targetValue = if (audioEnabled) scheme.primaryContainer else scheme.surfaceContainerHighest,
                animationSpec = tween(160),
                label = "clipAudioBg"
            )
            val audioFg by animateColorAsState(
                targetValue = if (audioEnabled) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                animationSpec = tween(160),
                label = "clipAudioFg"
            )
            Row(
                modifier = Modifier
                    .height(34.dp)
                    .clip(CircleShape)
                    .background(audioBg)
                    .clickable(onClick = onToggleAudio)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (audioEnabled) {
                        Icons.AutoMirrored.Rounded.VolumeUp
                    } else {
                        Icons.AutoMirrored.Rounded.VolumeOff
                    },
                    contentDescription = null,
                    tint = audioFg,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(
                        if (audioEnabled) {
                            R.string.artwork_clip_audio_on
                        } else {
                            R.string.artwork_clip_audio_muted
                        }
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = audioFg
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            Text(
                text = "${formatClipSeconds(trimStartMs)} – ${formatClipSeconds(trimEndMs)} · ${selectedDurationSec}s",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = scheme.primary
            )
        }

        if (maxTotalSec > 1.2f) {
            RangeSlider(
                value = startSec..endSec,
                onValueChange = { range ->
                    val maxSpanSec = (LuminaArtworkManager.MAX_VIDEO_DURATION_MS / 1000f).coerceAtMost(maxTotalSec)
                    val minSpanSec = (LuminaArtworkManager.MIN_VIDEO_DURATION_MS / 1000f).coerceAtMost(maxTotalSec)
                    var rawStart = range.start.coerceIn(0f, (maxTotalSec - minSpanSec).coerceAtLeast(0f))
                    var rawEnd = range.endInclusive.coerceIn(rawStart + minSpanSec, maxTotalSec)

                    if (rawEnd - rawStart > maxSpanSec) {
                        val startMoved = kotlin.math.abs(rawStart - startSec) > kotlin.math.abs(rawEnd - endSec)
                        if (startMoved) {
                            rawEnd = (rawStart + maxSpanSec).coerceAtMost(maxTotalSec)
                        } else {
                            rawStart = (rawEnd - maxSpanSec).coerceAtLeast(0f)
                        }
                    }

                    onRangeChange((rawStart * 1000f).toLong(), (rawEnd * 1000f).toLong())
                },
                onValueChangeFinished = onRangeFinish,
                valueRange = 0f..maxTotalSec,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun CompactTransformChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconRotation: Float = 0f
) {
    val scheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val scaleModifier = pressScale(interactionSource, 0.94f)
    val bg by animateColorAsState(
        targetValue = if (active) scheme.secondaryContainer else scheme.surfaceContainerHighest,
        animationSpec = tween(160),
        label = "compactChipBg"
    )
    val fg by animateColorAsState(
        targetValue = if (active) scheme.onSecondaryContainer else scheme.onSurface,
        animationSpec = tween(160),
        label = "compactChipFg"
    )

    Row(
        modifier = modifier
            .height(36.dp)
            .then(scaleModifier)
            .clip(CircleShape)
            .background(bg)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = fg,
            modifier = Modifier
                .size(16.dp)
                .graphicsLayer { rotationZ = iconRotation }
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FloatingSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = scheme.primary
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

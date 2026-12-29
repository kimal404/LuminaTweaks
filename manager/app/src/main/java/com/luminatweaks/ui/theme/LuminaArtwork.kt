package com.luminatweaks.ui.theme

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.view.Surface
import android.view.TextureView
import android.widget.ImageView
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

enum class ArtworkBannerStyle(val id: String) {
    Backdrop("backdrop"),
    Card("card");

    companion object {
        fun fromId(raw: String?): ArtworkBannerStyle =
            entries.firstOrNull { it.id == raw } ?: Backdrop
    }
}

data class LuminaArtworkState(
    val enabled: Boolean = false,
    val hasImage: Boolean = false,
    val isGif: Boolean = false,
    val isVideo: Boolean = false,
    val videoTrimStartMs: Long = 0L,
    val videoTrimEndMs: Long = 0L,
    val videoDurationMs: Long = 0L,
    val videoAudioEnabled: Boolean = false,
    val alpha: Float = LuminaArtworkManager.DEFAULT_ALPHA,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val zoom: Float = LuminaArtworkManager.DEFAULT_ZOOM,
    val rotationDegrees: Int = 0,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val bannerHeightDp: Float = LuminaArtworkManager.DEFAULT_HEIGHT_DP,
    val fadeStrength: Float = LuminaArtworkManager.DEFAULT_FADE,
    val blurDp: Float = 0f,
    val bannerStyle: ArtworkBannerStyle = ArtworkBannerStyle.Backdrop,
    val revision: Int = 0
)

data class ArtworkDimensions(
    val width: Int,
    val height: Int
)

data class VideoMetadata(
    val width: Int,
    val height: Int,
    val durationMs: Long
)

sealed interface ArtworkMediaSource {
    data class StaticBitmap(val bitmap: ImageBitmap) : ArtworkMediaSource
    data class AnimatedGif(val file: File, val width: Int, val height: Int) : ArtworkMediaSource
    data class LoopingVideo(
        val file: File,
        val width: Int,
        val height: Int,
        val trimStartMs: Long,
        val trimEndMs: Long,
        val audioEnabled: Boolean
    ) : ArtworkMediaSource
}

object LuminaArtworkManager {
    private const val PREFS_NAME = "settings"
    private const val HEADER_WEBP_NAME = "header_banner.webp"
    private const val HEADER_GIF_NAME = "header_banner.gif"
    private const val HEADER_VIDEO_NAME = "header_banner.mp4"
    private const val LEGACY_CARD_FILE_NAME = "card_watermark.webp"
    private const val MAX_DIMENSION_PX = 1440

    private const val KEY_ENABLED = "artwork_header_enabled"
    private const val KEY_ALPHA = "artwork_header_alpha"
    private const val KEY_OFFSET_X = "artwork_header_offset_x"
    private const val KEY_OFFSET_Y = "artwork_header_offset_y"
    private const val KEY_ZOOM = "artwork_header_zoom"
    private const val KEY_ROTATION = "artwork_header_rotation"
    private const val KEY_FLIP_H = "artwork_header_flip_h"
    private const val KEY_FLIP_V = "artwork_header_flip_v"
    private const val KEY_HEIGHT_DP = "artwork_header_height_dp"
    private const val KEY_FADE = "artwork_header_fade"
    private const val KEY_BLUR_DP = "artwork_header_blur_dp"
    private const val KEY_VIDEO_TRIM_START = "artwork_header_video_trim_start"
    private const val KEY_VIDEO_TRIM_END = "artwork_header_video_trim_end"
    private const val KEY_VIDEO_DURATION = "artwork_header_video_duration"
    private const val KEY_VIDEO_AUDIO = "artwork_header_video_audio"
    private const val KEY_BANNER_STYLE = "artwork_header_banner_style"
    private const val KEY_REVISION = "artwork_revision"

    const val MAX_VIDEO_DURATION_MS = 15_000L
    const val MIN_VIDEO_DURATION_MS = 1_000L

    const val DEFAULT_ALPHA = 0.56f
    const val MIN_ALPHA = 0.15f
    const val MAX_ALPHA = 1.0f

    const val DEFAULT_ZOOM = 1.0f
    const val MIN_ZOOM = 1.0f
    const val MAX_ZOOM = 2.6f

    const val DEFAULT_HEIGHT_DP = 276f
    const val MIN_HEIGHT_DP = 200f
    const val MAX_HEIGHT_DP = 360f

    const val DEFAULT_FADE = 0.65f
    const val MIN_FADE = 0.20f
    const val MAX_FADE = 1.0f

    const val MIN_BLUR_DP = 0f
    const val MAX_BLUR_DP = 20f

    private fun artworkDir(context: Context): File {
        val dir = File(context.filesDir, "artwork")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun webpFile(context: Context): File = File(artworkDir(context), HEADER_WEBP_NAME)

    private fun gifFile(context: Context): File = File(artworkDir(context), HEADER_GIF_NAME)

    private fun videoFile(context: Context): File = File(artworkDir(context), HEADER_VIDEO_NAME)

    fun activeArtworkFile(context: Context): File? {
        val vid = videoFile(context)
        if (vid.exists() && vid.length() > 0L) return vid
        val gif = gifFile(context)
        if (gif.exists() && gif.length() > 0L) return gif
        val webp = webpFile(context)
        if (webp.exists() && webp.length() > 0L) return webp
        return null
    }

    fun isGifUri(context: Context, uri: Uri): Boolean {
        val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull()
        if (mime?.equals("image/gif", ignoreCase = true) == true) return true
        val path = uri.toString().lowercase()
        if (path.endsWith(".gif") || path.contains(".gif?")) return true
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val header = ByteArray(6)
                val read = stream.read(header)
                read >= 4 && header[0] == 'G'.code.toByte() &&
                    header[1] == 'I'.code.toByte() &&
                    header[2] == 'F'.code.toByte() &&
                    header[3] == '8'.code.toByte()
            } ?: false
        }.getOrDefault(false)
    }

    fun isVideoUri(context: Context, uri: Uri): Boolean {
        val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull()
        if (mime?.startsWith("video/", ignoreCase = true) == true) return true
        val path = uri.toString().lowercase()
        return listOf(".mp4", ".mkv", ".webm", ".mov", ".3gp", ".avi").any { ext ->
            path.endsWith(ext) || path.contains("$ext?")
        }
    }

    fun getState(context: Context): LuminaArtworkState {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val vid = videoFile(context)
        val gif = gifFile(context)
        val webp = webpFile(context)
        val hasVideo = vid.exists() && vid.length() > 0L
        val hasGif = !hasVideo && gif.exists() && gif.length() > 0L
        val hasWebp = !hasVideo && !hasGif && webp.exists() && webp.length() > 0L
        val exists = hasVideo || hasGif || hasWebp
        return LuminaArtworkState(
            enabled = prefs.getBoolean(KEY_ENABLED, false) && exists,
            hasImage = exists,
            isGif = hasGif,
            isVideo = hasVideo,
            videoTrimStartMs = prefs.getLong(KEY_VIDEO_TRIM_START, 0L).coerceAtLeast(0L),
            videoTrimEndMs = prefs.getLong(KEY_VIDEO_TRIM_END, 0L).coerceAtLeast(0L),
            videoDurationMs = prefs.getLong(KEY_VIDEO_DURATION, 0L).coerceAtLeast(0L),
            videoAudioEnabled = prefs.getBoolean(KEY_VIDEO_AUDIO, false),
            alpha = prefs.getFloat(KEY_ALPHA, DEFAULT_ALPHA).coerceIn(MIN_ALPHA, MAX_ALPHA),
            offsetX = prefs.getFloat(KEY_OFFSET_X, 0f).coerceIn(-1f, 1f),
            offsetY = prefs.getFloat(KEY_OFFSET_Y, 0f).coerceIn(-1f, 1f),
            zoom = prefs.getFloat(KEY_ZOOM, DEFAULT_ZOOM).coerceIn(MIN_ZOOM, MAX_ZOOM),
            rotationDegrees = ((prefs.getInt(KEY_ROTATION, 0) % 360) + 360) % 360,
            flipHorizontal = prefs.getBoolean(KEY_FLIP_H, false),
            flipVertical = prefs.getBoolean(KEY_FLIP_V, false),
            bannerHeightDp = prefs.getFloat(KEY_HEIGHT_DP, DEFAULT_HEIGHT_DP)
                .coerceIn(MIN_HEIGHT_DP, MAX_HEIGHT_DP),
            fadeStrength = prefs.getFloat(KEY_FADE, DEFAULT_FADE).coerceIn(MIN_FADE, MAX_FADE),
            blurDp = prefs.getFloat(KEY_BLUR_DP, 0f).coerceIn(MIN_BLUR_DP, MAX_BLUR_DP),
            bannerStyle = ArtworkBannerStyle.fromId(prefs.getString(KEY_BANNER_STYLE, null)),
            revision = prefs.getInt(KEY_REVISION, 0)
        )
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val nextRev = prefs.getInt(KEY_REVISION, 0) + 1
        prefs.edit()
            .putBoolean(KEY_ENABLED, enabled)
            .putInt(KEY_REVISION, nextRev)
            .apply()
    }

    fun setBannerStyle(context: Context, style: ArtworkBannerStyle) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val nextRev = prefs.getInt(KEY_REVISION, 0) + 1
        prefs.edit()
            .putString(KEY_BANNER_STYLE, style.id)
            .putInt(KEY_REVISION, nextRev)
            .apply()
    }

    fun decodeSourceBitmap(context: Context, uri: Uri?): Bitmap? {
        if (uri == null) {
            val file = webpFile(context)
            if (!file.exists() || file.length() == 0L) return null
            return runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
        }

        return runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sampleSize = 1
            val longest = maxOf(bounds.outWidth, bounds.outHeight)
            while (longest / sampleSize > MAX_DIMENSION_PX * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val rawBitmap = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return null

            val exifOrientation = resolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL

            val exifMatrix = Matrix()
            when (exifOrientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> exifMatrix.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> exifMatrix.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> exifMatrix.postRotate(270f)
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> exifMatrix.postScale(-1f, 1f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> exifMatrix.postScale(1f, -1f)
                ExifInterface.ORIENTATION_TRANSPOSE -> {
                    exifMatrix.postRotate(90f)
                    exifMatrix.postScale(-1f, 1f)
                }
                ExifInterface.ORIENTATION_TRANSVERSE -> {
                    exifMatrix.postRotate(270f)
                    exifMatrix.postScale(-1f, 1f)
                }
            }

            val oriented = if (!exifMatrix.isIdentity) {
                Bitmap.createBitmap(
                    rawBitmap,
                    0,
                    0,
                    rawBitmap.width,
                    rawBitmap.height,
                    exifMatrix,
                    true
                )
            } else {
                rawBitmap
            }

            if (maxOf(oriented.width, oriented.height) > MAX_DIMENSION_PX) {
                val scale = MAX_DIMENSION_PX.toFloat() / maxOf(oriented.width, oriented.height).toFloat()
                val targetW = (oriented.width * scale).toInt().coerceAtLeast(1)
                val targetH = (oriented.height * scale).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(oriented, targetW, targetH, true)
            } else {
                oriented
            }
        }.getOrNull()
    }

    fun probeGifDimensions(context: Context, uri: Uri?): ArtworkDimensions {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching {
            if (uri != null) {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)
                }
            } else {
                val file = gifFile(context)
                if (file.exists()) {
                    BitmapFactory.decodeFile(file.absolutePath, opts)
                }
            }
        }
        return ArtworkDimensions(
            width = opts.outWidth.coerceAtLeast(1),
            height = opts.outHeight.coerceAtLeast(1)
        )
    }

    fun probeVideoMetadata(context: Context, uri: Uri?): VideoMetadata {
        val retriever = MediaMetadataRetriever()
        return try {
            if (uri != null) {
                retriever.setDataSource(context, uri)
            } else {
                val file = videoFile(context)
                if (!file.exists()) return VideoMetadata(1920, 1080, 0L)
                retriever.setDataSource(file.absolutePath)
            }
            val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 1920
            val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 1080
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            val isSwapped = ((rot % 360) + 360) % 360 % 180 != 0
            VideoMetadata(
                width = (if (isSwapped) rawH else rawW).coerceAtLeast(1),
                height = (if (isSwapped) rawW else rawH).coerceAtLeast(1),
                durationMs = durationMs.coerceAtLeast(0L)
            )
        } catch (_: Exception) {
            VideoMetadata(1920, 1080, 0L)
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun saveEditedStaticArtwork(
        context: Context,
        bitmap: Bitmap,
        offsetX: Float,
        offsetY: Float,
        zoom: Float,
        rotationDegrees: Int,
        flipHorizontal: Boolean,
        flipVertical: Boolean,
        alpha: Float,
        bannerHeightDp: Float,
        fadeStrength: Float,
        blurDp: Float,
        bannerStyle: ArtworkBannerStyle = ArtworkBannerStyle.Backdrop
    ): Boolean {
        return runCatching {
            val vid = videoFile(context)
            if (vid.exists()) runCatching { vid.delete() }
            val gif = gifFile(context)
            if (gif.exists()) runCatching { gif.delete() }

            val outFile = webpFile(context)
            val compressFormat = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                @Suppress("DEPRECATION")
                Bitmap.CompressFormat.WEBP
            }
            FileOutputStream(outFile).use { out ->
                bitmap.compress(compressFormat, 92, out)
            }

            persistArtworkPrefs(
                context = context,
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
                bannerStyle = bannerStyle,
                videoTrimStartMs = 0L,
                videoTrimEndMs = 0L,
                videoDurationMs = 0L,
                videoAudioEnabled = false
            )
            true
        }.getOrDefault(false)
    }

    fun saveEditedGifArtwork(
        context: Context,
        sourceUri: Uri?,
        offsetX: Float,
        offsetY: Float,
        zoom: Float,
        rotationDegrees: Int,
        flipHorizontal: Boolean,
        flipVertical: Boolean,
        alpha: Float,
        bannerHeightDp: Float,
        fadeStrength: Float,
        blurDp: Float,
        bannerStyle: ArtworkBannerStyle = ArtworkBannerStyle.Backdrop
    ): Boolean {
        return runCatching {
            val webp = webpFile(context)
            if (webp.exists()) runCatching { webp.delete() }
            val vid = videoFile(context)
            if (vid.exists()) runCatching { vid.delete() }

            val outFile = gifFile(context)
            if (sourceUri != null) {
                val tmpFile = File(artworkDir(context), "$HEADER_GIF_NAME.tmp")
                context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    FileOutputStream(tmpFile).use { output ->
                        input.copyTo(output)
                    }
                } ?: return false
                if (outFile.exists()) runCatching { outFile.delete() }
                if (!tmpFile.renameTo(outFile)) {
                    tmpFile.copyTo(outFile, overwrite = true)
                    tmpFile.delete()
                }
            }
            if (!outFile.exists() || outFile.length() == 0L) return false

            persistArtworkPrefs(
                context = context,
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
                bannerStyle = bannerStyle,
                videoTrimStartMs = 0L,
                videoTrimEndMs = 0L,
                videoDurationMs = 0L,
                videoAudioEnabled = false
            )
            true
        }.getOrDefault(false)
    }

    fun saveEditedVideoArtwork(
        context: Context,
        sourceUri: Uri?,
        trimStartMs: Long,
        trimEndMs: Long,
        durationMs: Long,
        audioEnabled: Boolean,
        offsetX: Float,
        offsetY: Float,
        zoom: Float,
        rotationDegrees: Int,
        flipHorizontal: Boolean,
        flipVertical: Boolean,
        alpha: Float,
        bannerHeightDp: Float,
        fadeStrength: Float,
        blurDp: Float,
        bannerStyle: ArtworkBannerStyle = ArtworkBannerStyle.Backdrop
    ): Boolean {
        return runCatching {
            val webp = webpFile(context)
            if (webp.exists()) runCatching { webp.delete() }
            val gif = gifFile(context)
            if (gif.exists()) runCatching { gif.delete() }

            val outFile = videoFile(context)
            if (sourceUri != null) {
                val tmpFile = File(artworkDir(context), "$HEADER_VIDEO_NAME.tmp")
                context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    FileOutputStream(tmpFile).use { output ->
                        input.copyTo(output)
                    }
                } ?: return false
                if (outFile.exists()) runCatching { outFile.delete() }
                if (!tmpFile.renameTo(outFile)) {
                    tmpFile.copyTo(outFile, overwrite = true)
                    tmpFile.delete()
                }
            }
            if (!outFile.exists() || outFile.length() == 0L) return false

            val safeStart = trimStartMs.coerceAtLeast(0L)
            val safeEnd = if (trimEndMs > safeStart) {
                trimEndMs.coerceAtMost(safeStart + MAX_VIDEO_DURATION_MS)
            } else {
                0L
            }

            persistArtworkPrefs(
                context = context,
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
                bannerStyle = bannerStyle,
                videoTrimStartMs = safeStart,
                videoTrimEndMs = safeEnd,
                videoDurationMs = durationMs.coerceAtLeast(0L),
                videoAudioEnabled = audioEnabled
            )
            true
        }.getOrDefault(false)
    }

    private fun persistArtworkPrefs(
        context: Context,
        offsetX: Float,
        offsetY: Float,
        zoom: Float,
        rotationDegrees: Int,
        flipHorizontal: Boolean,
        flipVertical: Boolean,
        alpha: Float,
        bannerHeightDp: Float,
        fadeStrength: Float,
        blurDp: Float,
        bannerStyle: ArtworkBannerStyle = ArtworkBannerStyle.Backdrop,
        videoTrimStartMs: Long,
        videoTrimEndMs: Long,
        videoDurationMs: Long,
        videoAudioEnabled: Boolean
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val nextRev = prefs.getInt(KEY_REVISION, 0) + 1
        prefs.edit()
            .putBoolean(KEY_ENABLED, true)
            .putFloat(KEY_OFFSET_X, offsetX.coerceIn(-1f, 1f))
            .putFloat(KEY_OFFSET_Y, offsetY.coerceIn(-1f, 1f))
            .putFloat(KEY_ZOOM, zoom.coerceIn(MIN_ZOOM, MAX_ZOOM))
            .putInt(KEY_ROTATION, ((rotationDegrees % 360) + 360) % 360)
            .putBoolean(KEY_FLIP_H, flipHorizontal)
            .putBoolean(KEY_FLIP_V, flipVertical)
            .putFloat(KEY_ALPHA, alpha.coerceIn(MIN_ALPHA, MAX_ALPHA))
            .putFloat(KEY_HEIGHT_DP, bannerHeightDp.coerceIn(MIN_HEIGHT_DP, MAX_HEIGHT_DP))
            .putFloat(KEY_FADE, fadeStrength.coerceIn(MIN_FADE, MAX_FADE))
            .putFloat(KEY_BLUR_DP, blurDp.coerceIn(MIN_BLUR_DP, MAX_BLUR_DP))
            .putString(KEY_BANNER_STYLE, bannerStyle.id)
            .putLong(KEY_VIDEO_TRIM_START, videoTrimStartMs)
            .putLong(KEY_VIDEO_TRIM_END, videoTrimEndMs)
            .putLong(KEY_VIDEO_DURATION, videoDurationMs)
            .putBoolean(KEY_VIDEO_AUDIO, videoAudioEnabled)
            .putInt(KEY_REVISION, nextRev)
            .apply()
    }

    fun clear(context: Context) {
        val vid = videoFile(context)
        if (vid.exists()) runCatching { vid.delete() }
        val webp = webpFile(context)
        if (webp.exists()) runCatching { webp.delete() }
        val gif = gifFile(context)
        if (gif.exists()) runCatching { gif.delete() }
        val legacyCard = File(artworkDir(context), LEGACY_CARD_FILE_NAME)
        if (legacyCard.exists()) runCatching { legacyCard.delete() }

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val nextRev = prefs.getInt(KEY_REVISION, 0) + 1
        prefs.edit()
            .putBoolean(KEY_ENABLED, false)
            .putInt(KEY_REVISION, nextRev)
            .apply()
    }

    fun loadMediaSource(context: Context): ArtworkMediaSource? {
        val state = getState(context)
        val vid = videoFile(context)
        if (vid.exists() && vid.length() > 0L) {
            val meta = probeVideoMetadata(context, null)
            return ArtworkMediaSource.LoopingVideo(
                file = vid,
                width = meta.width,
                height = meta.height,
                trimStartMs = state.videoTrimStartMs,
                trimEndMs = state.videoTrimEndMs,
                audioEnabled = state.videoAudioEnabled
            )
        }
        val gif = gifFile(context)
        if (gif.exists() && gif.length() > 0L) {
            val dims = probeGifDimensions(context, null)
            return ArtworkMediaSource.AnimatedGif(gif, dims.width, dims.height)
        }
        val webp = webpFile(context)
        if (webp.exists() && webp.length() > 0L) {
            val bmp = runCatching { BitmapFactory.decodeFile(webp.absolutePath)?.asImageBitmap() }.getOrNull()
            if (bmp != null) return ArtworkMediaSource.StaticBitmap(bmp)
        }
        return null
    }
}

data class FullBleedLayout(
    val childWidthPx: Float,
    val childHeightPx: Float,
    val maxPanX: Float,
    val maxPanY: Float
)

fun computeFullBleedLayout(
    containerWidthPx: Float,
    containerHeightPx: Float,
    mediaWidth: Int,
    mediaHeight: Int,
    rotationDegrees: Int,
    zoom: Float
): FullBleedLayout {
    if (containerWidthPx <= 0f || containerHeightPx <= 0f || mediaWidth <= 0 || mediaHeight <= 0) {
        return FullBleedLayout(
            childWidthPx = containerWidthPx.coerceAtLeast(1f),
            childHeightPx = containerHeightPx.coerceAtLeast(1f),
            maxPanX = 0f,
            maxPanY = 0f
        )
    }
    val rotated = (((rotationDegrees % 360) + 360) % 360) % 180 != 0
    val effW = if (rotated) mediaHeight.toFloat() else mediaWidth.toFloat()
    val effH = if (rotated) mediaWidth.toFloat() else mediaHeight.toFloat()
    val coverScale = maxOf(containerWidthPx / effW, containerHeightPx / effH)

    // Size the child to its native unclipped aspect ratio so graphicsLayer pan/zoom/rotate never exposes cropped gaps.
    val childWidthPx = mediaWidth.toFloat() * coverScale
    val childHeightPx = mediaHeight.toFloat() * coverScale

    val safeZoom = zoom.coerceAtLeast(1f)
    val scaledEffW = effW * coverScale * safeZoom
    val scaledEffH = effH * coverScale * safeZoom
    val maxPanX = ((scaledEffW - containerWidthPx) * 0.5f).coerceAtLeast(0f)
    val maxPanY = ((scaledEffH - containerHeightPx) * 0.5f).coerceAtLeast(0f)
    return FullBleedLayout(
        childWidthPx = childWidthPx,
        childHeightPx = childHeightPx,
        maxPanX = maxPanX,
        maxPanY = maxPanY
    )
}

fun computeFullBleedPanRange(
    containerWidthPx: Float,
    containerHeightPx: Float,
    mediaWidth: Int,
    mediaHeight: Int,
    rotationDegrees: Int,
    zoom: Float
): Pair<Float, Float> {
    val layout = computeFullBleedLayout(
        containerWidthPx = containerWidthPx,
        containerHeightPx = containerHeightPx,
        mediaWidth = mediaWidth,
        mediaHeight = mediaHeight,
        rotationDegrees = rotationDegrees,
        zoom = zoom
    )
    return layout.maxPanX to layout.maxPanY
}

@Composable
fun FullBleedArtworkLayer(
    media: ArtworkMediaSource,
    effectiveAlpha: Float,
    offsetX: Float,
    offsetY: Float,
    zoom: Float,
    rotationDegrees: Int,
    flipHorizontal: Boolean,
    flipVertical: Boolean,
    blurDp: Float,
    modifier: Modifier = Modifier,
    isPlaying: Boolean = true
) {
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier.clipToBounds(),
        contentAlignment = Alignment.Center
    ) {
        val boxW = with(density) { maxWidth.toPx() }
        val boxH = with(density) { maxHeight.toPx() }

        val (mediaW, mediaH) = when (media) {
            is ArtworkMediaSource.StaticBitmap -> media.bitmap.width to media.bitmap.height
            is ArtworkMediaSource.AnimatedGif -> media.width to media.height
            is ArtworkMediaSource.LoopingVideo -> media.width to media.height
        }

        val layout = remember(boxW, boxH, mediaW, mediaH, rotationDegrees, zoom) {
            computeFullBleedLayout(
                containerWidthPx = boxW,
                containerHeightPx = boxH,
                mediaWidth = mediaW,
                mediaHeight = mediaH,
                rotationDegrees = rotationDegrees,
                zoom = zoom
            )
        }
        val childWidthDp = with(density) { layout.childWidthPx.toDp() }
        val childHeightDp = with(density) { layout.childHeightPx.toDp() }
        val safeZoom = zoom.coerceAtLeast(1f)

        val transformModifier = Modifier
            .requiredSize(width = childWidthDp, height = childHeightDp)
            .then(if (blurDp > 0.5f) Modifier.blur(blurDp.dp) else Modifier)
            .graphicsLayer {
                scaleX = if (flipHorizontal) -safeZoom else safeZoom
                scaleY = if (flipVertical) -safeZoom else safeZoom
                rotationZ = rotationDegrees.toFloat()
                translationX = offsetX.coerceIn(-1f, 1f) * layout.maxPanX
                translationY = offsetY.coerceIn(-1f, 1f) * layout.maxPanY
                alpha = effectiveAlpha.coerceIn(0f, 1f)
            }

        when (media) {
            is ArtworkMediaSource.StaticBitmap -> {
                Image(
                    bitmap = media.bitmap,
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    alignment = Alignment.Center,
                    modifier = transformModifier
                )
            }
            is ArtworkMediaSource.AnimatedGif -> {
                AnimatedGifView(
                    file = media.file,
                    uri = null,
                    isPlaying = isPlaying,
                    modifier = transformModifier
                )
            }
            is ArtworkMediaSource.LoopingVideo -> {
                LoopingVideoView(
                    file = media.file,
                    uri = null,
                    videoWidth = media.width,
                    videoHeight = media.height,
                    trimStartMs = media.trimStartMs,
                    trimEndMs = media.trimEndMs,
                    audioEnabled = media.audioEnabled,
                    isPlaying = isPlaying,
                    modifier = transformModifier
                )
            }
        }
    }
}

@Composable
fun AnimatedGifView(
    file: File?,
    uri: Uri?,
    modifier: Modifier = Modifier,
    isPlaying: Boolean = true
) {
    val context = LocalContext.current
    var drawableState by remember(file?.absolutePath, file?.lastModified(), uri) {
        mutableStateOf<Drawable?>(null)
    }

    LaunchedEffect(file?.absolutePath, file?.lastModified(), uri) {
        drawableState = withContext(Dispatchers.IO) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val source = when {
                        uri != null -> ImageDecoder.createSource(context.contentResolver, uri)
                        file != null && file.exists() -> ImageDecoder.createSource(file)
                        else -> null
                    }
                    source?.let { ImageDecoder.decodeDrawable(it) }
                } else {
                    null
                }
            }.getOrNull()
        }
    }

    val activeDrawable = drawableState
    if (activeDrawable != null) {
        DisposableEffect(activeDrawable, isPlaying) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && activeDrawable is AnimatedImageDrawable) {
                activeDrawable.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                if (isPlaying) activeDrawable.start() else activeDrawable.stop()
            }
            onDispose {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && activeDrawable is AnimatedImageDrawable) {
                    activeDrawable.stop()
                }
            }
        }

        AndroidView(
            factory = { ctx ->
                ImageView(ctx).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                }
            },
            update = { view ->
                if (view.drawable !== activeDrawable) {
                    view.setImageDrawable(activeDrawable)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && activeDrawable is AnimatedImageDrawable) {
                    if (isPlaying && !activeDrawable.isRunning) {
                        activeDrawable.start()
                    } else if (!isPlaying && activeDrawable.isRunning) {
                        activeDrawable.stop()
                    }
                }
            },
            modifier = modifier
        )
    } else {
        var fallbackBitmap by remember(file?.absolutePath, uri) { mutableStateOf<ImageBitmap?>(null) }
        LaunchedEffect(file?.absolutePath, uri) {
            fallbackBitmap = withContext(Dispatchers.IO) {
                runCatching {
                    when {
                        uri != null -> context.contentResolver.openInputStream(uri)?.use {
                            BitmapFactory.decodeStream(it)?.asImageBitmap()
                        }
                        file != null && file.exists() -> BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
                        else -> null
                    }
                }.getOrNull()
            }
        }
        fallbackBitmap?.let { bmp ->
            Image(
                bitmap = bmp,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.Center,
                modifier = modifier
            )
        }
    }
}

@Composable
fun LoopingVideoView(
    file: File?,
    uri: Uri?,
    videoWidth: Int,
    videoHeight: Int,
    modifier: Modifier = Modifier,
    trimStartMs: Long = 0L,
    trimEndMs: Long = 0L,
    audioEnabled: Boolean = false,
    isPlaying: Boolean = true,
    seekPreviewMs: Long? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var isResumed by remember { mutableStateOf(true) }
    var activePlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var isPrepared by remember { mutableStateOf(false) }

    val latestAudio by rememberUpdatedState(audioEnabled)
    val latestPlaying by rememberUpdatedState(isPlaying && isResumed)
    val latestStartMs by rememberUpdatedState(trimStartMs)
    val latestEndMs by rememberUpdatedState(trimEndMs)

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isResumed = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val mediaKey = remember(file?.absolutePath, file?.lastModified(), uri) {
        "${file?.absolutePath ?: ""}_${file?.lastModified() ?: 0L}_${uri?.toString() ?: ""}"
    }

    LaunchedEffect(activePlayer, isPrepared, audioEnabled) {
        val mp = activePlayer ?: return@LaunchedEffect
        if (!isPrepared) return@LaunchedEffect
        val vol = if (audioEnabled) 1f else 0f
        runCatching { mp.setVolume(vol, vol) }
    }

    LaunchedEffect(activePlayer, isPrepared, isPlaying, isResumed) {
        val mp = activePlayer ?: return@LaunchedEffect
        if (!isPrepared) return@LaunchedEffect
        val shouldPlay = isPlaying && isResumed
        runCatching {
            if (shouldPlay && !mp.isPlaying) {
                mp.start()
            } else if (!shouldPlay && mp.isPlaying) {
                mp.pause()
            }
        }
    }

    LaunchedEffect(activePlayer, isPrepared, seekPreviewMs) {
        val targetMs = seekPreviewMs ?: return@LaunchedEffect
        val mp = activePlayer ?: return@LaunchedEffect
        if (!isPrepared) return@LaunchedEffect
        runCatching {
            mp.seekTo(targetMs.coerceAtLeast(0L), MediaPlayer.SEEK_CLOSEST)
        }
    }

    LaunchedEffect(activePlayer, isPrepared, trimStartMs, trimEndMs, isPlaying, isResumed) {
        val mp = activePlayer ?: return@LaunchedEffect
        if (!isPrepared || !isPlaying || !isResumed) return@LaunchedEffect
        while (isActive) {
            val start = latestStartMs.coerceAtLeast(0L)
            val end = latestEndMs
            if (end > start) {
                val pos = runCatching { mp.currentPosition.toLong() }.getOrDefault(start)
                if (pos >= end || pos < start - 200L) {
                    runCatching {
                        mp.seekTo(start, MediaPlayer.SEEK_CLOSEST)
                    }
                }
            }
            delay(65L)
        }
    }

    AndroidView(
        factory = { ctx ->
            TextureView(ctx).apply {
                isOpaque = false
            }
        },
        update = { textureView ->
            val currentTag = textureView.tag as? String
            if (currentTag == mediaKey) {
                applyCenterCropMatrix(textureView, textureView.width, textureView.height, videoWidth, videoHeight)
                return@AndroidView
            }
            textureView.tag = mediaKey
            isPrepared = false

            fun startPlayback(surfaceTexture: SurfaceTexture, viewW: Int, viewH: Int) {
                runCatching { activePlayer?.stop() }
                runCatching { activePlayer?.release() }
                activePlayer = null

                val player = MediaPlayer()
                val surface = Surface(surfaceTexture)
                runCatching {
                    when {
                        uri != null -> player.setDataSource(context, uri)
                        file != null && file.exists() -> player.setDataSource(file.absolutePath)
                        else -> {
                            surface.release()
                            player.release()
                            return
                        }
                    }
                    player.setSurface(surface)
                    player.isLooping = true
                    val initialVol = if (latestAudio) 1f else 0f
                    player.setVolume(initialVol, initialVol)
                    player.setOnVideoSizeChangedListener { _, w, h ->
                        if (w > 0 && h > 0) {
                            applyCenterCropMatrix(textureView, textureView.width, textureView.height, w, h)
                        }
                    }
                    player.setOnPreparedListener { mp ->
                        applyCenterCropMatrix(
                            textureView,
                            textureView.width.takeIf { it > 0 } ?: viewW,
                            textureView.height.takeIf { it > 0 } ?: viewH,
                            mp.videoWidth.takeIf { it > 0 } ?: videoWidth,
                            mp.videoHeight.takeIf { it > 0 } ?: videoHeight
                        )
                        val startPos = latestStartMs.coerceAtLeast(0L)
                        if (startPos > 0L) {
                            runCatching { mp.seekTo(startPos, MediaPlayer.SEEK_CLOSEST) }
                        }
                        activePlayer = mp
                        isPrepared = true
                        if (latestPlaying) {
                            runCatching { mp.start() }
                        }
                    }
                    player.prepareAsync()
                }.onFailure {
                    runCatching { surface.release() }
                    runCatching { player.release() }
                }

                textureView.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                        applyCenterCropMatrix(textureView, w, h, videoWidth, videoHeight)
                    }

                    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {
                        applyCenterCropMatrix(textureView, w, h, videoWidth, videoHeight)
                    }

                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                        isPrepared = false
                        activePlayer = null
                        runCatching { player.stop() }
                        runCatching { player.release() }
                        runCatching { surface.release() }
                        return true
                    }

                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                }
            }

            val existingSt = textureView.surfaceTexture
            if (existingSt != null && textureView.isAvailable) {
                startPlayback(existingSt, textureView.width, textureView.height)
            } else {
                textureView.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                        startPlayback(st, w, h)
                    }

                    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {
                        applyCenterCropMatrix(textureView, w, h, videoWidth, videoHeight)
                    }

                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean = true

                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                }
            }
        },
        modifier = modifier
    )
}

private fun applyCenterCropMatrix(
    textureView: TextureView,
    viewWidth: Int,
    viewHeight: Int,
    videoWidth: Int,
    videoHeight: Int
) {
    if (viewWidth <= 0 || viewHeight <= 0 || videoWidth <= 0 || videoHeight <= 0) return
    val sx = viewWidth.toFloat() / videoWidth.toFloat()
    val sy = viewHeight.toFloat() / videoHeight.toFloat()
    val maxScale = maxOf(sx, sy)
    val scaledW = videoWidth * maxScale
    val scaledH = videoHeight * maxScale
    val dx = (viewWidth - scaledW) * 0.5f
    val dy = (viewHeight - scaledH) * 0.5f
    val matrix = Matrix().apply {
        setScale(scaledW / viewWidth.toFloat(), scaledH / viewHeight.toFloat())
        postTranslate(dx, dy)
    }
    textureView.setTransform(matrix)
}

@Composable
fun rememberLuminaArtworkState(): LuminaArtworkState {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
    var state by remember { mutableStateOf(LuminaArtworkManager.getState(context)) }

    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            state = LuminaArtworkManager.getState(context)
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose {
            prefs.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }

    return state
}

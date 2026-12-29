package com.luminatweaks.gamedeck

import com.luminatweaks.R
import android.content.Context
import android.hardware.display.DisplayManager
import android.media.MediaCodecList
import android.media.MediaFormat
import android.os.Build
import android.util.DisplayMetrics
import android.view.Display
import android.view.WindowManager
import kotlin.math.roundToInt

internal data class ScreenRecordFpsOption(
    val fps: Int,
    val supported: Boolean,
    val reason: String? = null
)

internal object GameDeckCodecHelper {
    val FPS_CHOICES = listOf(30, 60, 90, 120)

    fun resolveTargetSize(context: Context, maxShortSide: Int?): Pair<Int, Int> {
        val dm = DisplayMetrics()
        val gotRealDisplay = runCatching {
            val dispMgr = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
            val disp = dispMgr?.getDisplay(Display.DEFAULT_DISPLAY)
            if (disp != null) {
                @Suppress("DEPRECATION")
                disp.getRealMetrics(dm)
                dm.widthPixels > 0 && dm.heightPixels > 0
            } else {
                false
            }
        }.getOrDefault(false)

        val (rawW, rawH) = if (gotRealDisplay) {
            dm.widthPixels to dm.heightPixels
        } else {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            if (wm != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val b = wm.maximumWindowMetrics.bounds
                    b.width() to b.height()
                } else {
                    @Suppress("DEPRECATION")
                    wm.defaultDisplay.getRealMetrics(dm)
                    dm.widthPixels to dm.heightPixels
                }
            } else {
                val resDm = context.resources.displayMetrics
                resDm.widthPixels to resDm.heightPixels
            }
        }

        val w = rawW.coerceAtLeast(320)
        val h = rawH.coerceAtLeast(320)
        val shortSide = minOf(w, h)
        val longSide = maxOf(w, h)

        val targetShortRaw = if (maxShortSide != null && shortSide > maxShortSide) {
            maxShortSide
        } else {
            shortSide
        }
        val scale = targetShortRaw.toFloat() / shortSide.toFloat()
        val alignedShort = alignDown16(targetShortRaw)
        val alignedLong = alignDown16((longSide * scale).roundToInt()).coerceAtLeast(alignedShort)

        return if (w >= h) alignedLong to alignedShort else alignedShort to alignedLong
    }

    fun getMaxDisplayRefreshRate(context: Context): Int {
        return runCatching {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                runCatching { context.display }.getOrNull()
                    ?: @Suppress("DEPRECATION") wm?.defaultDisplay
            } else {
                @Suppress("DEPRECATION")
                wm?.defaultDisplay
            }
            val modes = display?.supportedModes
            val maxRate = modes?.maxOfOrNull { it.refreshRate } ?: display?.refreshRate ?: 60f
            maxRate.roundToInt().coerceAtLeast(60)
        }.getOrDefault(60)
    }

    fun getMaxAvcEncoderFps(width: Int, height: Int): Int {
        return runCatching {
            val codecList = MediaCodecList(MediaCodecList.REGULAR_CODECS)
            val avcEncoders = codecList.codecInfos.filter { info ->
                info.isEncoder && info.supportedTypes.any {
                    it.equals(MediaFormat.MIMETYPE_VIDEO_AVC, ignoreCase = true)
                }
            }
            val encoderInfo = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                avcEncoders.firstOrNull { it.isHardwareAccelerated }
            } else {
                null
            }) ?: avcEncoders.firstOrNull() ?: return 60

            val caps = encoderInfo.getCapabilitiesForType(MediaFormat.MIMETYPE_VIDEO_AVC)
            val videoCaps = caps.videoCapabilities ?: return 60
            val checkW = if (videoCaps.isSizeSupported(width, height)) width else height
            val checkH = if (videoCaps.isSizeSupported(width, height)) height else width
            videoCaps.getSupportedFrameRatesFor(checkW, checkH).upper.toInt().coerceAtLeast(30)
        }.getOrDefault(60)
    }

    fun getFpsOptions(context: Context, maxShortSide: Int?): List<ScreenRecordFpsOption> {
        val (w, h) = resolveTargetSize(context, maxShortSide)
        val maxHz = getMaxDisplayRefreshRate(context)
        val maxEncoderFps = getMaxAvcEncoderFps(w, h)

        return FPS_CHOICES.map { fps ->
            when {
                fps <= 60 -> ScreenRecordFpsOption(fps = fps, supported = true)
                fps > maxHz -> ScreenRecordFpsOption(
                    fps = fps,
                    supported = false,
                    reason = context.getString(R.string.deck_codec_display_hz_format, maxHz)
                )
                fps > maxEncoderFps -> ScreenRecordFpsOption(
                    fps = fps,
                    supported = false,
                    reason = "Encoder ${maxEncoderFps}fps"
                )
                else -> ScreenRecordFpsOption(fps = fps, supported = true)
            }
        }
    }

    private fun alignDown16(value: Int): Int =
        (value and 15.inv()).coerceAtLeast(320)
}

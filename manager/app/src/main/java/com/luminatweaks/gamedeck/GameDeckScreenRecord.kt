package com.luminatweaks.gamedeck

import android.content.Context
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.view.WindowManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luminatweaks.ui.component.pressScale
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread
import kotlin.math.roundToInt

enum class ScreenRecordQuality(val key: String, val label: String, val maxShortSide: Int?) {
    LIGHT("720p", "720p", 720),
    SMOOTH("1080p", "1080p", 1080),
    NATIVE("native", "Asli", null);

    companion object {
        fun fromKey(raw: String?): ScreenRecordQuality =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: LIGHT
    }
}

private val RECORD_BITRATE_OPTIONS = listOf(4, 8, 12, 16)

@Immutable
data class ScreenRecordConfig(
    val quality: ScreenRecordQuality = ScreenRecordQuality.LIGHT,
    val bitrateMbps: Int = 8,
    val autoCollapse: Boolean = true
)

object ScreenRecordPrefs {
    private const val PREF_NAME = "lumina_game_deck_screen_record"

    fun load(context: Context): ScreenRecordConfig {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val br = sp.getInt("bitrate_mbps", 8).let { if (it in RECORD_BITRATE_OPTIONS) it else 8 }
        return ScreenRecordConfig(
            quality = ScreenRecordQuality.fromKey(sp.getString("quality", ScreenRecordQuality.LIGHT.key)),
            bitrateMbps = br,
            autoCollapse = sp.getBoolean("auto_collapse", true)
        )
    }

    fun save(context: Context, config: ScreenRecordConfig) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putString("quality", config.quality.key)
            .putInt("bitrate_mbps", config.bitrateMbps.coerceIn(4, 16))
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

internal class GameDeckScreenRecorder(
    private val context: Context,
    private val onStateChange: (recording: Boolean, paused: Boolean, elapsedSec: Int) -> Unit,
    private val onNotice: (message: String, icon: String) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val busy = AtomicBoolean(false)
    private val stopRequested = AtomicBoolean(false)
    @Volatile
    private var activeProcess: Process? = null
    @Volatile
    private var activeOutPath: String? = null
    private var accumulatedMs = 0L
    private var segmentStartMs = 0L
    private var pendingStart: Runnable? = null

    @Volatile
    var isRecording: Boolean = false
        private set

    @Volatile
    var isPaused: Boolean = false
        private set

    private val pidFile: File
        get() = File(context.cacheDir, "gamedeck_screenrecord.pid")

    private fun currentElapsedSec(): Int {
        val activeMs = if (isRecording && !isPaused) {
            (System.currentTimeMillis() - segmentStartMs).coerceAtLeast(0L)
        } else {
            0L
        }
        return ((accumulatedMs + activeMs) / 1000L).toInt().coerceAtLeast(0)
    }

    private val ticker = object : Runnable {
        override fun run() {
            if (!isRecording || isPaused) return
            onStateChange(true, false, currentElapsedSec())
            mainHandler.postDelayed(this, 1000L)
        }
    }

    fun start(config: ScreenRecordConfig, delayMs: Long = 0L) {
        if (!busy.compareAndSet(false, true)) return
        stopRequested.set(false)
        val launchTask = Runnable {
            pendingStart = null
            launchRecording(config)
        }
        pendingStart = launchTask
        if (delayMs > 0L) {
            mainHandler.postDelayed(launchTask, delayMs)
        } else {
            launchTask.run()
        }
    }

    fun togglePause() {
        if (!isRecording || stopRequested.get()) return
        val nextPaused = !isPaused
        val now = System.currentTimeMillis()
        if (nextPaused) {
            accumulatedMs += (now - segmentStartMs).coerceAtLeast(0L)
            isPaused = true
            mainHandler.removeCallbacks(ticker)
        } else {
            segmentStartMs = now
            isPaused = false
            mainHandler.removeCallbacks(ticker)
            mainHandler.postDelayed(ticker, 1000L)
        }
        onStateChange(true, nextPaused, currentElapsedSec())

        val sig = if (nextPaused) "STOP" else "CONT"
        val outPath = activeOutPath
        thread(name = "lumina-rec-pause", isDaemon = true) {
            val pf = pidFile.absolutePath.replace("'", "'\\''")
            val qOut = outPath?.replace("'", "'\\''").orEmpty()
            val cmd = buildString {
                append("p=\$(cat '$pf' 2>/dev/null); ")
                append("if [ -n \"\$p\" ] && kill -0 \"\$p\" 2>/dev/null; then kill -$sig \"\$p\" 2>/dev/null; fi")
                if (qOut.isNotEmpty()) {
                    append("; pkill -$sig -f '$qOut' 2>/dev/null")
                }
            }
            runCatching {
                ProcessBuilder("su", "-c", cmd)
                    .start()
                    .waitFor(2, TimeUnit.SECONDS)
            }
        }
    }

    fun stop() {
        pendingStart?.let {
            mainHandler.removeCallbacks(it)
            pendingStart = null
            busy.set(false)
            onStateChange(false, false, 0)
            return
        }
        if (!isRecording) return
        if (!stopRequested.compareAndSet(false, true)) return
        val outPath = activeOutPath
        thread(name = "lumina-rec-stop", isDaemon = true) {
            val pf = pidFile.absolutePath.replace("'", "'\\''")
            val qOut = outPath?.replace("'", "'\\''").orEmpty()
            val pkillFallback = if (qOut.isNotEmpty()) {
                "pkill -CONT -f '$qOut' 2>/dev/null; pkill -2 -f '$qOut' 2>/dev/null; "
            } else {
                ""
            }
            val stopCmd = """
                for i in 1 2 3 4 5 6 7 8 9 10; do
                    p=${'$'}(cat '$pf' 2>/dev/null)
                    if [ -n "${'$'}p" ] && kill -0 "${'$'}p" 2>/dev/null; then
                        kill -CONT "${'$'}p" 2>/dev/null
                        kill -2 "${'$'}p" 2>/dev/null
                        $pkillFallback
                        break
                    fi
                    ${if (qOut.isNotEmpty()) "pkill -CONT -f '$qOut' 2>/dev/null; if pkill -2 -f '$qOut' 2>/dev/null; then break; fi" else ""}
                    sleep 0.1
                done
            """.trimIndent()
            runCatching {
                ProcessBuilder("su", "-c", stopCmd)
                    .start()
                    .waitFor(3, TimeUnit.SECONDS)
            }
            val proc = activeProcess
            if (proc != null && !proc.waitFor(5, TimeUnit.SECONDS)) {
                val forceCmd = buildString {
                    append("p=\$(cat '$pf' 2>/dev/null); ")
                    append("if [ -n \"\$p\" ] && kill -0 \"\$p\" 2>/dev/null; then ")
                    append("kill -CONT \"\$p\" 2>/dev/null; kill -15 \"\$p\" 2>/dev/null; sleep 0.3; kill -9 \"\$p\" 2>/dev/null; ")
                    append("fi")
                    if (qOut.isNotEmpty()) {
                        append("; pkill -CONT -f '$qOut' 2>/dev/null; pkill -15 -f '$qOut' 2>/dev/null; sleep 0.2; pkill -9 -f '$qOut' 2>/dev/null")
                    }
                }
                runCatching {
                    ProcessBuilder("su", "-c", forceCmd)
                        .start()
                        .waitFor(3, TimeUnit.SECONDS)
                }
                proc.destroyForcibly()
            }
        }
    }

    fun stopIfRunning() {
        if (pendingStart != null || isRecording) {
            stop()
        }
    }

    private fun launchRecording(config: ScreenRecordConfig) {
        val outDir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
            "LuminaTweaks"
        )
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val outFile = File(outDir, "REC_$stamp.mp4")
        val sizeArg = resolveRecordSize(config.quality.maxShortSide)
        val bitrateBps = config.bitrateMbps.coerceIn(4, 16) * 1_000_000
        val timeLimit = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0 else 180

        val qDir = outDir.absolutePath.replace("'", "'\\''")
        val qOut = outFile.absolutePath.replace("'", "'\\''")
        val qPid = pidFile.absolutePath.replace("'", "'\\''")
        val sizeFlag = if (sizeArg != null) "--size $sizeArg " else ""
        // exec menjaga PID sama dengan $$ dan tetap di foreground agar SIGINT memfinalisasi MP4
        val cmd = "mkdir -p '$qDir' || exit 1; rm -f '$qPid'; echo \$\$ > '$qPid'; exec /system/bin/screenrecord --bit-rate $bitrateBps ${sizeFlag}--time-limit $timeLimit '$qOut'"

        activeOutPath = outFile.absolutePath
        accumulatedMs = 0L
        segmentStartMs = System.currentTimeMillis()
        isPaused = false
        isRecording = true
        mainHandler.post {
            onStateChange(true, false, 0)
            mainHandler.postDelayed(ticker, 1000L)
        }

        thread(name = "lumina-screenrecord", isDaemon = true) {
            var errMsg = ""
            var exitCode = -1
            try {
                val proc = ProcessBuilder("su", "-c", cmd)
                    .redirectErrorStream(true)
                    .start()
                activeProcess = proc
                errMsg = proc.inputStream.bufferedReader().use { it.readText() }.trim()
                exitCode = proc.waitFor()
            } catch (t: Throwable) {
                errMsg = t.message.orEmpty()
            } finally {
                activeProcess = null
                activeOutPath = null
                runCatching { pidFile.delete() }
                isRecording = false
                isPaused = false
                accumulatedMs = 0L
                busy.set(false)
                val userStopped = stopRequested.getAndSet(false)
                val valid = if (outFile.canRead()) {
                    isPlayableVideo(outFile).also { ok ->
                        if (!ok && outFile.exists()) runCatching { outFile.delete() }
                    }
                } else {
                    exitCode == 0 && checkFileSizeRoot(outFile) > 4096L
                }
                if (valid) {
                    runCatching {
                        MediaScannerConnection.scanFile(
                            context,
                            arrayOf(outFile.absolutePath),
                            arrayOf("video/mp4"),
                            null
                        )
                    }
                }
                mainHandler.post {
                    mainHandler.removeCallbacks(ticker)
                    onStateChange(false, false, 0)
                    when {
                        valid -> onNotice("Rekaman tersimpan di Movies/LuminaTweaks", "check_circle")
                        errMsg.isNotBlank() -> onNotice("Gagal rekam: ${errMsg.lineSequence().first().take(42)}", "error")
                        userStopped -> onNotice("Rekaman gagal difinalisasi", "error")
                        else -> onNotice("Gagal memulai screenrecord (code $exitCode)", "error")
                    }
                }
            }
        }
    }

    private fun isPlayableVideo(file: File): Boolean {
        if (!file.exists() || file.length() <= 1024L) return false
        val mmr = MediaMetadataRetriever()
        return try {
            mmr.setDataSource(file.absolutePath)
            val durMs = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val hasVideo = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)
            durMs > 0L && hasVideo != null
        } catch (_: Throwable) {
            false
        } finally {
            runCatching { mmr.release() }
        }
    }

    private fun checkFileSizeRoot(file: File): Long {
        val q = file.absolutePath.replace("'", "'\\''")
        return runCatching {
            val p = ProcessBuilder("su", "-c", "stat -c %s '$q' 2>/dev/null").start()
            val out = p.inputStream.bufferedReader().use { it.readText() }.trim()
            p.waitFor(2, TimeUnit.SECONDS)
            out.toLongOrNull() ?: 0L
        }.getOrDefault(0L)
    }

    private fun resolveRecordSize(maxShortSide: Int?): String? {
        if (maxShortSide == null) return null
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return null
        val (w, h) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val b = wm.currentWindowMetrics.bounds
            b.width() to b.height()
        } else {
            @Suppress("DEPRECATION")
            val dm = DisplayMetrics().also { wm.defaultDisplay.getRealMetrics(it) }
            dm.widthPixels to dm.heightPixels
        }
        if (w <= 0 || h <= 0) return null
        val shortSide = minOf(w, h)
        val longSide = maxOf(w, h)
        if (shortSide <= maxShortSide) return null
        val scale = maxShortSide.toFloat() / shortSide.toFloat()
        val targetShort = (maxShortSide / 8) * 8
        val targetLong = (((longSide * scale) / 16f).roundToInt() * 16).coerceAtLeast(targetShort)
        return if (w >= h) "${targetLong}x${targetShort}" else "${targetShort}x${targetLong}"
    }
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

@Composable
internal fun DeckScreenRecordPanel(
    config: ScreenRecordConfig,
    isRecording: Boolean,
    elapsedSec: Int,
    cornerRadiusDp: Int,
    compact: Boolean,
    onConfigChange: (ScreenRecordConfig) -> Unit,
    onToggleRecord: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val pad = if (compact) 10.dp else 14.dp
    val gap = if (compact) 8.dp else 10.dp
    val radius = cornerRadiusDp.dp
    val backSrc = remember { MutableInteractionSource() }
    val actionSrc = remember { MutableInteractionSource() }

    val heroBg by animateColorAsState(
        targetValue = if (isRecording) scheme.errorContainer else scheme.surfaceContainerHigh,
        animationSpec = tween(200),
        label = "recHeroBg"
    )
    val heroFg by animateColorAsState(
        targetValue = if (isRecording) scheme.onErrorContainer else scheme.onSurface,
        animationSpec = tween(200),
        label = "recHeroFg"
    )
    val iconWrapBg by animateColorAsState(
        targetValue = if (isRecording) scheme.error else scheme.primaryContainer,
        animationSpec = tween(200),
        label = "recIconWrapBg"
    )
    val iconWrapFg by animateColorAsState(
        targetValue = if (isRecording) scheme.onError else scheme.onPrimaryContainer,
        animationSpec = tween(200),
        label = "recIconWrapFg"
    )
    val ctaBg by animateColorAsState(
        targetValue = if (isRecording) scheme.error else scheme.primary,
        animationSpec = tween(180),
        label = "recCtaBg"
    )
    val ctaFg by animateColorAsState(
        targetValue = if (isRecording) scheme.onError else scheme.onPrimary,
        animationSpec = tween(180),
        label = "recCtaFg"
    )
    val ctaRadius by animateDpAsState(
        targetValue = if (isRecording) 14.dp else 20.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f),
        label = "recCtaRadius"
    )
    val pulseAlpha = if (isRecording) {
        val pulse by rememberInfiniteTransition(label = "recPulse").animateFloat(
            initialValue = 1f,
            targetValue = 0.35f,
            animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
            label = "recPulseAlpha"
        )
        pulse
    } else {
        1f
    }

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
                    contentDescription = "Kembali",
                    tint = scheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }

            Text(
                text = "Rekam Layar",
                style = srTxt(13.5.sp, FontWeight.Bold),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(gap)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(radius),
                color = heroBg
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = if (compact) 11.dp else 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(iconWrapBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isRecording) Icons.Rounded.FiberManualRecord else Icons.Rounded.Videocam,
                            contentDescription = null,
                            tint = iconWrapFg,
                            modifier = Modifier
                                .size(if (isRecording) 16.dp else 20.dp)
                                .graphicsLayer { alpha = pulseAlpha }
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = if (isRecording) formatRecordDuration(elapsedSec) else "Siap Merekam",
                            style = srTxt(if (isRecording) 17.sp else 13.sp, FontWeight.Bold, tnum = isRecording),
                            color = heroFg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isRecording) {
                                "Sedang merekam · ${config.quality.label}"
                            } else {
                                "${config.quality.label} · ${config.bitrateMbps} Mbps · Tanpa suara"
                            },
                            style = srTxt(10.sp, FontWeight.Medium, tnum = true),
                            color = heroFg.copy(alpha = 0.74f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        modifier = Modifier
                            .height(38.dp)
                            .then(pressScale(actionSrc, 0.94f))
                            .clip(RoundedCornerShape(ctaRadius))
                            .background(ctaBg)
                            .clickable(interactionSource = actionSrc, indication = null) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleRecord()
                            }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (isRecording) Icons.Rounded.Stop else Icons.Rounded.FiberManualRecord,
                            contentDescription = null,
                            tint = ctaFg,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (isRecording) "Berhenti" else "Mulai",
                            style = srTxt(11.5.sp, FontWeight.Bold),
                            color = ctaFg,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { alpha = if (isRecording) 0.52f else 1f },
                    shape = groupedRowShape(0, 4, radius),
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
                            Text("Resolusi", style = srTxt(11.5.sp, FontWeight.Bold), color = scheme.onSurface)
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = when (config.quality) {
                                    ScreenRecordQuality.LIGHT -> "Paling ringan"
                                    ScreenRecordQuality.SMOOTH -> "Seimbang"
                                    ScreenRecordQuality.NATIVE -> "Layar penuh"
                                },
                                style = srTxt(10.sp, FontWeight.Medium),
                                color = scheme.onSurfaceVariant
                            )
                        }
                        ScreenRecordSegmentRow(
                            labels = ScreenRecordQuality.entries.map { it.label },
                            selectedIndex = ScreenRecordQuality.entries.indexOf(config.quality),
                            enabled = !isRecording,
                            onSelect = { idx ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onConfigChange(config.copy(quality = ScreenRecordQuality.entries[idx]))
                            }
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { alpha = if (isRecording) 0.52f else 1f },
                    shape = groupedRowShape(1, 4, radius),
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
                        ScreenRecordSegmentRow(
                            labels = RECORD_BITRATE_OPTIONS.map { "${it}M" },
                            selectedIndex = RECORD_BITRATE_OPTIONS.indexOf(config.bitrateMbps),
                            enabled = !isRecording,
                            onSelect = { idx ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onConfigChange(config.copy(bitrateMbps = RECORD_BITRATE_OPTIONS[idx]))
                            }
                        )
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = groupedRowShape(2, 4, radius),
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
                            Text("Tutup panel otomatis", style = srTxt(11.5.sp, FontWeight.Bold), color = scheme.onSurface)
                            Text(
                                text = "Sembunyikan panel saat mulai rekam",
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

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = groupedRowShape(3, 4, radius),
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
                            Text("Lokasi simpan", style = srTxt(11.sp, FontWeight.Bold), color = scheme.onSurface)
                            Text(
                                text = "Movies/LuminaTweaks",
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

@Composable
private fun ScreenRecordSegmentRow(
    labels: List<String>,
    selectedIndex: Int,
    enabled: Boolean,
    onSelect: (Int) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        labels.forEachIndexed { i, label ->
            val selected = i == selectedIndex
            val src = remember { MutableInteractionSource() }
            val startR by animateDpAsState(
                targetValue = when {
                    selected -> 19.dp
                    i == 0 -> 14.dp
                    else -> 5.dp
                },
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f),
                label = "srSegStart"
            )
            val endR by animateDpAsState(
                targetValue = when {
                    selected -> 19.dp
                    i == labels.lastIndex -> 14.dp
                    else -> 5.dp
                },
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f),
                label = "srSegEnd"
            )
            val bg by animateColorAsState(
                targetValue = if (selected) scheme.primary else scheme.surfaceContainerHigh,
                animationSpec = tween(160),
                label = "srSegBg"
            )
            val fg by animateColorAsState(
                targetValue = if (selected) scheme.onPrimary else scheme.onSurfaceVariant,
                animationSpec = tween(160),
                label = "srSegFg"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp)
                    .then(pressScale(src, 0.95f))
                    .clip(RoundedCornerShape(topStart = startR, bottomStart = startR, topEnd = endR, bottomEnd = endR))
                    .background(bg)
                    .clickable(enabled = enabled, interactionSource = src, indication = null) { onSelect(i) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = srTxt(11.sp, if (selected) FontWeight.Bold else FontWeight.SemiBold, tnum = true),
                    color = fg,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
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
        targetValue = if (isPaused) scheme.surfaceContainerHigh else scheme.errorContainer,
        animationSpec = motion.fastEffectsSpec(),
        label = "floatRecBg"
    )
    val contentFg by animateColorAsState(
        targetValue = if (isPaused) scheme.onSurface else scheme.onErrorContainer,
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
                    .background(if (isPaused) scheme.onSurfaceVariant else scheme.error)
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
                    contentDescription = if (isPaused) "Lanjutkan rekam" else "Jeda rekam",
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
                    contentDescription = "Berhenti merekam",
                    tint = scheme.onError,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}

